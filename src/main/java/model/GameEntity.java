package model;

// Abstract class: shares ID handling and requires subclasses to define their type.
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

    public abstract String getEntityType();
}
