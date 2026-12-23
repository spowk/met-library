package metlibrary.gui;

/**
 * A screen that can reload its data, for example after something has changed.
 */
public interface Refreshable {

    /**
     * Reloads the data shown on the screen.
     */
    void refresh();
}