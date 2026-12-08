package view;

import controller.GameController;
import model.GameRules;
import model.Piece;
import model.Player;
import model.PlayerColor;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class GameView {

    private static final boolean CALIBRATION_MODE = false;
    private static final String BOARD_POINTS_PATH = "resources/board_points.properties";

    private static final int TRACK_SIZE = 40;
    private static final int HOME_SIZE = 6;

    private static final int BASE_DOWN_OFFSET = 40;
    private static final int TRACK_DOWN_OFFSET = 6;
    private static final int HOME_DOWN_OFFSET = 2;

    private GameController controller;
    private List<Player> domainPlayers = new ArrayList<>();
    private List<Piece> highlightedPieces = new ArrayList<>();
    private Player activePlayer; // the player whose box is blinking
    private int lastDiceValue = 0;

    // ---- what the message box shows (see showTurn / showRolled / showRollAgain)
    private enum HudMode {
        NONE, TURN, ROLL_AGAIN, ROLLED
    }

    private HudMode hudMode = HudMode.NONE;
    private Player hudNextTurn;
    private static final String INVALID_MOVE_NOTE = "invalid move!";
    private boolean invalidMoveVisible = false;
    private Player hudPlayer;
    private int hudValue;
    private String hudNote = "";
    private final java.util.ArrayDeque<Runnable> hudQueue = new java.util.ArrayDeque<>();
    private long hudBlockedUntil = 0L;
    private final Timer invalidMoveTimer = new Timer(2000, e -> {
        invalidMoveVisible = false;

        if (hudNextTurn != null) {
            hudMode = HudMode.TURN;
            hudPlayer = hudNextTurn;
            hudNextTurn = null;
            hudValue = 0;
            hudNote = "";
        }

        repaintBoard();
    });

    private static final String BOARD_IMAGE_PATH = "resources/board.png";
    private static final String[] PIECE_SEARCH_DIRS = {
            "resources/pieces/",
            "resources/piece/",
            "resources/"
    };

    // ---- motion (all done in code, no sprite sheets)
    private static final int FRAME_MS = 16; // ~60 fps while something is moving
    private static final int WALK_HOP_MS = 150; // one square
    private static final double WALK_HOP_HEIGHT = 16;
    private static final int DEPLOY_HOP_MS = 300; // base -> start square
    private static final double DEPLOY_HOP_HEIGHT = 42;
    private static final int RETURN_HOP_MS = 420; // captured piece flies back to its base
    private static final double RETURN_HOP_HEIGHT = 70;
    private static final int CAPTURE_EFFECT_MS = 450;
    private static final int SPRITE_SUPERSAMPLE = 2;
    private static final int FX_PIXEL = 4; // one "pixel" of shadows and effects
    private static final int TURN_MIN_DX = 6; // squares closer than this horizontally count as vertical
    private static final GameRules GEOMETRY_RULES = new GameRules(); // only used for start squares

    // ---- message box in the left column, under the p3 box
    private static final int HUD_BOX_X = 24;
    private static final int HUD_BOX_Y = 126;
    private static final int HUD_BOX_W = 240;
    private static final int HUD_PAD = 16;
    private static final int MSG_SIZE = 28; // size of "p1 turn", "p1 rolled"
    private static final int NOTE_SIZE = 20;
    private static final int NUMBER_SIZE = 120; // the rolled number
    private static final int ROLLED_HOLD_MS = 1200; // "rolled n" stays at least this long when the turn passes on
    private static final int PICK_BOUNCE = 8; // how high a pickable piece hops while waiting
    private static final Color HUD_TEXT = new Color(24, 26, 36);
    private static final Color HUD_OUTLINE = new Color(24, 30, 48);
    private static final Color DICE_RED = new Color(232, 24, 48);
    private static final Color DICE_OUTLINE = new Color(86, 0, 14);

    private static final int SLOT_MARGIN_X = 24;
    private static final int SLOT_MARGIN_Y = 20;
    private static final int SLOT_W = 240;
    private static final int SLOT_H = 74;
    private static final Color SLOT_BG = new Color(34, 51, 72);
    private static final int SLOT_GROW_W = 16; // the player whose turn it is gets a bigger box
    private static final int SLOT_GROW_H = 8;

    // ---- action buttons & center-board dice overlay
    private static final int ACTION_BTN_W = 220;
    private static final int ACTION_BTN_H = 78;
    private static final int ROLL_BTN_X = Theme.WIN_W - SLOT_MARGIN_X - ACTION_BTN_W;
    private static final int ROLL_BTN_Y = 120;
    private static final int EXIT_BTN_X = Theme.WIN_W - SLOT_MARGIN_X - ACTION_BTN_W;
    private static final int EXIT_BTN_Y = 420;
    private static final int DICE_PANEL_SIZE = 120; // the dice art is 120 px: drawn 1:1 it stays sharp
    private static final int DICE_PANEL_X = (Theme.WIN_W - DICE_PANEL_SIZE) / 2;
    private static final int DICE_PANEL_Y = (Theme.WIN_H - DICE_PANEL_SIZE) / 2;

    // ---- consistent piece size & base anchor so jumping never pops or drifts
    private static final int PIECE_W = 64;
    private static final int PIECE_H = 86;
    private static final int FOOT_OFFSET_Y = 4;

    // ---- fallback 13x13 Ludo grid mapped onto board.png inside 1280x860 window
    private static final int GRID_SIZE = 13;
    private static final int BOARD_LEFT = 335;
    private static final int BOARD_TOP = 125;
    private static final int BOARD_SIZE = 610;

    private static final int LABEL_SCALE = 1;
    private static final int LABEL_SPACING = -14;
    private static final int LABEL_WORD_SPACING = 14;
    private static final int GLYPH_CELL_PX = 32;

    private static final Point[] FALLBACK_TRACK_GRID = buildFallbackTrackGrid();
    private static final Map<PlayerColor, Point[]> FALLBACK_HOME_GRIDS = buildFallbackHomeGrids();

    private enum PickTarget {
        TRACK, BASE, HOME
    }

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

    /**
     * What was drawn for each piece in the last frame; used to find the piece under
     * the mouse.
     */
    private static final class PieceHit {
        Piece piece;
        BufferedImage sprite;
        double left, top, w, h;
        boolean flip;
        boolean pickable;
    }

    private final List<PieceHit> pieceHits = new ArrayList<>(); // back to front
    private final Map<PlayerColor, BufferedImage> whiteSprites = new EnumMap<>(PlayerColor.class);
    private Piece hoveredPiece;
    private final Map<PlayerColor, BufferedImage> staticSprites = new EnumMap<>(PlayerColor.class);
    private final Map<Piece, Integer> lastKnownPositions = new LinkedHashMap<>();

    // ---- custom coordinates loaded from board_points.properties
    private final Point[] customTrackPoints = new Point[TRACK_SIZE];
    private final Map<PlayerColor, Point[]> customBasePoints = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, Point[]> customHomePoints = new EnumMap<>(PlayerColor.class);

    // ---- calibration state
    private PickTarget pickTarget = PickTarget.TRACK;
    private PlayerColor pickColor = PlayerColor.GREEN;
    private int nextTrackIndex = 0;
    private int nextBaseIndex = 0;
    private int nextHomeIndex = 0;
    private final List<String> pickedPreviewLines = new ArrayList<>();

    private BufferedImage boardImage;

    // ---- animation state (only touched from the Swing thread)
    private final Map<Piece, PieceAnimation> anims = new LinkedHashMap<>();
    private final List<CaptureEffect> captureEffects = new ArrayList<>();
    private final Timer animTimer;
    private final Timer hudTimer; // waits for the dice, then shows the queued message
    private final Timer pulseTimer; // makes the active player's box blink
    private final Map<Piece, Boolean> lastFacingRight = new HashMap<>();

    /** A burst drawn on the square where a piece was captured. */
    private static final class CaptureEffect {
        final Point center;
        final Color color;
        final long startMs;

        CaptureEffect(Point center, Color color, long startMs) {
            this.center = center;
            this.color = color;
            this.startMs = startMs;
        }
    }

    /** One piece to draw this frame. */
    private static final class PieceDraw {
        final Piece piece;
        final double x, y, lift, scaleX, scaleY, hopHeight;
        final int layer; // 0 = standing, 1 = flying home, 2 = the piece that just moved
        final boolean pickable;
        final boolean facingRight;

        PieceDraw(Piece piece, double x, double y, double lift, double scaleX, double scaleY,
                  double hopHeight, int layer, boolean pickable, boolean facingRight) {
            this.piece = piece;
            this.x = x;
            this.y = y;
            this.lift = lift;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.hopHeight = hopHeight;
            this.layer = layer;
            this.pickable = pickable;
            this.facingRight = facingRight;
        }
    }

    private JFrame frame;
    private JPanel gamePanel;
    private PixelRoundButton rollDiceButton;
    private PixelRoundButton exitButton;
    private ExitConfirmPanel exitConfirm;
    private DiceRollView diceRollView;
    private WinnerPanel winnerPanel; // podium + fireworks, shown when the game is over
    private Timer winnerTimer; // waits for the last hop to land before showing it
    private static final int WINNER_DELAY_MS = 700;

    public GameView(List<GameSetupView.PlayerSetupData> players) {
        this.players = (players != null)
                ? new ArrayList<>(players)
                : new ArrayList<>();

        for (PlayerColor c : PlayerColor.values()) {
            customBasePoints.put(c, new Point[4]);
            customHomePoints.put(c, new Point[HOME_SIZE]);
        }

        loadBoardImage();
        loadPieceAssets();
        loadCustomBoardPoints();

        animTimer = new Timer(FRAME_MS, e -> onAnimTick());
        hudTimer = new Timer(50, e -> flushHud());
        pulseTimer = new Timer(70, e -> {
            if (activePlayer != null)
                repaintBoard();
        });
    }

    private void loadCustomBoardPoints() {
        File file = new File(BOARD_POINTS_PATH);
        if (!file.exists())
            return;

        Properties props = new Properties();
        // File I/O: read UTF-8 board coordinates and close the reader automatically.
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException ex) {
            System.err.println("Failed to load " + BOARD_POINTS_PATH + ": " + ex.getMessage());
            return;
        }

        for (int i = 0; i < customTrackPoints.length; i++) {
            Point p = parsePoint(props.getProperty("track." + i));
            if (p != null)
                customTrackPoints[i] = p;
        }

        for (PlayerColor c : PlayerColor.values()) {
            Point[] bases = customBasePoints.get(c);
            for (int i = 0; i < bases.length; i++) {
                Point p = parsePoint(props.getProperty("base." + c.name() + "." + i));
                if (p != null)
                    bases[i] = p;
            }

            Point[] homes = customHomePoints.get(c);
            for (int i = 0; i < homes.length; i++) {
                Point p = parsePoint(props.getProperty("home." + c.name() + "." + i));
                if (p != null)
                    homes[i] = p;
            }
        }
    }

    private Point parsePoint(String raw) {
        if (raw == null || raw.trim().isEmpty())
            return null;
        String[] parts = raw.trim().split("\\s*,\\s*");
        if (parts.length != 2)
            return null;
        try {
            return new Point(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Point[] buildFallbackTrackGrid() {
        int[][] coords = {
                { 5, 0 }, { 5, 1 }, { 5, 2 }, { 5, 3 }, { 5, 4 },
                { 4, 5 }, { 3, 5 }, { 2, 5 }, { 1, 5 }, { 0, 6 },
                { 0, 7 }, { 1, 7 }, { 2, 7 }, { 3, 7 }, { 4, 7 },
                { 5, 8 }, { 5, 9 }, { 5, 10 }, { 5, 11 }, { 6, 12 },
                { 7, 12 }, { 7, 11 }, { 7, 10 }, { 7, 9 }, { 7, 8 },
                { 8, 7 }, { 9, 7 }, { 10, 7 }, { 11, 7 }, { 12, 6 },
                { 12, 5 }, { 11, 5 }, { 10, 5 }, { 9, 5 }, { 8, 5 },
                { 7, 4 }, { 7, 3 }, { 7, 2 }, { 7, 1 }, { 6, 0 }
        };
        Point[] pts = new Point[coords.length];
        for (int i = 0; i < coords.length; i++) {
            pts[i] = new Point(coords[i][0], coords[i][1]);
        }
        return pts;
    }

    private static Map<PlayerColor, Point[]> buildFallbackHomeGrids() {
        Map<PlayerColor, Point[]> map = new EnumMap<>(PlayerColor.class);
        map.put(PlayerColor.RED, new Point[] {
                new Point(6, 1), new Point(6, 2), new Point(6, 3), new Point(6, 4), new Point(6, 5), new Point(6, 6)
        });
        map.put(PlayerColor.BLUE, new Point[] {
                new Point(11, 6), new Point(10, 6), new Point(9, 6), new Point(8, 6), new Point(7, 6), new Point(6, 6)
        });
        map.put(PlayerColor.YELLOW, new Point[] {
                new Point(6, 11), new Point(6, 10), new Point(6, 9), new Point(6, 8), new Point(6, 7), new Point(6, 6)
        });
        map.put(PlayerColor.GREEN, new Point[] {
                new Point(1, 6), new Point(2, 6), new Point(3, 6), new Point(4, 6), new Point(5, 6), new Point(6, 6)
        });
        return map;
    }

    private Point gridToPixel(double col, double row) {
        double cell = (double) BOARD_SIZE / GRID_SIZE;
        int px = (int) Math.round(BOARD_LEFT + (col + 0.5) * cell);
        int py = (int) Math.round(BOARD_TOP + (row + 0.5) * cell);
        return new Point(px, py);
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

    private void loadPieceAssets() {
        loadColorAsset(PlayerColor.BLUE, "blue");
        loadColorAsset(PlayerColor.GREEN, "green");
        loadColorAsset(PlayerColor.RED, "pink");
        loadColorAsset(PlayerColor.YELLOW, "yellow");
    }

    private void loadColorAsset(PlayerColor color, String baseName) {
        File staticFile = findExistingFile(
                baseName + ".png",
                baseName + ".jpg",
                baseName + ".jpeg");
        if (staticFile == null) {
            System.err.println("Piece sprite not found for " + color + " (" + baseName + ".png)");
            return;
        }
        try {
            BufferedImage raw = keyOutSolidBackground(ImageIO.read(staticFile));
            if (raw == null)
                return;
            // Shrink ONCE, here. Never scale the 765x1024 original inside the paint loop.
            staticSprites.put(color, scaleSmooth(raw,
                    PIECE_W * SPRITE_SUPERSAMPLE, PIECE_H * SPRITE_SUPERSAMPLE));
        } catch (IOException ex) {
            System.err.println("Failed to load piece sprite for " + color + ": " + ex.getMessage());
        }
    }

    /**
     * Halves the image step by step (bilinear), then a last step to the exact size:
     * no jagged edges.
     */
    private static BufferedImage scaleSmooth(BufferedImage src, int targetW, int targetH) {
        BufferedImage cur = src;
        int w = src.getWidth();
        int h = src.getHeight();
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

    private File findExistingFile(String... names) {
        for (String dir : PIECE_SEARCH_DIRS) {
            for (String name : names) {
                File f = new File(dir + name);
                if (f.exists())
                    return f;
            }
        }
        return null;
    }

    private BufferedImage keyOutSolidBackground(BufferedImage src) {
        if (src == null)
            return null;
        BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = argb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(src, 0, 0, null);
        g.dispose();

        int cornerRgb = argb.getRGB(0, 0);
        int cornerAlpha = (cornerRgb >> 24) & 0xff;
        if (cornerAlpha < 30) {
            return argb;
        }

        int cr = (cornerRgb >> 16) & 0xff;
        int cg = (cornerRgb >> 8) & 0xff;
        int cb = cornerRgb & 0xff;

        boolean whiteBg = cr > 245 && cg > 245 && cb > 245;
        boolean blackBg = cr < 10 && cg < 10 && cb < 10;
        if (!whiteBg && !blackBg)
            return argb;

        for (int y = 0; y < argb.getHeight(); y++) {
            for (int x = 0; x < argb.getWidth(); x++) {
                int px = argb.getRGB(x, y);
                int r = (px >> 16) & 0xff;
                int gr = (px >> 8) & 0xff;
                int b = px & 0xff;
                if ((whiteBg && r > 248 && gr > 248 && b > 248)
                        || (blackBg && r < 8 && gr < 8 && b < 8)) {
                    argb.setRGB(x, y, 0x00000000);
                }
            }
        }
        return argb;
    }

    public void setController(GameController controller) {
        this.controller = controller;
        syncPlayersFromController();
    }

    private void syncPlayersFromController() {
        if (controller == null || controller.getGame() == null || controller.getGame().getPlayers() == null) {
            return;
        }
        List<Player> updated = new ArrayList<>(controller.getGame().getPlayers());
        detectMovedOrCapturedPieces(updated);
        this.domainPlayers = updated;
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }

    private void repaintBoard() {
        if (gamePanel != null)
            gamePanel.repaint();
    }

    private void startAnimTimer() {
        if (!animTimer.isRunning())
            animTimer.start();
    }

    private void onAnimTick() {
        long now = nowMs();
        anims.values().removeIf(a -> a.isFinished(now));
        captureEffects.removeIf(fx -> now - fx.startMs > CAPTURE_EFFECT_MS);

        refreshRollButtonState(); // re-enables "roll" as soon as the last hop has landed
        repaintBoard();

        if (anims.isEmpty() && captureEffects.isEmpty() && highlightedPieces.isEmpty()) {
            animTimer.stop();
        }
    }

    /**
     * True while the dice rolls or a piece is moving: the player must not roll or
     * click a piece.
     */
    private boolean isBusy() {
        if (diceRollView != null && diceRollView.isRolling())
            return true;
        long now = nowMs();
        for (PieceAnimation a : anims.values()) {
            if (a.isPlayingMotion(now))
                return true;
        }
        return false;
    }

    /**
     * Compares every piece with where it was the last time we looked.
     * The model has already moved by now, so this is where animations are created.
     * The very first sight of a piece (GameController's constructor) only records
     * its square.
     */
    // Q&A 06 - Compare each piece's model position with its last recorded position.
    // Movement starts a walk animation. A return to base triggers the capture animation.
    private void detectMovedOrCapturedPieces(List<Player> updatedPlayers) {
        long now = nowMs();
        long landingMs = now;
        Map<Piece, Integer> sentHome = new LinkedHashMap<>();

        for (Player p : updatedPlayers) {
            if (p == null || p.getPieces() == null)
                continue;
            for (Piece piece : p.getPieces()) {
                if (piece == null)
                    continue;

                int currPos = piece.getPosition();
                Integer prevPos = lastKnownPositions.put(piece, currPos);
                if (prevPos == null || prevPos == currPos)
                    continue;

                if (piece.isInBase()) {
                    sentHome.put(piece, prevPos); // captured
                } else {
                    PieceAnimation anim = startMoveAnimation(piece, prevPos, currPos, now);
                    if (anim != null)
                        landingMs = Math.max(landingMs, anim.landingMs());
                }
            }
        }

        // captured pieces take off at the moment the capturing piece lands on their
        // square
        for (Map.Entry<Piece, Integer> entry : sentHome.entrySet()) {
            startReturnAnimation(entry.getKey(), entry.getValue(), landingMs);
        }

        if (!anims.isEmpty()) {
            startAnimTimer();
            repaintBoard();
        }
    }

    private PieceAnimation startMoveAnimation(Piece piece, int fromPos, int toPos, long startMs) {
        List<Point> path = buildWalkPath(piece, fromPos, toPos);
        if (path.size() < 2)
            return null;

        boolean leavingBase = fromPos < 0;
        PieceAnimation anim = new PieceAnimation(
                path,
                startMs,
                leavingBase ? DEPLOY_HOP_MS : WALK_HOP_MS,
                leavingBase ? DEPLOY_HOP_HEIGHT : WALK_HOP_HEIGHT);
        anims.put(piece, anim);
        return anim;
    }

    /**
     * Foot positions of every square the piece passes through, start square first.
     */
    private List<Point> buildWalkPath(Piece piece, int fromPos, int toPos) {
        List<Point> path = new ArrayList<>();
        path.add(resolvePieceAnchorAtPosition(piece, fromPos));

        boolean fromTrack = fromPos >= 0 && fromPos < GameRules.HOME_POSITION_OFFSET;
        boolean toHome = toPos >= GameRules.HOME_POSITION_OFFSET;

        if (fromPos < 0 || (fromTrack && toHome)) {
            // base -> start square, or home gate -> first home square: always exactly one
            // hop
            path.add(resolvePieceAnchorAtPosition(piece, toPos));
        } else if (toHome) {
            // inside the home column: one hop per square
            for (int pos = fromPos + 1; pos <= toPos; pos++) {
                path.add(resolvePieceAnchorAtPosition(piece, pos));
            }
        } else {
            // main loop: one hop per square, wrapping around 39 -> 0
            int steps = Math.floorMod(toPos - fromPos, TRACK_SIZE);
            for (int s = 1; s <= steps; s++) {
                path.add(resolvePieceAnchorAtPosition(piece, Math.floorMod(fromPos + s, TRACK_SIZE)));
            }
        }
        return path;
    }

    private void startReturnAnimation(Piece piece, int fromPos, long startMs) {
        Point from = resolvePieceAnchorAtPosition(piece, fromPos);
        Point homeSpot = resolvePieceAnchorAtPosition(piece, Piece.BASE_POSITION);

        anims.put(piece, new PieceAnimation(
                java.util.Arrays.asList(from, homeSpot), startMs, RETURN_HOP_MS, RETURN_HOP_HEIGHT).drawBehind());
        captureEffects.add(new CaptureEffect(from, colorFor(piece.getColor()), startMs));
    }

    public void triggerCaptureEffect(Point worldPoint, Color color) {
        if (worldPoint == null)
            return;
        captureEffects.add(new CaptureEffect(new Point(worldPoint),
                (color != null) ? color : Theme.ERROR, nowMs()));
        startAnimTimer();
        repaintBoard();
    }

    private void refreshRollButtonState() {
        if (rollDiceButton == null)
            return;
        boolean canRoll = !isBusy() && (controller == null
                || controller.getPhase() == GameController.TurnPhase.WAITING_FOR_ROLL);
        if (rollDiceButton.isEnabled() != canRoll) {
            rollDiceButton.setEnabled(canRoll);
            rollDiceButton.repaint();
        }
    }

    public void updateBoard(List<Player> players) {
        List<Player> list = (players != null) ? new ArrayList<>(players) : new ArrayList<>();
        detectMovedOrCapturedPieces(list);
        this.domainPlayers = list;
        refreshRollButtonState();
        if (frame != null)
            frame.repaint();
    }

    public void showDice(int diceValue) {
        this.lastDiceValue = diceValue;
        syncPlayersFromController();

        // the roll button was pressed: finish any pending turn text, then clear the box
        drainHudQueue();
        invalidMoveTimer.stop();
        invalidMoveVisible = false;
        hudMode = HudMode.NONE;
        hudNextTurn = null;
        hudValue = 0;
        hudNote = "";

        if (rollDiceButton != null) {
            rollDiceButton.setEnabled(false);
        }
        if (diceRollView != null && diceValue >= 1 && diceValue <= 6) {
            diceRollView.setLocation(
                    (gamePanel.getWidth() > 0 ? gamePanel.getWidth() : Theme.WIN_W) / 2 - DICE_PANEL_SIZE / 2,
                    (gamePanel.getHeight() > 0 ? gamePanel.getHeight() : Theme.WIN_H) / 2 - DICE_PANEL_SIZE / 2);
            gamePanel.setComponentZOrder(diceRollView, exitConfirm != null ? 1 : 0);
            diceRollView.playRoll(diceValue, () -> {
                refreshRollButtonState();
                flushHud(); // the result may be shown now
                repaintBoard();
            });
        } else {
            refreshRollButtonState();
            flushHud();
            repaintBoard();
        }
    }

    public void highlightValidPieces(List<Piece> validPieces) {
        this.highlightedPieces = (validPieces != null) ? new ArrayList<>(validPieces) : new ArrayList<>();
        if (!highlightedPieces.isEmpty())
            startAnimTimer(); // pickable pieces bounce while waiting
        refreshRollButtonState();
        if (frame != null)
            frame.repaint();
    }

    // ------------------------------------------------------------------ message
    // box

    /**
     * Runs now, or once the dice has stopped (a result must never appear before the
     * dice shows it).
     */
    private void hudDo(Runnable action) {
        hudQueue.add(action);
        flushHud();
    }

    private void flushHud() {
        while (!hudQueue.isEmpty()) {
            boolean blocked = (diceRollView != null && diceRollView.isRolling()) || nowMs() < hudBlockedUntil;
            if (blocked) {
                if (!hudTimer.isRunning())
                    hudTimer.start();
                return;
            }
            hudQueue.poll().run();
        }
        hudTimer.stop();
        repaintBoard();
    }

    private void drainHudQueue() {
        while (!hudQueue.isEmpty())
            hudQueue.poll().run();
        hudBlockedUntil = 0L;
        hudTimer.stop();
    }

    /**
     * "p1 turn": shown at the start of a turn, gone as soon as the roll button is
     * pressed.
     */
    public void showTurn(Player currentPlayer) {
        syncPlayersFromController();
        hudDo(() -> {
            activePlayer = currentPlayer;
            if (hudMode == HudMode.ROLLED && invalidMoveVisible) {
                // Keep the invalid roll and next player's name until the message expires.
                hudNextTurn = currentPlayer;
            } else {
                hudMode = HudMode.TURN;
                hudPlayer = currentPlayer;
                hudNextTurn = null;
                hudValue = 0;
                hudNote = "";
            }
            refreshRollButtonState();
            repaintBoard();
        });
    }

    /** "p1 rolls again": after a 6, gone as soon as the roll button is pressed. */
    public void showRollAgain(Player player) {
        hudDo(() -> {
            hudMode = HudMode.ROLL_AGAIN;
            hudPlayer = player;
            hudValue = 0;
            hudNote = "";
            repaintBoard();
        });
    }

    public void showRolled(Player player, int value) {
        showRolled(player, value, true);
    }

    public void showRolled(Player player, int value, boolean canMove) {
        hudDo(() -> {
            hudMode = HudMode.ROLLED;
            hudPlayer = player;
            hudNextTurn = null;
            hudValue = value;
            hudNote = "";

            invalidMoveTimer.stop();
            invalidMoveVisible = !canMove;
            if (invalidMoveVisible) {
                invalidMoveTimer.setRepeats(false);
                invalidMoveTimer.restart();
            }

            hudBlockedUntil = nowMs() + ROLLED_HOLD_MS;
            repaintBoard();
        });
    }

    public void showMessage(String message) {
        hudNote = (message != null) ? message : "";
        repaintBoard();
    }

    public void showGameOver(List<Player> rankedPlayers) {
        syncPlayersFromController(); // starts the animation of the last piece walking home
        if (rollDiceButton != null) {
            rollDiceButton.setEnabled(false);
        }
        highlightedPieces.clear();
        hoveredPiece = null;
        hudDo(() -> {
            invalidMoveTimer.stop();
            invalidMoveVisible = false;
            hudMode = HudMode.NONE;
            hudPlayer = null;
            hudNextTurn = null;
            hudNote = "game over";
            repaintBoard();
        });

        final List<Player> ranked = sortByFinish(rankedPlayers);
        if (winnerTimer != null)
            winnerTimer.stop();
        final long[] calmSince = { 0L };
        winnerTimer = new Timer(100, null);
        winnerTimer.addActionListener(e -> {
            // wait until the dice and every piece have stopped, then a short pause
            if (isBusy() || !anims.isEmpty() || !captureEffects.isEmpty()) {
                calmSince[0] = 0L;
                return;
            }
            long now = nowMs();
            if (calmSince[0] == 0L)
                calmSince[0] = now;
            if (now - calmSince[0] < WINNER_DELAY_MS)
                return;
            winnerTimer.stop();
            showWinnerPanel(ranked);
        });
        winnerTimer.start();
    }

    /**
     * Finished players first (1st, 2nd, 3rd), anyone who has not finished goes
     * last.
     */
    private List<Player> sortByFinish(List<Player> source) {
        List<Player> list = (source != null) ? new ArrayList<>(source) : new ArrayList<>(getEffectivePlayers());
        list.sort(Comparator.<Player>comparingInt(
                p -> p.getFinishingRank() > 0 ? p.getFinishingRank() : Integer.MAX_VALUE));
        return list;
    }

    private void showWinnerPanel(List<Player> ranked) {
        if (gamePanel == null || winnerPanel != null)
            return;

        List<String> names = new ArrayList<>();
        List<Color> colors = new ArrayList<>();
        for (Player p : ranked) {
            names.add(p.getName() != null ? p.getName() : "?");
            colors.add(colorFor(p.getColor()));
        }
        System.out.println("Setup players: " + players.size());
        System.out.println("Ranked names: " + names);

        pulseTimer.stop(); // nothing blinks under the overlay any more
        winnerPanel = new WinnerPanel(
                gamePanel.getWidth() > 0 ? gamePanel.getWidth() : Theme.WIN_W,
                gamePanel.getHeight() > 0 ? gamePanel.getHeight() : Theme.WIN_H,
                names, colors, this::playAgain, this::backToMenu);
        gamePanel.add(winnerPanel);
        gamePanel.setComponentZOrder(winnerPanel, 0); // above everything else
        gamePanel.revalidate();
        gamePanel.repaint();
    }

    /**
     * Exit pressed on the winner screen: close the game window and open the main
     * menu again.
     */
    private void backToMenu() {
        closeWindow();
        new MenuView().displayWindow();
    }

    private void playAgain() {
        closeWindow();
        new MenuView().startNewGame();
    }

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Game");
        if (!pulseTimer.isRunning())
            pulseTimer.start();

        gamePanel = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2d = (Graphics2D) g.create();

                g2d.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                if (boardImage != null) {
                    g2d.drawImage(
                            boardImage,
                            0,
                            0,
                            getWidth(),
                            getHeight(),
                            null);
                }

                drawCornerPlayers(g2d, getWidth(), getHeight());
                drawHudInfo(g2d);
                drawPieces(g2d);
                drawCaptureEffect(g2d);
                if (CALIBRATION_MODE) {
                    drawCalibrationOverlay(g2d);
                }

                g2d.dispose();
            }
        };

        gamePanel.setPreferredSize(
                new Dimension(Theme.WIN_W, Theme.WIN_H));
        gamePanel.setFocusable(true);

        addActionButtons();
        addPieceClickListener();
        if (CALIBRATION_MODE) {
            addCalibrationKeyListener();
        }
        refreshRollButtonState();

        Theme.showFrame(frame, gamePanel);
        if (CALIBRATION_MODE) {
            SwingUtilities.invokeLater(() -> {
                gamePanel.requestFocusInWindow();
                System.out.println(
                        "[CALIBRATION] Keys: 1=TRACK (0..39), 2=BASE (0..3), 3=HOME (0..5) | G/R/Y/B=color | Backspace=undo");
            });
        }
    }

    private void addCalibrationKeyListener() {
        gamePanel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                switch (Character.toUpperCase(e.getKeyChar())) {
                    case '1':
                        pickTarget = PickTarget.TRACK;
                        System.out.println("[CALIBRATION] Mode -> TRACK (next index = " + nextTrackIndex + ")");
                        break;
                    case '2':
                        pickTarget = PickTarget.BASE;
                        System.out.println(
                                "[CALIBRATION] Mode -> BASE " + pickColor + " (next index = " + nextBaseIndex + ")");
                        break;
                    case '3':
                        pickTarget = PickTarget.HOME;
                        System.out.println(
                                "[CALIBRATION] Mode -> HOME " + pickColor + " (next index = " + nextHomeIndex + ")");
                        break;
                    case 'G':
                        pickColor = PlayerColor.GREEN;
                        nextBaseIndex = 0;
                        nextHomeIndex = 0;
                        System.out.println("[CALIBRATION] Color -> GREEN");
                        break;
                    case 'R':
                        pickColor = PlayerColor.RED;
                        nextBaseIndex = 0;
                        nextHomeIndex = 0;
                        System.out.println("[CALIBRATION] Color -> RED");
                        break;
                    case 'Y':
                        pickColor = PlayerColor.YELLOW;
                        nextBaseIndex = 0;
                        nextHomeIndex = 0;
                        System.out.println("[CALIBRATION] Color -> YELLOW");
                        break;
                    case 'B':
                        pickColor = PlayerColor.BLUE;
                        nextBaseIndex = 0;
                        nextHomeIndex = 0;
                        System.out.println("[CALIBRATION] Color -> BLUE");
                        break;
                    case KeyEvent.VK_BACK_SPACE:
                        if (pickTarget == PickTarget.TRACK && nextTrackIndex > 0) {
                            nextTrackIndex--;
                            customTrackPoints[nextTrackIndex] = null;
                        } else if (pickTarget == PickTarget.BASE && nextBaseIndex > 0) {
                            nextBaseIndex--;
                            customBasePoints.get(pickColor)[nextBaseIndex] = null;
                        } else if (pickTarget == PickTarget.HOME && nextHomeIndex > 0) {
                            nextHomeIndex--;
                            customHomePoints.get(pickColor)[nextHomeIndex] = null;
                        }
                        if (!pickedPreviewLines.isEmpty()) {
                            pickedPreviewLines.remove(pickedPreviewLines.size() - 1);
                        }
                        System.out.println("[CALIBRATION] Undid last point");
                        break;
                    default:
                        return;
                }
                if (frame != null)
                    frame.repaint();
            }
        });
    }

    private void handleCalibrationClick(Point pt) {
        String key;
        if (pickTarget == PickTarget.TRACK) {
            int idx = Math.floorMod(nextTrackIndex++, TRACK_SIZE);
            customTrackPoints[idx] = new Point(pt.x, pt.y);
            key = "track." + idx;
        } else if (pickTarget == PickTarget.BASE) {
            Point[] arr = customBasePoints.get(pickColor);
            int idx = Math.floorMod(nextBaseIndex++, arr.length);
            arr[idx] = new Point(pt.x, pt.y);
            key = "base." + pickColor.name() + "." + idx;
            if (nextBaseIndex >= arr.length)
                nextBaseIndex = 0;
        } else {
            Point[] arr = customHomePoints.get(pickColor);
            int idx = Math.floorMod(nextHomeIndex++, arr.length);
            arr[idx] = new Point(pt.x, pt.y);
            key = "home." + pickColor.name() + "." + idx;
            if (nextHomeIndex >= arr.length)
                nextHomeIndex = 0;
        }

        String line = key + "=" + pt.x + "," + pt.y;
        System.out.println(line);
        pickedPreviewLines.add(line);
        if (frame != null)
            frame.repaint();
    }

    private void drawCalibrationOverlay(Graphics2D g2d) {
        Graphics2D g = (Graphics2D) g2d.create();
        g.setColor(new Color(20, 28, 38, 215));
        g.fillRect(16, 360, 290, 140);
        g.setColor(Theme.ACCENT);
        g.drawRect(16, 360, 290, 140);

        PixelFont font = PixelFont.getInstance();
        g.setColor(Color.WHITE);
        font.draw(g, "pick mode " + pickTarget + " " + pickColor, 26, 382, 16, Color.WHITE);
        font.draw(g, "1 track 2 base 3 home", 26, 402, 16, Color.WHITE);

        int nextIdx = (pickTarget == PickTarget.TRACK) ? nextTrackIndex
                : (pickTarget == PickTarget.BASE) ? nextBaseIndex : nextHomeIndex;
        font.draw(g, "next index " + nextIdx, 26, 422, 16, Color.WHITE);

        int start = Math.max(0, pickedPreviewLines.size() - 3);
        int y = 446;
        for (int i = start; i < pickedPreviewLines.size(); i++) {
            font.draw(g, pickedPreviewLines.get(i), 26, y, 16, Color.WHITE);
            y += 18;
        }

        for (int i = 0; i < customTrackPoints.length; i++) {
            Point p = customTrackPoints[i];
            if (p != null) {
                g.setColor(new Color(255, 90, 90));
                g.fillOval(p.x - 4, p.y - 4, 8, 8);
                font.draw(g, String.valueOf(i), p.x + 8, p.y - 2, 14, new Color(255, 90, 90));
            }
        }
        g.dispose();
    }

    private void addActionButtons() {
        rollDiceButton = new PixelRoundButton(
                "roll",
                ROLL_BTN_X, ROLL_BTN_Y, ACTION_BTN_W, ACTION_BTN_H,
                new Color(22, 101, 52), // dark green border
                new Color(134, 239, 172, 165), // light, slightly see-through green
                new Color(14, 70, 36));
        // Q&A 05 - Swing calls this ActionListener lambda when the user clicks Roll.
        // The listener forwards the action to the controller, which decides the next phase.
        rollDiceButton.addActionListener(e -> {
            if (controller != null) {
                controller.rollDice();
            } else {
                System.out.println("Roll dice clicked (controller not set)");
            }
        });

        exitButton = new PixelRoundButton(
                "exit",
                EXIT_BTN_X, EXIT_BTN_Y, ACTION_BTN_W, ACTION_BTN_H,
                new Color(150, 20, 38), // dark red border
                new Color(252, 129, 129, 165), // light, slightly see-through red
                new Color(110, 12, 28));
        exitButton.addActionListener(e -> showExitConfirm());

        diceRollView = new DiceRollView(
                DICE_PANEL_X,
                DICE_PANEL_Y,
                DICE_PANEL_SIZE);

        exitConfirm = new ExitConfirmPanel(Theme.WIN_W, Theme.WIN_H,
                this::hideExitConfirm, this::confirmExit);

        gamePanel.add(rollDiceButton);
        gamePanel.add(exitButton);
        gamePanel.add(diceRollView);
        gamePanel.add(exitConfirm);
        gamePanel.setComponentZOrder(diceRollView, 0);
        gamePanel.setComponentZOrder(exitConfirm, 0); // always the top-most layer
    }

    private void showExitConfirm() {
        if (exitConfirm == null)
            return;
        exitConfirm.setVisible(true);
        gamePanel.setComponentZOrder(exitConfirm, 0);
        gamePanel.repaint();
    }

    private void hideExitConfirm() {
        if (exitConfirm != null)
            exitConfirm.setVisible(false);
        gamePanel.repaint();
    }

    private void confirmExit() {
        hideExitConfirm();

        if (controller != null) {
            controller.exitGame();
        } else {
            closeWindow();
        }

        new MenuView().displayWindow();
    }

    private void addPieceClickListener() {
        MouseAdapter pointerHandler = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e))
                    return;
                gamePanel.requestFocusInWindow();
                Point clickPt = e.getPoint();

                if (CALIBRATION_MODE) {
                    boolean clickedAction = (rollDiceButton != null && rollDiceButton.getBounds().contains(clickPt))
                            || (exitButton != null && exitButton.getBounds().contains(clickPt));
                    if (!clickedAction) {
                        handleCalibrationClick(clickPt);
                        return;
                    }
                }

                if (isBusy())
                    return; // dice rolling or a piece still hopping

                PieceHit target = hitAt(clickPt, true);
                if (target != null) {
                    Piece piece = target.piece;
                    if (controller != null) {
                        // Q&A 01 - Send the selected model Piece to the controller.
                        // On success, read the updated board back and animate the position changes.
                        boolean moved = controller.movePiece(piece);
                        System.out.println("[GameView] movePiece #" + piece.getPieceNumber()
                                + " (" + piece.getColor() + ") -> moved=" + moved
                                + ", state=" + piece.getState() + ", pos=" + piece.getPosition());
                        if (moved) {
                            highlightedPieces.clear();
                            hoveredPiece = null;
                            syncPlayersFromController(); // detects the move and starts the animation
                            refreshRollButtonState();
                            if (frame != null)
                                frame.repaint();
                        }
                    } else {
                        System.out.println("Move piece #" + piece.getPieceNumber() + " (" + piece.getColor() + ")");
                    }
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (CALIBRATION_MODE) {
                    gamePanel.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                    return;
                }
                PieceHit over = isBusy() ? null : hitAt(e.getPoint(), true);
                Piece now = (over != null) ? over.piece : null;
                if (now != hoveredPiece) {
                    hoveredPiece = now;
                    repaintBoard();
                }
                gamePanel.setCursor(Cursor.getPredefinedCursor(
                        over != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredPiece != null) {
                    hoveredPiece = null;
                    repaintBoard();
                }
            }
        };

        gamePanel.addMouseListener(pointerHandler);
        gamePanel.addMouseMotionListener(pointerHandler);
    }

    /**
     * Topmost piece whose drawn shape is under the point (a few pixels of slack so
     * thin parts are easy to hit).
     */
    private PieceHit hitAt(Point p, boolean onlyPickable) {
        int[][] probes = { { 0, 0 }, { -3, 0 }, { 3, 0 }, { 0, -3 }, { 0, 3 } };
        for (int i = pieceHits.size() - 1; i >= 0; i--) {
            PieceHit h = pieceHits.get(i);
            if (onlyPickable && !h.pickable)
                continue;
            for (int[] d : probes) {
                if (opaqueAt(h, p.x + d[0], p.y + d[1]))
                    return h;
            }
        }
        return null;
    }

    private static boolean opaqueAt(PieceHit h, double px, double py) {
        double u = (px - h.left) / h.w;
        double v = (py - h.top) / h.h;
        if (u < 0 || u >= 1 || v < 0 || v >= 1)
            return false;
        if (h.flip)
            u = 1 - u;
        int ix = (int) (u * h.sprite.getWidth());
        int iy = (int) (v * h.sprite.getHeight());
        return ((h.sprite.getRGB(ix, iy) >>> 24) & 0xff) > 60;
    }

    /**
     * The sprite painted solid white; drawn a few pixels around the hovered piece
     * it forms a white outline.
     */
    private BufferedImage whiteSprite(PlayerColor color, BufferedImage src) {
        return whiteSprites.computeIfAbsent(color, c -> {
            BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < src.getHeight(); y++) {
                for (int x = 0; x < src.getWidth(); x++) {
                    int a = (src.getRGB(x, y) >>> 24) & 0xff;
                    if (a > 0)
                        out.setRGB(x, y, (a << 24) | 0xFFFFFF);
                }
            }
            return out;
        });
    }

    private boolean isPieceHighlighted(Piece piece) {
        if (piece == null || highlightedPieces == null)
            return false;
        return highlightedPieces.contains(piece);
    }

    /** One row of the message box. */
    private static final class HudRow {
        final int height;
        final java.util.function.BiConsumer<Graphics2D, Integer> painter; // (graphics, top y)

        HudRow(int height, java.util.function.BiConsumer<Graphics2D, Integer> painter) {
            this.height = height;
            this.painter = painter;
        }
    }

    /**
     * One line: the player's name in the player's color, then a short plain text ("
     * turn", " rolled").
     */
    private HudRow headerRow(Player player, String tail, int innerW, int midX) {
        final String name = (player.getName() != null) ? player.getName().toLowerCase() : "?";
        final Color nameColor = (player.getColor() != null) ? colorFor(player.getColor()) : HUD_TEXT;
        final String tailText = tail;
        final PixelFont font = PixelFont.getInstance();
        return new HudRow(44, (g, top) -> {
            int size = font.fit(name + tailText, innerW, MSG_SIZE, 12);
            int total = font.width(size, name + tailText);
            int x = midX - total / 2;
            int midY = top + 22;
            font.drawOutlined(g, name, x, midY, size, nameColor, HUD_OUTLINE, 2);
            font.draw(g, tailText, x + font.width(size, name), midY, size, HUD_TEXT);
        });
    }

    /**
     * The message box under the p3 box: a short header, the rolled number and an
     * optional note.
     */
    private void drawHudInfo(Graphics2D g2d) {
        boolean hasHeader = hudMode != HudMode.NONE && hudPlayer != null;
        String visibleNote = invalidMoveVisible
                ? INVALID_MOVE_NOTE
                : hudNote;
        boolean hasNote = visibleNote != null && !visibleNote.isEmpty();
        if (!hasHeader && !hasNote)
            return;

        final PixelFont font = PixelFont.getInstance();
        final int innerW = HUD_BOX_W - 2 * HUD_PAD;
        final int midX = HUD_BOX_X + HUD_BOX_W / 2;
        List<HudRow> rows = new ArrayList<>();

        if (hasHeader) {
            String tail;
            switch (hudMode) {
                case TURN:
                    tail = " turn";
                    break;
                case ROLLED:
                    tail = " rolled";
                    break;
                default:
                    tail = "";
                    break; // ROLL_AGAIN: the name sits alone on its line
            }
            rows.add(headerRow(hudPlayer, tail, innerW, midX));

            if (hudMode == HudMode.ROLL_AGAIN) {
                rows.add(new HudRow(40,
                        (g, top) -> font.drawCentered(g, "rolls again", midX, top + 20, MSG_SIZE, HUD_TEXT)));
            }
            if (hudMode == HudMode.ROLLED) {
                final String number = String.valueOf(hudValue);
                int numH = font.glyphHeight(NUMBER_SIZE) + 36;
                rows.add(new HudRow(numH,
                        (g, top) -> font.drawCenteredOutlined(g, number, midX, top + numH / 2, NUMBER_SIZE,
                                DICE_RED, DICE_OUTLINE, 4)));
            }
        }

        if (hasNote) {
            if (hasHeader)
                rows.add(new HudRow(8, (g, top) -> {
                }));
            Color noteColor = invalidMoveVisible
                    ? new Color(210, 45, 55)
                    : HUD_TEXT;

            for (String line : wrapWords(font, NOTE_SIZE, visibleNote.toLowerCase(), innerW)) {
                rows.add(new HudRow(30, (g, top) ->
                        font.drawCentered(g, line, midX, top + 15, NOTE_SIZE, noteColor)));
            }
        }

        if (hudNextTurn != null) { // under an invalid roll: whose turn it is now
            rows.add(new HudRow(10, (g, top) -> {
            }));
            rows.add(headerRow(hudNextTurn, " turn", innerW, midX));
        }

        int contentH = 0;
        for (HudRow r : rows)
            contentH += r.height;
        int boxH = contentH + 2 * HUD_PAD;

        Graphics2D g = (Graphics2D) g2d.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        Area outer = PixelRoundButton.roundArea(HUD_BOX_X, HUD_BOX_Y, HUD_BOX_W, boxH, 4);
        Area inner = PixelRoundButton.roundArea(HUD_BOX_X + 4, HUD_BOX_Y + 4, HUD_BOX_W - 8, boxH - 8, 2);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g.setColor(new Color(80, 50, 25, 45)); // soft drop shadow like the player boxes
        g.translate(6, 8);
        g.fill(outer);
        g.translate(-6, -8);
        g.setColor(new Color(255, 255, 255, 195)); // slightly see-through white
        g.fill(inner);
        g.setColor(new Color(30, 36, 56));
        g.fill(ring);

        int y = HUD_BOX_Y + HUD_PAD;
        for (HudRow r : rows) {
            r.painter.accept(g, y);
            y += r.height;
        }
        g.dispose();
    }

    private List<String> wrapWords(PixelFont font, int size, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty())
                continue;
            String candidate = (line.length() == 0) ? word : line + " " + word;
            if (line.length() > 0 && font.width(size, candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0)
            lines.add(line.toString());
        return lines;
    }

    private void drawPieces(Graphics2D g2d) {
        pieceHits.clear();
        List<Player> playersToDraw = getEffectivePlayers();
        if (playersToDraw.isEmpty())
            return;

        long now = nowMs();
        boolean canPick = !isBusy();

        Graphics2D g = (Graphics2D) g2d.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        // 1) work out where every piece is right now
        List<PieceDraw> draws = new ArrayList<>();
        for (Player player : playersToDraw) {
            if (player == null || player.getPieces() == null)
                continue;

            for (Piece piece : player.getPieces()) {
                if (piece == null)
                    continue;

                PieceAnimation anim = anims.get(piece);
                if (piece.isFinished() && anim == null)
                    continue; // a finished piece stays visible until its last hop ends

                if (anim != null) {
                    PieceAnimation.Pose pose = anim.poseAt(now);
                    boolean right;
                    if (pose.heading != 0) {
                        right = pose.heading > 0; // face the way it is hopping
                    } else if (piece.isInBase() && now < anim.landingMs()) {
                        right = lastFacingRight.getOrDefault(piece, false); // waiting / flying straight up or down
                    } else {
                        right = restFacingRight(piece);
                    }
                    lastFacingRight.put(piece, right);
                    draws.add(new PieceDraw(piece, pose.x, pose.y, pose.lift, pose.scaleX, pose.scaleY,
                            anim.hopHeight(), anim.isInFront() ? 2 : 1, false, right));
                    anim.paintDust(g, now);
                } else {
                    Point anchor = resolvePieceAnchor(piece);

                    boolean pickable = canPick && isPieceHighlighted(piece);
                    double bounce = pickable ? PICK_BOUNCE * (0.5 + 0.5 * Math.sin(now / 170.0)) : 0;
                    boolean right = restFacingRight(piece);
                    lastFacingRight.put(piece, right);
                    draws.add(new PieceDraw(piece, anchor.x, anchor.y, bounce, 1, 1,
                            pickable ? PICK_BOUNCE : WALK_HOP_HEIGHT, 0, pickable, right));
                }
            }
        }

        // 2) ground layer: shadows (and the "you can pick me" ring)
        for (PieceDraw d : draws) {
            drawShadow(g, d.x, d.y, d.lift, d.hopHeight);
            if (d.pickable) {
                // the ring is the piece's shadow: it shrinks when the piece hops up and grows
                // when it lands
                double k = 1 - 0.45 * Math.min(1.0, d.lift / Math.max(1.0, d.hopHeight));
                int rw = Math.max(14, (int) Math.round(34 * k));
                int rx = snap(d.x, FX_PIXEL);
                int ry = snap(d.y + 8, FX_PIXEL);
                g.setColor(Theme.BACKGROUND); // dark edge under the ring
                strokePixelEllipse(g, rx, ry + FX_PIXEL, rw, 2, FX_PIXEL);
                g.setColor(Theme.ACCENT); // yellow ring
                strokePixelEllipse(g, rx, ry, rw, 2, FX_PIXEL);
            }
        }

        // 3) sprites, back to front (lower on screen = closer = drawn later)
        draws.sort(Comparator.<PieceDraw>comparingInt(d -> d.layer).thenComparingDouble(d -> d.y));
        for (PieceDraw d : draws) {
            double w = PIECE_W * d.scaleX;
            double h = PIECE_H * d.scaleY;
            double left = d.x - w / 2.0;
            double top = d.y + FOOT_OFFSET_Y - d.lift - h;

            BufferedImage sprite = staticSprites.get(d.piece.getColor());
            if (sprite != null) {
                // remember the exact shape for mouse picking
                PieceHit hit = new PieceHit();
                hit.piece = d.piece;
                hit.sprite = sprite;
                hit.left = left;
                hit.top = top;
                hit.w = w;
                hit.h = h;
                hit.flip = d.facingRight;
                hit.pickable = d.pickable;
                pieceHits.add(hit);

                // pointing at a piece you can move: thin white outline around its shape
                if (d.pickable && d.piece == hoveredPiece) {
                    BufferedImage white = whiteSprite(d.piece.getColor(), sprite);
                    int[][] offs = { { -3, 0 }, { 3, 0 }, { 0, -3 }, { 0, 3 }, { -2, -2 }, { 2, -2 }, { -2, 2 },
                            { 2, 2 } };
                    for (int[] o : offs) {
                        AffineTransform ow = new AffineTransform();
                        ow.translate((d.facingRight ? left + w : left) + o[0], top + o[1]);
                        ow.scale((d.facingRight ? -w : w) / white.getWidth(), h / white.getHeight());
                        g.drawImage(white, ow, null);
                    }
                }

                AffineTransform at = new AffineTransform();
                // the original art looks left; mirror it when the piece looks right
                at.translate(d.facingRight ? left + w : left, top);
                at.scale((d.facingRight ? -w : w) / sprite.getWidth(), h / sprite.getHeight());
                g.drawImage(sprite, at, null);
            } else {
                g.setColor(colorFor(d.piece.getColor()));
                g.fillOval((int) left + 4, (int) top + 8, (int) w - 8, (int) h - 16);
            }
        }
        g.dispose();
    }

    /**
     * Blocky ellipse on the ground; smaller and lighter the higher the piece is.
     */
    private void drawShadow(Graphics2D g, double x, double y, double lift, double hopHeight) {
        double k = 1 - 0.45 * Math.min(1.0, lift / Math.max(1.0, hopHeight));
        int halfW = (int) Math.round(PIECE_W * 0.31 * k);
        int rows = (halfW >= 14) ? 1 : 0;
        g.setColor(new Color(20, 30, 50, (int) Math.round(80 * k)));
        fillPixelEllipse(g, snap(x, FX_PIXEL), snap(y + 2, FX_PIXEL), halfW, rows, FX_PIXEL);
    }

    private static int snap(double v, int px) {
        return (int) (Math.round(v / px) * px);
    }

    /**
     * Filled ellipse built from px-sized rows, so it matches the pixel-art board.
     */
    private static void fillPixelEllipse(Graphics2D g, int cx, int cy, int halfW, int halfRows, int px) {
        for (int r = -halfRows; r <= halfRows; r++) {
            double t = r / (halfRows + 0.5);
            int w = snap(halfW * Math.sqrt(1 - t * t), px);
            if (w <= 0)
                continue;
            g.fillRect(cx - w, cy + r * px - px / 2, 2 * w, px);
        }
    }

    /** Outline-only version of fillPixelEllipse. */
    private static void strokePixelEllipse(Graphics2D g, int cx, int cy, int halfW, int halfRows, int px) {
        for (int r = -halfRows; r <= halfRows; r++) {
            double t = r / (halfRows + 0.5);
            int w = snap(halfW * Math.sqrt(1 - t * t), px);
            if (w <= 0)
                continue;
            int y = cy + r * px - px / 2;
            if (Math.abs(r) == halfRows) {
                g.fillRect(cx - w, y, 2 * w, px); // flat top and bottom
            } else {
                g.fillRect(cx - w, y, 2 * px, px); // left and right edge
                g.fillRect(cx + w - 2 * px, y, 2 * px, px);
            }
        }
    }

    /**
     * Which way a standing piece looks: toward the squares it is about to walk
     * over.
     * On this board that makes pieces look right along the yellow and blue
     * stretches
     * (squares 10-29) and left everywhere else. Pieces in the base keep the
     * original art direction.
     */
    private boolean restFacingRight(Piece piece) {
        int pos = piece.getPosition();
        if (pos < 0)
            return false;

        if (pos >= GameRules.HOME_POSITION_OFFSET) {
            int last = GameRules.HOME_POSITION_OFFSET + GameRules.HOME_LENGTH - 1;
            for (int p = pos; p < last; p++) {
                int dx = resolvePieceAnchorAtPosition(piece, p + 1).x - resolvePieceAnchorAtPosition(piece, p).x;
                if (Math.abs(dx) >= TURN_MIN_DX)
                    return dx > 0;
            }
            // vertical home column: look the way the piece was looking on the last track
            // square
            pos = Math.floorMod(GEOMETRY_RULES.getStartSquare(piece.getColor()) - 1, TRACK_SIZE);
        }

        Point prev = resolvePieceAnchorAtPosition(piece, pos);
        for (int s = 1; s <= 8; s++) {
            Point next = resolvePieceAnchorAtPosition(piece, Math.floorMod(pos + s, TRACK_SIZE));
            int dx = next.x - prev.x;
            if (Math.abs(dx) >= TURN_MIN_DX)
                return dx > 0;
            prev = next;
        }
        return false;
    }

    /**
     * Capture burst made of square sparks that jump outward in 5 chunky steps (no
     * smooth circles).
     */
    private void drawCaptureEffect(Graphics2D g2d) {
        long now = nowMs();
        for (CaptureEffect e : captureEffects) {
            long age = now - e.startMs;
            if (age < 0 || age > CAPTURE_EFFECT_MS)
                continue;

            int step = Math.min(4, (int) (age * 5 / CAPTURE_EFFECT_MS));
            int alpha = (step >= 3) ? 150 : 255;
            int size = FX_PIXEL * (3 - step / 2); // 12, 12, 8, 8, 4
            int reach = 16 + step * 10;
            int cx = e.center.x;
            int cy = e.center.y - 28; // middle of the piece, not its feet

            Graphics2D fx = (Graphics2D) g2d.create();
            fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

            if (step < 2) { // quick dark flash in the centre
                fx.setColor(new Color(Theme.BACKGROUND.getRed(), Theme.BACKGROUND.getGreen(),
                        Theme.BACKGROUND.getBlue(), alpha));
                fx.fillRect(snap(cx, FX_PIXEL) - 4, snap(cy, FX_PIXEL) - 12, 8, 24);
                fx.fillRect(snap(cx, FX_PIXEL) - 12, snap(cy, FX_PIXEL) - 4, 24, 8);
            }

            Color accent = Theme.ACCENT;
            for (int k = 0; k < 8; k++) {
                double ang = k * Math.PI / 4;
                double r = (k % 2 == 0) ? reach : reach * 0.75;
                int px = snap(cx + Math.cos(ang) * r, FX_PIXEL);
                int py = snap(cy + Math.sin(ang) * r, FX_PIXEL);
                Color base = (k % 2 == 0) ? accent : e.color;
                fx.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha));
                fx.fillRect(px - size / 2, py - size / 2, size, size);
            }
            fx.dispose();
        }
    }

    private List<Player> getEffectivePlayers() {
        if (!domainPlayers.isEmpty()) {
            return domainPlayers;
        }
        List<Player> fallback = new ArrayList<>();
        for (GameSetupView.PlayerSetupData data : players) {
            if (data != null && data.colorName != null) {
                fallback.add(new Player(
                        data.slotIndex,
                        data.name,
                        PlayerColor.fromString(data.colorName)));
            }
        }
        return fallback;
    }

    private Point resolvePieceAnchor(Piece piece) {
        return resolvePieceAnchorAtPosition(piece, piece.getPosition());
    }

    private Point resolvePieceAnchorAtPosition(Piece piece, int pos) {
        PlayerColor color = piece.getColor();
        int idx = Math.max(0, piece.getPieceNumber() - 1);

        if (pos < 0) {
            Point[] customBases = customBasePoints.get(color);
            if (customBases != null && idx < customBases.length && customBases[idx] != null) {
                Point p = customBases[idx];
                return new Point(p.x, p.y + BASE_DOWN_OFFSET);
            }
            double baseCol;
            double baseRow;
            switch (color) {
                case GREEN:
                    baseCol = 1.25 + (idx % 2) * 1.4;
                    baseRow = 1.25 + (idx / 2) * 1.4;
                    break;
                case RED:
                    baseCol = 8.85 + (idx % 2) * 1.4;
                    baseRow = 1.25 + (idx / 2) * 1.4;
                    break;
                case YELLOW:
                    baseCol = 1.25 + (idx % 2) * 1.4;
                    baseRow = 8.85 + (idx / 2) * 1.4;
                    break;
                case BLUE:
                default:
                    baseCol = 8.85 + (idx % 2) * 1.4;
                    baseRow = 8.85 + (idx / 2) * 1.4;
                    break;
            }
            Point p = gridToPixel(baseCol, baseRow);
            return new Point(p.x, p.y + BASE_DOWN_OFFSET);
        }

        if (pos >= GameRules.HOME_POSITION_OFFSET) {
            int homeIdx = pos - GameRules.HOME_POSITION_OFFSET;
            Point[] customHomes = customHomePoints.get(color);
            if (customHomes != null && customHomes.length > 0) {
                int clamped = Math.max(0, Math.min(customHomes.length - 1, homeIdx));
                if (customHomes[clamped] != null) {
                    Point p = customHomes[clamped];
                    return new Point(p.x, p.y + HOME_DOWN_OFFSET);
                }
            }
            Point[] homeCells = FALLBACK_HOME_GRIDS.get(color);
            if (homeCells != null && homeCells.length > 0) {
                int clamped = Math.max(0, Math.min(homeCells.length - 1, homeIdx));
                Point cell = homeCells[clamped];
                Point p = gridToPixel(cell.x, cell.y);
                return new Point(p.x, p.y + HOME_DOWN_OFFSET);
            }
        }

        int trackIdx = Math.floorMod(pos, TRACK_SIZE);
        if (customTrackPoints[trackIdx] != null) {
            Point p = customTrackPoints[trackIdx];
            return new Point(p.x, p.y + TRACK_DOWN_OFFSET);
        }
        Point cell = FALLBACK_TRACK_GRID[trackIdx];
        Point p = gridToPixel(cell.x, cell.y);
        return new Point(p.x, p.y + TRACK_DOWN_OFFSET);
    }

    private Color colorFor(PlayerColor color) {
        if (color == null)
            return Color.WHITE;
        Color mapped = Theme.PLAYER_COLORS.get(color.name());
        return (mapped != null) ? mapped : Color.WHITE;
    }

    public void closeWindow() {
        invalidMoveTimer.stop();
        invalidMoveVisible = false;
        if (winnerTimer != null)
            winnerTimer.stop();
        animTimer.stop();
        hudTimer.stop();
        pulseTimer.stop();
        if (frame != null)
            frame.dispose();
    }

    private Map<String, GameSetupView.PlayerSetupData> playersByColor() {
        Map<String, GameSetupView.PlayerSetupData> byColor = new LinkedHashMap<>();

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
            int panelH) {
        Map<String, GameSetupView.PlayerSetupData> byColor = playersByColor();

        for (Corner corner : Corner.values()) {
            GameSetupView.PlayerSetupData player = byColor.get(corner.name());

            if (player == null)
                continue;

            boolean isActive = activePlayer != null
                    && activePlayer.getColor() != null
                    && activePlayer.getColor().name().equals(corner.name());
            int mode = (activePlayer == null) ? 0 : (isActive ? 1 : -1);

            int w = SLOT_W + (isActive ? SLOT_GROW_W : 0);
            int h = SLOT_H + (isActive ? SLOT_GROW_H : 0);

            // grow away from the screen corner so the margins stay the same
            int x = corner.left ? SLOT_MARGIN_X : panelW - SLOT_MARGIN_X - w;
            int y = corner.top ? SLOT_MARGIN_Y : panelH - SLOT_MARGIN_Y - h;

            drawPlayerSlot(
                    g2d,
                    Theme.PLAYER_COLORS.get(corner.name()),
                    player,
                    x,
                    y,
                    w,
                    h,
                    corner.left,
                    mode);
        }
    }

    private void drawPlayerSlot(
            Graphics2D g2d,
            Color accent,
            GameSetupView.PlayerSetupData player,
            int x,
            int y,
            int w,
            int h,
            boolean alignLeft,
            int mode // 1 = their turn (brighter), -1 = waiting (dimmer), 0 = no turn info yet
    ) {
        Graphics2D g = (Graphics2D) g2d.create();

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_OFF);

        Color slotBg = SLOT_BG;
        Color labelColor = Color.WHITE;
        float pulse = (float) (0.5 + 0.5 * Math.sin(nowMs() / 150.0)); // 0..1, about once per second
        if (mode > 0) {
            accent = mixColor(accent, Color.WHITE, 0.10f + 0.45f * pulse);
            slotBg = mixColor(new Color(54, 78, 110), new Color(120, 150, 190), 0.6f * pulse);
        } else if (mode < 0) {
            accent = mixColor(accent, new Color(110, 112, 120), 0.45f);
            slotBg = new Color(26, 38, 54);
            labelColor = new Color(170, 182, 200);
        }

        int cut = 8;
        int shadow = 9;

        if (mode > 0) { // blinking glow around the box of the player who is up
            g.setColor(new Color(255, 255, 255, (int) (50 + 190 * pulse)));
            g.setStroke(new BasicStroke(4));
            g.drawPolygon(pixelShape(x - 5, y - 5, w + 10, h + 10, cut + 2));
        }

        Color light = mixColor(accent, Color.WHITE, 0.75f);
        Color dark = mixColor(accent, Color.BLACK, 0.00f);

        g.setColor(new Color(80, 50, 25, 45));
        g.fillPolygon(
                pixelShape(
                        x + shadow,
                        y + shadow,
                        w,
                        h,
                        cut));

        g.setColor(dark);
        g.fillPolygon(
                pixelShape(x, y, w, h, cut));

        g.setColor(accent);
        g.fillPolygon(
                pixelShape(
                        x + 3,
                        y + 3,
                        w - 6,
                        h - 6,
                        cut - 2));

        g.setColor(light);
        g.fillRect(x + 8, y + 3, w - 16, 3);
        g.fillRect(x + 3, y + 8, 3, h - 16);
        g.fillRect(x + 5, y + 5, 3, 3);

        g.setColor(dark);
        g.fillRect(x + 8, y + h - 6, w - 16, 3);
        g.fillRect(x + w - 6, y + 8, 3, h - 16);

        g.setColor(slotBg);
        g.fillPolygon(
                pixelShape(
                        x + 8,
                        y + 8,
                        w - 16,
                        h - 16,
                        4));

        String label = player.name.toLowerCase();
        PixelFont font = PixelFont.getInstance();
        int labelSize = font.fit(label, w - 48, 34, 16);
        font.drawCentered(g, label, x + w / 2, y + h / 2, labelSize, labelColor);

        g.dispose();
    }

    private Polygon pixelShape(
            int x,
            int y,
            int w,
            int h,
            int cut) {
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

        int r = (int) (a.getRed() * (1 - ratio)
                + b.getRed() * ratio);

        int g = (int) (a.getGreen() * (1 - ratio)
                + b.getGreen() * ratio);

        int bl = (int) (a.getBlue() * (1 - ratio)
                + b.getBlue() * ratio);

        return new Color(r, g, bl);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            List<GameSetupView.PlayerSetupData> demo = new ArrayList<>();

            demo.add(new GameSetupView.PlayerSetupData(
                    1, "p1", "GREEN",
                    Theme.PLAYER_COLORS.get("GREEN")));

            demo.add(new GameSetupView.PlayerSetupData(
                    2, "p2", "RED",
                    Theme.PLAYER_COLORS.get("RED")));

            demo.add(new GameSetupView.PlayerSetupData(
                    3, "p3", "YELLOW",
                    Theme.PLAYER_COLORS.get("YELLOW")));

            demo.add(new GameSetupView.PlayerSetupData(
                    4, "p4", "BLUE",
                    Theme.PLAYER_COLORS.get("BLUE")));

            new GameView(demo).displayWindow();
        });
    }
}
