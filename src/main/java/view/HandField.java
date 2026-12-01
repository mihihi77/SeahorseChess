package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * Single-line input drawn with the hand-written pixel font.
 * A masked field (password) draws squares instead of letters and keeps the real characters,
 * including capital letters and symbols. A normal field only takes a-z and 0-9 (the font has no more).
 */
public class HandField extends JPanel {

    private static final int BLINK_MS = 500;
    private static final int PADDING_X = 14;
    private static final Color BG = Color.WHITE;
    private static final Color BORDER_IDLE = new Color(70, 80, 105);
    private static final Color TEXT = new Color(24, 26, 36);

    private final StringBuilder text = new StringBuilder();
    private final boolean masked;
    private final int maxLength;
    private final Timer blinkTimer;
    private Runnable onEnter = () -> { };
    private java.util.function.IntConsumer onTab = dir -> { };   // +1 next field, -1 previous

    private boolean focused = false;
    private boolean showCursor = true;

    public HandField(boolean masked, int maxLength) {
        this.masked = masked;
        this.maxLength = maxLength;
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);       // so Tab reaches our own key listener
        setOpaque(false);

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
                repaint();
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_TAB) {
                    onTab.accept(e.isShiftDown() ? -1 : 1);
                    e.consume();
                }
            }

            @Override
            public void keyTyped(KeyEvent e) {
                handleTyped(e.getKeyChar());
                e.consume();
            }
        });
    }

    public void setOnEnter(Runnable r) { this.onEnter = r; }

    public void setOnTab(java.util.function.IntConsumer c) { this.onTab = c; }

    public String getText() { return text.toString(); }

    public void setText(String value) {
        text.setLength(0);
        if (value != null) {
            for (char c : value.toCharArray()) {
                if (isAllowed(masked ? c : Character.toLowerCase(c)) && text.length() < maxLength) {
                    text.append(masked ? c : Character.toLowerCase(c));
                }
            }
        }
        repaint();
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

    private void handleTyped(char c) {
        if (c == '\n' || c == '\r') {
            onEnter.run();
            return;
        }
        if (c == '\b' || c == 127) {
            if (text.length() > 0) text.deleteCharAt(text.length() - 1);
        } else if (c == '\t') {
            return;
        } else {
            char ch = masked ? c : Character.toLowerCase(c);
            if (text.length() < maxLength && isAllowed(ch)) text.append(ch);
        }
        showCursor = true;
        repaint();
    }

    private boolean isAllowed(char c) {
        if (masked) return c >= 33 && c <= 126;                          // any visible ASCII, no spaces
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int w = getWidth();
        int h = getHeight();

        g2d.setColor(focused ? Theme.ACCENT : BORDER_IDLE);
        g2d.fillRect(0, 0, w, h);
        g2d.setColor(BG);
        g2d.fillRect(4, 4, w - 8, h - 8);

        PixelFont font = PixelFont.getInstance();
        int textY = (h - 32) / 2 + 4;
        int cursorX;
        if (masked) {
            int sq = 12, gap = 8, x = PADDING_X;
            g2d.setColor(TEXT);
            for (int i = 0; i < text.length(); i++) {
                g2d.fillRect(x, (h - sq) / 2, sq, sq);
                x += sq + gap;
            }
            cursorX = x;
        } else {
            font.drawText(g2d, text.toString(), PADDING_X, textY, 1, -14, 14, TEXT);
            cursorX = PADDING_X + font.getTextWidth(text.toString(), 1, -14, 14) + 4;
            if (text.length() == 0) cursorX = PADDING_X;
        }
        if (focused && showCursor) {
            g2d.setColor(TEXT);
            g2d.fillRect(cursorX, (h - 28) / 2, 4, 28);
        }
        g2d.dispose();
    }
}
