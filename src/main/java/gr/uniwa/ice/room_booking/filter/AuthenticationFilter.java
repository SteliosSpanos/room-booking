package gr.uniwa.ice.room_booking.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;

// This filter is invoked on every request (url-pattern: /*) as mentioned in web.xml
public class AuthenticationFilter extends HttpFilter {
    private static final Set<String> PUBLIC_PATHS = Set.of("/", "/index.jsp", "/login", "/register");

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain) throws ServletException, IOException {
        // Builds the path without the context path
        String path = getPathWithinApp(req);

        // If the request goes to a public resource let it through without a session
        if (isPublicPath(path)) {
            chain.doFilter(req, resp);
            return;
        }

        // If there is an active session and a logged-in user (set by LoginController) we let him through
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("user") != null) {
            resp.setHeader("Cache-Control", "no-store"); // It doesn't store the page in the cache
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

    private static boolean isPublicPath(String path) {
        return PUBLIC_PATHS.contains(path) || path.startsWith("/api/") || path.startsWith("/css/") || path.startsWith("/js/");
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
