package view;

import javax.swing.*;
import java.awt.*;

/**
 * A pixel-style rounded button with a centered font.png label.
 *
 * Normal   = flat, muted yellow border.
 * Hover    = brighter yellow border.
 * Selected = bold bright yellow border, lighter fill, dark bottom edge for depth.
 * Disabled = dimmed.
 */
public class PixelButton extends JButton {

    private static final int U = 3;        // one "pixel" of corner rounding
    private static final int BORDER = 3;   // border thickness (flat)
    private static final int BORDER_SEL = 4; // border thickness (selected)

    private static final Color FILL_DISABLED = new Color(18, 24, 38);
    private static final Color FILL_SELECTED = new Color(38, 66, 112);
    private static final Color FILL_NORMAL = new Color(22, 36, 64);

    private static final Color YELLOW = new Color(255, 196, 30);
    private static final Color YELLOW_DARK = new Color(190, 120, 0);
    private static final Color YELLOW_MUTED = new Color(200, 155, 40);
    private static final Color BORDER_DISABLED = new Color(70, 70, 80);

    private final String label;

    public PixelButton(String label, int x, int y, int w, int h) {
        this.label = label;
        setBounds(x, y, w, h);
        setOpaque(false);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    // Q&A 04 - PixelButton inherits JButton behavior and overrides its painting.
    // Swing calls this override to draw a PixelButton.
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();

        // no antialiasing to keep the crisp pixel look
        g2d.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_OFF
        );

        int w = getWidth();
        int h = getHeight();

        boolean enabled = isEnabled();
        boolean selected = isSelected() && enabled;
        boolean hover = getModel().isRollover() && enabled;

        int contentH = h; // height of the face (without the depth edge)

        if (selected) {
            contentH = h - U;

            // dark bottom layer = depth
            fillPixelRounded(g2d, 0, 0, w, h, U, YELLOW_DARK);

            // bright yellow border
            fillPixelRounded(g2d, 0, 0, w, contentH, U, YELLOW);

            // lighter fill inside
            fillPixelRounded(
                    g2d,
                    BORDER_SEL, BORDER_SEL,
                    w - 2 * BORDER_SEL, contentH - 2 * BORDER_SEL,
                    2, FILL_SELECTED
            );

        } else {
            Color border = !enabled ? BORDER_DISABLED
                    : hover ? YELLOW
                    : YELLOW_MUTED;

            fillPixelRounded(g2d, 0, 0, w, h, U, border);

            fillPixelRounded(
                    g2d,
                    BORDER, BORDER,
                    w - 2 * BORDER, h - 2 * BORDER,
                    2, enabled ? FILL_NORMAL : FILL_DISABLED
            );
        }

        PixelFont font = PixelFont.getInstance();
        int size = font.fit(label, w - 40, 44, 16);
        font.drawCentered(g2d, label, w / 2, contentH / 2, size, Color.WHITE);

        g2d.dispose();
    }

    /** Pixel-style rounded rectangle (2 steps per corner). */
    private static void fillPixelRounded(
            Graphics2D g2d, int x, int y, int w, int h, int u, Color c
    ) {
        g2d.setColor(c);
        g2d.fillRect(x + 2 * u, y, w - 4 * u, h);
        g2d.fillRect(x + u, y + u, w - 2 * u, h - 2 * u);
        g2d.fillRect(x, y + 2 * u, w, h - 4 * u);
    }
}