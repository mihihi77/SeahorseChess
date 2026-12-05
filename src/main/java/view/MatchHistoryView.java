package view;

import controller.SessionManager;
import dao.GameDAO;
import dao.MoveDAO;
import model.MatchResult;
import model.Move;
import model.Player;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MatchHistoryView extends JFrame {

    private final Player loggedInUser;
    private final GameDAO gameDAO = new GameDAO();
    private final MoveDAO moveDAO = new MoveDAO();

    private final DefaultTableModel matchModel = readOnlyModel(
            "Game ID", "Date/Time", "Players & Ranks", "Winner");
    private final DefaultTableModel moveModel = readOnlyModel(
            "Turn #", "Player", "Dice", "From", "To", "Capture");
    private final JTable matchTable = new JTable(matchModel);
    private final JTable moveTable = new JTable(moveModel);
    private final Map<Integer, List<MatchResult>> matches = new LinkedHashMap<>();

    public MatchHistoryView() {
        this(SessionManager.getCurrentUser());
    }

    public MatchHistoryView(Player loggedInUser) {
        super("Match History");
        this.loggedInUser = loggedInUser;
        buildUI();
        refreshMatches();
    }

    private void buildUI() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(950, 550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        matchTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        matchTable.setAutoCreateRowSorter(true);
        matchTable.getColumnModel().getColumn(2).setPreferredWidth(430);
        matchTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedMoves();
            }
        });

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(matchTable), new JScrollPane(moveTable));
        split.setResizeWeight(0.5);
        add(split, BorderLayout.CENTER);

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refreshMatches());
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        buttons.add(refresh);
        buttons.add(close);
        add(buttons, BorderLayout.SOUTH);

        String title = loggedInUser == null ? "All completed matches"
                : "Matches of " + loggedInUser.getUsername();
        add(new JLabel(title), BorderLayout.NORTH);
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void refreshMatches() {
        try {
            List<MatchResult> results = loggedInUser == null
                    ? gameDAO.getMatchHistory()
                    : gameDAO.getMatchHistoryByPlayer(loggedInUser.getPlayerId());

            matchTable.clearSelection();
            moveModel.setRowCount(0);
            matchModel.setRowCount(0);
            matches.clear();

            for (MatchResult result : results) {
                matches.computeIfAbsent(result.getGameId(),
                        id -> new ArrayList<>()).add(result);
            }

            for (List<MatchResult> participants : matches.values()) {
                addMatchRow(participants);
            }
        } catch (SQLException e) {
            showDatabaseError(e);
        }
    }

    private void addMatchRow(List<MatchResult> participants) {
        MatchResult first = participants.get(0);
        StringBuilder ranks = new StringBuilder();
        String winner = "-";
        for (MatchResult result : participants) {
            if (ranks.length() > 0) ranks.append(", ");
            ranks.append(result.getDisplayName()).append(" (#")
                    .append(result.getFinalRank()).append(")");
            if (result.getFinalRank() == 1) {
                winner = result.getDisplayName();
            }
        }
        Timestamp finishedAt = first.getFinishedAt();
        String time = finishedAt == null ? "-"
                : finishedAt.toLocalDateTime().format(
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        matchModel.addRow(new Object[]{first.getGameId(), time, ranks.toString(), winner});
    }

    private void loadSelectedMoves() {
        moveModel.setRowCount(0);
        int selectedRow = matchTable.getSelectedRow();
        if (selectedRow < 0) return;
        int modelRow = matchTable.convertRowIndexToModel(selectedRow);
        int gameId = (Integer) matchModel.getValueAt(modelRow, 0);

        try {
            List<Move> moves = moveDAO.getMovesByGame(gameId);
            Map<Integer, String> names = new LinkedHashMap<>();
            for (MatchResult result : matches.get(gameId)) {
                names.put(result.getPlayerId(), result.getDisplayName());
            }
            for (Move move : moves) {
                String name = names.getOrDefault(move.getPlayerId(),
                        "Player #" + move.getPlayerId());
                moveModel.addRow(new Object[]{move.getMoveNumber(), name,
                        move.getDiceValue(), move.getFromPosition(), move.getToPosition(),
                        move.isCapturedOpponent() ? "Yes" : "No"});
            }
        } catch (SQLException e) {
            showDatabaseError(e);
        }
    }

    private void showDatabaseError(SQLException e) {
        JOptionPane.showMessageDialog(this, "Cannot load match data: " + e.getMessage(),
                "Database error", JOptionPane.ERROR_MESSAGE);
    }

    public void displayWindow() {
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MatchHistoryView().displayWindow());
    }
}
