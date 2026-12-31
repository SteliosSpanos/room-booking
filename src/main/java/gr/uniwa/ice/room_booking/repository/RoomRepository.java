package gr.uniwa.ice.room_booking.repository;

import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.RoomType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RoomRepository {
    // A null type means all types
    // A minCapacity of 0 means no capacity filter
    public List<Room> findAll(RoomType type, int minCapacity) throws SQLException {
        String sql = """
                SELECT id, code, name, type, capacity FROM rooms
                WHERE (? IS NULL OR type = ?) AND capacity >= ?
                ORDER BY code""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            String typeName = type == null ? null : type.name();
            statement.setString(1, typeName);
            statement.setString(2, typeName);
            statement.setInt(3, minCapacity);
            return readList(statement);
        }
    }

    public Optional<Room> findById(int id) throws SQLException {
        String sql = "SELECT id, code, name, type, capacity FROM rooms WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(map(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Room> findAvailable(LocalDate date, LocalTime start, LocalTime end, int minCapacity) throws SQLException {
        String sql = """
                SELECT r.id, r.code, r.name, r.type, r.capacity FROM rooms r
                WHERE r.capacity >= ?
                AND NOT EXISTS (SELECT 1 FROM bookings b
                                WHERE b.room_id = r.id AND b.booking_date = ?
                                AND b.status = 'ACTIVE'
                                AND b.start_time < ? AND ? < b.end_time)
                ORDER BY r.code""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, minCapacity);
            statement.setObject(2, date, Types.DATE);
            statement.setObject(3, end);
            statement.setObject(4, start);
            return readList(statement);
        }
    }

    public boolean create(String code, String name, RoomType type, int capacity) throws SQLException {
        String sql = "INSERT INTO rooms (code, name, type, capacity) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setString(1, code);
            statement.setString(2, name);
            statement.setString(3, type.name());
            statement.setInt(4, capacity);
            statement.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false;
        }
    }

    public boolean update(Room room) throws SQLException {
        String sql = "UPDATE rooms SET code = ?, name = ?, type = ?, capacity = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setString(1, room.getCode());
            statement.setString(2, room.getName());
            statement.setString(3, room.getType().name());
            statement.setInt(4, room.getCapacity());
            statement.setInt(5, room.getId());
            return statement.executeUpdate() == 1;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false;
        }
    }

    // True if an upcoming or running booking of the room has more people than the given capacity
    public boolean hasBookingOver(int id, int capacity, LocalDate today, LocalTime now) throws SQLException {
        String sql = """
                SELECT 1 FROM bookings
                WHERE room_id = ? AND status = 'ACTIVE' AND people > ?
                AND (booking_date > ? OR (booking_date = ? AND end_time > ?))""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, id);
            statement.setInt(2, capacity);
            statement.setObject(3, today, Types.DATE);
            statement.setObject(4, today, Types.DATE);
            statement.setObject(5, now);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Deletes the room only if it has no upcoming active booking
    public boolean delete(int id, LocalDate today, LocalTime now) throws SQLException {
        String sql = """
                DELETE FROM rooms
                WHERE id = ?
                AND NOT EXISTS (SELECT 1 FROM bookings
                                WHERE room_id = ? AND status = 'ACTIVE'
                                AND (booking_date > ? OR (booking_date = ? AND end_time > ?)))""";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, id);
            statement.setInt(2, id);
            statement.setObject(3, today, Types.DATE);
            statement.setObject(4, today, Types.DATE);
            statement.setObject(5, now);
            return statement.executeUpdate() == 1;
        }
    }

    private List<Room> readList(PreparedStatement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery()) {
            List<Room> rooms = new ArrayList<>();
            while (rs.next()) {
                rooms.add(map(rs));
            }
            return rooms;
        }
    }

    private Room map(ResultSet rs) throws SQLException {
        return new Room(
                rs.getInt("id"),
                rs.getString("code"),
                rs.getString("name"),
                RoomType.valueOf(rs.getString("type")),
                rs.getInt("capacity"));
    }
}
