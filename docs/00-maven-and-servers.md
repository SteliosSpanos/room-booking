# Maven, Jetty and Tomcat

# Part 1: Maven

## 1. What Maven does
Build tool: downloads dependencies (and their transitive dependencies), compiles, runs tests, packages (`.jar`/`.war`). Follows *convention over configuration*: files in the standard folders need almost no setup. Same command works in any IDE/OS.

## 2. Install
- JDK 21+ (`java -version`, `javac -version`) and Maven 3.9.x (download, unzip, add `bin` to `PATH`; or `apt install maven`, `pacman -S maven`, `brew install maven`). Check with `mvn -v` (shows Maven and the JDK it uses).
- `PATH`: folders searched for programs (`mvn: command not found` = Maven `bin` not in it). `JAVA_HOME`: the JDK root folder (not `bin`), used by Maven and Tomcat.
- Linux/macOS (`~/.bashrc` or `~/.zshrc`, then `source` it):
```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk        # macOS: $(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$HOME/opt/apache-maven-3.9.11/bin:$PATH"
```
- Windows: Environment Variables -> new `JAVA_HOME`; add `%JAVA_HOME%\bin` and Maven `bin` to `Path`; open a new terminal.
- IntelliJ, Eclipse, NetBeans, VS Code (Extension Pack for Java) open a Maven project by its `pom.xml` folder.

## 3. `pom.xml`
Project identity. Minimum: `modelVersion 4.0.0`, coordinates, `packaging`, properties (`maven.compiler.release=21`, `project.build.sourceEncoding=UTF-8`), `dependencies`, `build`.

| Coordinate | Meaning | Example |
|---|---|---|
| `groupId` | organization, reversed domain | `gr.uniwa.ice` |
| `artifactId` | project name | `webapp1` |
| `version` | `-SNAPSHOT` = in development | `1.0-SNAPSHOT` |

`packaging`: `jar` (default), `war` (web app), `pom` (parent/multi-module).

## 4. Folder structure
```
pom.xml
src/main/java        Java code
src/main/resources   config files, .properties (on classpath)
src/main/webapp      (war only) JSP, HTML, CSS, JS, WEB-INF/web.xml
src/test/java        tests
src/test/resources
target/              all Maven output (classes, .jar/.war, reports); add to .gitignore
```
Classpath = folders and jars Java searches for classes/resources; Maven builds it (compiled classes, resources, dependency jars).

## 5. Lifecycle, phase, plugin, goal
| Maven | Like in Java | Role |
|---|---|---|
| Plugin | class | does the work (compiler, surefire, war) |
| Goal | method of a plugin | one task, written `plugin:goal` (`compiler:compile`) |
| Phase | named step, does nothing by itself | position in a lifecycle |
| Lifecycle | ordered list of phases | fixed in Maven |
| Binding | which goals run in which phase | decided mostly by `<packaging>` |

- Built-in lifecycles: `clean` (`pre-clean`, `clean`, `post-clean`), `default` (the build; name means "main", not "implicit"), `site`. Plain `mvn` with no phase fails and lists the phases.
- `default` phases in order: `validate`, `compile`, `test`, `package`, `verify`, `install` (to `~/.m2`), `deploy` (to remote repo). Asking for a phase runs **all earlier phases** too. In the command line you write phases, never lifecycle names (`mvn clean` = run lifecycle up to phase `clean`).
- Bindings for `war` packaging: `resources:resources` + `compiler:compile` (compile); `resources:testResources` + `compiler:testCompile` + `surefire:test` (test); `war:war` (package, `jar:jar` for jar); `install:install`; `deploy:deploy`; `clean:clean`.
- Phase vs goal: `mvn package` runs the whole chain; `mvn war:war` runs only that goal (no compile/test, may package stale classes). Phases and goals can be mixed and run in the order written: `mvn clean package dependency:tree`.
- Goal prefix = short plugin name (`maven-dependency-plugin` -> `dependency`). Official plugins work anywhere; third-party prefixes (`jetty:`) work only if the plugin is declared in the `pom.xml`, so `mvn jetty:run` works only inside the project.
- See the real build plan without running it: `mvn fr.jcgay.maven.plugins:buildplan-maven-plugin:list-phase -Dbuildplan.tasks=clean,package`. Never write `mvn deploy <goal>`: `deploy` there is a phase and would run the whole build and fail at deploy.
- Inspect: `mvn help:describe -Dcmd=clean`, `mvn help:effective-pom`.

