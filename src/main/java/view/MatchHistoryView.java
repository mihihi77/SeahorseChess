package view;

import controller.SessionManager;
import dao.GameDAO;
import dao.MoveDAO;
import model.GameRecord;
import model.MatchResult;
import model.Move;
import model.Player;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/**
 * Match history with two tables:
 * top - the games (everyone's games for a guest, only the logged-in player's
 * games otherwise)
 * bottom - the GAME_MOVE rows of the game selected in the top table
 * Opened from the HISTORY button of the MenuView.
 */
public class MatchHistoryView {

    private static final String[] GAME_COLUMNS = { "Game", "Time", "Result" };
    private static final String[] MOVE_COLUMNS = { "#", "Player", "Dice", "Piece", "From", "To", "Capture", "Time" };

    private Player targetUser;

    public MatchHistoryView(Player loggedInUser) {
        this.targetUser = loggedInUser;
    }

    /** One line of the top table. */
    static final class GameRow {
        final int gameId;
        String time = "";
        String summary = "";
        final List<MatchResult> results = new ArrayList<>();

        GameRow(int gameId) {
            this.gameId = gameId;
        }
    }

    private GameDAO gameDAO = new GameDAO();
    private MoveDAO moveDAO = new MoveDAO();

    private JFrame frame;
    private JPanel content;
    private DefaultTableModel gameModel;
    private JTable gameTable;
    private DefaultTableModel moveModel;
    private JTable moveTable;
    private JLabel gamesInfo;
    private JLabel movesInfo;

    private List<GameRow> rows = new ArrayList<>();
    private final Map<Integer, String> playerNames = new HashMap<>();
    private int loadedGameId = -1;

    public MatchHistoryView() {
        this(new GameDAO(), new MoveDAO());
    }

    public MatchHistoryView(GameDAO gameDAO, MoveDAO moveDAO) {
        this.gameDAO = gameDAO;
        this.moveDAO = moveDAO;
    }

    public void displayWindow() {
        frame = UiKit.childFrame("LUDO Chess - Match History", 1100, 800);
        frame.setContentPane(buildContent());
        frame.setVisible(true);
        reloadGames();
    }

