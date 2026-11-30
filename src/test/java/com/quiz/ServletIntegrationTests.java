package com.quiz;

import com.quiz.dao.ResultDAO;
import com.quiz.servlet.DatabaseHealthServlet;
import com.quiz.servlet.PlatformContextListener;
import com.quiz.servlet.QuizCatalogServlet;
import com.quiz.servlet.QuizReportServlet;
import jakarta.servlet.ServletContextEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests verifying all Jakarta HttpServlets and ServletContextListener
 * against the live embedded H2 DataSource and HikariCP connection pool.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("h2")
class ServletIntegrationTests {

    @Autowired
    private DataSource dataSource;

    @Autowired
    @Qualifier("resultJdbcDAO")
    private ResultDAO resultDAO;

    @Test
    @DisplayName("DatabaseHealthServlet renders HTML diagnostics and JSON metrics from live DataSource")
    void databaseHealthServlet_rendersHtmlAndJson() throws Exception {
        MockServletContext servletContext = new MockServletContext();
        PlatformContextListener listener = new PlatformContextListener();
        listener.contextInitialized(new ServletContextEvent(servletContext));

        DatabaseHealthServlet servlet = new DatabaseHealthServlet(dataSource);
        servlet.init(new MockServletConfig(servletContext));

        // 1. HTML response check
        MockHttpServletRequest htmlReq = new MockHttpServletRequest("GET", "/servlets/db-health");
        MockHttpServletResponse htmlResp = new MockHttpServletResponse();
        servlet.service(htmlReq, htmlResp);

        assertEquals(200, htmlResp.getStatus());
        String htmlBody = htmlResp.getContentAsString();
        assertTrue(htmlBody.contains("CONNECTION HEALTHY (UP)"));
        assertTrue(htmlBody.contains("system_settings"));
        assertTrue(htmlBody.contains("quiz_attempts"));
        assertFalse(htmlBody.contains("JSON Endpoint"));
        assertFalse(htmlBody.contains("format=json"));
        assertFalse(htmlBody.contains("jdbc:h2:mem:quizdb"));
        assertFalse(htmlBody.contains("DatabaseHealthServlet"));

        // 2. JSON response check
        MockHttpServletRequest jsonReq = new MockHttpServletRequest("GET", "/servlets/db-health");
        jsonReq.setParameter("format", "json");
        MockHttpServletResponse jsonResp = new MockHttpServletResponse();
        servlet.service(jsonReq, jsonResp);

        assertEquals(200, jsonResp.getStatus());
        assertTrue(jsonResp.getContentType().contains("application/json"));
        String jsonBody = jsonResp.getContentAsString();
        assertTrue(jsonBody.contains("\"status\": \"UP\""));
        assertTrue(jsonBody.contains("\"quizzes\":"));
    }

    @Test
    @DisplayName("QuizCatalogServlet filters approved quizzes safely and prevents XSS")
    void quizCatalogServlet_filtersAndEscapesXss() throws Exception {
        QuizCatalogServlet servlet = new QuizCatalogServlet(dataSource);
        servlet.init(new MockServletConfig());

        // 1. Keyword search HTML with XSS payload check
        MockHttpServletRequest xssReq = new MockHttpServletRequest("GET", "/servlets/quiz-catalog");
        xssReq.setParameter("keyword", "<script>alert(1)</script>");
        MockHttpServletResponse xssResp = new MockHttpServletResponse();
        servlet.service(xssReq, xssResp);

        assertEquals(200, xssResp.getStatus());
        String html = xssResp.getContentAsString();
        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertFalse(html.contains("format=json"));
        assertFalse(html.contains("QuizCatalogServlet"));

        // 2. JSON catalog check (should exclude PENDING_APPROVAL quizzes)
        MockHttpServletRequest jsonReq = new MockHttpServletRequest("GET", "/servlets/quiz-catalog");
        jsonReq.setParameter("format", "json");
        MockHttpServletResponse jsonResp = new MockHttpServletResponse();
        servlet.service(jsonReq, jsonResp);

        assertEquals(200, jsonResp.getStatus());
        String json = jsonResp.getContentAsString();
        assertTrue(json.contains("Java Core Foundations"));
        assertTrue(json.contains("NEGATIVE_MARKING"));
        assertFalse(json.contains("Java Concurrency & Multithreading Mastery"));
    }

    @Test
    @DisplayName("QuizReportServlet exports valid CSV and HTML performance reports")
    void quizReportServlet_exportsCsvAndHtml() throws Exception {
        QuizReportServlet servlet = new QuizReportServlet(dataSource, resultDAO);
        servlet.init(new MockServletConfig());

        // 1. CSV Export check
        MockHttpServletRequest csvReq = new MockHttpServletRequest("GET", "/servlets/report-export");
        csvReq.setParameter("format", "csv");
        MockHttpServletResponse csvResp = new MockHttpServletResponse();
        servlet.service(csvReq, csvResp);

        assertEquals(200, csvResp.getStatus());
        assertTrue(csvResp.getContentType().contains("text/csv"));
        assertTrue(csvResp.getHeader("Content-Disposition").contains("quiz-analytics-report.csv"));
        String csv = csvResp.getContentAsString();
        assertTrue(csv.contains("QUIZ_SUMMARY"));
        assertTrue(csv.contains("LEADERBOARD"));

        // 2. HTML Report check
        MockHttpServletRequest htmlReq = new MockHttpServletRequest("GET", "/servlets/report-export");
        MockHttpServletResponse htmlResp = new MockHttpServletResponse();
        servlet.service(htmlReq, htmlResp);

        assertEquals(200, htmlResp.getStatus());
        assertTrue(htmlResp.getContentAsString().contains("Assessment Summary"));
    }
}
