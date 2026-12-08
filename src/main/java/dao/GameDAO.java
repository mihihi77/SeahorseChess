
package dao;

import model.GameRecord;
import model.Player;
import model.MatchResult;
import model.LeaderboardEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class GameDAO {

    private final GamePlayerDAO gamePlayerDAO = new GamePlayerDAO();

    public List<GameRecord> getAllGames()
            throws SQLException {

        List<GameRecord> games = new ArrayList<>();

        String sql = "SELECT game_id, status, "
                + "started_at, finished_at "
                + "FROM GAME ORDER BY game_id";

        try (
                Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql);
                ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                GameRecord game = new GameRecord(
                        rs.getInt("game_id"),
                        rs.getString("status"),
                        rs.getTimestamp("started_at"),
                        rs.getTimestamp("finished_at"));

                games.add(game);
            }
        }

        return games;
    }

    // Q&A 11 - Use one connection and transaction for the GAME row and every
    // GAME_PLAYER row. Commit only after the whole match has been created.
    public int createGame(List<Player> players)
            throws SQLException {

        validatePlayers(players);

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                int gameId = insertGame(conn);

                for (Player player : players) {

                    gamePlayerDAO.addGamePlayer(
                            conn, gameId, player);
                }

                conn.commit();

                return gameId;

            } catch (SQLException | RuntimeException e) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }

                throw e;
            }
        }
    }

    private int insertGame(Connection conn)
            throws SQLException {

        String sql = "INSERT INTO GAME (status) VALUES (?)";

        try (PreparedStatement stmt = conn.prepareStatement(
                sql, new String[] { "GAME_ID" })) {

            stmt.setString(1, "IN_PROGRESS");

            stmt.executeUpdate();

            try (ResultSet rs = stmt.getGeneratedKeys()) {

                if (rs.next()) {
                    return rs.getInt(1);
                }

                throw new SQLException(
                        "Cannot get generated game ID.");
            }
        }
    }

    private void validatePlayers(List<Player> players) {

        if (players == null ||
                players.size() < 2 ||
                players.size() > 4) {

            throw new IllegalArgumentException(
                    "A game requires 2 to 4 players.");
        }

        for (int i = 0; i < players.size(); i++) {

            Player player = players.get(i);

            if (player == null ||
                    player.getPlayerId() <= 0 ||
                    player.getColor() == null) {

                throw new IllegalArgumentException(
                        "Invalid player information.");
            }

            if (player.getTurnOrder() != i + 1) {

                throw new IllegalArgumentException(
                        "Invalid turn order.");
            }
        }
    }

    // Q&A 11 - Use one transaction for the completed status and all final ranks.
    // Both writes share the same connection, so a rank update failure rolls back the status too.
    public void completeGame(int gameId, List<Player> players)
            throws SQLException {

        validateFinalRanks(players);

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                updateGameStatus(conn, gameId, "COMPLETED");

                if (countGamePlayers(conn, gameId) != players.size()) {

                    throw new SQLException(
                            "Incorrect number of players.");
                }

                for (Player player : players) {

                    gamePlayerDAO.updateFinalRank(
                            conn, gameId, player);
                }

                conn.commit();

            } catch (SQLException | RuntimeException e) {
                // Earlier move inserts used their own connections and are outside this rollback.

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }

                throw e;
            }
        }
    }

    private int countGamePlayers(Connection conn, int gameId)
            throws SQLException {

        String sql = "SELECT COUNT(*) FROM GAME_PLAYER "
                + "WHERE game_id = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, gameId);

            try (ResultSet rs = stmt.executeQuery()) {

                rs.next();

                return rs.getInt(1);
            }
        }
    }

    private void updateGameStatus(Connection conn, int gameId,
            String status)
            throws SQLException {

        String sql = "UPDATE GAME "
                + "SET status = ?, finished_at = SYSTIMESTAMP "
                + "WHERE game_id = ? AND status = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status);
            stmt.setInt(2, gameId);
            stmt.setString(3, "IN_PROGRESS");

            int rows = stmt.executeUpdate();

            if (rows != 1) {
                throw new SQLException(
                        "Game does not exist or is not in progress.");
            }
        }
    }

    private void validateFinalRanks(List<Player> players) {

        if (players == null ||
                players.size() < 2 ||
                players.size() > 4) {

            throw new IllegalArgumentException(
                    "A game requires 2 to 4 players.");
        }

        boolean[] usedRanks = new boolean[players.size() + 1];

        for (Player player : players) {

            if (player == null || player.getPlayerId() <= 0) {

                throw new IllegalArgumentException(
                        "Invalid player.");
            }

            int rank = player.getFinishingRank();

            if (rank < 1 || rank > players.size()) {

                throw new IllegalArgumentException(
                        "Invalid finishing rank.");
            }

            if (usedRanks[rank]) {

                throw new IllegalArgumentException(
                        "Duplicate finishing rank.");
            }

            usedRanks[rank] = true;
        }
    }

    public void abandonGame(int gameId) throws SQLException {

        try (Connection conn = DatabaseConnection.getConnection()) {

            updateGameStatus(conn, gameId, "ABANDONED");
        }
    }

    public List<MatchResult> getMatchHistory()
            throws SQLException {

        return readMatchHistory(null);
    }

    public List<MatchResult> getMatchHistoryByPlayer(int playerId)
            throws SQLException {

        return readMatchHistory(playerId);
    }

    // Q&A 02 - Join completed matches with participants and players. Map one
    // result per participant so the history view can group the rows by game ID.
    private List<MatchResult> readMatchHistory(Integer playerId)
            throws SQLException {

        List<MatchResult> results = new ArrayList<>();

        String sql = "SELECT g.game_id, p.player_id, "
                + "p.username, p.display_name, "
                + "gp.color_code, gp.final_rank, g.finished_at "
                + "FROM GAME g "
                + "JOIN GAME_PLAYER gp "
                + "ON g.game_id = gp.game_id "
                + "JOIN PLAYER p "
                + "ON gp.player_id = p.player_id "
                + "WHERE g.status = 'COMPLETED' ";

        if (playerId != null) {
            sql += "AND g.game_id IN (SELECT game_id FROM GAME_PLAYER "
                    + "WHERE player_id = ?) ";
        }

        sql += "ORDER BY g.finished_at DESC, "
                + "g.game_id DESC, gp.final_rank ASC";

        try (
                Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (playerId != null) {
                stmt.setInt(1, playerId);
            }

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    MatchResult result = new MatchResult(
                            rs.getInt("game_id"),
                            rs.getInt("player_id"),
                            rs.getString("username"),
                            rs.getString("display_name"),
                            rs.getString("color_code"),
                            rs.getInt("final_rank"),
                            rs.getTimestamp("finished_at"));

                    results.add(result);
                }
            }
        }

        return results;
    }

    public List<LeaderboardEntry> getLeaderboard()
            throws SQLException {

        List<LeaderboardEntry> entries = new ArrayList<>();

        String sql = "SELECT p.player_id, p.username, "
                + "SUM(CASE WHEN gp.final_rank = 1 "
                + "THEN 1 ELSE 0 END) AS wins, "
                + "COUNT(*) AS matches_played "
                + "FROM PLAYER p "
                + "JOIN GAME_PLAYER gp "
                + "ON p.player_id = gp.player_id "
                + "JOIN GAME g ON gp.game_id = g.game_id "
                + "WHERE g.status = 'COMPLETED' "
                + "AND p.password_hash IS NOT NULL "
                + "GROUP BY p.player_id, p.username "
                + "ORDER BY wins DESC, "
                + "SUM(CASE WHEN gp.final_rank = 1 "
                + "THEN 1 ELSE 0 END) / COUNT(*) DESC, "
                + "p.player_id ASC";

        try (
                Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql);
                ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                LeaderboardEntry entry = new LeaderboardEntry(
                        rs.getInt("player_id"),
                        rs.getString("username"),
                        rs.getInt("wins"),
                        rs.getInt("matches_played"));

                entries.add(entry);
            }
        }

        return entries;
    }

    public LeaderboardEntry getPlayerStats(int playerId)
            throws SQLException {

        String sql = "SELECT p.player_id, p.username, "
                + "SUM(CASE WHEN g.game_id IS NOT NULL "
                + "AND gp.final_rank = 1 THEN 1 ELSE 0 END) AS wins, "
                + "COUNT(g.game_id) AS matches_played "
                + "FROM PLAYER p "
                + "LEFT JOIN GAME_PLAYER gp ON p.player_id = gp.player_id "
                + "LEFT JOIN GAME g ON gp.game_id = g.game_id "
                + "AND g.status = 'COMPLETED' "
                + "WHERE p.player_id = ? "
                + "GROUP BY p.player_id, p.username";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, playerId);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new LeaderboardEntry(
                            rs.getInt("player_id"),
                            rs.getString("username"),
                            rs.getInt("wins"),
                            rs.getInt("matches_played"));
                }
            }
        }
        return null; // Unknown player ID, not a player with zero matches.
    }

}
