package controller;

import model.Player;

/*
* Holds the currently authenticated Player so MenuView,
* GameSetupView (auto-filling Player 1),
* and MatchHistoryView (switching from all matches to user-only)
* can read the logged-in session without coupling directly to LoginView
* */

public final class SessionManager {

    private static Player currentUser;

    private SessionManager() {
    }

    public static void login(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Cannot log in a null player.");
        }
        currentUser = player;
    }

    public static void logout() {
        currentUser = null;
    }

    public static Player getCurrentUser() {
        return currentUser;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }
}
