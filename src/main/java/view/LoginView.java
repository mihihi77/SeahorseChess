package view;

import dao.PlayerDAO;
import model.Player;
import util.PasswordUtil;
import util.SessionManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutionException;

/**
 * First screen of the game: the animated LUDO logo with a "login / signup" box under it.
 * On success (or "guest") it closes itself and runs onSuccess, which opens the menu.
 */
public class LoginView {

    private static final String BG_GIF_PATH = "resources/menu/mainview.gif";
    private static final int FALLBACK_FRAME_DELAY_MS = 100;

    // box under the logo
    private static final int BOX_X = 290;
    private static final int BOX_Y = 430;
    private static final int BOX_W = 700;
    private static final int BOX_H = 410;

    private static final int CONTENT_X = 320;
    private static final int CONTENT_W = 640;

    private static final int TAB_Y = 446;
    private static final int TAB_H = 60;
    private static final int TAB_W = 310;
    private static final int TAB_GAP = 20;

    private static final int FIELD_Y = 526;
    private static final int FIELD_H = 54;      // < 56 so the text field draws small (scale 1) text
    private static final int FIELD_GAP = 12;

    private static final int MESSAGE_Y = 724;

    private static final int ACTION_Y = 766;
    private static final int ACTION_W = 300;
    private static final int ACTION_H = 60;
    private static final int ACTION_GAP = 40;

    private static final int MAX_USERNAME = 12;
    private static final int MAX_PASSWORD = 20;
    private static final int MIN_USERNAME = 3;
    private static final int MIN_PASSWORD = 4;

    private static final Color BOX_BORDER = new Color(65, 95, 135);
    private static final Color BOX_FILL = new Color(8, 26, 50);
    private static final Color INFO_COLOR = new Color(120, 230, 180);

    private final Runnable onSuccess;
    private final GifLoader.Animation background;
    private final Timer gifTimer;
    private int currentFrameIdx = 0;

    private JFrame frame;
    private JPanel panel;
    private PixelButton loginTab;
    private PixelButton signupTab;
    private PixelButton guestButton;
    private PixelButton loginSubmit;
    private PixelButton signupSubmit;
    private PixelTextField usernameField;
    private PixelTextField passwordField;
    private PixelTextField confirmField;

    private boolean signupMode = false;
    private boolean busy = false;
    private String message = "";
    private boolean messageIsError = false;

    /** @param onSuccess runs after a successful login, or when the player picks "guest" */
    public LoginView(Runnable onSuccess) {
        this.onSuccess = onSuccess;
        this.background = GifLoader.load(BG_GIF_PATH);
        this.gifTimer = background.isEmpty() ? null : createGifTimer();
    }

    private Timer createGifTimer() {
        Timer timer = new Timer(frameDelay(0), null);
        timer.addActionListener(e -> {
            currentFrameIdx = (currentFrameIdx + 1) % background.frames.size();
            timer.setDelay(frameDelay(currentFrameIdx));
            if (panel != null) panel.repaint();
        });
        return timer;
    }

    private int frameDelay(int index) {
        return background.delaysMs.isEmpty() ? FALLBACK_FRAME_DELAY_MS : background.delaysMs.get(index);
    }

    // ---------------------------------------------------------------- window

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Login");
        panel = createPanel();

        addTabs();
        addFields();
        addActionButtons();
        applyMode();

