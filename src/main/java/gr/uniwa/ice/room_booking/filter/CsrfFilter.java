package gr.uniwa.ice.room_booking.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

// Every POST must carry the secret token of the session
// Another site cannot read it, so it cannot forge the form
public class CsrfFilter extends HttpFilter {
    private static final String CSRF_SESSION_ATTR = "csrfToken";
    private static final String CSRF_PARAM_NAME = "csrf";
    private static final String CSRF_HEADER_NAME = "X-CSRF-Token";
    private static final int TOKEN_BYTES = 32;
    // We have all the protected methods for future additions
    private static final Set<String> PROTECTED_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain) throws ServletException, IOException {
        String path = getNormalizedPath(req);

        if (isExcludedPath(path)) {
            chain.doFilter(req, resp);
            return;
        }

        String method = req.getMethod();
        boolean requiresCsrf = PROTECTED_METHODS.contains(method);

        // Also for GET: an anonymous visitor needs a session, so the login form has a token
        HttpSession session = req.getSession();

        String token = (String) session.getAttribute(CSRF_SESSION_ATTR);
        if (token == null) {
            token = generateToken();
            session.setAttribute(CSRF_SESSION_ATTR, token);
        }

        if (requiresCsrf) {
            String sent = extractSubmittedToken(req);
            if (sent == null || !constantTimeEquals(token, sent)) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
                return;
            }
        }
        chain.doFilter(req, resp);
    }

    private String getNormalizedPath(HttpServletRequest req) {
        String servletPath = req.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        String uri = req.getRequestURI();
        String ctxPath = req.getContextPath();
        return (ctxPath != null && uri.startsWith(ctxPath)) ? uri.substring(ctxPath.length()) : uri;
    }

    private boolean isExcludedPath(String path) {
        return path.equals("/api")
                || path.startsWith("/api/")
                || path.startsWith("/css/")
                || path.startsWith("/js/")
                || path.startsWith("/images/");
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String extractSubmittedToken(HttpServletRequest req) {
        String fromParam = req.getParameter(CSRF_PARAM_NAME);
        if (fromParam != null && !fromParam.isBlank()) {
            return fromParam.trim();
        }
        String fromHeader = req.getHeader(CSRF_HEADER_NAME);
        return (fromHeader != null && !fromHeader.isBlank()) ? fromHeader.trim() : null;
    }

    private boolean constantTimeEquals(String expected, String actual) {
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }
}
