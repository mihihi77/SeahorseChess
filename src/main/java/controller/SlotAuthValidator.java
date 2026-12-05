package controller;

import model.Player;

/**
 * Validates per-slot sign-in attempts in GameSetupView.
 * Returned error strings strictly use lowercase a-z, 0-9, spaces, and ! . , ?
 * so AuthPanel's PixelFont can render every character.
 */
public final class SlotAuthValidator {

    private SlotAuthValidator() {
    }

    /**
     * Checks whether {@code candidate} can sign into {@code targetSlotIndex}.
     *
     * @param candidate       Player returned by PlayerDAO.authenticate(...)
     * @param targetSlotIndex 0-based row index in GameSetupView (0..3)
     * @param slotPlayerIds   Array of currently assigned playerIds across slots (null = guest)
     * @return null if valid, or a pixel-font-safe lowercase error message if rejected
     */
    public static String validateSlotSignIn(
            Player candidate,
            int targetSlotIndex,
            Integer[] slotPlayerIds
    ) {
        if (candidate == null || candidate.getPlayerId() <= 0) {
            return "invalid player account!";
        }

        // Check against the logged-in host if Slot 0 holds the host session
        Player host = SessionManager.getCurrentUser();
        if (targetSlotIndex != 0 && host != null && host.getPlayerId() == candidate.getPlayerId()) {
            return "host is already signed in at slot 1!";
        }

        // Prevent the same registered account from occupying multiple seats in one match
        if (slotPlayerIds != null) {
            for (int i = 0; i < slotPlayerIds.length; i++) {
                if (i != targetSlotIndex
                        && slotPlayerIds[i] != null
                        && slotPlayerIds[i] == candidate.getPlayerId()) {
                    return "that player is already in this match!";
                }
            }
        }

        return null;
    }
}