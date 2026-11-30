package view;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Area;

/**
 * A pixel-art button with stair-stepped rounded corners: solid outer border,
 * a lighter (slightly see-through) fill and a pixel-font label.
 */
public class PixelRoundButton extends JButton {

    static final int BLOCK = 4;          // size of one "pixel" of the corner steps
    private static final int BORDER = 8; // border thickness

    private final String label;
    private final Color borderColor;
    private final Color fillColor;       // may be translucent
    private final Color textColor;
    private final int fontSize;          // biggest size the label may use (it shrinks to fit the button)

    public PixelRoundButton(String label, int x, int y, int w, int h,
                            Color borderColor, Color fillColor, Color textColor) {
        this(label, x, y, w, h, borderColor, fillColor, textColor, 44);
    }

    public PixelRoundButton(String label, int x, int y, int w, int h,
                            Color borderColor, Color fillColor, Color textColor, int fontSize) {
        this.fontSize = fontSize;
        this.label = label;
        this.borderColor = borderColor;
        this.fillColor = fillColor;
        this.textColor = textColor;
        setBounds(x, y, w, h);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** Rectangle whose corners are cut in three pixel steps (insets 2, 1, 0 blocks). */
    static Area roundArea(int x, int y, int w, int h, int b) {
        Area a = new Area(new Rectangle(x + 2 * b, y, w - 4 * b, h));
        a.add(new Area(new Rectangle(x + b, y + b, w - 2 * b, h - 2 * b)));
        a.add(new Area(new Rectangle(x, y + 2 * b, w, h - 4 * b)));
        return a;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        int w = getWidth();
        int h = getHeight();
        boolean enabled = isEnabled();
        boolean hover = enabled && getModel().isRollover();
        boolean pressed = enabled && getModel().isPressed();

        Color border = enabled ? borderColor : gray(borderColor);
        Color fill = enabled ? fillColor : gray(fillColor);
        if (isSelected()) {                       // used by tab buttons
            border = Theme.ACCENT;
            fill = lighten(fill, 0.35f);
        }
        if (hover) fill = lighten(fill, 0.25f);

        Area outer = roundArea(0, 0, w, h, BLOCK);
        Area inner = roundArea(BORDER, BORDER, w - 2 * BORDER, h - 2 * BORDER, BLOCK / 2);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g2d.setColor(border);
        g2d.fill(ring);

        g2d.setColor(fill);
        g2d.fill(inner);

        // one-row highlight along the top edge of the fill
        g2d.setColor(new Color(255, 255, 255, enabled ? 90 : 40));
        g2d.fillRect(BORDER + 2 * BLOCK, BORDER, w - 2 * BORDER - 4 * BLOCK, BLOCK / 2 + 1);

        Color text = enabled ? textColor : gray(textColor);
        int midY = h / 2 + (pressed ? 3 : 0);
        if (hasNonAscii(label)) {
            // Vietnamese letters do not exist in the pixel font: use the system font
            int size = Math.max(16, Math.min(26, fontSize / 2));
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setFont(UiKit.bold(size));
            FontMetrics fm = g2d.getFontMetrics();
            g2d.setColor(text);
            g2d.drawString(label, (w - fm.stringWidth(label)) / 2, midY + (fm.getAscent() - fm.getDescent()) / 2);
        } else {
            int size = UiFont.fit(UiFont.Face.KA1, label, w - 2 * BORDER - 16, fontSize, 16);
            UiFont.drawCentered(g2d, UiFont.Face.KA1, size, label, w / 2, midY, text);
        }
        g2d.dispose();
    }

    private static boolean hasNonAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) > 126) return true;
        }
        return false;
    }

    private static Color gray(Color c) {
        int grey = (int) (c.getRed() * 0.3 + c.getGreen() * 0.59 + c.getBlue() * 0.11);
        int r = (c.getRed() + grey * 2) / 3;
        int gg = (c.getGreen() + grey * 2) / 3;
        int b = (c.getBlue() + grey * 2) / 3;
        return new Color(r, gg, b, c.getAlpha());
    }

    private static Color lighten(Color c, float amount) {
        int r = c.getRed() + (int) ((255 - c.getRed()) * amount);
        int gg = c.getGreen() + (int) ((255 - c.getGreen()) * amount);
        int b = c.getBlue() + (int) ((255 - c.getBlue()) * amount);
        return new Color(r, gg, b, c.getAlpha());
    }
}
