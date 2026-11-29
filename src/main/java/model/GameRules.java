package model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GameRules {

    public static final int TRACK_LENGTH = 40;
    public static final int HOME_LENGTH = 6;
    // Positions 0..39 are the main loop; 100..105 represent home column squares 1..6
    public static final int HOME_POSITION_OFFSET = 100;

    private static final Map<PlayerColor, Integer> START_SQUARES = Map.of(
            PlayerColor.GREEN, 0,
            PlayerColor.RED, 30,
            PlayerColor.BLUE, 20,
            PlayerColor.YELLOW, 10
    );

    public int getStartSquare(PlayerColor color) {
        return START_SQUARES.get(color);
    }

    public boolean canLeaveStable(int diceValue) {
        return diceValue == 1 || diceValue == 6;
    }

    public boolean isAtHomeGate(Piece piece) {
        return piece.isOnBoard() && piece.getStepsTaken() == TRACK_LENGTH - 1;
    }

    public boolean isInHomeColumn(Piece piece) {
        return piece.isOnBoard() && piece.getStepsTaken() >= TRACK_LENGTH;
    }

    public boolean isValidMove(Piece piece, int diceValue, List<Player> allPlayers) {
        if (piece == null || piece.isFinished() || diceValue < 1 || diceValue > 6) {
            return false;
        }

        // 1. Deploying from base (requires 1 or 6)
        if (piece.isInBase()) {
            if (!canLeaveStable(diceValue)) return false;
            int startSq = getStartSquare(piece.getColor());
            return !hasFriendlyPieceAt(piece.getColor(), startSq, allPlayers);
        }

        // 2. Moving on main loop (0..39) and into home column (100..105)
        int newSteps = piece.getStepsTaken() + diceValue;
        int maxSteps = TRACK_LENGTH + HOME_LENGTH - 1; // 40 + 6 - 1 = 45

        // Exact roll required to reach the final destination square (105)
        if (newSteps > maxSteps) {
            return false;
        }

        int targetPos;
        if (newSteps >= TRACK_LENGTH) {
            targetPos = HOME_POSITION_OFFSET + (newSteps - TRACK_LENGTH);
        } else {
            targetPos = (getStartSquare(piece.getColor()) + newSteps) % TRACK_LENGTH;
        }

        // Cannot land on your own piece (finished pieces at 105 are no longer ON_BOARD)
        if (targetPos < HOME_POSITION_OFFSET + HOME_LENGTH - 1
                && hasFriendlyPieceAt(piece.getColor(), targetPos, allPlayers)) {
            return false;
        }

        return true;
    }

    /**
     * Human-readable reason why a piece cannot move with this roll, or null if it can.
     * Text only uses characters the pixel font can draw (a-z, 0-9, space . , ! ?).
     */
    public String explainInvalidMove(Piece piece, int diceValue, List<Player> allPlayers) {
        if (piece == null || isValidMove(piece, diceValue, allPlayers)) return null;
        if (piece.isFinished()) return "this piece already finished.";

        if (piece.isInBase()) {
            if (!canLeaveStable(diceValue)) return "you need a 1 or 6 to leave base.";
            return "your piece is on the start square.";
        }
        if (isAtHomeGate(piece)) {
            if (diceValue != 6) return "you need a 6 to enter home.";
            return "your piece is on that square.";
        }
        if (isInHomeColumn(piece)) {
            int idx = piece.getStepsTaken() - TRACK_LENGTH;
            if (idx + diceValue >= HOME_LENGTH) return "you need the exact roll to finish.";
            return "your piece is on that square.";
        }
        if (piece.getStepsTaken() + diceValue > TRACK_LENGTH - 1) {
            return "too far. you cannot pass the gate.";
        }
        return "your piece is on that square.";
    }

    public List<Piece> getValidPieces(Player player, int diceValue, List<Player> allPlayers) {
        List<Piece> valid = new ArrayList<>();
        for (Piece piece : player.getPieces()) {
            if (isValidMove(piece, diceValue, allPlayers)) {
                valid.add(piece);
            }
        }
        return valid;
    }

    /**
     * Returns the opponent piece that will be captured at targetPosition on the main loop, or null.
     */
    public Piece findCapturablePiece(Piece movingPiece, int targetPosition, List<Player> allPlayers) {
        if (targetPosition >= HOME_POSITION_OFFSET) {
            return null; // No captures inside home columns
        }
        for (Player player : allPlayers) {
            if (player.getColor() == movingPiece.getColor()) continue;
            for (Piece other : player.getPieces()) {
                if (other.isOnBoard() && other.getPosition() == targetPosition) {
                    return other;
                }
            }
        }
        return null;
    }

    public boolean canCapture(Piece movingPiece, int targetPosition, List<Player> allPlayers) {
        return findCapturablePiece(movingPiece, targetPosition, allPlayers) != null;
    }

    public boolean checkVictory(Player player) {
        return player != null && player.hasFinishedAllPieces();
    }

    private boolean hasFriendlyPieceAt(PlayerColor color, int position, List<Player> allPlayers) {
        for (Player player : allPlayers) {
            if (player.getColor() != color) continue;
            for (Piece p : player.getPieces()) {
                if (p.isOnBoard() && p.getPosition() == position) {
                    return true;
                }
            }
        }
        return false;
    }
}