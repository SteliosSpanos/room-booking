package gr.uniwa.ice.room_booking.repository;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final DataSource DATA_SOURCE = lookup();

    // Only static methods, so no objects of this class
    private DatabaseConnection() {}

    private static DataSource lookup() {
        try {
            InitialContext context = new InitialContext(); // Open Tomcat's name directory (JNDI)
            Object found = context.lookup("java:comp/env/jdbc/roombooking"); // Search by name
            return (DataSource) found; // lookup() can return any kind of object
        } catch (NamingException e) {
            throw new IllegalStateException("DataSource jdbc/roombooking not found", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        return DATA_SOURCE.getConnection();
    }
}
