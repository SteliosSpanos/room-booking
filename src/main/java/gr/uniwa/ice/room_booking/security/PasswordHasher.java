package gr.uniwa.ice.room_booking.security;

import org.mindrot.jbcrypt.BCrypt;

public final class PasswordHasher {
    // OWASP mentions 10 as the minimum cost
    private static final int BCRYPT_COST = 12;

    private PasswordHasher() {}

    public static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_COST));
    }

    public static boolean matches(String password, String storedHash) {
        try {
            return BCrypt.checkpw(password, storedHash);
        } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
            return false; // Stored value is not a bcrypt hash
        }
    }
}
