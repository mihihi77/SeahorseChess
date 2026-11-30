package view;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The two TrueType pixel fonts of the game.
 *
 *   KA1    (Karmatic Arcade)  - titles, buttons, player names
 *   ARCADE (ARCADECLASSIC)    - messages while playing, text input
 *
 * Put ka1.ttf and ARCADECLASSIC.TTF in the resources/ folder (next to board.png).
 *
 * KA1 is a hollow (outline) font: its outline gets the color you pass in, and the empty inside is
 * always filled white. Text is drawn without anti-aliasing so the pixels stay sharp. Every y you pass in is the
 * vertical MIDDLE of the capital letters, which makes centering inside buttons trivial.
 *
 * ARCADECLASSIC has no ' , . ? - : : the apostrophe is drawn by hand, the others are borrowed
 * from KA1 (so "enter name..." or "?" still show up).
 */
public final class UiFont {

    public enum Face { KA1, ARCADE }

    private static final String[][] FILE_NAMES = {
            {"ka1.ttf", "KA1.TTF", "ka1.TTF"},                                  // KA1
            {"ARCADECLASSIC.TTF", "ARCADECLASSIC.ttf", "arcadeclassic.ttf"}     // ARCADE
    };
    private static final String[] SEARCH_DIRS = {"resources/", "resources/fonts/", "fonts/", ""};

    private static final FontRenderContext FRC = new FontRenderContext(null, false, false);

    private static final Map<Face, Font> BASE = new EnumMap<>(Face.class);
    private static final Map<String, Font> SIZED = new HashMap<>();
    private static final Map<String, Integer> CAP_HEIGHT = new HashMap<>();
    private static final Map<String, Integer> ADVANCE = new HashMap<>();

    private UiFont() {
    }

    // ------------------------------------------------------------------ loading

    private static synchronized Font base(Face face) {
        Font f = BASE.get(face);
        if (f != null) return f;

        for (String name : FILE_NAMES[face.ordinal()]) {
            try (InputStream in = UiFont.class.getResourceAsStream("/" + name)) {
                if (in != null) {
                    f = Font.createFont(Font.TRUETYPE_FONT, in);
                    break;
                }
            } catch (Exception ignored) {
                // try the next place
            }
            for (String dir : SEARCH_DIRS) {
                File file = new File(dir + name);
                if (!file.exists()) continue;
                try {
                    f = Font.createFont(Font.TRUETYPE_FONT, file);
                    break;
                } catch (IOException | FontFormatException ex) {
                    System.err.println("Cannot read font " + file + ": " + ex.getMessage());
                }
            }
            if (f != null) break;
        }
        if (f == null) {
            System.err.println("Font not found for " + face + " (expected resources/" + FILE_NAMES[face.ordinal()][0] + ")");
            f = new Font(Font.MONOSPACED, Font.BOLD, 12);
        }
        BASE.put(face, f);
        return f;
    }

    private static synchronized Font font(Face face, int size) {
        return SIZED.computeIfAbsent(face + ":" + size, k -> base(face).deriveFont((float) size));
    }

    private static Face other(Face face) {
        return face == Face.KA1 ? Face.ARCADE : Face.KA1;
    }

    // ------------------------------------------------------------------ metrics

    /** Height of a capital letter / digit in pixels. */
    public static synchronized int capHeight(Face face, int size) {
        return CAP_HEIGHT.computeIfAbsent(face + ":" + size, k ->
                (int) Math.round(font(face, size).createGlyphVector(FRC, "H").getVisualBounds().getHeight()));
    }

    private static boolean isCustomApostrophe(Face face, char c) {
        return face == Face.ARCADE && (c == '\'' || c == '\u2019');
    }

    private static int advance(Face face, int size, char c) {
        if (c == ' ') return Math.round(size * (face == Face.ARCADE ? 0.5f : 0.4f));
        if (isCustomApostrophe(face, c)) return Math.max(3, Math.round(size * 0.3f));

        Face use = font(face, size).canDisplay(c) ? face : other(face);
        String key = use + ":" + size + ":" + c;
        synchronized (UiFont.class) {
            Integer cached = ADVANCE.get(key);
            if (cached != null) return cached;
            int adv = (int) Math.round(font(use, size).getStringBounds(String.valueOf(c), FRC).getWidth());
            ADVANCE.put(key, adv);
            return adv;
        }
    }

    public static int width(Face face, int size, String text) {
        if (text == null) return 0;
        int w = 0;
        for (int i = 0; i < text.length(); i++) w += advance(face, size, text.charAt(i));
        return w;
    }

