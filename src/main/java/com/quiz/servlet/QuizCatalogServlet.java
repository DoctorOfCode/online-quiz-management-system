package com.quiz.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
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
 * Jakarta HttpServlet rendering a server-side searchable Quiz Catalog directly via JDBC PreparedStatements.
 * Demonstrates request parameter parsing, SQL injection-safe filtering, and responsive server-side HTML/JSON rendering.
 */
@WebServlet(name = "QuizCatalogServlet", urlPatterns = "/servlets/quiz-catalog")
public class QuizCatalogServlet extends HttpServlet {

    @Autowired(required = false)
    private DataSource dataSource;

    public QuizCatalogServlet() {
    }

    public QuizCatalogServlet(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void init() throws ServletException {
        if (this.dataSource == null && getServletContext() != null) {
            var wac = WebApplicationContextUtils.getWebApplicationContext(getServletContext());
            if (wac != null) {
                this.dataSource = wac.getBean(DataSource.class);
            }
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setCharacterEncoding("UTF-8");
        String keyword = req.getParameter("keyword") != null ? req.getParameter("keyword").trim() : "";
        String catParam = req.getParameter("categoryId");
        Long categoryId = parseLongSafe(catParam);

        List<CatalogRow> rows = new ArrayList<>();
        List<CategoryOption> categories = new ArrayList<>();

        if (dataSource != null) {
            try (Connection conn = dataSource.getConnection()) {
                categories = fetchCategories(conn);
                rows = fetchApprovedQuizzes(conn, categoryId, keyword);
            } catch (SQLException e) {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "JDBC error loading catalog: " + e.getMessage());
                return;
            }
        }

        if ("json".equalsIgnoreCase(req.getParameter("format"))) {
            writeJson(resp, rows);
            return;
        }

        writeHtml(resp, rows, categories, categoryId, keyword);
    }

    private List<CategoryOption> fetchCategories(Connection conn) throws SQLException {
        List<CategoryOption> list = new ArrayList<>();
        String sql = "SELECT id, name FROM categories ORDER BY name ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new CategoryOption(rs.getLong("id"), rs.getString("name")));
            }
        }
        return list;
    }

    private List<CatalogRow> fetchApprovedQuizzes(Connection conn, Long categoryId, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT q.id, q.title, q.description, q.time_limit_minutes, q.total_marks, " +
                "q.passing_score, q.scoring_mode, c.name AS category_name, " +
                "(SELECT COUNT(*) FROM questions qs WHERE qs.quiz_id = q.id) AS question_count " +
                "FROM quizzes q JOIN categories c ON q.category_id = c.id " +
                "WHERE q.status = 'APPROVED'"
        );
        List<Object> params = new ArrayList<>();
        if (categoryId != null) {
            sql.append(" AND q.category_id = ?");
            params.add(categoryId);
        }
        if (!keyword.isEmpty()) {
            sql.append(" AND (LOWER(q.title) LIKE LOWER(?) OR LOWER(COALESCE(q.description, '')) LIKE LOWER(?))");
            String pattern = "%" + keyword + "%";
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY q.id ASC");

        List<CatalogRow> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new CatalogRow(
                            rs.getLong("id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            rs.getInt("time_limit_minutes"),
                            rs.getInt("total_marks"),
                            rs.getInt("passing_score"),
                            rs.getString("scoring_mode"),
                            rs.getString("category_name"),
                            rs.getInt("question_count")
                    ));
                }
            }
        }
        return rows;
    }

    private void writeJson(HttpServletResponse resp, List<CatalogRow> rows) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < rows.size(); i++) {
            CatalogRow r = rows.get(i);
            sb.append("  {")
              .append("\"id\": ").append(r.id).append(", ")
              .append("\"title\": \"").append(escapeJson(r.title)).append("\", ")
              .append("\"category\": \"").append(escapeJson(r.categoryName)).append("\", ")
              .append("\"timeLimitMinutes\": ").append(r.timeLimitMinutes).append(", ")
              .append("\"totalMarks\": ").append(r.totalMarks).append(", ")
              .append("\"passingScore\": ").append(r.passingScore).append(", ")
              .append("\"scoringMode\": \"").append(escapeJson(r.scoringMode)).append("\", ")
              .append("\"questionCount\": ").append(r.questionCount)
              .append("}");
            if (i + 1 < rows.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        out.print(sb.toString());
    }

    private void writeHtml(HttpServletResponse resp, List<CatalogRow> rows, List<CategoryOption> categories,
                           Long selectedCategoryId, String keyword) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();

        out.println("<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>");
        out.println("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        out.println("<title>Assessment Directory | QuizMaster</title>");
        out.println("<link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css' rel='stylesheet'>");
        out.println("</head><body class='bg-light'>");

        out.println("<nav class='navbar navbar-dark' style='background:linear-gradient(135deg,#0f172a 0%,#1e1b4b 55%,#312e81 100%);'>");
        out.println("<div class='container'><span class='navbar-brand fw-bold'>QuizMaster &bull; Assessment Directory</span>");
        out.println("<div class='d-flex gap-2'>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/db-health'>System Health</a>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/report-export'>Reports</a>");
        out.println("<a class='btn btn-sm btn-warning fw-semibold' href='/'>Main Portal</a>");
        out.println("</div></div></nav>");

        out.println("<main class='container my-4'>");
        out.println("<div class='card shadow-sm border-0 mb-4 p-4'>");
        out.println("<h3 class='fw-bold mb-1'>Approved Assessment Catalog</h3>");
        out.println("<p class='text-muted mb-3'>Browse published quizzes by keyword or subject category</p>");

        out.println("<form method='get' action='/servlets/quiz-catalog' class='row g-2 align-items-end'>");
        out.println("<div class='col-md-5'><label class='form-label small fw-semibold'>Search Keyword</label>");
        out.println("<input type='text' class='form-control' name='keyword' value='" + escapeHtml(keyword) + "' placeholder='Search title or description...'></div>");
        out.println("<div class='col-md-4'><label class='form-label small fw-semibold'>Category</label>");
        out.println("<select class='form-select' name='categoryId'><option value=''>All Categories</option>");
        for (CategoryOption c : categories) {
            String sel = (selectedCategoryId != null && selectedCategoryId.equals(c.id)) ? " selected" : "";
            out.println("<option value='" + c.id + "'" + sel + ">" + escapeHtml(c.name) + "</option>");
        }
        out.println("</select></div>");
        out.println("<div class='col-md-3 d-flex gap-2'><button type='submit' class='btn btn-primary flex-fill fw-semibold'>Filter</button>");
        out.println("<a href='/servlets/quiz-catalog' class='btn btn-outline-secondary'>Reset</a></div>");
        out.println("</form></div>");

        out.println("<div class='row g-3'>");
        if (rows.isEmpty()) {
            out.println("<div class='col-12'><div class='alert alert-info'>No approved quizzes matched your criteria.</div></div>");
        } else {
            for (CatalogRow r : rows) {
                boolean neg = "NEGATIVE_MARKING".equalsIgnoreCase(r.scoringMode);
                out.println("<div class='col-md-6 col-lg-4'><div class='card h-100 shadow-sm border-0'><div class='card-body d-flex flex-column'>");
                out.println("<div class='d-flex justify-content-between align-items-center mb-2'>");
                out.println("<span class='badge bg-primary-subtle text-primary border border-primary-subtle'>" + escapeHtml(r.categoryName) + "</span>");
                out.println("<span class='badge bg-" + (neg ? "warning text-dark" : "light text-dark border") + "'>"
                        + (neg ? "Negative Marking (-1)" : "Standard Scoring") + "</span></div>");
                out.println("<h5 class='fw-bold'>" + escapeHtml(r.title) + "</h5>");
                out.println("<p class='text-muted small flex-grow-1'>" + escapeHtml(r.description != null ? r.description : "") + "</p>");
                out.println("<div class='border-top pt-2 mt-2 d-flex justify-content-between small text-muted'>");
                out.println("<span>Questions: <strong>" + r.questionCount + "</strong></span>");
                out.println("<span>Limit: <strong>" + r.timeLimitMinutes + "m</strong></span>");
                out.println("<span>Pass: <strong>" + r.passingScore + "%</strong></span>");
                out.println("</div></div></div></div>");
            }
        }
        out.println("</div></main></body></html>");
    }

    private Long parseLongSafe(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private record CategoryOption(long id, String name) {}

    private record CatalogRow(long id, String title, String description, int timeLimitMinutes,
                              int totalMarks, int passingScore, String scoringMode,
                              String categoryName, int questionCount) {}
}
