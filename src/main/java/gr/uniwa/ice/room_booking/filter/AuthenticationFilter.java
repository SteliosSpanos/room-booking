package gr.uniwa.ice.room_booking.filter;

import gr.uniwa.ice.room_booking.model.User;
import gr.uniwa.ice.room_booking.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;

// This filter is invoked on every request (url-pattern: /*) as mentioned in web.xml
public class AuthenticationFilter extends HttpFilter {
    private static final Set<String> PUBLIC_PATHS = Set.of("/", "/index.jsp", "/login", "/register");
    private final UserRepository users = new UserRepository();

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain) throws ServletException, IOException {
        String path = getPathWithinApp(req);

        boolean loggedIn = !isSessionless(path) && isLoggedIn(req);

        if (isPublicPath(path)) {
            chain.doFilter(req, resp);
            return;
        }

        if (loggedIn) {
            resp.setHeader("Cache-Control", "no-store");
            chain.doFilter(req, resp);
            return;
        }

        // Since the user is not logged-in, we set the returnTo path in the session
        if ("GET".equals(req.getMethod())) {
            String query = req.getQueryString();
            String target = req.getRequestURI() + (query == null ? "" : "?" + query);
            req.getSession().setAttribute("returnTo", target);
        }
        resp.sendRedirect(req.getContextPath() + "/login");
    }

    // Ends the session if the password changed after this login or the account was deleted
    private boolean isLoggedIn(HttpServletRequest req) throws ServletException {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return false;
        }
        try {
            User user = (User) session.getAttribute("user");
            if (user == null) {
                return false;
            }

            Optional<Integer> version = users.findPasswordVersion(user.getId());
            if (version.isEmpty() || version.get() != user.getPasswordVersion()) {
                session.invalidate();
                return false;
            }
            return true;
        } catch (IllegalStateException e) {
            // Another request of the same session invalidated it first
            return false;
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private static boolean isPublicPath(String path) {
        return PUBLIC_PATHS.contains(path) || isSessionless(path);
    }

    private static boolean isSessionless(String path) {
        return path.startsWith("/api/") || path.startsWith("/css/") || path.startsWith("/js/");
    }

    private static String getPathWithinApp(HttpServletRequest req) {
        String path = req.getServletPath();
        String pathInfo = req.getPathInfo();
        if (pathInfo != null) {
            path += pathInfo;
        }
        return path;
    }
}
