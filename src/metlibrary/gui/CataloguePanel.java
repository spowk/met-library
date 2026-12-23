package metlibrary.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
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
import javax.swing.table.DefaultTableModel;

import metlibrary.model.Book;
import metlibrary.model.LibraryItem;
import metlibrary.model.User;
import metlibrary.service.CatalogueService.SearchBy;
import metlibrary.service.LibraryServices;

/**
 * The catalogue screen. Everyone can search; librarians also get buttons
 * (with keyboard shortcuts) to add, edit, remove items and mark them as unavailable.
 */
public class CataloguePanel extends JPanel implements Refreshable {

    private final LibraryServices services;
    private final User user;

    // The order here matches the order of SearchBy: TITLE, AUTHOR_OR_EDITOR, ITEM_ID
    private final JComboBox<String> searchByBox = new JComboBox<>(new String[] {"Title", "Author / Editor", "Item ID"});
    private final JTextField keywordField = new JTextField(20);
    private final JLabel resultLabel = new JLabel(" ");

    // A table model whose cells cannot be edited by double-clicking
    private final DefaultTableModel model = new DefaultTableModel(
            new String[] {"Item ID", "Type", "Title", "Author / Editor", "ISBN / ISSN", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    /**
     * Creates the catalogue screen.
     *
     * @param services all services of the program
     * @param user     the logged-in user
     */
    public CataloguePanel(LibraryServices services, User user) {
        super(new BorderLayout(5, 5));
        this.services = services;
        this.user = user;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Search bar at the top
        JButton searchButton = new JButton("Search");
        JButton showAllButton = new JButton("Show all");
        JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchBar.add(new JLabel("Search by:"));
        searchBar.add(searchByBox);
        searchBar.add(keywordField);
        searchBar.add(searchButton);
        searchBar.add(showAllButton);
        add(searchBar, BorderLayout.NORTH);

        // Results table in the middle
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);   // click a column header to sort
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Bottom: number of results and, for librarians only, the edit buttons
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(resultLabel, BorderLayout.WEST);
        if (user.canManageLibrary()) {
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            buttons.add(createButton("Add book", "Ctrl+B",
                    KeyStroke.getKeyStroke(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK), () -> addItem(true)));
            buttons.add(createButton("Add journal", "Ctrl+J",
                    KeyStroke.getKeyStroke(KeyEvent.VK_J, InputEvent.CTRL_DOWN_MASK), () -> addItem(false)));
            buttons.add(createButton("Edit", "Ctrl+E",
                    KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK), this::editItem));
            buttons.add(createButton("Remove", "Delete",
                    KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::removeItem));
            buttons.add(createButton("Mark unavailable / available", "Ctrl+X",
                    KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK), this::toggleUnavailable));
            bottom.add(buttons, BorderLayout.EAST);
        }
        add(bottom, BorderLayout.SOUTH);

        searchButton.addActionListener(e -> refresh());
        keywordField.addActionListener(e -> refresh());   // Enter key also searches
        showAllButton.addActionListener(e -> {
            keywordField.setText("");
            refresh();
        });

        refresh();
    }

    /**
     * Runs the search again and shows the results in the table.
     */
    @Override
    public void refresh() {
        SearchBy searchBy = SearchBy.values()[searchByBox.getSelectedIndex()];
        List<LibraryItem> results = services.getCatalogue().search(searchBy, keywordField.getText());
        model.setRowCount(0);   // empty the table
        for (LibraryItem item : results) {
            model.addRow(new Object[] {
                item.getItemId(), item.getType(), item.getTitle(), item.getCreator(),
                item.getStandardNumber(), item.getStatus()
            });
        }
        resultLabel.setText(results.size() + " item(s) found.");
    }

    // Creates a button with its shortcut written in small letters under the text,
    // and connects the same action to the keyboard shortcut.
    private JButton createButton(String text, String shortcutText, KeyStroke key, Runnable action) {
        JButton button = new JButton("<html><center>" + text + "<br><font size='2'>" + shortcutText
                + "</font></center></html>");
        button.setToolTipText(text + " (" + shortcutText + ")");
        button.addActionListener(e -> action.run());

        Action shortcutAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        };

        // WHEN_IN_FOCUSED_WINDOW: the shortcut works anywhere in this window
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, text);
        getActionMap().put(text, shortcutAction);

        // The table has its own shortcuts (e.g. Ctrl+X = cut) that win when the table
        // is selected, so we also put our shortcut on the table itself to replace them.
        table.getInputMap(JComponent.WHEN_FOCUSED).put(key, text);
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(key, text);
        table.getActionMap().put(text, shortcutAction);
        return button;
    }

    private void addItem(boolean isBook) {
        String[] values = showItemForm(isBook ? "Add book" : "Add journal", isBook, "", "", "");
        if (values == null) {
            return;   // user pressed Cancel
        }
        try {
            if (isBook) {
                services.getCatalogue().addBook(user, values[0], values[1], values[2]);
            } else {
                services.getCatalogue().addJournal(user, values[0], values[1], values[2]);
            }
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void editItem() {
        String itemId = getSelectedItemId();
        if (itemId == null) {
            return;
        }
        LibraryItem item = services.getRepository().findItem(itemId);
        boolean isBook = item instanceof Book;
        String[] values = showItemForm("Edit " + itemId, isBook,
                item.getTitle(), item.getCreator(), item.getStandardNumber());
        if (values == null) {
            return;
        }
        try {
            services.getCatalogue().editItem(user, itemId, values[0], values[1], values[2]);
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void removeItem() {
        String itemId = getSelectedItemId();
        if (itemId == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Remove item " + itemId + "?",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            services.getCatalogue().removeItem(user, itemId);
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    // Switches the selected item between Unavailable and Available
    private void toggleUnavailable() {
        String itemId = getSelectedItemId();
        if (itemId == null) {
            return;
        }
        LibraryItem item = services.getRepository().findItem(itemId);
        try {
            services.getCatalogue().setUnavailable(user, itemId, !item.isOutOfService());
            refresh();
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    // Shows a small form for a book or a journal. Returns null if the user pressed Cancel.
    private String[] showItemForm(String title, boolean isBook, String itemTitle, String creator, String number) {
        JTextField titleField = new JTextField(itemTitle, 25);
        JTextField creatorField = new JTextField(creator, 25);
        JTextField numberField = new JTextField(number, 25);

        JPanel form = new JPanel(new GridLayout(0, 2, 5, 5));
        form.add(new JLabel("Title:"));
        form.add(titleField);
        form.add(new JLabel(isBook ? "Author:" : "Editor:"));
        form.add(creatorField);
        form.add(new JLabel(isBook ? "ISBN (10 or 13 digits):" : "ISSN (e.g. 2049-7318):"));
        form.add(numberField);

        int answer = JOptionPane.showConfirmDialog(this, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }
        return new String[] {titleField.getText(), creatorField.getText(), numberField.getText()};
    }

    // Returns the ID in the selected row, or null (with a message) if nothing is selected
    private String getSelectedItemId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select an item first.");
            return null;
        }
        // The table can be sorted, so convert the row number back to the model's order
        return (String) model.getValueAt(table.convertRowIndexToModel(row), 0);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }
}