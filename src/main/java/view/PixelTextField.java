package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/** A single-line text field that renders its text with the pixel font. */
public class PixelTextField extends JPanel {

    private static final int DEFAULT_W = 480;
    private static final int DEFAULT_H = 64;
    private static final int BLINK_MS = 500;
    private static final int PADDING_X = 16;
    private static final int BORDER_INSET = 2;
    private static final int CURSOR_GAP = 4;

    private static final Color FIELD_BG = new Color(20, 28, 48);
    private static final Color BORDER_IDLE = new Color(90, 110, 150);
    private static final String PLACEHOLDER = "enter name";
    private static final int TEXT_SIZE = 32;                   // ARCADECLASSIC

    private final StringBuilder text = new StringBuilder();
    private final int maxLength;
    private final Timer blinkTimer;

    private boolean focused = false;
    private boolean showCursor = true;

    public PixelTextField(int maxLength) {
        this.maxLength = maxLength;
        setPreferredSize(new Dimension(DEFAULT_W, DEFAULT_H));
        setBackground(FIELD_BG);
        setFocusable(true);

        blinkTimer = new Timer(BLINK_MS, e -> {
            if (focused) {
                showCursor = !showCursor;
                repaint();
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
            }
        });

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focused = true;
                showCursor = true;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                focused = false;
                showCursor = false;
                repaint();
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                handleTyped(Character.toLowerCase(e.getKeyChar()));
            }
        });
    }

    // The blink timer only runs while the field is on screen, so removed fields don't leak timers.
    @Override
    public void addNotify() {
        super.addNotify();
        blinkTimer.start();
    }

    @Override
    public void removeNotify() {
        blinkTimer.stop();
        super.removeNotify();
    }

    public String getText() {
        return text.toString().trim();
    }

    private void handleTyped(char c) {
        if (c == '\b' || c == 127) {                              // backspace / delete (macOS sends 127)
            if (text.length() > 0) text.deleteCharAt(text.length() - 1);
        } else if (text.length() < maxLength && isAllowed(c)) {
            text.append(c);
        }
        repaint();
    }

    /** Only characters ARCADECLASSIC can draw: a-z, 0-9 and space. */
    private static boolean isAllowed(char c) {
        return c == ' ' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        g2d.setColor(focused ? Theme.ACCENT : BORDER_IDLE);
        g2d.setStroke(new BasicStroke(3));
        g2d.drawRect(BORDER_INSET, BORDER_INSET, getWidth() - 2 * BORDER_INSET, getHeight() - 2 * BORDER_INSET);

        boolean showPlaceholder = text.length() == 0 && !focused;
        String display = showPlaceholder ? PLACEHOLDER : text.toString();
        Color textColor = showPlaceholder ? Color.GRAY : Color.WHITE;

        int midY = getHeight() / 2;
        UiFont.draw(g2d, UiFont.Face.ARCADE, TEXT_SIZE, display, PADDING_X, midY, textColor);

        if (focused && showCursor) {
            int cursorX = PADDING_X + UiFont.width(UiFont.Face.ARCADE, TEXT_SIZE, text.toString()) + CURSOR_GAP;
            int cursorH = UiFont.capHeight(UiFont.Face.ARCADE, TEXT_SIZE) + 12;
            g2d.setColor(Color.WHITE);
            g2d.fillRect(cursorX, midY - cursorH / 2, 4, cursorH);
        }
    }
}