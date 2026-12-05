package view;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class PixelFont {

    private static final String SHEET_NAME = "font.png";
    private static final int CELL_SIZE = 32;
    private static final int SHEET_COLS = 8;
    private static final String CHAR_ORDER =
            "abcdefgh" +
                    "ijklmnop" +
                    "qrstuvwx" +
                    "yz012345" +
                    "6789.,!?" +
                    "%@#•";

    private static final double SPACING_RATIO = -14.0 / CELL_SIZE;
    private static final double WORD_SPACING_RATIO = 14.0 / CELL_SIZE;
    private static final double MID_OFFSET_RATIO = 12.0 / CELL_SIZE;
    private static final double GLYPH_HEIGHT_RATIO = 20.0 / CELL_SIZE;

    private static PixelFont instance;

    private final int cellW;
    private final int cellH;
    private final Map<Character, BufferedImage> glyphs = new HashMap<>();
    private final Map<Integer, Map<Character, BufferedImage>> tintCache = new HashMap<>();

    public static synchronized PixelFont getInstance() {
        if (instance == null) {
            instance = new PixelFont(SHEET_NAME, CELL_SIZE, CELL_SIZE);
        }
        return instance;
    }

    public PixelFont(String imagePath, int cellW, int cellH) {
        this.cellW = cellW;
        this.cellH = cellH;
        loadFontSheet(imagePath);
    }

    public boolean supports(char c) {
        return glyphs.containsKey(Character.toLowerCase(c));
    }

    private void loadFontSheet(String path) {
        try {
            BufferedImage sheet = loadImage(path);
            for (int i = 0; i < CHAR_ORDER.length(); i++) {
                int x = (i % SHEET_COLS) * cellW;
                int y = (i / SHEET_COLS) * cellH;
                if (x + cellW <= sheet.getWidth() && y + cellH <= sheet.getHeight()) {
                    glyphs.put(CHAR_ORDER.charAt(i), sheet.getSubimage(x, y, cellW, cellH));
                }
            }
        } catch (IOException e) {
            System.err.println("Cannot load " + path + ": " + e.getMessage());
        }
    }

    private BufferedImage loadImage(String fileName) throws IOException {
        URL url = getClass().getResource("/" + fileName);
        if (url != null) return ImageIO.read(url);

        File file = new File("resources/" + fileName);
        if (file.exists()) return ImageIO.read(file);

        throw new IOException("Not found: resources/" + fileName);
    }

    /** Returns the glyph for c in the given color, or null if the font does not have it. */
    private BufferedImage glyphFor(char c, Color color) {
        BufferedImage base = glyphs.get(c);
        if (base == null || color == null || Color.WHITE.equals(color)) return base;

        return tintCache
                .computeIfAbsent(color.getRGB(), key -> new HashMap<>())
                .computeIfAbsent(c, key -> tint(base, color));
    }

    private static BufferedImage tint(BufferedImage src, Color color) {
        BufferedImage tinted = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int rgb = color.getRGB() & 0x00FFFFFF;
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int alpha = (src.getRGB(x, y) >> 24) & 0xff;
                if (alpha > 0) {
                    tinted.setRGB(x, y, (alpha << 24) | rgb);
                }
            }
        }
        return tinted;
    }

    private int defaultWordSpacing(int scale, int spacing) {
        return (cellW / 2) * scale + spacing;
    }

    private int advance(char c, int scale, int spacing, int wordSpacing) {
        if (c == ' ') return wordSpacing;
        if (!glyphs.containsKey(c)) return 0;
        return cellW * scale + spacing;
    }

    public int getTextWidth(String text, int scale, int spacing) {
        return getTextWidth(text, scale, spacing, defaultWordSpacing(scale, spacing));
    }

    public int getTextWidth(String text, int scale, int spacing, int wordSpacing) {
        if (text == null || text.isEmpty()) return 0;

        int total = 0;
        boolean lastWasGlyph = false;
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            int step = advance(c, scale, spacing, wordSpacing);
            total += step;
            if (c != ' ' && step != 0) lastWasGlyph = true;
            else if (c == ' ') lastWasGlyph = false;
        }

        return Math.max(0, lastWasGlyph ? total - spacing : total);
    }

    public void drawText(Graphics2D g2d, String text, int x, int y, int scale, int spacing, Color color) {
        drawText(g2d, text, x, y, scale, spacing, defaultWordSpacing(scale, spacing), color);
    }

    public void drawText(Graphics2D g2d, String text, int x, int y,
                         int scale, int spacing, int wordSpacing, Color color) {
        if (text == null) return;
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        int cursorX = x;
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            BufferedImage glyph = glyphFor(c, color);
            if (glyph != null) {
                g2d.drawImage(glyph, cursorX, y, cellW * scale, cellH * scale, null);
            }
            cursorX += advance(c, scale, spacing, wordSpacing);
        }
    }

    public void drawCenteredText(Graphics2D g2d, String text, int centerX, int y,
                                 int scale, int spacing, Color color) {
        drawCenteredText(g2d, text, centerX, y, scale, spacing, defaultWordSpacing(scale, spacing), color);
    }

    public void drawCenteredText(Graphics2D g2d, String text, int centerX, int y,
                                 int scale, int spacing, int wordSpacing, Color color) {
        int width = getTextWidth(text, scale, spacing, wordSpacing);
        drawText(g2d, text, centerX - width / 2, y, scale, spacing, wordSpacing, color);
    }

    // ------------------------------------------------------------------ unified pixelSize API

    public int glyphHeight(int pixelSize) {
        return Math.max(1, (int) Math.round(pixelSize * GLYPH_HEIGHT_RATIO));
    }

    public int width(int pixelSize, String text) {
        if (text == null || text.isEmpty()) return 0;
        double scale = (double) pixelSize / CELL_SIZE;
        double charStep = (CELL_SIZE + CELL_SIZE * SPACING_RATIO) * scale;
        double wordStep = (CELL_SIZE * WORD_SPACING_RATIO) * scale;
        double trailingTrim = (-CELL_SIZE * SPACING_RATIO) * scale;

        double total = 0;
        boolean lastWasGlyph = false;
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == ' ') {
                total += wordStep;
                lastWasGlyph = false;
            } else if (glyphs.containsKey(c)) {
                total += charStep;
                lastWasGlyph = true;
            }
        }
        if (lastWasGlyph) total += trailingTrim;
        return Math.max(0, (int) Math.round(total));
    }

    public int fit(String text, int maxWidth, int maxSize, int minSize) {
        for (int s = maxSize; s > minSize; s--) {
            if (width(s, text) <= maxWidth) return s;
        }
        return minSize;
    }

    /** Draws text with its left edge at x and vertical center at midY. */
    public void draw(Graphics2D g2d, String text, int x, int midY, int pixelSize, Color color) {
        if (text == null || text.isEmpty()) return;
        Graphics2D g = (Graphics2D) g2d.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        double scale = (double) pixelSize / CELL_SIZE;
        int drawW = Math.max(1, (int) Math.round(cellW * scale));
        int drawH = Math.max(1, (int) Math.round(cellH * scale));
        int topY = midY - (int) Math.round(CELL_SIZE * MID_OFFSET_RATIO * scale);

        double charStep = (CELL_SIZE + CELL_SIZE * SPACING_RATIO) * scale;
        double wordStep = (CELL_SIZE * WORD_SPACING_RATIO) * scale;
        double cursorX = x;

        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == ' ') {
                cursorX += wordStep;
                continue;
            }
            BufferedImage glyph = glyphFor(c, color);
            if (glyph != null) {
                g.drawImage(glyph, (int) Math.round(cursorX), topY, drawW, drawH, null);
                cursorX += charStep;
            }
        }
        g.dispose();
    }

    public void drawCentered(Graphics2D g2d, String text, int centerX, int midY, int pixelSize, Color color) {
        draw(g2d, text, centerX - width(pixelSize, text) / 2, midY, pixelSize, color);
    }

    public void drawOutlined(Graphics2D g2d, String text, int x, int midY, int pixelSize,
                             Color fill, Color outline, int thickness) {
        for (int dx = -thickness; dx <= thickness; dx++) {
            for (int dy = -thickness; dy <= thickness; dy++) {
                if (dx == 0 && dy == 0) continue;
                draw(g2d, text, x + dx, midY + dy, pixelSize, outline);
            }
        }
        draw(g2d, text, x, midY, pixelSize, fill);
    }

    public void drawCenteredOutlined(Graphics2D g2d, String text, int centerX, int midY, int pixelSize,
                                     Color fill, Color outline, int thickness) {
        drawOutlined(g2d, text, centerX - width(pixelSize, text) / 2, midY, pixelSize, fill, outline, thickness);
    }
}
