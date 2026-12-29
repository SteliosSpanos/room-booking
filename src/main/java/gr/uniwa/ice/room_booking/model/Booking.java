package gr.uniwa.ice.room_booking.model;

import java.time.LocalDate;

public class Booking {
    private final int id;
    private final int roomId;
    private final int userId;
    private final LocalDate date;
    private final int startHour;
    private final int endHour;
    private final int people;
    private final String purpose;
    private final BookingStatus status;

    // Not columns of the bookings table: filled from a JOIN, only for display
    private String roomCode;
    private String username;

    public Booking(int id, int roomId, int userId, LocalDate date, int startHour, int endHour,
                   int people, String purpose, BookingStatus status) {
        this.id = id;
        this.roomId = roomId;
        this.userId = userId;
        this.date = date;
        this.startHour = startHour;
        this.endHour = endHour;
        this.people = people;
        this.purpose = purpose;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public int getRoomId() {
        return roomId;
    }

    public int getUserId() {
        return userId;
    }

    public LocalDate getDate() {
        return date;
    }

    public int getStartHour() {
        return startHour;
    }

    public int getEndHour() {
        return endHour;
    }

    public int getPeople() {
        return people;
    }

    public String getPurpose() {
        return purpose;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}
