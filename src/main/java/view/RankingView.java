package view;

import dao.PlayerDAO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

/** Leaderboard: rank, player, wins, games played and win rate. Opened from the RANKING button. */
public class RankingView {

    private static final int TITLE_Y = 36;
    private static final int TABLE_X = 110;
    private static final int TABLE_Y = 150;
    private static final int TABLE_W = Theme.WIN_W - 2 * TABLE_X;
    private static final int TABLE_H = 560;
    private static final int STATUS_Y = 722;
    private static final int NAV_BUTTON_Y = 765;
    private static final int NAV_BUTTON_W = 280;
    private static final int NAV_BUTTON_H = 64;

    private static final String[] COLUMNS = {"rank", "player", "wins", "games", "win rate"};
    private static final Color INFO_COLOR = new Color(210, 235, 255);

    private final MenuView parentMenu;

    private JFrame frame;
    private JPanel panel;
    private DefaultTableModel model;

    private String status = "loading...";
    private boolean statusIsError = false;

    public RankingView(MenuView parentMenu) {
        this.parentMenu = parentMenu;
    }

    public void displayWindow() {
        frame = Theme.createFrame("LUDO Chess - Ranking");
        panel = createPanel();

        addTable();
        addBackButton();

        Theme.showFrame(frame, panel);
        loadRanking();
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

                font.drawCenteredText(g2d, "ranking", getWidth() / 2, TITLE_Y, 3, -28, 36, Color.WHITE);

                if (!status.isEmpty()) {
                    font.drawCenteredText(g2d, status, getWidth() / 2, STATUS_Y, 1, -14, 14,
                            statusIsError ? Theme.ERROR : INFO_COLOR);
                }
                g2d.dispose();
            }
        };
        p.setPreferredSize(new Dimension(Theme.WIN_W, Theme.WIN_H));
        return p;
    }

    private void addTable() {
        model = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        JScrollPane scroll = PixelTableStyle.apply(table, true, 1);
        PixelTableStyle.setColumnWidths(table, 120, 440, 150, 170, 180);
        scroll.setBounds(TABLE_X, TABLE_Y, TABLE_W, TABLE_H);
        panel.add(scroll);
    }

    private void addBackButton() {
        PixelButton back = new PixelButton("back",
                (Theme.WIN_W - NAV_BUTTON_W) / 2, NAV_BUTTON_Y, NAV_BUTTON_W, NAV_BUTTON_H);
        back.addActionListener(e -> goBack());
        panel.add(back);
    }

    private void goBack() {
        frame.dispose();
        if (parentMenu != null) {
            parentMenu.displayWindow();
        }
    }

    // ---------------------------------------------------------------- data

    private void loadRanking() {
        new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() throws Exception {
                return fetchRanking();
            }

            @Override
            protected void done() {
                try {
                    fillTable(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    System.err.println("Cannot load ranking: " + ex.getCause());
                    status = "cannot load ranking!";
                    statusIsError = true;
                    panel.repaint();
                }
            }
        }.execute();
    }

    private void fillTable(List<Object[]> data) {
        List<Entry> entries = new ArrayList<>();
        if (data != null) {
            for (Object[] row : data) {
                entries.add(new Entry(String.valueOf(row[0]), toInt(row[1]), toInt(row[2])));
            }
        }

        // most wins first, then best win rate, then most games, then name
        entries.sort(Comparator.comparingInt((Entry e) -> e.wins).reversed()
                .thenComparing(Comparator.comparingDouble((Entry e) -> e.rate).reversed())
                .thenComparing(Comparator.comparingInt((Entry e) -> e.games).reversed())
                .thenComparing(e -> e.name));

        model.setRowCount(0);
        int rank = 1;
        for (Entry e : entries) {
            model.addRow(new Object[]{
                    rank++, e.name, e.wins, e.games, String.format(Locale.ROOT, "%.1f", e.rate)
            });
        }

        status = entries.isEmpty() ? "no games played yet!" : "";
        statusIsError = false;
        panel.repaint();
    }

    private static int toInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static final class Entry {
        final String name;
        final int wins;
        final int games;
        final double rate;

        Entry(String name, int wins, int games) {
            this.name = name;
            this.wins = wins;
            this.games = games;
            this.rate = games > 0 ? wins * 100.0 / games : 0.0;
        }
    }

    // ---------------------------------------------------------------- database
    // The only place that talks to the DAO. If your method differs, change it here.

    /** @return one row per player: {name, wins, totalGames}. Sorting is done by this view. */
    private List<Object[]> fetchRanking() throws Exception {
        return new PlayerDAO().getRanking();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new RankingView(null).displayWindow());
    }
}