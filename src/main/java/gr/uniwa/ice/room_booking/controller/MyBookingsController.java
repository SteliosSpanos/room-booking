package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.Booking;
import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.BookingRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// GET shows the user's bookings, POST cancels one of them
@WebServlet("/bookings")
public class MyBookingsController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/my-bookings.jsp";
    private final BookingRepository bookings = new BookingRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = (User) req.getSession().getAttribute("user");
        LocalDateTime now = LocalDateTime.now();

        List<Booking> upcoming = new ArrayList<>();
        List<Booking> past = new ArrayList<>();
        try {
            for (Booking b : bookings.findByUser(user.getId())) {
                // A running booking counts as upcoming until it ends
                boolean notEnded = LocalDateTime.of(b.getDate(), b.getEnd()).isAfter(now);
                if (notEnded) {
                    upcoming.add(b);
                } else {
                    past.add(0, b); // Insert each past booking at front
                }
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        req.setAttribute("upcoming", upcoming);
        req.setAttribute("past", past);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int id;
        try {
            id = Integer.parseInt(req.getParameter("id"));
        } catch (NumberFormatException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // The user id comes from the session so nobody can cancel another user's booking
        User user = (User) req.getSession().getAttribute("user");
        LocalDateTime now = LocalDateTime.now();

        try {
            if (bookings.cancel(id, user.getId(), now.toLocalDate(), now.toLocalTime().truncatedTo(ChronoUnit.MINUTES))) {
                req.getSession().setAttribute("flash", "Booking cancelled.");
            } else {
                req.getSession().setAttribute("flashError", "This booking cannot be cancelled.");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        resp.sendRedirect(req.getContextPath() + "/bookings");
    }
}
