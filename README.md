# Room booking

A university room booking web application (labs, classrooms and study rooms), written for the Network Programming assignment. The specification is in [`docs/assignment.pdf`](docs/assignment.pdf).

**Stack:** Java 21, Servlets, JSP with JSTL, JDBC, Jersey with Jackson, MySQL 8.4, Apache Tomcat 10.1, Maven.

The diagrams are written in [Mermaid](https://mermaid.js.org/). GitHub draws them; in an editor, use a Markdown preview with Mermaid support.

## Contents

- [Features](#features)
- [MVC: what it is and how it works](#mvc-what-it-is-and-how-it-works)
- [Project architecture](#project-architecture)
- [Database](#database)
- [Model classes](#model-classes)
- [Sequence diagrams](#sequence-diagrams)
- [Booking rules](#booking-rules)
- [REST API](#rest-api)
- [Security](#security)
- [Configuration](#configuration)
- [What Tomcat includes, and what it does not](#what-tomcat-includes-and-what-it-does-not)
- [How to start](#how-to-start)
- [How to test](#how-to-test)

## Features

| Who | Can do |
|---|---|
| Visitor | Register, log in, read the public API |
| `USER` | See and filter rooms, book a room, see and cancel their own bookings, search free rooms, see a room's week, change their password |
| `ADMIN` | Everything a `USER` can, plus add, edit and delete rooms, and see and cancel all bookings |

Every new account is a `USER`. An `ADMIN` is set by hand in the database.

## MVC: what it is and how it works

MVC (Model, View, Controller) splits an application into three parts, so that data, display and request handling can change independently.

| Part | Job | Must not | In this project |
|---|---|---|---|
| **Model** | Holds the data, and reads and writes it | Know about HTTP or HTML | `model/`, `repository/` |
| **View** | Turns data into HTML | Contain SQL or change data | JSP files with JSTL and EL |
| **Controller** | Reads the request, validates, calls the model, picks the view | Contain SQL or HTML | Servlets in `controller/` |

```mermaid
flowchart LR
    B([Browser])
    subgraph app [Web application]
        C[Controller<br/>servlet]
        M[Model<br/>repositories and data objects]
        V[View<br/>JSP]
    end
    D[(MySQL)]

    B -- "1. HTTP request" --> C
    C -- "2. ask for or change data" --> M
    M -- "3. SQL" --> D
    D -- "4. rows" --> M
    M -- "5. Java objects" --> C
    C -- "6. forward with attributes" --> V
    V -- "7. HTML response" --> B
```

One real request, `GET /rooms?type=LAB`:

1. The filter checks that the user is logged in.
2. `RoomController.doGet` reads `type` and `minCapacity` and validates them.
3. It calls `RoomRepository.findAll(RoomType.LAB, 0)`.
4. The repository runs a `PreparedStatement` and returns a `List<Room>`.
5. The controller puts the list in the request with `req.setAttribute("rooms", ...)`.
6. It forwards to `rooms.jsp`, which loops with `<c:forEach>` and prints user text with `<c:out>`.

### Forward or redirect

A **forward** happens inside the server: the same request goes on to a JSP. It is used to show a page, or a form with errors. A **redirect** tells the browser to send a new `GET`. It is used after a successful `POST`, so that reloading the page does not repeat the change (Post/Redirect/Get).

```mermaid
flowchart TD
    P[POST from a form] --> Q{Input valid?}
    Q -- no --> F[Forward to the JSP<br/>with errors and typed values]
    Q -- yes --> S[Save through a repository]
    S --> R[Redirect to a GET page<br/>with a one-time message]
```

The REST API follows the same split without a JSP: the resource class is the controller, and Jackson turns model objects into JSON.

## Project architecture

```mermaid
flowchart TB
    Browser([Browser<br/>HTML, CSS, booking.js, search.js])
    Ext([Other systems<br/>curl, door screen, mobile app])

    subgraph tomcat [Apache Tomcat: roombooking.war]
        F[Filters<br/>Authentication, CSRF, Admin]
        C[Controllers<br/>servlets]
        R[REST resource<br/>RoomResource, Jersey]
        V[Views<br/>JSP and JSTL]
        S[(HttpSession<br/>logged-in user)]
        Repo[Repositories<br/>User, Room, Booking]
        DC[DatabaseConnection]
        Pool[Connection pool<br/>context.xml]
    end

    DB[(MySQL 8.4<br/>users, rooms, bookings)]

    Browser -- "pages: GET, POST" --> F
    Browser -- "fetch /api" --> F
    Ext -- "GET /api" --> F
    F -- pages --> C
    F -- "/api, no login" --> R
    F -.-> S
    C -- forward --> V
    C --> Repo
    R --> Repo
    Repo --> DC
    DC --> Pool
    Pool -- JDBC --> DB
```

All Java code is under `src/main/java/gr/uniwa/ice/room_booking/`.

| Package or folder | Contents | Job |
|---|---|---|
| `model` | `User`, `Room`, `Booking`, enums `Role`, `RoomType`, `BookingStatus` | Plain data objects |
| `repository` | `UserRepository`, `RoomRepository`, `BookingRepository`, `DatabaseConnection` | All the SQL |
| `controller` | `Register`, `Login`, `Logout`, `Room`, `Booking`, `MyBookings`, `AdminRoom`, `AdminBooking`, `Search`, `Calendar`, `Password` | Read the request, validate, call a repository, forward or redirect |
| `filter` | `AuthenticationFilter`, `CsrfFilter`, `AdminFilter` | Access control and CSRF check before any controller runs |
| `security` | `PasswordHasher` | bcrypt hashing |
| `resource` | `RoomResource` | REST endpoints |
| `error` | `ErrorMapper`, `ApiError` | API errors as JSON |
| `config` | `JacksonConfig` | Dates written as `"2027-01-15"` |
| `RestApplication` | | Turns Jersey on under `/api` |
| `src/main/webapp/WEB-INF/views` | JSP pages and `header.jspf` | Display only; not reachable by URL |
| `src/main/webapp/js/booking.js` | | Shows the booked hours with `fetch` |
| `src/main/webapp/js/search.js` | | Calls `/api/rooms/available` with `fetch` |
| `src/main/webapp/css/style.css` | | Styling |
| `src/main/webapp/META-INF/context.xml` | | Database connection pool |
| `src/main/webapp/WEB-INF/web.xml` | | Filters, session cookie, error pages, UTF-8 |
| `schema.sql` | | Tables and test data |
| `docker-compose.yaml` | | The MySQL server |
| `docs/` | | Assignment and course notes |

### URLs

| URL | Methods | Who |
|---|---|---|
| `/` | GET | everyone |
| `/register`, `/login` | GET, POST | everyone |
| `/api/...` | GET | everyone |
| `/logout` | POST | logged-in users |
| `/rooms` | GET (filters `type`, `minCapacity`) | logged-in users |
| `/bookings` | GET, POST (cancel own) | logged-in users |
| `/bookings/new` | GET, POST | logged-in users |
| `/rooms/search` | GET | logged-in users |
| `/rooms/calendar` | GET (`roomId`, `date`) | logged-in users |
| `/password` | GET, POST | logged-in users |
| `/admin/rooms` | GET | ADMIN |
| `/admin/rooms/form` | GET, POST | ADMIN |
| `/admin/rooms/delete` | POST | ADMIN |
| `/admin/bookings` | GET (filters `date`, `roomId`), POST (cancel) | ADMIN |

## Database

```mermaid
erDiagram
    users ||--o{ bookings : makes
    rooms ||--o{ bookings : has

    users {
        INT id PK
        VARCHAR username UK
        VARCHAR password_hash
        VARCHAR role "USER or ADMIN"
    }
    rooms {
        INT id PK
        VARCHAR code UK
        VARCHAR name
        VARCHAR type "LAB, TEACHING or STUDY"
        INT capacity "greater than 0"
    }
    bookings {
        INT id PK
        INT room_id FK
        INT user_id FK
        DATE booking_date
        INT start_hour "8 to 20"
        INT end_hour "9 to 21"
        INT people "greater than 0"
        VARCHAR purpose
        VARCHAR status "ACTIVE or CANCELLED"
    }
```

Deleting a room also deletes its bookings (`ON DELETE CASCADE`); the application allows it only when none of them is upcoming or running.

## Model classes

```mermaid
classDiagram
    class User {
        int id
        String username
        String passwordHash
        Role role
        isAdmin() boolean
    }
    class Room {
        int id
        String code
        String name
        RoomType type
        int capacity
    }
    class Booking {
        int id
        int roomId
        int userId
        LocalDate date
        int startHour
        int endHour
        int people
        String purpose
        BookingStatus status
        String roomCode
        String username
    }
    class Role {
        <<enumeration>>
        USER
        ADMIN
    }
    class RoomType {
        <<enumeration>>
        LAB
        TEACHING
        STUDY
    }
    class BookingStatus {
        <<enumeration>>
        ACTIVE
        CANCELLED
    }

    User "1" <-- "0..*" Booking : userId
    Room "1" <-- "0..*" Booking : roomId
    User --> Role
    Room --> RoomType
    Booking --> BookingStatus
```

`roomCode` and `username` are not columns of `bookings`. A `JOIN` fills them, for display only.

## Sequence diagrams

### Login

```mermaid
sequenceDiagram
    actor U as User
    participant B as Browser
    participant F as AuthenticationFilter
    participant L as LoginController
    participant R as UserRepository
    participant DB as MySQL

    U->>B: open /rooms
    B->>F: GET /rooms
    F-->>B: 302 to /login, /rooms is remembered
    B->>F: GET /login
    F->>L: public page, let through
    L-->>B: login form
    U->>B: type username and password
    B->>F: POST /login
    F->>L: public page, let through
    L->>R: findByUsername
    R->>DB: SELECT
    DB-->>R: row or nothing
    R-->>L: Optional User
    L->>L: bcrypt check
    alt wrong username or password
        L-->>B: form with one general message
    else correct
        L->>L: change session ID, store user in session
        L-->>B: 302 to /rooms
    end
```

### New booking

The login filter has already let the request through.

```mermaid
sequenceDiagram
    actor U as User
    participant B as Browser
    participant C as BookingController
    participant RR as RoomRepository
    participant BR as BookingRepository
    participant DB as MySQL

    U->>B: submit the form
    B->>C: POST /bookings/new
    C->>RR: findById(roomId)
    RR->>DB: SELECT room
    DB-->>RR: room
    RR-->>C: Room
    C->>C: check fields, hours, past, capacity
    alt a check fails
        C-->>B: form again with the message
    else all checks pass
        C->>BR: create(...)
        BR->>DB: begin transaction
        BR->>DB: SELECT room FOR UPDATE (lock)
        BR->>DB: SELECT overlapping bookings
        alt overlap found
            BR->>DB: rollback
            BR-->>C: false
            C-->>B: form with "already booked"
        else room is free
            BR->>DB: INSERT
            BR->>DB: commit
            BR-->>C: true
            C-->>B: 302 to /bookings
            B->>B: GET /bookings shows "Booking saved."
        end
    end
```

### Booked hours with `fetch`

```mermaid
sequenceDiagram
    actor U as User
    participant JS as booking.js
    participant R as RoomResource
    participant Repo as Repositories
    participant DB as MySQL

    U->>JS: choose room and date
    JS->>R: GET /api/rooms/1/bookings?date=2027-01-15
    R->>Repo: findById, then findActiveByRoomAndDate
    Repo->>DB: SELECT
    DB-->>Repo: rows
    Repo-->>R: Java objects
    R-->>JS: JSON with start and end only
    JS->>JS: update the page without reloading
```

### Free-room search

`/rooms/search` is a page with an empty form. `search.js` sends the form to `GET /api/rooms/available` with `fetch` and fills the table without reloading. API errors are shown on the page, and the answer of an older search is ignored if a newer one has started.

### Cancel own booking

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as MyBookingsController
    participant BR as BookingRepository
    participant DB as MySQL

    B->>C: POST /bookings with the booking id
    C->>C: take the user id from the session
    C->>BR: cancel(id, userId, today, hour)
    BR->>DB: UPDATE only if own, active and not started
    DB-->>BR: 1 row or 0 rows
    BR-->>C: true or false
    C-->>B: 302 to /bookings with a message
```

## Booking rules

The server checks a new booking in this order:

```mermaid
flowchart TD
    A[POST /bookings/new] --> B{All fields valid?}
    B -- no --> X[Show the form again<br/>with the message]
    B -- yes --> C{Within 8-21 and<br/>end after start?}
    C -- no --> X
    C -- yes --> D{Not in the past?}
    D -- no --> X
    D -- yes --> E{People within capacity?}
    E -- no --> X
    E -- yes --> F{No overlap?}
    F -- no --> X
    F -- yes --> G[Save and redirect to My bookings]
```

- Hours are whole numbers: start from 8 to 20, end from 9 to 21.
- An hour that has already started today counts as past.
- The user of a booking is taken from the session, never from the form.
- Two bookings overlap when `startA < endB` and `startB < endA`, so 10-12 and 12-14 do not overlap.
- `BookingRepository.create` locks the room row (`SELECT ... FOR UPDATE`) inside a transaction, so two requests cannot book the same hours at once.
- Cancelling changes the status to `CANCELLED`; the row is kept and no longer occupies the room.

## REST API

Public, read-only, JSON. No login, and no user data in any answer.

| Request | Answer |
|---|---|
| `GET /api/rooms` | All rooms; optional `type`, `minCapacity` |
| `GET /api/rooms/{id}` | One room |
| `GET /api/rooms/{id}/bookings?date=` | Booked hours of that day |
| `GET /api/rooms/available?date=&start=&end=` | Rooms free for the whole period; optional `capacity` |
| `GET /api/rooms/{id}/status` | State now; optional `date` and `hour` (both or neither) |

`type` is `LAB`, `TEACHING` or `STUDY`.

Examples with the test data:

```bash
API=http://localhost:8080/roombooking/api

curl -i "$API/rooms?type=LAB&minCapacity=20"
curl -i "$API/rooms/1"
curl -i "$API/rooms/1/bookings?date=2027-01-15"
curl -i "$API/rooms/available?date=2027-01-15&start=10&end=12&capacity=5"
curl -i "$API/rooms/2/status?date=2027-01-15&hour=11"
```

Booked hours of room 1:

```json
[ { "start": 10, "end": 12 }, { "start": 14, "end": 15 } ]
```

Status of room 2 at 11, when it is booked 10-12 and 12-14:

```json
{ "roomId": 2, "code": "K16.102", "date": "2027-01-15", "hour": 11, "state": "BUSY", "until": 14 }
```

| `state` | When | `until` |
|---|---|---|
| `FREE` | No booking covers the hour | Start of the next booking that day, or 21 |
| `BUSY` | A booking covers the hour | End of the run of back-to-back bookings |
| `CLOSED` | Before 8, or from 21 | `null` |

Errors are JSON too: 400 for a bad parameter, 404 for an unknown room, 500 for a server error.

```json
{ "status": 404, "error": "Room not found" }
```

## Security

What the filters do with each request:

```mermaid
flowchart TD
    A[Request] --> B{Public path?}
    B -- yes --> T{POST without the<br/>CSRF token?}
    B -- no --> C{Logged in?}
    C -- no --> L[302 to /login]
    C -- yes --> T
    T -- yes --> F[403]
    T -- no --> D{Under /admin?}
    D -- no --> OK[Continue]
    D -- yes --> E{ADMIN?}
    E -- yes --> OK
    E -- no --> F
```

The public paths are `/`, `/index.jsp`, `/login`, `/register`, `/css/*`, `/api` and `/api/*`.

- Passwords are stored only as salted bcrypt hashes (cost 12).
- After login the user returns to the page they asked for. The return address is checked, to prevent an open redirect.
- The session ID changes at login (session fixation). The cookie is `HttpOnly` and `SameSite=Lax`, and sessions expire after 30 minutes.
- A wrong username and a wrong password give the same message, in about the same time.
- Every change uses POST. User text is printed with `<c:out>` (XSS). SQL uses only `PreparedStatement` parameters (SQL injection).
- Every POST must carry the CSRF token of the session (`CsrfFilter`), otherwise the answer is 403. `SameSite=Lax` is a second protection. A new token is made at login.
- A password change asks for the current password. The new one is typed twice and must be at least 8 characters and at most 72 bytes (the bcrypt limit). The session ID changes afterwards. Other sessions of the same user stay logged in.

### Code conventions

- JSP pages contain no Java scriptlets (`web.xml` disables them).
- Database resources are closed with try-with-resources.
- A successful POST ends with a redirect, with a one-time message stored in the session.

## Configuration

### 1. Database settings (`.env`)

```bash
cp .env.example .env
```

Set `MYSQL_ROOT_PASSWORD` and `MYSQL_PASSWORD`. `MYSQL_DATABASE`, `MYSQL_USER` and `MYSQL_PORT` already have working values; if you change them, change `context.xml` too. `.env` is ignored by git.

### 2. Connection pool (`context.xml`)

```bash
cp src/main/webapp/META-INF/context.xml.example src/main/webapp/META-INF/context.xml
```

Set `password` in the copy. `context.xml` defines the pool that Java looks up as `java:comp/env/jdbc/roombooking`.

| Attribute | Value | Meaning |
|---|---|---|
| `url` | `localhost:3307/room-booking` | Where MySQL listens |
| `username` | `student` | Database user |
| `password` | | **Must equal `MYSQL_PASSWORD` in `.env`** |
| `maxTotal` | 10 | Most connections open at once |
| `maxIdle` | 5 | Idle connections kept for reuse |
| `maxWaitMillis` | 10000 | Wait for a free connection, then fail |

This file holds the password in plain text, so it is ignored by git. Only `context.xml.example`, with an empty password, is committed.

MySQL reads the database name, user and passwords in `.env` only when its data volume is first created. To change them later (the port does not need this), run `docker compose down -v` (**this deletes all data**), start again and reload the schema.

### 3. Tomcat

- Copy the MySQL driver jar (`mysql-connector-j-26.10.0.jar`) into Tomcat's `lib/` folder. The pool is created by Tomcat itself, so Tomcat must be able to see the driver. In `pom.xml` it is `provided`, so it is not packed into the WAR.
- The port (default 8080) is set in Tomcat's `conf/server.xml`.

## What Tomcat includes, and what it does not

**Provided by Tomcat 10.1** (nothing to add to the WAR):

| Part | Used here for |
|---|---|
| Coyote, the HTTP connector | Listening on port 8080 |
| Catalina, the servlet container | Running servlets and filters |
| Servlet API 6.0 | `HttpServlet`, `HttpFilter` |
| Jasper (JSP engine) with the ECJ compiler | Turning JSP pages into servlets |
| JSP and Expression Language APIs | `${...}` in the views |
| Session management | `HttpSession`, the `JSESSIONID` cookie |
| JNDI | `java:comp/env/...` lookups |
| DBCP connection pool (`tomcat-dbcp.jar`) | The `DataSource` in `context.xml` |
| Logging, access log | The files in `logs/` |
| Manager and Host Manager web apps | Optional deployment in the browser |

**Not provided by Tomcat:**

| Library | Where it comes from |
|---|---|
| JSTL (`<c:if>`, `<c:out>`) | Maven, packed in the WAR |
| Jersey and Jackson (REST, JSON) | Maven, packed in the WAR |
| jBCrypt | Maven, packed in the WAR |
| MySQL JDBC driver | Copied by hand into Tomcat's `lib/` |
| MySQL server | Docker |

## How to start

**Requirements:** JDK 21 or newer, Maven, Docker with Compose, Apache Tomcat 10.1. Run the commands from the project folder.

**1. Start the database**

```bash
docker compose up -d --wait
```

**2. Load the schema and test data** (first time, or to reset)

This drops and recreates the three tables.

```bash
docker compose exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE"' < schema.sql
```

**3. Build**

```bash
mvn clean package
```

This creates `target/roombooking.war`.

**4. Run on Tomcat**

Set `CATALINA_HOME` to the Tomcat folder, for example:

```bash
export CATALINA_HOME=~/servers/apache-tomcat-10.1.61
cp target/roombooking.war "$CATALINA_HOME/webapps/"
"$CATALINA_HOME/bin/catalina.sh" run
```

Open <http://localhost:8080/roombooking/>. Stop Tomcat with Ctrl+C.

**Or from IntelliJ:** run the `room-booking` configuration (Smart Tomcat plugin), with context path `/roombooking`. Do not run both at once, as they use the same port.

**Stop the database** with `docker compose down` (data is kept).

## How to test

There are no automated tests, so testing is manual.

### Test accounts

All have the password `password123`.

| Username | Role |
|---|---|
| `admin` | ADMIN |
| `stelios` | ADMIN |
| `maria` | USER |

### In the browser

| Step | Expected |
|---|---|
| Open `/roombooking/admin/rooms` while logged out | Login page |
| Log in with a wrong password | "Wrong username or password" |
| Log in as `admin` | Returns to the page you asked for |
| Register a new user, then log in | Works; the account is a USER |
| As `maria`, open `/roombooking/admin/rooms` | 403 |
| On Rooms, filter by type and minimum capacity | Only matching rooms are listed |
| On New booking, choose a room and date | Booked hours appear without a reload, as text and as coloured cells in an 8-21 strip |
| Book a free room for a future date | "Booking saved." on My bookings |
| Book the same room, date and hours again | "The room is already booked during these hours" |
| Book more people than the room holds | "The room holds N people" |
| On My bookings, cancel an upcoming booking | Status becomes `CANCELLED`, the hours are free again |
| As `admin`, add a room with an existing code | "Code already exists" |
| As `admin`, delete room `K16.101` | Refused: it has upcoming bookings |
| As `admin`, filter and cancel a booking | Status becomes `CANCELLED` |
| On Find free room, search a date, hours and people | Only free rooms that are big enough are listed |
| On Week calendar, choose room `K16.101` and date 2027-01-15 | Booked hours are coloured |
| On Change password, give a wrong current password | "Wrong password" |
| On Change password, type two different new passwords | "Passwords do not match" |
| On Find free room, choose an end hour before the start hour | An error message, no table |

The test data has fixed bookings on 2027-01-15, and two that are 7 days after the day `schema.sql` was loaded.

### With curl

The API needs no login (see [REST API](#rest-api)). For the pages, keep the session cookie:

```bash
U=http://localhost:8080/roombooking

# Not logged in: 302 to /login
curl -i $U/admin/rooms

# Every POST needs the CSRF token of the session: read it from the login form
TOKEN=$(curl -s -c cookies.txt -b cookies.txt $U/login | grep -o 'name="csrf" value="[^"]*"' | cut -d'"' -f4)

# Log in and keep the session cookie
curl -i -c cookies.txt -b cookies.txt -d csrf=$TOKEN -d username=admin -d password=password123 $U/login

# Now 200
curl -i -b cookies.txt $U/admin/rooms
```

Delete `cookies.txt` afterwards.

### Problems

| Symptom | Likely cause |
|---|---|
| Error page on login | Database not running, schema not loaded, or passwords in `.env` and `context.xml` differ |
| `Cannot load JDBC driver class` | Driver jar missing from Tomcat's `lib/` |
| `Address already in use` | Another Tomcat is using port 8080 |

Application errors are logged in `$CATALINA_HOME/logs/`, in `localhost.<date>.log`.
