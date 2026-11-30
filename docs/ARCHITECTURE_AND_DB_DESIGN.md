# Architecture, Database Design & Connectivity Guide

This document details the project structure, database schema, JDBC/JPA connectivity, Jakarta Servlet architecture, and UI/UX responsiveness design for the **Online Quiz Management System**.

---

## 1. Layered System Architecture

```mermaid
flowchart TB
    Client["Browser Client (Bootstrap 5 SPA + Fetch API)<br/>Desktop & Mobile Responsive"]
    Client -->|"REST / JSON (JWT Bearer)"| Sec["Spring Security Filter Chain + JwtAuthenticationFilter"]
    Client -->|"HTTP GET / POST (/servlets/*)"| Servlets["Jakarta HttpServlets (@WebServlet)<br/>DatabaseHealthServlet, QuizCatalogServlet, QuizReportServlet"]

    Sec --> Controllers["REST Controllers (@RestController)<br/>Auth, Quiz, Question, Attempt, Admin, Leaderboard, Feedback"]
    Controllers --> Services["Service Layer (@Service, @Transactional)<br/>ScoringStrategyFactory + SystemSettingsService"]
    Services --> JPA["Spring Data JPA Repositories<br/>(Hibernate ORM)"]
    Services --> DAO["Pure JDBC DAOs<br/>(PreparedStatement + try-with-resources)"]
    Servlets --> DAO
    Servlets --> DS["HikariCP DataSource Connection Pool"]
    JPA --> DS
    DAO --> DS

    DS --> H2["H2 In-Memory DB (Profile: h2)"]
    DS --> MySQL["MySQL 8.x DB (Profile: mysql)"]
```

---

## 2. Entity-Relationship (ER) Database Design

The schema comprises **9 normalized relational tables** supporting RBAC, multi-type questions, dynamic scoring modes, attempt audit trails, participant ratings, and persistent system configuration.

```mermaid
erDiagram
    USERS ||--o{ QUIZZES : creates
    USERS ||--o{ QUIZ_ATTEMPTS : takes
    USERS ||--o{ FEEDBACK : submits
    CATEGORIES ||--o{ QUIZZES : categorizes
    QUIZZES ||--o{ QUESTIONS : contains
    QUIZZES ||--o{ QUIZ_ATTEMPTS : has
    QUIZZES ||--o{ FEEDBACK : receives
    QUESTIONS ||--o{ OPTIONS : offers
    QUESTIONS ||--o{ ATTEMPT_ANSWERS : answered_in
    QUIZ_ATTEMPTS ||--o{ ATTEMPT_ANSWERS : records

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
    }

    SYSTEM_SETTINGS {
        bigint id PK
        varchar platform_name
        int default_time_limit_minutes
        int default_passing_score
        boolean allow_registrations
        boolean maintenance_mode
        varchar announcement
    }
```

---

## 3. Database Connectivity & Hybrid Persistence Strategy

1. **Dual Profile Configuration**:
   - **`h2` profile** (`application-h2.properties`): Zero-configuration embedded H2 database (`jdbc:h2:mem:quizdb`) with `/h2-console` enabled for instant academic evaluation.
   - **`mysql` profile** (`application-mysql.properties`): Production MySQL 8.x (`jdbc:mysql://localhost:3306/quizdb?createDatabaseIfNotExist=true`) backed by **HikariCP** (`maximum-pool-size=10`, `minimum-idle=5`, `connection-timeout=20000`).
2. **Pure JDBC DAOs (`com.quiz.dao`)**:
   - `UserDAOImpl`, `QuizDAOImpl`, `QuestionDAOImpl`, `ResultDAOImpl`, `FeedbackDAOImpl`, `SystemSettingsDAOImpl` use `DataSource.getConnection()`, `PreparedStatement`, `Statement.RETURN_GENERATED_KEYS`, and `try-with-resources` to guarantee SQL-injection immunity and leak-free connection return to HikariCP.
3. **Spring Data JPA (`com.quiz.repository`)**:
   - Declarative repositories for transactional entity graphs (`Quiz` → `Question` → `Option`, `QuizAttempt` → `AttemptAnswer`).

---

## 4. Jakarta Servlet Layer (`com.quiz.servlet`)

Enabled via `@ServletComponentScan(basePackages = "com.quiz.servlet")` on `OnlineQuizApplication`:

| Component | URL / Annotation | Responsibility |
|---|---|---|
| `PlatformContextListener` | `@WebListener` | Tracks startup timestamp, active HTTP sessions (`HttpSessionListener`), and total requests (`ServletRequestListener`). |
| `DatabaseHealthServlet` | `/servlets/db-health` | Inspects `DatabaseMetaData`, validates JDBC connection health, and runs `PreparedStatement` row counts across all 9 tables (HTML + `?format=json`). |
| `QuizCatalogServlet` | `/servlets/quiz-catalog` | Server-side searchable & category-filtered catalog of `APPROVED` quizzes via parameterized JDBC queries (HTML + `?format=json`). |
| `QuizReportServlet` | `/servlets/report-export` | Aggregates per-quiz attempt/pass statistics and leaderboard data into printable HTML and downloadable CSV (`?format=csv`). |

---

## 5. UI/UX & Responsiveness Principles

- **Mobile-First Grid & Breakpoints**: Uses Bootstrap 5 responsive grids (`row-cols-2 row-cols-md-3 row-cols-xl-5` KPI cards, `col-md-6 col-lg-4` quiz cards, `.table-responsive` wrappers) plus custom `@media (max-width: 768px)` rules for compact timers, scrollable management tabs, and flat podium cards on small screens.
- **Exam Ergonomics**: Persistent sticky Question Navigation Palette showing **Answered** (green), **Flagged** (amber), and **Unanswered** states, paired with an animated countdown timer (`timer-warning` pulse in the final 60 seconds).
- **Print-Ready Achievement Certificates**: Dedicated `@media print` CSS isolates `#printableCertificate` for clean one-click PDF export.
