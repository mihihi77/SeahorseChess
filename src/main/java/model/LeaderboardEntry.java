package model;

public class LeaderboardEntry {
    private final int playerId;
    private final String username;
    private final int wins;
    private final int matchesPlayed;
    private final double winRate;

    public LeaderboardEntry(int playerId, String username, int wins, int matchesPlayed) {
        this.playerId = playerId;
        this.username = username;
        this.wins = wins;
        this.matchesPlayed = matchesPlayed;
        this.winRate = (matchesPlayed > 0) ? (wins * 100.0 / matchesPlayed) : 0.0;
    }

    public int getPlayerId() {
        return playerId;
    }

    public String getUsername() {
        return username;
    }

    public int getWins() {
        return wins;
    }

    public int getMatchesPlayed() {
        return matchesPlayed;
    }

    public double getWinRate() {
        return winRate;
    }
}