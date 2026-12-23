package metlibrary;

import java.io.IOException;
import java.nio.file.Paths;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import metlibrary.gui.LoginFrame;
import metlibrary.service.LibraryServices;

/**
 * Starting point of the Met-Library application.
 */
public class MetLibraryApp {

    // The program starts from main(), so no MetLibraryApp objects are needed
    private MetLibraryApp() {
    }

    /**
     * Loads the data and opens the login window.
     *
     * @param args command-line arguments (not used)
     */
    public static void main(String[] args) {
        LibraryServices services = new LibraryServices(Paths.get("data"));
        try {
            services.start();
        } catch (IOException | RuntimeException e) {
            // IOException = file cannot be read; RuntimeException = a line in a file has wrong data.
            // We stop here and do NOT save, so the files are not overwritten with empty data.
            JOptionPane.showMessageDialog(null, "Could not load the data files:\n" + e.getMessage(),
                    "Met-Library", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Save everything when the program closes
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                services.save();
            } catch (IOException e) {
                System.err.println("Could not save the data: " + e.getMessage());
            }
        }));

        // Swing windows must be created on the GUI thread (Event Dispatch Thread)
        SwingUtilities.invokeLater(() -> new LoginFrame(services).setVisible(true));
    }
}