package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.repository.BookingRepository;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

@WebServlet("/admin/bookings")
public class AdminBookingController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/admin-bookings.jsp";
    private final BookingRepository bookings = new BookingRepository();
    private final RoomRepository rooms = new RoomRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map<String, String> errors = new HashMap<>();
        LocalDate date = parseDate(param(req, "date"), errors);
        Integer roomId = parseRoomId(param(req, "roomId"), errors);

        try {
            req.setAttribute("bookings", bookings.findAll(date, roomId));
            req.setAttribute("rooms", rooms.findAll(null, 0));
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        req.setAttribute("selectedRoomId", roomId);
        req.setAttribute("errors", errors);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    // Cancels any user's booking
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Integer id = parseInt(param(req, "id"));
        if (id == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try {
            if (bookings.cancelAsAdmin(id)) {
                req.getSession().setAttribute("flash", "Booking cancelled.");
            } else {
                req.getSession().setAttribute("flashError", "Booking not found or already cancelled.");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        resp.sendRedirect(req.getContextPath() + "/admin/bookings");
    }

    private static LocalDate parseDate(String text, Map<String, String> errors) {
        if (text.isEmpty()) {
            return null;
        }

        try {
            LocalDate date = LocalDate.parse(text);
            if (date.getYear() < 1000 || date.getYear() > 9999) {
                errors.put("date", "Invalid date");
                return null;
            }
            return date;
        } catch (DateTimeParseException e) {
            errors.put("date", "Invalid date");
            return null;
        }
    }

    private static Integer parseRoomId(String text, Map<String, String> errors) {
        if (text.isEmpty()) {
            return null;
        }

        Integer roomId = parseInt(text);
        if (roomId == null) {
            errors.put("roomId", "Invalid room");
        }
        return roomId;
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
