# JDBC + MySQL persistence, JNDI, connection pool

Replaces the in-memory repositories of doc 01 with MySQL. Controllers and JSPs do not change: only repository bodies do (same method names, parameters, return types).

## 1. JDBC in short
- `java.sql.*` are only interfaces (`Connection`, `PreparedStatement`, `ResultSet`); the **driver** (`com.mysql.cj.jdbc.Driver`) implements them. `DriverManager` picks the driver from the URL prefix `jdbc:mysql:`. `java.sql` is part of the JDK (no dependency needed).
- Per request: get connection -> prepare statement -> set params -> execute -> map rows -> close.

## 2. MySQL setup
Install MySQL 8.4 LTS (Windows ZIP without admin, Linux package/generic archive, or Docker). Stop cleanly with `SHUTDOWN;` or `mysqladmin shutdown`.

```sql
CREATE DATABASE IF NOT EXISTS studentlab CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'studentlab'@'localhost' IDENTIFIED BY 'studentlab123';
GRANT ALL PRIVILEGES ON studentlab.* TO 'studentlab'@'localhost';
FLUSH PRIVILEGES;
```
- Always `utf8mb4` (old `utf8` is not full UTF-8). The app never connects as `root`.
- Docker: Tomcat does not appear as `localhost`; create the user as `'studentlab'@'%'`.

```sql
CREATE TABLE students (
  am INT PRIMARY KEY, name VARCHAR(100) NOT NULL,
  surname VARCHAR(100) NOT NULL, email VARCHAR(255) NOT NULL);
```
One class = one table; one object = one row. `rs.getInt/getString` to read, `ps.setInt/setString` to write. PK violation: `Duplicate entry ... for key 'PRIMARY'`. The DB is the last validation layer after `validate()`.

### 2.1 Setup with Docker
Runs MySQL in a container instead of installing it. It creates the database and the user for you, so skip the `CREATE DATABASE` / `CREATE USER` / `GRANT` statements above.

1. Put the passwords in a `.env` file in the project root. Compose reads it automatically. Choose your own values:
```bash
MYSQL_ROOT_PASSWORD=change-me-root
MYSQL_PASSWORD=change-me-app
```
Add `.env` to `.gitignore` so it is never committed. To show teammates which variables are needed, commit a `.env.example` with the same names and empty values.

2. Create `compose.yaml` in the project root (no passwords in it, so it is safe to commit):
```yaml
services:
  db:
    image: mysql:8.4
    command: --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD:?set it in .env}
      MYSQL_DATABASE: studentlab
      MYSQL_USER: studentlab
      MYSQL_PASSWORD: ${MYSQL_PASSWORD:?set it in .env}
    ports:
      - "127.0.0.1:3306:3306"   # reachable only from this machine
    volumes:
      - db-data:/var/lib/mysql
    healthcheck:
      test: ["CMD-SHELL", "MYSQL_PWD=\"$$MYSQL_ROOT_PASSWORD\" mysqladmin ping -h 127.0.0.1 -uroot"]
      interval: 5s
      retries: 20

volumes:
  db-data:
```
3. Start it and wait until the status is `healthy` (the first start takes longer):
```bash
docker compose up -d
docker compose ps
```
4. Open a MySQL shell and create the tables (the `CREATE TABLE` statements of this doc):
```bash
docker compose exec db mysql -u studentlab -p studentlab   # asks for MYSQL_PASSWORD
```
5. Daily use:

| Command | Effect |
|---------|--------|
| `docker compose stop` / `start` | stop / start, data kept |
| `docker compose down` | remove the container, data kept in the volume |
| `docker compose down -v` | remove the container **and delete all data** |
| `docker compose logs -f db` | follow the server log |

- Tomcat/Jetty on your machine: the JDBC URL stays `jdbc:mysql://localhost:3306/studentlab?...` (section 4).
- Tomcat also in a container: it must be on the same Docker network (e.g. a second service in the same `compose.yaml`), and the URL host is the service name: `jdbc:mysql://db:3306/studentlab?...`.
- Port 3306 already in use (local MySQL running): use `"127.0.0.1:3307:3306"` and port `3307` in the JDBC URL.
- The `MYSQL_*` variables apply only when the volume is empty. To change them later, run `docker compose down -v` (deletes the data) and start again.
- Use the `MYSQL_PASSWORD` from `.env` wherever this doc shows `studentlab123` (sections 4 and 7). Those files hold the password in plain text too: do not commit a real one.
- `.env` keeps passwords out of git, but `docker inspect` still shows them. That is fine for local development; on a real server use Docker secrets (`MYSQL_PASSWORD_FILE`, `MYSQL_ROOT_PASSWORD_FILE`).

## 3. Driver dependency
```xml
<dependency><groupId>com.mysql</groupId><artifactId>mysql-connector-j</artifactId><version>8.4.0</version></dependency>
```
No `provided` scope at first (it goes in `WEB-INF/lib`). It becomes `provided` once the driver moves to Tomcat `lib/` (section 7).

## 4. Connection settings via JNDI (first version)
`META-INF/context.xml`:
```xml
<Context path="/studentlab">
  <Environment name="DB_URL" type="java.lang.String" override="false"
    value="jdbc:mysql://localhost:3306/studentlab?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;serverTimezone=UTC"/>
  <Environment name="DB_USER" value="studentlab" type="java.lang.String" override="false"/>
  <Environment name="DB_PASSWORD" value="studentlab123" type="java.lang.String" override="false"/>
</Context>
```
- `&` must be written `&amp;` in XML or the app does not start.
- `useSSL=false` only OK for localhost; `allowPublicKeyRetrieval=true` needed by MySQL 8 without SSL.
- **Context** = the app's slot inside Tomcat. **JNDI** = name -> value directory; Tomcat registers entries from `context.xml`, code does `new InitialContext().lookup("java:comp/env")` then `lookup("DB_URL")`.
- Config stays out of Java code (security, per-environment change without rebuild, no password in git).
- `DatabaseConnection` (package `repository`): reads the three values via JNDI, `Class.forName(driver)`, returns `DriverManager.getConnection(url, user, password)`.
- Temporary `DbTestController` at `/testdb` opens a connection and prints success/error, to test connectivity before touching repositories.

