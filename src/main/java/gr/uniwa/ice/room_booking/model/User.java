package gr.uniwa.ice.room_booking.model;

import java.io.Serial;
import java.io.Serializable;

// Because users are stored in sessions and the session might be stored on disk,
// they need to be serializable (turned to bytes)
public class User implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private final int id;
    private final String username;
    private final String passwordHash;
    private final Role role;

    public User(int id, String username, String passwordHash, Role role) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
