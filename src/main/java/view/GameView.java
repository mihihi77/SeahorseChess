
package view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GameView {

    private controller.GameController controller;
    private List<model.Player> domainPlayers = new ArrayList<>();
    private List<model.Piece> highlightedPieces = new ArrayList<>();
    private model.Player activePlayer;
    private int lastDiceValue = 0;
    private String statusMessage = "";

    private static final String BOARD_IMAGE_PATH = "resources/board.png";
    private static final int SLOT_MARGIN_X = 24;
    private static final int SLOT_MARGIN_Y = 20;
    private static final int SLOT_W = 240;
    private static final int SLOT_H = 74;
    private static final Color SLOT_BG = new Color(34, 51, 72);

    private static final int LABEL_SCALE = 1;
    private static final int LABEL_SPACING = -14;
    private static final int LABEL_WORD_SPACING = 14;
    private static final int GLYPH_CELL_PX = 32;

    private enum Corner {
        GREEN(true, true),
        RED(false, true),
        YELLOW(true, false),
        BLUE(false, false);

        final boolean left;
        final boolean top;

        Corner(boolean left, boolean top) {
            this.left = left;
            this.top = top;
        }
    }

    private final List<GameSetupView.PlayerSetupData> players;
    private BufferedImage boardImage;

    private JFrame frame;

    public GameView(List<GameSetupView.PlayerSetupData> players) {
        this.players = (players != null)
                ? new ArrayList<>(players)
                : new ArrayList<>();

        loadBoardImage();
    }

    private void loadBoardImage() {
        File file = new File(BOARD_IMAGE_PATH);

        if (!file.exists()) {
            System.err.println("Board image not found: " + BOARD_IMAGE_PATH);
            return;
        }

        try {
            boardImage = ImageIO.read(file);
        } catch (IOException ex) {
            System.err.println("Failed to load board image: " + ex.getMessage());
        }
    }

    public void setController(controller.GameController controller) {
        this.controller = controller;
    }

    public void updateBoard(List<model.Player> players) {
        this.domainPlayers = players;
        if (frame != null) frame.repaint();
    }

    public void showDice(int diceValue) {
        this.lastDiceValue = diceValue;
        if (frame != null) frame.repaint();
    }

    public void highlightValidPieces(List<model.Piece> validPieces) {
        this.highlightedPieces = validPieces;
        if (frame != null) frame.repaint();
    }

    public void showTurn(model.Player currentPlayer) {
        this.activePlayer = currentPlayer;
        if (frame != null) frame.repaint();
    }

    public void showMessage(String message) {
        this.statusMessage = message;
        if (frame != null) frame.repaint();
    }

    public void showGameOver(List<model.Player> rankedPlayers) {
        this.statusMessage = "Game Over!";
        if (frame != null) frame.repaint();
    }

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Game");

        JPanel gamePanel = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2d = (Graphics2D) g.create();

                g2d.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                );

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                if (boardImage != null) {
                    g2d.drawImage(
                            boardImage,
                            0,
                            0,
                            getWidth(),
                            getHeight(),
                            null
                    );
                }

                drawCornerPlayers(g2d, getWidth(), getHeight());

                g2d.dispose();
            }
        };

        gamePanel.setPreferredSize(
                new Dimension(Theme.WIN_W, Theme.WIN_H)
        );

        Theme.showFrame(frame, gamePanel);
    }

    public void closeWindow() {
        if (frame != null) frame.dispose();
    }

    private Map<String, GameSetupView.PlayerSetupData> playersByColor() {
        Map<String, GameSetupView.PlayerSetupData> byColor =
                new LinkedHashMap<>();

        for (GameSetupView.PlayerSetupData p : players) {
            if (p != null && p.colorName != null) {
                byColor.put(p.colorName.toUpperCase(), p);
            }
        }

        return byColor;
    }

    private void drawCornerPlayers(
            Graphics2D g2d,
            int panelW,
            int panelH
    ) {
        Map<String, GameSetupView.PlayerSetupData> byColor =
                playersByColor();

        for (Corner corner : Corner.values()) {
            GameSetupView.PlayerSetupData player =
                    byColor.get(corner.name());

            if (player == null) continue;

            int x = corner.left
                    ? SLOT_MARGIN_X
                    : panelW - SLOT_MARGIN_X - SLOT_W;

            int y = corner.top
                    ? SLOT_MARGIN_Y
                    : panelH - SLOT_MARGIN_Y - SLOT_H;

            drawPlayerSlot(
                    g2d,
                    Theme.PLAYER_COLORS.get(corner.name()),
                    player,
                    x,
                    y,
                    corner.left
            );
        }
    }

    private void drawPlayerSlot(
            Graphics2D g2d,
            Color accent,
            GameSetupView.PlayerSetupData player,
            int x,
            int y,
            boolean alignLeft
    ) {
        Graphics2D g = (Graphics2D) g2d.create();

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_OFF
        );

        int w = SLOT_W;
        int h = SLOT_H;

        int cut = 8;
        int shadow = 9;

        Color light = mixColor(accent, Color.WHITE, 0.75f);
        Color dark = mixColor(accent, Color.BLACK, 0.00f);

        g.setColor(new Color(80, 50, 25, 45));
        g.fillPolygon(
                pixelShape(
                        x + shadow,
                        y + shadow,
                        w,
                        h,
                        cut
                )
        );

        g.setColor(dark);
        g.fillPolygon(
                pixelShape(x, y, w, h, cut)
        );

        g.setColor(accent);
        g.fillPolygon(
                pixelShape(
                        x + 3,
                        y + 3,
                        w - 6,
                        h - 6,
                        cut - 2
                )
        );

        g.setColor(light);
        g.fillRect(x + 8, y + 3, w - 16, 3);
        g.fillRect(x + 3, y + 8, 3, h - 16);
        g.fillRect(x + 5, y + 5, 3, 3);

        g.setColor(dark);
        g.fillRect(x + 8, y + h - 6, w - 16, 3);
        g.fillRect(x + w - 6, y + 8, 3, h - 16);

        g.setColor(SLOT_BG);
        g.fillPolygon(
                pixelShape(
                        x + 8,
                        y + 8,
                        w - 16,
                        h - 16,
                        4
                )
        );

        PixelFont font = PixelFont.getInstance();

        String label = player.name.toLowerCase();

        int glyphH = GLYPH_CELL_PX * LABEL_SCALE;
        int textY = y + (h - glyphH) / 2 + 3;

        int textW = font.getTextWidth(
                label,
                LABEL_SCALE,
                LABEL_SPACING,
                LABEL_WORD_SPACING
        );

        int textX = x + (w - textW) / 2;

        font.drawText(
                g,
                label,
                textX,
                textY,
                LABEL_SCALE,
                LABEL_SPACING,
                LABEL_WORD_SPACING,
                Color.WHITE
        );

        g.dispose();
    }

    private Polygon pixelShape(
            int x,
            int y,
            int w,
            int h,
            int cut
    ) {
        int s = cut / 2;

        int[] xs = {
                x + cut,
                x + w - cut,
                x + w - cut,
                x + w - s,
                x + w - s,
                x + w,
                x + w,
                x + w - s,
                x + w - s,
                x + w - cut,
                x + w - cut,
                x + cut,
                x + cut,
                x + s,
                x + s,
                x,
                x,
                x + s,
                x + s,
                x + cut
        };

        int[] ys = {
                y,
                y,
                y + s,
                y + s,
                y + cut,
                y + cut,
                y + h - cut,
                y + h - cut,
                y + h - s,
                y + h - s,
                y + h,
                y + h,
                y + h - s,
                y + h - s,
                y + h - cut,
                y + h - cut,
                y + cut,
                y + cut,
                y + s,
                y + s
        };

        return new Polygon(xs, ys, xs.length);
    }

    private Color mixColor(Color a, Color b, float ratio) {
        ratio = Math.max(0f, Math.min(1f, ratio));

        int r = (int) (
                a.getRed() * (1 - ratio)
                        + b.getRed() * ratio
        );

        int g = (int) (
                a.getGreen() * (1 - ratio)
                        + b.getGreen() * ratio
        );

        int bl = (int) (
                a.getBlue() * (1 - ratio)
                        + b.getBlue() * ratio
        );

        return new Color(r, g, bl);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            List<GameSetupView.PlayerSetupData> demo =
                    new ArrayList<>();

            demo.add(new GameSetupView.PlayerSetupData(
                    1, "p1", "GREEN",
                    Theme.PLAYER_COLORS.get("GREEN")
            ));

            demo.add(new GameSetupView.PlayerSetupData(
                    2, "p2", "RED",
                    Theme.PLAYER_COLORS.get("RED")
            ));

            demo.add(new GameSetupView.PlayerSetupData(
                    3, "p3", "YELLOW",
                    Theme.PLAYER_COLORS.get("YELLOW")
            ));

            demo.add(new GameSetupView.PlayerSetupData(
                    4, "p4", "BLUE",
                    Theme.PLAYER_COLORS.get("BLUE")
            ));

            new GameView(demo).displayWindow();
        });
    }
}
