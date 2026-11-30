package view;

import javax.swing.*;
import java.awt.*;

/** A line of text in the KA1 pixel font (ASCII only), centered in its component. */
final class PixelTitle extends JComponent {

    private final String text;
    private final int size;
    private final Color[] letterColors;

    /** letterColors: one color per letter (reused if shorter); a single color paints it all. */
    PixelTitle(String text, int size, Color... letterColors) {
        this.text = text;
        this.size = size;
        this.letterColors = (letterColors.length == 0) ? new Color[]{Color.WHITE} : letterColors;
        setOpaque(false);
        setPreferredSize(new Dimension(UiFont.width(UiFont.Face.KA1, size, text) + 20, size + 24));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        int x = (getWidth() - UiFont.width(UiFont.Face.KA1, size, text)) / 2;
        int midY = getHeight() / 2;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            UiFont.draw(g2d, UiFont.Face.KA1, size, ch, x, midY, letterColors[i % letterColors.length]);
            x += UiFont.width(UiFont.Face.KA1, size, ch);
        }
        g2d.dispose();
    }
}
