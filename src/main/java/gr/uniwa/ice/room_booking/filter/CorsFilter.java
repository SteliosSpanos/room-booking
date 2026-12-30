package gr.uniwa.ice.room_booking.filter;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Arrays;
import java.util.List;

// It runs on every REST API response and decides whether to add the CORS HTTP headers
// So a browser from another origin is allowed to read the response
@Provider
public final class CorsFilter implements ContainerResponseFilter {
    private static final List<String> ALLOWED_ORIGINS = lookup();

    private static List<String> lookup() {
        try {
            InitialContext context = new InitialContext();
            String found = (String) context.lookup("java:comp/env/allowedOrigins");
            return Arrays.stream(found.split(","))
                    .map(String::trim)
                    .filter(origin -> !origin.isEmpty())
                    .toList();
        } catch (NamingException e) {
            return List.of(); // not set: no other origin may read the API
        }
    }

    @Override
    public void filter(ContainerRequestContext req, ContainerResponseContext resp) {
        String origin = req.getHeaderString("Origin");
        if (origin != null && req.getMethod().equals("GET") && ALLOWED_ORIGINS.contains(origin)) {
            resp.getHeaders().add("Access-Control-Allow-Origin", origin);
            resp.getHeaders().add("Vary", "Origin");
        }
    }
}
