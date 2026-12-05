package controller;

import java.util.Collections;
import java.util.List;

/**
 * Immutable view-model containing all computed statistics for UserProfileView.
 */
public final class ProfileSummary {

    private final int playerId;
    private final String username;
    private final String displayName;
    private final int matchesPlayed;
    private final int wins;
    private final int losses;
    private final double winRatePercent;
    private final Integer globalRank; // null if unranked (0 completed matches)
    private final String favoriteColor;
    private final List<Integer> recentPlacements;

    public ProfileSummary(
            int playerId,
            String username,
            String displayName,
            int matchesPlayed,
            int wins,
            Integer globalRank,
            String favoriteColor,
            List<Integer> recentPlacements
    ) {
        this.playerId = playerId;
        this.username = username != null ? username : "";
        this.displayName = (displayName != null && !displayName.isBlank()) ? displayName : this.username;
        this.matchesPlayed = Math.max(0, matchesPlayed);
        this.wins = Math.max(0, wins);
        this.losses = Math.max(0, this.matchesPlayed - this.wins);
        this.winRatePercent = this.matchesPlayed == 0
                ? 0.0
                : (this.wins * 100.0) / this.matchesPlayed;
        this.globalRank = globalRank;
        this.favoriteColor = (favoriteColor != null && !favoriteColor.isBlank()) ? favoriteColor : "NONE";
        this.recentPlacements = recentPlacements == null
                ? Collections.emptyList()
                : List.copyOf(recentPlacements);
    }

    public int getPlayerId() { return playerId; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public int getMatchesPlayed() { return matchesPlayed; }
    public int getWins() { return wins; }
    public int getLosses() { return losses; }
    public double getWinRatePercent() { return winRatePercent; }
    public Integer getGlobalRank() { return globalRank; }
    public String getFavoriteColor() { return favoriteColor; }
    public List<Integer> getRecentPlacements() { return recentPlacements; }

    public String getGlobalRankText() {
        return globalRank != null ? "Rank #" + globalRank : "Unranked";
    }

    public String getRecentFormText() {
        if (recentPlacements.isEmpty()) {
            return "No completed matches yet";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < recentPlacements.size(); i++) {
            if (i > 0) {
                sb.append("  •  ");
            }
            sb.append(ordinal(recentPlacements.get(i)));
        }
        return sb.toString();
    }

    private static String ordinal(int rank) {
        return switch (rank) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> rank + "th";
        };
    }
}