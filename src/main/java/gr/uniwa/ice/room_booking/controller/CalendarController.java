package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.Map;

@WebServlet("/rooms/calendar")
public class CalendarController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/calendar.jsp";
    private static final int OPENING_HOUR = 8;
    private static final int CLOSING_HOUR = 21;
    private final BookingRepository bookings = new BookingRepository();
    private final RoomRepository rooms = new RoomRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map<String, String> errors = new HashMap<>();

        // Without a date we show the current week
        LocalDate date = LocalDate.now();
        String dateText = param(req, "date");
        if (!dateText.isEmpty()) {
            try {
                LocalDate typed = LocalDate.parse(dateText);
                if (typed.getYear() < 2000 || typed.getYear() > 2100) {
                    errors.put("date", "Invalid date");
                } else {
                    date = typed;
                }
            } catch (DateTimeParseException e) {
                errors.put("date", "Invalid date");
            }
        }
        LocalDate monday = date.with(DayOfWeek.MONDAY);

        Integer roomId = null;
        String roomIdText = param(req, "roomId");
        if (!roomIdText.isEmpty()) {
            try {
                roomId = Integer.valueOf(roomIdText);
            } catch (NumberFormatException e) {
                errors.put("roomId", "Invalid room");
            }
        }

        try {
            req.setAttribute("rooms", rooms.findAll(null, 0));

            if (roomId != null) {
                if (rooms.findById(roomId).isEmpty()) {
                    errors.put("roomId", "Room not found");
                } else {
                    fillGrid(req, roomId, monday);
                }
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        req.setAttribute("selectedRoomId", roomId);
        req.setAttribute("monday", monday);
        req.setAttribute("previousWeek", monday.minusWeeks(1));
        req.setAttribute("nextWeek", monday.plusWeeks(1));
        req.setAttribute("errors", errors);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    private void fillGrid(HttpServletRequest req, int roomId, LocalDate monday) throws SQLException {
        Map<Integer, boolean[]> grid = new TreeMap<>();
        for (int hour = OPENING_HOUR; hour < CLOSING_HOUR; hour++) {
            grid.put(hour, new boolean[7]);
        }

        List<LocalDate> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            days.add(day);
            for (Booking b : bookings.findActiveByRoomAndDate(roomId, day)) {
                for (int hour = b.getStartHour(); hour < b.getEndHour(); hour++) {
                    grid.get(hour)[i] = true;
                }
            }
        }

        req.setAttribute("days", days);
        req.setAttribute("grid", grid);
    }

    private static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value.trim();
    }
}