## 6. Dependencies and scopes
```xml
<dependency><groupId>com.google.code.gson</groupId><artifactId>gson</artifactId><version>2.11.0</version></dependency>
```
Find coordinates at central.sonatype.com or mvnrepository.com.

| Scope | Compile | Test | In package | Use |
|---|:-:|:-:|:-:|---|
| `compile` (default) | yes | yes | yes | normal libraries |
| `provided` | yes | yes | no | server supplies it (Servlet API) |
| `runtime` | no | yes | yes | JDBC drivers |
| `test` | no | yes | no | JUnit, Mockito |

For web apps `jakarta.servlet-api` must be `provided` (Tomcat/Jetty already have it).

## 7. Repositories
Local: `~/.m2/repository` (cache; delete a library's folder to force re-download). Remote: Maven Central (`https://repo.maven.apache.org/maven2`) by default.

## 8. Command line
`mvn [options] <phase or goal> [...]`. Phase = bare name (runs up to it); goal = `prefix:goal` (only that goal).

| Option | Meaning |
|---|---|
| `-D<name>=<value>` | set a property (`-DskipTests`) |
| `-q` / `-X` / `-e` | quiet / debug / full stack traces |
| `-o` | offline (use `~/.m2` only) |
| `-U` | re-check SNAPSHOT dependencies |
| `-f <pom>` | use a specific pom |
| `-B` | batch mode (CI/scripts) |
| `-v` | Maven and Java version |

| Command | Does |
|---|---|
| `mvn compile` | compile |
| `mvn test` | compile + run tests |
| `mvn package` | compile + test + `.jar`/`.war` in `target/` |
| `mvn clean` | delete `target/` |
| `mvn clean package` | clean build (most common) |
| `mvn clean install` | build + copy to `~/.m2` |
| `mvn package -DskipTests` | skip tests |
| `mvn test -Dtest=HelloServletTest` | one test class |
| `mvn dependency:tree` | dependency tree incl. transitive |
| `mvn versions:display-dependency-updates` | newer dependency versions |

## 9. Archetypes
Project templates via `archetype:generate`:
```bash
mvn archetype:generate -DgroupId=gr.uniwa.ice -DartifactId=hello \
  -DarchetypeArtifactId=maven-archetype-quickstart -DarchetypeVersion=1.5 -DinteractiveMode=false
```
`maven-archetype-quickstart` 1.5 = plain jar app; `maven-archetype-webapp` 1.5 = war web app (used for Servlets/JSP on Tomcat). **Always pass `-DarchetypeVersion`**: the default for webapp is the ancient 1.0 (JUnit 3, 2001-style `web.xml`). The Eclipse Starter for Jakarta EE (start.jakarta.ee) targets full application servers (GlassFish, WildFly, Payara...) and its REST sample does not run on plain Tomcat/Jetty.

---
# Part 2: Running the app (Jetty, Tomcat)

Example project: `webapp1` (one JSP + one servlet `/hello`), built with `mvn package`, `<finalName>webapp1</finalName>`.

## 10. Jetty through Maven
Jetty plugin in `pom.xml` (Jakarta EE 10 / Jetty 12):
```xml
<plugin>
  <groupId>org.eclipse.jetty.ee10</groupId>
  <artifactId>jetty-ee10-maven-plugin</artifactId>
  <version>12.0.16</version>
  <configuration>
    <webApp><contextPath>/webapp1</contextPath></webApp>
  </configuration>
</plugin>
```
- Run: `mvn jetty:run` inside the project folder. Wait for `Started Server`, open `http://localhost:8080/webapp1/` and `/webapp1/hello?name=Maria`. Stop with Ctrl+C.
- Runs straight from `src/main/webapp/` and `target/classes/`: no `.war` needed, no server install.
- JSP/HTML/CSS changes show on browser refresh. Java changes: restart, or auto-reload with `<scan>1</scan>` in `<configuration>` plus `mvn compile` in a second terminal (in-memory data is lost on reload).
- Context path is set explicitly (Jetty does not build a `.war`, so no filename to derive it from); this keeps URLs identical on both servers.
- Port: 8080 default. One run: `mvn jetty:run -Djetty.http.port=9090`. Permanent: add
```xml
<httpConnector><port>9090</port></httpConnector>
```
inside `<configuration>`.

## 11. Jetty vs Tomcat
Both are servlet containers (Servlet, JSP, EL, WebSocket), open source, neither a full Jakarta EE server (no JPA/CDI unless added as dependencies). The **same `.war` runs on both** unchanged (code only uses `jakarta.servlet.*`; both compile JSP with Jasper).

| | Jetty via `mvn jetty:run` | Tomcat (installed) |
|---|---|---|
| Install | none (Maven downloads the plugin) | download + unzip |
| Start | `mvn jetty:run` in project | `catalina.sh run` / `startup.sh` |
| Runs from | project folders, no war | `.war` in `webapps/` |
| JSP/CSS/HTML change | refresh | rebuild + redeploy |
| Java change | restart or scan reload | rebuild + redeploy |
| Apps | one | many at once |
| Config | `pom.xml` plugin | `conf/` (`server.xml`, `tomcat-users.xml`, ...) |
| Browser admin | no | Tomcat Manager |
| Logs | terminal | terminal or `logs/` |

Use Jetty while developing (one command); use Tomcat to see a real deployment (`.war` -> server). Spring Boot embeds Tomcat by default, optionally Jetty.

## 12. Tomcat
**Versions:**

| Tomcat | Servlet API | Packages | Min Java |
|---|---|---|---|
| 9.0 | 4.0 | `javax.*` | 8 |
| 10.1 | 6.0 | `jakarta.*` | 11 |
| 11.0 | 6.1 | `jakarta.*` | 17 |

Use 10.1 or 11 (11 recommended). Tomcat 9 will not work with `jakarta.servlet`.

**Install:** download Core binary from tomcat.apache.org (tar.gz on Linux/macOS, zip on Windows; not the Windows service installer). Unpack to a path without spaces or non-Latin characters (`~/opt/`, `C:\tools\`). That folder is `CATALINA_HOME`:
```
bin/  scripts (startup, shutdown, catalina)     conf/  server.xml, tomcat-users.xml
lib/  Tomcat libs (Servlet API)                 logs/
webapps/  put .war here                         work/  compiled JSPs     temp/
```
Needs `JAVA_HOME`. Set `CATALINA_HOME` too (`export CATALINA_HOME=~/opt/apache-tomcat-11.0.27`; Windows `setx CATALINA_HOME "C:\tools\apache-tomcat-11.0.27"`, then new terminal). On Linux/macOS with a zip: `chmod +x $CATALINA_HOME/bin/*.sh`.

**Start/stop:**

| Linux/macOS | Windows (PowerShell) | Effect |
|---|---|---|
| `$CATALINA_HOME/bin/catalina.sh run` | `& "$env:CATALINA_HOME\bin\catalina.bat" run` | foreground, logs in terminal, Ctrl+C stops |
| `$CATALINA_HOME/bin/startup.sh` | `& "$env:CATALINA_HOME\bin\startup.bat"` | background |
| `$CATALINA_HOME/bin/shutdown.sh` | `& "$env:CATALINA_HOME\bin\shutdown.bat"` | stop |

Check `http://localhost:8080` for the welcome page.

**Deploy:** auto-deploy watches `webapps/`. Copy the war while Tomcat runs (no restart):
```bash
mvn clean package
cp target/webapp1.war $CATALINA_HOME/webapps/          # Windows: Copy-Item target\webapp1.war $env:CATALINA_HOME\webapps\
```
Log shows `HostConfig.deployWAR Deploying web application archive ...`. Open `http://localhost:8080/webapp1/`.

**Context path = war filename:** `webapp1.war` -> `/webapp1/`, `ROOT.war` -> `/` (delete `webapps/ROOT` first). `<finalName>webapp1</finalName>` avoids `/webapp1-1.0-SNAPSHOT/`.

**Dev cycle:** `mvn clean package && cp target/webapp1.war $CATALINA_HOME/webapps/` -> automatic redeploy in seconds. Undeploy: delete the `.war` (Tomcat removes the folder). If stuck: stop Tomcat, delete `webapps/webapp1.war`, `webapps/webapp1/`, `work/Catalina/localhost/webapp1/`, start again.

**Tomcat Manager** (browser deploy):

| UI | URL | Role |
|---|---|---|
| Manager App (list, start/stop/reload/undeploy, upload war) | `/manager/html` | `manager-gui` |
| Host Manager | `/host-manager/html` | `admin-gui` |
| Server Status | `/manager/status` | `manager-gui` or `manager-status` |

No users exist by default. Stop Tomcat, then add before `</tomcat-users>` in `conf/tomcat-users.xml` (outside comments; do not duplicate the root tag):
```xml
<role rolename="manager-gui"/>
<role rolename="admin-gui"/>
<user username="admin" password="choose-a-password" roles="manager-gui,admin-gui"/>
```
Roles are comma separated without spaces; escape `& < "` in passwords or avoid them. Restart (file read at startup). Open `/manager/html`, log in (HTTP Basic), then Deploy -> WAR file -> choose `target/webapp1.war` -> Deploy. After code changes: rebuild, Undeploy, Deploy (or copy to `webapps/`).

| Problem | Cause |
|---|---|
| keeps asking for password (401) | wrong credentials, user inside `<!-- -->`, no restart |
| 403 after login | user lacks role `manager-gui` (typo) |
| 403 from another machine | Manager allows localhost only by default; never remove that on an internet-reachable host |
| need another login | browser caches Basic auth; close all its windows |

Password is plain text in the file: fine for a local machine, use a throwaway one. Real servers disable or tightly protect the Manager.

Command-line deploy: separate user with role `manager-script`:
```xml
<role rolename="manager-script"/>
<user username="deployer" password="SECRET" roles="manager-script"/>
```
```bash
curl -u deployer:SECRET -T target/webapp1.war "http://localhost:8080/manager/text/deploy?path=/webapp1&update=true"
```

**Logs** (`$CATALINA_HOME/logs/`): `catalina.out` (console output incl. `System.out.println`, only with `startup.sh`), `catalina.<date>.log` (Tomcat itself: startup, deploy), `localhost.<date>.log` (app exceptions), `localhost_access_log.<date>.txt` (every request). Follow live: `tail -f $CATALINA_HOME/logs/catalina.out`; Windows: `Get-Content -Wait "$env:CATALINA_HOME\logs\catalina.$(Get-Date -Format yyyy-MM-dd).log"` (`startup.bat` opens its own window and writes no `catalina.out`).

**Change port** in `conf/server.xml`, `<Connector port="8080" protocol="HTTP/1.1" connectionTimeout="20000" redirectPort="8443"/>` (e.g. 8081), then restart. Useful when a `mvn jetty:run` still holds 8080. `server.xml` is read only at startup.

**IDEs:** IntelliJ Ultimate (Run Configuration -> Tomcat Server -> Local, deploy `webapp1:war exploded`; Community uses the Smart Tomcat plugin); Eclipse (Servers -> Apache -> Tomcat v11.0, Run on Server); NetBeans (Tools -> Servers -> Add Server); VS Code (Community Server Connectors). Learn the manual flow first: it is what the IDE does underneath.

## 13. Common problems
| Symptom | Fix |
|---|---|
| `No plugin found for prefix 'jetty'` | run inside the project folder, and check the plugin is in that `pom.xml` |
| `Address already in use` / port 8080 | another server is running; stop it or change the port (Jetty `-Djetty.http.port`, Tomcat `server.xml`) |
| HTTP 500 | read the stack trace in the `jetty:run` terminal or Tomcat logs; look at the `Caused by:` line and your own file line |
| `mvn: command not found` | Maven `bin` not in `PATH` |
| `mvn -v` shows wrong JDK | fix `JAVA_HOME` |
| `jakarta.servlet` not found / Tomcat 9 errors | use Tomcat 10.1+/11 or Jetty 12; Servlet API dependency must be present with `provided` scope |
