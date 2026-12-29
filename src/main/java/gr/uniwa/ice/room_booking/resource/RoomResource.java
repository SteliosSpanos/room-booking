package gr.uniwa.ice.room_booking.resource;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.RoomType;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Path("/rooms")
@Produces(MediaType.APPLICATION_JSON)
public class RoomResource {
    private static final int OPENING_HOUR = 8;
    private static final int CLOSING_HOUR = 21;
    private final RoomRepository rooms = new RoomRepository();
    private final BookingRepository bookings = new BookingRepository();

    public record BookedHours(int start, int end) {}

    public record RoomStatus(int roomId, String code, LocalDate date, int hour, String state, Integer until) {}

    @GET
    public List<Room> list(@QueryParam("type") String type,
                           @QueryParam("minCapacity") String minCapacity) throws SQLException {
        return rooms.findAll(parseType(type), parseCapacity(minCapacity));
    }

    @GET
    @Path("/available")
    public List<Room> available(@QueryParam("date") String date,
                                @QueryParam("start") String start,
                                @QueryParam("end") String end,
                                @QueryParam("capacity") String capacity) throws SQLException {
        LocalDate day = parseDate(date);
        int from = parseInt(start, "start");
        int to = parseInt(end, "end");
        if (to <= from) {
            throw badRequest("end must be after start");
        }

        if (from < OPENING_HOUR || to > CLOSING_HOUR) {
            throw badRequest("The building is open from 8 to 21");
        }

        return rooms.findAvailable(day, from, to, parseCapacity(capacity));
    }

    @GET
    @Path("/{id}")
    public Room get(@PathParam("id") String id) throws SQLException {
        return findRoom(id);
    }

    @GET
    @Path("/{id}/bookings")
    public List<BookedHours> bookedHours(@PathParam("id") String id,
                                         @QueryParam("date") String date) throws SQLException {
        Room room = findRoom(id);
        return bookings.findActiveByRoomAndDate(room.getId(), parseDate(date)).stream()
                .map(b -> new BookedHours(b.getStartHour(), b.getEndHour()))
                .toList();
    }

    @GET
    @Path("/{id}/status")
    public RoomStatus status(@PathParam("id") String id,
                             @QueryParam("date") String date,
                             @QueryParam("hour") String hour) throws SQLException {
        Room room = findRoom(id);

        LocalDate day;
        int time;
        if (date == null && hour == null) {
            LocalDateTime now = LocalDateTime.now();
            day = now.toLocalDate();
            time = now.getHour();
        } else {
            // If only one of the two is given, parsing the missing one gives 400
            day = parseDate(date);
            time = parseInt(hour, "hour");
            if (time < 0 || time > 23) {
                throw badRequest("Invalid hour");
            }
        }

        String state = "CLOSED";
        Integer until = null;
        if (time >= OPENING_HOUR && time < CLOSING_HOUR) {
            state = "FREE";
            until = CLOSING_HOUR;

            for (Booking b : bookings.findActiveByRoomAndDate(room.getId(), day)) {
                if (b.getStartHour() <= time && time < b.getEndHour()) {
                    state = "BUSY";
                    until = b.getEndHour();
                } else if (state.equals("BUSY") && b.getStartHour() == until) {
                    until = b.getEndHour();
                } else if (state.equals("FREE") && b.getStartHour() > time) {
                    until = b.getStartHour();
                    break;
                }
            }
        }
        return new RoomStatus(room.getId(), room.getCode(), day, time, state, until);
    }

    private Room findRoom(String id) throws SQLException {
        return rooms.findById(parseInt(id, "id")).orElseThrow(() -> new WebApplicationException("Room not found", 404));
    }

    private static WebApplicationException badRequest(String message) {
        return new WebApplicationException(message, 400);
    }

    private static int parseInt(String text, String name) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw badRequest("Missing or invalid " + name);
        }
    }

    private static LocalDate parseDate(String text) {
        if (text == null) {
            throw badRequest("Missing date");
        }

        try {
            LocalDate date = LocalDate.parse(text);
            if (date.getYear() < 1000 || date.getYear() > 9999) {
                throw badRequest("Invalid date");
            }
            return date;
        } catch (DateTimeParseException e) {
            throw badRequest("Invalid date");
        }
    }

    private static RoomType parseType(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }

        try {
            return RoomType.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw badRequest("Invalid type");
        }
    }

    private static int parseCapacity(String text) {
        if (text == null || text.isEmpty()) {
            return 0; // 0 means no filter
        }

        int capacity = parseInt(text, "capacity");
        if (capacity < 0) {
            throw badRequest("Capacity must be 0 or more");
        }
        return capacity;
    }
}
