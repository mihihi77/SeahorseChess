package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Locale;

/**
 * A single-line text field that renders its text with the pixel font.
 * Can also act as a password field (setMasked) and fire a callback on Enter (setOnEnter).
 */
public class PixelTextField extends JPanel {

    private static final int DEFAULT_W = 480;
    private static final int DEFAULT_H = 64;
    private static final int BLINK_MS = 500;
    private static final int PADDING_X = 16;
    private static final int BORDER_INSET = 2;
    private static final int CURSOR_GAP = 4;

    private static final Color FIELD_BG = new Color(20, 28, 48);
    private static final Color BORDER_IDLE = new Color(90, 110, 150);
    private static final String DEFAULT_PLACEHOLDER = "enter name...";

    private final StringBuilder text = new StringBuilder();
    private final int maxLength;
    private final Timer blinkTimer;

    private String placeholder = DEFAULT_PLACEHOLDER;
    private boolean masked = false;
    private Runnable onEnter;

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
                char raw = e.getKeyChar();
                if (raw == '\n' || raw == '\r') {
                    if (onEnter != null) onEnter.run();
                    return;
                }
                handleTyped(Character.toLowerCase(raw));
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

    public void clear() {
        text.setLength(0);
        repaint();
    }

    /** Text shown (in gray) while the field is empty and not focused. */
    public void setPlaceholder(String placeholder) {
        this.placeholder = (placeholder != null) ? placeholder : "";
        repaint();
    }

    /** When true the typed characters are drawn as pixel squares (password field). */
    public void setMasked(boolean masked) {
        this.masked = masked;
        repaint();
    }

    /** Called when the player presses Enter inside the field. */
    public void setOnEnter(Runnable onEnter) {
        this.onEnter = onEnter;
    }

    private void handleTyped(char c) {
        if (c == '\b') {
            if (!text.isEmpty()) text.deleteCharAt(text.length() - 1);
        } else if (text.length() < maxLength && isAllowed(c)) {
            text.append(c);
        }
        repaint();
    }

    /** Only characters the pixel font can actually draw are accepted. */
    private static boolean isAllowed(char c) {
        if (c == ' ') return true;
        boolean validShape = Character.isLetterOrDigit(c) || c == '-' || c == '_';
        return validShape && PixelFont.getInstance().supports(c);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        g2d.setColor(focused ? Theme.ACCENT : BORDER_IDLE);
        g2d.setStroke(new BasicStroke(3));
        g2d.drawRect(BORDER_INSET, BORDER_INSET, getWidth() - 2 * BORDER_INSET, getHeight() - 2 * BORDER_INSET);

        boolean showPlaceholder = text.isEmpty() && !focused;

        PixelFont font = PixelFont.getInstance();
        int scale = (getHeight() >= 56) ? 2 : 1;
        int spacing = (scale == 2) ? -25 : -14;
        int textY = Math.max(4, (getHeight() - 32 * scale) / 2);

        int cursorX;
        if (showPlaceholder) {
            font.drawText(g2d, placeholder, PADDING_X, textY, scale, spacing, Color.GRAY);
            cursorX = PADDING_X + CURSOR_GAP;
        } else if (masked) {
            int step = 32 * scale + spacing;
            int dot = 10 * scale;
            int centerY = textY + 16 * scale;
            g2d.setColor(Color.WHITE);
            for (int i = 0; i < text.length(); i++) {
                g2d.fillRect(PADDING_X + i * step, centerY - dot / 2, dot, dot);
            }
            cursorX = PADDING_X + text.length() * step + CURSOR_GAP;
        } else {
            font.drawText(g2d, text.toString(), PADDING_X, textY, scale, spacing, Color.WHITE);
            cursorX = PADDING_X + font.getTextWidth(text.toString(), scale, spacing) + CURSOR_GAP;
        }

        if (focused && showCursor) {
            g2d.setColor(Color.WHITE);
            g2d.fillRect(cursorX, textY + 6, 4, 24 * scale);
        }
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
}