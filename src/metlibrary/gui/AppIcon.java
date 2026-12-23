package metlibrary.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the book icon shown in the title bar and the taskbar of every window.
 * The icon is drawn with code, so the program needs no image files.
 */
public final class AppIcon {

    private static final Color COVER = new Color(0, 73, 111);
    private static final Color COVER_EDGE = new Color(0, 45, 70);
    private static final Color PAGES = new Color(245, 240, 225);
    private static final Color BOOKMARK = new Color(210, 40, 40);

    private AppIcon() {
        // utility class: no objects needed
    }

    /**
     * Returns the book icon in several sizes. Windows picks the best size
     * for the title bar (small) and the taskbar (bigger).
     *
     * @return the icon in sizes 16, 24, 32, 48 and 64 pixels
     */
    public static List<Image> images() {
        List<Image> images = new ArrayList<>();
        for (int size : new int[] {16, 24, 32, 48, 64}) {
            images.add(draw(size));
        }
        return images;
    }

    // Draws a closed book seen from the front: pages on the right, a cover, a spine and a bookmark
    private static BufferedImage draw(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size / 64.0, size / 64.0);   // draw on a 64 x 64 grid and scale to the real size

        // Pages (a little to the right of and below the cover)
        g.setColor(PAGES);
        g.fill(new RoundRectangle2D.Double(16, 8, 40, 52, 6, 6));
        g.setColor(new Color(190, 180, 160));
        g.setStroke(new BasicStroke(1.5f));
        for (int y = 14; y <= 54; y += 5) {
            g.drawLine(50, y, 55, y);   // page lines on the edge
        }

        // Cover
        g.setColor(COVER);
        g.fill(new RoundRectangle2D.Double(8, 4, 42, 52, 8, 8));
        g.setColor(COVER_EDGE);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new RoundRectangle2D.Double(8, 4, 42, 52, 8, 8));

        // Spine
        g.setColor(COVER_EDGE);
        g.fillRect(8, 6, 7, 48);

        // Title label on the cover
        g.setColor(PAGES);
        g.fill(new RoundRectangle2D.Double(20, 14, 24, 8, 3, 3));
        g.fillRect(22, 26, 20, 3);

        // Bookmark ribbon hanging from the top
        Path2D ribbon = new Path2D.Double();
        ribbon.moveTo(36, 4);
        ribbon.lineTo(44, 4);
        ribbon.lineTo(44, 40);
        ribbon.lineTo(40, 35);
        ribbon.lineTo(36, 40);
        ribbon.closePath();
        g.setColor(BOOKMARK);
        g.fill(ribbon);

        g.dispose();
        return image;
    }
}
