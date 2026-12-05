package view;

import controller.ProfileController;
import controller.ProfileSummary;
import controller.SessionManager;
import model.Player;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.Locale;

public class UserProfileView extends JFrame {

    private final MenuView parentMenu;
    private final Player user;
    private final ProfileController profileController =
            new ProfileController();

    private final JLabel displayName =
            createLabel("loading...", 36, Color.WHITE);

    private final JLabel username =
            createLabel("", 18, UiKit.MUTED);

    private final JLabel matches =
            createLabel("-", 42, Color.WHITE);

    private final JLabel wins =
            createLabel("-", 42, UiKit.GOOD);

    private final JLabel losses =
            createLabel("-", 42, UiKit.BAD);

    private final JLabel winRate =
            createLabel("-", 42, UiKit.GOLD);

    private final JLabel globalRank =
            createLabel("-", 28, UiKit.GOLD);

    private final JLabel favoriteColor =
            createLabel("-", 28, Color.WHITE);

    private final JLabel recentForm =
            createLabel("-", 24, Color.WHITE);

    private final JLabel status =
            createLabel("", 16, UiKit.MUTED);

    private PixelRoundButton historyButton;
    private PixelRoundButton changeNameButton;

    private ProfileSummary summary;
    private boolean busy = false;

    public UserProfileView() {
        this(null, SessionManager.getCurrentUser());
    }

    public UserProfileView(Player user) {
        this(null, user);
    }

    public UserProfileView(MenuView parentMenu, Player user) {
        super("LUDO Chess - Profile");

        this.parentMenu = parentMenu;
        this.user = user;

        buildUI();
    }

    public void displayWindow() {
        setVisible(true);
        loadProfile();
    }

