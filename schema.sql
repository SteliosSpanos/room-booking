-- ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 to be sure that row-level locks are supported, along with Greek characters
SET NAMES utf8mb4;

DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS rooms;
DROP TABLE IF EXISTS users;

CREATE TABLE users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(10) NOT NULL DEFAULT 'USER',
    password_version INT NOT NULL DEFAULT 0,
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE rooms (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(10) NOT NULL,
    capacity INT NOT NULL,
    CONSTRAINT chk_rooms_type CHECK (type IN ('LAB', 'TEACHING', 'STUDY')),
    CONSTRAINT chk_rooms_capacity CHECK (capacity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bookings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    room_id INT NOT NULL,
    user_id INT NOT NULL,
    booking_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    people INT NOT NULL,
    purpose VARCHAR(255) NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',

    -- Deleting a room also deletes its past and cancelled bookings
    CONSTRAINT fk_bookings_room FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT chk_bookings_hours CHECK (start_time >= '08:00' AND end_time <= '21:00' AND start_time < end_time),
    CONSTRAINT chk_bookings_people CHECK (people > 0),
    CONSTRAINT chk_bookings_status CHECK (status IN ('ACTIVE', 'CANCELLED')),

    INDEX idx_bookings_room_date_status (room_id, booking_date, status, start_time, end_time),
    INDEX idx_bookings_user_date (user_id, booking_date, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Test data. All users have the password: password123
INSERT INTO users (id, username, password_hash, role) VALUES
    (1, 'admin', '$2a$12$umONjuyMJMXFC04.xfjAkOim8hbbxSQBrpg.D/ILurE/aJ3vt2k6.', 'ADMIN'),
    (2, 'maria', '$2a$12$umONjuyMJMXFC04.xfjAkOim8hbbxSQBrpg.D/ILurE/aJ3vt2k6.', 'USER'),
    (3, 'stelios', '$2a$12$umONjuyMJMXFC04.xfjAkOim8hbbxSQBrpg.D/ILurE/aJ3vt2k6.', 'ADMIN');

INSERT INTO rooms (id, code, name, type, capacity) VALUES
    (1, 'K16.101', 'Εργαστήριο Δικτύων', 'LAB', 30),
    (2, 'K16.102', 'Αίθουσα Διδασκαλίας', 'TEACHING', 60),
    (3, 'K16.103', 'Αίθουσα Μελέτης', 'STUDY', 8);

INSERT INTO bookings (room_id, user_id, booking_date, start_time, end_time, people, purpose, status) VALUES
    -- 10-12 and 14-15, as in the assignment's example
    (1, 2, '2027-01-15', '10:00', '12:00', 20, 'Μελέτη για Βάσεις Δεδομένων', 'ACTIVE'),
    (1, 1, '2027-01-15', '14:00', '15:00', 10, 'Συνάντηση', 'ACTIVE'),
    -- back-to-back bookings
    (2, 2, '2027-01-15', '10:00', '12:00', 40, 'Επανάληψη', 'ACTIVE'),
    (2, 1, '2027-01-15', '12:00', '14:00', 50, 'Σεμινάριο', 'ACTIVE'),
    -- cancelled: does not occupy the room
    (3, 2, '2027-01-15', '09:00', '11:00', 4, 'Ομαδική εργασία', 'CANCELLED'),
    -- past booking
    (3, 2, '2026-12-01', '16:00', '18:00', 5, 'Προετοιμασία εξέτασης', 'ACTIVE'),
    -- always upcoming, relative to the day this script is loaded
    (1, 2, CURDATE() + INTERVAL 7 DAY, '16:00', '18:00', 15, 'Εργασία Δικτύων', 'ACTIVE'),
    (2, 3, CURDATE() + INTERVAL 7 DAY, '18:00', '20:00', 30, 'Διάλεξη', 'ACTIVE');
