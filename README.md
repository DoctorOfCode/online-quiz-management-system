# Online Quiz Management System (QuizMaster)
### Full-Stack Java Online Assessment & Examination Platform

[![Java](https://img.shields.io/badge/Java-17%20%7C%2021-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.4-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Jakarta Servlets](https://img.shields.io/badge/Jakarta_Servlets-6.0-007396?style=for-the-badge&logo=eclipse-ee4j&logoColor=white)](https://jakarta.ee/)
[![Spring Security](https://img.shields.io/badge/Spring_Security-6.x-6DB33F?style=for-the-badge&logo=spring-security&logoColor=white)](https://spring.io/projects/spring-security)
[![Database](https://img.shields.io/badge/Database-H2%20%7C%20MySQL_8-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://mysql.com/)
[![Tests](https://img.shields.io/badge/JUnit5-19%20Passed-25A162?style=for-the-badge&logo=junit5&logoColor=white)](https://junit.org/junit5/)

A modular, secure, and mobile-responsive assessment platform built with **Spring Boot 3**, **Jakarta Servlets (`@WebServlet`, `@WebListener`)**, **Pure JDBC DAOs (`PreparedStatement` + HikariCP)**, **Spring Data JPA**, **Stateless JWT Authentication**, **Dynamic OOP Scoring Strategies** (`STANDARD` and `NEGATIVE_MARKING`), **Database-Persisted System Settings**, **Background Concurrency Workers**, and a **Bootstrap 5 SPA**.

---

## Architecture Highlights

| Layer / Component | Implementation Overview |
|---|---|
| **Project Structure** | Clean layered separation: `servlet`, `controller`, `service`, `service.scoring`, `service.concurrent`, `dao`, `repository`, `model`, `dto`, `exception`, `config`, and `static/` SPA. See [`docs/ARCHITECTURE_AND_DB_DESIGN.md`](docs/ARCHITECTURE_AND_DB_DESIGN.md). |
| **Database Design & Connectivity** | 9 normalized tables (`users`, `categories`, `quizzes`, `questions`, `options`, `quiz_attempts`, `attempt_answers`, `feedback`, `system_settings`) in [`schema.sql`](src/main/resources/schema.sql) and [`quiz_platform_schema.sql`](quiz_platform_schema.sql), dual H2/MySQL profiles with HikariCP pooling, plus JPA + Pure JDBC DAOs. |
| **Jakarta Servlets** | `com.quiz.servlet`: `PlatformContextListener` (`@WebListener`), `DatabaseHealthServlet` (`/servlets/db-health`), `QuizCatalogServlet` (`/servlets/quiz-catalog`), and `QuizReportServlet` (`/servlets/report-export` HTML & CSV). |
| **UI/UX & Responsiveness** | Responsive Bootstrap 5 SPA with live announcement/maintenance banner, countdown timer, question palette (Answered/Flagged/Unanswered), scoring mode badges, top-3 leaderboard podium, printable PDF certificate (`@media print`), and verified 390px mobile layout (zero horizontal overflow). |
| **Code Quality & Testing** | Javadocs, XSS escaping, SQL-injection-safe `PreparedStatement`s, and **19 passing JUnit 5 integration & servlet tests** (`OnlineQuizApplicationTests` + `ServletIntegrationTests`). |
| **Contribution Guide** | Collaboration guide and coding standards in [`CONTRIBUTING.md`](CONTRIBUTING.md). |

---

## Key Features

- **Role-Based Access Control (RBAC)**:
  - **Student (`ROLE_STUDENT`)**: Browse approved quizzes, filter by category/keyword, take timed exams with question flagging & navigation palette, receive instant breakdown & explanations, earn printable certificates, rate quizzes, and view rankings.
  - **Teacher (`ROLE_TEACHER`)**: Create quizzes (Standard or Negative Marking `-1`), build Single Choice / Multiple Choice / True-False questions, and view candidate attempts. Teacher-created quizzes enter `PENDING_APPROVAL`.
  - **Admin (`ROLE_ADMIN`)**: Approve/reject pending quizzes with constructive feedback, manage users (roles, enable/disable accounts, delete), configure **database-persisted** system settings (brand name, registration toggle, maintenance mode, live announcements), and monitor system health alerts.
- **Dynamic OOP Scoring Engine (`com.quiz.service.scoring`)**:
  - Uses the **Strategy Pattern** + **Factory Pattern** (`ScoringStrategy`, `StandardScoringStrategy`, `NegativeMarkingScoringStrategy`, `ScoringStrategyFactory`) driven by each quiz's `scoring_mode`.
- **Jakarta Servlets (`com.quiz.servlet`)**:
  - Server-side `HttpServlet` endpoints directly wired to `DataSource` and `ResultDAO` for live JDBC diagnostics, searchable HTML/JSON catalog, and downloadable CSV analytics reports.
- **Background Concurrency (`com.quiz.service.concurrent`)**:
  - `QuizAttemptTimeoutMonitor` runs a daemon `ScheduledExecutorService` every 60 seconds to auto-expire abandoned timed quiz sessions safely.

---

## Project Directory Structure

```text
online-quiz-management-system-main/
├── docs/
│   └── ARCHITECTURE_AND_DB_DESIGN.md    # Layered architecture & Mermaid ER diagrams
├── CONTRIBUTING.md                      # Coding standards, Git branching & PR checklist
├── quiz_platform_schema.sql             # Production MySQL 8.x DDL schema (9 tables)
├── pom.xml                              # Maven dependencies (Spring Boot 3.3.4, Java 17)
├── README.md                            # Project documentation & setup guide
└── src/
    ├── main/
    │   ├── java/com/quiz/
    │   │   ├── OnlineQuizApplication.java      # @SpringBootApplication + @ServletComponentScan
    │   │   ├── config/                         # SecurityConfig, JwtTokenProvider, DataInitializer, CorsConfig
    │   │   ├── controller/                     # REST Controllers (/api/*)
    │   │   ├── dao/                            # Pure JDBC DAO interfaces & PreparedStatement impls
    │   │   ├── dto/                            # Validated Request/Response DTOs
    │   │   ├── exception/                      # GlobalExceptionHandler & custom exceptions
    │   │   ├── model/                          # JPA Entities (User, Category, Quiz, Question, Option, Attempt*, Feedback, SystemSettings)
    │   │   ├── repository/                     # Spring Data JPA Repositories
    │   │   ├── service/                        # Business logic, scoring strategies & concurrency monitor
    │   │   └── servlet/                        # Jakarta HttpServlets & @WebListener
    │   └── resources/
    │       ├── application.properties          # Active profile selector & JWT settings
    │       ├── application-h2.properties       # In-memory H2 & Web Console config
    │       ├── application-mysql.properties    # MySQL 8 + HikariCP connection pool config
    │       ├── schema.sql                      # Portable H2/MySQL DDL reference
    │       └── static/                         # Responsive SPA (index.html, css/styles.css, js/*.js)
    └── test/java/com/quiz/
        ├── OnlineQuizApplicationTests.java     # 16 end-to-end API, security, scoring & settings tests
        └── ServletIntegrationTests.java        # 3 Jakarta Servlet & listener integration tests
```

---

## Prerequisites & How to Run

### Prerequisites
- **Java Development Kit (JDK)**: Java 17 or Java 21 (recommended)
- **Apache Maven 3.8+** (or an IDE with Maven support such as IntelliJ IDEA / VS Code / Antigravity)
- **MySQL 8.0+** *(optional — only needed when switching from default H2 to the `mysql` profile)*

### Option 1: One-Click Windows Launch (`start.bat` / `stop.bat`)

1. Navigate to the project root (the directory containing `pom.xml`) and run:
   ```bat
   start.bat
   ```
   *(Pass `start.bat mysql` to launch with the MySQL 8 profile instead of H2.)*
2. `start.bat` automatically locates JDK 17/21, compiles any changed Java files, starts the server in the background (`logs\app.log`), waits for `/servlets/db-health` readiness, and opens `http://localhost:8080`.
3. To stop the server cleanly at any time, run:
   ```bat
   stop.bat
   ```

### Option 2: Maven CLI (H2 In-Memory Profile — Default)

1. Navigate to the project root (the directory containing `pom.xml`):
   ```bash
   cd online-quiz-management-system-main
   ```
2. Run the JUnit 5 test suite:
   ```bash
   mvn test
   ```
3. Start the Spring Boot application:
   ```bash
   mvn spring-boot:run
   ```
4. Open your browser:
   - **Main SPA Application**: http://localhost:8080
   - **Servlet DB Health & Table Monitor**: http://localhost:8080/servlets/db-health
   - **Servlet Quiz Catalog**: http://localhost:8080/servlets/quiz-catalog
   - **Servlet Report & CSV Export**: http://localhost:8080/servlets/report-export
   - **H2 Database Console**: http://localhost:8080/h2-console (`JDBC URL: jdbc:h2:mem:quizdb`, User: `sa`, Password: *(empty)*)

### Option 3: Production MySQL 8 Profile

1. Start MySQL and execute [`quiz_platform_schema.sql`](quiz_platform_schema.sql) (or let `createDatabaseIfNotExist=true` & Hibernate `ddl-auto=update` create tables automatically).
2. Configure credentials in [`src/main/resources/application-mysql.properties`](src/main/resources/application-mysql.properties) if different from `root`/`root`.
3. Run with the `mysql` profile active:
   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```

---

## Demo User Accounts (Auto-Seeded)

| Role | Username | Password | Capabilities |
|---|---|---|---|
| **Admin** | `admin` | `admin123` | Approve/reject quizzes, manage users & roles, edit DB-persisted settings, view system alerts |
| **Teacher / Creator** | `teacher` | `teacher123` | Create quizzes, build questions, monitor candidate attempts |
| **Student** | `student` | `student123` | Take timed quizzes, review answers & explanations, rate quizzes, earn certificates |

---

## Servlet & REST Endpoint Overview

### Jakarta Servlets (`com.quiz.servlet`)
| Endpoint | Method | Formats | Purpose |
|---|---|---|---|
| `/servlets/db-health` | `GET` | HTML, `?format=json` | Live JDBC `DatabaseMetaData`, HikariCP status, session/request metrics, row counts across all 9 tables |
| `/servlets/quiz-catalog` | `GET` | HTML, `?format=json` | Server-rendered searchable & category-filtered catalog of `APPROVED` quizzes via JDBC |
| `/servlets/report-export` | `GET`/`POST` | HTML, `?format=csv` | Aggregated per-quiz attempt/pass statistics and global leaderboard CSV download |

### Core REST APIs (`/api/*`)
- **Auth & Settings**: `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `GET /api/auth/settings`
- **Catalog & Questions**: `GET/POST/PUT/DELETE /api/categories`, `GET/POST/PUT/DELETE /api/quizzes`, `PUT /api/quizzes/{id}/approve`, `PUT /api/quizzes/{id}/reject`, `GET/POST /api/quizzes/{id}/questions`
- **Attempts & Analytics**: `POST /api/attempts/start/{quizId}`, `POST /api/attempts/submit`, `GET /api/attempts/my`, `GET /api/attempts/all`, `GET /api/attempts/analytics`
- **Leaderboard & Feedback**: `GET /api/leaderboard`, `GET /api/leaderboard/quiz/{quizId}`, `POST /api/feedback`, `GET /api/feedback/quiz/{quizId}`
- **Admin Governance**: `GET /api/admin/users`, `PUT /api/admin/users/{id}/role`, `PUT /api/admin/users/{id}/status`, `DELETE /api/admin/users/{id}`, `GET/PUT /api/admin/settings`, `GET /api/admin/alerts`

---

## Testing Verification

All **19 JUnit 5 tests** pass across:
- [`OnlineQuizApplicationTests.java`](src/test/java/com/quiz/OnlineQuizApplicationTests.java) (16 tests): Context & DAO wiring, public/protected RBAC routes, JWT auth, `StandardScoringStrategy` & `NegativeMarkingScoringStrategy`, end-to-end Teacher create → Admin approve → Student negative-marking submission workflow, and `SystemSettings` DB persistence & guard enforcement.
- [`ServletIntegrationTests.java`](src/test/java/com/quiz/ServletIntegrationTests.java) (3 tests): `DatabaseHealthServlet` (HTML + JSON), `QuizCatalogServlet` (XSS escaping + approved filtering + JSON), and `QuizReportServlet` (CSV attachment + HTML summary).

Live browser verification via Playwright Chromium also verified all desktop (`1440×900`) and mobile (`390×844`) views with zero console errors, zero HTTP errors, and zero mobile horizontal overflow.
