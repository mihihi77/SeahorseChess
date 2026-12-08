package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Player extends GameEntity {
    // Class constant: all players use the same piece count.
    public static final int PIECES_PER_PLAYER = 4;

    private String username;
    private String name;
    private PlayerColor color;
    private int turnOrder;
    private int finishingRank;
    // Composition and generics: a player owns a list of Piece objects.
    private final List<Piece> pieces = new ArrayList<>();

    // Q&A 04 - Overloaded constructors: the argument list selects a constructor.
    // The three-argument version sets up a match player and initializes their pieces.
    public Player() {
        super();
    }

    public Player(int turnOrder, String name, PlayerColor color) {
        super();
        this.turnOrder = turnOrder;
        this.name = name;
        this.username = name.toLowerCase();
        this.color = color;
        this.finishingRank = 0;
        initPieces();
    }

    public void initPieces() {
        pieces.clear();
        if (color == null) return;
        for (int i = 1; i <= PIECES_PER_PLAYER; i++) {
            pieces.add(new Piece(i, color));
        }
    }

    public boolean hasFinishedAllPieces() {
        if (pieces.isEmpty()) return false;
        for (Piece p : pieces) {
            if (!p.isFinished()) return false;
        }
        return true;
    }

    public int getPlayerId() { return getId(); }
    public void setPlayerId(int playerId) { setId(playerId); }

    // Overriding: Player provides its own implementation of getEntityType().
    @Override
    public String getEntityType() {
        return "Player";
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public PlayerColor getColor() { return color; }
    public void setColor(PlayerColor color) {
        this.color = color;
        if (pieces.isEmpty()) initPieces();
    }

    public int getTurnOrder() { return turnOrder; }
    public void setTurnOrder(int turnOrder) { this.turnOrder = turnOrder; }

    public int getFinishingRank() { return finishingRank; }
    public void setFinishingRank(int finishingRank) { this.finishingRank = finishingRank; }

    // Encapsulation: callers can use the pieces but cannot add or remove them here.
    public List<Piece> getPieces() { return Collections.unmodifiableList(pieces); }
}