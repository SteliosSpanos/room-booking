# REST web services with Jakarta REST (Jersey) + Jackson

Part A builds a standalone REST API (`library`, own DB, no HTML). Part B makes `studentlab` call it. Both run on the same Tomcat (`/studentlab`, `/library`) and talk only over HTTP.

## 1. Concepts
- HTML pages mix data and presentation; a web service returns only data (JSON) for other programs.
- **REST** = design principles over HTTP (resources as nouns in URLs, HTTP method = action, stateless). **JSON** = text format; Java <-> JSON by Jackson.
- Prefer REST (Jakarta REST, formerly JAX-RS) over SOAP (Jakarta XML Web Services).
- Jakarta REST is a spec (annotations/interfaces); **Jersey** is the implementation. Jersey registers one servlet (`ServletContainer`) in front of the API path and dispatches to our annotated classes using **reflection**. Tomcat is not a full Jakarta EE server, so Jersey jars go in the WAR (not `provided`).

## 2. HTTP methods
| Method | Use | Body | Success | Safe | Idempotent |
|---|---|---|---|---|---|
| GET/HEAD | read (filters as query params `?q=java`) | no | 200 | yes | yes |
| POST | create (URL = collection) | yes | 201 + `Location` | no | no |
| PUT | replace whole resource | yes | 200/204 | no | yes |
| PATCH | change some fields | yes | 200/204 | no | no (by spec) |
| DELETE | remove | no | 204 | no | yes |

Safe = does not change server state; idempotent = repeating gives the same state (client may retry).

## 3. Status codes
200 OK; 201 Created (+`Location`); 204 No Content; 400 bad/unreadable request; 401 not authenticated (missing/wrong key); 403 authenticated but forbidden; 404 not found; 405 method not allowed; 406 cannot produce requested `Accept`; 409 conflict with current state (duplicate, no free copy); 415 unsupported `Content-Type`; 422 valid syntax, invalid data; 500 server bug (never send a stack trace). Never answer 200 with an error in the body. Pick 400 or 422 for validation and stay consistent.

Error body, same shape everywhere: `{"status":404,"error":"...","fields":{"title":"..."}}` (`fields` only for 422).

Headers: `Content-Type` (body format), `Accept` (wanted format), `Location` (new resource URL), `X-API-Key`, `Origin`.

## 4. URL design
Nouns, plural, method gives the action: `GET /books`, `GET /books/{id}`, `POST /books`, `PUT /books/{id}`, `DELETE /books/{id}`. Sub-resource: `/students/{am}/loans`. State changes that keep history use `PATCH` (return a loan = set `returned`), not `DELETE`.

## 5. Main annotations
`@ApplicationPath("/api")` on a class extending `Application`; `@Path` (class/method, `{id}` variables); `@GET @POST @PUT @PATCH @DELETE`; `@PathParam`, `@QueryParam`; `@Produces/@Consumes(MediaType.APPLICATION_JSON)`; `@Provider` for filters/mappers. `@PathParam("id") int id` with `/abc` gives 404 automatically.

Jackson: Java -> JSON uses getters (records work, no setters needed); JSON -> Java uses a no-arg constructor + setters (or record constructor). `@JsonProperty` renames, `@JsonIgnore` hides (e.g. `passwordHash`), `@JsonInclude(NON_NULL)`. `ObjectMapper` can be used directly in servlets/clients.

## 6. Testing tools
Browser sends only GET; use `curl`, Postman or similar for others:
```bash
curl -i http://localhost:8080/library/api/books
curl -i -X POST -H "Content-Type: application/json" -d '{"title":"..."}' http://localhost:8080/library/api/books
curl -i -X DELETE http://localhost:8080/library/api/books/5
```

## 7. Calling a web service
From the browser (`fetch`, subject to same-origin/CORS) or from the server (Java `HttpClient`). **Origin** = scheme + host + port. The browser blocks JS from reading responses of another origin unless the API sends `Access-Control-Allow-Origin`. Servers are not subject to CORS.

---
# Part A: the `library` API

## 8. Rules and endpoints
| Method | URL (under `/library/api`) | Action | Success | Errors |
|---|---|---|---|---|
| GET | `/books`, `/books?q=java` | list / search title+author | 200 | |
| GET | `/books/{id}` | one book | 200 | 404 |
| POST | `/books` | create | 201+Location | 400,409,415,422 |
| PUT | `/books/{id}` | replace | 200 | 400,404,409,422 |
| DELETE | `/books/{id}` | delete | 204 | 404,409 |
| POST | `/loans` | borrow `{"am":..,"bookId":..}` | 201+Location | 400,404,409,422 |
| GET | `/loans/{id}` | one loan | 200 | 404 |
| PATCH | `/loans/{id}` | return `{"returned":true}` | 200 | 404,409,422 |
| GET | `/students/{am}/loans[?active=true]` | student's loans | 200 | |

Business rules (enforced by the API): each book has `copies`; `available` is computed (copies - unreturned loans), ignored on input; loan lasts 14 days (after that `overdue`); max 3 active loans per student and a free copy required, else 409; a book with active loans cannot be deleted or have copies reduced below them (409); duplicate ISBN 409; `{"returned":false}` or `{}` -> 422.

## 9. Project
Own Maven WAR + own DB `library` (MySQL, `SET NAMES utf8mb4` when loading the script). `pom.xml` (Tomcat 10.1 -> Jersey 3.1.x; 4.x is for Jakarta EE 11/Tomcat 11):
- `jakarta.servlet-api 6.0.0` provided
- `org.glassfish.jersey.containers:jersey-container-servlet` (`${jersey.version}` 3.1.12)
- `org.glassfish.jersey.inject:jersey-hk2` (without it: `InjectionManagerFactory not found`)
- `org.glassfish.jersey.media:jersey-media-json-jackson`
- `com.mysql:mysql-connector-j 8.4.0`
- `com.fasterxml.jackson.datatype:jackson-datatype-jsr310` (same Jackson version as the one Jersey brings; here 2.19.1)

