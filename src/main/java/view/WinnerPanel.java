package view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.Area;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.util.List;

/**
 * Full-window overlay shown when the game is over (in a 4-player game: when the
 * 3rd player finishes).
 * Podium with the gold / silver / bronze trophies and the last player listed
 * underneath.
 */
public class WinnerPanel extends JPanel {

    // trophy files: put them in resources/ (or resources/trophy/)
    private static final String[] TROPHY_FILES = { "gold.png", "silver.png", "bronze.png" };
    private static final String[] SEARCH_DIRS = { "resources/", "resources/trophy/", "resources/trophies/", "" };
    private static final int TROPHY_STORED_H = 420; // trophies are shrunk once to this height (2x the biggest drawn
                                                    // size)
    private static final int[] TROPHY_DRAW_H = { 210, 160, 160 };

    private static final Color[] TROPHY_FALLBACK = {
            new Color(255, 200, 60), new Color(205, 214, 228), new Color(214, 142, 92) };
    private static final Color DARK = new Color(20, 28, 44);
    private static final Color BOX_FILL = new Color(250, 238, 220);
    private static final int BOX_BORDER_W = 8;
    // podium box border: the trophy color, a little lighter (gold, silver, bronze)
    private static final Color[] BOX_BORDER = {
            new Color(250, 205, 85), new Color(185, 192, 214), new Color(232, 160, 110) };

    private final List<String> names;
    private final List<Color> colors;
    private final BufferedImage[] trophies = new BufferedImage[3];
    private final Runnable onExit;

    /**
     * @param names       player names in finishing order (1st first), 2 to 4
     *                    entries
     * @param colors      the matching player colors
     * @param onPlayAgain called when Play Again is pressed
     * @param onExit      called when Main Menu is pressed
     */
    public WinnerPanel(int w, int h, List<String> names,
            List<Color> colors,
            Runnable onPlayAgain, Runnable onExit) {
        super(null);
        this.names = names;
        this.colors = colors;
        this.onExit = onExit;
        setBounds(0, 0, w, h);
        setOpaque(false);
        addMouseListener(new MouseAdapter() {
        }); // swallow the mouse
        addMouseMotionListener(new MouseMotionAdapter() {
        });

        for (int i = 0; i < 3; i++)
            trophies[i] = loadTrophy(TROPHY_FILES[i]);

        int buttonWidth = 300;
        int buttonGap = 32;
        int buttonY = h - 112;
        int leftX = (w - 2 * buttonWidth - buttonGap) / 2;

        // Play Again button
        PixelRoundButton playAgainButton = new PixelRoundButton(
                "play again",
                leftX, buttonY, buttonWidth, 84,
                new Color(25, 100, 60),
                new Color(150, 225, 170),
                DARK, 40);

        playAgainButton.addActionListener(e -> onPlayAgain.run());
        add(playAgainButton);

        // Main Menu button
        ExitButton exitButton = new ExitButton(
                "main menu",
                leftX + buttonWidth + buttonGap,
                buttonY, buttonWidth, 84);

        exitButton.addActionListener(e -> exit());
        add(exitButton);

    }

    private void exit() {
        onExit.run();
    }

    // ------------------------------------------------------------------ trophy
    // images

    private static BufferedImage loadTrophy(String name) {
        BufferedImage raw = readImage(name);
        if (raw == null) {
            System.err.println("Trophy image not found: " + name + " (using a drawn cup instead)");
            return null;
        }
        BufferedImage argb = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = argb.createGraphics();
        g.drawImage(raw, 0, 0, null);
        g.dispose();

        BufferedImage cropped = cropToContent(argb);
        int h = Math.min(cropped.getHeight(), TROPHY_STORED_H);
        int w = Math.max(1, cropped.getWidth() * h / cropped.getHeight());
        return scaleSmooth(cropped, w, h);
    }

    private static BufferedImage readImage(String name) {
        try {
            URL url = WinnerPanel.class.getResource("/" + name);
            if (url != null)
                return ImageIO.read(url);
            for (String dir : SEARCH_DIRS) {
                File f = new File(dir + name);
                if (f.exists())
                    return ImageIO.read(f);
            }
        } catch (Exception ex) {
            System.err.println("Cannot load " + name + ": " + ex.getMessage());
        }
        return null;
    }

