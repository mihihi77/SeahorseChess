package view;

import dao.GameDAO;
import dao.MoveDAO;
import model.Player;
import util.SessionManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Match history. Top table: the matches (all of them for a guest, only the logged-in
 * player's otherwise). Click a row and the bottom table shows every move of that match.
 */
public class MatchHistoryView {

    private static final int TITLE_Y = 14;
    private static final int TABLE_X = 110;
    private static final int TABLE_W = Theme.WIN_W - 2 * TABLE_X;

    private static final int MATCHES_LABEL_Y = 100;
    private static final int MATCHES_TABLE_Y = 136;
    private static final int MATCHES_TABLE_H = 270;

    private static final int MOVES_LABEL_Y = 414;
    private static final int MOVES_TABLE_Y = 450;
    private static final int MOVES_TABLE_H = 300;

    private static final int NAV_BUTTON_Y = 774;
    private static final int NAV_BUTTON_W = 280;
    private static final int NAV_BUTTON_H = 64;

    private static final String[] MATCH_COLUMNS = {"game", "date", "status", "players", "winner"};
    private static final String[] MOVE_COLUMNS = {"move", "player", "dice", "piece", "from", "to", "capture"};

    private static final Color LABEL_COLOR = new Color(210, 235, 255);

    private final MenuView parentMenu;

    private JFrame frame;
    private JPanel panel;
    private DefaultTableModel matchModel;
    private DefaultTableModel moveModel;
    private JTable matchTable;

    private String matchesLabel = "loading...";
    private boolean matchesLabelIsError = false;
    private String movesLabel = "select a match";
    private boolean movesLabelIsError = false;

    private int moveRequestId = 0;     // lets a slow answer for an old click be ignored

    public MatchHistoryView(MenuView parentMenu) {
        this.parentMenu = parentMenu;
    }

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - History");
        panel = createPanel();

        addMatchesTable();
        addMovesTable();
        addBackButton();

        Theme.showFrame(frame, panel);
        loadMatches();
    }

    private JPanel createPanel() {
        JPanel p = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g.create();
                PixelFont font = PixelFont.getInstance();

                g2d.setColor(Theme.BACKGROUND);
                g2d.fillRect(0, 0, getWidth(), getHeight());

                font.drawCenteredText(g2d, "history", getWidth() / 2, TITLE_Y, 3, -28, 36, Color.WHITE);
                font.drawText(g2d, matchesLabel, TABLE_X, MATCHES_LABEL_Y, 1, -14, 14,
                        matchesLabelIsError ? Theme.ERROR : LABEL_COLOR);
                font.drawText(g2d, movesLabel, TABLE_X, MOVES_LABEL_Y, 1, -14, 14,
                        movesLabelIsError ? Theme.ERROR : LABEL_COLOR);
                g2d.dispose();
            }
        };
        p.setPreferredSize(new Dimension(Theme.WIN_W, Theme.WIN_H));
        return p;
    }

    private void addMatchesTable() {
        matchModel = readOnlyModel(MATCH_COLUMNS);
        matchTable = new JTable(matchModel);
        JScrollPane scroll = PixelTableStyle.apply(matchTable, false, 3);
        PixelTableStyle.setColumnWidths(matchTable, 100, 220, 200, 340, 200);
        scroll.setBounds(TABLE_X, MATCHES_TABLE_Y, TABLE_W, MATCHES_TABLE_H);
        panel.add(scroll);

        matchTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onMatchSelected();
        });
    }

    private void addMovesTable() {
        moveModel = readOnlyModel(MOVE_COLUMNS);
        JTable moveTable = new JTable(moveModel);
        JScrollPane scroll = PixelTableStyle.apply(moveTable, false, 1);
        PixelTableStyle.setColumnWidths(moveTable, 110, 300, 140, 140, 130, 130, 110);
        scroll.setBounds(TABLE_X, MOVES_TABLE_Y, TABLE_W, MOVES_TABLE_H);
        panel.add(scroll);
    }

    private void addBackButton() {
        PixelButton back = new PixelButton("back",
                (Theme.WIN_W - NAV_BUTTON_W) / 2, NAV_BUTTON_Y, NAV_BUTTON_W, NAV_BUTTON_H);
        back.addActionListener(e -> goBack());
        panel.add(back);
    }

    private static DefaultTableModel readOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void goBack() {
        frame.dispose();
        if (parentMenu != null) {
            parentMenu.displayWindow();
        }
    }

    // ---------------------------------------------------------------- matches

    private void loadMatches() {
        boolean mine = SessionManager.getCurrentUser() != null;

        new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() throws Exception {
                return fetchMatches();
            }

            @Override
            protected void done() {
                try {
                    List<Object[]> rows = get();
                    matchModel.setRowCount(0);
                    if (rows != null) {
                        for (Object[] row : rows) matchModel.addRow(row);
                    }

                    if (matchModel.getRowCount() == 0) {
                        matchesLabel = "no matches yet!";
                    } else {
                        matchesLabel = mine ? "your matches" : "all matches";
                    }
                    matchesLabelIsError = false;
                    panel.repaint();

                    if (matchModel.getRowCount() > 0) {
                        matchTable.setRowSelectionInterval(0, 0);   // shows the moves of the first match
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    System.err.println("Cannot load matches: " + ex.getCause());
                    matchesLabel = "cannot load matches!";
                    matchesLabelIsError = true;
                    panel.repaint();
                }
            }
        }.execute();
    }

    // ---------------------------------------------------------------- moves

    private void onMatchSelected() {
        int row = matchTable.getSelectedRow();
        if (row < 0) return;

        int gameId = toInt(matchModel.getValueAt(row, 0));
        int requestId = ++moveRequestId;

        moveModel.setRowCount(0);
        movesLabel = "loading moves...";
        movesLabelIsError = false;
        panel.repaint();

        new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() throws Exception {
                return fetchMoves(gameId);
            }

            @Override
            protected void done() {
                if (requestId != moveRequestId) return;        // the player clicked another match meanwhile
                try {
                    List<Object[]> rows = get();
                    moveModel.setRowCount(0);
                    if (rows != null) {
                        for (Object[] r : rows) moveModel.addRow(r);
                    }
                    movesLabel = (moveModel.getRowCount() == 0)
                            ? "no moves in game " + gameId
                            : "moves of game " + gameId;
                    movesLabelIsError = false;
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    System.err.println("Cannot load moves: " + ex.getCause());
                    movesLabel = "cannot load moves!";
                    movesLabelIsError = true;
                }
                panel.repaint();
            }
        }.execute();
    }

    private static int toInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    // ---------------------------------------------------------------- database
    // The only places that talk to the DAOs. If your methods differ, change them here.

    /**
     * Guest -> every match, logged in -> only that player's matches.
     * Each row: {gameId, date, status, players, winner}  (gameId must be first).
     */
    private List<Object[]> fetchMatches() throws Exception {
        Player user = SessionManager.getCurrentUser();
        GameDAO gameDAO = new GameDAO();
        return (user == null)
                ? gameDAO.getMatchHistory()
                : gameDAO.getMatchHistoryByPlayer(user.getPlayerId());
    }

    /** Each row: {moveNumber, playerName, dice, pieceNumber, fromPos, toPos, captured} from GAME_MOVE. */
    private List<Object[]> fetchMoves(int gameId) throws Exception {
        return new MoveDAO().getMovesByGame(gameId);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MatchHistoryView(null).displayWindow());
    }
}