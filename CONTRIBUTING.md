# Teamwork, Collaboration & Contribution Guidelines

This document defines the collaborative development workflow, repository conventions, and code quality standards for the **Online Quiz Management System**.

---

## 1. Team Collaboration & Module Ownership

> **Note:** Update the Member Name column with your team members' names and GitHub handles before final submission.

| Module / Track | Responsibilities | Key Packages / Files |
|---|---|---|
| **Backend Core & Security** | Spring Boot setup, JWT auth, RBAC, exception handling, concurrency worker | `com.quiz.config`, `com.quiz.exception`, `com.quiz.service.concurrent` |
| **Database Design & JDBC DAOs** | Relational schema (`schema.sql`, `quiz_platform_schema.sql`), JPA entities, Pure JDBC `PreparedStatement` DAOs, HikariCP config | `com.quiz.model`, `com.quiz.repository`, `com.quiz.dao` |
| **Jakarta Servlets & Scoring Engine** | `@WebServlet` endpoints, `@WebListener` metrics, `ScoringStrategy` polymorphism | `com.quiz.servlet`, `com.quiz.service.scoring` |
| **Frontend UI/UX & Responsiveness** | Responsive Bootstrap 5 SPA, timed exam runner, leaderboard podium, management portal | `src/main/resources/static/` (`index.html`, `css/`, `js/`) |
| **Testing & Documentation** | JUnit 5 integration & servlet tests, README, Architecture & DB guides | `src/test/java/com/quiz/`, `docs/`, `README.md` |

---

## 2. Git Branching & Pull Request Workflow

1. **Protected `main` branch**: Direct commits to `main` are avoided for feature work; every feature or fix is developed on a scoped branch.
2. **Branch Naming Convention**:
   - `feature/<short-name>` — new functionality (e.g., `feature/jakarta-servlets`, `feature/negative-marking-ui`)
   - `fix/<short-name>` — bug fixes (e.g., `fix/jdbc-schema-alignment`)
   - `docs/<short-name>` — documentation, diagrams, or presentation updates
3. **Commit Message Format** (Conventional Commits):
   - `feat: add DatabaseHealthServlet and PlatformContextListener`
   - `fix: deduct negative marking penalty in QuizAttemptService`
   - `test: add ServletIntegrationTests and end-to-end approval test`
   - `docs: update ER diagram and setup guide`
4. **Pull Request Checklist**:
   - [ ] Code compiles cleanly with Java 17+ (`mvn test-compile`)
   - [ ] All JUnit 5 tests pass (`mvn test`)
   - [ ] New classes and public methods include Javadoc comments
   - [ ] SQL queries use `PreparedStatement` or parameterized JPA queries (no string concatenation of user input)
   - [ ] Frontend HTML interpolation escapes untrusted text (`escapeHtml` / `textContent`)
   - [ ] UI verified on both desktop (`>= 1280px`) and mobile (`<= 390px`) viewports

---

## 3. Coding Standards

- **Java**: Follow standard Google/Oracle Java naming (`PascalCase` classes, `camelCase` methods/fields, `UPPER_SNAKE_CASE` constants), constructor-based dependency injection, and `@Transactional` boundaries on service methods.
- **Database**: Always align JPA `@Column` / `@JoinColumn` mappings with `schema.sql` and `quiz_platform_schema.sql`.
- **Frontend**: Keep modules separated (`api.js`, `auth.js`, `student.js`, `admin.js`, `app.js`) using IIFE encapsulation to prevent global namespace collisions.
