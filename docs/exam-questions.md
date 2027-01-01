# Likely exam questions

Study notes for the oral exam. The assignment says you will run the application, explain parts of the code and possibly make a small change on the spot.

## General and MVC

**What happens from the moment the browser asks for `/rooms`?**
Tomcat receives the request, runs `AuthenticationFilter` and then `CsrfFilter`, and calls `RoomController.doGet`. The controller reads the filters from the URL, calls `RoomRepository.findAll`, puts the list in the request and forwards to `rooms.jsp`, which produces the HTML.

**What are Model, View and Controller here?**
Model: the classes in `model/` and `repository/`. View: the JSP files. Controller: the servlets. Controllers contain no SQL or HTML, and repositories know nothing about HTTP.

**Who creates the servlets? Where is `main`?**
There is no `main`. Tomcat loads the WAR, finds the servlets through `@WebServlet` and the filters through `web.xml`, and creates them itself.

**Difference between forward and redirect?**
A forward stays on the server: the same request goes on to a JSP, so request attributes are still there. A redirect answers 302 and the browser sends a new `GET`.

**What is Post/Redirect/Get and why use it?**
After a successful `POST` we redirect. Reloading the page then repeats a harmless `GET`, not the booking.

**How does the success message survive a redirect?**
The controller stores `flash` in the session. `header.jspf` shows it and removes it, so it appears once.

**Request scope or session scope?**
Request: data for one page, such as `rooms` and `errors`. Session: data that must live across requests, such as `user`, `csrfToken`, `returnTo` and `flash`.

**Why are the JSP files under `WEB-INF`?**
A browser cannot open them directly, so a page is only shown after its controller has run.

## Filters

**Why two different path lists in the two filters?**
They answer different questions. `AuthenticationFilter` asks whether a path is open without login. `CsrfFilter` asks whether it can ignore the path completely.

| Path | Without login | CSRF check | Reason |
|---|---|---|---|
| `/`, `/index.jsp` | yes | yes | Public page with HTML; a logged-in user sees the logout form there |
| `/login`, `/register` | yes | yes | Not logged in yet, but the form is a `POST` that another site could forge |
| `/api/*` | yes | no | Read-only public data, for programs without a session |
| `/css/*`, `/js/*` | yes | no | Static files |
| All other pages | no | yes | Protected |

**Why does a visitor get a session before logging in?**
The login form needs a CSRF token, and the token is kept in the session.

**Why is `/api` safe without a CSRF check?**
CSRF makes your browser change something using your cookie. The API only reads.

**Why `startsWith("/api/")` with the trailing slash?**
So that a path such as `/apixyz` does not become public by accident.

**In what order do the filters run?**
In the order of the `filter-mapping` elements in `web.xml`: authentication, CSRF, admin. `@WebFilter` gives no guaranteed order, which is why they are declared there.

**What does an anonymous `POST /bookings` get?**
302 to the login page. The authentication filter stops it before the token is checked.

**Why does a `USER` get 403 and not the login page?**
They are already logged in. They simply have no permission.

**What is `chain.doFilter`?**
It passes the request to the next filter or to the servlet. If a filter does not call it, the request stops there.

## Sessions, passwords and security

**How does the server know who I am on the next request?**
The browser sends the `JSESSIONID` cookie. Tomcat finds the matching `HttpSession`, which holds the `user` object.

**What is session fixation and how is it prevented?**
An attacker gets you to use a session ID they already know. `changeSessionId()` at login makes that ID useless.

**What do `HttpOnly` and `SameSite=Lax` do?**
`HttpOnly`: JavaScript cannot read the cookie. `SameSite=Lax`: the cookie is not sent with a `POST` coming from another site.

**How are passwords stored?**
As bcrypt hashes with cost 12. bcrypt generates a salt and stores it inside the hash, so there is no separate salt column.

**Why bcrypt and not `SHA2()`?**
SHA-2 is fast, so guessing is cheap. bcrypt is deliberately slow and salted.

**Why is there a `DUMMY_HASH` in `LoginController`?**
An unknown username is checked against it, so both kinds of failure take about the same time and nobody can find out which usernames exist.

