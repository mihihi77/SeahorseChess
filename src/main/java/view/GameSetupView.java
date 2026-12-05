package view;

import controller.SessionManager;
import controller.SlotAuthValidator;
import model.Player;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GameSetupView {

    public static class PlayerSetupData {
        public final int slotIndex;
        public final Integer playerId;
        public final String username;
        public final String name;
        public final String colorName;
        public final Color color;

        public PlayerSetupData(
                int slotIndex,
                String name,
                String colorName,
                Color color
        ) {
            this(slotIndex, null, null, name, colorName, color);
        }

        public PlayerSetupData(
                int slotIndex,
                Integer playerId,
                String username,
                String name,
                String colorName,
                Color color
        ) {
            this.slotIndex = slotIndex;
            this.playerId = playerId;
            this.username = username;
            this.name = name;
            this.colorName = colorName;
            this.color = color;
        }
    }

    public interface OnStartGameListener {
        void onStartGame(List<PlayerSetupData> players);
    }

    private static final int TITLE_Y = 36;
    private static final int PLAYERS_LABEL_X = 110;
    private static final int MODE_BUTTON_Y = 120;
    private static final int MODE_BUTTON_W = 160;
    private static final int MODE_BUTTON_H = 62;

    private static final int ROWS_X = 110;
    private static final int ROWS_Y = 210;
    private static final int ROWS_H = 490;

    private static final int ERROR_Y = 720;
    private static final int NAV_BUTTON_Y = 765;
    private static final int NAV_BUTTON_W = 280;
    private static final int NAV_BUTTON_H = 64;

    private static final Color LABEL_COLOR =
            new Color(210, 235, 255);

    private static final int MAX_NAME_LENGTH = 16;

    private final MenuView parentMenu;
    private final OnStartGameListener startListener;
    private final List<PlayerRow> rows = new ArrayList<>();

    private final String[] savedNames = {"", "", "", ""};
    private final Integer[] savedPlayerIds = {null, null, null, null};
    private final String[] savedUsernames = {null, null, null, null};
    private final String[] savedColors = {null, null, null, null};

    private final boolean hostLoggedIn;

    private JFrame frame;
    private JPanel setupPanel;
    private JPanel rowsContainer;

    private PixelButton btn2Players;
    private PixelButton btn4Players;

    private AuthPanel slotAuthPanel;
    private PlayerRow pendingAuthRow;

    private int playerCount = 4;
    private String errorMessage = "";

    public GameSetupView(
            MenuView parentMenu,
            OnStartGameListener startListener
    ) {
        this.parentMenu = parentMenu;
        this.startListener = startListener;

        Player host = SessionManager.getCurrentUser();

        hostLoggedIn = SessionManager.isLoggedIn()
                && host != null
                && host.getPlayerId() > 0;

        if (hostLoggedIn) {
            String displayName =
                    host.getName() != null
                            && !host.getName().isBlank()
                            ? host.getName()
                            : host.getUsername();

            savedPlayerIds[0] = host.getPlayerId();
            savedUsernames[0] = host.getUsername();
            savedNames[0] = displayName != null ? displayName : "";
        }
    }

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Setup");
        setupPanel = createSetupPanel();

        addModeButtons();
        addRowsContainer();
        addNavigationButtons();

        slotAuthPanel = new AuthPanel(
                Theme.WIN_W,
                Theme.WIN_H,
                this::onSlotAuthenticated,
                this::closeSlotAuth
        );

        setupPanel.add(slotAuthPanel);
        setupPanel.setComponentZOrder(slotAuthPanel, 0);

        rebuildPlayerRows();

        Theme.showFrame(frame, setupPanel);
    }

    private JPanel createSetupPanel() {
        JPanel panel = new JPanel(null) {

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2d = (Graphics2D) g.create();

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                PixelFont font = PixelFont.getInstance();

                font.drawCentered(
                        g2d,
                        "game setup",
                        getWidth() / 2,
                        TITLE_Y + 34,
                        64,
                        Color.WHITE
                );

                font.draw(
                        g2d,
                        "players",
                        PLAYERS_LABEL_X,
                        MODE_BUTTON_Y + MODE_BUTTON_H / 2,
                        36,
                        LABEL_COLOR
                );

                if (!errorMessage.isEmpty()) {
                    font.drawCentered(
                            g2d,
                            errorMessage,
                            getWidth() / 2,
                            ERROR_Y + 30,
                            30,
                            Theme.ERROR
                    );
                }

                g2d.dispose();
            }
        };

        panel.setPreferredSize(
                new Dimension(Theme.WIN_W, Theme.WIN_H)
        );

        return panel;
    }

    private void addModeButtons() {
        btn2Players = new PixelButton(
                "2p", 400, MODE_BUTTON_Y,
                MODE_BUTTON_W, MODE_BUTTON_H
        );

        btn4Players = new PixelButton(
                "4p", 600, MODE_BUTTON_Y,
                MODE_BUTTON_W, MODE_BUTTON_H
        );

        btn2Players.addActionListener(e -> setPlayerCount(2));
        btn4Players.addActionListener(e -> setPlayerCount(4));

        setupPanel.add(btn2Players);
        setupPanel.add(btn4Players);
    }

    private void addRowsContainer() {
        rowsContainer = new JPanel(null);
        rowsContainer.setOpaque(false);

        rowsContainer.setBounds(
                ROWS_X,
                ROWS_Y,
                Theme.WIN_W - 2 * ROWS_X,
                ROWS_H
        );

        setupPanel.add(rowsContainer);
    }

    private void addNavigationButtons() {
        PixelButton backButton = new PixelButton(
                "back", 260, NAV_BUTTON_Y,
                NAV_BUTTON_W, NAV_BUTTON_H
        );

        PixelButton startButton = new PixelButton(
                "start", 740, NAV_BUTTON_Y,
                NAV_BUTTON_W, NAV_BUTTON_H
        );

        backButton.addActionListener(e -> goBack());
        startButton.addActionListener(e -> handleStartClicked());

        setupPanel.add(backButton);
        setupPanel.add(startButton);
    }

    private void setPlayerCount(int count) {
        if (slotAuthPanel != null && slotAuthPanel.isVisible()) {
            return;
        }

        playerCount = count;
        rebuildPlayerRows();
    }

    private void goBack() {
        if (slotAuthPanel != null && slotAuthPanel.isVisible()) {
            return;
        }

        frame.dispose();

        if (parentMenu != null) {
            parentMenu.displayWindow();
        }
    }

    private void showError(String message) {
        errorMessage = message;
        setupPanel.repaint();
    }

    private void openSlotAuth(PlayerRow row) {
        pendingAuthRow = row;
        errorMessage = "";

        slotAuthPanel.open();
        setupPanel.repaint();
    }

    private void closeSlotAuth() {
        slotAuthPanel.close();
        pendingAuthRow = null;
        setupPanel.repaint();
    }

    private void onSlotAuthenticated(Player authed) {
        if (pendingAuthRow == null) {
            return;
        }

        int i = pendingAuthRow.index;

        String err = SlotAuthValidator.validateSlotSignIn(
                authed,
                i,
                savedPlayerIds
        );

        if (err != null) {
            slotAuthPanel.showExternalError(err);
            return;
        }

        String displayName =
                authed.getName() != null
                        && !authed.getName().isBlank()
                        ? authed.getName()
                        : authed.getUsername();

        savedPlayerIds[i] = authed.getPlayerId();
        savedUsernames[i] = authed.getUsername();
        savedNames[i] = displayName;

        pendingAuthRow.setAuthenticatedPlayer(
                savedPlayerIds[i],
                savedUsernames[i],
                savedNames[i]
        );

        closeSlotAuth();
    }

    private void handleAuthButton(PlayerRow row) {
        if (slotAuthPanel.isVisible()) {
            return;
        }

        if (row.index == 0 && hostLoggedIn) {
            return;
        }

        if (row.playerId == null) {
            openSlotAuth(row);
        } else {
            signOutSlot(row);
        }
    }

    private void signOutSlot(PlayerRow row) {
        int i = row.index;

        if (i == 0 && hostLoggedIn) {
            return;
        }

        savedPlayerIds[i] = null;
        savedUsernames[i] = null;
        savedNames[i] = "";

        row.clearAuthenticatedPlayer();

        errorMessage = "";
        setupPanel.repaint();
    }

    private void rebuildPlayerRows() {
        for (int i = 0; i < rows.size() && i < savedNames.length; i++) {
            PlayerRow existing = rows.get(i);

            if (existing.playerId == null) {
                savedNames[i] = existing.nameField.getText();
            }

            savedColors[i] = existing.selectedColor;
        }

        btn2Players.setSelected(playerCount == 2);
        btn4Players.setSelected(playerCount == 4);

        rowsContainer.removeAll();
        rows.clear();

        errorMessage = "";

        List<String> colorNames =
                new ArrayList<>(Theme.PLAYER_COLORS.keySet());

        Set<String> assignedColors = new HashSet<>();

        int gapY = playerCount == 2 ? 36 : 16;

        int rowHeight =
                (rowsContainer.getHeight()
                        - gapY * (playerCount - 1))
                        / playerCount;

        for (int i = 0; i < playerCount; i++) {
            String initialColor;

            if (playerCount == 2) {
                if (i == 0) {
                    initialColor = savedColors[0] != null
                            && Theme.PLAYER_COLORS.containsKey(savedColors[0])
                            ? savedColors[0]
                            : "RED";
                } else {
                    initialColor = getOppositeColor(rows.get(0).selectedColor);
                }
            } else {
                initialColor = pickAvailableColor(
                        savedColors[i],
                        colorNames.get(i % colorNames.size()),
                        assignedColors,
                        colorNames
                );
            }

            assignedColors.add(initialColor);

            PlayerRow row = new PlayerRow(
                    i,
                    initialColor,
                    i * (rowHeight + gapY),
                    rowsContainer.getWidth(),
                    rowHeight
            );

            if (savedPlayerIds[i] != null) {
                row.setAuthenticatedPlayer(
                        savedPlayerIds[i],
                        savedUsernames[i],
                        savedNames[i]
                );
            } else if (savedNames[i] != null
                    && !savedNames[i].isEmpty()) {

                row.nameField.setText(savedNames[i]);
            }

            rows.add(row);
            rowsContainer.add(row.panel);
        }

        refreshColorButtons();

        rowsContainer.revalidate();
        rowsContainer.repaint();
        setupPanel.repaint();
    }

    private String pickAvailableColor(
            String preferred,
            String fallback,
            Set<String> assigned,
            List<String> allColors
    ) {
        if (preferred != null && !assigned.contains(preferred)) {
            return preferred;
        }

        if (fallback != null && !assigned.contains(fallback)) {
            return fallback;
        }

        for (String c : allColors) {
            if (!assigned.contains(c)) {
                return c;
            }
        }

        return allColors.get(0);
    }

    private String getOppositeColor(String colorName) {
        return switch (colorName) {
            case "RED" -> "YELLOW";
            case "YELLOW" -> "RED";
            case "GREEN" -> "BLUE";
            case "BLUE" -> "GREEN";
            default -> throw new IllegalArgumentException("Unknown color: " + colorName);
        };
    }

    private void handleColorPicked(
            PlayerRow picker,
            String colorName
    ) {
        if (slotAuthPanel != null && slotAuthPanel.isVisible()) {
            return;
        }

        String previousColor = picker.selectedColor;

        if (colorName.equals(previousColor)) {
            return;
        }

        errorMessage = "";

        if (playerCount == 2) {
            PlayerRow other = rows.get(1 - picker.index);

            picker.selectedColor = colorName;
            other.selectedColor = getOppositeColor(colorName);
        } else {
            for (PlayerRow other : rows) {
                if (other != picker
                        && colorName.equals(other.selectedColor)) {

                    other.selectedColor = previousColor;
                    break;
                }
            }

            picker.selectedColor = colorName;
        }

        for (PlayerRow row : rows) {
            savedColors[row.index] = row.selectedColor;
        }

        refreshColorButtons();
        setupPanel.repaint();
    }

    private void refreshColorButtons() {
        for (PlayerRow row : rows) {
            for (Map.Entry<String, ColorSwatchButton> entry
                    : row.colorButtons.entrySet()) {

                String colorName = entry.getKey();
                ColorSwatchButton button = entry.getValue();

                button.setEnabled(true);

                button.setSelected(
                        colorName.equals(row.selectedColor)
                );

                button.repaint();
            }
        }
    }

    private void handleStartClicked() {
        if (slotAuthPanel != null && slotAuthPanel.isVisible()) {
            return;
        }

        List<PlayerSetupData> players = new ArrayList<>();

        Set<String> usedColors = new HashSet<>();
        Set<Integer> usedPlayerIds = new HashSet<>();

        for (PlayerRow row : rows) {
            if (!usedColors.add(row.selectedColor)) {
                showError("duplicate color!");
                return;
            }

            if (row.playerId != null
                    && !usedPlayerIds.add(row.playerId)) {

                showError("duplicate player account!");
                return;
            }

            String name;

            if (row.playerId != null
                    && row.accountDisplayName != null
                    && !row.accountDisplayName.isBlank()) {

                name = row.accountDisplayName;

            } else {
                String typedName = row.nameField.getText();

                name = typedName.isEmpty()
                        ? "p" + (row.index + 1)
                        : typedName;
            }

            players.add(
                    new PlayerSetupData(
                            row.index + 1,
                            row.playerId,
                            row.accountUsername,
                            name,
                            row.selectedColor,
                            Theme.PLAYER_COLORS.get(row.selectedColor)
                    )
            );
        }

        errorMessage = "";

        frame.dispose();

        if (startListener != null) {
            startListener.onStartGame(players);
        }
    }

    /**
     * Row box: yellow pixel-rounded border with a darker
     * bottom edge for depth.
     */
    private static class PixelBoxPanel extends JPanel {

        private static final int U = 3;       // one "pixel" of corner rounding
        private static final int BORDER = 3;  // yellow border thickness

        private static final Color YELLOW = new Color(255, 196, 30);
        private static final Color YELLOW_DARK = new Color(190, 120, 0);
        private static final Color FILL = new Color(12, 34, 62);

        PixelBoxPanel() {
            super(null);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2d = (Graphics2D) g.create();

            g2d.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_OFF
            );

            int w = getWidth();
            int h = getHeight();

            // dark bottom layer = depth
            fillPixelRounded(g2d, 0, 0, w, h, U, YELLOW_DARK);

            // yellow border
            fillPixelRounded(g2d, 0, 0, w, h - U, U, YELLOW);

            // dark fill inside
            fillPixelRounded(
                    g2d,
                    BORDER, BORDER,
                    w - 2 * BORDER, h - U - 2 * BORDER,
                    2, FILL
            );

            g2d.dispose();
        }

        private static void fillPixelRounded(
                Graphics2D g2d, int x, int y, int w, int h, int u, Color c
        ) {
            g2d.setColor(c);
            g2d.fillRect(x + 2 * u, y, w - 4 * u, h);
            g2d.fillRect(x + u, y + u, w - 2 * u, h - 2 * u);
            g2d.fillRect(x, y + 2 * u, w, h - 4 * u);
        }
    }

    private class PlayerRow {

        private static final int SLOT_LABEL_X = 24;
        private static final int SLOT_LABEL_W = 95;

        private static final int NAME_FIELD_X = 125;
        private static final int NAME_FIELD_W = 360;

        private static final int AUTH_BUTTON_X = 500;
        private static final int AUTH_BUTTON_W = 145;

        private static final int COLORS_START_X = 665;
        private static final int COLOR_GAP = 20;

        final int index;
        final JPanel panel;
        final PixelTextField nameField;
        final HandButton authButton;

        final Map<String, ColorSwatchButton> colorButtons =
                new LinkedHashMap<>();

        String selectedColor;
        Integer playerId;
        String accountUsername;
        String accountDisplayName;

        PlayerRow(
                int index,
                String initialColor,
                int y,
                int width,
                int height
        ) {
            this.index = index;
            this.selectedColor = initialColor;

            panel = new PixelBoxPanel();

            panel.setBounds(0, y, width, height);

            addSlotLabel(height);

            int fieldH = Math.min(64, height - 24);

            nameField = new PixelTextField(MAX_NAME_LENGTH);

            nameField.setBounds(
                    NAME_FIELD_X,
                    (height - fieldH) / 2,
                    NAME_FIELD_W,
                    fieldH
            );

            panel.add(nameField);

            int buttonH = Math.min(54, height - 24);

            authButton = new HandButton(
                    "sign in",
                    AUTH_BUTTON_X,
                    (height - buttonH) / 2,
                    AUTH_BUTTON_W,
                    buttonH,
                    1,
                    new Color(65, 95, 135),
                    new Color(220, 235, 255),
                    new Color(20, 28, 44)
            );

            authButton.addActionListener(
                    e -> handleAuthButton(this)
            );

            panel.add(authButton);

            refreshAuthButton();

            addColorButtons(initialColor, height);
        }

        void setAuthenticatedPlayer(
                Integer id,
                String username,
                String displayName
        ) {
            this.playerId = id;
            this.accountUsername = username;
            this.accountDisplayName = displayName;

            nameField.setText(displayName);
            nameField.setEditable(false);

            refreshAuthButton();
        }

        void clearAuthenticatedPlayer() {
            playerId = null;
            accountUsername = null;
            accountDisplayName = null;

            nameField.setText("");
            nameField.setEditable(true);

            refreshAuthButton();
        }

        private void refreshAuthButton() {
            boolean isHost = index == 0 && hostLoggedIn;

            if (isHost) {
                authButton.setLabel("host");
                authButton.setEnabled(false);
                nameField.setEditable(false);

            } else if (playerId != null) {
                authButton.setLabel("sign out");
                authButton.setEnabled(true);

            } else {
                authButton.setLabel("sign in");
                authButton.setEnabled(true);
            }
        }

        private void addSlotLabel(int height) {
            String text = "p" + (index + 1);

            JLabel label = new JLabel() {

                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2d = (Graphics2D) g.create();

                    PixelFont.getInstance().draw(
                            g2d,
                            text,
                            4,
                            getHeight() / 2,
                            40,
                            new Color(220, 235, 255)
                    );

                    g2d.dispose();
                }
            };

            label.setBounds(
                    SLOT_LABEL_X,
                    8,
                    SLOT_LABEL_W,
                    height - 16
            );

            panel.add(label);
        }

        private void addColorButtons(
                String initialColor,
                int height
        ) {
            int size = Math.min(54, height - 28);
            int x = COLORS_START_X;

            for (Map.Entry<String, Color> entry
                    : Theme.PLAYER_COLORS.entrySet()) {

                String colorName = entry.getKey();

                ColorSwatchButton button =
                        new ColorSwatchButton(
                                colorName,
                                entry.getValue(),
                                x,
                                (height - size) / 2,
                                size
                        );

                button.setSelected(
                        colorName.equals(initialColor)
                );

                button.addActionListener(
                        e -> handleColorPicked(this, colorName)
                );

                colorButtons.put(colorName, button);
                panel.add(button);

                x += size + COLOR_GAP;
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(
                () -> new GameSetupView(null, null).displayWindow()
        );
    }
}
