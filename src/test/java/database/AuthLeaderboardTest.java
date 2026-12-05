package database;

import controller.PasswordUtil;
import dao.GameDAO;
import dao.PlayerDAO;
import model.LeaderboardEntry;
import model.MatchResult;
import model.Player;
import model.PlayerColor;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

public class AuthLeaderboardTest {

    public static void main(String[] args) throws SQLException {
        PlayerDAO playerDAO = new PlayerDAO();
        GameDAO gameDAO = new GameDAO();
        String prefix = "auth" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String hash = PasswordUtil.hash("TestPassword123!");
        Player winner = playerDAO.register("  " + prefix.toUpperCase(java.util.Locale.ROOT) + "A  ", hash);
        Player loser = playerDAO.register(prefix + "b", hash);
        Player newcomer = playerDAO.register(prefix + "c", hash);

        check(winner.getUsername().equals(prefix + "a"), "Username not normalized");
        Player loggedIn = playerDAO.authenticate("  " + winner.getUsername().toUpperCase(java.util.Locale.ROOT) + "  ", hash);
        check(loggedIn != null && loggedIn.getPlayerId() == winner.getPlayerId(), "Login failed");
        check(playerDAO.authenticate(winner.getUsername(), PasswordUtil.hash("WrongPassword")) == null,
                "Wrong password accepted");
        check(playerDAO.authenticate(prefix + "_missing", hash) == null, "Unknown username accepted");
        try {
            playerDAO.register("  " + winner.getUsername().toUpperCase(java.util.Locale.ROOT) + "  ", hash);
            throw new IllegalStateException("Duplicate username accepted");
        } catch (SQLException e) {
            if (e.getErrorCode() != 1) throw e;
        }
        System.out.println("Register and authenticate: SUCCESS");

        playerDAO.addPlayer("guest3_" + prefix, "Test Guest");
        Player guest = playerDAO.findByUsername("guest3_" + prefix);
        check(guest != null, "Guest not created");
        check(playerDAO.authenticate(guest.getUsername(), hash) == null, "Guest login accepted");
        checkStats(gameDAO.getPlayerStats(newcomer.getPlayerId()), 0, 0);
        check(gameDAO.getPlayerStats(-1) == null, "Unknown player returned stats");

        configure(winner, 1, PlayerColor.RED);
        configure(loser, 2, PlayerColor.BLUE);
        configure(guest, 3, PlayerColor.GREEN);
        List<Player> players = List.of(winner, loser, guest);
        int completed = gameDAO.createGame(players);
        winner.setFinishingRank(1);
        loser.setFinishingRank(2);
        guest.setFinishingRank(3);
        gameDAO.completeGame(completed, players);
        int unfinished = gameDAO.createGame(players);
        int abandoned = gameDAO.createGame(players);
        gameDAO.abandonGame(abandoned);

        checkStats(gameDAO.getPlayerStats(winner.getPlayerId()), 1, 1);
        checkStats(gameDAO.getPlayerStats(loser.getPlayerId()), 0, 1);
        checkStats(gameDAO.getPlayerStats(guest.getPlayerId()), 0, 1);
        checkStats(gameDAO.getPlayerStats(newcomer.getPlayerId()), 0, 0);
        System.out.println("Player stats: SUCCESS");

        List<MatchResult> history = gameDAO.getMatchHistoryByPlayer(winner.getPlayerId());
        check(history.size() == 3, "History must include all participants");
        for (MatchResult result : history) {
            check(result.getGameId() == completed, "Unexpected match in history");
        }
        check(history.get(0).getPlayerId() == winner.getPlayerId() && history.get(0).getFinalRank() == 1,
                "Winner missing");
        check(history.get(1).getPlayerId() == loser.getPlayerId() && history.get(1).getFinalRank() == 2,
                "Opponent missing");
        check(history.get(2).getPlayerId() == guest.getPlayerId() && history.get(2).getFinalRank() == 3,
                "Guest opponent missing");
        check(gameDAO.getMatchHistoryByPlayer(newcomer.getPlayerId()).isEmpty(), "New user has history");
        List<MatchResult> slotTwoHistory = gameDAO.getMatchHistoryByPlayer(loser.getPlayerId());
        check(slotTwoHistory.size() == 3 && slotTwoHistory.stream().allMatch(r -> r.getGameId() == completed),
                "Slot 2 history missing shared game");
        System.out.println("Match history: SUCCESS");

        int found = 0;
        for (LeaderboardEntry entry : gameDAO.getLeaderboard()) {
            check(entry.getPlayerId() != guest.getPlayerId(), "Guest on leaderboard");
            check(entry.getPlayerId() != newcomer.getPlayerId(), "No completed matches");
            if (entry.getPlayerId() == winner.getPlayerId()) {
                checkStats(entry, 1, 1);
                found++;
            } else if (entry.getPlayerId() == loser.getPlayerId()) {
                checkStats(entry, 0, 1);
                found++;
            }
        }
        check(found == 2, "Registered leaderboard entries missing");
        System.out.println("Leaderboard: SUCCESS");
        System.out.println("Completed / unfinished / abandoned game IDs: "
                + completed + " / " + unfinished + " / " + abandoned);
    }

    private static void configure(Player player, int turn, PlayerColor color) {
        player.setTurnOrder(turn);
        player.setColor(color);
        player.initPieces();
    }

    private static void checkStats(LeaderboardEntry entry, int wins, int matches) {
        double rate = matches == 0 ? 0.0 : wins * 100.0 / matches;
        check(entry != null && entry.getWins() == wins && entry.getMatchesPlayed() == matches
                && Math.abs(entry.getWinRate() - rate) < 0.0001, "Incorrect player stats");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
