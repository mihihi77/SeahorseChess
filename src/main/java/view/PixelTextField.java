package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/** A single-line text field that renders its text with font.png. */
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
    private static final int TEXT_SIZE = 32;

    private final StringBuilder text = new StringBuilder();
    private final int maxLength;
    private final Timer blinkTimer;

    private boolean focused = false;
    private boolean showCursor = true;
    private boolean editable = true;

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
                // Locked fields cannot be edited (e.g.: host name)
                if (editable) {
                    requestFocusInWindow();
                }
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
                // Locked fields cannot be edited
                if (editable) {
                    handleTyped(Character.toLowerCase(e.getKeyChar()));
                }
            }
        });
    }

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
        if (c == '\b' || c == 127) {
            if (text.length() > 0) text.deleteCharAt(text.length() - 1);
        } else if (text.length() < maxLength && isAllowed(c)) {
            text.append(c);
        }
        repaint();
    }

    private static boolean isAllowed(char c) {
        return c == ' ' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    public void setText(String value) {
        this.text.setLength(0);
        if (value != null) {
            for (int i = 0; i < value.length() && this.text.length() < maxLength; i++) {
                char c = Character.toLowerCase(value.charAt(i));
                if (isAllowed(c)) {
                    this.text.append(c);
                }
            }
        }
        repaint();
    }

    public void setEditable(boolean editable) {
        this.editable = editable;
        setFocusable(editable);
        if (!editable) {
            focused = false;
            showCursor = false;
        }
        setBackground(editable ? FIELD_BG : new Color(16, 44, 56));
        repaint();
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

        PixelFont font = PixelFont.getInstance();
        int midY = getHeight() / 2;
        font.draw(g2d, display, PADDING_X, midY, TEXT_SIZE, textColor);

        if (focused && showCursor) {
            int cursorX = PADDING_X + font.width(TEXT_SIZE, text.toString()) + CURSOR_GAP;
            int cursorH = font.glyphHeight(TEXT_SIZE) + 12;
            g2d.setColor(Color.WHITE);
            g2d.fillRect(cursorX, midY - cursorH / 2, 4, cursorH);
        }
    }
}
