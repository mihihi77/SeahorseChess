package view;

import dao.PlayerDAO;
import model.Player;
import controller.PasswordUtil;
import controller.SessionManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Area;
import java.util.regex.Pattern;

/**
 * First screen of the game: two tabs, "Đăng nhập" (login) and "Đăng ký" (register).
 * After a successful login (or "play as guest") it opens the MenuView.
 *
 * Flow, as agreed:
 *   register: PasswordUtil.hash(raw) -> PlayerDAO.register(...)
 *   login   : PasswordUtil.hash(raw) -> PlayerDAO.authenticate(...) -> SessionManager.login(player)
 */
public class LoginView {

    private static final int CARD_W = 560;
    private static final int PAD = 24;
    private static final int FIELD_H = 44;
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,20}");
    private static final Color INK = new Color(20, 28, 44);
    private static final Color CARD_FILL = new Color(250, 238, 220);

    private final PlayerDAO playerDAO;

    private JFrame frame;
    private JPanel content;
    private JPanel card;
    private JPanel loginForm;
    private JPanel registerForm;
    private PixelRoundButton loginTab;
    private PixelRoundButton registerTab;

    private JTextField loginUser;
    private JPasswordField loginPass;
    private JLabel loginMsg;
    private PixelRoundButton loginButton;

    private JTextField regUser;
    private JTextField regName;
    private JPasswordField regPass;
    private JPasswordField regPass2;
    private JLabel regMsg;
    private PixelRoundButton registerButton;

    public LoginView() {
        this(new PlayerDAO());
    }

    public LoginView(PlayerDAO playerDAO) {
        this.playerDAO = playerDAO;
    }

    // ---------------------------------------------------------------- window

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Đăng nhập");
        content = buildContent();
        Theme.showFrame(frame, content);
        showTab(true);
        loginUser.requestFocusInWindow();
    }

    /** Builds the whole screen (also used by tests, without opening a window). */
    JPanel buildContent() {
        content = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setColor(UiKit.NAVY);
                g2d.fillRect(0, 0, getWidth(), getHeight());
                drawLogo(g2d, getWidth() / 2, 92);
                g2d.dispose();
            }
        };
        content.setPreferredSize(new Dimension(Theme.WIN_W, Theme.WIN_H));

        card = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                int w = getWidth() - 10;
                int h = getHeight() - 10;
                Area outer = PixelRoundButton.roundArea(0, 0, w, h, 8);
                Area inner = PixelRoundButton.roundArea(8, 8, w - 16, h - 16, 4);
                Area ring = new Area(outer);
                ring.subtract(inner);

                g2d.setColor(new Color(0, 0, 0, 90));          // shadow
                g2d.translate(10, 10);
                g2d.fill(outer);
                g2d.translate(-10, -10);

                g2d.setColor(CARD_FILL);
                g2d.fill(inner);
                g2d.setColor(INK);
                g2d.fill(ring);
                g2d.dispose();
            }
        };
        card.setOpaque(false);

        loginTab = tab("Đăng nhập", PAD);
        registerTab = tab("Đăng ký", PAD + (CARD_W - 10 - 2 * PAD) / 2 + 8);
        loginTab.addActionListener(e -> showTab(true));
        registerTab.addActionListener(e -> showTab(false));
        card.add(loginTab);
        card.add(registerTab);

        buildLoginForm();
        buildRegisterForm();
        card.add(loginForm);
        card.add(registerForm);
        content.add(card);

        showTab(true);
        return content;
    }

    private void drawLogo(Graphics2D g2d, int cx, int midY) {
        String text = "LUDO";
        Color[] colors = {new Color(120, 240, 240), new Color(200, 100, 240),
                new Color(70, 130, 230), new Color(225, 80, 70)};
        int size = 96;
        int x = cx - UiFont.width(UiFont.Face.KA1, size, text) / 2;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            UiFont.draw(g2d, UiFont.Face.KA1, size, ch, x, midY, colors[i]);
            x += UiFont.width(UiFont.Face.KA1, size, ch);
        }
    }

    private PixelRoundButton tab(String text, int x) {
        int w = (CARD_W - 10 - 2 * PAD) / 2 - 8;
        return new PixelRoundButton(text, x, PAD, w, 56,
                INK, new Color(255, 255, 255, 160), INK, 40);
    }

    private void buildLoginForm() {
        loginForm = new JPanel(null);
        loginForm.setOpaque(false);
        loginForm.setBounds(PAD, 96, CARD_W - 10 - 2 * PAD, 340);
        int w = loginForm.getWidth();

        loginUser = new JTextField();
        loginPass = new JPasswordField();
        addRow(loginForm, "Tên đăng nhập", loginUser, 0, w);
        addRow(loginForm, "Mật khẩu", loginPass, 84, w);

        loginMsg = message(168, w);
        loginForm.add(loginMsg);

        loginButton = new PixelRoundButton("Đăng nhập", 0, 200, w, 64,
                new Color(22, 101, 52), new Color(134, 239, 172, 200), new Color(14, 70, 36), 44);
        loginButton.addActionListener(e -> doLogin());
        loginForm.add(loginButton);

        PixelRoundButton guest = new PixelRoundButton("Chơi với tư cách khách", 0, 280, w, 52,
                INK, new Color(255, 255, 255, 120), INK, 36);
        guest.addActionListener(e -> openMenu());
        loginForm.add(guest);
    }

    private void buildRegisterForm() {
        registerForm = new JPanel(null);
        registerForm.setOpaque(false);
        registerForm.setBounds(PAD, 96, CARD_W - 10 - 2 * PAD, 520);
        int w = registerForm.getWidth();

        regUser = new JTextField();
        regName = new JTextField();
        regPass = new JPasswordField();
        regPass2 = new JPasswordField();
        addRow(registerForm, "Tên đăng nhập", regUser, 0, w);
        addRow(registerForm, "Tên hiển thị", regName, 84, w);
        addRow(registerForm, "Mật khẩu", regPass, 168, w);
        addRow(registerForm, "Nhập lại mật khẩu", regPass2, 252, w);

        regMsg = message(336, w);
        registerForm.add(regMsg);

        registerButton = new PixelRoundButton("Đăng ký", 0, 372, w, 64,
                new Color(150, 20, 38), new Color(252, 129, 129, 200), new Color(110, 12, 28), 44);
        registerButton.addActionListener(e -> doRegister());
        registerForm.add(registerButton);
    }

    private void addRow(JPanel parent, String caption, JTextField field, int y, int w) {
        JLabel l = UiKit.label(caption, 15, INK);
        l.setFont(UiKit.bold(15));
        l.setBounds(2, y, w, 22);
        UiKit.styleField(field);
        field.setBounds(0, y + 26, w, FIELD_H);
        parent.add(l);
        parent.add(field);
    }

    private JLabel message(int y, int w) {
        JLabel l = new JLabel(" ", SwingConstants.CENTER);
        l.setFont(UiKit.bold(15));
        l.setBounds(0, y, w, 26);
        return l;
    }

    /** Shows the login (true) or register (false) tab and resizes/centers the card. */
    private void showTab(boolean login) {
        loginForm.setVisible(login);
        registerForm.setVisible(!login);
        loginTab.setSelected(login);
        registerTab.setSelected(!login);

        int h = login ? 96 + 340 + 30 : 96 + 456 + 30;
        card.setSize(CARD_W, h);
        int w = content.getWidth() > 0 ? content.getWidth() : Theme.WIN_W;
        card.setLocation((w - CARD_W) / 2, 190);
        if (frame != null) {
            frame.getRootPane().setDefaultButton(login ? loginButton : registerButton);
        }
        loginMsg.setText(" ");
        regMsg.setText(" ");
        content.repaint();
    }

    // ---------------------------------------------------------------- actions

    private void doLogin() {
        String username = loginUser.getText().trim().toLowerCase();
        String raw = new String(loginPass.getPassword());
        if (username.isEmpty() || raw.isEmpty()) {
            say(loginMsg, "Vui lòng nhập tên đăng nhập và mật khẩu.", UiKit.BAD);
            return;
        }

        setBusy(loginButton, true);
        say(loginMsg, "Đang kiểm tra...", new Color(90, 100, 120));
        new SwingWorker<Player, Void>() {
            @Override
            protected Player doInBackground() throws Exception {
                return authenticate(username, PasswordUtil.hash(raw));
            }

            @Override
            protected void done() {
                setBusy(loginButton, false);
                try {
                    Player player = get();
                    if (player == null) {
                        say(loginMsg, "Sai tên đăng nhập hoặc mật khẩu.", UiKit.BAD);
                        return;
                    }
                    SessionManager.login(player);
                    openMenu();
                } catch (Exception ex) {
                    say(loginMsg, "Không kết nối được cơ sở dữ liệu.", UiKit.BAD);
                    System.err.println("Login failed: " + ex);
                }
            }
        }.execute();
    }

    private void doRegister() {
        String username = regUser.getText().trim().toLowerCase();
        String display = regName.getText().trim();
        String raw = new String(regPass.getPassword());
        String raw2 = new String(regPass2.getPassword());

        if (username.isEmpty() || raw.isEmpty() || raw2.isEmpty()) {
            say(regMsg, "Vui lòng nhập đầy đủ thông tin.", UiKit.BAD);
            return;
        }
        if (!USERNAME.matcher(username).matches()) {
            say(regMsg, "Tên đăng nhập: 3-20 ký tự, chỉ gồm chữ, số hoặc _", UiKit.BAD);
            return;
        }
        if (raw.length() < 6) {
            say(regMsg, "Mật khẩu tối thiểu 6 ký tự.", UiKit.BAD);
            return;
        }
        if (!raw.equals(raw2)) {
            say(regMsg, "Mật khẩu nhập lại không khớp.", UiKit.BAD);
            return;
        }
        String shownName = display.isEmpty() ? username : display;

        setBusy(registerButton, true);
        say(regMsg, "Đang tạo tài khoản...", new Color(90, 100, 120));
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                register(username, shownName, PasswordUtil.hash(raw));
                return null;
            }

            @Override
            protected void done() {
                setBusy(registerButton, false);
                try {
                    get();
                    regPass.setText("");
                    regPass2.setText("");
                    showTab(true);
                    loginUser.setText(username);
                    loginPass.setText("");
                    say(loginMsg, "Đăng ký thành công! Hãy đăng nhập.", new Color(20, 120, 60));
                    loginPass.requestFocusInWindow();
                } catch (Exception ex) {
                    String why = String.valueOf(ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage());
                    boolean duplicate = why.contains("ORA-00001") || why.toLowerCase().contains("unique")
                            || why.toLowerCase().contains("duplicate");
                    say(regMsg, duplicate ? "Tên đăng nhập đã tồn tại." : "Không đăng ký được: " + shorten(why),
                            UiKit.BAD);
                }
            }
        }.execute();
    }

    // ---- the only two places that talk to the DAO: change them if your PlayerDAO signatures differ

    private Player authenticate(String username, String passwordHash) throws Exception {
        return playerDAO.authenticate(username, passwordHash);
    }

    private void register(String username, String displayName,
                          String passwordHash) throws Exception {
        playerDAO.register(username, passwordHash);
    }

    // ---------------------------------------------------------------- helpers

    private void openMenu() {
        if (frame != null) frame.dispose();
        new MenuView().displayWindow();
    }

    private static void say(JLabel label, String text, Color color) {
        label.setForeground(color);
        label.setText(text);
    }

    private static void setBusy(AbstractButton b, boolean busy) {
        b.setEnabled(!busy);
    }

    private static String shorten(String s) {
        return s.length() > 40 ? s.substring(0, 40) + "..." : s;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginView().displayWindow());
    }
}
