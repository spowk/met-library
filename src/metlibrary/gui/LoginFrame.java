package metlibrary.gui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import metlibrary.model.StudentMember;
import metlibrary.model.User;
import metlibrary.service.LibraryServices;

/**
 * The login window. It checks the username and password and opens
 * the right window for a librarian or a student.
 */
public class LoginFrame extends JFrame {

    private final LibraryServices services;
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JButton loginButton = new JButton("Log in");
    private final JLabel messageLabel = new JLabel(" ");

    /**
     * Creates the login window.
     *
     * @param services all services of the program
     */
    public LoginFrame(LibraryServices services) {
        super("Met-Library - Log in");
        setIconImages(AppIcon.images());   // book icon in the title bar and taskbar
        this.services = services;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0;
        c.gridy = 0;
        panel.add(new JLabel("Username:"), c);
        c.gridx = 1;
        panel.add(usernameField, c);

        c.gridx = 0;
        c.gridy = 1;
        panel.add(new JLabel("Password:"), c);
        c.gridx = 1;
        panel.add(passwordField, c);

        c.gridx = 1;
        c.gridy = 2;
        panel.add(loginButton, c);

        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 2;
        panel.add(messageLabel, c);

        add(panel);
        loginButton.addActionListener(e -> login());
        getRootPane().setDefaultButton(loginButton);   // Enter key presses "Log in"
        pack();
        setLocationRelativeTo(null);                   // centre of the screen
    }

    // Checking the password is slow on purpose (PBKDF2), so it runs in the background
    // with a SwingWorker. This way the window does not freeze.
    private void login() {
        String username = usernameField.getText();
        char[] password = passwordField.getPassword();
        loginButton.setEnabled(false);
        showMessage("Checking...");

        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() {
                return services.getAuth().login(username, password);   // background thread
            }

            @Override
            protected void done() {                                    // back on the GUI thread
                loginButton.setEnabled(true);
                showMessage(" ");
                try {
                    User user = get();
                    openMainWindow(user);
                } catch (Exception ex) {
                    // get() wraps the real error; a SecurityException carries the reason for the refusal
                    Throwable cause = ex.getCause();
                    showMessage(cause instanceof SecurityException ? cause.getMessage() : "Log in failed.");
                    passwordField.setText("");
                }
            }
        }.execute();
    }

    // Shows a message under the button; long messages wrap onto more lines
    private void showMessage(String text) {
        messageLabel.setText("<html><div style='width:230px'>" + text + "</div></html>");
        pack();
    }

    // Polymorphism: we ask the user object what it can do instead of checking its class
    private void openMainWindow(User user) {
        if (user.canManageLibrary()) {
            new LibrarianFrame(services, user).setVisible(true);
        } else {
            new StudentFrame(services, (StudentMember) user).setVisible(true);
        }
        dispose();   // close the login window
    }
}