**Why is the password at most 72 bytes?**
bcrypt ignores anything after that. It is bytes, not characters: a Greek letter takes two in UTF-8.

**Why is the `User` in the session created without the hash?**
The session does not need it. It is read again from the database for a password change.

**Why is `User` `Serializable`?**
Tomcat may save sessions to disk, for example at a restart.

**Why are the other sessions logged out after a password change, and how?**
Someone who already logged in with the old password must not stay in. `users.password_version` goes up with every change and each session keeps the number it had at login. `AuthenticationFilter` compares them and calls `session.invalidate()` if they differ. The session that made the change gets the new number.

**Why a number in the database and not a list of sessions in memory?**
It survives a restart, works with more than one server, and needs no bookkeeping. The price is one small `SELECT` for each page request of a logged-in user. `/api`, `/css` and `/js` are skipped.

**Why does `updatePassword` have `AND password_version = ?`?**
If two sessions change the password at the same time, only the first changes the row.

**What is `returnTo` and why is it checked?**
It remembers the page you asked for before login. The check accepts only addresses inside this application, which prevents an open redirect.

**How are XSS and SQL injection prevented?**
User text is printed with `<c:out>`, or with `textContent` in JavaScript. SQL uses only `PreparedStatement` parameters.

**How can a user not cancel someone else's booking by changing the id?**
The `UPDATE` has `WHERE id = ? AND user_id = ?`, and the user id comes from the session.

**Why must changes use `POST`?**
A `GET` can be triggered by a link or an image, and it can be repeated or cached.

## Database and JDBC

**Where are the connection settings?**
In `META-INF/context.xml`. Tomcat builds a pool from it and publishes it under the JNDI name `java:comp/env/jdbc/roombooking`. `DatabaseConnection` looks it up once.

**What does closing a pooled connection do?**
It returns the connection to the pool.

**Why try-with-resources?**
Connections, statements and result sets are closed even if an exception is thrown.

**What happens to an `SQLException`?**
Pages wrap it in a `ServletException`, and `web.xml` shows `error.jsp`. The API's `ErrorMapper` logs it and answers 500 in JSON.

**Why `(? IS NULL OR type = ?)`?**
One fixed SQL text serves both cases, with and without a filter, so no strings are concatenated.

**How is a duplicate username or room code handled?**
The `UNIQUE` constraint raises `SQLIntegrityConstraintViolationException`, and the repository returns `false`. Checking first with a `SELECT` could fail when two requests arrive together.

**Why can a room with upcoming bookings not be deleted?**
The `DELETE` has a `NOT EXISTS` on active bookings that have not ended. Older bookings go with the room through `ON DELETE CASCADE`.

## Booking logic

**When do two bookings overlap?**
Same room, same date, both active, and `startA < endB` and `startB < endA`. So 10:00-12:00 and 12:00-14:00 do not overlap.

**Two users press "Book" at the same moment. What happens?**
`create` starts a transaction and locks the room row with `SELECT ... FOR UPDATE`. The second request waits there until the first commits, and then sees the new booking.

**Why `setAutoCommit(false)`, `commit` and `rollback`?**
The check and the inserts must succeed or fail together. With weekly bookings, either every week is saved or none.

**Why check on the server when the form already has `min`, `max` and `required`?**
A request can be sent without the form, for example with `curl`.

**Why is cancelling an `UPDATE` and not a `DELETE`?**
The assignment asks to keep the row. Only `ACTIVE` bookings occupy a room.

**Can a booking that is running now be cancelled?**
Yes. It stays under upcoming until it ends, and cancelling it frees the room. The assignment only says that upcoming bookings can be cancelled, so this is our reading of it. The whole booking is then marked `CANCELLED`, including the time already used.

**Can an admin lower the capacity of a booked room?**
Not below the number of people in an active booking that has not ended. `AdminRoomController` checks this with `BookingRepository.hasActiveBookingWithMorePeople` and shows an error on the capacity field.

