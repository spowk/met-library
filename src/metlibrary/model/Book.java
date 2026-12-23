package metlibrary.model;

import java.math.BigDecimal;

/**
 * A book in the library catalogue. A book has an author and an ISBN.
 */
public class Book extends LibraryItem {

    /** Fine for each day a book is returned late. */
    public static final BigDecimal DAILY_FINE = new BigDecimal("0.20");

    private String author;
    private String isbn;

    /**
     * Creates a new book.
     *
     * @param itemId unique ID of the book
     * @param title  title of the book
     * @param author author of the book
     * @param isbn   ISBN of the book (10 or 13 digits, hyphens allowed)
     */
    public Book(String itemId, String title, String author, String isbn) {
        super(itemId, title);   // let LibraryItem set the shared fields
        setAuthor(author);
        setIsbn(isbn);
    }

    /**
     * Returns the author of the book.
     *
     * @return the author
     */
    @Override
    public String getCreator() {
        return author;
    }

    /**
     * Returns the ISBN of the book.
     *
     * @return the ISBN (digits only)
     */
    @Override
    public String getStandardNumber() {
        return isbn;
    }

    /**
     * Returns the type of the item.
     *
     * @return "Book"
     */
    @Override
    public String getType() {
        return "Book";
    }

    /**
     * Returns the fine per day for a late book.
     *
     * @return 0.20
     */
    @Override
    public BigDecimal getDailyFineRate() {
        return DAILY_FINE;
    }

    /**
     * Changes the author of the book.
     *
     * @param author the new author
     * @throws IllegalArgumentException if the author is empty
     */
    public final void setAuthor(String author) {
        if (author == null || author.isBlank()) {
            throw new IllegalArgumentException("Author cannot be empty.");
        }
        this.author = author.trim();
    }

    /**
     * Changes the ISBN of the book. Hyphens and spaces are removed.
     *
     * @param isbn the new ISBN
     * @throws IllegalArgumentException if the ISBN is not valid (the message says why)
     */
    public final void setIsbn(String isbn) {
        this.isbn = checkIsbn(isbn);
    }

    /**
     * Checks an ISBN-10 or ISBN-13 and explains what is wrong if it is not valid.
     *
     * @param isbn the ISBN as typed by the user (hyphens and spaces allowed)
     * @return the ISBN with digits only
     * @throws IllegalArgumentException with a message that explains the problem
     */
    public static String checkIsbn(String isbn) {
        if (isbn == null || isbn.isBlank()) {
            throw new IllegalArgumentException("ISBN cannot be empty.");
        }
        String digits = isbn.replace("-", "").replace(" ", "").toUpperCase();

        if (digits.length() == 13) {
            // ISBN-13: the first 12 digits are weighted 1,3,1,3...
            int sum = 0;
            for (int i = 0; i < 13; i++) {
                if (!Character.isDigit(digits.charAt(i))) {
                    throw new IllegalArgumentException("An ISBN-13 can only contain digits.");
                }
                if (i < 12) {
                    int d = digits.charAt(i) - '0';
                    sum += (i % 2 == 0) ? d : d * 3;
                }
            }
            int expected = (10 - sum % 10) % 10;
            int last = digits.charAt(12) - '0';
            if (last != expected) {
                throw new IllegalArgumentException("Wrong check digit: for an ISBN starting " + digits.substring(0, 12)
                        + " the last digit must be " + expected + ", not " + last + ". Please check for a typing mistake.");
            }
            return digits;
        }

        if (digits.length() == 10) {
            // ISBN-10: the first 9 digits are weighted 10,9,8...2; the last one can be X (= 10)
            int sum = 0;
            for (int i = 0; i < 9; i++) {
                if (!Character.isDigit(digits.charAt(i))) {
                    throw new IllegalArgumentException("The first 9 characters of an ISBN-10 must be digits.");
                }
                sum += (digits.charAt(i) - '0') * (10 - i);
            }
            char last = digits.charAt(9);
            if (!Character.isDigit(last) && last != 'X') {
                throw new IllegalArgumentException("The last character of an ISBN-10 must be a digit or X.");
            }
            int expected = (11 - sum % 11) % 11;
            String expectedText = expected == 10 ? "X" : String.valueOf(expected);
            if (!expectedText.equals(String.valueOf(last))) {
                throw new IllegalArgumentException("Wrong check digit: for an ISBN starting " + digits.substring(0, 9)
                        + " the last character must be " + expectedText + ", not " + last
                        + ". Please check for a typing mistake.");
            }
            return digits;
        }

        throw new IllegalArgumentException("An ISBN has 10 or 13 digits; you typed " + digits.length() + ".");
    }
}