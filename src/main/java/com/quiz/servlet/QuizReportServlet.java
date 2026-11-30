package com.quiz.servlet;

import com.quiz.dao.ResultDAO;
import com.quiz.dto.LeaderboardEntryDto;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.context.support.WebApplicationContextUtils;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Jakarta HttpServlet generating aggregated Quiz Performance Reports in HTML and downloadable CSV formats.
 * Integrates ResultDAO and direct JDBC PreparedStatement aggregations.
 */
@WebServlet(name = "QuizReportServlet", urlPatterns = "/servlets/report-export")
public class QuizReportServlet extends HttpServlet {

    @Autowired(required = false)
    private DataSource dataSource;

    @Autowired(required = false)
    @Qualifier("resultJdbcDAO")
    private ResultDAO resultDAO;

    public QuizReportServlet() {
    }

    public QuizReportServlet(DataSource dataSource, ResultDAO resultDAO) {
        this.dataSource = dataSource;
        this.resultDAO = resultDAO;
    }

    @Override
    public void init() throws ServletException {
        if (getServletContext() != null) {
            var wac = WebApplicationContextUtils.getWebApplicationContext(getServletContext());
            if (wac != null) {
                if (this.dataSource == null) this.dataSource = wac.getBean(DataSource.class);
                if (this.resultDAO == null) this.resultDAO = wac.getBean("resultJdbcDAO", ResultDAO.class);
            }
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setCharacterEncoding("UTF-8");

        List<QuizMetricRow> quizMetrics = new ArrayList<>();
        List<LeaderboardEntryDto> leaderboard = new ArrayList<>();

        if (dataSource != null) {
            try (Connection conn = dataSource.getConnection()) {
                quizMetrics = loadQuizMetrics(conn);
            } catch (SQLException e) {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error computing analytics report: " + e.getMessage());
                return;
            }
        }
        if (resultDAO != null) {
            leaderboard = resultDAO.getGlobalLeaderboard(15);
        }

        if ("csv".equalsIgnoreCase(req.getParameter("format"))) {
            writeCsvReport(resp, quizMetrics, leaderboard);
            return;
        }

        writeHtmlReport(resp, quizMetrics, leaderboard);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        doGet(req, resp);
    }

    private List<QuizMetricRow> loadQuizMetrics(Connection conn) throws SQLException {
        String sql = "SELECT q.id, q.title, c.name AS category_name, q.scoring_mode, " +
                "COUNT(qa.id) AS attempt_count, " +
                "SUM(CASE WHEN qa.passed = true THEN 1 ELSE 0 END) AS pass_count, " +
                "AVG(qa.score) AS avg_score, " +
                "MAX(qa.score) AS max_score " +
                "FROM quizzes q " +
                "JOIN categories c ON q.category_id = c.id " +
                "LEFT JOIN quiz_attempts qa ON qa.quiz_id = q.id AND qa.status IN ('COMPLETED', 'TIMED_OUT') " +
                "WHERE q.status = 'APPROVED' " +
                "GROUP BY q.id, q.title, c.name, q.scoring_mode " +
                "ORDER BY q.id ASC";
        List<QuizMetricRow> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long attempts = rs.getLong("attempt_count");
                long passed = rs.getLong("pass_count");
                double passRate = attempts > 0 ? Math.round(((double) passed / attempts) * 1000.0) / 10.0 : 0.0;
                double avgScore = Math.round(rs.getDouble("avg_score") * 10.0) / 10.0;
                int maxScore = rs.getInt("max_score");
                rows.add(new QuizMetricRow(
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getString("category_name"),
                        rs.getString("scoring_mode"),
                        attempts,
                        passed,
                        passRate,
                        avgScore,
                        maxScore
                ));
            }
        }
        return rows;
    }

    private void writeCsvReport(HttpServletResponse resp, List<QuizMetricRow> metrics,
                                List<LeaderboardEntryDto> leaderboard) throws IOException {
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"quiz-analytics-report.csv\"");
        PrintWriter out = resp.getWriter();

        out.println("Section,ID_Or_Rank,Title_Or_Candidate,Category_Or_Scope,Scoring_Mode,Attempts,Passed,Pass_Rate_Pct,Avg_Or_Total_Score,Max_Score_Or_Marks");
        for (QuizMetricRow m : metrics) {
            out.printf("QUIZ_SUMMARY,%d,%s,%s,%s,%d,%d,%.1f,%.1f,%d%n",
                    m.id,
                    csvEscape(m.title),
                    csvEscape(m.categoryName),
                    csvEscape(m.scoringMode),
                    m.attempts,
                    m.passed,
                    m.passRate,
                    m.avgScore,
                    m.maxScore);
        }
        for (LeaderboardEntryDto e : leaderboard) {
            out.printf("LEADERBOARD,%d,%s,%s,GLOBAL,1,1,%.1f,%d,%d%n",
                    e.getRank(),
                    csvEscape(e.getFullName() != null ? e.getFullName() : e.getUsername()),
                    csvEscape(e.getQuizTitle()),
                    e.getPercentage() != null ? e.getPercentage() : 0.0,
                    e.getScore() != null ? e.getScore() : 0,
                    e.getTotalMarks() != null ? e.getTotalMarks() : 0);
        }
    }

    private void writeHtmlReport(HttpServletResponse resp, List<QuizMetricRow> metrics,
                                 List<LeaderboardEntryDto> leaderboard) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();

        out.println("<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>");
        out.println("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        out.println("<title>Performance Analytics Report | QuizMaster</title>");
        out.println("<link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css' rel='stylesheet'>");
        out.println("</head><body class='bg-light'>");
        out.println("<nav class='navbar navbar-dark' style='background:linear-gradient(135deg,#0f172a 0%,#1e1b4b 55%,#312e81 100%);'>");
        out.println("<div class='container'><span class='navbar-brand fw-bold'>QuizMaster &bull; Analytics Report</span>");
        out.println("<div class='d-flex gap-2'>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/db-health'>System Health</a>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/quiz-catalog'>Catalog</a>");
        out.println("<a class='btn btn-sm btn-warning fw-semibold' href='/'>Main Portal</a>");
        out.println("</div></div></nav>");

        out.println("<main class='container my-4'>");
        out.println("<div class='d-flex justify-content-between align-items-center flex-wrap gap-2 mb-4'>");
        out.println("<div><h3 class='fw-bold mb-1'>Assessment Summary &amp; Leaderboard Report</h3>");
        out.println("<p class='text-muted mb-0'>Aggregated performance statistics across approved assessments</p></div>");
        out.println("<div class='d-flex gap-2'>");
        out.println("<a href='/servlets/report-export?format=csv' class='btn btn-success fw-semibold'>Download CSV Report</a>");
        out.println("<button onclick='window.print()' class='btn btn-outline-primary'>Print Report</button>");
        out.println("</div></div>");

        out.println("<div class='card shadow-sm border-0 mb-4'><div class='card-header bg-white py-3'><h5 class='fw-bold mb-0'>Quiz Performance Summary</h5></div>");
        out.println("<div class='table-responsive'><table class='table table-hover align-middle mb-0'><thead class='table-light'>");
        out.println("<tr><th>ID</th><th>Quiz Title</th><th>Category</th><th>Scoring Mode</th><th>Attempts</th><th>Pass Rate</th><th>Avg Score</th><th>High Score</th></tr></thead><tbody>");
        for (QuizMetricRow m : metrics) {
            out.println("<tr><td>" + m.id + "</td><td class='fw-semibold'>" + escapeHtml(m.title) + "</td>");
            out.println("<td>" + escapeHtml(m.categoryName) + "</td><td><span class='badge bg-light text-dark border'>" + escapeHtml(m.scoringMode) + "</span></td>");
            out.println("<td>" + m.attempts + "</td><td>" + m.passRate + "%</td><td>" + m.avgScore + "</td><td>" + m.maxScore + "</td></tr>");
        }
        out.println("</tbody></table></div></div>");

        out.println("<div class='card shadow-sm border-0'><div class='card-header bg-white py-3'><h5 class='fw-bold mb-0'>Global Leaderboard Snapshot</h5></div>");
        out.println("<div class='table-responsive'><table class='table table-hover align-middle mb-0'><thead class='table-light'>");
        out.println("<tr><th>Rank</th><th>Candidate</th><th>Score</th><th>Percentage</th></tr></thead><tbody>");
        for (LeaderboardEntryDto e : leaderboard) {
            out.println("<tr><td>#" + e.getRank() + "</td><td class='fw-semibold'>"
                    + escapeHtml(e.getFullName() != null ? e.getFullName() : e.getUsername()) + "</td>");
            out.println("<td>" + e.getScore() + " / " + e.getTotalMarks() + "</td><td>" + e.getPercentage() + "%</td></tr>");
        }
        out.println("</tbody></table></div></div></main></body></html>");
    }

    private String csvEscape(String val) {
        if (val == null) return "";
        String cleaned = val.replace("\"", "\"\"");
        if (!cleaned.isEmpty() && "=+-@".indexOf(cleaned.charAt(0)) >= 0) {
            cleaned = "'" + cleaned;
        }
        return "\"" + cleaned + "\"";
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private record QuizMetricRow(long id, String title, String categoryName, String scoringMode,
                                 long attempts, long passed, double passRate, double avgScore, int maxScore) {}
}
