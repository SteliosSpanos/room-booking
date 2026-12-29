package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// GET shows the form, POST cheks and saves the booking
@WebServlet("/bookings/new")
public class BookingController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/booking-form.jsp";
    private static final int OPENING_HOUR = 8;
    private static final int CLOSING_HOUR = 21;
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
        // Numbers so that the JSP can keep the chosen <option> selected
        req.setAttribute("selectedRoomId", parseInt(param(req, "roomId")));
        req.setAttribute("selectedStart", parseInt(param(req, "start")));
        req.setAttribute("selectedEnd", parseInt(param(req, "end")));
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

        Integer start = parseInt(param(req, "start"));
        if (start == null) {
            errors.put("start", "Choose a start hour");
        }

        Integer end = parseInt(param(req, "end"));
        if (end == null) {
            errors.put("end", "Choose an end hour");
        }

        Integer people = parseInt(param(req, "people"));
        if (people == null || people <= 0) {
            errors.put("people", "A whole number greater than 0");
        }

        String purpose = param(req, "purpose");
        if (purpose.isEmpty() || purpose.length() > 255) {
            errors.put("purpose", "Required, at most 255 characters");
        }

        if (errors.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            LocalDate today = now.toLocalDate();

            if (start < OPENING_HOUR || start >= CLOSING_HOUR) {
                errors.put("start", "The building is open from 8 to 21");
            } else if (end > CLOSING_HOUR) {
                errors.put("end", "The building is open from 8 to 21");
            } else if (end <= start) {
                errors.put("end", "Must be after the start hour");
            } else if (date.isBefore(today)) {
                errors.put("date", "The date is in the past");
            } else if (date.isEqual(today) && start <= now.getHour()) {
                errors.put("start", "This hour has already started");
            } else if (people > room.get().getCapacity()) {
                errors.put("people", "The room holds " + room.get().getCapacity() + " people");
            } else {
                // We get the user from the session (we can't book for some other user id)
                User user = (User) req.getSession().getAttribute("user");
                if (!bookings.create(roomId, user.getId(), date, start, end, people, purpose)) {
                    errors.put("start", "The room is already booked during these hours");
                }
            }
        }

        if (!errors.isEmpty()) {
            showForm(req, resp, errors);
            return;
        }

        req.getSession().setAttribute("flash", "Booking saved.");
        resp.sendRedirect(req.getContextPath() + "/bookings");
    }

    private static LocalDate parseDate(String text) {
        try {
            LocalDate date = LocalDate.parse(text);
            return date.getYear() > 9999 ? null : date;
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
}
