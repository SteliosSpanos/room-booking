# Sessions, cookies and authentication (Servlets)

Adds users, registration, login/logout, filters, roles and session monitoring to `studentlab` (MySQL, as in doc 02).

## 1. Statelessness and state options
HTTP is stateless: each request is independent. Ways to keep state: hidden form fields (form to form only), URL params (every link, visible), **cookies** (client stores value, user can read/edit it), **server session** (server keeps data, browser keeps only a random ID in a cookie). Real apps use cookie + session = `HttpSession`.

## 2. Cookies
`Set-Cookie` from server, `Cookie` back from the browser automatically. Attributes:
- `Path`, `Domain`: where it is sent (no `Domain` = exact host only).
- `Max-Age`/`Expires`: lifetime; absent = session cookie (deleted when the browser closes); `Max-Age=0` deletes.
- `HttpOnly`: JavaScript cannot read it (XSS defense).
- `Secure`: HTTPS only (must be on in production; off on `http://localhost` or login breaks).
- `SameSite` (`Lax`/`Strict`/`None`): not sent on cross-site POSTs (CSRF defense).
Java: `new Cookie(name, value)`, `response.addCookie`, `request.getCookies()`. Use cookies for harmless preferences; never trust them for identity or put secrets in them.

## 3. HttpSession
- Cookie `JSESSIONID` holds only the ID; data lives in Tomcat memory.
- `request.getSession()` creates one if missing (use when writing, e.g. login). `request.getSession(false)` returns `null` if none (use for checks: filter, logout), avoiding empty sessions/cookies. JSPs create a session by default (`session="true"`), so `JSESSIONID` may appear before login: what counts is whether attribute `user` exists.
- Methods: `setAttribute/getAttribute/removeAttribute`, `invalidate()`, `getId()`, `isNew()`, `getCreationTime()`, `getLastAccessedTime()`, `setMaxInactiveInterval(seconds)`. `request.changeSessionId()` gives a new ID, keeping attributes (needs an existing session).
- A session ends by: `invalidate()` (logout), inactivity timeout (default 30 min, counted from the last request), lost cookie, or app stop/redeploy/reload (sessions are in memory; NetBeans reloads after Java changes, so log in again; `<Manager pathname="SESSIONS.ser"/>` can persist them). Classes stored in a session should implement `Serializable`.

## 4. Scopes
| Scope | Object | Lives | Seen by |
|---|---|---|---|
| request | `HttpServletRequest` | one request (+ forwards) | that request |
| session | `HttpSession` | until logout/timeout | all requests of one browser |
| application | `ServletContext` | while app runs | everyone (needs thread-safe types, e.g. `AtomicInteger`) |
(+ page scope inside a JSP.) EL `${x}` searches page -> request -> session -> application, so `${user}` set in the session works in every JSP. Implicit objects: `requestScope`, `sessionScope`, `applicationScope`, `param`, `cookie`, `header`, `initParam`, `pageContext`.
Guidelines: default to request; session only for per-user data across requests (small!); application for shared, read-mostly data. Request attributes are **lost on redirect**; use the session for a **flash message** (set before redirect, remove after showing).

## 5. Session config in `web.xml`
```xml
<session-config>
  <session-timeout>30</session-timeout>               <!-- minutes (setMaxInactiveInterval uses seconds) -->
  <cookie-config>
    <http-only>true</http-only>
    <attribute><attribute-name>SameSite</attribute-name><attribute-value>Lax</attribute-value></attribute>
    <!-- <secure>true</secure> in production (HTTPS) -->
  </cookie-config>
  <tracking-mode>COOKIE</tracking-mode>                <!-- no ;jsessionid in URLs -->
</session-config>
```
`web.xml` is read at startup: Clean and Build + Run after changes.

## 6. Authentication vs authorization
- **Authentication** = who are you (login: username + password checked in DB, then `session.setAttribute("user", user)`). Failure for APIs = 401; for HTML apps redirect to login.
- **Authorization** = what may you do (checked on every request by filters). Failure = 403 (known user, no permission).
- A filter protects everything in one place instead of a check in every controller (forgetting one leaves a hole). (Container-managed security and Spring Security do the same steps.)

