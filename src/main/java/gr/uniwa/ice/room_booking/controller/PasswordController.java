package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.UserRepository;
import gr.uniwa.ice.room_booking.security.PasswordHasher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// The logged-in user changes their own password, after giving the current one
@WebServlet("/password")
public class PasswordController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/password.jsp";
    private final UserRepository users = new UserRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String current = raw(req, "current");
        String password = raw(req, "password");
        String confirm = raw(req, "confirm");

        User user = (User) req.getSession().getAttribute("user");
        Map<String, String> errors = validate(password, confirm);

        try {
            // The session has no password hash, so we read it from the database
            Optional<User> stored = users.findByUsername(user.getUsername());
            if (stored.isEmpty() || !PasswordHasher.matches(current, stored.get().getPasswordHash())) {
                errors.put("current", "Wrong password");
            }

            // false: no row changed, for example the account was deleted in the meantime
            if (errors.isEmpty() && !users.updatePassword(user.getId(), PasswordHasher.hash(password), user.getPasswordVersion())) {
                errors.put("current", "The password was not changed");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        req.changeSessionId();
        // This session gets the new version, so only the other sessions are logged out
        req.getSession().setAttribute("user", new User(user.getId(), user.getUsername(), null, user.getRole(),
                user.getPasswordVersion() + 1));
        req.getSession().setAttribute("flash", "Password changed.");
        resp.sendRedirect(req.getContextPath() + "/");
    }

    private static String raw(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value;
    }

    private static Map<String, String> validate(String password, String confirm) {
        Map<String, String> errors = new HashMap<>();
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            errors.put("password", "At least 8 characters and at most 72 bytes");
        }
        if (!password.equals(confirm)) {
            errors.put("confirm", "Passwords do not match");
        }
        return errors;
    }
}
