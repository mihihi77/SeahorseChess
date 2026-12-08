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

    // Q&A 07 - Both the roll preview and the controller's move check use these rules.
    // Deploy on 1 or 6 if the start square is free of friendly pieces.
    // For a deployed piece, reject overshooting the finish or landing on a friendly piece.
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

        // NEEDS MERGING WITH UI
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
            // Modulo wraps the position around the main track.
            targetPos = (getStartSquare(piece.getColor()) + newSteps) % TRACK_LENGTH;
        }

        // Cannot land on your own piece (finished pieces at 105 are no longer ON_BOARD)
        if (targetPos < HOME_POSITION_OFFSET + HOME_LENGTH - 1
                && hasFriendlyPieceAt(piece.getColor(), targetPos, allPlayers)) {
            return false;
        }

        return true;
    }

    public String explainInvalidMove(Piece piece, int diceValue, List<Player> allPlayers) {
        if (piece == null) {
            return null;
        }
        if (piece.isFinished()) {
            return "Piece has already finished!";
        }
        if (diceValue < 1 || diceValue > 6) {
            return "Roll the dice first!";
        }

        // 1. Deploying from base
        if (piece.isInBase()) {
            if (!canLeaveStable(diceValue)) {
                return "Need a 1 or 6 to leave base!";
            }
            int startSq = getStartSquare(piece.getColor());
            if (hasFriendlyPieceAt(piece.getColor(), startSq, allPlayers)) {
                return "Start square is blocked by your own piece!";
            }
            return null;
        }

        // 2. Moving on main loop and into home column
        int newSteps = piece.getStepsTaken() + diceValue;
        int maxSteps = TRACK_LENGTH + HOME_LENGTH - 1; // 45

        if (newSteps > maxSteps) {
            int exactRollNeeded = maxSteps - piece.getStepsTaken();
            return "Need exact roll of " + exactRollNeeded + " to finish!";
        }

        int targetPos;
        if (newSteps >= TRACK_LENGTH) {
            targetPos = HOME_POSITION_OFFSET + (newSteps - TRACK_LENGTH);
        } else {
            targetPos = (getStartSquare(piece.getColor()) + newSteps) % TRACK_LENGTH;
        }

        if (targetPos < HOME_POSITION_OFFSET + HOME_LENGTH - 1
                && hasFriendlyPieceAt(piece.getColor(), targetPos, allPlayers)) {
            return "Target square is occupied by your own piece!";
        }

        return null;
    }

    // Filtering: collect only pieces that can legally move with this roll.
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