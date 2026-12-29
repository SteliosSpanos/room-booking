package gr.uniwa.ice.room_booking.filter;

import gr.uniwa.ice.room_booking.model.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

public class AdminFilter extends HttpFilter {
    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");

        if (user != null && user.isAdmin()) {
            chain.doFilter(req, resp);
        } else {
            // We don't redirect (302) to /login, just 403 since the user doesn't have access to this resource
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }
}