    /** Largest size (between minSize and maxSize) at which the text is at most maxWidth wide. */
    public static int fit(Face face, String text, int maxWidth, int maxSize, int minSize) {
        for (int s = maxSize; s > minSize; s--) {
            if (width(face, s, text) <= maxWidth) return s;
        }
        return minSize;
    }

    // ------------------------------------------------------------------ hollow KA1 text

    /** Outline of a text (ring) and the same text with its inside filled in (fill), both with the baseline at y = 0. */
    private static final class HollowText {
        Area ring;
        Area fill;
    }

    private static final Map<String, HollowText> HOLLOW = new LinkedHashMap<String, HollowText>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, HollowText> eldest) {
            return size() > 400;
        }
    };

    private static synchronized HollowText hollow(int size, String text) {
        String key = size + ":" + text;
        HollowText h = HOLLOW.get(key);
        if (h != null) return h;

        h = new HollowText();
        h.ring = new Area();
        h.fill = new Area();
        int cursor = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ') {
                Shape outline = font(Face.KA1, size).createGlyphVector(FRC, String.valueOf(c)).getOutline(cursor, 0);
                h.ring.add(new Area(outline));
                addFilledContours(h.fill, outline);
            }
            cursor += advance(Face.KA1, size, c);
        }
        HOLLOW.put(key, h);
        return h;
    }

    /** Adds every closed contour of the outline as a solid shape, so hollow insides get filled. */
    private static void addFilledContours(Area target, Shape outline) {
        PathIterator it = outline.getPathIterator(null);
        double[] c = new double[6];
        Path2D.Double contour = null;
        while (!it.isDone()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO:
                    contour = new Path2D.Double(PathIterator.WIND_NON_ZERO);
                    contour.moveTo(c[0], c[1]);
                    break;
                case PathIterator.SEG_LINETO:
                    if (contour != null) contour.lineTo(c[0], c[1]);
                    break;
                case PathIterator.SEG_QUADTO:
                    if (contour != null) contour.quadTo(c[0], c[1], c[2], c[3]);
                    break;
                case PathIterator.SEG_CUBICTO:
                    if (contour != null) contour.curveTo(c[0], c[1], c[2], c[3], c[4], c[5]);
                    break;
                case PathIterator.SEG_CLOSE:
                    if (contour != null) {
                        contour.closePath();
                        target.add(new Area(contour));
                        contour = null;
                    }
                    break;
                default:
                    break;
            }
            it.next();
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Draws text with its left edge at x and the middle of the capitals at midY. */
    public static void draw(Graphics2D g2d, Face face, int size, String text, int x, int midY, Color color) {
        if (text == null || text.isEmpty()) return;

        Graphics2D g = (Graphics2D) g2d.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(color);

        int cap = capHeight(face, size);
        int baseline = midY + cap / 2;

        if (face == Face.KA1) {
            HollowText h = hollow(size, text);
            g.translate(x, baseline);
            g.setColor(Color.WHITE);                 // the hollow inside is always white
            g.fill(h.fill);
            g.setColor(color);                       // only the outline takes the color
            g.fill(h.ring);
            g.dispose();
            return;
        }

        int cursor = x;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int adv = advance(face, size, c);

            if (c == ' ') {
                // nothing to draw
            } else if (isCustomApostrophe(face, c)) {
                int w = Math.max(2, Math.round(size * 0.11f));
                int h = Math.max(3, Math.round(cap * 0.4f));
                g.fillRect(cursor + Math.max(1, Math.round(size * 0.08f)), baseline - cap, w, h);
            } else {
                Face use = font(face, size).canDisplay(c) ? face : other(face);
                g.setFont(font(use, size));
                g.drawString(String.valueOf(c), cursor, baseline);
            }
            cursor += adv;
        }
        g.dispose();
    }

    public static void drawCentered(Graphics2D g, Face face, int size, String text, int centerX, int midY, Color color) {
        draw(g, face, size, text, centerX - width(face, size, text) / 2, midY, color);
    }

    /** Text with a solid outline (draws the outline color around it, then the fill on top). */
    public static void drawOutlined(Graphics2D g, Face face, int size, String text, int x, int midY,
                                    Color fill, Color outline, int thickness) {
        for (int dx = -thickness; dx <= thickness; dx++) {
            for (int dy = -thickness; dy <= thickness; dy++) {
                if (dx == 0 && dy == 0) continue;
                draw(g, face, size, text, x + dx, midY + dy, outline);
            }
        }
        draw(g, face, size, text, x, midY, fill);
    }

    public static void drawCenteredOutlined(Graphics2D g, Face face, int size, String text, int centerX, int midY,
                                            Color fill, Color outline, int thickness) {
        drawOutlined(g, face, size, text, centerX - width(face, size, text) / 2, midY, fill, outline, thickness);
    }
}
