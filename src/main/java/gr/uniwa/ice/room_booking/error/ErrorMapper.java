package gr.uniwa.ice.room_booking.error;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.logging.Level;
import java.util.logging.Logger;

// Turns every exception of the API into JSON, instead of Tomcat's HTML error page
// ex. the API throws a WebApplicationException(e) and then Jersey catches it and calls toResponse(e)
@Provider
public class ErrorMapper implements ExceptionMapper<Exception> {
    private static final Logger LOGGER = Logger.getLogger(ErrorMapper.class.getName());

    @Override
    public Response toResponse(Exception e) {
        int status = 500;
        String message = "Server error";

        if (e instanceof WebApplicationException web) {
            status = web.getResponse().getStatus();
            message = web.getMessage();
        } else {
            LOGGER.log(Level.SEVERE, "API error", e);
        }

        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError(status, message))
                .build();
    }
}
