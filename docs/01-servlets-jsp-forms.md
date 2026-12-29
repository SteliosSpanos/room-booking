# Servlets + JSP: forms, validation, CRUD, relations

Stack: JDK 21, Tomcat 10.1/11 (NOT 9: it uses `javax.*`, we use `jakarta.*`), Maven WAR, NetBeans.
The example app is `studentlab`: students, grades, courses, using in-memory repositories first.

## 1. Project setup
- Maven `war` project, `finalName` = context path (`/studentlab`).
- `pom.xml` dependencies:
  - `jakarta.servlet:jakarta.servlet-api:6.0.0` scope `provided` (Tomcat supplies it).
  - JSTL: `jakarta.servlet.jsp.jstl:jakarta.servlet.jsp.jstl-api:3.0.2` (exclude `jakarta.el:jakarta.el-api`) + `org.glassfish.web:jakarta.servlet.jsp.jstl:3.0.1`. Not provided: goes in the WAR.
  - `maven-compiler-plugin 3.13.0`, `maven-war-plugin 3.4.0`, `maven.compiler.release=21`, UTF-8 encoding.
- Delete NetBeans boilerplate: the generated `resources` package (JAX-RS sample, fails to compile with this pom) and `beans.xml`. Keep `META-INF/context.xml`.
- `WEB-INF/web.xml` (version 6.0): `request-character-encoding` and `response-character-encoding` = UTF-8 (needed for Greek text), `welcome-file` = `index.html`. Servlets are declared with `@WebServlet`, not here.

## 2. Package layout
`gr.uniwa.ice.studentlab` -> `model` (entities), `repository` (storage), `controller` (servlets). JSPs live in `WEB-INF/views/` so they cannot be requested directly; controllers forward to them.

## 3. MVC flow
- **Controller** (plain Java class extending `HttpServlet`, not the NetBeans servlet wizard): reads input, calls repository, puts data in request attributes, forwards to a JSP.
- **Repository**: static methods over an in-memory `List` (`synchronized` because requests are concurrent). Data is lost on redeploy/restart.
- **JSP**: HTML + JSTL + EL. `${students}`, `<c:forEach>`, `${student.name}` (calls `getName()`), `<c:out>` to escape output (XSS).

URLs in the base app:

| URL | Method | Controller | Action |
|---|---|---|---|
| `/` | GET | static `index.html` | two links (relative, no leading `/`) |
| `/students/new` | GET | `StudentFormController` | forward to empty form |
| `/students/new` | POST | `StudentFormController` | validate, save, redirect |
| `/students` | GET | `StudentListController` | list students |

**Post/Redirect/Get**: after a successful POST, `sendRedirect` to a GET page, so F5 does not resubmit. On validation failure, `forward` back to the form (no redirect, URL stays `/students/new`, `save()` not called).

### Forward vs redirect

- **Forward**: the server hands the request to another servlet/JSP internally. There is one request, and the browser does not know about it.
- **Redirect**: the server answers `302` with a URL, and the browser makes a second, new GET request.

| | `forward` | `sendRedirect` |
|---|---|---|
| Requests | 1 | 2 |
| URL in address bar | unchanged | new URL |
| Request attributes (`req.setAttribute`) | kept | lost |
| F5 repeats | the original request (a POST again) | only the final GET |
| Path | without context path | with context path (`req.getContextPath()`) |

**Success: redirect.** The browser ends on GET `/students`, so F5 reloads the list and does not save twice.

```java
StudentRepository.save(student);
resp.sendRedirect(req.getContextPath() + "/students");
```

**Validation failure: forward.** It is the same request, so the JSP can show `errors` and refill the typed values with `${param.name}`.

```java
req.setAttribute("errors", errors);
req.getRequestDispatcher("/WEB-INF/views/student-form.jsp").forward(req, resp);
return; // without it the code continues to save()
```

## 4. Validation
- Rules live in `Student.validate()` returning `Map<String,String>` (field -> message). Empty map = valid. Controllers just ask the entity.
- Controller puts the map in request attribute `errors`; JSP shows `${errors.name}` next to each field (EL calls `map.get("name")`), and keeps typed values with `${param.name}`.
- `type="email"` makes the browser block bad emails before the request reaches Tomcat. Server-side validation is still required.
- Rules that need the repository (e.g. duplicate email, duplicate AM) belong in the controller, not in `validate()`.

## 5. View / edit / delete by key
- Key = AM (student number, `int`, unique, immutable) = future primary key. Compare ints with `==`.
- **Path variable**: `@WebServlet("/students/*")`; read `request.getPathInfo()` (`/21390001`), strip `/`, parse. `parseIntOrNull` helper returns `null` on bad input; unknown/invalid -> `response.sendError(404)`.
- **Query parameter** for edit: `/students/edit?am=21390001` via `getParameter`.
- Edit form pre-fills from `${student.x}` (GET has no params); on POST failure show `${param.x}`.
- Delete is POST only: GET gets 405 for free from `HttpServlet`.
- Duplicate AM on create -> error "student with this AM already exists"; non-numeric AM -> "must be a positive integer".

## 6. One-to-many (Student -> Grade)
- `Grade` holds `studentAm` only (a foreign key), not a `Student` object.
- `GradeRepository.findByStudentAm(am)` = `SELECT * FROM grade WHERE student_am = ?`.
- Student page (`/students/{am}`) handles GET (show grades + average) and POST (add grade, then redirect to the same URL). Form action is `/students/${student.am}`.

## 7. Many-to-many (Student <-> Course)
- Free-text course names are replaced with `Course` (surrogate `id`, `title`, `ects`).
- `Enrollment(studentAm, courseId, grade)`: two foreign keys, no own id; the pair is unique. `EnrollmentRepository.find(am, courseId)` checks both.
- Student page has two POST forms to the same URL; hidden field `action` = `enroll` or `grade` tells `doPost` which one.
- JSP can look up by key: `${courses[e.courseId].title}` = `courses.get(id).getTitle()`.

## 8. Common problems
- `package jakarta.ws.rs does not exist`: NetBeans `resources` package not deleted.
- `package jakarta.servlet does not exist`: old pom not replaced, or no Clean and Build yet.
- 404 on `/students*`: wrong context path or `@WebServlet` value.
- Greek shows as `???`: missing UTF-8 settings in `web.xml`.
