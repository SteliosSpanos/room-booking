package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import jakarta.annotation.Nullable;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// GET shows the form, POST cheks and saves the booking
@WebServlet("/bookings/new")
public class BookingController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/booking-form.jsp";
    private static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
    private static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
    private static final int MAX_WEEKS = 12;
    private final BookingRepository bookings = new BookingRepository();
    private final RoomRepository rooms = new RoomRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            showForm(req, resp, new HashMap<>());
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            save(req, resp);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, Map<String, String> errors) throws ServletException, IOException, SQLException {
        req.setAttribute("rooms", rooms.findAll(null, 0));
        // A number so that the JSP can keep the chosen <option> selected
        req.setAttribute("selectedRoomId", parseInt(param(req, "roomId")));
        req.setAttribute("errors", errors);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        Map<String, String> errors = new HashMap<>();

        Integer roomId = parseInt(param(req, "roomId"));
        Optional<Room> room = roomId == null ? Optional.empty() : rooms.findById(roomId);
        if (room.isEmpty()) {
            errors.put("roomId", "Choose a room");
        }

        LocalDate date = parseDate(param(req, "date"));
        if (date == null) {
            errors.put("date", "Choose a date");
        }

        LocalTime start = parseTime(param(req, "start"));
        if (start == null) {
            errors.put("start", "Choose a start time");
        }

        LocalTime end = parseTime(param(req, "end"));
        if (end == null) {
            errors.put("end", "Choose an end time");
        }

        Integer people = parseInt(param(req, "people"));
        if (people == null || people <= 0) {
            errors.put("people", "A whole number greater than 0");
        }

        String purpose = param(req, "purpose");
        if (purpose.isEmpty() || purpose.length() > 255) {
            errors.put("purpose", "Required, at most 255 characters");
        }

        // How many weeks in a row, same day and time. 1 is a single booking
        Integer weeks = parseInt(param(req, "weeks"));
        if (weeks == null || weeks < 1 || weeks > MAX_WEEKS) {
            errors.put("weeks", "A whole number from 1 to " + MAX_WEEKS);
        }

        if (errors.isEmpty()) {
            checkRules(date, start, end, people, weeks, room.get(), errors);
        }

        // Last check, is the room free
        if (errors.isEmpty()) {
            User user = (User) req.getSession().getAttribute("user");
            List<LocalDate> dates = new ArrayList<>();
            for (int i = 0; i < weeks; i++) {
                dates.add(date.plusWeeks(i));
            }

            List<LocalDate> conflicts = bookings.create(roomId, user.getId(), dates, start, end, people, purpose);
            if (!conflicts.isEmpty()) {
                errors.put("start", "The room is already booked during these hours on " +
                        conflicts.stream()
                                .map(LocalDate::toString)
                                .collect(Collectors.joining(", "))
                );
            }
        }

        if (!errors.isEmpty()) {
            showForm(req, resp, errors);
            return;
        }

        req.getSession().setAttribute("flash", weeks == 1 ? "Booking saved." : weeks + " bookings saved.");
        resp.sendRedirect(req.getContextPath() + "/bookings");
    }

    private static void checkRules(LocalDate date, LocalTime start, LocalTime end, int people, int weeks, Room room, Map<String, String> errors) {
        LocalDateTime now = LocalDateTime.now();
        if (start.isBefore(OPENING_TIME) || !start.isBefore(CLOSING_TIME)) {
            errors.put("start", "The building is open from 8:00 to 21:00");
            return;
        }
        if (end.isAfter(CLOSING_TIME)) {
            errors.put("end", "The building is open from 8:00 to 21:00");
            return;
        }
        if (!isQuarterHour(start)) {
            errors.put("start", "Use steps of 15 minutes");
            return;
        }
        if (!isQuarterHour(end)) {
            errors.put("end", "Use steps of 15 minutes");
            return;
        }
        if (!end.isAfter(start)) {
            errors.put("end", "Must be after start time");
            return;
        }
        if (date.isBefore(now.toLocalDate())) {
            errors.put("date", "The date is in the past");
            return;
        }
        if (date.plusWeeks(weeks - 1).getYear() > 9999) {
            errors.put("date", "Invalid date");
            return;
        }
        if (LocalDateTime.of(date, start).isBefore(now)) {
            errors.put("start", "This time has already started");
            return;
        }
        if (people > room.getCapacity()) {
            errors.put("people", "The room holds " + room.getCapacity() + " people");
        }
    }

    private static LocalDate parseDate(String text) {
        try {
            LocalDate date = LocalDate.parse(text);
            return date.getYear() > 9999 ? null : date;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Integer parseInt(String text) {
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value.trim();
    }

    private static boolean isQuarterHour(LocalTime time) {
        return time.getMinute() % 15 == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}
