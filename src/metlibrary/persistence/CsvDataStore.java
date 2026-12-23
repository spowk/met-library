package metlibrary.persistence;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import metlibrary.model.Book;
import metlibrary.model.Journal;
import metlibrary.model.Librarian;
import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.model.User;
import metlibrary.service.LibraryRepository;

/**
 * Saves the library data to three CSV files and loads it back.
 * Files: items.csv, users.csv and loans.csv in the data folder.
 */
public class CsvDataStore {

    private final Path folder;

    /**
     * Creates a data store that uses the given folder.
     *
     * @param folder the folder for the CSV files
     */
    public CsvDataStore(Path folder) {
        this.folder = folder;
    }

    /**
     * Checks if data files already exist (false on the very first start).
     *
     * @return true if items.csv exists
     */
    public boolean hasData() {
        return Files.exists(folder.resolve("items.csv"));
    }

    // ---------------------------------------------------------------- saving

    /**
     * Saves all data from the repository to the CSV files.
     *
     * @param repository the data to save
     * @throws IOException if a file cannot be written
     */
    public void save(LibraryRepository repository) throws IOException {
        Files.createDirectories(folder);
        List<String> itemLines = new ArrayList<>();
        List<String> userLines = new ArrayList<>();
        List<String> loanLines = new ArrayList<>();

        // Take all data in one step so the three files match each other
        synchronized (repository) {
            for (LibraryItem item : repository.getAllItems()) {
                itemLines.add(toCsv(item.getType(), item.getItemId(), item.getTitle(),
                        item.getCreator(), item.getStandardNumber(), String.valueOf(item.isOutOfService())));
            }
            for (User user : repository.getAllUsers()) {
                String email = "";
                String fines = "";
                if (user instanceof StudentMember member) {
                    email = member.getEmail();
                    fines = member.getFinesOwed().toPlainString();
                }
                userLines.add(toCsv(user.getRole(), user.getUserId(), user.getUsername(),
                        user.getPasswordHash(), user.getFullName(), email,
                        String.valueOf(user.isBlocked()), user.getBlockReason(), fines));
            }
            for (Loan loan : repository.getAllLoans()) {
                String returned = loan.getReturnDate() == null ? "" : loan.getReturnDate().toString();
                loanLines.add(toCsv(loan.getLoanId(), loan.getItemId(), loan.getMemberId(),
                        loan.getLoanDate().toString(), loan.getDueDate().toString(), returned,
                        loan.getFine().toPlainString()));
            }
        }
        writeSafely("items.csv", itemLines);
        writeSafely("users.csv", userLines);
        writeSafely("loans.csv", loanLines);
    }

    // Write to a temporary file first, then replace the real file in one move
    private void writeSafely(String fileName, List<String> lines) throws IOException {
        Path target = folder.resolve(fileName);
        Path temp = folder.resolve(fileName + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    // ---------------------------------------------------------------- loading

    /**
     * Loads all data from the CSV files into the repository.
     * The repository is emptied first.
     *
     * @param repository the repository to fill
     * @throws IOException if a file cannot be read or has a wrong line
     */
    public void load(LibraryRepository repository) throws IOException {
        synchronized (repository) {
            repository.clear();
            for (String line : readLines("items.csv")) {
                List<String> f = fromCsv(line);
                LibraryItem item = f.get(0).equals("Book")
                        ? new Book(f.get(1), f.get(2), f.get(3), f.get(4))
                        : new Journal(f.get(1), f.get(2), f.get(3), f.get(4));
                // 6th column: was the item marked unavailable?
                if (f.size() > 5 && Boolean.parseBoolean(f.get(5))) {
                    item.setOutOfService(true);
                }
                repository.addItem(item);
            }
            for (String line : readLines("users.csv")) {
                List<String> f = fromCsv(line);
                User user = f.get(0).equals("Librarian")
                        ? new Librarian(f.get(1), f.get(2), f.get(3), f.get(4))
                        : new StudentMember(f.get(1), f.get(2), f.get(3), f.get(4), f.get(5));
                // 7th and 8th columns: is the user blocked, and why? (older files do not have them)
                if (f.size() > 7 && Boolean.parseBoolean(f.get(6))) {
                    user.block(f.get(7));
                }
                // 9th column: unpaid fines of a student
                if (user instanceof StudentMember member && f.size() > 8 && !f.get(8).isEmpty()) {
                    member.addFine(new BigDecimal(f.get(8)));
                }
                repository.addUser(user);
            }
            for (String line : readLines("loans.csv")) {
                List<String> f = fromCsv(line);
                Loan loan = new Loan(f.get(0), f.get(1), f.get(2), LocalDate.parse(f.get(3)), LocalDate.parse(f.get(4)));
                if (!f.get(5).isEmpty()) {
                    // 7th column: the fine charged on return (older files do not have it)
                    BigDecimal fine = f.size() > 6 && !f.get(6).isEmpty() ? new BigDecimal(f.get(6)) : BigDecimal.ZERO;
                    loan.markReturned(LocalDate.parse(f.get(5)), fine);
                } else {
                    // The item of an active loan is not on the shelf
                    LibraryItem item = repository.findItem(loan.getItemId());
                    if (item != null) {
                        item.markOnLoan();
                    }
                }
                repository.addLoan(loan);
            }
        }
    }

    private List<String> readLines(String fileName) throws IOException {
        Path file = folder.resolve(fileName);
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        List<String> lines = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
    }

    // ---------------------------------------------------------------- CSV helpers

    // Joins values into one CSV line. Values with a comma or a quote are put in quotes.
    private static String toCsv(String... values) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            String value = values[i] == null ? "" : values[i];
            if (value.contains(",") || value.contains("\"")) {
                value = "\"" + value.replace("\"", "\"\"") + "\"";
            }
            line.append(value);
        }
        return line.toString();
    }

    // Splits one CSV line back into values, taking care of quoted values
    private static List<String> fromCsv(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');   // two quotes inside quotes = one real quote
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        values.add(current.toString());
        return values;
    }
}