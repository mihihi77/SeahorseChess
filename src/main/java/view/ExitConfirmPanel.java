package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Area;

/**
 * "Are you sure?" box drawn on top of the game. It covers the whole game panel
 * and swallows mouse events, so nothing underneath can be clicked while it is open.
 */
public class ExitConfirmPanel extends JPanel {

    private static final int BOX_W = 640;
    private static final int BOX_H = 320;
    private static final int BTN_W = 260;
    private static final int BTN_H = 64;
    private static final int BTN_GAP = 40;

    private static final Color BOX_BORDER = new Color(20, 28, 44);
    private static final Color BOX_FILL = new Color(250, 238, 220);
    private static final Color TEXT = new Color(24, 26, 36);

    private final int boxX;
    private final int boxY;

    public ExitConfirmPanel(int panelW, int panelH, Runnable onResume, Runnable onExit) {
        super(null);
        setBounds(0, 0, panelW, panelH);
        setOpaque(false);
        setVisible(false);

        // swallow the mouse so the board underneath does not react
        addMouseListener(new MouseAdapter() { });
        addMouseMotionListener(new MouseMotionAdapter() { });

        boxX = (panelW - BOX_W) / 2;
        boxY = (panelH - BOX_H) / 2;

        int btnY = boxY + BOX_H - BTN_H - 40;
        int firstX = boxX + (BOX_W - (2 * BTN_W + BTN_GAP)) / 2;

        PixelRoundButton resume = new PixelRoundButton("resume",
                firstX, btnY, BTN_W, BTN_H,
                new Color(0, 0, 0), new Color(38, 40, 48), Color.WHITE);
        PixelRoundButton exit = new PixelRoundButton("exit",
                firstX + BTN_W + BTN_GAP, btnY, BTN_W, BTN_H,
                new Color(150, 18, 40), new Color(236, 64, 84), Color.WHITE);

        resume.addActionListener(e -> onResume.run());
        exit.addActionListener(e -> onExit.run());
        add(resume);
        add(exit);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        g2d.setColor(new Color(10, 16, 28, 150));
        g2d.fillRect(0, 0, getWidth(), getHeight());

        int b = PixelRoundButton.BLOCK;
        Area outer = PixelRoundButton.roundArea(boxX, boxY, BOX_W, BOX_H, b * 2);
        Area inner = PixelRoundButton.roundArea(boxX + 8, boxY + 8, BOX_W - 16, BOX_H - 16, b);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g2d.setColor(new Color(0, 0, 0, 70));                  // drop shadow
        g2d.translate(8, 10);
        g2d.fill(outer);
        g2d.translate(-8, -10);

        g2d.setColor(BOX_FILL);
        g2d.fill(inner);
        g2d.setColor(BOX_BORDER);
        g2d.fill(ring);

        PixelFont font = PixelFont.getInstance();
        int cx = getWidth() / 2;
        font.drawCenteredText(g2d, "are you sure?", cx, boxY + 36, 2, -28, 24, TEXT);
        font.drawCenteredText(g2d, "the game will end.", cx, boxY + 124, 1, -14, 14, new Color(80, 80, 92));
        g2d.dispose();
    }
}