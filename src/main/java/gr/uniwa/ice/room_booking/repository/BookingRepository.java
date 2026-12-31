package gr.uniwa.ice.room_booking.repository;

import gr.uniwa.ice.room_booking.model.BookingStatus;
import gr.uniwa.ice.room_booking.model.Booking;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class BookingRepository {
    // Saves one booking for each date, but only if the room is free on all of them
    // Returns the dates that overlap another booking: an empty list means everything was saved
    // The room row is locked so that two requests cannot book the same hours at once
    public List<LocalDate> create(int roomId, int userId, List<LocalDate> dates, LocalTime start, LocalTime end, int people, String purpose) throws SQLException {
        String lock = "SELECT id FROM rooms WHERE id = ? FOR UPDATE"; // Find the row and lock it until the transaction is over
        String overlap = """
                SELECT 1 FROM bookings
                WHERE room_id = ? AND booking_date = ? AND status = 'ACTIVE'
                AND start_time < ? AND ? < end_time""";
        String insert = """
                INSERT INTO bookings (room_id, user_id, booking_date, start_time, end_time, people, purpose)
                VALUES (?, ?, ?, ?, ?, ?, ?)""";
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false); // Everything below belongs to the same transaction
            try (PreparedStatement lockStatement = conn.prepareStatement(lock);
                 PreparedStatement overlapStatement = conn.prepareStatement(overlap);
                 PreparedStatement insertStatement = conn.prepareStatement(insert)) {
                lockStatement.setInt(1, roomId);
                try (ResultSet lockRs = lockStatement.executeQuery()) {
                    if (!lockRs.next()) {
                        throw new SQLException("Room not found: " + roomId);
                    }
                }

                List<LocalDate> conflicts = new ArrayList<>();
                for (LocalDate date : dates) {
                    overlapStatement.setInt(1, roomId);
                    overlapStatement.setObject(2, date, Types.DATE);
                    overlapStatement.setObject(3, end);
                    overlapStatement.setObject(4, start);
                    try (ResultSet rs = overlapStatement.executeQuery()) {
                        if (rs.next()) {
                            conflicts.add(date);
                        }
                    }
                }
                if (!conflicts.isEmpty()) {
                    conn.rollback();
                    return conflicts;
                }

                for (LocalDate date : dates) {
                    insertStatement.setInt(1, roomId);
                    insertStatement.setInt(2, userId);
                    insertStatement.setObject(3, date, Types.DATE);
                    insertStatement.setObject(4, start);
                    insertStatement.setObject(5, end);
                    insertStatement.setInt(6, people);
                    insertStatement.setString(7, purpose);
                    insertStatement.executeUpdate();
                }
                conn.commit();
                return conflicts;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public List<Booking> findByUser(int userId) throws SQLException {
        String sql = """
                SELECT b.id, b.room_id, b.user_id, b.booking_date, b.start_time, b.end_time, b.people, b.purpose, b.status, r.code, u.username
                FROM bookings b
                JOIN rooms r ON r.id = b.room_id
                JOIN users u ON u.id = b.user_id
                WHERE b.user_id = ?
                ORDER BY b.booking_date, b.start_time""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, userId);
            return readList(statement);
        }
    }

    // For the admin page. A null date or roomId means no filter on it
    public List<Booking> findAll(LocalDate date, Integer roomId) throws SQLException {
        String sql = """
                SELECT b.id, b.room_id, b.user_id, b.booking_date, b.start_time, b.end_time, b.people, b.purpose, b.status, r.code, u.username
                FROM bookings b
                JOIN rooms r ON r.id = b.room_id
                JOIN users u ON u.id = b.user_id
                WHERE (? IS NULL OR b.booking_date = ?)
                AND (? IS NULL OR b.room_id = ?)
                ORDER BY b.booking_date, b.start_time, r.code""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setObject(1, date, Types.DATE);
            statement.setObject(2, date, Types.DATE);
            statement.setObject(3, roomId, Types.INTEGER);
            statement.setObject(4, roomId, Types.INTEGER);
            return readList(statement);
        }
    }

    // Used by the public API: send out only start and end times, never the other fields
    public List<Booking> findActiveByRoomAndDate(int roomId, LocalDate date) throws SQLException {
        String sql = """
                SELECT b.id, b.room_id, b.user_id, b.booking_date, b.start_time, b.end_time, b.people, b.purpose, b.status, r.code, u.username
                FROM bookings b
                JOIN rooms r ON r.id = b.room_id
                JOIN users u ON u.id = b.user_id
                WHERE b.room_id = ? AND b.booking_date = ? AND b.status = 'ACTIVE'
                ORDER BY b.start_time""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, roomId);
            statement.setObject(2, date, Types.DATE);
            return readList(statement);
        }
    }

    // True if an upcoming or running booking of the room has more than this many people
    public boolean hasActiveBookingWithMorePeople(int roomId, int people, LocalDate today, LocalTime now) throws SQLException {
        String sql = """
                SELECT 1 FROM bookings
                WHERE room_id = ? AND status = 'ACTIVE' AND people > ?
                AND (booking_date > ? OR (booking_date = ? AND end_time > ?))""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, roomId);
            statement.setInt(2, people);
            statement.setObject(3, today, Types.DATE);
            statement.setObject(4, today, Types.DATE);
            statement.setObject(5, now);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Cancels a booking that has not ended yet, only if it belongs to this user
    public boolean cancel(int bookingId, int userId, LocalDate today, LocalTime now) throws SQLException {
        String sql = """
                UPDATE bookings SET status = 'CANCELLED'
                WHERE id = ? AND user_id = ? AND status = 'ACTIVE'
                AND (booking_date > ? OR (booking_date = ? AND end_time > ?))""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, bookingId);
            statement.setInt(2, userId);
            statement.setObject(3, today, Types.DATE);
            statement.setObject(4, today, Types.DATE);
            statement.setObject(5, now);
            return statement.executeUpdate() == 1;
        }
    }

    // For the admin. Cancels any active booking
    public boolean cancelAsAdmin(int bookingId) throws SQLException {
        String sql = "UPDATE bookings SET status = 'CANCELLED' WHERE id = ? AND status = 'ACTIVE'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, bookingId);
            return statement.executeUpdate() == 1;
        }
    }

    private List<Booking> readList(PreparedStatement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery()) {
            List<Booking> bookings = new ArrayList<>();
            while (rs.next()) {
                bookings.add(map(rs));
            }
            return bookings;
        }
    }

    private Booking map(ResultSet rs) throws SQLException {
        Booking booking = new Booking(
                rs.getInt("id"),
                rs.getInt("room_id"),
                rs.getInt("user_id"),
                rs.getObject("booking_date", LocalDate.class),
                rs.getObject("start_time", LocalTime.class),
                rs.getObject("end_time", LocalTime.class),
                rs.getInt("people"),
                rs.getString("purpose"),
                BookingStatus.valueOf(rs.getString("status")));

        booking.setRoomCode(rs.getString("code"));
        booking.setUsername(rs.getString("username"));
        return booking;
    }
}
