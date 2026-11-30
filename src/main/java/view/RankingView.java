package view;

import dao.GameDAO;
import model.MatchResult;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * Leaderboard: rank, player, wins, games played and win rate.
 * Opened from the RANKING button of the MenuView.
 *
 * The numbers are worked out from gameDAO.getMatchHistory(): every row is one player's result
 * in one finished game (final rank 1 = a win; rows without a final rank are unfinished games).
 */
public class RankingView {

    private static final String[] COLUMNS = {"Hạng", "Tên người chơi", "Số trận thắng", "Tổng số trận", "Tỷ lệ thắng"};

    private final GameDAO gameDAO;
    private JFrame frame;
    private JPanel content;
    private DefaultTableModel model;
    private JTable table;
    private JLabel status;

    public RankingView() {
        this(new GameDAO());
    }

    public RankingView(GameDAO gameDAO) {
        this.gameDAO = gameDAO;
    }

    public void displayWindow() {
        frame = UiKit.childFrame("LUDO Chess - Bảng xếp hạng", 960, 720);
        frame.setContentPane(buildContent());
        frame.setVisible(true);
        reload();
    }

    JPanel buildContent() {
        content = new JPanel(new BorderLayout(0, 14));
        content.setBackground(UiKit.NAVY);
        content.setBorder(new EmptyBorder(18, 28, 22, 28));

        content.add(new PixelTitle("RANKING", 56, Color.WHITE), BorderLayout.NORTH);

        model = UiKit.readOnlyModel(COLUMNS);
        table = new JTable(model);
        UiKit.styleTable(table);
        UiKit.center(table, 2);
        UiKit.center(table, 3);
        UiKit.center(table, 4);
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(300);
        table.getColumnModel().getColumn(0).setCellRenderer(new RankCellRenderer());
        content.add(UiKit.scroll(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        status = UiKit.label(" ", 15, UiKit.MUTED);
        bottom.add(status, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        buttons.setOpaque(false);
        PixelRoundButton refresh = new PixelRoundButton("Làm mới", 0, 0, 170, 52,
                new Color(22, 101, 52), new Color(134, 239, 172, 200), new Color(14, 70, 36), 36);
        PixelRoundButton close = new PixelRoundButton("Đóng", 0, 0, 150, 52,
                new Color(150, 20, 38), new Color(252, 129, 129, 200), new Color(110, 12, 28), 36);
        refresh.setPreferredSize(new Dimension(170, 52));
        close.setPreferredSize(new Dimension(150, 52));
        refresh.addActionListener(e -> reload());
        close.addActionListener(e -> {
            if (frame != null) frame.dispose();
        });
        buttons.add(refresh);
        buttons.add(close);
        bottom.add(buttons, BorderLayout.EAST);
        content.add(bottom, BorderLayout.SOUTH);
        return content;
    }

    // ---------------------------------------------------------------- data

    private void reload() {
        status.setForeground(UiKit.MUTED);
        status.setText("Đang tải...");
        new SwingWorker<List<?>, Void>() {
            @Override
            protected List<?> doInBackground() throws Exception {
                return loadResults();
            }

            @Override
            protected void done() {
                try {
                    List<Object[]> rows = buildRanking(get());
                    fill(rows);
                    status.setText(rows.isEmpty() ? "Chưa có trận đấu nào hoàn thành."
                            : rows.size() + " người chơi");
                } catch (Exception ex) {
                    status.setForeground(UiKit.BAD);
                    status.setText("Không tải được dữ liệu: " + ex.getMessage());
                }
            }
        }.execute();
    }

    /** The only DAO call of this screen. */
    private List<?> loadResults() throws Exception {
        return gameDAO.getMatchHistory();
    }

    void fill(List<Object[]> rows) {
        model.setRowCount(0);
        for (Object[] r : rows) model.addRow(r);
    }

    /**
     * Turns per-game results into leaderboard rows:
     * sorted by wins, then win rate, then games played, then name.
     * Row = {rank, name, wins, total, "66.7%"}.
     */
    static List<Object[]> buildRanking(List<?> results) {
        class Stat {
            String name;
            int wins;
            int total;
            double rate() {
                return total == 0 ? 0 : 100.0 * wins / total;
            }
        }
        Map<String, Stat> byPlayer = new LinkedHashMap<>();
        if (results != null) {
            for (Object o : results) {
                if (!(o instanceof MatchResult)) continue;
                MatchResult r = (MatchResult) o;
                if (r.getFinalRank() <= 0) continue;                    // unfinished / abandoned

                String key = r.getPlayerId() > 0 ? "id" + r.getPlayerId() : "u" + r.getUsername();
                Stat s = byPlayer.computeIfAbsent(key, k -> new Stat());
                String display = r.getDisplayName();
                s.name = (display != null && !display.isEmpty()) ? display : r.getUsername();
                s.total++;
                if (r.getFinalRank() == 1) s.wins++;
            }
        }

        List<Stat> sorted = new ArrayList<>(byPlayer.values());
        sorted.sort(Comparator.<Stat>comparingInt(s -> -s.wins)
                .thenComparingDouble(s -> -s.rate())
                .thenComparingInt(s -> -s.total)
                .thenComparing(s -> String.valueOf(s.name).toLowerCase()));

        List<Object[]> rows = new ArrayList<>();
        int rank = 1;
        for (Stat s : sorted) {
            rows.add(new Object[]{rank++, s.name, s.wins, s.total, String.format(Locale.US, "%.1f%%", s.rate())});
        }
        return rows;
    }

    /** Gold / silver / bronze numbers for the top three. */
    private static final class RankCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, false, row, col);
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(UiKit.bold(18));
            if (!selected) {
                setBackground(row % 2 == 0 ? UiKit.PANEL : UiKit.PANEL_ALT);
                setForeground(row == 0 ? UiKit.GOLD : row == 1 ? UiKit.SILVER : row == 2 ? UiKit.BRONZE : UiKit.TEXT);
            }
            return this;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new RankingView().displayWindow());
    }
}
