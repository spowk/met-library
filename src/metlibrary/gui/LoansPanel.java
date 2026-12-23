package metlibrary.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.Money;
import metlibrary.model.User;
import metlibrary.service.LibraryServices;

/**
 * The loans screen (librarians only). The librarian lends and takes back items here
 * and can see all loans, filtered by status. Overdue loans are shown in red.
 * The Borrow and Return buttons are only enabled when the action is possible.
 */
public class LoansPanel extends JPanel implements Refreshable {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int STATUS_COLUMN = 7;

    private final LibraryServices services;
    private final User librarian;

    private final JTextField memberIdField = new JTextField(10);
    private final JTextField itemIdField = new JTextField(10);
    private final JLabel itemInfoLabel = new JLabel(" ");
    private final JComboBox<String> filterBox = new JComboBox<>(new String[] {"All", "On loan", "Overdue", "Returned"});
    private final JLabel countLabel = new JLabel(" ");
    private final JButton borrowButton;
    private final JButton returnButton;

    // A table model whose cells cannot be edited by double-clicking
    private final DefaultTableModel model = new DefaultTableModel(
            new String[] {"Loan ID", "Item ID", "Title", "Member ID", "Member", "Loan date", "Due date", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    /**
     * Creates the loans screen.
     *
     * @param services  all services of the program
     * @param librarian the logged-in librarian
     */
    public LoansPanel(LibraryServices services, User librarian) {
        super(new BorderLayout(5, 5));
        this.services = services;
        this.librarian = librarian;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        borrowButton = createButton("Borrow", "Ctrl+L",
                KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK), this::borrow);
        returnButton = createButton("Return", "Ctrl+R",
                KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.CTRL_DOWN_MASK), this::returnItem);
        JButton deleteButton = createButton("Delete loan", "Delete",
                KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::deleteLoan);

        // Top: fields and buttons, with a line under them that describes the item
        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT));
        fields.add(new JLabel("Member ID:"));
        fields.add(memberIdField);
        fields.add(new JLabel("Item ID:"));
        fields.add(itemIdField);
        fields.add(borrowButton);
        fields.add(returnButton);
        fields.add(new JLabel("   Show:"));
        fields.add(filterBox);

        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT));
        info.add(itemInfoLabel);

        JPanel top = new JPanel(new BorderLayout());
        top.add(fields, BorderLayout.NORTH);
        top.add(info, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // Middle: the table of loans
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);   // click a column header to sort
        table.setDefaultRenderer(Object.class, new OverdueRenderer());
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Bottom: number of loans and the delete button
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(countLabel, BorderLayout.WEST);
        JPanel bottomButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottomButtons.add(deleteButton);
        bottom.add(bottomButtons, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        // Clicking a row copies its IDs into the fields, so a return is just: click + Ctrl+R
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0) {
                int modelRow = table.convertRowIndexToModel(row);
                itemIdField.setText((String) model.getValueAt(modelRow, 1));
                memberIdField.setText((String) model.getValueAt(modelRow, 3));
            }
        });

        // Every time the Item ID changes, check the item and enable only the possible buttons
        itemIdField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateButtons();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateButtons();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateButtons();
            }
        });
        filterBox.addActionListener(e -> refresh());

        refresh();
    }

    /**
     * Reloads the list of loans, using the selected filter.
     */
    @Override
    public void refresh() {
        LocalDate today = LocalDate.now();
        String filter = (String) filterBox.getSelectedItem();
        List<Loan> loans = services.getRepository().getAllLoans();
        model.setRowCount(0);   // empty the table
        int shown = 0;
        for (Loan loan : loans) {
            String status = getStatus(loan, today);
            if (!filter.equals("All") && !filter.equals(status)) {
                continue;   // skip loans that do not match the filter
            }
            LibraryItem item = services.getRepository().findItem(loan.getItemId());
            User member = services.getRepository().findUser(loan.getMemberId());
            model.addRow(new Object[] {
                loan.getLoanId(),
                loan.getItemId(),
                item == null ? "(removed item)" : item.getTitle(),
                loan.getMemberId(),
                member == null ? "(deleted member)" : member.getFullName(),
                DATE.format(loan.getLoanDate()),
                DATE.format(loan.getDueDate()),
                status
            });
            shown++;
        }
        countLabel.setText(shown + " loan(s) shown.");
        updateButtons();   // the status of the item in the field may have changed
    }

    private static String getStatus(Loan loan, LocalDate today) {
        if (!loan.isActive()) {
            return "Returned";
        }
        return loan.isOverdue(today) ? "Overdue" : "On loan";
    }

    // Shows what the item in the field is, and enables only the buttons that can work
    private void updateButtons() {
        String itemId = itemIdField.getText().trim();
        if (itemId.isEmpty()) {
            itemInfoLabel.setText(" ");
            borrowButton.setEnabled(false);
            returnButton.setEnabled(false);
            return;
        }
        LibraryItem item = services.getRepository().findItem(itemId);
        if (item == null) {
            itemInfoLabel.setText("No item with ID " + itemId + ".");
            borrowButton.setEnabled(false);
            returnButton.setEnabled(false);
            return;
        }
        String text = item.getTitle() + " - " + item.getStatus();
        Loan active = services.getRepository().findActiveLoanForItem(itemId);
        if (active != null) {
            text += " (due " + DATE.format(active.getDueDate()) + ")";
        }
        itemInfoLabel.setText(text);
        borrowButton.setEnabled(item.isAvailable() && !item.isOutOfService());
        returnButton.setEnabled(!item.isAvailable());
    }

    private void borrow() {
        try {
            Loan loan = services.getLoans().borrowItem(librarian,
                    memberIdField.getText().trim(), itemIdField.getText().trim());
            refresh();
            JOptionPane.showMessageDialog(this, "Loan " + loan.getLoanId() + " recorded. Due back on "
                    + DATE.format(loan.getDueDate()) + ".");
            itemIdField.setText("");
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void returnItem() {
        try {
            Loan loan = services.getLoans().returnItem(librarian, itemIdField.getText().trim());
            refresh();
            String message = "Item " + loan.getItemId() + " returned.";
            long daysLate = loan.getDaysLate(loan.getReturnDate());
            if (daysLate > 0) {
                message += "\nIt was returned " + daysLate + " day(s) late (due on " + DATE.format(loan.getDueDate()) + ")."
                        + "\nFine: " + Money.format(loan.getFine()) + " (added to the member's account).";
            }
            JOptionPane.showMessageDialog(this, message);
            itemIdField.setText("");
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void deleteLoan() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select a loan in the table first.");
            return;
        }
        int modelRow = table.convertRowIndexToModel(row);
        String loanId = (String) model.getValueAt(modelRow, 0);
        String status = (String) model.getValueAt(modelRow, STATUS_COLUMN);

        String warning = status.equals("Returned")
                ? "This loan is part of the member's borrowing history.\nDelete it only if it was entered by mistake."
                : "The item will go back on the shelf as Available.";
        int answer = JOptionPane.showConfirmDialog(this, "Delete loan " + loanId + "?\n" + warning,
                "Confirm", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            services.getLoans().deleteLoan(librarian, loanId);
            itemIdField.setText("");
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    // Creates a button with its shortcut written in small letters under the text,
    // and connects the same action to the keyboard shortcut.
    // A disabled button does nothing, also when its shortcut is pressed.
    private JButton createButton(String text, String shortcutText, KeyStroke key, Runnable action) {
        JButton button = new JButton("<html><center>" + text + "<br><font size='2'>" + shortcutText
                + "</font></center></html>");
        button.setToolTipText(text + " (" + shortcutText + ")");
        button.addActionListener(e -> action.run());

        Action shortcutAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (button.isEnabled()) {
                    action.run();
                }
            }
        };
        // The shortcut works anywhere in this tab, also when the table is selected
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, text);
        getActionMap().put(text, shortcutAction);
        table.getInputMap(JComponent.WHEN_FOCUSED).put(key, text);
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(key, text);
        table.getActionMap().put(text, shortcutAction);
        return button;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    // Paints the rows of overdue loans in light red
    private static class OverdueRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            Component cell = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                Object status = table.getValueAt(row, STATUS_COLUMN);
                cell.setBackground("Overdue".equals(status) ? new Color(255, 205, 205) : table.getBackground());
            }
            return cell;
        }
    }
}