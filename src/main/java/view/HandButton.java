package view;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Area;

/**
 * Pixel button with stair-stepped corners whose label is drawn with the hand-written pixel font
 * (font.png). Use setSelected(true) to highlight it (for example the active tab).
 */
public class HandButton extends JButton {

    private static final int BLOCK = 4;
    private static final int BORDER = 6;

    private String label;
    private final int scale;               // 1 = 32 px letters, 2 = 64 px letters
    private final Color borderColor;
    private final Color fillColor;
    private final Color textColor;

    public HandButton(String label, int x, int y, int w, int h, int scale,
                      Color borderColor, Color fillColor, Color textColor) {
        this.label = label;
        this.scale = scale;
        this.borderColor = borderColor;
        this.fillColor = fillColor;
        this.textColor = textColor;
        setBounds(x, y, w, h);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setFocusable(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public void setLabel(String label) {
        this.label = label;
        repaint();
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

        Color border = isSelected() ? Theme.ACCENT : borderColor;
        Color fill = fillColor;
        if (!enabled) {
            border = grey(border);
            fill = grey(fill);
        } else if (hover) {
            fill = lighten(fill, 0.25f);
        }

        Area outer = PixelRoundButton.roundArea(0, 0, w, h, BLOCK);
        Area inner = PixelRoundButton.roundArea(BORDER, BORDER, w - 2 * BORDER, h - 2 * BORDER, BLOCK / 2);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g2d.setColor(border);
        g2d.fill(ring);
        g2d.setColor(fill);
        g2d.fill(inner);

        int cell = 32 * scale;
        int textY = (h - cell) / 2 + 4 * scale + (pressed ? 3 : 0);
        PixelFont.getInstance().drawCenteredText(g2d, label, w / 2, textY, scale,
                -14 * scale, 14 * scale, enabled ? textColor : grey(textColor));
        g2d.dispose();
    }

    private static Color grey(Color c) {
        int v = (int) (c.getRed() * 0.3 + c.getGreen() * 0.59 + c.getBlue() * 0.11);
        return new Color((c.getRed() + 2 * v) / 3, (c.getGreen() + 2 * v) / 3, (c.getBlue() + 2 * v) / 3, c.getAlpha());
    }

    private static Color lighten(Color c, float a) {
        return new Color(c.getRed() + (int) ((255 - c.getRed()) * a),
                c.getGreen() + (int) ((255 - c.getGreen()) * a),
                c.getBlue() + (int) ((255 - c.getBlue()) * a), c.getAlpha());
    }
}
