package gr.uniwa.ice.room_booking.resource;

import com.fasterxml.jackson.annotation.JsonFormat;
import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.RoomType;
import gr.uniwa.ice.room_booking.model.RoomState;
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
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;

// MediaType.APPLICATION_JSON means that these methods return application/json
// Sets Content-Type header and tells Jersey to use Jackson
@Path("/rooms")
@Produces(MediaType.APPLICATION_JSON)
public class RoomResource {
    private static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
    private static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
    private static final String TIME_PATTERN = "HH:mm";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern(TIME_PATTERN)
            .withResolverStyle(ResolverStyle.STRICT); // otherwise 24:00 is read as 00:00
    private final RoomRepository rooms = new RoomRepository();
    private final BookingRepository bookings = new BookingRepository();

    // Without @JsonFormat, Jackson would write the seconds too ("10:30:00")
    public record BookedHours(@JsonFormat(pattern = TIME_PATTERN) LocalTime start,
                              @JsonFormat(pattern = TIME_PATTERN) LocalTime end) {}

    public record RoomStatus(int roomId, String code, LocalDate date,
                             @JsonFormat(pattern = TIME_PATTERN) LocalTime time, RoomState state,
                             @JsonFormat(pattern = TIME_PATTERN) LocalTime until) {}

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
        LocalTime from = parseTime(start, "start");
        LocalTime to = parseTime(end, "end");
        if (!to.isAfter(from)) {
            throw badRequest("end must be after start");
        }

        if (from.isBefore(OPENING_TIME) || to.isAfter(CLOSING_TIME)) {
            throw badRequest("The building is open from 08:00 to 21:00");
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
                .map(b -> new BookedHours(b.getStart(), b.getEnd()))
                .toList();
    }

    @GET
    @Path("/{id}/status")
    public RoomStatus status(@PathParam("id") String id,
                             @QueryParam("date") String date,
                             @QueryParam("time") String time) throws SQLException {
        Room room = findRoom(id);

        LocalDate day;
        LocalTime at;
        if (date == null && time == null) {
            LocalDateTime now = LocalDateTime.now();
            day = now.toLocalDate();
            at = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES);
        } else {
            // If only one of the two is given, parsing the missing one gives 400
            day = parseDate(date);
            at = parseTime(time, "time");
        }

        RoomState state = RoomState.CLOSED;
        LocalTime until = null;
        if (!at.isBefore(OPENING_TIME) && at.isBefore(CLOSING_TIME)) {
            state = RoomState.FREE;
            until = CLOSING_TIME;

            for (Booking b : bookings.findActiveByRoomAndDate(room.getId(), day)) {
                if (!b.getStart().isAfter(at) && at.isBefore(b.getEnd())) {
                    state = RoomState.BUSY;
                    until = b.getEnd();
                } else if (state == RoomState.BUSY && b.getStart().equals(until)) {
                    until = b.getEnd();
                } else if (state == RoomState.FREE && b.getStart().isAfter(at)) {
                    until = b.getStart();
                    break;
                }
            }
        }
        return new RoomStatus(room.getId(), room.getCode(), day, at, state, until);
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

    private static LocalTime parseTime(String text, String name) {
        if (text == null) {
            throw badRequest("Missing " + name);
        }

        try {
            return LocalTime.parse(text, TIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw badRequest("Invalid " + name);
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
