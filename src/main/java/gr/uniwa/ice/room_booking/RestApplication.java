package gr.uniwa.ice.room_booking;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import java.util.Map;

// Turns Jersey on: URLs under /api go to the @Path classes of this application
@ApplicationPath("/api")
public class RestApplication extends Application {
    @Override
    public Map<String, Object> getProperties() {
        return Map.of("jersey.config.server.wadl.disableWadl", true);
    }
}
