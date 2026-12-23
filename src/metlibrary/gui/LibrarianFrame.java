package metlibrary.gui;

import java.awt.Component;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;

import metlibrary.model.User;
import metlibrary.service.LibraryServices;

/**
 * Main window for librarians. Each task has its own tab.
 */
public class LibrarianFrame extends JFrame {

    /**
     * Creates the librarian window.
     *
     * @param services  all services of the program
     * @param librarian the logged-in librarian
     */
    public LibrarianFrame(LibraryServices services, User librarian) {
        super("Met-Library - Librarian: " + librarian.getFullName());
        setIconImages(AppIcon.images());   // book icon in the title bar and taskbar
        setDefaultCloseOperation(EXIT_ON_CLOSE);   // closing this window ends the program (data is saved)

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Catalogue", new CataloguePanel(services, librarian));
        tabs.addTab("Members", new MembersPanel(services, librarian));
        tabs.addTab("Loans", new LoansPanel(services, librarian));
        tabs.addTab("Overdue report", new ReportPanel(services));

        // When the user switches tab, reload that tab so it shows the latest data
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof Refreshable screen) {
                screen.refresh();
            }
        });

        add(tabs);
        setSize(1050, 600);
        setLocationRelativeTo(null);
    }
}