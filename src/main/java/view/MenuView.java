package view;

import dao.GameDAO;
import dao.PlayerDAO;
import dao.MoveDAO;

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

    // top-right account buttons
    private static final int ACCOUNT_BTN_H = 52;
    private static final int PROFILE_BTN_W = 240;
    private static final int LOGOUT_BTN_W = 150;
    private static final int ACCOUNT_MARGIN = 20;
    private static final int ACCOUNT_GAP = 12;
    private static final int MAX_NAME_CHARS = 10;

    private static final String BG_GIF_PATH = "resources/menu/mainview.gif";

    private final GifLoader.Animation background;
    private int currentFrameIdx = 0;
    private final Timer gifTimer;

    private int visibleCharCount = 0;
    private final Timer welcomeTimer;

    private JFrame mainFrame;
    private JPanel mainPanel;
    private JPanel buttonPanel;
    private AuthPanel authPanel; // login / register pop-up, shown when PLAY is pressed while logged out
    private HandButton profileButton; // shows the logged-in user's name
    private HandButton logoutButton;

    public MenuView() {
        background = GifLoader.load(BG_GIF_PATH);

        welcomeTimer = new Timer(WELCOME_CHAR_DELAY_MS, e -> {
            if (visibleCharCount < welcomeText().length()) {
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
        if (mainPanel != null)
            mainPanel.repaint();
    }

    /** "welcome to" for guests, "welcome <name> to" once somebody is logged in. */
    private String welcomeText() {
        Player user = SessionManager.getCurrentUser();
        return (user == null) ? "welcome to" : "welcome " + user.getName() + " to";
    }

    // ---------------------------------------------------------------- window

    public void displayWindow() {
        mainFrame = Theme.createFrame("LUDO Chess");
        mainPanel = createMainPanel();
        buttonPanel = createButtonPanel();
        layoutButtons();
        mainPanel.add(buttonPanel);

        createAccountButtons();

        // login -> stay on the menu and refresh; guest -> straight to the setup screen
        authPanel = new AuthPanel(Theme.WIN_W, Theme.WIN_H,
                this::onLoginSuccess, this::openGameSetup, () -> authPanel.close());
        mainPanel.add(authPanel);
        mainPanel.setComponentZOrder(authPanel, 0); // always on top of the buttons

        Theme.showFrame(mainFrame, mainPanel);

        refreshSession(); // welcome text + account buttons, starts the typing effect
        if (gifTimer != null)
            gifTimer.start();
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

                PixelFont font = PixelFont.getInstance();
                String full = welcomeText();
                int size = font.fit(full, getWidth() - 80, 60, 24); // long names shrink the text instead of overflowing
                int fullW = font.width(size, full);
                int shown = Math.min(visibleCharCount, full.length());
                font.draw(g2d, full.substring(0, shown),
                        (getWidth() - fullW) / 2, (int) (getHeight() * WELCOME_Y_RATIO) + 32, size, Color.WHITE);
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

    // ---------------------------------------------------------------- profile /
    // logout

    private void createAccountButtons() {
        int logoutX = Theme.WIN_W - ACCOUNT_MARGIN - LOGOUT_BTN_W;
        int profileX = logoutX - ACCOUNT_GAP - PROFILE_BTN_W;

        Color fill = new Color(255, 255, 255, 205);

        profileButton = new HandButton("", profileX, ACCOUNT_MARGIN, PROFILE_BTN_W, ACCOUNT_BTN_H, 1,
                Color.BLACK, fill, Color.BLACK);
        profileButton.addActionListener(e -> onProfilePressed());

        logoutButton = new HandButton("logout", logoutX, ACCOUNT_MARGIN, LOGOUT_BTN_W, ACCOUNT_BTN_H, 1,
                Color.BLACK, new Color(255, 120, 140, 215), Color.BLACK);
        logoutButton.addActionListener(e -> onLogoutPressed());

        mainPanel.add(profileButton);
        mainPanel.add(logoutButton);
    }

    /**
     * Re-reads the session: updates the welcome text, the profile name and
     * shows/hides the account buttons.
     */
    private void refreshSession() {
        boolean loggedIn = SessionManager.isLoggedIn();

        profileButton.setVisible(loggedIn);
        logoutButton.setVisible(loggedIn);
        if (loggedIn) {
            String name = SessionManager.getCurrentUser().getName();
            if (name.length() > MAX_NAME_CHARS)
                name = name.substring(0, MAX_NAME_CHARS - 1) + ".";
            profileButton.setLabel(name);
        }

        visibleCharCount = 0; // type the welcome line again
        welcomeTimer.restart();
        repaintPanel();
    }

    /**
     * Called by AuthPanel after a successful login: close the pop-up and stay on
     * the menu.
     */
    private void onLoginSuccess() {
        authPanel.close();
        refreshSession();
    }

    private void onProfilePressed() {
        Player user = SessionManager.getCurrentUser();
        if (user == null)
            return;
        // placeholder: replace with your own ProfileView when you have one
        JOptionPane.showMessageDialog(mainFrame, "Signed in as " + user.getName(),
                "Profile", JOptionPane.INFORMATION_MESSAGE);
    }

    private void onLogoutPressed() {
        SessionManager.logout();
        refreshSession();
    }

    // ---------------------------------------------------------------- play

    /**
     * Logged in already: straight to the setup screen. Otherwise ask for a login
     * (or guest play) first.
     */
    private void onPlayPressed() {
        if (SessionManager.isLoggedIn()) {
            openGameSetup();
        } else {
            authPanel.open();
        }
    }

    public void startNewGame() {
        openGameSetup();
    }

    private void openGameSetup() {
        welcomeTimer.stop();
        if (gifTimer != null)
            gifTimer.stop();

        if (mainFrame != null) {
            mainFrame.dispose();
        }

        new GameSetupView(this, setupDataList -> {
            List<Player> domainPlayers = new ArrayList<>();
            for (GameSetupView.PlayerSetupData data : setupDataList) {
                Player domainPlayer = new Player(
                        data.slotIndex,
                        data.name,
                        PlayerColor.fromString(data.colorName));
                if (data.playerId != null && data.playerId > 0) {
                    domainPlayer.setPlayerId(data.playerId);
                }
                if (data.username != null && !data.username.isBlank()) {
                    domainPlayer.setUsername(data.username);
                }
                domainPlayers.add(domainPlayer);
            }

            GameView gameView = new GameView(setupDataList);

            GameController gameController = new GameController(
                    domainPlayers,
                    gameView,
                    new GameDAO(),
                    new PlayerDAO(),
                    new MoveDAO());

            gameController.startGame();
        }).displayWindow();
    }

    /**
     * Pixel box with a black border and a light, slightly see-through white inside.
     */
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