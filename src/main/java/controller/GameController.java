package controller;

import dao.GameDAO;
import dao.PlayerDAO;
import dao.MoveDAO;
import model.Game;
import model.GameRules;
import model.Move;
import model.Piece;
import model.Player;
import view.GameView;

import java.sql.SQLException;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class GameController {

    // Enum: tracks which action can happen next.
    public enum TurnPhase {
        WAITING_FOR_ROLL,
        WAITING_FOR_MOVE,
        GAME_OVER
    }

    private final Game game;
    private final GameView view;
    private final GameDAO gameDAO;
    private final PlayerDAO playerDAO;
    private final MoveDAO moveDAO;
    private TurnPhase phase;

    // Constructor overloading: tests can create a controller without DAOs.
    /** Used by unit tests (no database required). */
    public GameController(List<Player> players, GameView view) {
        this(players, view, null, null, null);
    }

    public GameController(List<Player> players, GameView view, GameDAO gameDAO, PlayerDAO playerDAO) {
        this(players, view, gameDAO, playerDAO, new MoveDAO());
    }

    /** Used in production with Oracle DB persistence. */
    public GameController(List<Player> players, GameView view, GameDAO gameDAO, PlayerDAO playerDAO, MoveDAO moveDAO) {
        this.game = new Game(players);
        this.view = view;
        this.gameDAO = gameDAO;
        this.playerDAO = playerDAO;
        this.moveDAO = moveDAO;
        this.phase = TurnPhase.WAITING_FOR_ROLL;
        if (this.view != null) {
            this.view.setController(this);
        }
    }

    public void startGame() {
        initDatabaseRecords();

        game.start();
        phase = TurnPhase.WAITING_FOR_ROLL;
        if (view != null) {
            view.displayWindow();
            view.updateBoard(game.getPlayers());
            view.showTurn(game.getCurrentPlayer());
        }
    }

    // Q&A 11 - Record the match and retain its database ID when creation succeeds.
    // On failure, log it and return to startGame(), which still starts the in-memory match.
    private void initDatabaseRecords() {
        if (playerDAO == null || gameDAO == null) return;

        try {
            for (Player player : game.getPlayers()) {
                // Keep verified playerId for the logged-in host (and any signed-in friends)
                if (player.getPlayerId() > 0) {
                    continue;
                }

                // Create/reuse an unauthenticated guest row without colliding with registered accounts
                String rawName = (player.getName() != null && !player.getName().isBlank())
                        ? player.getName().trim()
                        : "p" + player.getTurnOrder();
                String slug = rawName.toLowerCase().replaceAll("[^a-z0-9]", "");
                if (slug.isEmpty()) {
                    slug = "p" + player.getTurnOrder();
                }
                if (slug.length() > 9) {
                    slug = slug.substring(0, 9);
                }
                String guestUsername = "guest" + player.getTurnOrder() + "_" + slug;

                Player existing = playerDAO.findByUsername(guestUsername);
                if (existing == null) {
                    playerDAO.addPlayer(guestUsername, rawName);
                    existing = playerDAO.findByUsername(guestUsername);
                } else if (!rawName.equals(existing.getName())) {
                    playerDAO.updatePlayer(existing.getPlayerId(), rawName);
                }

                if (existing != null) {
                    player.setPlayerId(existing.getPlayerId());
                    player.setUsername(guestUsername);
                }
            }

            int gameId = gameDAO.createGame(game.getPlayers());
            game.setGameId(gameId);
            System.out.println("[DB] Game created: game_id=" + gameId);
        } catch (Exception e) {
            System.err.println("DB init failed (running offline): " + e.getMessage());
        }
    }

    // Q&A 05 - The view sends a roll request. Game supplies the die result and
    // GameRules supplies the eligible pieces, which the controller sends back to the view.
    public int rollDice() {
        if (phase != TurnPhase.WAITING_FOR_ROLL || game.getStatus() != Game.Status.IN_PROGRESS) {
            return -1;
        }

        int rolled = game.rollDie();
        Player current = game.getCurrentPlayer();
        // Delegation: GameRules checks legality; the controller advances the turn.
        List<Piece> validPieces = game.getRules().getValidPieces(current, rolled, game.getPlayers());

        if (view != null) {
            view.showDice(rolled);
        }

        if (validPieces.isEmpty()) {
            // Q&A 07 - An empty list passes the turn immediately, even after a 6.
            game.nextTurn();
            phase = TurnPhase.WAITING_FOR_ROLL;
            if (view != null) {
                view.highlightValidPieces(Collections.emptyList());
                view.showRolled(current, rolled);                 // the view shows it once the dice has stopped
                view.showTurn(game.getCurrentPlayer());
            }
        } else {
            phase = TurnPhase.WAITING_FOR_MOVE;
            if (view != null) {
                view.highlightValidPieces(validPieces);
                view.showRolled(current, rolled);
            }
        }

        return rolled;
    }

    // Q&A 01 and Q&A 07 - The view supplies the selected Piece. Before changing
    // the model, enforce the turn phase, the current player's color and GameRules.
    public boolean movePiece(Piece piece) {
        if (phase != TurnPhase.WAITING_FOR_MOVE || game.getStatus() != Game.Status.IN_PROGRESS) {
            return false;
        }

        Player current = game.getCurrentPlayer();
        int dice = game.getDiceValue();
        GameRules rules = game.getRules();

        if (piece.getColor() != current.getColor() || !rules.isValidMove(piece, dice, game.getPlayers())) {
            return false;
        }

        int fromPos = piece.getPosition();
        int toPos;

        // Execute movement
        if (piece.isInBase()) {
            toPos = rules.getStartSquare(piece.getColor());
            piece.deploy(toPos);
        } else {
            int newSteps = piece.getStepsTaken() + dice;
            if (newSteps >= GameRules.TRACK_LENGTH) {
                int homeIndex = newSteps - GameRules.TRACK_LENGTH;
                toPos = GameRules.HOME_POSITION_OFFSET + homeIndex;
                if (homeIndex == GameRules.HOME_LENGTH - 1) {
                    piece.finish(toPos);
                } else {
                    piece.moveTo(toPos, dice);
                }
            } else {
                toPos = (rules.getStartSquare(piece.getColor()) + newSteps) % GameRules.TRACK_LENGTH;
                piece.moveTo(toPos, dice);
            }
        }

        // Q&A 08 - GameRules finds the opponent at the destination. The controller
        // returns that piece to base and includes the capture in the Move record.
        Piece captured = rules.findCapturablePiece(piece, toPos, game.getPlayers());
        boolean didCapture = captured != null;
        if (didCapture) {
            captured.resetToBase();
        }

        // Record move
        Move move = new Move(
                game.getGameId(),
                game.getMoveHistory().size() + 1,
                current.getPlayerId(),
                dice,
                piece.getPieceNumber(),
                fromPos,
                toPos,
                didCapture
        );
        game.recordMove(move);

        // Q&A 01 - The move is already recorded in memory. With a DAO and valid game
        // and player IDs, also pass it to the data access tier. A SQL failure is logged here.
        if (moveDAO != null && game.getGameId() > 0 && current.getPlayerId() > 0) {
            try {
                int moveId = moveDAO.addMove(move);
                System.out.println("[DB] Move #" + move.getMoveNumber() + " saved: move_id=" + moveId);
            } catch (SQLException e) {
                System.err.println("Failed to save move: " + e.getMessage());
            }
        }

        // Q&A 08 - Game assigns ranks. Once it reports FINISHED, the controller
        // saves the completed match and passes the ranked players to the podium.
        Player finishedPlayer = game.checkWinner();

        if (game.getStatus() == Game.Status.FINISHED) {
            phase = TurnPhase.GAME_OVER;
            saveCompletedGame();
            if (view != null) {
                // Method reference: sort players by their finishing rank.
                List<Player> ranked = game.getPlayers().stream()
                        .sorted(Comparator.comparingInt(Player::getFinishingRank))
                        .collect(Collectors.toList());
                view.showGameOver(ranked);
            }
            return true;
        }

        // Q&A 08 - A legal move on a 6 returns to the roll phase for the same player
        // if they are still playing. Otherwise, advance to the next unfinished player.
        if (finishedPlayer == null && game.getDie().grantsExtraTurn()) {
            phase = TurnPhase.WAITING_FOR_ROLL;
            if (view != null) {
                view.showRollAgain(current);
            }
        } else {
            game.nextTurn();
            phase = TurnPhase.WAITING_FOR_ROLL;
            if (view != null) {
                view.showTurn(game.getCurrentPlayer());
            }
        }

        return true;
    }

    private void saveCompletedGame() {
        if (gameDAO == null || game.getGameId() <= 0) return;

        try {
            gameDAO.completeGame(game.getGameId(), game.getPlayers());
            System.out.println("[DB] Game completed and ranks saved: game_id=" + game.getGameId());
        } catch (Exception e) {
            System.err.println("Failed to save completed game: " + e.getMessage());
        }
    }

    public void exitGame() {
        if (game.getStatus() == Game.Status.IN_PROGRESS && gameDAO != null && game.getGameId() > 0) {
            try {
                gameDAO.abandonGame(game.getGameId());
                System.out.println("[DB] Game marked ABANDONED: game_id=" + game.getGameId());
            } catch (SQLException e) {
                System.err.println("Failed to mark game as abandoned: " + e.getMessage());
            }
        }
        phase = TurnPhase.GAME_OVER;
        if (view != null) {
            view.closeWindow();
        }
    }

    public Game getGame() { return game; }
    public TurnPhase getPhase() { return phase; }
}