package database;

import controller.PasswordUtil;
import controller.SessionManager;
import dao.PlayerDAO;
import model.Player;
import view.MatchHistoryView;
import view.UserProfileView;

import javax.swing.*;
import java.sql.SQLException;

public class PlaceholderViewTest {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                String username = JOptionPane.showInputDialog(null, "Username (Cancel for guest history)");
                if (username == null) {
                    SessionManager.logout();
                    new MatchHistoryView().displayWindow();
                    return;
                }
                JPasswordField password = new JPasswordField();
                int option = JOptionPane.showConfirmDialog(null, password, "Password",
                        JOptionPane.OK_CANCEL_OPTION);
                if (option != JOptionPane.OK_OPTION) return;
                char[] chars = password.getPassword();
                Player player;
                try {
                    player = new PlayerDAO().authenticate(username,
                            PasswordUtil.hash(new String(chars)));
                } finally {
                    java.util.Arrays.fill(chars, '\0');
                }
                if (player == null) {
                    JOptionPane.showMessageDialog(null, "Invalid credentials.");
                    return;
                }
                SessionManager.login(player);
                new UserProfileView().displayWindow();
            } catch (SQLException | IllegalArgumentException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
