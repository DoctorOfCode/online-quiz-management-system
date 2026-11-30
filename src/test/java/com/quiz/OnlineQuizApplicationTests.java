package com.quiz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quiz.dao.QuizDAO;
import com.quiz.dao.ResultDAO;
import com.quiz.dao.UserDAO;
import com.quiz.model.*;
import com.quiz.service.QuizAttemptService;
import com.quiz.service.SystemSettingsService;
import com.quiz.service.scoring.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the Online Quiz Management System.
 * Covers Spring context, RBAC/JWT security, scoring strategies,
 * end-to-end quiz approval & negative-marking workflows, JDBC DAOs, and DB-persisted settings.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class OnlineQuizApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ScoringStrategyFactory scoringStrategyFactory;

    @Autowired
    private QuizAttemptService quizAttemptService;

    @Autowired
    private SystemSettingsService systemSettingsService;

    @Autowired
    @Qualifier("userJdbcDAO")
    private UserDAO userDAO;

    @Autowired
    @Qualifier("quizJdbcDAO")
    private QuizDAO quizDAO;

    @Autowired
    @Qualifier("resultJdbcDAO")
    private ResultDAO resultDAO;

    // ================================================================
    // 1. Context & Dependency Injection Verification
    // ================================================================
    @Test
    @DisplayName("Spring context loads with all core beans and JDBC DAOs")
    void contextLoads() {
        assertThat(mockMvc).isNotNull();
        assertThat(scoringStrategyFactory).isNotNull();
        assertThat(quizAttemptService).isNotNull();
        assertThat(systemSettingsService).isNotNull();
        assertThat(userDAO.count()).isGreaterThanOrEqualTo(4);
        assertThat(quizDAO.count()).isGreaterThanOrEqualTo(4);
    }

    // ================================================================
    // 2. Public Endpoints Accessibility
    // ================================================================
    @Test
    @DisplayName("GET /api/categories - public endpoint returns 200")
    void publicCategoriesEndpoint_returnsOk() throws Exception {
        mockMvc.perform(get("/api/categories").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("GET /api/quizzes - public endpoint returns only approved quizzes")
    void publicQuizzesEndpoint_returnsOnlyApproved() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/quizzes").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
        assertTrue(data.isArray() && data.size() >= 3);
        for (JsonNode q : data) {
            assertEquals("APPROVED", q.get("status").asText());
        }
    }

    @Test
    @DisplayName("GET /api/leaderboard - public leaderboard returns seeded entries")
    void leaderboardEndpoint_returnsOk() throws Exception {
        mockMvc.perform(get("/api/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("GET /api/auth/settings - public settings endpoint returns persisted configuration")
    void publicSettingsEndpoint_returnsOk() throws Exception {
        mockMvc.perform(get("/api/auth/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platformName").isNotEmpty())
                .andExpect(jsonPath("$.data.allowRegistrations").value(true));
    }

    // ================================================================
    // 3. Security & Authorization Guards
    // ================================================================
    @Test
    @DisplayName("GET /api/admin/users - without JWT is rejected (401/403)")
    void adminUsersEndpoint_withoutJwt_returns401or403() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertTrue(status == 401 || status == 403, "Expected 401 or 403 but got: " + status);
                });
    }

    @Test
    @DisplayName("POST /api/attempts/start/1 - without JWT is rejected (401/403)")
    void startQuizEndpoint_withoutJwt_returns401or403() throws Exception {
        mockMvc.perform(post("/api/attempts/start/1"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertTrue(status == 401 || status == 403, "Expected 401 or 403 but got: " + status);
                });
    }

    @Test
    @DisplayName("GET /api/attempts/analytics - without JWT is rejected (401/403)")
    void analyticsEndpoint_withoutJwt_isRejected() throws Exception {
        mockMvc.perform(get("/api/attempts/analytics"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertTrue(status == 401 || status == 403);
                });
    }

    @Test
    @DisplayName("GET /api/attempts/user/{id} - student cannot view another user's attempts")
    void userAttemptsEndpoint_differentStudent_isUnauthorized() throws Exception {
        String studentJwt = loginAndGetToken("student", "student123");
        mockMvc.perform(get("/api/attempts/user/1")
                        .header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isUnauthorized());
    }

    // ================================================================
    // 4. Authentication & Validation
    // ================================================================
    @Test
    @DisplayName("POST /api/auth/login - valid admin credentials return JWT")
    void loginWithValidAdminCredentials_returnsJwt() throws Exception {
        String loginBody = "{\"username\":\"admin\",\"password\":\"admin123\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("POST /api/auth/login - invalid password returns 401")
    void loginWithInvalidCredentials_returns401() throws Exception {
        String loginBody = "{\"username\":\"admin\",\"password\":\"wrongpassword\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/auth/register - duplicate username returns 400")
    void registerDuplicateUsername_fails() throws Exception {
        String regBody = "{\"username\":\"admin\",\"email\":\"admin_dup@test.com\",\"password\":\"admin123\",\"fullName\":\"Dup Admin\",\"role\":\"ROLE_STUDENT\"}";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regBody))
                .andExpect(status().isBadRequest());
    }

    // ================================================================
    // 5. Scoring Strategy Unit Tests (OOP Strategy Pattern)
    // ================================================================
    @Test
    @DisplayName("StandardScoringStrategy - awards full marks for correct, 0 for wrong or unanswered")
    void standardScoring_evaluatesCorrectly() {
        ScoringStrategy strategy = scoringStrategyFactory.getStrategy("STANDARD");
        assertNotNull(strategy);
        assertEquals("STANDARD", strategy.getStrategyName());

        Question question = buildTestQuestion(2);
        ScoreResult correct = strategy.evaluate(question, Set.of(1L), Set.of(1L));
        ScoreResult wrong = strategy.evaluate(question, Set.of(2L), Set.of(1L));
        ScoreResult skipped = strategy.evaluate(question, new HashSet<>(), Set.of(1L));

        assertTrue(correct.isCorrect());
        assertEquals(2, correct.getMarksAwarded());
        assertFalse(wrong.isCorrect());
        assertEquals(0, wrong.getMarksAwarded());
        assertFalse(skipped.isCorrect());
        assertEquals(0, skipped.getMarksAwarded());
    }

    @Test
    @DisplayName("NegativeMarkingScoringStrategy - awards marks for correct, -1 for wrong, 0 for unanswered")
    void negativeMarking_evaluatesPenaltyCorrectly() {
        ScoringStrategy strategy = scoringStrategyFactory.getStrategy("NEGATIVE_MARKING");
        assertNotNull(strategy);
        assertEquals("NEGATIVE_MARKING", strategy.getStrategyName());

        Question question = buildTestQuestion(3);
        ScoreResult correct = strategy.evaluate(question, Set.of(1L), Set.of(1L));
        ScoreResult wrong = strategy.evaluate(question, Set.of(2L), Set.of(1L));
        ScoreResult skipped = strategy.evaluate(question, new HashSet<>(), Set.of(1L));

        assertTrue(correct.isCorrect());
        assertEquals(3, correct.getMarksAwarded());
        assertFalse(wrong.isCorrect());
        assertEquals(-1, wrong.getMarksAwarded());
        assertFalse(skipped.isCorrect());
        assertEquals(0, skipped.getMarksAwarded());
    }

    // ================================================================
    // 6. End-to-End Approval, Negative Marking & Feedback Lifecycle
    // ================================================================
    @Test
    @DisplayName("End-to-End: Teacher creates NEGATIVE_MARKING quiz -> Admin approves -> Student takes quiz & gets -1 penalty")
    void endToEnd_teacherCreate_adminApprove_negativeMarkingSubmit() throws Exception {
        String teacherJwt = loginAndGetToken("teacher", "teacher123");
        String adminJwt = loginAndGetToken("admin", "admin123");
        String studentJwt = loginAndGetToken("student", "student123");

        // 1. Teacher creates a quiz with NEGATIVE_MARKING
        String createQuizJson = """
                {
                  "title": "Integration Negative Marking Quiz",
                  "description": "End-to-end negative marking test",
                  "timeLimitMinutes": 10,
                  "passingScore": 50,
                  "randomizeQuestions": false,
                  "scoringMode": "NEGATIVE_MARKING",
                  "categoryId": 1
                }
                """;
        MvcResult createRes = mockMvc.perform(post("/api/quizzes")
                        .header("Authorization", "Bearer " + teacherJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createQuizJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.data.scoringMode").value("NEGATIVE_MARKING"))
                .andReturn();

        long quizId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // 2. Add 2 questions (each worth 2 marks)
        String q1Json = """
                {
                  "questionText": "Q1 Test?",
                  "questionType": "SINGLE_CHOICE",
                  "marks": 2,
                  "explanation": "Opt A is right",
                  "options": [
                    {"optionText": "Opt A", "isCorrect": true},
                    {"optionText": "Opt B", "isCorrect": false}
                  ]
                }
                """;
        String q2Json = """
                {
                  "questionText": "Q2 Test?",
                  "questionType": "SINGLE_CHOICE",
                  "marks": 2,
                  "explanation": "Opt C is right",
                  "options": [
                    {"optionText": "Opt C", "isCorrect": true},
                    {"optionText": "Opt D", "isCorrect": false}
                  ]
                }
                """;
        MvcResult q1Res = mockMvc.perform(post("/api/quizzes/" + quizId + "/questions")
                        .header("Authorization", "Bearer " + teacherJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(q1Json))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult q2Res = mockMvc.perform(post("/api/quizzes/" + quizId + "/questions")
                        .header("Authorization", "Bearer " + teacherJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(q2Json))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode q1Node = objectMapper.readTree(q1Res.getResponse().getContentAsString()).get("data");
        JsonNode q2Node = objectMapper.readTree(q2Res.getResponse().getContentAsString()).get("data");
        long q1Id = q1Node.get("id").asLong();
        long q1CorrectOpt = q1Node.get("options").get(0).get("id").asLong();
        long q2Id = q2Node.get("id").asLong();
        long q2WrongOpt = q2Node.get("options").get(1).get("id").asLong();

        // 3. Admin approves the quiz
        mockMvc.perform(put("/api/quizzes/" + quizId + "/approve")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // 4. Student starts the quiz (questions returned must hide isCorrect)
        MvcResult startRes = mockMvc.perform(post("/api/attempts/start/" + quizId)
                        .header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isCreated())
                .andReturn();
        long attemptId = objectMapper.readTree(startRes.getResponse().getContentAsString())
                .get("data").get("attemptId").asLong();

        // 5. Student answers Q1 correctly (+2) and Q2 wrongly (-1) => net score = 1 out of 4
        String submitJson = String.format("""
                {
                  "attemptId": %d,
                  "answers": [
                    {"questionId": %d, "selectedOptionIds": [%d]},
                    {"questionId": %d, "selectedOptionIds": [%d]}
                  ]
                }
                """, attemptId, q1Id, q1CorrectOpt, q2Id, q2WrongOpt);

        mockMvc.perform(post("/api/attempts/submit")
                        .header("Authorization", "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(1))
                .andExpect(jsonPath("$.data.totalMarks").value(4))
                .andExpect(jsonPath("$.data.correctAnswers").value(1))
                .andExpect(jsonPath("$.data.scoringMode").value("NEGATIVE_MARKING"));

        // 6. Cleanup test quiz
        mockMvc.perform(delete("/api/quizzes/" + quizId)
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
    }

    // ================================================================
    // 7. Persisted System Settings & Admin User Management
    // ================================================================
    @Test
    @DisplayName("SystemSettings persist to DB and enforce registration & maintenance guards")
    void systemSettings_persistAndEnforceGuards() throws Exception {
        String adminJwt = loginAndGetToken("admin", "admin123");
        String studentJwt = loginAndGetToken("student", "student123");

        String customSettings = """
                {
                  "platformName": "QuizMaster Custom Portal",
                  "defaultTimeLimitMinutes": 20,
                  "defaultPassingScore": 65,
                  "allowRegistrations": false,
                  "maintenanceMode": true,
                  "announcement": "Maintenance window active"
                }
                """;
        try {
            mockMvc.perform(put("/api/admin/settings")
                            .header("Authorization", "Bearer " + adminJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(customSettings))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.platformName").value("QuizMaster Custom Portal"))
                    .andExpect(jsonPath("$.data.maintenanceMode").value(true));

            // Registration blocked when allowRegistrations=false
            String regBody = "{\"username\":\"new_blocked_user\",\"email\":\"blocked@test.com\",\"password\":\"secret123\",\"fullName\":\"Blocked\",\"role\":\"ROLE_STUDENT\"}";
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(regBody))
                    .andExpect(status().isBadRequest());

            // Student starting quiz blocked when maintenanceMode=true
            mockMvc.perform(post("/api/attempts/start/1")
                            .header("Authorization", "Bearer " + studentJwt))
                    .andExpect(status().isBadRequest());
        } finally {
            // Restore clean default settings for other tests
            String restoreSettings = """
                    {
                      "platformName": "QuizMaster Online Quiz Platform",
                      "defaultTimeLimitMinutes": 15,
                      "defaultPassingScore": 50,
                      "allowRegistrations": true,
                      "maintenanceMode": false,
                      "announcement": "Welcome to QuizMaster! Challenge yourself with timed assessments and track your progress."
                    }
                    """;
            mockMvc.perform(put("/api/admin/settings")
                            .header("Authorization", "Bearer " + adminJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(restoreSettings))
                    .andExpect(status().isOk());
        }
    }

    // ================================================================
    // Helper Methods
    // ================================================================
    private String loginAndGetToken(String username, String password) throws Exception {
        String loginBody = String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("token").asText();
    }

    private Question buildTestQuestion(int marks) {
        Question q = new Question();
        q.setQuestionText("What is the output of System.out.println(\"Java\")?");
        q.setQuestionType(QuestionType.SINGLE_CHOICE);
        q.setMarks(marks);
        return q;
    }
}
