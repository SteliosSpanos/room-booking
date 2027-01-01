# Room booking

A university room booking web application (labs, classrooms and study rooms).

**Stack:** Java 21, Servlets, JSP with JSTL, JDBC, Jersey with Jackson, MySQL 8.4, Apache Tomcat 10.1, Maven.

The diagrams are written in [Mermaid](https://mermaid.js.org/). GitHub draws them; in an editor, use a Markdown preview with Mermaid support.

## Contents

- [Features](#features)
- [MVC: what it is and how it works](#mvc-what-it-is-and-how-it-works)
- [Project architecture](#project-architecture)
- [How everything connects and flows](#how-everything-connects-and-flows)
- [Database](#database)
- [Model classes](#model-classes)
- [Sequence diagrams](#sequence-diagrams)
- [Booking rules](#booking-rules)
- [REST API](#rest-api)
- [Room screen and CORS](#room-screen-and-cors)
- [Security](#security)
- [Configuration](#configuration)
- [What Tomcat includes, and what it does not](#what-tomcat-includes-and-what-it-does-not)
- [How to start](#how-to-start)
- [How to test](#how-to-test)
- [Assignment coverage](#assignment-coverage)

## Features

| Who | Can do |
|---|---|
| Visitor | Register, log in, read the public API, watch the room screen |
| `USER` | See and filter rooms, book a room (once or every week), see and cancel their own bookings, search free rooms, see a room's week, change their password |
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
    Ext([Other systems<br/>curl, mobile app])
    Screen([Room screen<br/>static page on another origin])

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
    Screen -- "GET /api, CORS" --> F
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
| `model` | `User`, `Room`, `Booking`, enums `Role`, `RoomType`, `BookingStatus`, `RoomState` | Plain data objects |
| `repository` | `UserRepository`, `RoomRepository`, `BookingRepository`, `DatabaseConnection` | All the SQL |
| `controller` | `Register`, `Login`, `Logout`, `Room`, `Booking`, `MyBookings`, `AdminRoom`, `AdminBooking`, `Search`, `Calendar`, `Password` | Read the request, validate, call a repository, forward or redirect |
| `filter` | `AuthenticationFilter`, `CsrfFilter`, `AdminFilter`, `CorsFilter` | Access control and CSRF check before any controller runs; CORS headers on API answers |
| `security` | `PasswordHasher` | bcrypt hashing |
| `resource` | `RoomResource` | REST endpoints |
| `error` | `ErrorMapper`, `ApiError` | API errors as JSON |
| `config` | `JacksonConfig` | Dates written as `"2027-01-15"` |
| `RestApplication` | | Turns Jersey on under `/api` |
| `src/main/webapp/WEB-INF/views` | JSP pages and `header.jspf` | Display only; not reachable by URL |
| `src/main/webapp/js/booking.js` | | Shows the booked times with `fetch` |
| `src/main/webapp/js/search.js` | | Calls `/api/rooms/available` with `fetch` |
| `src/main/webapp/css/style.css` | | Dark theme; on narrow screens wide tables scroll sideways |
| `src/main/webapp/META-INF/context.xml` | | Database connection pool |
| `src/main/webapp/WEB-INF/web.xml` | | Filters, session cookie, error pages, UTF-8 |
| `room-screen/` | | Static room screen, not part of the WAR |
| `schema.sql` | | Tables and test data |
| `docker-compose.yaml` | | The MySQL server |
| `docs/` | | Assignment, course notes and exam questions |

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

## How everything connects and flows

No class here creates the servlets or filters, and there is no `main` method. Tomcat loads the WAR, finds the parts and calls them when a request arrives.

### At startup: who finds what

| Connection | Declared in | What it does |
|---|---|---|
| Tomcat to filters | `web.xml` | Creates the three filters and runs them in mapping order: authentication, CSRF, admin |
| URL to servlet | `@WebServlet` on each controller | `/bookings/new` goes to `BookingController` |
| URL to REST method | `@ApplicationPath("/api")` on `RestApplication`, `@Path` on `RoomResource` | `/api/rooms/1` goes to `RoomResource.get` |
| Extra Jersey parts | `@Provider` | Plugs in `JacksonConfig` (JSON dates), `ErrorMapper` (JSON errors) and `CorsFilter` |
| Java to database | `context.xml` and `DatabaseConnection` | Tomcat builds the pool and publishes it by name (JNDI); Java looks the name up once |
| Errors to error page | `web.xml` | 403, 404 and uncaught exceptions of pages show `error.jsp` |

### While running: one request, layer by layer

```mermaid
flowchart LR
    Req([Request]) --> A[Authentication<br/>Filter]
    A --> C[CsrfFilter]
    C -- "/admin/*" --> Ad[AdminFilter]
    C -- "other pages" --> S[Controller]
    Ad --> S
    C -- "/api/*" --> R[RoomResource]
    S --> Repo[Repository]
    R --> Repo
    Repo --> DC[DatabaseConnection]
    DC --> DB[(MySQL)]
    S -- forward --> J[JSP] --> H([HTML])
    S -- redirect --> H2([302: new GET])
    R --> Js([JSON])
```

A filter passes the request on with `chain.doFilter`. If it redirects or sends an error instead, nothing after it runs. `/api` requests pass through the authentication and CSRF filters too, but both let them through without a session.

The answer travels back the other way: the repository turns rows into `model` objects, and the controller or resource decides how to show them.

### How data is handed over

| From | To | Carried by |
|---|---|---|
| HTML form | Controller | Request parameters (`req.getParameter`) |
| Controller | JSP | Request attributes (`req.setAttribute("rooms", ...)`, read as `${rooms}`) |
| One request | The next ones | `HttpSession`: `user`, `csrfToken`, `returnTo`, `flash`, `flashError` |
| Browser | Session | The `JSESSIONID` cookie |
| Repository | Controller, resource | `User`, `Room`, `Booking` objects |
| `RoomResource` | `booking.js`, `search.js`, room screen | JSON |
| JSP | `booking.js` | The `data-api` attribute of the form, which holds the API address |

### A booking from start to end

1. The browser asks for `GET /bookings/new`. The filters check the login and make sure the session has a CSRF token.
2. `BookingController.doGet` loads the rooms through `RoomRepository` and forwards to `booking-form.jsp`, which writes the token into a hidden field.
3. When a room and date are chosen, `booking.js` calls `GET /api/rooms/{id}/bookings?date=` and draws the booked times. This is a second, separate request that goes to `RoomResource`.
4. The form is sent with `POST /bookings/new`. `CsrfFilter` compares the token.
5. `BookingController` checks the fields and the [booking rules](#booking-rules), takes the user from the session, and calls `BookingRepository.create`.
6. On a problem it forwards to the form again with `errors`. On success it stores `flash` in the session and redirects to `/bookings`.
7. `MyBookingsController` loads the list, and `header.jspf` shows the message once and removes it.

[Sequence diagrams](#sequence-diagrams) shows the same and other actions call by call.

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
        INT password_version "goes up at every password change"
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
        TIME start_time "from 08:00"
        TIME end_time "up to 21:00"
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
        int passwordVersion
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
        LocalTime start
        LocalTime end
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
    class RoomState {
        <<enumeration>>
        FREE
        BUSY
        CLOSED
    }

    User "1" <-- "0..*" Booking : userId
    Room "1" <-- "0..*" Booking : roomId
    User --> Role
    Room --> RoomType
    Booking --> BookingStatus
```

`RoomState` is not stored: `RoomResource` works it out for the status answer.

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
    C->>C: check fields, times, past, capacity
    alt a check fails
        C-->>B: form again with the message
    else all checks pass
        C->>BR: create(..., dates, ...)
        BR->>DB: begin transaction
        BR->>DB: SELECT room FOR UPDATE (lock)
        BR->>DB: SELECT overlapping bookings, for each date
        alt overlap on any date
            BR->>DB: rollback
            BR-->>C: the dates that overlap
            C-->>B: form with "already booked"
        else room is free
            BR->>DB: INSERT one row for each date
            BR->>DB: commit
            BR-->>C: empty list
            C-->>B: 302 to /bookings
            B->>B: GET /bookings shows "Booking saved."
        end
    end
```

### Booked times with `fetch`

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
    C->>BR: cancel(id, userId, today, now)
    BR->>DB: UPDATE only if own, active and not ended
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
    B -- yes --> C{Within 08:00-21:00 and<br/>end after start?}
    C -- no --> X
    C -- yes --> Q{Steps of 15 minutes?}
    Q -- no --> X
    Q -- yes --> D{Not in the past?}
    D -- no --> X
    D -- yes --> E{People within capacity?}
    E -- no --> X
    E -- yes --> F{No overlap<br/>on any date?}
    F -- no --> X
    F -- yes --> G[Save and redirect to My bookings]
```

- Times have minutes, in steps of 15 (10:00, 10:15, ...), between 08:00 and 21:00.
- A time that has already started today counts as past.
- A booking can repeat every week, on the same day and time, for 1 to 12 weeks ("Weeks" field). It is saved only if the room is free on every date; otherwise nothing is saved and the message names the dates that are taken. Each week is a normal booking and is cancelled on its own.
- The user of a booking is taken from the session, never from the form.
- Two bookings overlap when `startA < endB` and `startB < endA`, so 10:00-12:00 and 12:00-14:00 do not overlap.
- `BookingRepository.create` locks the room row (`SELECT ... FOR UPDATE`) inside a transaction, so two requests cannot book the same hours at once.
- Cancelling changes the status to `CANCELLED`; the row is kept and no longer occupies the room.
- A booking can be cancelled until it ends, also while it is running. Until then it is listed under upcoming.
- Upcoming bookings are listed soonest first, past bookings newest first.
- An admin cannot lower a room's capacity below the people of an active booking that has not ended.

## REST API

Public, read-only, JSON. No login, and no user data in any answer.

| Request | Answer |
|---|---|
| `GET /api/rooms` | All rooms; optional `type`, `minCapacity` |
| `GET /api/rooms/{id}` | One room |
| `GET /api/rooms/{id}/bookings?date=` | Booked times of that day |
| `GET /api/rooms/available?date=&start=&end=` | Rooms free for the whole period; optional `capacity` |
| `GET /api/rooms/{id}/status` | State now; optional `date` and `time` (both or neither) |

`type` is `LAB`, `TEACHING` or `STUDY`. Dates are written as `2027-01-15` and times as `10:30` (`HH:mm`).

Examples with the test data:

```bash
API=http://localhost:8080/roombooking/api

curl -i "$API/rooms?type=LAB&minCapacity=20"
curl -i "$API/rooms/1"
curl -i "$API/rooms/1/bookings?date=2027-01-15"
curl -i "$API/rooms/available?date=2027-01-15&start=10:30&end=11:45&capacity=5"
curl -i "$API/rooms/2/status?date=2027-01-15&time=11:40"
```

Booked times of room 1:

```json
[ { "start": "10:00", "end": "12:00" }, { "start": "14:00", "end": "15:00" } ]
```

Status of room 2 at 11:40, when it is booked 10:00-12:00 and 12:00-14:00:

```json
{ "roomId": 2, "code": "K16.102", "date": "2027-01-15", "time": "11:40", "state": "BUSY", "until": "14:00" }
```

| `state` | When | `until` |
|---|---|---|
| `FREE` | No booking covers the time | Start of the next booking that day, or `21:00` |
| `BUSY` | A booking covers the time | End of the run of back-to-back bookings |
| `CLOSED` | Before 08:00, or from 21:00 | `null` |

Errors are JSON too: 400 for a bad parameter, 404 for an unknown room or address, 405 for `POST`, `PUT` or `DELETE`, 500 for a server error.

Times in parameters need the form `HH:mm`: `start=10:00`, not `start=10`. Because bookings have minutes, `/status` takes `time=11:00` in place of the assignment's `hour=11`.

```json
{ "status": 404, "error": "Room not found" }
```

## Room screen and CORS

`room-screen/` is a static page, for example for a screen next to the door. It is not part of the WAR: it runs on its own origin and only reads the public API. It shows the state of the room now and the bookings of the day, and asks again every 30 seconds.

Start the application (see [How to start](#how-to-start)), then in a second terminal:

```bash
cd room-screen
python3 -m http.server 9000
```

Open <http://localhost:9000/?roomId=1>. The API address is the constant `API` at the top of `screen.js`; change it if the port or the context path differ.

A browser lets a page read an answer from another origin only if the server allows it (CORS). `CorsFilter` adds `Access-Control-Allow-Origin` to a `GET` answer of the API when the request's `Origin` is in the `allowedOrigins` list of `context.xml` (comma-separated; without the entry no origin is allowed). The example file has `http://localhost:9000`:

```xml
<Environment name="allowedOrigins" type="java.lang.String" value="http://localhost:9000"/>
```

`localhost` and `127.0.0.1` count as different origins. CORS does not restrict `curl` or other servers; the API is public anyway.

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

Before this, on every path except `/api`, `/css` and `/js`, `AuthenticationFilter` ends a session whose password version is older than the one in the database, or whose account is gone.

The public paths are `/`, `/index.jsp`, `/login`, `/register`, `/css/*`, `/js/*` and `/api/*`.

- Passwords are stored only as salted bcrypt hashes (cost 12).
- After login the user returns to the page they asked for. The return address is checked, to prevent an open redirect.
- The session ID changes at login (session fixation). The cookie is `HttpOnly` and `SameSite=Lax`, and sessions expire after 30 minutes.
- A wrong username and a wrong password give the same message, in about the same time.
- Every change uses POST. User text is printed with `<c:out>` (XSS). SQL uses only `PreparedStatement` parameters (SQL injection).
- Every POST must carry the CSRF token of the session (`CsrfFilter`), otherwise the answer is 403. `SameSite=Lax` is a second protection. A new token is made at login.
- A password change asks for the current password. The new one is typed twice and must be at least 8 characters and at most 72 bytes (the bcrypt limit). The session ID changes afterwards and the home page shows "Password changed.". Other sessions of the same user are logged out at their next page request: `users.password_version` goes up at every change, and `AuthenticationFilter` compares it with the number stored in the session.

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

It also holds `allowedOrigins` (see [Room screen and CORS](#room-screen-and-cors)). If you copied the file before this entry existed, add it from the example.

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

**First time only:** create `.env` and `context.xml` and copy the MySQL driver into Tomcat's `lib/` (see [Configuration](#configuration)). Without `context.xml` the application cannot reach the database.

**1. Start the database**

```bash
docker compose up -d --wait
```

**2. Load the schema and test data** (first time, or to reset)

This drops and recreates the three tables. To keep the data of a database that has no `password_version` column yet, add only the column instead: `ALTER TABLE users ADD COLUMN password_version INT NOT NULL DEFAULT 0;`. A database loaded with an older `schema.sql` (whole-hour columns `start_hour`, `end_hour`) must be loaded again.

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
| On New booking, choose a room and date | Booked times appear without a reload, as text and as coloured quarter-hour cells in an 8-21 strip |
| Book a free room for a future date | "Booking saved." on My bookings |
| Book the same room, date and times again | "The room is already booked during these hours on ..." |
| Book 10:30-11:45, then 11:45-12:15 in the same room | Both are saved: back-to-back is allowed |
| Book with a time such as 10:10 | Refused: steps of 15 minutes |
| Book for 4 weeks a free room | "4 bookings saved.", one for each week |
| Book for 4 weeks when only the second week is taken | Nothing is saved; the message names the taken date |
| Open the room screen with `?roomId=1` | Current state and today's bookings |
| Stop Tomcat while the room screen is open | "Cannot reach the server", then it recovers after a restart |
| Book more people than the room holds | "The room holds N people" |
| On My bookings, cancel an upcoming booking | Status becomes `CANCELLED`, the hours are free again |
| As `admin`, add a room with an existing code | "Code already exists" |
| As `admin`, delete room `K16.101` | Refused: it has upcoming bookings |
| As `admin`, filter and cancel a booking | Status becomes `CANCELLED` |
| On Find free room, search a date, times and people | Only free rooms that are big enough are listed |
| On Week calendar, choose room `K16.101` and date 2027-01-15 | Booked quarter hours are coloured |
| On Change password, give a wrong current password | "Wrong password" |
| On Change password, type two different new passwords | "Passwords do not match" |
| As a newly registered user, change the password | Home page with "Password changed."; the new password works at the next login |
| Log in as the same user in two browsers, change the password in one, then open a page in the other | The other browser goes to the login page; the first stays logged in |
| On My bookings, look at two or more past bookings | The newest is first |
| On Find free room, choose an end time before the start time | An error message, no table |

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

## Assignment coverage

Checked against the assignment on 2026-12-31 by building the WAR, running it on Tomcat 10.1 with a fresh database, and testing the pages, the API and the `fetch` scripts.

| Requirement | State | Notes |
|---|---|---|
| A1 Register, login, logout, menu | Full | |
| A2 Room list and filters | Full | |
| A3 New booking form and booked times | Full | Uses the optional hours with minutes |
| A4 Booking checks | Full | |
| A5 My bookings | Full | |
| A6 Administration | Full | |
| A7 REST API | Full | Time parameters are `HH:mm` |
| T1 MVC | Full | |
| T2 JDBC | Full | |
| T3 Security | Full | |
| T4 Forms | Full | |
| T5 Build and deployment | Full | No exceptions logged while the database was up |

Bonus extensions: hours with minutes, week calendar, CSRF token, free-room search page, room screen with CORS, weekly booking, password change.