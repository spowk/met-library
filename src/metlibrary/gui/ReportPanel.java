package metlibrary.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.User;
import metlibrary.service.LibraryServices;

/**
 * The overdue report screen (librarians only). The report is built in the background
 * with a SwingWorker, so the rest of the program keeps working while it runs.
 * A progress bar shows how far it is, and the librarian can cancel it.
 */
public class ReportPanel extends JPanel {

    // Our sample library is tiny, so this delay per loan simulates the time a very large
    // library would need. It only exists to make the background work visible.
    private static final int SIMULATED_DELAY_MS = 300;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final LibraryServices services;
    private final JButton generateButton;
    private final JButton cancelButton;
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final JLabel statusLabel = new JLabel("Press Generate to build the report of all overdue items.");

    // A table model whose cells cannot be edited by double-clicking
    private final DefaultTableModel model = new DefaultTableModel(
            new String[] {"Loan ID", "Item ID", "Title", "Member ID", "Member", "Due date", "Days overdue"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    private SwingWorker<List<Object[]>, Void> worker;   // the report that is running now, if any

    /**
     * Creates the report screen.
     *
     * @param services all services of the program
     */
    public ReportPanel(LibraryServices services) {
        super(new BorderLayout(5, 5));
        this.services = services;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        generateButton = createButton("Generate", "Ctrl+G",
                KeyStroke.getKeyStroke(KeyEvent.VK_G, InputEvent.CTRL_DOWN_MASK), this::generate);
        cancelButton = createButton("Cancel", "Esc",
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), this::cancel);
        cancelButton.setEnabled(false);

        progressBar.setStringPainted(true);   // show the % on the bar

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(generateButton);
        top.add(cancelButton);
        top.add(progressBar);
        add(top, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(true);   // click a column header to sort
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    private void generate() {
        generateButton.setEnabled(false);
        cancelButton.setEnabled(true);
        model.setRowCount(0);
        progressBar.setValue(0);
        statusLabel.setText("Generating... You can keep using the other tabs.");

        worker = new SwingWorker<>() {
            // Runs on a background thread: it must not touch the Swing components
            @Override
            protected List<Object[]> doInBackground() throws Exception {
                LocalDate today = LocalDate.now();
                List<Loan> loans = services.getRepository().getAllLoans();   // a copy, safe to read here
                List<Object[]> rows = new ArrayList<>();
                for (int i = 0; i < loans.size(); i++) {
                    if (isCancelled()) {
                        break;
                    }
                    Loan loan = loans.get(i);
                    if (loan.isOverdue(today)) {
                        LibraryItem item = services.getRepository().findItem(loan.getItemId());
                        User member = services.getRepository().findUser(loan.getMemberId());
                        rows.add(new Object[] {
                            loan.getLoanId(),
                            loan.getItemId(),
                            item == null ? "(removed item)" : item.getTitle(),
                            loan.getMemberId(),
                            member == null ? "(deleted member)" : member.getFullName(),
                            DATE.format(loan.getDueDate()),
                            ChronoUnit.DAYS.between(loan.getDueDate(), today)
                        });
                    }
                    Thread.sleep(SIMULATED_DELAY_MS);              // simulate a very large library
                    setProgress((i + 1) * 100 / loans.size());     // tells the GUI how far we are
                }
                return rows;
            }

            // Runs on the GUI thread when the work has finished or was cancelled
            @Override
            protected void done() {
                generateButton.setEnabled(true);
                cancelButton.setEnabled(false);
                if (isCancelled()) {
                    statusLabel.setText("Report cancelled.");
                    return;
                }
                try {
                    List<Object[]> rows = get();
                    for (Object[] row : rows) {
                        model.addRow(row);
                    }
                    progressBar.setValue(100);
                    statusLabel.setText(rows.size() + " overdue loan(s) on " + DATE.format(LocalDate.now()) + ".");
                } catch (Exception ex) {
                    statusLabel.setText("The report failed: " + ex.getMessage());
                }
            }
        };

        // The progress updates arrive on the GUI thread, so the bar can be changed here safely
        worker.addPropertyChangeListener(event -> {
            if ("progress".equals(event.getPropertyName())) {
                progressBar.setValue((Integer) event.getNewValue());
            }
        });
        worker.execute();
    }

    private void cancel() {
        if (worker != null && !worker.isDone()) {
            worker.cancel(true);   // true = also wake the thread up if it is sleeping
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
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, text);
        getActionMap().put(text, shortcutAction);
        return button;
    }
}