No JSTL, no JSP. `context.xml` holds DB settings (JNDI, as in doc 02); `web.xml` is empty.

```java
@ApplicationPath("/api")
public class LibraryApplication extends Application {
    @Override public Map<String,Object> getProperties() {
        return Map.of("jersey.config.server.wadl.disableWadl", true);   // silences a JAXB warning
    }
}
```
Jersey scans for `@Path` and `@Provider` classes itself.

Structure: `model` (records `Book`, `Loan`, ...), `repository` (static methods, `PreparedStatement`, try-with-resources as in doc 02), `resource` (play the role of controllers), `error`, `filter`, `config`.

## 10. Dates in JSON
Without configuration, `LocalDate/LocalDateTime` fail with 500. Add a `JacksonConfig` (`ContextResolver<ObjectMapper>`, `@Provider`) with `JavaTimeModule` registered and `WRITE_DATES_AS_TIMESTAMPS` disabled (ISO-8601 strings).

## 11. Errors as JSON
`ApiError(int status, String error, Map<String,String> fields)` record with `@JsonInclude(NON_NULL)`. `ApiException extends RuntimeException` carries status (+fields). An `ExceptionMapper<ApiException>` builds the response; additional mappers turn Jackson parse errors into 400, and any other `Throwable` into a generic 500 (log it, do not leak the stack trace).

## 12. Resources
```java
@Path("/books") @Produces(APPLICATION_JSON) @Consumes(APPLICATION_JSON)
public class BookResource {
    @GET public List<Book> list(@QueryParam("q") String q) { return BookRepository.findAll(q); }
    @GET @Path("/{id}") public Book get(@PathParam("id") int id) { /* throw new ApiException(404, ...) if missing */ }
}
```
Controller vs resource: `@WebServlet` -> `@Path`; `getPathInfo()+parseInt` -> `@PathParam`; `getParameter` -> `@QueryParam`; forward to JSP -> `return object`; `sendError(404)` -> `throw new ApiException(404, ...)`.
- POST: validate (422 with `fields`), check duplicates (409), save, return `Response.created(uri).entity(book).build()` (201 + `Location` via `UriInfo`).
- PUT: 404 if absent, validate, conflicts 409, return updated book. DELETE: 204, 409 if loans exist.
- `LoanResource`: `POST /loans` (checks book exists 404, free copy and student limit 409, body fields 422), `@PATCH /{id}` (only `{"returned":true}`; already returned -> 409), `GET /students/{am}/loans`. `@PATCH` exists in Jakarta REST since 2.1.
- Check order for a borrow: 422 (body) -> 404 (book) -> 409 (rules).

---
# Part B: `studentlab` calls the library

Starting point: studentlab with students, courses, users, login (doc 04 end state).
- Add Jackson (`jackson-databind` + `jackson-datatype-jsr310`) to studentlab's pom (no Jersey there to bring it).
- Own `Loan` class in studentlab (only needed fields, `@JsonIgnoreProperties(ignoreUnknown = true)`): the two systems share only the JSON **contract**, not code.
- `LibraryClient` (single place for all calls): `java.net.http.HttpClient`, base URL from config (`context.xml`), maps non-2xx responses to a `LibraryException` carrying the API's `error` text; methods `loansOf(am)`, `borrow(am, bookId)`, `giveBack(loanId)`. Set connect/request timeouts; handle library down gracefully (show message, not 500).
- Student page controller loads loans in `showPage`; JSP shows loan table (overdue in red) and a flash message (kept in session, removed once shown).
- `BorrowController` / `ReturnController`: POST -> call API -> store success/error flash in session -> **redirect** back to the student page (PRG).
- Book `<select>` is filled in the browser with `fetch('/library/api/books')`: needs CORS (below) if origins differ (`localhost` vs `127.0.0.1` counts as different).

## Extension: API key
All write methods (POST/PUT/PATCH/DELETE) require header `X-API-Key`; reads stay open.
- `Settings.get(name)` helper reads `java:comp/env` values (`API_KEY` in library `context.xml`).
- `ApiKeyFilter implements ContainerRequestFilter` (`@Provider`): skip GET/HEAD/OPTIONS; compare key with `MessageDigest.isEqual` (constant time); on mismatch `request.abortWith(401 + ApiError JSON)`.
- studentlab `LibraryClient` sends the key from its own config (`LIBRARY_API_KEY`) on write requests; without it the UI shows "Missing or wrong X-API-Key". Key never goes to the browser.

## Extension: CORS
`CorsFilter implements ContainerResponseFilter` (`@Provider`): if request has `Origin`, method is GET and origin is in the `ALLOWED_ORIGINS` list (comma-separated in `context.xml`), add `Access-Control-Allow-Origin: <origin>` and `Vary: Origin`. Allow only reads from browsers; writes come from servers with the API key. Verify with `curl -H "Origin: ..."`: allowed origin gets the header, `evil.example` gets nothing (browser then blocks the response).

## Common problems
- Library: `InjectionManagerFactory not found` (missing `jersey-hk2`); 500 with dates (no JavaScript time module / `JacksonConfig`); 404 on `/library/api/...` (missing `@ApplicationPath`, wrong context path); 415 (missing `Content-Type: application/json`); garbled Greek via curl (`SET NAMES utf8mb4`, UTF-8 terminal).
- studentlab: library not running (connection refused -> friendly message); 401 (missing API key); CORS error in console (origin not in `ALLOWED_ORIGINS`, host mismatch `localhost` vs `127.0.0.1`).