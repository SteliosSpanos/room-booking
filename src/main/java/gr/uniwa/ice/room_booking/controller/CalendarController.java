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
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.Map;

@WebServlet("/rooms/calendar")
public class CalendarController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/calendar.jsp";
    private static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
    private static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
    private static final int ROW_MINUTES = 15;
    private static final int DAYS_PER_WEEK = 7;
    private final BookingRepository bookings = new BookingRepository();
    private final RoomRepository rooms = new RoomRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map<String, String> errors = new HashMap<>();

        // Without a date we show the current week
        LocalDate date = LocalDate.now();
        String dateText = param(req, "date");
        if (!dateText.isEmpty()) {
            LocalDate typed = parseDate(dateText);
            if (typed == null) {
                errors.put("date", "Invalid date");
            } else {
                date = typed;
            }
        }
        LocalDate monday = date.with(DayOfWeek.MONDAY);

        String roomIdText = param(req, "roomId");
        Integer roomId = parseInt(roomIdText);
        if (!roomIdText.isEmpty() && roomId == null) {
            errors.put("roomId", "Invalid room");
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
        Map<LocalTime, boolean[]> grid = new TreeMap<>();
        for (LocalTime time = OPENING_TIME; time.isBefore(CLOSING_TIME); time = time.plusMinutes(ROW_MINUTES)) {
            grid.put(time, new boolean[DAYS_PER_WEEK]);
        }

        List<LocalDate> days = new ArrayList<>();
        for (int i = 0; i < DAYS_PER_WEEK; i++) {
            LocalDate day = monday.plusDays(i);
            days.add(day);
            for (Booking b : bookings.findActiveByRoomAndDate(roomId, day)) {
                for (Map.Entry<LocalTime, boolean[]> row : grid.entrySet()) {
                    LocalTime time = row.getKey();
                    if (b.getStart().isBefore(time.plusMinutes(ROW_MINUTES)) && time.isBefore(b.getEnd())) {
                        row.getValue()[i] = true;
                    }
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

    private static Integer parseInt(String text) {
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate parseDate(String text) {
        try {
            LocalDate date = LocalDate.parse(text);
            return date.getYear() < 2000 || date.getYear() > 2100 ? null : date;
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