**How are "My bookings" split and ordered?**
`findByUser` returns them oldest first. `MyBookingsController` adds a booking that has not ended to the end of `upcoming`, so the soonest is first. It adds an ended one with `past.add(0, b)`, at the front, so the newest is first.

**What does `add(0, b)` cost on an `ArrayList`?**
Every element already in the list moves one place, so building a long list this way is O(n²). For one user's bookings that does not matter. `past.reversed()` (Java 21) after the loop would be the alternative.

**Where does the user go after changing the password?**
A redirect to `/`. `index.jsp` includes `header.jspf`, which shows the `flash` message "Password changed.".

## REST API and JavaScript

**How is Jersey turned on?**
`RestApplication` has `@ApplicationPath("/api")`. Jersey finds the classes with `@Path` and `@Provider`.

**How does a `Room` become JSON?**
Jackson calls the getters. `getCode()` becomes `"code"`.

**Why is `JacksonConfig` needed?**
Jackson needs `JavaTimeModule` for `LocalDate` and `LocalTime`.

**Why are query parameters read as `String`?**
With `int`, Jersey answers 404 to a value such as `abc`. We parse it ourselves and answer 400.

**Why does `/rooms/available` not go to `/{id}`?**
Jersey prefers a literal path over a template.

**Why records such as `BookedHours`?**
They contain only what may be public. Returning `Booking` would expose the user, purpose and number of people.

**How does `/status` find `until` with back-to-back bookings?**
The bookings are sorted by start time. When the room is busy and the next booking starts exactly at `until`, `until` moves to its end.

**What is CORS and why does the room screen need it?**
A browser lets a page read an answer from another origin only if the server allows it. `CorsFilter` adds `Access-Control-Allow-Origin` for the origins listed in `context.xml`. CORS does not stop `curl`.

**What does `fetch` do on the booking page?**
When the room or date changes, `booking.js` asks the API for the booked times and updates the page without reloading it.

**Why `event.preventDefault()` in `search.js`?**
It stops the normal form submit, which would reload the page.

## Build and deployment

**What does `provided` mean in `pom.xml`?**
Needed to compile but not packed into the WAR. Tomcat already has the Servlet API. The MySQL driver is copied into Tomcat's `lib/`, because Tomcat creates the pool.

**Why is JSTL not `provided`?**
Tomcat does not include it.

**Why `jakarta.*` and not `javax.*`?**
Tomcat 10 and later use the Jakarta names. `javax.naming` and `javax.sql` stay, because they belong to Java itself.

## Choices that differ from the basic assignment

**Why times with minutes?**
It is the optional extension. The columns are `TIME`, Java uses `LocalTime`, and the API takes `HH:mm`. So `/status` takes `time=11:00` instead of `hour=11`, and `start=10` is refused.

**Which other extensions are there?**
Week calendar, CSRF token, free-room search page, room screen with CORS, weekly booking and password change.

## Small changes you might be asked to make

Try each one before the exam, then undo it.

| Task | Where to change |
|---|---|
| Change the opening hours | `BookingController`, `RoomResource`, `CalendarController`, the `min` and `max` in `booking-form.jsp` and `search.jsp`, the loop in `booking.js`, the `CHECK` in `schema.sql`, the error messages |
| Add a room type | `RoomType` and the `CHECK` in `schema.sql`; the lists in the pages follow by themselves |
| Allow up to 20 weeks | `MAX_WEEKS` in `BookingController` and `max` in `booking-form.jsp` |
| Require passwords of 10 characters | `RegisterController` and `PasswordController` |
| Add a filter by name to the room list | `rooms.jsp`, `RoomController`, `RoomRepository.findAll` and its other callers |
| Show the room name in "My bookings" | All three `SELECT`s that use `map` in `BookingRepository`, `map` itself, `Booking`, `my-bookings.jsp` |
| Add a new public API endpoint | A new method in `RoomResource`; no filter change is needed |
| Change the session timeout | `session-timeout` in `web.xml` |
| Show past bookings oldest first | `past.add(b)` in `MyBookingsController` |
| Change the colours | The variables in `:root` in `style.css`; some shades are written directly in the rules |
