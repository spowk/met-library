package metlibrary.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import metlibrary.model.Loan;
import metlibrary.model.Money;
import metlibrary.model.StudentMember;
import metlibrary.model.User;
import metlibrary.security.PasswordHasher;
import metlibrary.service.LibraryServices;

/**
 * The members screen (librarians only). Shows all student members and lets
 * the librarian add, edit, delete, ban and unban them, and record fine payments.
 * The Status column is green for active members and red for blocked members.
 * Resting the mouse on a cell shows its full text.
 */
public class MembersPanel extends JPanel implements Refreshable {

    private static final int STATUS_COLUMN = 1;

    private final LibraryServices services;
    private final User librarian;
    private final JLabel countLabel = new JLabel(" ");
    private final JButton banButton;
    private final JButton unbanButton;
    private final JButton paymentButton;

    // A table model whose cells cannot be edited by double-clicking
    private final DefaultTableModel model = new DefaultTableModel(
            new String[] {"Member ID", "Status", "Username", "Full name", "E-mail", "Items on loan",
                "Fines owed", "Reason"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    /**
     * Creates the members screen.
     *
     * @param services  all services of the program
     * @param librarian the logged-in librarian
     */
    public MembersPanel(LibraryServices services, User librarian) {
        super(new BorderLayout(5, 5));
        this.services = services;
        this.librarian = librarian;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);   // click a column header to sort
        table.setDefaultRenderer(Object.class, new TooltipRenderer());
        table.getColumnModel().getColumn(STATUS_COLUMN).setCellRenderer(new StatusRenderer());
        table.getColumnModel().getColumn(STATUS_COLUMN).setMaxWidth(90);
        add(new JScrollPane(table), BorderLayout.CENTER);

        banButton = createButton("Ban", "Ctrl+K",
                KeyStroke.getKeyStroke(KeyEvent.VK_K, InputEvent.CTRL_DOWN_MASK), this::banMember);
        unbanButton = createButton("Unban", "Ctrl+U",
                KeyStroke.getKeyStroke(KeyEvent.VK_U, InputEvent.CTRL_DOWN_MASK), this::unbanMember);
        paymentButton = createButton("Record payment", "Ctrl+P",
                KeyStroke.getKeyStroke(KeyEvent.VK_P, InputEvent.CTRL_DOWN_MASK), this::recordPayment);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(createButton("Add member", "Ctrl+N",
                KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK), this::addMember));
        buttons.add(createButton("Edit", "Ctrl+E",
                KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK), this::editMember));
        buttons.add(createButton("Delete", "Delete",
                KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::deleteMember));
        buttons.add(paymentButton);
        buttons.add(banButton);
        buttons.add(unbanButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(countLabel, BorderLayout.WEST);
        bottom.add(buttons, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        // Enable only the buttons that make sense for the selected member
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });

