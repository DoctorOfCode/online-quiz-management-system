# QuizMaster — Online Quiz Management System

> **Timed Assessments, Dynamic Scoring & Instant Analytics.**  
> An enterprise-grade, full-stack Java web platform for interactive online examinations, role-based quiz authoring, strategy-driven evaluation, real-time leaderboards, and database-persisted governance.

[![Java](https://img.shields.io/badge/Java-17%20%7C%2021%20LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.4-6DB33F?style=flat-square&logo=spring-boot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Jakarta EE](https://img.shields.io/badge/Jakarta_EE-10_(Servlet_6.0)-007396?style=flat-square&logo=eclipse-ee4j&logoColor=white)](https://jakarta.ee/)
[![Tomcat](https://img.shields.io/badge/Embedded_Tomcat-10.1.30-F8DC75?style=flat-square&logo=apache-tomcat&logoColor=black)](https://tomcat.apache.org/)
[![Database](https://img.shields.io/badge/Database-H2_%7C_MySQL_8.0+-4479A1?style=flat-square&logo=mysql&logoColor=white)](https://mysql.com/)
[![Connection Pool](https://img.shields.io/badge/Connection_Pool-HikariCP-2F4F4F?style=flat-square)](https://github.com/brettwooldridge/HikariCP)
[![Security](https://img.shields.io/badge/Security-Spring_Security_%2B_JWT-6DB33F?style=flat-square&logo=spring-security&logoColor=white)](https://spring.io/projects/spring-security)
[![Tests](https://img.shields.io/badge/JUnit_5-19%2F19_Passing-25A162?style=flat-square&logo=junit5&logoColor=white)](https://junit.org/junit5/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg?style=flat-square)](LICENSE)

**Quick Links:** [Architecture Guide](docs/ARCHITECTURE_AND_DB_DESIGN.md) | [System Architecture](#4-system-architecture) | [ER Diagram & Schema](#5-database-architecture--schema) | [REST & Servlet APIs](#8-rest-api--jakarta-servlet-reference) | [One-Click Launchers](#11-installation-configuration--launchers) | [Contributing](CONTRIBUTING.md)

---

## Table of Contents

1. [Executive Summary & Problem Statement](#1-executive-summary--problem-statement)
2. [Why QuizMaster? (The Problem It Solves)](#2-why-quizmaster-the-problem-it-solves)
3. [Implemented Feature Matrix](#3-implemented-feature-matrix)
   - [Candidate (Student) Capabilities](#candidate-student-capabilities)
   - [Quiz Creator (Teacher) Capabilities](#quiz-creator-teacher-capabilities)
   - [Administrator Capabilities](#administrator-capabilities)
   - [Platform Security & Governance](#platform-security--governance)
4. [System Architecture](#4-system-architecture)
   - [Architectural Layers](#architectural-layers)
   - [Architecture Diagram](#architecture-diagram)
   - [Request Lifecycle & Security Filter Pipeline](#request-lifecycle--security-filter-pipeline)
5. [Database Architecture & Schema](#5-database-architecture--schema)
   - [Relational ER Diagram](#relational-er-diagram)
   - [Data Dictionary & Normalization Summary](#data-dictionary--normalization-summary)
6. [Database Connectivity, HikariCP & Pure JDBC DAOs](#6-database-connectivity-hikaricp--pure-jdbc-daos)
7. [Jakarta HttpServlets & Lifecycle Listener (`com.quiz.servlet`)](#7-jakarta-httpservlets--lifecycle-listener-comquizservlet)
8. [REST API & Jakarta Servlet Reference](#8-rest-api--jakarta-servlet-reference)
9. [OOP Design Patterns, Background Concurrency & Security](#9-oop-design-patterns-background-concurrency--security)
10. [Responsive Frontend SPA & UI/UX Design](#10-responsive-frontend-spa--uiux-design)
11. [Installation, Configuration & Launchers](#11-installation-configuration--launchers)
    - [Prerequisites](#prerequisites)
    - [Option 1: One-Click Windows Launch (`start.bat` / `stop.bat`)](#option-1-one-click-windows-launch-startbat--stopbat)
    - [Option 2: Maven CLI (Embedded H2 Profile)](#option-2-maven-cli-embedded-h2-profile)
    - [Option 3: Production MySQL 8.0+ Profile](#option-3-production-mysql-80-profile)
12. [Project Directory Structure](#12-project-directory-structure)
13. [Demo User Accounts (Auto-Seeded)](#13-demo-user-accounts-auto-seeded)
14. [Testing & Live Verification](#14-testing--live-verification)
15. [Troubleshooting Guide](#15-troubleshooting-guide)
16. [Future Roadmap (Planned Enhancements)](#16-future-roadmap-planned-enhancements)
17. [Contributing Guidelines & Contributors](#17-contributing-guidelines--contributors)

---

## 1. Executive Summary & Problem Statement

**QuizMaster** is a full-stack online assessment and quiz management platform engineered on **Java 17/21**, **Spring Boot 3.3.4**, **Jakarta Servlet 6.0**, **Spring Security with stateless JWT (JJWT 0.12.6)**, **Spring Data JPA (Hibernate)**, and **Pure JDBC DAOs** backed by a **HikariCP** connection pool. It supports both zero-setup local evaluation via embedded **H2** and persistent multi-user deployment on **MySQL 8.0+**.

Designed as a complete examination lifecycle system rather than a static form quiz, the platform unifies four core pillars:

- **Timed Assessment Execution:** Live countdown timers with automatic expiration sweeps via a background `ScheduledExecutorService` daemon (`QuizAttemptTimeoutMonitor`), question navigation palettes, and flag-for-review markers.
- **Dynamic Polymorphic Grading:** Runtime resolution between `STANDARD` scoring and `NEGATIVE_MARKING` (`-1` deduction per wrong attempt, `0` for skipped questions) via the Strategy + Factory OOP patterns.
- **Editorial Moderation & Governance:** Teacher-created quizzes enter `PENDING_APPROVAL` and require Administrator approval (or rejection with feedback) before entering the public catalog, alongside database-persisted platform configuration (`system_settings`).
- **Dual Web Architecture:** Combines stateless `/api/*` REST endpoints powering a responsive **Bootstrap 5 SPA** with server-rendered **Jakarta `@WebServlet`** pages (`DatabaseHealthServlet`, `QuizCatalogServlet`, `QuizReportServlet`) and lifecycle monitoring (`PlatformContextListener`).

---

## 2. Why QuizMaster? (The Problem It Solves)

| Traditional Assessment Challenge | How QuizMaster Resolves It |
|---|---|
| **Rigid Grading Logic** | `ScoringStrategyFactory` selects `StandardScoringStrategy` or `NegativeMarkingScoringStrategy` dynamically from each quiz's `scoring_mode`. |
| **Unmonitored Abandoned Sessions** | `QuizAttemptTimeoutMonitor` runs a synchronized daemon sweep every 60 seconds to transition expired `IN_PROGRESS` attempts to `TIMED_OUT`. |
| **Ephemeral Server Configuration** | Global rules (brand name, default passing percentage, registration lock, maintenance mode, announcement banner) persist in `system_settings` across restarts. |
| **Unreviewed Question Quality** | Strict publication workflow (`DRAFT` → `PENDING_APPROVAL` → `APPROVED` / `REJECTED`) keeps unverified teacher quizzes hidden until Admin review. |
| **SQL Injection & DOM XSS Risks** | 100% parameterized `PreparedStatement` queries in pure JDBC DAOs, JPA parameterized queries, formula-safe CSV escaping, and HTML output escaping on client and servlets. |
| **Multi-Environment Setup Friction** | Switches seamlessly between zero-config H2 (`h2` profile) and MySQL 8 (`mysql` profile), plus one-click `start.bat` / `stop.bat` launchers for Windows. |

---

## 3. Implemented Feature Matrix

### Candidate (Student) Capabilities
- Browse approved quizzes with live keyword search, category pill filters, average star ratings, duration, and scoring mode badges (`Standard Scoring` vs `Negative Marking (-1)`).
- Attempt timed Single Choice, Multiple Choice, and True/False assessments with randomized question ordering (when enabled), question flagging, and visual navigation palette (**Answered**, **Flagged**, **Unanswered**).
- Receive immediate post-submission breakdowns showing percentage score, marks awarded per question, correct answers, and instructor explanations.
- View and print a formatted Achievement Certificate via dedicated `@media print` CSS rules (`#certificateModal`), submit 1–5 star ratings + written feedback, review historical attempts, and inspect global or quiz-specific leaderboards.

### Quiz Creator (Teacher) Capabilities
- Author new quizzes specifying category, time limit, passing score threshold, question randomization, and scoring strategy (`STANDARD` or `NEGATIVE_MARKING`).
- Build and manage Single Choice, Multiple Choice, and True/False questions with multi-option answer keys, per-question marks, and post-exam explanations.
- Track submission status (`PENDING_APPROVAL`, `APPROVED`, `REJECTED` with Admin feedback notes) and inspect candidate attempts and performance analytics.

### Administrator Capabilities
- Approve or reject pending quizzes with constructive rejection notes.
- Manage user accounts across `ROLE_STUDENT`, `ROLE_TEACHER`, and `ROLE_ADMIN` (role reassignment, enable/disable toggle, account deletion).
- Configure live database-persisted platform settings (`platformName`, `defaultTimeLimitMinutes`, `defaultPassingScore`, `allowRegistrations`, `maintenanceMode`, `announcement`).
- Monitor real-time KPI cards, system health alerts (`/api/admin/alerts`), printable catalog/reports, and downloadable CSV analytics exports.

### Platform Security & Governance
- **Stateless JWT Authentication:** Signed HMAC-SHA tokens (`JwtTokenProvider` + `JwtAuthenticationFilter`) with configurable secret and 24-hour expiration (`86400000` ms).
- **BCrypt Password Hashing:** Salted password encoding and account `enabled` enforcement during authentication.
- **Method- & Route-Level RBAC:** Combined URL matchers (`SecurityConfig`) and `@PreAuthorize` annotations, plus per-attempt ownership checks so students cannot read other candidates' attempts.
- **Live Registration & Maintenance Guards:** Disabling `allowRegistrations` blocks new sign-ups at `AuthService`; enabling `maintenanceMode` restricts non-admin quiz starts cleanly.

---

## 4. System Architecture

### Architectural Layers

1. **Presentation Layer (`src/main/resources/static/` + `com.quiz.servlet`)**: Responsive Bootstrap 5 SPA consuming `/api/*` via centralized `API` fetch wrapper (`api.js`), paired with server-rendered Jakarta `HttpServlet` views (`/servlets/*`).
2. **Security Filter Layer (`com.quiz.config`)**: Stateless Spring Security filter chain validating Bearer JWT tokens before controller dispatch while permitting public catalog, leaderboard, auth, and servlet routes.
3. **Controller Layer (`com.quiz.controller`)**: 8 `@RestController` endpoints handling validated DTO requests and returning standardized `ApiResponse<T>` envelopes.
4. **Service & Concurrency Layer (`com.quiz.service`, `scoring`, `concurrent`)**: `@Transactional` business logic, polymorphic scoring strategy resolution, and `QuizAttemptTimeoutMonitor` background scheduler.
5. **Hybrid Persistence Layer (`com.quiz.repository` + `com.quiz.dao`)**: Spring Data JPA repositories for cascading entity graphs alongside 6 Pure JDBC DAOs (`UserDAOImpl`, `QuizDAOImpl`, `QuestionDAOImpl`, `ResultDAOImpl`, `FeedbackDAOImpl`, `SystemSettingsDAOImpl`) backed by HikariCP.

### Architecture Diagram

```mermaid
flowchart TB
    Client["Client Browser (Bootstrap 5 SPA + Fetch API)<br/>Desktop & Mobile Responsive UI"]

    Client -->|"REST JSON + Bearer JWT (/api/*)"| Security["Spring Security Filter Chain<br/>JwtAuthenticationFilter + @PreAuthorize RBAC"]
    Client -->|"HTTP GET / POST (/servlets/*)"| Servlets["Jakarta HttpServlets (@WebServlet)<br/>DatabaseHealthServlet, QuizCatalogServlet, QuizReportServlet"]

    Security --> Controllers["REST Controllers (@RestController)<br/>Auth, Category, Quiz, Question, Attempt, Leaderboard, Feedback, Admin"]
    Controllers --> Services["Service Layer (@Service, @Transactional)<br/>SystemSettingsService + ScoringStrategyFactory"]
    Services --> Workers["Concurrency & OOP Engines<br/>QuizAttemptTimeoutMonitor + Standard / NegativeMarking Strategies"]

    Services --> JPA["Spring Data JPA Repositories (9 Interfaces)<br/>Hibernate Entity Graphs"]
    Services --> DAO["Pure JDBC DAOs (6 Interfaces + Impls)<br/>PreparedStatement + try-with-resources"]
    Servlets --> DAO
    Servlets --> Pool["HikariCP DataSource Connection Pool"]
    JPA --> Pool
    DAO --> Pool

    Pool --> H2["H2 In-Memory DB (Profile: h2)"]
    Pool --> MySQL["MySQL 8.0+ InnoDB (Profile: mysql)"]
```

### Request Lifecycle & Security Filter Pipeline

```mermaid
sequenceDiagram
    participant U as Browser SPA
    participant F as JwtAuthenticationFilter
    participant S as SecurityConfig & @PreAuthorize
    participant C as REST Controller
    participant B as Service & Scoring Engine
    participant D as JPA / JDBC DAO & HikariCP

    U->>F: HTTP Request with Bearer JWT
    F->>F: Validate signature, username and Role
    F->>S: Populate SecurityContextHolder (Stateless)
    S->>C: Enforce route and method RBAC permissions
    C->>B: Invoke @Transactional service with validated DTO
    B->>D: Persist/query entities or run PreparedStatement
    D-->>B: Domain result / ResultSet mapping
    B-->>C: Standardized DTO response
    C-->>U: JSON ApiResponse envelope
```

---

## 5. Database Architecture & Schema

Both [`src/main/resources/schema.sql`](src/main/resources/schema.sql) (portable H2/MySQL DDL) and [`quiz_platform_schema.sql`](quiz_platform_schema.sql) (production MySQL 8 InnoDB DDL with explicit `ENUM`s and indexes) define **9 normalized relational tables**:

### Relational ER Diagram

```mermaid
erDiagram
    USERS ||--o{ QUIZZES : "authors"
    USERS ||--o{ QUIZ_ATTEMPTS : "takes"
    USERS ||--o{ FEEDBACK : "submits"
    CATEGORIES ||--o{ QUIZZES : "organizes"
    QUIZZES ||--o{ QUESTIONS : "contains"
    QUIZZES ||--o{ QUIZ_ATTEMPTS : "records"
    QUIZZES ||--o{ FEEDBACK : "receives"
    QUESTIONS ||--o{ OPTIONS : "offers"
    QUESTIONS ||--o{ ATTEMPT_ANSWERS : "evaluated_in"
    QUIZ_ATTEMPTS ||--o{ ATTEMPT_ANSWERS : "stores"

    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password
        varchar full_name
        varchar role
        boolean enabled
        timestamp created_at
        timestamp updated_at
    }

    CATEGORIES {
        bigint id PK
        varchar name UK
        varchar description
        timestamp created_at
        timestamp updated_at
    }

    QUIZZES {
        bigint id PK
        varchar title
        varchar description
        int time_limit_minutes
        int total_marks
        int passing_score
        boolean randomize_questions
        varchar scoring_mode
        varchar status
        varchar rejection_reason
        bigint category_id FK
        bigint created_by_user_id FK
    }

    QUESTIONS {
        bigint id PK
        varchar question_text
        varchar question_type
        int marks
        varchar explanation
        bigint quiz_id FK
    }

    OPTIONS {
        bigint id PK
        varchar option_text
        boolean is_correct
        bigint question_id FK
    }

    QUIZ_ATTEMPTS {
        bigint id PK
        bigint user_id FK
        bigint quiz_id FK
        int score
        int total_marks
        int total_questions
        int correct_answers
        timestamp started_at
        timestamp completed_at
        bigint time_taken_seconds
        varchar status
        boolean passed
    }

    ATTEMPT_ANSWERS {
        bigint id PK
        bigint attempt_id FK
        bigint question_id FK
        varchar selected_option_ids
        boolean is_correct
        int marks_awarded
    }

    FEEDBACK {
        bigint id PK
        bigint user_id FK
        bigint quiz_id FK
        int rating
        varchar comment
        timestamp created_at
        timestamp updated_at
    }

    SYSTEM_SETTINGS {
        bigint id PK
        varchar platform_name
        int default_time_limit_minutes
        int default_passing_score
        boolean allow_registrations
        boolean maintenance_mode
        varchar announcement
        timestamp created_at
        timestamp updated_at
    }
```

### Data Dictionary & Normalization Summary

| Table | Purpose | Key Constraints & Indexes |
|---|---|---|
| `users` | Accounts for `ROLE_ADMIN`, `ROLE_TEACHER`, `ROLE_STUDENT` | `UNIQUE(username)`, `UNIQUE(email)`, `idx_user_role`, `idx_user_username` |
| `categories` | Subject taxonomy for organizing assessments | `UNIQUE(name)`, audit timestamps |
| `quizzes` | Assessment metadata, timer, scoring mode & approval state | `FK(category_id)` `CASCADE`, `FK(created_by_user_id)` `SET NULL`, `idx_quiz_status`, `idx_quiz_category` |
| `questions` | Question bank (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TRUE_FALSE`) | `question_text` up to `2000` chars, `FK(quiz_id)` `CASCADE`, `idx_question_quiz` |
| `options` | Choice options and correctness flags | `option_text` up to `1000` chars, `FK(question_id)` `CASCADE`, `idx_option_question` |
| `quiz_attempts` | Candidate exam sessions (`IN_PROGRESS`, `COMPLETED`, `TIMED_OUT`) | `FK(user_id)` `CASCADE`, `FK(quiz_id)` `CASCADE`, `idx_attempt_user`, `idx_attempt_quiz`, `idx_attempt_status` |
| `attempt_answers` | Per-question audit trail, selected option IDs & marks awarded | `FK(attempt_id)` `CASCADE`, `FK(question_id)` `CASCADE`, `idx_answer_attempt` |
| `feedback` | 1–5 star participant ratings and qualitative comments | `CHECK (rating BETWEEN 1 AND 5)`, `FK(user_id)`, `FK(quiz_id)`, `idx_feedback_quiz` |
| `system_settings` | Persisted global configuration & announcement banner | Single-row runtime settings surviving server restarts |

---

## 6. Database Connectivity, HikariCP & Pure JDBC DAOs

- **Spring Data JPA (`com.quiz.repository`)**: Manages 9 repository interfaces (`UserRepository`, `CategoryRepository`, `QuizRepository`, `QuestionRepository`, `OptionRepository`, `QuizAttemptRepository`, `AttemptAnswerRepository`, `FeedbackRepository`, `SystemSettingsRepository`) with `spring.jpa.open-in-view=false` to prevent accidental lazy-loading leaks.
- **Pure JDBC DAO Layer (`com.quiz.dao`)**:
  - Interfaces and implementations (`UserDAOImpl`, `QuizDAOImpl`, `QuestionDAOImpl`, `ResultDAOImpl`, `FeedbackDAOImpl`, `SystemSettingsDAOImpl`) acquire pooled connections directly from the injected `DataSource`.
  - Uses parameterized `PreparedStatement`, `Statement.RETURN_GENERATED_KEYS`, and `try-with-resources` across every `Connection`, `PreparedStatement`, and `ResultSet`.
- **HikariCP Pool Settings (`application-mysql.properties`)**:
  - `maximum-pool-size = 10` | `minimum-idle = 5` | `idle-timeout = 300000 ms` | `max-lifetime = 1800000 ms` | `connection-timeout = 20000 ms`

---

## 7. Jakarta HttpServlets & Lifecycle Listener (`com.quiz.servlet`)

Enabled via `@ServletComponentScan(basePackages = "com.quiz.servlet")` in [`OnlineQuizApplication.java`](src/main/java/com/quiz/OnlineQuizApplication.java):

| Component | URL / Annotation | Technical Implementation |
|---|---|---|
| **`PlatformContextListener`** | `@WebListener` | Implements `ServletContextListener`, `HttpSessionListener`, and `ServletRequestListener`; tracks container startup timestamp, active sessions, and request counts in `ServletContext`. |
| **`DatabaseHealthServlet`** | `/servlets/db-health` | Inspects JDBC `DatabaseMetaData`, validates pool connectivity, and executes parameterized row counts across all 9 allowlisted tables (HTML status view + `?format=json`). |
| **`QuizCatalogServlet`** | `/servlets/quiz-catalog` | Server-rendered searchable & category-filtered catalog of `APPROVED` quizzes via JDBC `PreparedStatement` with XSS HTML escaping (`escapeHtml`) and `?format=json` support. |
| **`QuizReportServlet`** | `/servlets/report-export` | Implements `doGet` & `doPost`; aggregates per-quiz attempt/pass statistics and global leaderboard rankings via `ResultDAO` into printable HTML and downloadable CSV (`?format=csv`) with spreadsheet formula escaping (`csvEscape`). |

---

## 8. REST API & Jakarta Servlet Reference

### Authentication, Profile & Public Settings (`/api/auth`)
- `POST /api/auth/register` — Register new participant (`allowRegistrations` enforced)
- `POST /api/auth/login` — Authenticate and receive JWT token (`{ token, user }`)
- `GET /api/auth/me` — Fetch current authenticated user details
- `GET /api/auth/settings` — Fetch public platform brand name, defaults, maintenance flag & announcement

### Categories, Quizzes & Questions (`/api/categories`, `/api/quizzes`, `/api/questions`)
- `GET /api/categories` | `GET /api/categories/{id}` *(Public)*
- `POST /api/categories` | `PUT /api/categories/{id}` | `DELETE /api/categories/{id}` *(`ROLE_ADMIN`, `ROLE_TEACHER`)*
- `GET /api/quizzes` | `GET /api/quizzes/{id}` *(Public — returns `APPROVED` quizzes cleanly for anonymous/student views)*
- `GET /api/quizzes/pending` | `PUT /api/quizzes/{id}/approve` | `PUT /api/quizzes/{id}/reject` *(`ROLE_ADMIN`)*
- `POST /api/quizzes` | `PUT /api/quizzes/{id}` | `DELETE /api/quizzes/{id}` *(`ROLE_ADMIN`, `ROLE_TEACHER`)*
- `GET /api/quizzes/{id}/questions` | `POST /api/quizzes/{id}/questions` | `GET/PUT/DELETE /api/questions/{id}`

### Attempts, Leaderboards & Feedback (`/api/attempts`, `/api/leaderboard`, `/api/feedback`)
- `POST /api/attempts/start/{quizId}` | `POST /api/attempts/submit` | `GET /api/attempts/{attemptId}` | `GET /api/attempts/my` *(Authenticated)*
- `GET /api/attempts/user/{userId}` *(Self or `ROLE_ADMIN` / `ROLE_TEACHER`)*
- `GET /api/attempts/quiz/{quizId}` | `GET /api/attempts/all` | `GET /api/attempts/analytics` *(`ROLE_ADMIN`, `ROLE_TEACHER`)*
- `GET /api/leaderboard` | `GET /api/leaderboard/quiz/{quizId}` *(Public)*
- `POST /api/feedback` | `GET /api/feedback/my` *(Authenticated)* | `GET /api/feedback/quiz/{quizId}` *(Public)*

### Admin Governance (`/api/admin`, `ROLE_ADMIN`)
- `GET /api/admin/users` | `PUT /api/admin/users/{id}/role` | `PUT /api/admin/users/{id}/status` | `DELETE /api/admin/users/{id}`
- `GET /api/admin/settings` | `PUT /api/admin/settings` | `GET /api/admin/alerts`

### Jakarta Servlets (`/servlets/*`)
- `GET /servlets/db-health` *(HTML & `?format=json`)*
- `GET /servlets/quiz-catalog` *(HTML & `?format=json`)*
- `GET / POST /servlets/report-export` *(HTML & `?format=csv`)*

---

## 9. OOP Design Patterns, Background Concurrency & Security

- **Strategy + Factory Patterns (`com.quiz.service.scoring`)**:
  - `ScoringStrategy` defines the grading contract decoupled from `QuizAttemptService`.
  - `StandardScoringStrategy` awards full marks on exact match and `0` otherwise.
  - `NegativeMarkingScoringStrategy` deducts `-1` for incorrect submissions while leaving skipped questions at `0`.
  - `ScoringStrategyFactory` dynamically injects the bean map and selects the strategy from `quiz.getScoringMode()`.
- **DRY Audit Inheritance (`BaseEntity`)**: Centralizes `id`, `createdAt`, and `updatedAt` JPA lifecycle fields across domain entities.
- **Background Timeout Daemon (`QuizAttemptTimeoutMonitor`)**: Initializes a single-threaded daemon `ScheduledExecutorService` (`@PostConstruct`) using a custom `ThreadFactory` (`Quiz-Timeout-Worker-N`), sweeping abandoned attempts every `60` seconds inside a synchronized lock and shutting down cleanly on `@PreDestroy`.
- **Exception Handling (`GlobalExceptionHandler`)**: Maps `ResourceNotFoundException`, `BadRequestException`, `UnauthorizedException`, validation errors, and generic exceptions into uniform JSON error payloads without leaking stack traces.

---

## 10. Responsive Frontend SPA & UI/UX Design

Built in modular ES6 IIFE scripts (`api.js`, `auth.js`, `student.js`, `admin.js`, `app.js`) paired with [`index.html`](src/main/resources/static/index.html) and [`styles.css`](src/main/resources/static/css/styles.css):

- **Dynamic Brand & Live Banners:** Reads `/api/auth/settings` on boot to update navbar/hero branding, announcement banners, and maintenance-mode alerts automatically.
- **Exam Runner UX:** Sticky live countdown timer (`.timer-warning` pulse when under 60s), clickable question palette (green = answered, amber = flagged, white = unanswered), and confirmation modal before submission.
- **Visual Analytics & Certificates:** Top-3 ranked podium (`podium-1` / `podium-2` / `podium-3`), 5-card Admin KPI summary grid, interactive 5-star rating widget, and `@media print`-isolated Achievement Certificate modal.
- **Mobile Verified:** Custom `@media (max-width: 768px)` rules ensure scrollable admin tabs, compact timers/podiums, and **0px horizontal overflow** at `390×844` mobile viewports.

---

## 11. Installation, Configuration & Launchers

### Prerequisites
- **Java Development Kit (JDK):** Java 17 LTS or Java 21 LTS (recommended)
- **Apache Maven 3.8+** *(optional on Windows when dependencies are already cached locally for `start.bat`)*
- **MySQL 8.0+** *(optional — only needed when running the `mysql` profile)*

### Option 1: One-Click Windows Launch (`start.bat` / `stop.bat`)

1. Open a terminal or double-click inside the project root (the directory containing `pom.xml`):
   ```bat
   start.bat
   ```
   - Use `start.bat mysql` to launch with the MySQL 8 profile instead of H2.
   - Use `start.bat restart` to explicitly restart an already-running instance. (`start.bat` also detects modified files under `src\main` and auto-restarts stale instances cleanly.)
2. `start.bat` locates JDK 17/21, compiles updated Java sources when needed, launches `OnlineQuizApplication` in the background (`logs\app.log`), waits for HTTP readiness, and opens **`http://localhost:8080`**.
3. To stop the background server and free port `8080` cleanly:
   ```bat
   stop.bat
   ```

### Option 2: Maven CLI (Embedded H2 Profile)

1. Navigate to the project root (where `pom.xml` lives) and run the JUnit 5 test suite:
   ```bash
   mvn test
   ```
2. Start the Spring Boot server (default profile in `application.properties` is `h2`):
   ```bash
   mvn spring-boot:run
   ```
3. Open **`http://localhost:8080`** in your browser.
   *(Developer H2 Console is available during local H2 development at `http://localhost:8080/h2-console` using JDBC URL `jdbc:h2:mem:quizdb`, user `sa`, and an empty password.)*

### Option 3: Production MySQL 8.0+ Profile

1. Start your MySQL server and run [`quiz_platform_schema.sql`](quiz_platform_schema.sql) *(or allow `createDatabaseIfNotExist=true` and Hibernate `ddl-auto=update` to initialize tables automatically)*.
2. Adjust database credentials in [`src/main/resources/application-mysql.properties`](src/main/resources/application-mysql.properties) if different from `root` / `root`.
3. Launch with the `mysql` profile active:
   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```

---

## 12. Project Directory Structure

```text
online-quiz-management-system-main/
├── docs/
│   └── ARCHITECTURE_AND_DB_DESIGN.md         # Extended architecture & Mermaid ER reference
├── CONTRIBUTING.md                           # Branching conventions, coding standards & PR checklist
├── quiz_platform_schema.sql                  # Production MySQL 8.x DDL (9 tables + indexes)
├── pom.xml                                   # Maven build config (Spring Boot 3.3.4, Java 17, JJWT 0.12.6)
├── start.bat / stop.bat                      # One-click Windows compile, launch & shutdown scripts
├── README.md                                 # Project overview & technical documentation
└── src/
    ├── main/
    │   ├── java/com/quiz/
    │   │   ├── OnlineQuizApplication.java    # @SpringBootApplication + @ServletComponentScan
    │   │   ├── config/                       # SecurityConfig, JwtTokenProvider, JwtAuthenticationFilter, CorsConfig, DataInitializer
    │   │   ├── controller/                   # 8 REST Controllers (/api/*)
    │   │   ├── dao/                          # 6 Pure JDBC DAO interfaces & PreparedStatement impls
    │   │   ├── dto/                          # Validated Request/Response DTOs
    │   │   ├── exception/                    # GlobalExceptionHandler & domain exceptions
    │   │   ├── model/                        # BaseEntity + 9 JPA Entities & Enums
    │   │   ├── repository/                   # 9 Spring Data JPA Repositories
    │   │   ├── service/                      # Services + scoring/ (Strategy+Factory) + concurrent/ (TimeoutMonitor)
    │   │   └── servlet/                      # 3 @WebServlets + PlatformContextListener (@WebListener)
    │   └── resources/
    │       ├── application.properties        # Active profile, server port & JWT settings
    │       ├── application-h2.properties     # Embedded H2 config
    │       ├── application-mysql.properties  # MySQL 8 + HikariCP config
    │       ├── schema.sql                    # Portable H2/MySQL DDL schema
    │       └── static/                       # index.html, css/styles.css, js/(api,auth,student,admin,app).js
    └── test/java/com/quiz/
        ├── OnlineQuizApplicationTests.java   # 16 API, RBAC, scoring, workflow & settings tests
        └── ServletIntegrationTests.java      # 3 Servlet & listener integration tests
```

---

## 13. Demo User Accounts (Auto-Seeded)

On first startup when `users` is empty, `DataInitializer` populates demo users, categories, quizzes (including `APPROVED` and `PENDING_APPROVAL` samples), sample attempts, ratings, and default `SystemSettings`:

| Role | Username | Password | Capabilities |
|---|---|---|---|
| **Administrator** | `admin` | `admin123` | Approve/reject quizzes, manage user roles & status, edit persisted `system_settings`, inspect system alerts & CSV reports |
| **Teacher / Creator** | `teacher` | `teacher123` | Create quizzes (`STANDARD` or `NEGATIVE_MARKING`), author multi-type questions, track candidate attempts |
| **Student** | `student` | `student123` | Take timed assessments, flag/review questions, print certificates, rate quizzes, compete on leaderboards |

*(One-click Demo Login buttons are also provided inside the login modal in the web UI.)*

---

## 14. Testing & Live Verification

All **19 automated JUnit 5 tests** pass across both test suites (`@SpringBootTest`, `MockMvc`, and Spring Servlet mocks under the `h2` profile):

- **[`OnlineQuizApplicationTests.java`](src/test/java/com/quiz/OnlineQuizApplicationTests.java)** (**16 tests**): Context loading, public endpoint access (`/api/categories`, `/api/quizzes`, `/api/leaderboard`, `/api/auth/settings`), JWT RBAC rejections (`401`/`403`), cross-student attempt privacy, login validation, duplicate registration guard, `StandardScoringStrategy` & `NegativeMarkingScoringStrategy` unit evaluations, full Teacher create → Admin approve → Student negative-marking submission workflow, and `SystemSettings` persistence + registration/maintenance enforcement.
- **[`ServletIntegrationTests.java`](src/test/java/com/quiz/ServletIntegrationTests.java)** (**3 tests**): `DatabaseHealthServlet` (HTML & JSON + listener request/session metrics + hidden internal endpoint checks), `QuizCatalogServlet` (approved quiz filtering + XSS script escaping), and `QuizReportServlet` (CSV export attachment + HTML metrics).

End-to-end Playwright Chromium checks against a live server on both `1440×900` desktop and `390×844` mobile viewports also confirmed **0 console errors**, **0 HTTP `>=400` errors**, and **0px horizontal mobile overflow**.

---

## 15. Troubleshooting Guide

| Issue | Likely Cause & Resolution |
|---|---|
| **Port `8080` already in use** | Run `stop.bat` (or `start.bat restart`) on Windows, or stop the process listening on port `8080` / set `server.port` in `application.properties`. |
| **Code edits not showing on `localhost:8080`** | An older JVM instance was still running in memory; run `stop.bat` followed by `start.bat` (or `start.bat restart`) and refresh (`Ctrl+F5`). |
| **`mvn` command not found on Windows** | Run `start.bat` directly (uses JDK 17/21 + local Maven cache without requiring `mvn` on `PATH`), or install Apache Maven 3.8+. |
| **MySQL connection refused on `mysql` profile** | Ensure MySQL 8 is running on port `3306` and verify username/password in `application-mysql.properties`. |
| **`401 Unauthorized` / `403 Forbidden` on `/api/*`** | Sign in again to refresh your JWT Bearer token, or verify the logged-in user holds `ROLE_ADMIN` / `ROLE_TEACHER` for management routes. |

---

## 16. Future Roadmap (Planned Enhancements)

- Real-time WebSocket timer synchronization and multi-tab proctoring telemetry.
- Bulk CSV / JSON question bank import and export utilities.
- Interactive analytics dashboards (score distributions & per-question difficulty curves).
- Configurable negative-marking fractional penalties (e.g., `-0.25`, `-0.33`, `-0.5`) per quiz.

---

## 17. Contributing Guidelines & Contributors

Contributions, bug fixes, and documentation improvements are welcome! Please review [`CONTRIBUTING.md`](CONTRIBUTING.md) for:
- Branch naming (`feature/<name>`, `fix/<name>`, `docs/<name>`)
- Conventional Commit guidelines (`feat:`, `fix:`, `test:`, `docs:`)
- Coding conventions, SQL parameterization checks, and PR verification checklist.

### Maintainers & Contributors
- **Sanidhya Tiwari** ([@Sanidhyatiwari2866](https://github.com/Sanidhyatiwari2866)) — Repository Owner & Core Architecture
- **DrCode** ([@DoctorOfCode](https://github.com/DoctorOfCode)) — Jakarta Servlets, JDBC Schema & Settings Calibration, UI/UX Polish & Windows Launchers
