package database;

import controller.PasswordUtil;
import controller.SessionManager;
import dao.GameDAO;
import dao.MoveDAO;
import dao.PlayerDAO;
import model.LeaderboardEntry;
import model.MatchResult;
import model.Move;
import model.Player;
import view.MatchHistoryView;

import javax.swing.SwingUtilities;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Run immediately after loading the demo dataset; does not modify Oracle. */
public class DatasetVerificationTest {
    public static void main(String[] args) throws Exception {
        PlayerDAO playerDAO = new PlayerDAO();
        GameDAO gameDAO = new GameDAO();
        MoveDAO moveDAO = new MoveDAO();
        String hash = PasswordUtil.hash("seahorse123");

        Player alice = playerDAO.authenticate(" ALICE ", hash);
        Player bob = playerDAO.authenticate("bob", hash);
        Player charlie = playerDAO.authenticate("charlie", hash);
        Player newbie = playerDAO.authenticate("newbie", hash);
        check(alice != null && bob != null && charlie != null && newbie != null,
                "Demo login failed");
        check(playerDAO.authenticate("alice", PasswordUtil.hash("wrong123")) == null,
                "Wrong password accepted");
        System.out.println("Demo authentication: SUCCESS");

        checkStats(gameDAO.getPlayerStats(alice.getPlayerId()), 4, 1);
        checkStats(gameDAO.getPlayerStats(bob.getPlayerId()), 3, 0);
        checkStats(gameDAO.getPlayerStats(charlie.getPlayerId()), 3, 1);
        checkStats(gameDAO.getPlayerStats(newbie.getPlayerId()), 0, 0);
        check(gameDAO.getMatchHistoryByPlayer(newbie.getPlayerId()).isEmpty(), "Newbie has history");
        Set<Integer> ranked = new HashSet<>();
        for (LeaderboardEntry entry : gameDAO.getLeaderboard()) ranked.add(entry.getPlayerId());
        check(ranked.equals(Set.of(alice.getPlayerId(), bob.getPlayerId(), charlie.getPlayerId())),
                "Leaderboard incorrect (run against the untouched dataset)");
        System.out.println("Profile and leaderboard: SUCCESS");

        List<MatchResult> history = gameDAO.getMatchHistoryByPlayer(alice.getPlayerId());
        Set<Integer> aliceGames = gameIds(history);
        Set<Integer> bobGames = gameIds(gameDAO.getMatchHistoryByPlayer(bob.getPlayerId()));
        check(aliceGames.size() == 4 && bobGames.size() == 3 && aliceGames.containsAll(bobGames),
                "Incorrect shared history");
        int count = 0;
        for (int gameId : aliceGames) {
            Set<Integer> participants = new HashSet<>();
            for (MatchResult r : history) {
                if (r.getGameId() == gameId) participants.add(r.getPlayerId());
            }
            List<Move> moves = moveDAO.getMovesByGame(gameId);
            Set<Integer> movers = new HashSet<>();
            for (int i = 0; i < moves.size(); i++) {
                Move move = moves.get(i);
                check(move.getMoveNumber() == i + 1 && move.getGameId() == gameId
                        && participants.contains(move.getPlayerId())
                        && move.getCreatedAt() != null, "Incorrect move log");
                movers.add(move.getPlayerId());
            }
            check(movers.equals(participants), "Participant moves missing");
            count += moves.size();
        }
        check(count == 927, "Unexpected number of moves");
        System.out.println("Shared history and move logs: SUCCESS (927 moves)");

        // Optional manual regression: Alice is host, but Bob's explicit target must win.
        if (args.length > 0 && "ui".equals(args[0])) {
            SessionManager.login(alice);
            SwingUtilities.invokeLater(() -> {
                new MatchHistoryView(bob).displayWindow();
                new MatchHistoryView(newbie).displayWindow();
            });
        }
    }

    private static Set<Integer> gameIds(List<MatchResult> results) {
        Set<Integer> ids = new HashSet<>();
        for (MatchResult result : results) ids.add(result.getGameId());
        return ids;
    }

    private static void checkStats(LeaderboardEntry entry, int matches, int wins) {
        check(entry != null && entry.getMatchesPlayed() == matches && entry.getWins() == wins,
                "Incorrect statistics");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
