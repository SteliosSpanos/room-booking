package gr.uniwa.ice.room_booking.controller;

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

@WebServlet("/register")
public class RegisterController extends HttpServlet {
    private static final String VIEW = "/WEB-INF/views/register.jsp";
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
        String confirm = req.getParameter("confirm");

        Map<String, String> errors = validate(username, password, confirm);
        if (errors.isEmpty()) {
            try {
                String passwordHash = PasswordHasher.hash(password);
                boolean created = users.create(username, passwordHash);
                if (!created) {
                    errors.put("username", "Username already exists");
                }
            } catch (SQLException e) {
                throw new ServletException(e); // It wraps it as a ServletException for the container to handle it
            }
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        req.getSession().setAttribute("flash", "Account created. You can log in.");
        resp.sendRedirect(req.getContextPath() + "/login");
    }

    private static Map<String, String> validate(String username, String password, String confirm) {
        Map<String, String> errors = new HashMap<>();
        if (!username.matches("[A-Za-z0-9_.-]{3,50}")) {
            errors.put("username", "3-50 characters: letters, digits, _ . -");
        }
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            errors.put("password", "At least 8 characters and at most 72 bytes");
        }
        if (!password.equals(confirm)) {
            errors.put("confirm", "Passwords do not match");
        }
        return errors;
    }
}
