package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.Room;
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

        LocalDate date = null;
        String dateText = param(req, "date");
        if (!dateText.isEmpty()) {
            try {
                date = LocalDate.parse(dateText);
                // Same limits as the API: MySQL DATE holds years 1000-9999
                if (date.getYear() < 1000 || date.getYear() > 9999) {
                    date = null;
                    errors.put("date", "Invalid date");
                }
            } catch (DateTimeParseException e) {
                errors.put("date", "Invalid date");
            }
        }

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
        int id;
        try {
            id = Integer.parseInt(param(req, "id"));
        } catch (NumberFormatException e) {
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

    private static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value.trim();
    }
}
