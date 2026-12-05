package controller;

import dao.GameDAO;
import dao.PlayerDAO;
import model.LeaderboardEntry;
import model.MatchResult;
import model.Player;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates career stats, leaderboard rank, favorite color, and recent form
 * for UserProfileView, and handles display-name updates.
 */
public class ProfileController {

    private static final int DISPLAY_NAME_MIN = 3;
    private static final int DISPLAY_NAME_MAX = 16;
    private static final int MAX_RECENT_MATCHES = 5;

    private final PlayerDAO playerDAO;
    private final GameDAO gameDAO;

    public ProfileController() {
        this(new PlayerDAO(), new GameDAO());
    }

    public ProfileController(PlayerDAO playerDAO, GameDAO gameDAO) {
        this.playerDAO = playerDAO;
        this.gameDAO = gameDAO;
    }

    public ProfileSummary loadProfile(int playerId) throws SQLException {
        if (playerId <= 0) {
            throw new IllegalArgumentException("Invalid playerId: " + playerId);
        }

        Player player = playerDAO.findById(playerId);
        if (player == null) {
            throw new SQLException("Player not found for player_id=" + playerId);
        }

        LeaderboardEntry stats = gameDAO.getPlayerStats(playerId);
        int matchesPlayed = stats != null ? stats.getMatchesPlayed() : 0;
        int wins = stats != null ? stats.getWins() : 0;

        Integer globalRank = findGlobalRank(playerId, matchesPlayed);

        List<MatchResult> historyRows = gameDAO.getMatchHistoryByPlayer(playerId);
        String favoriteColor = computeFavoriteColor(playerId, historyRows);
        List<Integer> recentPlacements = computeRecentPlacements(playerId, historyRows);

        return new ProfileSummary(
                player.getPlayerId(),
                player.getUsername(),
                player.getName(),
                matchesPlayed,
                wins,
                globalRank,
                favoriteColor,
                recentPlacements
        );
    }

    /**
     * Validates and updates a player's display name, keeping SessionManager synced.
     *
     * @return null on success, or a user-facing validation/database error message
     */
    public String updateDisplayName(int playerId, String rawNewName) {
        if (playerId <= 0) {
            return "Invalid player account.";
        }
        if (rawNewName == null) {
            return "Display name cannot be empty.";
        }

        String trimmed = rawNewName.trim();
        if (trimmed.length() < DISPLAY_NAME_MIN || trimmed.length() > DISPLAY_NAME_MAX) {
            return "Display name must be " + DISPLAY_NAME_MIN + " to " + DISPLAY_NAME_MAX + " characters.";
        }
        if (!trimmed.matches("[A-Za-z0-9 _-]+")) {
            return "Display name can only contain letters, digits, spaces, - or _.";
        }

        try {
            int updated = playerDAO.updatePlayer(playerId, trimmed);
            if (updated == 0) {
                return "Player account not found.";
            }

            Player sessionUser = SessionManager.getCurrentUser();
            if (sessionUser != null && sessionUser.getPlayerId() == playerId) {
                sessionUser.setName(trimmed);
            }
            return null;
        } catch (SQLException e) {
            return "Could not update display name: " + e.getMessage();
        }
    }

    private Integer findGlobalRank(int playerId, int matchesPlayed) throws SQLException {
        if (matchesPlayed <= 0) {
            return null;
        }
        List<LeaderboardEntry> leaderboard = gameDAO.getLeaderboard();
        for (int i = 0; i < leaderboard.size(); i++) {
            if (leaderboard.get(i).getPlayerId() == playerId) {
                return i + 1;
            }
        }
        return null;
    }

    private String computeFavoriteColor(int playerId, List<MatchResult> historyRows) {
        if (historyRows == null || historyRows.isEmpty()) {
            return "NONE";
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (MatchResult row : historyRows) {
            if (row.getPlayerId() == playerId && row.getColorCode() != null && !row.getColorCode().isBlank()) {
                String color = row.getColorCode().trim().toUpperCase();
                counts.merge(color, 1, Integer::sum);
            }
        }

        String bestColor = "NONE";
        int bestCount = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > bestCount) {
                bestCount = entry.getValue();
                bestColor = entry.getKey();
            }
        }
        return bestColor;
    }

    private List<Integer> computeRecentPlacements(int playerId, List<MatchResult> historyRows) {
        List<Integer> placements = new ArrayList<>();
        if (historyRows == null || historyRows.isEmpty()) {
            return placements;
        }

        // getMatchHistoryByPlayer orders newest games first; collect once per gameId for this player
        List<Integer> seenGameIds = new ArrayList<>();
        for (MatchResult row : historyRows) {
            if (row.getPlayerId() == playerId
                    && row.getFinalRank() > 0
                    && !seenGameIds.contains(row.getGameId())) {
                seenGameIds.add(row.getGameId());
                placements.add(row.getFinalRank());
                if (placements.size() == MAX_RECENT_MATCHES) {
                    break;
                }
            }
        }
        return placements;
    }
}