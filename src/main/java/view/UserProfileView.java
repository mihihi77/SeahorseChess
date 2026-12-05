package view;

import controller.SessionManager;
import dao.GameDAO;
import model.LeaderboardEntry;
import model.Player;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.sql.SQLException;

public class UserProfileView extends JFrame {

    private final Player loggedInUser;
    private final GameDAO gameDAO = new GameDAO();
    private final JLabel username = new JLabel("-");
    private final JLabel matches = new JLabel("-");
    private final JLabel wins = new JLabel("-");
    private final JLabel losses = new JLabel("-");
    private final JLabel winRate = new JLabel("-");
    private final JButton history = new JButton("View My Match History");

    public UserProfileView() {
        this(SessionManager.getCurrentUser());
    }

    public UserProfileView(Player loggedInUser) {
        super("User Profile");
        this.loggedInUser = loggedInUser;
        buildUI();
        loadStats();
    }

    private void buildUI() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(450, 300);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JPanel info = new JPanel(new GridLayout(5, 2, 8, 8));
        info.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        info.add(new JLabel("Username"));
        info.add(username);
        info.add(new JLabel("Matches Played"));
        info.add(matches);
        info.add(new JLabel("Wins"));
        info.add(wins);
        info.add(new JLabel("Losses"));
        info.add(losses);
        info.add(new JLabel("Win Rate"));
        info.add(winRate);
        add(info, BorderLayout.CENTER);

        history.setEnabled(loggedInUser != null);
        history.addActionListener(e -> new MatchHistoryView(loggedInUser).displayWindow());
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        buttons.add(history);
        buttons.add(close);
        add(buttons, BorderLayout.SOUTH);
    }

    private void loadStats() {
        if (loggedInUser == null) {
            username.setText("Not signed in");
            return;
        }
        username.setText(loggedInUser.getUsername());
        try {
            LeaderboardEntry stats = gameDAO.getPlayerStats(loggedInUser.getPlayerId());
            if (stats == null) {
                history.setEnabled(false);
                JOptionPane.showMessageDialog(this, "Player not found.",
                        "User Profile", JOptionPane.WARNING_MESSAGE);
                return;
            }
            matches.setText(String.valueOf(stats.getMatchesPlayed()));
            wins.setText(String.valueOf(stats.getWins()));
            losses.setText(String.valueOf(stats.getMatchesPlayed() - stats.getWins()));
            winRate.setText(String.format("%.2f%%", stats.getWinRate()));
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Cannot load profile: " + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void displayWindow() {
        setVisible(true);
    }
}
