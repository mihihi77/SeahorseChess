
package database;

import controller.PasswordUtil;

import dao.GameDAO;
import dao.PlayerDAO;

import model.LeaderboardEntry;
import model.MatchResult;
import model.Player;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

public class AuthLeaderboardTest {

    public static void main(String[] args)
            throws SQLException {

        PlayerDAO playerDAO = new PlayerDAO();
        GameDAO gameDAO = new GameDAO();

        // 1. Test registration

        String username = "auth_" + UUID.randomUUID();

        String hash =
                PasswordUtil.hash("TestPassword123!");

        Player registered =
                playerDAO.register(username, hash);

        // 2. Test authentication

        Player loggedIn =
                playerDAO.authenticate(username, hash);

        if (loggedIn == null
                || loggedIn.getPlayerId()
                    != registered.getPlayerId()) {

            throw new IllegalStateException(
                    "Authentication failed.");
        }

        // 3. Test incorrect password

        if (playerDAO.authenticate(
                username,
                PasswordUtil.hash("WrongPassword")) != null) {

            throw new IllegalStateException(
                    "Wrong password accepted.");
        }

        // 4. Test duplicate username

        try {

            playerDAO.register(username, hash);

            throw new IllegalStateException(
                    "Duplicate username accepted.");

        } catch (SQLException e) {

            if (e.getErrorCode() != 1) {
                throw e;
            }
        }

        System.out.println(
                "Register and authenticate: SUCCESS");

        // 5. Prepare test players

        List<Player> players = TestData.createPlayers(2);

        Player winner = players.get(0);
        Player loser = players.get(1);

        // Guest accounts must not authenticate.

        if (playerDAO.authenticate(
                winner.getUsername(), hash) != null) {

            throw new IllegalStateException(
                    "Guest login accepted.");
        }

        // 6. Create a completed game

        int gameId = gameDAO.createGame(players);

        winner.setFinishingRank(1);
        loser.setFinishingRank(2);

        gameDAO.completeGame(gameId, players);

        // 7. Create an unfinished game

        int unfinishedId = gameDAO.createGame(players);

        // 8. Test personal match history

        List<MatchResult> history =
                gameDAO.getMatchHistoryByPlayer(
                        winner.getPlayerId());

        if (history.size() != 1
                || history.get(0).getGameId() != gameId
                || history.get(0).getPlayerId()
                    != winner.getPlayerId()
                || history.get(0).getFinalRank() != 1
                || !gameDAO.getMatchHistoryByPlayer(
                    registered.getPlayerId()).isEmpty()) {

            throw new IllegalStateException(
                    "Match history incorrect.");
        }

        // 9. Test leaderboard statistics

        int found = 0;

        for (LeaderboardEntry entry
                : gameDAO.getLeaderboard()) {

            if (entry.getPlayerId()
                    == winner.getPlayerId()) {

                if (entry.getWins() != 1
                        || entry.getMatchesPlayed() != 1
                        || entry.getWinRate() != 100.0) {

                    throw new IllegalStateException(
                            "Winner statistics incorrect.");
                }

                found++;

            } else if (entry.getPlayerId()
                    == loser.getPlayerId()) {

                if (entry.getWins() != 0
                        || entry.getMatchesPlayed() != 1
                        || entry.getWinRate() != 0.0) {

                    throw new IllegalStateException(
                            "Loser statistics incorrect.");
                }

                found++;

            } else if (entry.getPlayerId()
                    == registered.getPlayerId()) {

                throw new IllegalStateException(
                        "Player without completed matches included.");
            }
        }

        if (found != 2) {

            throw new IllegalStateException(
                    "Leaderboard entries missing.");
        }

        System.out.println("Match history: SUCCESS");
        System.out.println("Leaderboard: SUCCESS");

        System.out.println(
                "Completed game ID: " + gameId);

        System.out.println(
                "Unfinished game ID: " + unfinishedId);
    }
}
