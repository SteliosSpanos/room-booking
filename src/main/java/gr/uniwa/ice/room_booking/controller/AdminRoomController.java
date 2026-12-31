package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Room;
import gr.uniwa.ice.room_booking.model.RoomType;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import gr.uniwa.ice.room_booking.repository.RoomRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// - /admin/rooms: list rooms. GET only.
// - /admin/rooms/form: add and edit rooms.
// - /admin/rooms/delete: delete room. POST only. Refuses if it has upcoming bookings
@WebServlet({"/admin/rooms", "/admin/rooms/form", "/admin/rooms/delete"})
public class AdminRoomController extends HttpServlet {
    private static final String LIST_VIEW = "/WEB-INF/views/admin-rooms.jsp";
    private static final String FORM_VIEW = "/WEB-INF/views/admin-room-form.jsp";
    private final RoomRepository rooms = new RoomRepository();
    private final BookingRepository bookings = new BookingRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/rooms" -> {
                    req.setAttribute("rooms", rooms.findAll(null, 0));
                    req.getRequestDispatcher(LIST_VIEW).forward(req, resp);
                }
                case "/admin/rooms/form" -> showForm(req, resp);
                default -> resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/rooms/form" -> save(req, resp);
                case "/admin/rooms/delete" -> delete(req, resp);
                default -> resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String idText = param(req, "id");
        Integer id = parseInt(idText);
        // If id text is empty then that means we create a new room
        // If id is not empty but parseInt return null then that means that someone sent garbage
        if (!idText.isEmpty() && id == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String code = param(req, "code");
        String name = param(req, "name");
        RoomType type = parseType(param(req, "type"));
        Integer capacity = parseInt(param(req, "capacity"));

        Map<String, String> errors = validate(code, name, type, capacity);
        if (errors.isEmpty() && id != null && isCapacityTooLowForBookings(id, capacity)) {
            errors.put("capacity", "An upcoming booking has more people than this");
        }

        if (errors.isEmpty()) {
            if (id == null) {
                if (!rooms.create(code, name, type, capacity)) {
                    errors.put("code", "Code already exists");
                }
            } else if (!rooms.update(new Room(id, code, name, type, capacity))) {
                if (rooms.findById(id).isEmpty()) {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                errors.put("code", "Code already exists");
            }
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            forwardToForm(req, resp);
            return;
        }

        req.getSession().setAttribute("flash", "Room saved.");
        resp.sendRedirect(req.getContextPath() + "/admin/rooms"); // Post/Redirect/Get
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        Integer id = parseInt(param(req, "id"));
        if (id == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        if (rooms.delete(id, now.toLocalDate(), now.toLocalTime().truncatedTo(ChronoUnit.MINUTES))) {
            req.getSession().setAttribute("flash", "Room deleted.");
        } else if (rooms.findById(id).isPresent()) {
            req.getSession().setAttribute("flashError", "The room has upcoming bookings and cannot be deleted.");
        } else {
            req.getSession().setAttribute("flashError", "Room not found.");
        }
        resp.sendRedirect(req.getContextPath() + "/admin/rooms");
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String idText = req.getParameter("id");
        if (idText != null && !idText.isBlank()) {
            Integer id = parseInt(idText);
            Optional<Room> room = id == null ? Optional.empty() : rooms.findById(id);
            if (room.isEmpty()) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            req.setAttribute("room", room.get());
        }
        forwardToForm(req, resp);
    }

    private void forwardToForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // For the <select> of the room type in the JSP
        req.setAttribute("types", RoomType.values());
        req.getRequestDispatcher(FORM_VIEW).forward(req, resp);
    }

    // True if the edit lowers the capacity below the people of a booking that has not ended
    // Other edits are allowed even if a booking is already over the capacity
    private boolean isCapacityTooLowForBookings(int id, int newCapacity) throws SQLException {
        Optional<Room> current = rooms.findById(id);
        if (current.isEmpty() || newCapacity >= current.get().getCapacity()) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return bookings.hasActiveBookingWithMorePeople(id, newCapacity, now.toLocalDate(), now.toLocalTime().truncatedTo(ChronoUnit.MINUTES));
    }

    private static Map<String, String> validate(String code, String name, RoomType type, Integer capacity) {
        Map<String, String> errors = new HashMap<>();
        if (code.isEmpty() || code.length() > 20) {
            errors.put("code", "Required, at most 20 characters");
        }
        if (name.isEmpty() || name.length() > 100) {
            errors.put("name", "Required, at most 100 characters");
        }
        if (type == null) {
            errors.put("type", "Choose a type");
        }
        if (capacity == null || capacity <= 0) {
            errors.put("capacity", "A whole number greater than 0");
        }
        return errors;
    }

    private static Integer parseInt(String text) {
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static RoomType parseType(String text) {
        for (RoomType t : RoomType.values()) {
            if (t.name().equals(text)) {
                return t;
            }
        }
        return null;
    }

    private static String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value.trim();
    }
}
