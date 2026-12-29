package gr.uniwa.ice.room_booking.model;

public class Room {
    private final int id;
    private final String code;
    private final String name;
    private final RoomType type;
    private final int capacity;

    public Room(int id, String code, String name, RoomType type, int capacity) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.capacity = capacity;
    }

    public int getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public RoomType getType() {
        return type;
    }

    public int getCapacity() {
        return capacity;
    }
}
