package view;

import controller.GameController;
import model.Game;
import model.GameRules;
import model.Piece;
import model.Player;
import model.PlayerColor;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;

public class GameOverTest {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {

            Player p1 = new Player(0, "Player 1", PlayerColor.GREEN);
            Player p2 = new Player(1, "Player 2", PlayerColor.RED);
            Player p3 = new Player(2, "Player 3", PlayerColor.BLUE);

            List<Player> players = new ArrayList<>();

            players.add(p1);
            players.add(p2);
            players.add(p3);

            int finishPosition = GameRules.HOME_POSITION_OFFSET
                    + GameRules.HOME_LENGTH - 1;

            int almostFinishPosition = finishPosition - 1;

            int almostFinishSteps = GameRules.TRACK_LENGTH
                    + GameRules.HOME_LENGTH - 2;

            for (Piece piece : p1.getPieces()) {
                piece.finish(finishPosition);
            }

            for (int i = 0; i < 3; i++) {
                p2.getPieces().get(i).finish(finishPosition);
                p3.getPieces().get(i).finish(finishPosition);
            }

            Piece lastPiece = p2.getPieces().get(3);

            lastPiece.moveTo(
                    almostFinishPosition,
                    almostFinishSteps
            );

            GameView view = new GameView(new ArrayList<>());

            GameController controller =
                    new GameController(players, view);

            controller.startGame();

            Game game = controller.getGame();

            game.checkWinner();
            game.nextTurn();

            view.updateBoard(game.getPlayers());
            view.showTurn(game.getCurrentPlayer());

            System.out.println("===== NEAR-END GAME TEST =====");
            System.out.println("Player 1: Rank 1");
            System.out.println("Player 2: One square left");
            System.out.println("Player 3: Not finished");
            System.out.println("Roll 1 to finish the game.");
        });
    }
}