        refresh();
    }

    /**
     * Reloads the list of members.
     */
    @Override
    public void refresh() {
        List<StudentMember> members = services.getMembers().getAllMembers(librarian);
        List<Loan> loans = services.getRepository().getAllLoans();
        model.setRowCount(0);   // empty the table
        for (StudentMember member : members) {
            int onLoan = 0;
            for (Loan loan : loans) {
                if (loan.isActive() && loan.getMemberId().equals(member.getUserId())) {
                    onLoan++;
                }
            }
            model.addRow(new Object[] {
                member.getUserId(),
                member.isBlocked() ? "Blocked" : "Active",
                member.getUsername(),
                member.getFullName(),
                member.getEmail(),
                onLoan,
                Money.format(member.getFinesOwed()),
                member.getBlockReason()
            });
        }
        countLabel.setText(members.size() + " member(s).");
        updateButtons();
    }

    // Ban only for an active member, Unban only for a blocked one, Payment only if the member owes money
    private void updateButtons() {
        int row = table.getSelectedRow();
        if (row < 0) {
            banButton.setEnabled(false);
            unbanButton.setEnabled(false);
            paymentButton.setEnabled(false);
            return;
        }
        String memberId = (String) model.getValueAt(table.convertRowIndexToModel(row), 0);
        StudentMember member = (StudentMember) services.getRepository().findUser(memberId);
        if (member == null) {
            return;
        }
        banButton.setEnabled(!member.isBlocked());
        unbanButton.setEnabled(member.isBlocked());
        paymentButton.setEnabled(member.getFinesOwed().signum() > 0);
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

    private void addMember() {
        JTextField usernameField = new JTextField(20);
        JTextField nameField = new JTextField(20);
        JTextField emailField = new JTextField(20);
        JPasswordField passwordField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);

        JPanel form = new JPanel(new GridLayout(0, 2, 5, 5));
        form.add(new JLabel("Username:"));
        form.add(usernameField);
        form.add(new JLabel("Full name:"));
        form.add(nameField);
        form.add(new JLabel("E-mail (name@example.com):"));
        form.add(emailField);
        form.add(new JLabel("<html>Password:<br><font size='2'>8+ characters, A-Z, a-z, 0-9 and a symbol</font></html>"));
        form.add(passwordField);
        form.add(new JLabel("Confirm password:"));
        form.add(confirmField);

        int answer = JOptionPane.showConfirmDialog(this, form, "Add member",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }

        char[] password = passwordField.getPassword();
        char[] confirm = confirmField.getPassword();
        if (!Arrays.equals(password, confirm)) {
            PasswordHasher.wipe(password);
            PasswordHasher.wipe(confirm);
            showError("The two passwords are not the same.");
            return;
        }
        PasswordHasher.wipe(confirm);

        String username = usernameField.getText();
        String fullName = nameField.getText();
        String email = emailField.getText();

        // Hashing the password is slow on purpose, so it runs in the background
        new SwingWorker<StudentMember, Void>() {
            @Override
            protected StudentMember doInBackground() {
                try {
                    return services.getMembers().addMember(librarian, username, password, fullName, email);
                } finally {
                    PasswordHasher.wipe(password);
                }
            }

            @Override
            protected void done() {
                try {
                    StudentMember member = get();
                    refresh();
                    JOptionPane.showMessageDialog(MembersPanel.this,
                            "Member " + member.getUserId() + " (" + member.getFullName() + ") was added.");
                } catch (Exception ex) {
                    // get() wraps the real error, so show the message of the cause
                    showError(ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage());
                }
            }
        }.execute();
    }

    private void editMember() {
        String memberId = getSelectedMemberId();
        if (memberId == null) {
            return;
        }
        StudentMember member = (StudentMember) services.getRepository().findUser(memberId);

        JTextField usernameField = new JTextField(member.getUsername(), 20);
        JTextField nameField = new JTextField(member.getFullName(), 20);
        JTextField emailField = new JTextField(member.getEmail(), 20);

        JPanel form = new JPanel(new GridLayout(0, 2, 5, 5));
        form.add(new JLabel("Username:"));
        form.add(usernameField);
        form.add(new JLabel("Full name:"));
        form.add(nameField);
        form.add(new JLabel("E-mail (name@example.com):"));
        form.add(emailField);

        int answer = JOptionPane.showConfirmDialog(this, form, "Edit " + memberId,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            services.getMembers().editMember(librarian, memberId,
                    usernameField.getText(), nameField.getText(), emailField.getText());
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void deleteMember() {
        String memberId = getSelectedMemberId();
        if (memberId == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Delete member " + memberId + "?",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            services.getMembers().deleteMember(librarian, memberId);
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void recordPayment() {
        String memberId = getSelectedMemberId();
        if (memberId == null) {
            return;
        }
        StudentMember member = (StudentMember) services.getRepository().findUser(memberId);
        // The full amount owed is filled in; the librarian can change it for a part payment
        Object input = JOptionPane.showInputDialog(this,
                member.getFullName() + " owes " + Money.format(member.getFinesOwed()) + ".\nAmount paid:",
                "Record payment", JOptionPane.PLAIN_MESSAGE, null, null, member.getFinesOwed().toPlainString());
        if (input == null) {
            return;   // user pressed Cancel
        }
        try {
            services.getMembers().recordPayment(librarian, memberId, Money.parse(input.toString()));
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void banMember() {
        String memberId = getSelectedMemberId();
        if (memberId == null) {
            return;
        }
        String reason = JOptionPane.showInputDialog(this,
                "Why is member " + memberId + " banned? (e.g. damaged books, bad behaviour)",
                "Ban member", JOptionPane.WARNING_MESSAGE);
        if (reason == null) {
            return;   // user pressed Cancel
        }
        try {
            services.getMembers().banMember(librarian, memberId, reason);
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void unbanMember() {
        String memberId = getSelectedMemberId();
        if (memberId == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Unban member " + memberId + "? They will be able to log in again.",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            services.getMembers().unbanMember(librarian, memberId);
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    // Returns the ID in the selected row, or null (with a message) if nothing is selected
    private String getSelectedMemberId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select a member first.");
            return null;
        }
        // The table can be sorted, so convert the row number back to the model's order
        return (String) model.getValueAt(table.convertRowIndexToModel(row), 0);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    // Shows the full text of a cell in a small box when the mouse rests on it
    private static class TooltipRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            JLabel cell = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String text = value == null ? "" : value.toString();
            cell.setToolTipText(text.isEmpty() ? null : text);
            return cell;
        }
    }

    // Shows "Active" on green and "Blocked" on red, in white bold letters
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            JLabel cell = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            cell.setHorizontalAlignment(SwingConstants.CENTER);
            cell.setFont(cell.getFont().deriveFont(Font.BOLD));
            cell.setForeground(Color.WHITE);
            cell.setBackground("Blocked".equals(value) ? new Color(200, 40, 40) : new Color(40, 150, 60));
            return cell;
        }
    }
}