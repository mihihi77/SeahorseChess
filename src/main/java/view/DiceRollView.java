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
 * Renders dice roll GIFs (dice1.gif, dice2.gif) at the center of the board,
 * settles on the rolled face (1.png..6.png), stays visible for 2 seconds, then hides.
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

    private static final int DEFAULT_FRAME_DELAY_MS = 90;
    private static final int CYCLES_PER_GIF = 1;
    private static final int VISIBLE_AFTER_ROLL_MS = 2000;

    private final Map<Integer, BufferedImage> faceImages = new HashMap<>();
    private final List<GifLoader.Animation> rollAnimations = new ArrayList<>();
    private final Timer animTimer;
    private final Timer hideTimer;

    private int currentFace = 1;
    private int targetFace = 1;
    private boolean rolling = false;

    private int activeGifIdx = 0;
    private int activeFrameIdx = 0;
    private int completedLoopsOnCurrentGif = 0;
    private Color accentColor = Theme.ACCENT;
    private Runnable onRollFinished;

    public DiceRollView(int x, int y, int size) {
        setBounds(x, y, size, size);
        setOpaque(false);
        setVisible(false);

        loadAssets();

        animTimer = new Timer(DEFAULT_FRAME_DELAY_MS, null);
        animTimer.addActionListener(e -> stepAnimation());

        hideTimer = new Timer(VISIBLE_AFTER_ROLL_MS, null);
        hideTimer.addActionListener(e -> {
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

    private void loadAssets() {
        for (int face = 1; face <= 6; face++) {
            BufferedImage img = loadFaceImage(face + ".png");
            if (img != null) {
                faceImages.put(face, img);
            }
        }

        for (String gifName : ROLL_GIF_NAMES) {
            String resolvedPath = resolveExistingFilePath(gifName);
            GifLoader.Animation anim = GifLoader.load(resolvedPath);
            if (!anim.isEmpty()) {
                rollAnimations.add(anim);
            }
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

            String[] classpathCandidates = {
                    "/dice/" + fileName,
                    "/" + fileName
            };
            for (String cp : classpathCandidates) {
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

    public void setAccentColor(Color accentColor) {
        this.accentColor = (accentColor != null) ? accentColor : Theme.ACCENT;
        repaint();
    }

    /**
     * Shows the dice at the center of the board, plays the roll animation to targetValue (1..6),
     * keeps the result visible for 2 seconds, then hides it.
     */
    public void playRoll(int targetValue, Runnable onFinished) {
        this.targetFace = Math.max(1, Math.min(6, targetValue));
        this.onRollFinished = onFinished;

        hideTimer.stop();
        animTimer.stop();
        setVisible(true);

        if (rollAnimations.isEmpty()) {
            finishRoll();
            return;
        }

        rolling = true;
        activeGifIdx = 0;
        activeFrameIdx = 0;
        completedLoopsOnCurrentGif = 0;

        animTimer.setDelay(currentFrameDelay());
        animTimer.restart();
        repaint();
    }

    public boolean isRolling() {
        return rolling;
    }

    private void stepAnimation() {
        if (rollAnimations.isEmpty()) {
            finishRoll();
            return;
        }

        GifLoader.Animation currentAnim = rollAnimations.get(activeGifIdx);
        int frameCount = currentAnim.frames.size();
        activeFrameIdx++;

        if (activeFrameIdx >= frameCount) {
            activeFrameIdx = 0;
            completedLoopsOnCurrentGif++;

            if (completedLoopsOnCurrentGif >= CYCLES_PER_GIF) {
                completedLoopsOnCurrentGif = 0;
                activeGifIdx++;

                if (activeGifIdx >= rollAnimations.size()) {
                    finishRoll();
                    return;
                }
            }
        }

        animTimer.setDelay(currentFrameDelay());
        repaint();
    }

    private int currentFrameDelay() {
        if (rollAnimations.isEmpty() || activeGifIdx >= rollAnimations.size()) {
            return DEFAULT_FRAME_DELAY_MS;
        }
        GifLoader.Animation anim = rollAnimations.get(activeGifIdx);
        if (anim.delaysMs.isEmpty() || activeFrameIdx >= anim.delaysMs.size()) {
            return DEFAULT_FRAME_DELAY_MS;
        }
        return Math.max(25, anim.delaysMs.get(activeFrameIdx));
    }

    private void finishRoll() {
        animTimer.stop();
        rolling = false;
        currentFace = targetFace;
        setVisible(true);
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
        animTimer.stop();
        hideTimer.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
        );

        int w = getWidth();
        int h = getHeight();

        g2d.setColor(new Color(20, 28, 48, 235));
        g2d.fillRect(0, 0, w, h);

        g2d.setColor(rolling ? Theme.ACCENT : accentColor);
        g2d.setStroke(new BasicStroke(rolling ? 4 : 3));
        g2d.drawRect(1, 1, w - 2, h - 2);

        int pad = 10;
        int drawW = w - pad * 2;
        int drawH = h - pad * 2;

        if (rolling && !rollAnimations.isEmpty() && activeGifIdx < rollAnimations.size()) {
            GifLoader.Animation anim = rollAnimations.get(activeGifIdx);
            BufferedImage frameImg = anim.frames.get(activeFrameIdx);
            drawScaledCentered(g2d, frameImg, pad, pad, drawW, drawH);
        } else {
            BufferedImage faceImg = faceImages.get(currentFace);
            if (faceImg != null) {
                drawScaledCentered(g2d, faceImg, pad, pad, drawW, drawH);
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

    private void drawScaledCentered(Graphics2D g2d, BufferedImage img, int x, int y, int maxW, int maxH) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return;
        double scale = Math.min((double) maxW / img.getWidth(), (double) maxH / img.getHeight());
        int dw = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int dh = Math.max(1, (int) Math.round(img.getHeight() * scale));
        int dx = x + (maxW - dw) / 2;
        int dy = y + (maxH - dh) / 2;
        g2d.drawImage(img, dx, dy, dw, dh, null);
    }
}