## 5. Repository with JDBC
Every method has the same shape:
```java
try (Connection c = DatabaseConnection.get();
     PreparedStatement ps = c.prepareStatement("SELECT ... WHERE am = ?")) {
    ps.setInt(1, am);
    try (ResultSet rs = ps.executeQuery()) { ... }
} catch (SQLException e) { throw new RuntimeException(e); }
```
- **try-with-resources**: everything in the parentheses is closed automatically in reverse order, even on `return`/exception. Always close connections.
- **PreparedStatement with `?`**: prevents SQL injection (never concatenate user input into SQL); the DB treats values as data.
- **ResultSet**: cursor starts before the first row; `rs.next()` advances, returns false at the end. Map each row to an object (`toStudent(rs)`).
- **executeUpdate** returns affected rows: `update`/`deleteByAm` return `rows == 1` (false = not found).
- **Errors**: `SQLException` is checked; wrap in `RuntimeException` (unchecked) so controllers stay clean; duplicate-key checks via `findByAm` before `save`.
- Drop `synchronized`: each call owns its connection, nothing shared in Java; the DB handles concurrency.

## 6. Extension: courses, enrollments, grades
Design path: requirements -> class diagram -> tables -> model classes -> repositories -> controllers -> JSPs. Rule: one class = one table; a foreign key goes on the "many" side with the same type as the referenced column; create referenced tables first.

```sql
CREATE TABLE courses (
  id INT PRIMARY KEY AUTO_INCREMENT, title VARCHAR(200) NOT NULL,
  ects INT NOT NULL, CHECK (ects BETWEEN 1 AND 30));
CREATE TABLE enrollments (
  student_am INT NOT NULL, course_id INT NOT NULL, grade INT NULL,
  PRIMARY KEY (student_am, course_id),
  FOREIGN KEY (student_am) REFERENCES students (am) ON DELETE CASCADE,
  FOREIGN KEY (course_id)  REFERENCES courses (id),
  CHECK (grade BETWEEN 0 AND 10));
```
- Composite PK = one enrollment per (student, course). `grade NULL` = enrolled, no grade yet (CHECK passes on NULL).
- `ON DELETE CASCADE` on students (deleting a student removes enrollments); no cascade on courses (DB refuses to delete a course with enrollments). This is a design decision.
- DB rejections: FK -> `Cannot add or update a child row: a foreign key constraint fails`; PK -> `Duplicate entry '21390001-1' for key 'enrollments.PRIMARY'`; CHECK -> `Check constraint 'enrollments_chk_1' is violated`.
- Queries: student's courses (`JOIN courses c ON c.id = e.course_id WHERE e.student_am = ?`), course's students (`JOIN students`), average (`AVG(grade)`, ignores NULL, NULL if no grades).
- Repositories get the generated `id` with `Statement.RETURN_GENERATED_KEYS`.
- Controllers: `CourseListController` (`/courses`), course form controller; JSPs `course-list.jsp`, `course-form.jsp`.
- **Shared menu**: `header.jspf` included with `<%@ include file="/WEB-INF/views/header.jspf" %>` at the top of every JSP, so navigation is identical everywhere.

## 7. Extension: connection pool (DataSource)
Problem with `DriverManager`: every call opens a new TCP connection + login (often costlier than the query). Pool = ready-to-borrow open connections; `close()` returns the connection to the pool.

1. Copy `mysql-connector-j-8.4.0.jar` into Tomcat `lib/` (Tomcat creates the pool before the app starts). Make the pom dependency `<scope>provided</scope>` (never driver in both `lib/` and the WAR).
2. Tomcat `conf/server.xml`, inside `<GlobalNamingResources>`:
```xml
<Resource name="jdbc/studentlab" auth="Container" type="javax.sql.DataSource"
  driverClassName="com.mysql.cj.jdbc.Driver"
  url="jdbc:mysql://localhost:3306/studentlab?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;serverTimezone=UTC"
  username="studentlab" password="studentlab123"
  maxTotal="10" maxIdle="5" maxWaitMillis="10000"/>
```
(attribute is `username`, not `user`). `maxTotal` max open connections, `maxIdle` max idle kept, `maxWaitMillis` wait before `SQLException`.
3. App `META-INF/context.xml` holds only a link (no password in the project):
```xml
<Context path="/studentlab">
  <ResourceLink name="jdbc/studentlab" global="jdbc/studentlab" type="javax.sql.DataSource"/>
</Context>
```
4. `DatabaseConnection`: `DataSource ds = (DataSource) ((Context) new InitialContext().lookup("java:comp/env")).lookup("jdbc/studentlab"); return ds.getConnection();` (cache the `DataSource`).
5. `server.xml` and `lib/` are read only at Tomcat start: do a full Tomcat **Restart**, not just Run/redeploy. Symptom otherwise: "DataSource jdbc/studentlab not found". In NetBeans check "Catalina Base" to find the right `conf/`.
- Putting `<Resource>` directly in the app's `context.xml` also works but brings the password back into the project.

## 8. Common problems
Read the `Caused by:` line in the Tomcat output or on `/testdb`. Typical: MySQL not running, wrong password, missing `&amp;`, driver not found (not in WAR/`lib/`), missing restart after `server.xml`/`lib/` change, `???` Greek (charset).
