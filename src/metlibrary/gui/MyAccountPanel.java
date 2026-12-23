package metlibrary.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.Money;
import metlibrary.model.StudentMember;
import metlibrary.service.LibraryServices;

/**
 * The "My account" screen for a student: their details, what they have borrowed now,
 * their borrowing history and how much they owe in fines. Everything here is read-only.
 */
public class MyAccountPanel extends JPanel implements Refreshable {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int CURRENT_STATUS_COLUMN = 5;

    private final LibraryServices services;
    private final StudentMember student;
    private final JLabel onLoanLabel = new JLabel(" ");
    private final JLabel finesLabel = new JLabel(" ");

    // Items the student has now
    private final DefaultTableModel currentModel = new DefaultTableModel(
            new String[] {"Loan ID", "Item ID", "Title", "Loan date", "Due date", "Status", "Fine if returned today"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable currentTable = new JTable(currentModel);

    // Items the student has returned
    private final DefaultTableModel historyModel = new DefaultTableModel(
            new String[] {"Loan ID", "Item ID", "Title", "Loan date", "Due date", "Returned on", "Fine charged"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable historyTable = new JTable(historyModel);

    /**
     * Creates the account screen.
     *
     * @param services all services of the program
     * @param student  the logged-in student
     */
    public MyAccountPanel(LibraryServices services, StudentMember student) {
        super(new BorderLayout(5, 10));
        this.services = services;
        this.student = student;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top: the student's details
        JPanel details = new JPanel(new GridLayout(0, 2, 10, 4));
        details.setBorder(BorderFactory.createTitledBorder("My details"));
        details.add(new JLabel("Member ID:"));
        details.add(new JLabel(student.getUserId()));
        details.add(new JLabel("Full name:"));
        details.add(new JLabel(student.getFullName()));
        details.add(new JLabel("Username:"));
        details.add(new JLabel(student.getUsername()));
        details.add(new JLabel("E-mail:"));
        details.add(new JLabel(student.getEmail()));
        details.add(new JLabel("Items on loan:"));
        details.add(onLoanLabel);
        details.add(new JLabel("Fines owed:"));
        details.add(finesLabel);
        add(details, BorderLayout.NORTH);

        // Middle: two tables, one above the other
        currentTable.setAutoCreateRowSorter(true);
        currentTable.setDefaultRenderer(Object.class, new OverdueRenderer());
        historyTable.setAutoCreateRowSorter(true);

        JPanel current = new JPanel(new BorderLayout());
        current.setBorder(BorderFactory.createTitledBorder("Currently borrowed"));
        current.add(new JScrollPane(currentTable), BorderLayout.CENTER);

        JPanel history = new JPanel(new BorderLayout());
        history.setBorder(BorderFactory.createTitledBorder("History (returned items)"));
        history.add(new JScrollPane(historyTable), BorderLayout.CENTER);

        JPanel tables = new JPanel(new GridLayout(2, 1, 0, 10));
        tables.add(current);
        tables.add(history);
        add(tables, BorderLayout.CENTER);

        refresh();
    }

    /**
     * Reloads the student's loans and fines.
     */
    @Override
    public void refresh() {
        LocalDate today = LocalDate.now();
        // The service checks that a student can only read their own loans
        List<Loan> loans = services.getLoans().getLoansForMember(student, student.getUserId());
        currentModel.setRowCount(0);
        historyModel.setRowCount(0);
        int onLoan = 0;
        int overdue = 0;
        for (Loan loan : loans) {
            LibraryItem item = services.getRepository().findItem(loan.getItemId());
            String title = item == null ? "(removed item)" : item.getTitle();

            if (loan.isActive()) {
                onLoan++;
                boolean late = loan.isOverdue(today);
                if (late) {
                    overdue++;
                }
                BigDecimal fineToday = item == null ? BigDecimal.ZERO : item.calculateFine(loan.getDaysLate(today));
                currentModel.addRow(new Object[] {
                    loan.getLoanId(), loan.getItemId(), title,
                    DATE.format(loan.getLoanDate()), DATE.format(loan.getDueDate()),
                    late ? "Overdue" : "On loan",
                    Money.format(fineToday)
                });
            } else {
                historyModel.addRow(new Object[] {
                    loan.getLoanId(), loan.getItemId(), title,
                    DATE.format(loan.getLoanDate()), DATE.format(loan.getDueDate()),
                    DATE.format(loan.getReturnDate()),
                    Money.format(loan.getFine())
                });
            }
        }

        String text = onLoan + " item(s)";
        if (overdue > 0) {
            text += " - " + overdue + " overdue, please return them as soon as possible";
        }
        onLoanLabel.setText(text);
        onLoanLabel.setForeground(overdue > 0 ? new Color(180, 0, 0) : getForeground());

        BigDecimal owed = student.getFinesOwed();
        finesLabel.setText(Money.format(owed) + (owed.signum() > 0 ? " - please pay at the library desk" : ""));
        finesLabel.setForeground(owed.signum() > 0 ? new Color(180, 0, 0) : getForeground());
    }

    // Paints the rows of overdue loans in light red
    private static class OverdueRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            Component cell = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                Object status = table.getValueAt(row, CURRENT_STATUS_COLUMN);
                cell.setBackground("Overdue".equals(status) ? new Color(255, 205, 205) : table.getBackground());
            }
            return cell;
        }
    }
}