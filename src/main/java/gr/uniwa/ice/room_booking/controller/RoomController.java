package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.RoomType;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

@WebServlet("/rooms")
public class RoomController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/rooms.jsp";
    private final RoomRepository rooms = new RoomRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map<String, String> errors = new HashMap<>();

        // null means all types
        RoomType type = null;
        String typeText = param(req, "type");
        if (!typeText.isEmpty()) {
            try {
                type = RoomType.valueOf(typeText);
            } catch (IllegalArgumentException e) {
                errors.put("type", "Invalid type");
            }
        }

        // 0 means no capacity filter
        int minCapacity = 0;
        String capacityText = param(req, "minCapacity");
        if (!capacityText.isEmpty()) {
            try {
                minCapacity = Integer.parseInt(capacityText);
            } catch (NumberFormatException e) {
                errors.put("minCapacity", "Invalid number");
            }

            if (minCapacity < 0) {
                errors.put("minCapacity", "Must be 0 or more");
            }
        }

        try {
            req.setAttribute("rooms", rooms.findAll(type, minCapacity));
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        req.setAttribute("types", RoomType.values());
        req.setAttribute("selectedType", type);
        req.setAttribute("errors", errors);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    private static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value.trim();
    }
}
