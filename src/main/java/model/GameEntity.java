package model;

// Q&A 04 - Abstraction: the base class shares ID handling and cannot be instantiated.
// Player, Piece, Game and Move inherit the ID methods and implement getEntityType().
public abstract class GameEntity {
    private int id;

    // Constructor overloading: subclasses can supply an ID or start at zero.
    protected GameEntity() {
        this.id = 0;
    }

    protected GameEntity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    // Java dispatches this call to the override on the actual object at runtime.
    public abstract String getEntityType();
}
