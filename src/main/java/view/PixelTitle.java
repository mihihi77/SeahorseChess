package view;

import javax.swing.*;
import java.awt.*;

/** A line of text in font.png, centered in its component. */
final class PixelTitle extends JComponent {

    private final String text;
    private final int size;
    private final Color[] letterColors;

    PixelTitle(String text, int size, Color... letterColors) {
        this.text = text;
        this.size = size;
        this.letterColors = (letterColors.length == 0) ? new Color[]{Color.WHITE} : letterColors;
        setOpaque(false);
        setPreferredSize(new Dimension(PixelFont.getInstance().width(size, text) + 20, size + 24));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        PixelFont font = PixelFont.getInstance();
        int x = (getWidth() - font.width(size, text)) / 2;
        int midY = getHeight() / 2;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            font.draw(g2d, ch, x, midY, size, letterColors[i % letterColors.length]);
            x += font.width(size, ch);
        }
        g2d.dispose();
    }
}
