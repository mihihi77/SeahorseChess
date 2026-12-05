package controller;

import dao.GameDAO;
import dao.PlayerDAO;
import model.LeaderboardEntry;
import model.MatchResult;
import model.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProfileControllerTest {

    private FakePlayerDAO fakePlayerDAO;
    private FakeGameDAO fakeGameDAO;
    private ProfileController profileController;

    @BeforeEach
    void setUp() {
        SessionManager.logout();
        fakePlayerDAO = new FakePlayerDAO();
        fakeGameDAO = new FakeGameDAO();
        profileController = new ProfileController(fakePlayerDAO, fakeGameDAO);
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    @Test
    @DisplayName("loadProfile computes losses, win rate, rank, favorite color, and last 5 placements")
    void loadProfile_computesCareerMetricsCorrectly() throws SQLException {
        fakePlayerDAO.putPlayer(1, "alice", "Alice");
        fakeGameDAO.statsByPlayer.put(1, new LeaderboardEntry(1, "alice", 3, 6));
        fakeGameDAO.leaderboard.add(new LeaderboardEntry(9, "champion", 5, 6));
        fakeGameDAO.leaderboard.add(new LeaderboardEntry(1, "alice", 3, 6));
        fakeGameDAO.leaderboard.add(new LeaderboardEntry(2, "bob", 1, 4));

        Timestamp now = new Timestamp(System.currentTimeMillis());
        // Ordered newest game first (games 106 down to 101), including opponent rows in shared games
        fakeGameDAO.historyByPlayer.put(1, List.of(
                new MatchResult(106, 1, "alice", "Alice", "red", 1, now),
                new MatchResult(106, 2, "bob", "Bob", "blue", 2, now),
                new MatchResult(105, 1, "alice", "Alice", "RED", 3, now),
                new MatchResult(104, 1, "alice", "Alice", "YELLOW", 1, now),
                new MatchResult(103, 1, "alice", "Alice", "RED", 2, now),
                new MatchResult(102, 1, "alice", "Alice", "GREEN", 4, now),
                new MatchResult(101, 1, "alice", "Alice", "BLUE", 1, now)
        ));

        ProfileSummary summary = profileController.loadProfile(1);

        assertEquals(1, summary.getPlayerId());
        assertEquals("alice", summary.getUsername());
        assertEquals("Alice", summary.getDisplayName());
        assertEquals(6, summary.getMatchesPlayed());
        assertEquals(3, summary.getWins());
        assertEquals(3, summary.getLosses());
        assertEquals(50.0, summary.getWinRatePercent(), 0.001);
        assertEquals(2, summary.getGlobalRank());
        assertEquals("Rank #2", summary.getGlobalRankText());
        assertEquals("RED", summary.getFavoriteColor());
        assertEquals(List.of(1, 3, 1, 2, 4), summary.getRecentPlacements());
        assertEquals("1st  •  3rd  •  1st  •  2nd  •  4th", summary.getRecentFormText());
    }

    @Test
    @DisplayName("loadProfile returns safe zero-match defaults for a newly registered account")
    void loadProfile_newAccountWithZeroMatches_returnsUnrankedDefaults() throws SQLException {
        fakePlayerDAO.putPlayer(5, "newbie", "newbie");
        fakeGameDAO.statsByPlayer.put(5, new LeaderboardEntry(5, "newbie", 0, 0));
        fakeGameDAO.historyByPlayer.put(5, List.of());

        ProfileSummary summary = profileController.loadProfile(5);

        assertEquals(0, summary.getMatchesPlayed());
        assertEquals(0, summary.getWins());
        assertEquals(0, summary.getLosses());
        assertEquals(0.0, summary.getWinRatePercent(), 0.001);
        assertNull(summary.getGlobalRank());
        assertEquals("Unranked", summary.getGlobalRankText());
        assertEquals("NONE", summary.getFavoriteColor());
        assertTrue(summary.getRecentPlacements().isEmpty());
        assertEquals("No completed matches yet", summary.getRecentFormText());
    }

    @Test
    @DisplayName("loadProfile rejects non-positive IDs and missing database players")
    void loadProfile_invalidOrMissingPlayer_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> profileController.loadProfile(0));
        assertThrows(IllegalArgumentException.class, () -> profileController.loadProfile(-3));
        assertThrows(SQLException.class, () -> profileController.loadProfile(999));
    }

    @Test
    @DisplayName("updateDisplayName trims valid input, updates DAO, and syncs logged-in host session")
    void updateDisplayName_validInput_updatesDatabaseAndSession() {
        Player host = fakePlayerDAO.putPlayer(1, "alice", "alice");
        SessionManager.login(host);

        String error = profileController.updateDisplayName(1, "  Captain_Alice  ");

        assertNull(error);
        assertEquals("Captain_Alice", fakePlayerDAO.players.get(1).getName());
        assertEquals("Captain_Alice", SessionManager.getCurrentUser().getName());
    }

    @Test
    @DisplayName("updateDisplayName rejects empty, out-of-range, or invalid-character names")
    void updateDisplayName_invalidInputs_returnsValidationError() {
        fakePlayerDAO.putPlayer(1, "alice", "Alice");

        assertNotNull(profileController.updateDisplayName(0, "ValidName"));
        assertNotNull(profileController.updateDisplayName(1, null));
        assertNotNull(profileController.updateDisplayName(1, "ab"));
        assertNotNull(profileController.updateDisplayName(1, "name_way_too_long_123"));
        assertNotNull(profileController.updateDisplayName(1, "bad$symbol!"));
        assertEquals("Alice", fakePlayerDAO.players.get(1).getName());
    }

    @Test
    @DisplayName("updateDisplayName handles SQLExceptions gracefully without crashing")
    void updateDisplayName_onSqlException_returnsErrorMessage() {
        fakePlayerDAO.putPlayer(1, "alice", "Alice");
        fakePlayerDAO.throwOnUpdate = true;

        String error = profileController.updateDisplayName(1, "Alice_2");

        assertNotNull(error);
        assertTrue(error.contains("Simulated DB failure"));
    }

    // ---- Lightweight in-memory DAO test doubles (no DB connection required) ----

    private static class FakePlayerDAO extends PlayerDAO {
        final Map<Integer, Player> players = new HashMap<>();
        boolean throwOnUpdate = false;

        Player putPlayer(int id, String username, String displayName) {
            Player p = new Player();
            p.setPlayerId(id);
            p.setUsername(username);
            p.setName(displayName);
            players.put(id, p);
            return p;
        }

        @Override
        public Player findById(int playerId) {
            return players.get(playerId);
        }

        @Override
        public int updatePlayer(int playerId, String newDisplayName) throws SQLException {
            if (throwOnUpdate) {
                throw new SQLException("Simulated DB failure");
            }
            Player existing = players.get(playerId);
            if (existing == null) {
                return 0;
            }
            existing.setName(newDisplayName);
            return 1;
        }
    }

    private static class FakeGameDAO extends GameDAO {
        final Map<Integer, LeaderboardEntry> statsByPlayer = new HashMap<>();
        final List<LeaderboardEntry> leaderboard = new ArrayList<>();
        final Map<Integer, List<MatchResult>> historyByPlayer = new HashMap<>();

        @Override
        public LeaderboardEntry getPlayerStats(int playerId) {
            return statsByPlayer.get(playerId);
        }

        @Override
        public List<LeaderboardEntry> getLeaderboard() {
            return leaderboard;
        }

        @Override
        public List<MatchResult> getMatchHistoryByPlayer(int playerId) {
            return historyByPlayer.getOrDefault(playerId, List.of());
        }
    }
}