    private void buildUI() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1000, 760);
        setResizable(false);
        setLocationRelativeTo(null);

        ImageIcon logo = new ImageIcon(Theme.LOGO_PATH);

        if (logo.getIconWidth() > 0) {
            setIconImage(logo.getImage());
        }

        JPanel content = new JPanel(new BorderLayout(0, 20));

        content.setBackground(UiKit.NAVY);
        content.setBorder(new EmptyBorder(20, 30, 24, 30));

        content.add(
                new PixelTitle("profile", 56, Color.WHITE),
                BorderLayout.NORTH
        );

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        GridBagConstraints c = new GridBagConstraints();

        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 16, 0);

        c.gridy = 0;
        c.weighty = 0.30;
        body.add(createHeader(), c);

        c.gridy = 1;
        c.weighty = 0.30;
        body.add(createCareerStats(), c);

        c.gridy = 2;
        c.weighty = 0.40;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(createStandingPanel(), c);

        content.add(body, BorderLayout.CENTER);
        content.add(createFooter(), BorderLayout.SOUTH);

        setContentPane(content);
    }

    private JPanel createHeader() {
        JPanel panel = createCard();
        panel.setLayout(new GridLayout(3, 1, 0, 4));

        JLabel badge = createLabel(
                "registered player",
                18,
                UiKit.GOOD
        );

        panel.add(displayName);
        panel.add(username);
        panel.add(badge);

        return panel;
    }

    private JPanel createCareerStats() {
        JPanel panel = new JPanel(new GridLayout(1, 4, 12, 0));
        panel.setOpaque(false);

        panel.add(createStatCard("matches played", matches));
        panel.add(createStatCard("wins", wins));
        panel.add(createStatCard("losses", losses));
        panel.add(createStatCard("win rate", winRate));

        return panel;
    }

    private JPanel createStatCard(String title, JLabel value) {
        JPanel card = createCard();

        card.setLayout(new GridLayout(2, 1, 0, 6));

        JLabel heading = createLabel(title, 18, UiKit.MUTED);

        card.add(heading);
        card.add(value);

        return card;
    }

    private JPanel createStandingPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));

        panel.setOpaque(false);

        JPanel standing = new JPanel(
                new GridLayout(1, 2, 12, 0)
        );

        standing.setOpaque(false);

        standing.add(createStatCard("global rank", globalRank));

        standing.add(
                createStatCard("favorite color", favoriteColor)
        );

        panel.add(standing, BorderLayout.NORTH);

        JPanel formCard = createCard();

        formCard.setLayout(new GridLayout(2, 1, 0, 6));

        formCard.add(
                createLabel("last 5 matches", 20, UiKit.MUTED)
        );

        formCard.add(recentForm);

        panel.add(formCard, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createFooter() {
        JPanel footer = new JPanel(new BorderLayout(0, 12));

        footer.setOpaque(false);

        footer.add(status, BorderLayout.NORTH);

        JPanel buttons = new JPanel(
                new FlowLayout(FlowLayout.CENTER, 18, 0)
        );

        buttons.setOpaque(false);

        historyButton = new PixelRoundButton(
                "history",
                0, 0, 220, 58,
                new Color(30, 64, 130),
                new Color(155, 190, 240),
                new Color(20, 40, 80),
                36
        );

        changeNameButton = new PixelRoundButton(
                "change name",
                0, 0, 250, 58,
                new Color(22, 101, 52),
                new Color(134, 239, 172),
                new Color(14, 70, 36),
                36
        );

        PixelRoundButton closeButton = new PixelRoundButton(
                "close",
                0, 0, 180, 58,
                new Color(150, 20, 38),
                new Color(252, 150, 150),
                new Color(110, 12, 28),
                36
        );

        historyButton.setPreferredSize(
                new Dimension(220, 58)
        );

        changeNameButton.setPreferredSize(
                new Dimension(250, 58)
        );

        closeButton.setPreferredSize(
                new Dimension(180, 58)
        );

        historyButton.addActionListener(e -> openHistory());
        changeNameButton.addActionListener(e -> changeName());
        closeButton.addActionListener(e -> dispose());

        historyButton.setEnabled(false);
        changeNameButton.setEnabled(false);

        buttons.add(historyButton);
        buttons.add(changeNameButton);
        buttons.add(closeButton);

        footer.add(buttons, BorderLayout.CENTER);

        return footer;
    }

    private JPanel createCard() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();

                g2d.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_OFF
                );

                int w = getWidth();
                int h = getHeight();

                g2d.setColor(UiKit.EDGE);
                g2d.fill(PixelRoundButton.roundArea(
                        0, 0, w, h, 4));

                g2d.setColor(UiKit.PANEL);
                g2d.fill(PixelRoundButton.roundArea(
                        3, 3, w - 6, h - 6, 2));

                g2d.dispose();
            }
        };

        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(17, 19, 17, 19));

        return panel;
    }

    private static JLabel createLabel(
            String text,
            int size,
            Color color
    ) {
        JLabel label = new JLabel(
                text,
                SwingConstants.CENTER
        ) {
            @Override
            protected void paintComponent(Graphics g) {
                String value = getText();

                if (value == null || value.isEmpty()) {
                    return;
                }

                PixelFont font = PixelFont.getInstance();

                boolean supported = true;

                for (char ch : value.toCharArray()) {
                    if (ch != ' ' && !font.supports(ch)) {
                        supported = false;
                        break;
                    }
                }

                if (!supported) {
                    super.paintComponent(g);
                    return;
                }

                Graphics2D g2d = (Graphics2D) g.create();

                int fittedSize = font.fit(
                        value,
                        Math.max(1, getWidth() - 12),
                        size,
                        12
                );

                font.drawCentered(
                        g2d,
                        value,
                        getWidth() / 2,
                        getHeight() / 2,
                        fittedSize,
                        getForeground()
                );

                g2d.dispose();
            }
        };

        label.setForeground(color);

        label.setFont(
                new Font(Font.MONOSPACED, Font.BOLD, size)
        );

        label.setPreferredSize(
                new Dimension(100, size + 12)
        );

        return label;
    }

    private void setBusy(boolean value) {
        busy = value;

        boolean available = !value && summary != null;

        historyButton.setEnabled(available);
        changeNameButton.setEnabled(available);
    }

    private void showStatus(String message, Color color) {
        status.setText(message);
        status.setForeground(color);

        status.repaint();
    }

    private void loadProfile() {
        if (busy) {
            return;
        }

        if (user == null || user.getPlayerId() <= 0) {
            displayName.setText("not signed in");

            showStatus(
                    "please sign in first!",
                    UiKit.BAD
            );

            return;
        }

        setBusy(true);

        showStatus("loading profile...", UiKit.MUTED);

        new SwingWorker<ProfileSummary, Void>() {

            @Override
            protected ProfileSummary doInBackground()
                    throws Exception {

                return profileController.loadProfile(
                        user.getPlayerId()
                );
            }

            @Override
            protected void done() {
                try {
                    summary = get();

                    if (isDisplayable()) {
                        updateProfileLabels(summary);
                        showStatus("", UiKit.MUTED);
                    }

                } catch (Exception ex) {
                    if (isDisplayable()) {
                        showStatus(
                                "could not load profile!",
                                UiKit.BAD
                        );
                    }

                    System.err.println(
                            "Profile load failed: " + ex
                    );

                } finally {
                    setBusy(false);
                }
            }

        }.execute();
    }

    private void updateProfileLabels(ProfileSummary summary) {
        displayName.setText(summary.getDisplayName());

        username.setText(
                "@" + summary.getUsername()
        );

        matches.setText(
                String.valueOf(summary.getMatchesPlayed())
        );

        wins.setText(
                String.valueOf(summary.getWins())
        );

        losses.setText(
                String.valueOf(summary.getLosses())
        );

        winRate.setText(
                String.format(
                        Locale.ROOT,
                        "%.1f%%",
                        summary.getWinRatePercent()
                )
        );

        globalRank.setText(summary.getGlobalRankText());

        String color = summary.getFavoriteColor();

        favoriteColor.setText(color);

        favoriteColor.setForeground(
                Theme.PLAYER_COLORS.getOrDefault(
                        color.toUpperCase(Locale.ROOT),
                        UiKit.MUTED
                )
        );

        recentForm.setText(summary.getRecentFormText());

        repaint();
    }

    private void openHistory() {
        if (user != null && summary != null && !busy) {
            new MatchHistoryView(user).displayWindow();
        }
    }

    private void changeName() {
        if (user == null || summary == null || busy) {
            return;
        }

        String newName = JOptionPane.showInputDialog(
                this,
                "Enter a new display name (3-16 characters):",
                summary.getDisplayName()
        );

        if (newName == null) {
            return;
        }

        String trimmed = newName.trim();

        if (trimmed.length() < 3 || trimmed.length() > 16) {
            JOptionPane.showMessageDialog(
                    this,
                    "Display name must be 3 to 16 characters.",
                    "Invalid name",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        setBusy(true);

        showStatus("updating name...", UiKit.MUTED);

        new SwingWorker<String, Void>() {

            @Override
            protected String doInBackground() {
                return profileController.updateDisplayName(
                        user.getPlayerId(),
                        trimmed
                );
            }

            @Override
            protected void done() {
                setBusy(false);

                try {
                    String error = get();

                    if (error != null) {
                        if (isDisplayable()) {
                            JOptionPane.showMessageDialog(
                                    UserProfileView.this,
                                    error,
                                    "Change name",
                                    JOptionPane.WARNING_MESSAGE
                            );

                            showStatus(
                                    "could not update name!",
                                    UiKit.BAD
                            );
                        }

                        return;
                    }

                    if (parentMenu != null) {
                        parentMenu.refreshSession();
                    }

                    if (isDisplayable()) {
                        loadProfile();
                    }

                } catch (Exception ex) {
                    if (isDisplayable()) {
                        showStatus(
                                "could not update name!",
                                UiKit.BAD
                        );
                    }

                    System.err.println(
                            "Profile update failed: " + ex
                    );
                }
            }

        }.execute();
    }
}