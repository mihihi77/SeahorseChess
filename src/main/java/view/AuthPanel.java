package view;

import controller.PasswordUtil;
import controller.SessionManager;
import dao.PlayerDAO;
import model.Player;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Area;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class AuthPanel extends JPanel {

    private static final int BOX_W = 640;
    private static final int MARGIN = 40;
    private static final int INNER_W = BOX_W - 2 * MARGIN;

    private static final Color BOX_BORDER = new Color(20, 28, 44);
    private static final Color BOX_FILL = new Color(250, 238, 220);
    private static final Color LABEL = new Color(60, 62, 76);
    private static final Color BAD = new Color(200, 30, 50);
    private static final Color GOOD = new Color(20, 120, 60);
    private static final Color INFO = new Color(90, 100, 120);

    private static final int USERNAME_MIN = 3;
    private static final int USERNAME_MAX = 16;
    private static final int PASSWORD_MIN = 6;
    private static final int PASSWORD_MAX = 32;

    private final PlayerDAO playerDAO = new PlayerDAO();

    private final Runnable onLogin;
    private final Runnable onGuest;
    private final Runnable onBack;
    private final Consumer<Player> onAuthenticated;
    private final boolean perSlotMode;

    private final HandButton tabLogin;
    private final HandButton tabRegister;

    private final PixelTextField userField =
            new PixelTextField(false, USERNAME_MAX);

    private final PixelTextField passField =
            new PixelTextField(true, PASSWORD_MAX);

    private final PixelTextField pass2Field =
            new PixelTextField(true, PASSWORD_MAX);

    private final HandButton mainButton;
    private final HandButton guestButton;
    private final HandButton backButton;

    private boolean registerMode = false;
    private boolean busy = false;

    private String message = "";
    private Color messageColor = INFO;

    private int boxY;
    private int boxH;
    private int labelY1;
    private int labelY2;
    private int labelY3;
    private int messageY;

    private boolean showThirdField;

    public AuthPanel(
            int panelW,
            int panelH,
            Runnable onLogin,
            Runnable onGuest,
            Runnable onBack
    ) {
        this(panelW, panelH, onLogin, onGuest, onBack, null);
    }

    public AuthPanel(
            int panelW,
            int panelH,
            Consumer<Player> onAuthenticated,
            Runnable onBack
    ) {
        this(panelW, panelH, null, null, onBack, onAuthenticated);
    }

    private AuthPanel(
            int panelW,
            int panelH,
            Runnable onLogin,
            Runnable onGuest,
            Runnable onBack,
            Consumer<Player> onAuthenticated
    ) {
        super(null);

        this.onLogin = onLogin;
        this.onGuest = onGuest;
        this.onBack = onBack;
        this.onAuthenticated = onAuthenticated;
        this.perSlotMode = onAuthenticated != null;

        setBounds(0, 0, panelW, panelH);
        setOpaque(false);
        setVisible(false);

        addMouseListener(new MouseAdapter() {});
        addMouseMotionListener(new MouseMotionAdapter() {});

        Color dark = new Color(20, 28, 44);

        tabLogin = new HandButton(
                "login", 0, 0, 10, 10, 1,
                dark,
                new Color(255, 252, 245),
                dark
        );

        tabRegister = new HandButton(
                "register", 0, 0, 10, 10, 1,
                dark,
                new Color(255, 252, 245),
                dark
        );

        mainButton = new HandButton(
                "login", 0, 0, 10, 10, 2,
                new Color(22, 101, 52),
                new Color(134, 239, 172),
                new Color(14, 70, 36)
        );

        guestButton = new HandButton(
                "play as guest", 0, 0, 10, 10, 1,
                dark,
                new Color(255, 252, 245),
                dark
        );

        backButton = new HandButton(
                "back", 0, 0, 10, 10, 1,
                dark,
                new Color(255, 252, 245),
                dark
        );

        tabLogin.addActionListener(e -> setMode(false));
        tabRegister.addActionListener(e -> setMode(true));
        mainButton.addActionListener(e -> submit());

        guestButton.addActionListener(e -> {
            if (!busy && onGuest != null) {
                onGuest.run();
            }
        });

        backButton.addActionListener(e -> {
            if (!busy) {
                onBack.run();
            }
        });

        List<PixelTextField> order = new ArrayList<>(
                List.of(userField, passField, pass2Field)
        );

        for (PixelTextField f : order) {
            f.setOnEnter(this::submit);
            f.setOnTab(dir -> moveFocus(order, f, dir));
        }

        add(tabLogin);
        add(tabRegister);
        add(userField);
        add(passField);
        add(pass2Field);
        add(mainButton);
        add(guestButton);
        add(backButton);

        layoutForMode();
    }

    public void open() {
        setBusy(false);

        userField.setText("");
        passField.setText("");
        pass2Field.setText("");

        setMessage("", INFO);

        registerMode = false;

        layoutForMode();
        setVisible(true);

        SwingUtilities.invokeLater(
                userField::requestFocusInWindow
        );
    }

    public void close() {
        setVisible(false);
    }

    private void setMode(boolean register) {
        if (busy) {
            return;
        }

        registerMode = register;

        setMessage("", INFO);
        layoutForMode();

        userField.requestFocusInWindow();
    }

    private void layoutForMode() {
        showThirdField = registerMode;

        boxH = registerMode ? 704 : 600;
        boxY = (getHeight() - boxH) / 2;

        int x = (getWidth() - BOX_W) / 2 + MARGIN;
        int y = boxY + 28;

        tabLogin.setBounds(
                x,
                y,
                (INNER_W - 20) / 2,
                60
        );

        tabRegister.setBounds(
                x + (INNER_W - 20) / 2 + 20,
                y,
                (INNER_W - 20) / 2,
                60
        );

        tabLogin.setSelected(!registerMode);
        tabRegister.setSelected(registerMode);

        labelY1 = boxY + 112;

        userField.setBounds(
                x,
                boxY + 148,
                INNER_W,
                56
        );

        labelY2 = boxY + 222;

        passField.setBounds(
                x,
                boxY + 258,
                INNER_W,
                56
        );

        int next = boxY + 332;

        if (registerMode) {
            labelY3 = next;

            pass2Field.setBounds(
                    x,
                    next + 36,
                    INNER_W,
                    56
            );

            pass2Field.setVisible(true);

            next += 110;
        } else {
            pass2Field.setVisible(false);
        }

        messageY = next;

        mainButton.setBounds(
                x,
                next + 82,
                INNER_W,
                72
        );

        mainButton.setLabel(
                registerMode ? "register" : "login"
        );

        int rowY = next + 82 + 72 + 20;

        guestButton.setVisible(!perSlotMode);

        if (perSlotMode) {
            backButton.setBounds(
                    x,
                    rowY,
                    INNER_W,
                    56
            );
        } else {
            guestButton.setBounds(
                    x,
                    rowY,
                    350,
                    56
            );

            backButton.setBounds(
                    x + 370,
                    rowY,
                    INNER_W - 370,
                    56
            );
        }

        repaint();
    }

    private void moveFocus(
            List<PixelTextField> order,
            PixelTextField from,
            int dir
    ) {
        List<PixelTextField> visible = new ArrayList<>();

        for (PixelTextField f : order) {
            if (f.isVisible()) {
                visible.add(f);
            }
        }

        int i = visible.indexOf(from);

        visible.get(
                Math.floorMod(i + dir, visible.size())
        ).requestFocusInWindow();
    }

    private void setMessage(String text, Color color) {
        message = text;
        messageColor = color;

        repaint();
    }

    public void showExternalError(String text) {
        setMessage(text, BAD);
    }

    private void setBusy(boolean value) {
        busy = value;

        mainButton.setEnabled(!value);
        guestButton.setEnabled(!value);
        backButton.setEnabled(!value);

        tabLogin.setEnabled(!value);
        tabRegister.setEnabled(!value);
    }

    private void submit() {
        if (busy) {
            return;
        }

        if (registerMode) {
            doRegister();
        } else {
            doLogin();
        }
    }

    private void doLogin() {
        String username = userField.getText();
        String raw = passField.getText();

        if (username.isEmpty() || raw.isEmpty()) {
            setMessage(
                    "enter your username and password!",
                    BAD
            );
            return;
        }

        setBusy(true);
        setMessage("checking...", INFO);

        new SwingWorker<Player, Void>() {

            @Override
            protected Player doInBackground() throws Exception {
                return authenticate(
                        username,
                        PasswordUtil.hash(raw)
                );
            }

            @Override
            protected void done() {
                setBusy(false);

                Player player;

                try {
                    player = get();
                } catch (Exception ex) {
                    setMessage(
                            "cannot reach the database!",
                            BAD
                    );

                    System.err.println("Login failed: " + ex);
                    return;
                }

                if (player == null) {
                    setMessage(
                            "wrong username or password!",
                            BAD
                    );
                    return;
                }

                passField.setText("");
                pass2Field.setText("");

                if (perSlotMode) {
                    onAuthenticated.accept(player);
                } else {
                    SessionManager.login(player);
                    onLogin.run();
                }
            }

        }.execute();
    }

    private void doRegister() {
        String username = userField.getText();
        String raw = passField.getText();

        if (username.length() < USERNAME_MIN) {
            setMessage(
                    "username needs 3 to 16 letters or digits!",
                    BAD
            );
            return;
        }

        if (raw.length() < PASSWORD_MIN) {
            setMessage(
                    "password needs 6 or more characters!",
                    BAD
            );
            return;
        }

        if (!raw.equals(pass2Field.getText())) {
            setMessage(
                    "the two passwords do not match!",
                    BAD
            );
            return;
        }

        setBusy(true);
        setMessage("creating your account...", INFO);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                register(
                        username,
                        PasswordUtil.hash(raw)
                );
                return null;
            }

            @Override
            protected void done() {
                setBusy(false);

                try {
                    get();

                    passField.setText("");
                    pass2Field.setText("");

                    registerMode = false;
                    layoutForMode();

                    userField.setText(username);

                    setMessage(
                            "account created! you can log in now.",
                            GOOD
                    );

                    passField.requestFocusInWindow();

                } catch (Exception ex) {
                    String why = String.valueOf(
                            ex.getCause() != null
                                    ? ex.getCause().getMessage()
                                    : ex.getMessage()
                    );

                    boolean duplicate =
                            why.contains("ORA-00001")
                                    || why.toLowerCase().contains("unique")
                                    || why.toLowerCase().contains("duplicate");

                    setMessage(
                            duplicate
                                    ? "that username is already taken!"
                                    : "could not create the account!",
                            BAD
                    );

                    System.err.println(
                            "Register failed: " + why
                    );
                }
            }

        }.execute();
    }

    private Player authenticate(
            String username,
            String passwordHash
    ) throws Exception {
        return playerDAO.authenticate(username, passwordHash);
    }

    private void register(
            String username,
            String passwordHash
    ) throws Exception {
        playerDAO.register(username, passwordHash);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();

        g2d.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_OFF
        );

        g2d.setColor(new Color(4, 10, 24, 175));
        g2d.fillRect(0, 0, getWidth(), getHeight());

        int boxX = (getWidth() - BOX_W) / 2;

        Area outer = PixelRoundButton.roundArea(
                boxX,
                boxY,
                BOX_W,
                boxH,
                8
        );

        Area inner = PixelRoundButton.roundArea(
                boxX + 8,
                boxY + 8,
                BOX_W - 16,
                boxH - 16,
                4
        );

        Area ring = new Area(outer);
        ring.subtract(inner);

        g2d.setColor(new Color(0, 0, 0, 70));

        g2d.translate(8, 10);
        g2d.fill(outer);
        g2d.translate(-8, -10);

        g2d.setColor(BOX_FILL);
        g2d.fill(inner);

        g2d.setColor(BOX_BORDER);
        g2d.fill(ring);

        PixelFont font = PixelFont.getInstance();

        int x = boxX + MARGIN;

        font.drawText(
                g2d,
                "username",
                x,
                labelY1,
                1,
                -14,
                14,
                LABEL
        );

        font.drawText(
                g2d,
                "password",
                x,
                labelY2,
                1,
                -14,
                14,
                LABEL
        );

        if (showThirdField) {
            font.drawText(
                    g2d,
                    "repeat password",
                    x,
                    labelY3,
                    1,
                    -14,
                    14,
                    LABEL
            );
        }

        int lineY = messageY;

        for (String line : wrap(font, message, INNER_W)) {
            font.drawText(
                    g2d,
                    line,
                    x,
                    lineY,
                    1,
                    -14,
                    14,
                    messageColor
            );

            lineY += 34;
        }

        g2d.dispose();
    }

    private static List<String> wrap(
            PixelFont font,
            String text,
            int maxW
    ) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }

            String candidate = line.length() == 0
                    ? word
                    : line + " " + word;

            if (line.length() > 0
                    && font.getTextWidth(
                    candidate, 1, -14, 14
            ) > maxW) {

                lines.add(line.toString());
                line = new StringBuilder(word);

            } else {
                line = new StringBuilder(candidate);
            }
        }

        if (line.length() > 0) {
            lines.add(line.toString());
        }

        return lines;
    }
}