        Theme.showFrame(frame, panel);
        if (gifTimer != null) gifTimer.start();
        SwingUtilities.invokeLater(() -> usernameField.requestFocusInWindow());
    }

    private JPanel createPanel() {
        JPanel p = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                if (!background.isEmpty()) {
                    BufferedImage img = background.frames.get(currentFrameIdx);
                    g2d.drawImage(img, 0, 0, getWidth(), getHeight(), null);
                }

                paintBox(g2d);

                if (!message.isEmpty()) {
                    PixelFont.getInstance().drawCenteredText(g2d, message, getWidth() / 2, MESSAGE_Y,
                            1, -14, 14, messageIsError ? Theme.ERROR : INFO_COLOR);
                }
                g2d.dispose();
            }
        };
        p.setPreferredSize(new Dimension(Theme.WIN_W, Theme.WIN_H));
        return p;
    }

    private void paintBox(Graphics2D g2d) {
        int b = PixelRoundButton.BLOCK;
        Area outer = PixelRoundButton.roundArea(BOX_X, BOX_Y, BOX_W, BOX_H, b * 2);
        Area inner = PixelRoundButton.roundArea(BOX_X + 8, BOX_Y + 8, BOX_W - 16, BOX_H - 16, b);
        Area ring = new Area(outer);
        ring.subtract(inner);

        g2d.setColor(new Color(0, 0, 0, 80));              // drop shadow
        g2d.translate(8, 10);
        g2d.fill(outer);
        g2d.translate(-8, -10);

        g2d.setColor(BOX_FILL);
        g2d.fill(inner);
        g2d.setColor(BOX_BORDER);
        g2d.fill(ring);
    }

    private void addTabs() {
        loginTab = new PixelButton("login", CONTENT_X, TAB_Y, TAB_W, TAB_H);
        signupTab = new PixelButton("signup", CONTENT_X + TAB_W + TAB_GAP, TAB_Y, TAB_W, TAB_H);

        loginTab.addActionListener(e -> setSignupMode(false));
        signupTab.addActionListener(e -> setSignupMode(true));

        panel.add(loginTab);
        panel.add(signupTab);
    }

    private void addFields() {
        usernameField = createField("username", false, 0);
        passwordField = createField("password", true, 1);
        confirmField = createField("confirm password", true, 2);

        usernameField.setOnEnter(() -> passwordField.requestFocusInWindow());
        passwordField.setOnEnter(() -> {
            if (signupMode) confirmField.requestFocusInWindow();
            else submit();
        });
        confirmField.setOnEnter(this::submit);
    }

    private PixelTextField createField(String placeholder, boolean masked, int slot) {
        PixelTextField field = new PixelTextField(masked ? MAX_PASSWORD : MAX_USERNAME);
        field.setPlaceholder(placeholder);
        field.setMasked(masked);
        field.setBounds(CONTENT_X, FIELD_Y + slot * (FIELD_H + FIELD_GAP), CONTENT_W, FIELD_H);
        panel.add(field);
        return field;
    }

    private void addActionButtons() {
        int secondX = CONTENT_X + ACTION_W + ACTION_GAP;

        guestButton = new PixelButton("guest", CONTENT_X, ACTION_Y, ACTION_W, ACTION_H);
        loginSubmit = new PixelButton("enter", secondX, ACTION_Y, ACTION_W, ACTION_H);
        signupSubmit = new PixelButton("create", secondX, ACTION_Y, ACTION_W, ACTION_H);

        guestButton.addActionListener(e -> enterMenu());
        loginSubmit.addActionListener(e -> submit());
        signupSubmit.addActionListener(e -> submit());

        panel.add(guestButton);
        panel.add(loginSubmit);
        panel.add(signupSubmit);
    }

    // ---------------------------------------------------------------- state

    private void setSignupMode(boolean signup) {
        if (busy || signup == signupMode) return;
        signupMode = signup;
        passwordField.clear();
        confirmField.clear();
        message = "";
        applyMode();
        usernameField.requestFocusInWindow();
    }

    private void applyMode() {
        loginTab.setSelected(!signupMode);
        signupTab.setSelected(signupMode);
        confirmField.setVisible(signupMode);
        loginSubmit.setVisible(!signupMode);
        signupSubmit.setVisible(signupMode);
        panel.repaint();
    }

    private void setBusy(boolean value) {
        busy = value;
        loginSubmit.setEnabled(!value);
        signupSubmit.setEnabled(!value);
        guestButton.setEnabled(!value);
    }

    private void showMessage(String text, boolean error) {
        message = text;
        messageIsError = error;
        panel.repaint();
    }

    // ---------------------------------------------------------------- actions

    private void submit() {
        if (busy) return;

        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showMessage("fill in all fields!", true);
            return;
        }

        if (!signupMode) {
            runLogin(username, password);
            return;
        }

        if (username.length() < MIN_USERNAME) {
            showMessage("username needs " + MIN_USERNAME + " characters or more!", true);
        } else if (password.length() < MIN_PASSWORD) {
            showMessage("password needs " + MIN_PASSWORD + " characters or more!", true);
        } else if (!password.equals(confirmField.getText())) {
            showMessage("passwords do not match!", true);
        } else {
            runRegister(username, password);
        }
    }

    private void runLogin(String username, String password) {
        setBusy(true);
        showMessage("logging in...", false);

        new SwingWorker<Player, Void>() {
            @Override
            protected Player doInBackground() throws Exception {
                return authenticate(username, PasswordUtil.hash(password));
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    Player player = get();
                    if (player == null) {
                        showMessage("wrong username or password!", true);
                        return;
                    }
                    SessionManager.login(player);
                    enterMenu();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    System.err.println("Login failed: " + ex.getCause());
                    showMessage("cannot reach the database!", true);
                }
            }
        }.execute();
    }

    private void runRegister(String username, String password) {
        setBusy(true);
        showMessage("creating account...", false);

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return register(username, PasswordUtil.hash(password));
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    if (get()) {
                        setSignupMode(false);               // back to the login tab, username stays filled in
                        showMessage("account created! please login.", false);
                        passwordField.requestFocusInWindow();
                    } else {
                        showMessage("username already taken!", true);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    System.err.println("Register failed: " + ex.getCause());
                    showMessage("cannot reach the database!", true);
                }
            }
        }.execute();
    }

    private void enterMenu() {
        if (gifTimer != null) gifTimer.stop();
        frame.dispose();
        if (onSuccess != null) onSuccess.run();
    }

    // ---------------------------------------------------------------- database
    // The only two places that talk to PlayerDAO. If your signatures differ, change them here.

    /** @return the logged-in player, or null when the username / password hash do not match. */
    private Player authenticate(String username, String passwordHash) throws Exception {
        return new PlayerDAO().authenticate(username, passwordHash);
    }

    /** @return true when the account was created, false when the username is already taken. */
    private boolean register(String username, String passwordHash) throws Exception {
        return new PlayerDAO().register(username, username, passwordHash);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginView(() -> new MenuView().displayWindow()).displayWindow());
    }
}