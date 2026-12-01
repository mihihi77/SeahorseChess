package view;

import controller.GameController;
import model.Player;
import model.PlayerColor;
import controller.SessionManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class MenuView {

    private static final int BUTTON_GAP = 16;
    private static final int MENU_BTN_W = 340;
    private static final int MENU_BTN_H = 80;
    private static final double BUTTON_Y_RATIO = 0.53;
    private static final double WELCOME_Y_RATIO = 0.09;
    private static final int WELCOME_CHAR_DELAY_MS = 120;
    private static final int FALLBACK_FRAME_DELAY_MS = 100;

    private static final String BG_GIF_PATH = "resources/menu/mainview.gif";

    private static final String WELCOME_TEXT = "welcome to";

    private final GifLoader.Animation background;
    private int currentFrameIdx = 0;
    private final Timer gifTimer;

    private int visibleCharCount = 0;
    private final Timer welcomeTimer;

    private JFrame mainFrame;
    private JPanel mainPanel;
    private JPanel buttonPanel;
    private AuthPanel authPanel;          // login / register pop-up, shown when PLAY is pressed while logged out

    public MenuView() {
        background = GifLoader.load(BG_GIF_PATH);

        welcomeTimer = new Timer(WELCOME_CHAR_DELAY_MS, e -> {
            if (visibleCharCount < WELCOME_TEXT.length()) {
                visibleCharCount++;
                repaintPanel();
            } else {
                ((Timer) e.getSource()).stop();
            }
        });

        gifTimer = background.isEmpty() ? null : createGifTimer();
    }

    private Timer createGifTimer() {
        Timer timer = new Timer(frameDelay(0), null);
        timer.addActionListener(e -> {
            currentFrameIdx = (currentFrameIdx + 1) % background.frames.size();
            timer.setDelay(frameDelay(currentFrameIdx));
            repaintPanel();
        });
        return timer;
    }

    private int frameDelay(int index) {
        return background.delaysMs.isEmpty() ? FALLBACK_FRAME_DELAY_MS : background.delaysMs.get(index);
    }

    private void repaintPanel() {
        if (mainPanel != null) mainPanel.repaint();
    }

    // ---------------------------------------------------------------- window

    public void displayWindow() {
        mainFrame = Theme.createFrame("LUDO Chess");
        mainPanel = createMainPanel();
        buttonPanel = createButtonPanel();
        layoutButtons();
        mainPanel.add(buttonPanel);

        authPanel = new AuthPanel(Theme.WIN_W, Theme.WIN_H, this::openGameSetup, () -> authPanel.close());
        mainPanel.add(authPanel);
        mainPanel.setComponentZOrder(authPanel, 0);          // always on top of the buttons

        Theme.showFrame(mainFrame, mainPanel);

        welcomeTimer.start();
        if (gifTimer != null) gifTimer.start();
    }

    private JPanel createMainPanel() {
        JPanel panel = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                if (!background.isEmpty()) {
                    BufferedImage frame = background.frames.get(currentFrameIdx);
                    g2d.drawImage(frame, 0, 0, getWidth(), getHeight(), null);
                }

                // typed letter by letter, but centered on the whole sentence so it does not shift
                int size = 60;
                int fullW = UiFont.width(UiFont.Face.KA1, size, WELCOME_TEXT);
                UiFont.draw(g2d, UiFont.Face.KA1, size, WELCOME_TEXT.substring(0, visibleCharCount),
                        (getWidth() - fullW) / 2, (int) (getHeight() * WELCOME_Y_RATIO) + 32, Color.WHITE);
                Player user = SessionManager.getCurrentUser();
                if (user != null) {
                    g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2d.setFont(UiKit.bold(18));
                    g2d.setColor(new Color(200, 220, 245));
                    g2d.drawString("Signed in as: " + user.getName(), 24, getHeight() - 24);
                }
                g2d.dispose();
            }
        };
        panel.setPreferredSize(new Dimension(Theme.WIN_W, Theme.WIN_H));
        return panel;
    }

    private JPanel createButtonPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);

        JButton playButton = createMenuButton("play");
        JButton settingButton = createMenuButton("setting");
        JButton rankingButton = createMenuButton("ranking");
        JButton historyButton = createMenuButton("history");

        playButton.addActionListener(e -> onPlayPressed());
        settingButton.addActionListener(e -> System.out.println("Open settings"));
        rankingButton.addActionListener(e -> new RankingView().displayWindow());
        historyButton.addActionListener(e -> new MatchHistoryView().displayWindow());

        panel.add(playButton);
        panel.add(Box.createRigidArea(new Dimension(0, BUTTON_GAP)));
        panel.add(settingButton);
        panel.add(Box.createRigidArea(new Dimension(0, BUTTON_GAP)));
        panel.add(rankingButton);
        panel.add(Box.createRigidArea(new Dimension(0, BUTTON_GAP)));
        panel.add(historyButton);
        return panel;
    }

    private void layoutButtons() {
        Dimension size = buttonPanel.getPreferredSize();
        buttonPanel.setSize(size);
        buttonPanel.setLocation((Theme.WIN_W - size.width) / 2, (int) (Theme.WIN_H * BUTTON_Y_RATIO));
    }

    /** Logged in already: straight to the setup screen. Otherwise ask for a login (or guest play) first. */
    private void onPlayPressed() {
        if (SessionManager.getCurrentUser() != null) {
            openGameSetup();
        } else {
            authPanel.open();
        }
    }

    private void openGameSetup() {
        welcomeTimer.stop();
        if (gifTimer != null) gifTimer.stop();
        mainFrame.dispose();

        new GameSetupView(this, setupDataList -> {
            List<Player> domainPlayers = new ArrayList<>();
            for (GameSetupView.PlayerSetupData data : setupDataList) {
                domainPlayers.add(new Player(
                        data.slotIndex,
                        data.name,
                        PlayerColor.fromString(data.colorName)
                ));
            }

            GameView gameView = new GameView(setupDataList);
            GameController gameController = new GameController(domainPlayers, gameView);
            gameController.startGame();
        }).displayWindow();
    }

    /** Pixel box with a black border and a light, slightly see-through white inside. */
    private JButton createMenuButton(String label) {
        PixelRoundButton btn = new PixelRoundButton(label, 0, 0, MENU_BTN_W, MENU_BTN_H,
                Color.BLACK, new Color(255, 255, 255, 205), Color.BLACK, 48);
        Dimension size = new Dimension(MENU_BTN_W, MENU_BTN_H);
        btn.setPreferredSize(size);
        btn.setMaximumSize(size);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        return btn;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MenuView().displayWindow());
    }
}