## 7. Attacks and defenses
| Attack | Defense |
|---|---|
| Session hijacking via XSS | escape output (`<c:out>`), `HttpOnly` |
| Sniffing | HTTPS + `Secure` cookie |
| **Session fixation** (attacker plants a known ID, victim logs in with it) | `request.changeSessionId()` at login |
| **CSRF** (other site auto-submits a form with the user's cookie) | `SameSite=Lax/Strict`, anti-CSRF token, POST for changes |
| Stolen DB / password leaks | store only salted slow hashes |
| User enumeration | same error message for unknown user and wrong password |
| Open redirect | `returnTo` set only by the server, never from a request parameter |

Passwords: never store plain text. Use a per-password random **salt** and a deliberately **slow** algorithm (bcrypt, PBKDF2, Argon2), not plain SHA-256. Comparison in constant time.

## 8. Build steps
1. **`web.xml`** session config (section 5) and `index.html` with links.
2. **Table**:
```sql
CREATE TABLE users (
  id INT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(50) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'USER',
  CHECK (role IN ('USER','ADMIN')));
```
`VARCHAR(255)` leaves room for other algorithms; no seed users (hashes are computed in Java; register through the form). A starter DB script `studentlab-start.sql` creates the `studentlab` DB, user and tables if the DB is empty.
3. **`User` class** (`implements Serializable`; fields `id, username, passwordHash, role`; `isAdmin()`; hash never shown/serialized to JSON).
4. **`PasswordHasher`** with jBCrypt (`org.mindrot:jbcrypt:0.4`, not provided):
```java
BCrypt.hashpw(password, BCrypt.gensalt(12));      // "$2a$12$<salt 22><hash 31>"
BCrypt.checkpw(password, stored);                  // catch IllegalArgumentException -> false
password.getBytes(UTF_8).length > 72               // bcrypt silently ignores bytes beyond 72: reject longer passwords
```
The stored string contains algorithm, cost and salt, so cost can be raised later without breaking old hashes (re-hash on successful login).
5. **`UserRepository`**: `findByUsername`, `save` (PreparedStatement; duplicate username caught as an error).
6. **Register** (`/register`, GET form / POST): trim username, validate (length, charset, password length/72-byte limit, confirmation), reject existing username, `hash`, save, redirect to `/login`.
7. **Login** (`/login`):
   - find user, `verify`; same error "Wrong username or password" for both failures; forward back to the form with the error.
   - success: `HttpSession s = request.getSession(); request.changeSessionId(); s.setAttribute("user", user);` (this order: session first, then new ID).
   - redirect (PRG) to `returnTo` from the session if present (then remove it), else `/students`.
8. **Logout** (POST `/logout`): `getSession(false)`, `invalidate()`, redirect to login. Use POST (a GET link can be triggered by other sites).
9. **Menu** (`header.jspf`): shows `${user.username}` and Logout when logged in, Login/Register otherwise.
10. **`AuthenticationFilter`** (extends `HttpFilter`):
    - `PUBLIC_PATHS = /login, /register, /, /index.html` pass through.
    - otherwise `getSession(false)` and check attribute `user`; if present `chain.doFilter(...)`.
    - else for GET store the target (`requestURI + ?query`) as session attribute `returnTo`, then `sendRedirect(contextPath + "/login")`.
11. **Test**: open `/students` logged out -> login page -> after login back to `/students`; wrong password; duplicate registration; logout then Back button must not show protected data; check cookie flags in browser dev tools; `JSESSIONID` value changes after login.

## 9. Roles and 403
- Make an admin by hand: `UPDATE users SET role='ADMIN' WHERE username='...'` (never from the registration form).
- `AdminFilter`: `user != null && user.isAdmin()` -> continue; else `response.sendError(403, ...)` (no redirect to login: the user is already authenticated).
- Apply to admin-only URLs (e.g. delete/edit student, create course).
- **Filter order**: `@WebFilter` gives no order, so declare both filters in `web.xml` (remove `@WebFilter` from `AuthenticationFilter` or it runs twice). Order of `<filter-mapping>` = chain order: Authentication first (else login), then Admin (else 403).
- Hide buttons the user cannot use with `<c:if test="${user.admin}">`. That is only UX; the filter is the real protection.

## 10. Single error page
In `web.xml` map codes/exceptions to one JSP:
```xml
<error-page><error-code>403</error-code><location>/WEB-INF/views/error.jsp</location></error-page>
<error-page><error-code>404</error-code><location>/WEB-INF/views/error.jsp</location></error-page>
<error-page><exception-type>java.lang.Throwable</exception-type><location>/WEB-INF/views/error.jsp</location></error-page>
```
JSP uses `isErrorPage="true"` and request attributes `jakarta.servlet.error.status_code` / `message`. Never show stack traces to users. Error pages must be reachable by the `AuthenticationFilter` (forwarded dispatches are not re-filtered unless configured).

## 11. Session monitoring
`@WebListener SessionListener implements HttpSessionListener, HttpSessionIdListener, HttpSessionAttributeListener` logs: created, destroyed (invalidate or timeout), ID changed (`changeSessionId()` at login), attribute added/replaced/removed. Keep a count of active sessions in the `ServletContext` with `AtomicInteger`. An admin-only `/session` page shows current session ID, creation/last-access time, max inactive interval, attributes and the active-session count, useful to see timeout, fixation defense and scope behavior live.

## 12. Common problems
- Logged out after every code change: NetBeans reloads the app and drops memory sessions.
- Login works but next page redirects to login: cookie not stored (`Secure` set on plain HTTP, or wrong `Path`).
- `IllegalStateException` in `changeSessionId()`: no session yet (call `getSession()` first).
- Filter runs twice or in wrong order: `@WebFilter` plus `web.xml` entries.
- Infinite redirect to `/login`: `/login` missing from `PUBLIC_PATHS`.
- `jbcrypt` not found: dependency missing (rebuild/Reload POM).

