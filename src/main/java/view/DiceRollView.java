package view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays the dice roll (dice1.gif then dice2.gif) in the middle of the board, slows down on the
 * last frames like a real die running out of speed, settles on the rolled face (1.png..6.png)
 * with a small "pop", stays visible for 2 seconds, then hides. No box around it: the art already
 * has a transparent background.
 *
 * The animation is driven by the clock, not by a chain of timers with different delays,
 * so it never stutters if one tick comes late.
 */
public class DiceRollView extends JPanel {

    private static final String[] SEARCH_DIRS = {
            "resources/dice/",
            "resources/"
    };
    private static final String[] ROLL_GIF_NAMES = {
            "dice1.gif",
            "dice2.gif"
    };

    private static final int TICK_MS = 16;
    private static final int FRAME_MS = 65;                     // normal speed (the gif files say 100 ms = only 10 fps)
    private static final int[] SLOW_DOWN_MS = {95, 130, 180};   // the last frames get slower
    private static final int POP_MS = 150;                      // the result face grows a little, then settles
    private static final double POP_SCALE = 0.14;
    private static final int VISIBLE_AFTER_ROLL_MS = 2000;

    private final Map<Integer, BufferedImage> faceImages = new HashMap<>();
    private final List<BufferedImage> rollFrames = new ArrayList<>();
    private int[] frameEndMs = new int[0];                      // cumulative end time of each frame
    private final Timer tickTimer;
    private final Timer hideTimer;

    private int currentFace = 1;
    private int targetFace = 1;
    private boolean rolling = false;
    private long startMs;
    private long popStartMs;
    private Color accentColor = Theme.ACCENT;
    private Runnable onRollFinished;

    public DiceRollView(int x, int y, int size) {
        setBounds(x, y, size, size);
        setOpaque(false);
        setVisible(false);

        loadAssets();
        buildTimeline();

        tickTimer = new Timer(TICK_MS, e -> tick());
        hideTimer = new Timer(VISIBLE_AFTER_ROLL_MS, e -> {
            ((Timer) e.getSource()).stop();
            if (!rolling) {
                setVisible(false);
                Container parent = getParent();
                if (parent != null) {
                    parent.repaint();
                }
            }
        });
        hideTimer.setRepeats(false);
    }

    // ------------------------------------------------------------------ assets

    private void loadAssets() {
        for (int face = 1; face <= 6; face++) {
            BufferedImage img = loadFaceImage(face + ".png");
            if (img != null) {
                faceImages.put(face, img);
            }
        }
        for (String gifName : ROLL_GIF_NAMES) {
            GifLoader.Animation anim = GifLoader.load(resolveExistingFilePath(gifName));
            rollFrames.addAll(anim.frames);
        }
    }

    private String resolveExistingFilePath(String fileName) {
        for (String dir : SEARCH_DIRS) {
            File candidate = new File(dir + fileName);
            if (candidate.exists()) {
                return candidate.getPath();
            }
        }
        return SEARCH_DIRS[0] + fileName;
    }

    private BufferedImage loadFaceImage(String fileName) {
        try {
            for (String dir : SEARCH_DIRS) {
                File file = new File(dir + fileName);
                if (file.exists()) {
                    return ImageIO.read(file);
                }
            }
            for (String cp : new String[]{"/dice/" + fileName, "/" + fileName}) {
                URL url = getClass().getResource(cp);
                if (url != null) {
                    return ImageIO.read(url);
                }
            }
            System.err.println("Dice face not found: " + fileName);
        } catch (IOException ex) {
            System.err.println("Failed to load dice face " + fileName + ": " + ex.getMessage());
        }
        return null;
    }

