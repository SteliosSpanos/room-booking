package gr.uniwa.ice.room_booking.controller;

import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.UserRepository;
import gr.uniwa.ice.room_booking.security.PasswordHasher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

@WebServlet("/login")
public class LoginController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/login.jsp";
    private static final String DUMMY_HASH = PasswordHasher.hash("dummy-password");
    private final UserRepository users = new UserRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String username = req.getParameter("username");
        username = username == null ? "" : username.trim();
        String password = req.getParameter("password");
        password = password == null ? "" : password;

        Optional<User> found = Optional.empty();
        if (!username.isEmpty()) {
            try {
                found = users.findByUsername(username);
            } catch (SQLException e) {
                throw new ServletException(e);
            }
        }

        // Unknown users are checked against a dummy hash, so both failures take the same time
        // Prevents timing attacks
        String hash = found.map(User::getPasswordHash).orElse(DUMMY_HASH); // If found has a User, .map() uses him in the method reference
        boolean passwordOk = PasswordHasher.matches(password, hash);
        if (found.isEmpty() || !passwordOk) {
            req.setAttribute("error", "Wrong username or password");
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        // Only after the login was successful
        HttpSession session = req.getSession(); // Finds the running user's session, or creates a new one if it does not have one
        req.changeSessionId(); // protects against session fixation
        session.removeAttribute("csrfToken");
        User user = found.get();
        // The session does not need the password hash
        session.setAttribute("user", new User(user.getId(), user.getUsername(), null, user.getRole(), user.getPasswordVersion()));

        String returnTo = sanitizeReturnTo((String) session.getAttribute("returnTo"), req.getContextPath());
        session.removeAttribute("returnTo");
        resp.sendRedirect(returnTo != null ? returnTo : req.getContextPath() + "/");
    }

    private String sanitizeReturnTo(String returnTo, String contextPath) {
        if (returnTo == null || returnTo.isBlank()) {
            return null;
        }

        String allowedPrefix = contextPath + "/";
        if (!returnTo.startsWith(allowedPrefix)) {
            return null;
        }

        String afterPrefix = returnTo.substring(allowedPrefix.length());
        if (afterPrefix.startsWith("/") || returnTo.contains("\\") || returnTo.contains("://")) {
            return null;
        }

        return returnTo;
    }
}
