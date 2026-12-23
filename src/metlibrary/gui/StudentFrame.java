package metlibrary.gui;

import java.awt.Component;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;

import metlibrary.model.StudentMember;
import metlibrary.service.LibraryServices;

/**
 * Main window for students. Students can only search the catalogue
 * and see their own account (read-only).
 */
public class StudentFrame extends JFrame {

    /**
     * Creates the student window.
     *
     * @param services all services of the program
     * @param student  the logged-in student
     */
    public StudentFrame(LibraryServices services, StudentMember student) {
        super("Met-Library - Student: " + student.getFullName());
        setIconImages(AppIcon.images());   // book icon in the title bar and taskbar
        setDefaultCloseOperation(EXIT_ON_CLOSE);   // closing this window ends the program (data is saved)

        JTabbedPane tabs = new JTabbedPane();
        // The same catalogue screen as the librarian's; it hides the edit buttons by itself
        // because canManageLibrary() is false for a student
        tabs.addTab("Search", new CataloguePanel(services, student));
        tabs.addTab("My account", new MyAccountPanel(services, student));

        // When the user switches tab, reload that tab so it shows the latest data
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof Refreshable screen) {
                screen.refresh();
            }
        });

        add(tabs);
        setSize(900, 550);
        setLocationRelativeTo(null);
    }
}