    /** Every frame gets the same time on screen, except the last few which slow down. */
    private void buildTimeline() {
        frameEndMs = new int[rollFrames.size()];
        int t = 0;
        for (int i = 0; i < frameEndMs.length; i++) {
            int fromEnd = frameEndMs.length - 1 - i;           // 0 = the very last frame
            t += (fromEnd < SLOW_DOWN_MS.length) ? SLOW_DOWN_MS[SLOW_DOWN_MS.length - 1 - fromEnd] : FRAME_MS;
            frameEndMs[i] = t;
        }
    }

    private int totalRollMs() {
        return frameEndMs.length == 0 ? 0 : frameEndMs[frameEndMs.length - 1];
    }

    // ------------------------------------------------------------------ control

    public void setAccentColor(Color accentColor) {
        this.accentColor = (accentColor != null) ? accentColor : Theme.ACCENT;
    }

    /**
     * Shows the dice, plays the roll until it shows targetValue (1..6), keeps the result
     * visible for 2 seconds, then hides it. onFinished runs when the result face appears.
     */
    public void playRoll(int targetValue, Runnable onFinished) {
        this.targetFace = Math.max(1, Math.min(6, targetValue));
        this.onRollFinished = onFinished;

        hideTimer.stop();
        tickTimer.stop();
        setVisible(true);

        if (rollFrames.isEmpty()) {
            finishRoll();
            return;
        }

        rolling = true;
        startMs = now();
        tickTimer.start();
        repaint();
    }

    public boolean isRolling() {
        return rolling;
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private void tick() {
        long t = now();
        if (rolling) {
            if (t - startMs >= totalRollMs()) {
                finishRoll();
                return;
            }
        } else if (t - popStartMs >= POP_MS) {
            tickTimer.stop();
        }
        repaint();
    }

    private void finishRoll() {
        rolling = false;
        currentFace = targetFace;
        popStartMs = now();
        setVisible(true);
        if (!tickTimer.isRunning()) tickTimer.start();          // keeps running for the pop
        repaint();

        if (onRollFinished != null) {
            Runnable callback = onRollFinished;
            onRollFinished = null;
            callback.run();
        }
        hideTimer.restart();
    }

    @Override
    public void removeNotify() {
        tickTimer.stop();
        hideTimer.stop();
        super.removeNotify();
    }

    // ------------------------------------------------------------------ painting

    private int frameIndexAt(long elapsed) {
        for (int i = 0; i < frameEndMs.length; i++) {
            if (elapsed < frameEndMs[i]) return i;
        }
        return frameEndMs.length - 1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g.create();

        int w = getWidth();
        int h = getHeight();

        if (rolling && !rollFrames.isEmpty()) {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            drawScaledCentered(g2d, rollFrames.get(frameIndexAt(now() - startMs)), w, h, 1.0);
        } else {
            double pop = 1.0;
            long age = now() - popStartMs;
            if (age < POP_MS) {
                double k = 1.0 - age / (double) POP_MS;
                pop = 1.0 + POP_SCALE * k * k;                    // starts bigger, eases down to normal size
            }
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    pop == 1.0 ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                               : RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            BufferedImage faceImg = faceImages.get(currentFace);
            if (faceImg != null) {
                drawScaledCentered(g2d, faceImg, w, h, pop);
            } else {
                g2d.setColor(Color.WHITE);
                g2d.setFont(new Font("Monospaced", Font.BOLD, Math.max(18, h / 2)));
                String num = String.valueOf(currentFace);
                FontMetrics fm = g2d.getFontMetrics();
                g2d.drawString(num, (w - fm.stringWidth(num)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
            }
        }
        g2d.dispose();
    }

    private void drawScaledCentered(Graphics2D g2d, BufferedImage img, int boxW, int boxH, double extra) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return;
        double scale = Math.min((double) boxW / img.getWidth(), (double) boxH / img.getHeight()) * extra;
        int dw = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int dh = Math.max(1, (int) Math.round(img.getHeight() * scale));
        g2d.drawImage(img, (boxW - dw) / 2, (boxH - dh) / 2, dw, dh, null);
    }
}