    JPanel buildContent() {
        content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(UiKit.NAVY);
        content.setBorder(new EmptyBorder(16, 26, 20, 26));
        content.add(new PixelTitle("HISTORY", 56, Color.WHITE), BorderLayout.NORTH);

        // ---- top: games
        gameModel = UiKit.readOnlyModel(GAME_COLUMNS);
        gameTable = new JTable(gameModel);
        UiKit.styleTable(gameTable);
        UiKit.center(gameTable, 0);
        gameTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        gameTable.getColumnModel().getColumn(1).setPreferredWidth(170);
        gameTable.getColumnModel().getColumn(2).setPreferredWidth(620);
        gameTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        gameTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting())
                onGameSelected();
        });

        gamesInfo = UiKit.label(" ", 16, UiKit.TEXT);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(gamesInfo, BorderLayout.NORTH);
        top.add(UiKit.scroll(gameTable), BorderLayout.CENTER);

        // ---- bottom: moves
        moveModel = UiKit.readOnlyModel(MOVE_COLUMNS);
        moveTable = new JTable(moveModel);
        UiKit.styleTable(moveTable);
        for (int c : new int[] { 0, 2, 3 })
            UiKit.center(moveTable, c);
        moveTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        moveTable.getColumnModel().getColumn(1).setPreferredWidth(170);
        moveTable.getColumnModel().getColumn(7).setPreferredWidth(150);

        movesInfo = UiKit.label("Select a game in the top table to see its moves.", 16, UiKit.MUTED);
        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);
        bottom.add(movesInfo, BorderLayout.NORTH);
        bottom.add(UiKit.scroll(moveTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom);
        split.setResizeWeight(0.45);
        split.setDividerSize(10);
        split.setBorder(null);
        split.setOpaque(false);
        split.setBackground(UiKit.NAVY);
        content.add(split, BorderLayout.CENTER);

        // ---- footer
        PixelRoundButton close = new PixelRoundButton("Close", 0, 0, 150, 52,
                new Color(150, 20, 38), new Color(252, 129, 129, 200), new Color(110, 12, 28), 36);
        close.setPreferredSize(new Dimension(150, 52));
        close.addActionListener(e -> {
            if (frame != null)
                frame.dispose();
        });
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setOpaque(false);
        footer.add(close);
        content.add(footer, BorderLayout.SOUTH);
        return content;
    }

    // ---------------------------------------------------------------- games

    private void reloadGames() {
        final Player user = (targetUser != null)
                ? targetUser
                : SessionManager.getCurrentUser();
                
        gamesInfo.setForeground(UiKit.TEXT);
        gamesInfo.setText(user == null ? "All games (not logged in)" : "History of " + user.getName());

        new SwingWorker<List<?>, Void>() {
            @Override
            protected List<?> doInBackground() throws Exception {
                return loadGames(user);
            }

            @Override
            protected void done() {
                try {
                    showGames(buildGames(get(), playerNames));
                } catch (Exception ex) {
                    gamesInfo.setForeground(UiKit.BAD);
                    gamesInfo.setText("Could not load the history: " + ex.getMessage());
                }
            }
        }.execute();
    }

    /**
     * Q&A 02 - The history view reads completed-match results directly from GameDAO.
     * With a signed-in player, keep the games they played in and include all
     * participant rows from those games so the screen can show the full results.
     */
    private List<?> loadGames(Player user) throws Exception {
        List<?> all = gameDAO.getMatchHistory();
        if (user == null || all == null) {
            return all;
        }

        java.util.Set<Integer> myGames = new java.util.HashSet<>();
        boolean hasPlayerRows = false;
        for (Object o : all) {
            if (o instanceof MatchResult) {
                hasPlayerRows = true;
                MatchResult r = (MatchResult) o;
                if (r.getPlayerId() == user.getPlayerId())
                    myGames.add(r.getGameId());
            }
        }
        if (!hasPlayerRows) {
            return all; // rows are not per player, nothing to filter on
        }

        List<Object> mine = new ArrayList<>();
        for (Object o : all) {
            if (o instanceof MatchResult && myGames.contains(((MatchResult) o).getGameId()))
                mine.add(o);
        }
        return mine;
    }

    /** Q&A 02 - Send the selected game ID directly to MoveDAO to fetch its move log. */
    private List<?> loadMoves(int gameId) throws Exception {
        return moveDAO.getMovesByGame(gameId);
    }

    void showGames(List<GameRow> newRows) {
        rows = newRows;
        gameModel.setRowCount(0);
        for (GameRow r : rows)
            gameModel.addRow(new Object[] { r.gameId, r.time, r.summary });
        moveModel.setRowCount(0);
        loadedGameId = -1;
        movesInfo.setForeground(UiKit.MUTED);
        movesInfo.setText(rows.isEmpty() ? "No games yet." : "Select a game in the top table to see its moves.");
        if (!rows.isEmpty())
            gameTable.setRowSelectionInterval(0, 0);
    }

    /**
     * Groups the DAO rows by game. A row can be a MatchResult (one player's result
     * in one game)
     * or a GameRecord (one game); anything else is ignored. Newest games first.
     */
    static List<GameRow> buildGames(List<?> daoRows, Map<Integer, String> namesOut) {
        Map<Integer, GameRow> byGame = new LinkedHashMap<>();
        if (daoRows != null) {
            for (Object o : daoRows) {
                if (o instanceof MatchResult) {
                    MatchResult r = (MatchResult) o;
                    GameRow g = byGame.computeIfAbsent(r.getGameId(), GameRow::new);
                    g.results.add(r);
                    if (g.time.isEmpty())
                        g.time = formatTime(r.getFinishedAt());
                    namesOut.put(r.getPlayerId(), nameOf(r));
                } else if (o instanceof GameRecord) {
                    GameRecord r = (GameRecord) o;
                    GameRow g = byGame.computeIfAbsent(r.getGameId(), GameRow::new);
                    g.time = formatTime(r.getFinishedAt() != null ? r.getFinishedAt() : r.getStartedAt());
                    g.summary = statusText(r.getStatus());
                }
            }
        }

        for (GameRow g : byGame.values()) {
            if (g.results.isEmpty())
                continue;
            g.results.sort(Comparator.comparingInt(r -> r.getFinalRank() <= 0 ? 99 : r.getFinalRank()));
            StringBuilder sb = new StringBuilder();
            for (MatchResult r : g.results) {
                if (sb.length() > 0)
                    sb.append("   ");
                sb.append(r.getFinalRank() > 0 ? "Rank " + r.getFinalRank() : "Abandoned")
                        .append(": ").append(nameOf(r)).append(" (").append(colorOf(r)).append(")");
            }
            g.summary = sb.toString();
        }

        List<GameRow> list = new ArrayList<>(byGame.values());
        list.sort(Comparator.comparingInt((GameRow g) -> g.gameId).reversed());
        return list;
    }

    private static String nameOf(MatchResult r) {
        String d = r.getDisplayName();
        return (d != null && !d.isEmpty()) ? d : String.valueOf(r.getUsername());
    }

    private static String colorOf(MatchResult r) {
        String c = r.getColorCode();
        return c == null ? "?" : c.toUpperCase();
    }

    private static String statusText(String status) {
        if (status == null)
            return "";
        switch (status.toUpperCase()) {
            case "FINISHED":
                return "Finished";
            case "ABANDONED":
                return "Abandoned";
            case "IN_PROGRESS":
                return "In progress";
            default:
                return status;
        }
    }

    // ---------------------------------------------------------------- moves

    private void onGameSelected() {
        int viewRow = gameTable.getSelectedRow();
        if (viewRow < 0 || viewRow >= rows.size())
            return;
        GameRow game = rows.get(viewRow);
        if (game.gameId == loadedGameId)
            return;
        loadedGameId = game.gameId;

        movesInfo.setForeground(UiKit.MUTED);
        movesInfo.setText("Loading the moves of game #" + game.gameId + "...");
        moveModel.setRowCount(0);

        // Q&A 06 - Run JDBC work in doInBackground(). done() updates the Swing table
        // on the Event Dispatch Thread and discards results if another game is selected.
        new SwingWorker<List<?>, Void>() {
            @Override
            protected List<?> doInBackground() throws Exception {
                return loadMoves(game.gameId);
            }

            @Override
            protected void done() {
                if (loadedGameId != game.gameId)
                    return; // the user already picked another game
                try {
                    List<Object[]> lines = buildMoveRows(get(), playerNames);
                    moveModel.setRowCount(0);
                    for (Object[] l : lines)
                        moveModel.addRow(l);
                    movesInfo.setForeground(UiKit.TEXT);
                    movesInfo.setText("Moves of game #" + game.gameId + " (" + lines.size() + " moves)");
                } catch (Exception ex) {
                    movesInfo.setForeground(UiKit.BAD);
                    movesInfo.setText("Could not load the moves: " + ex.getMessage());
                }
            }
        }.execute();
    }

    /** Row = {#, player, dice, piece, from, to, capture, time}. */
    static List<Object[]> buildMoveRows(List<?> moves, Map<Integer, String> names) {
        List<Object[]> out = new ArrayList<>();
        if (moves == null)
            return out;
        for (Object o : moves) {
            if (!(o instanceof Move))
                continue;
            Move m = (Move) o;
            String who = names.getOrDefault(m.getPlayerId(), "Player " + m.getPlayerId());
            out.add(new Object[] {
                    m.getMoveNumber(), who, m.getDiceValue(), m.getPieceNumber(),
                    squareText(m.getFromPosition()), squareText(m.getToPosition()),
                    m.isCapturedOpponent() ? "Yes" : "", formatTime(m.getCreatedAt())
            });
        }
        out.sort(Comparator.comparingInt(r -> (Integer) r[0]));
        return out;
    }

    /**
     * -1 = base, 100..105 = home column, otherwise a square of the 40-square track.
     */
    static String squareText(int position) {
        if (position < 0)
            return "Base";
        if (position >= 100)
            return "Home " + (position - 99);
        return "Square " + position;
    }

    static String formatTime(Timestamp t) {
        return t == null ? "" : new SimpleDateFormat("dd/MM/yyyy HH:mm").format(t);
    }

    static String formatTime(LocalDateTime t) {
        return t == null ? "" : t.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MatchHistoryView().displayWindow());
    }
}