    /**
     * Cuts away the empty margin around the picture so every trophy stands exactly
     * on the podium.
     */
    private static BufferedImage cropToContent(BufferedImage img) {
        int minX = img.getWidth(), minY = img.getHeight(), maxX = -1, maxY = -1;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xff) > 40) { // ignore faint noise
                    if (x < minX)
                        minX = x;
                    if (x > maxX)
                        maxX = x;
                    if (y < minY)
                        minY = y;
                    if (y > maxY)
                        maxY = y;
                }
            }
        }
        if (maxX < 0)
            return img;
        return img.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    /**
     * Halves the image step by step (bilinear), then a last step to the exact size:
     * no jagged edges.
     */
    private static BufferedImage scaleSmooth(BufferedImage src, int targetW, int targetH) {
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2;
            h /= 2;
            cur = resizeBilinear(cur, w, h);
        }
        return resizeBilinear(cur, targetW, targetH);
    }

    private static BufferedImage resizeBilinear(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int w = getWidth(), h = getHeight();

        g2d.setColor(new Color(4, 10, 24, 225));
        g2d.fillRect(0, 0, w, h);

        PixelFont font = PixelFont.getInstance();

        // podium: 2nd | 1st | 3rd, the player's name sits inside the box under the
        // trophy
        int baseY = h / 2 + 150;
        if (names.size() == 2) {
            int cx = w / 2;
            int bw = 300;
            int bh = 160;

            drawBox(g2d, cx - bw / 2, baseY - bh,
                    bw, bh, BOX_BORDER[0]);

            String winner = names.get(0);
            int size = font.fit(winner, bw - 40, 40, 14);

            font.drawCentered(g2d, winner, cx,
                    baseY - bh / 2, size, DARK);

            drawTrophy(g2d, 0, cx,
                    baseY - bh, TROPHY_DRAW_H[0]);

            int loserY = baseY + 36;

            drawBox(g2d, cx - bw / 2, loserY,
                    bw, 64, new Color(150, 160, 182));

            String loser = names.get(1);

            font.drawCentered(g2d, loser, cx, loserY + 32,
                    font.fit(loser, bw - 40, 30, 14), DARK);

            g2d.dispose();
            return;
        }
        int[] order = { 1, 0, 2 };
        int[] colX = { w / 2 - 340, w / 2, w / 2 + 340 };
        int[] blockH = { 110, 160, 90 };
        int blockW = 260;

        for (int c = 0; c < 3; c++) {
            int rank = order[c];
            if (rank >= names.size())
                continue;
            int cx = colX[c];
            int bh = blockH[c];

            drawBox(g2d, cx - blockW / 2, baseY - bh, blockW, bh, BOX_BORDER[rank]);
            String name = names.get(rank);
            int size = font.fit(name, blockW - 2 * BOX_BORDER_W - 24, 40, 14);
            font.drawCentered(g2d, name, cx, baseY - bh / 2, size, DARK);

            drawTrophy(g2d, rank, cx, baseY - bh, TROPHY_DRAW_H[rank]);
        }

        if (names.size() > 3) { // the player who did not finish
            int bw = 300, bh = 64;
            int bx = w / 2 - bw / 2, by = baseY + 36;
            drawBox(g2d, bx, by, bw, bh, new Color(150, 160, 182));
            String name = names.get(3);
            int size = font.fit(name, bw - 2 * BOX_BORDER_W - 24, 30, 14);
            font.drawCentered(g2d, name, w / 2, by + bh / 2, size, DARK);
        }
        g2d.dispose();
    }

    /**
     * Pixel box with stair-stepped corners, a colored border and a cream inside.
     */
    private static void drawBox(Graphics2D g, int x, int y, int w, int h, Color border) {
        Area outer = PixelRoundButton.roundArea(x, y, w, h, 4);
        Area inner = PixelRoundButton.roundArea(x + BOX_BORDER_W, y + BOX_BORDER_W,
                w - 2 * BOX_BORDER_W, h - 2 * BOX_BORDER_W, 2);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g.setColor(new Color(0, 0, 0, 70)); // soft drop shadow
        g.translate(6, 8);
        g.fill(outer);
        g.translate(-6, -8);
        g.setColor(BOX_FILL);
        g.fill(inner);
        g.setColor(border);
        g.fill(ring);
    }

    /**
     * Draws the trophy standing on (cx, bottomY); falls back to a simple pixel cup
     * if the image is missing.
     */
    private void drawTrophy(Graphics2D g2d, int rank, int cx, int bottomY, int height) {
        BufferedImage img = trophies[rank];
        if (img != null) {
            int tw = Math.max(1, img.getWidth() * height / img.getHeight());
            Graphics2D g = (Graphics2D) g2d.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, cx - tw / 2, bottomY - height, tw, height, null);
            g.dispose();
            return;
        }
        int u = height / 10;
        int top = bottomY - height;
        g2d.setColor(TROPHY_FALLBACK[rank]);
        g2d.fillRect(cx - 3 * u, top, 6 * u, 5 * u); // cup
        g2d.fillRect(cx - 4 * u, top + u, u, 2 * u); // handles
        g2d.fillRect(cx + 3 * u, top + u, u, 2 * u);
        g2d.fillRect(cx - u, top + 5 * u, 2 * u, 2 * u); // stem
        g2d.fillRect(cx - 3 * u, top + 7 * u, 6 * u, u); // foot
        g2d.fillRect(cx - 4 * u, top + 8 * u, 8 * u, u);
    }

    /** Red pixel button: red border, light red inside, bold dark red "exit". */
    private static final class ExitButton extends JButton {
        private static final Color BORDER = new Color(150, 20, 38);
        private static final Color FILL = new Color(252, 150, 150);
        private static final Color TEXT = new Color(110, 12, 28);
        private final String label;

        ExitButton(String label, int x, int y, int w, int h) {
            this.label = label;
            setBounds(x, y, w, h);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            int w = getWidth(), h = getHeight();
            boolean pressed = getModel().isPressed();

            Color fill = getModel().isRollover() ? new Color(255, 185, 185) : FILL;
            Area outer = PixelRoundButton.roundArea(0, 0, w, h, 4);
            Area inner = PixelRoundButton.roundArea(8, 8, w - 16, h - 16, 2);
            Area ring = new Area(outer);
            ring.subtract(inner);
            g2d.setColor(BORDER);
            g2d.fill(ring);
            g2d.setColor(fill);
            g2d.fill(inner);
            g2d.setColor(new Color(255, 255, 255, 110)); // one-row highlight on top
            g2d.fillRect(8 + 8, 8, w - 32, 3);

            PixelFont font = PixelFont.getInstance();
            int size = font.fit(label, w - 40, 60, 20);
            font.drawCentered(g2d, label, w / 2, h / 2 + (pressed ? 3 : 0), size, TEXT);
            g2d.dispose();
        }
    }
}