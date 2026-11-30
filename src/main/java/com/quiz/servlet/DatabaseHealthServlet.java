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
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Jakarta HttpServlet providing live JDBC Database Connectivity Diagnostics and Table Metrics.
 * Demonstrates pure HttpServlet lifecycle, direct DataSource JDBC Connection/DatabaseMetaData inspection,
 * PreparedStatement execution, and dual HTML / JSON response rendering.
 */
@WebServlet(name = "DatabaseHealthServlet", urlPatterns = "/servlets/db-health")
public class DatabaseHealthServlet extends HttpServlet {

    private static final List<String> MONITORED_TABLES = List.of(
            "users", "categories", "quizzes", "questions", "options",
            "quiz_attempts", "attempt_answers", "feedback", "system_settings"
    );

    @Autowired(required = false)
    private DataSource dataSource;

    public DatabaseHealthServlet() {
    }

    public DatabaseHealthServlet(DataSource dataSource) {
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

        String dbProduct = "Unknown";
        String dbVersion = "Unknown";
        String driverName = "Unknown";
        String jdbcUrl = "Unknown";
        boolean healthy = false;
        String errorMessage = null;
        Map<String, Long> tableCounts = new LinkedHashMap<>();

        if (dataSource == null) {
            errorMessage = "DataSource bean is unavailable in servlet context.";
        } else {
            try (Connection conn = dataSource.getConnection()) {
                DatabaseMetaData meta = conn.getMetaData();
                dbProduct = meta.getDatabaseProductName();
                dbVersion = meta.getDatabaseProductVersion();
                driverName = meta.getDriverName();
                jdbcUrl = sanitizeJdbcUrl(meta.getURL());
                healthy = conn.isValid(2);

                for (String table : MONITORED_TABLES) {
                    tableCounts.put(table, countTableRows(conn, table));
                }
            } catch (SQLException e) {
                errorMessage = e.getMessage();
            }
        }

        String startedAt = getContextAttrString(PlatformContextListener.ATTR_STARTED_AT, Instant.now().toString());
        long totalRequests = getContextCounter(PlatformContextListener.ATTR_TOTAL_REQUESTS);
        long activeSessions = getContextCounter(PlatformContextListener.ATTR_ACTIVE_SESSIONS);

        String format = req.getParameter("format");
        if ("json".equalsIgnoreCase(format)) {
            writeJsonResponse(resp, healthy, dbProduct, dbVersion, driverName, jdbcUrl,
                    startedAt, totalRequests, activeSessions, tableCounts, errorMessage);
            return;
        }

        writeHtmlResponse(resp, healthy, dbProduct, dbVersion, driverName, jdbcUrl,
                startedAt, totalRequests, activeSessions, tableCounts, errorMessage);
    }

    private long countTableRows(Connection conn, String tableName) {
        // Table name comes exclusively from the fixed MONITORED_TABLES allowlist
        String sql = "SELECT COUNT(*) FROM " + tableName;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException ignored) {
            return -1L;
        }
        return 0L;
    }

    private void writeJsonResponse(HttpServletResponse resp, boolean healthy, String dbProduct, String dbVersion,
                                   String driverName, String jdbcUrl, String startedAt, long totalRequests,
                                   long activeSessions, Map<String, Long> tableCounts, String errorMessage) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        resp.setStatus(healthy ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        PrintWriter out = resp.getWriter();

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"status\": \"").append(healthy ? "UP" : "DOWN").append("\",\n");
        sb.append("  \"databaseProduct\": \"").append(escapeJson(dbProduct)).append("\",\n");
        sb.append("  \"databaseVersion\": \"").append(escapeJson(dbVersion)).append("\",\n");
        sb.append("  \"driverName\": \"").append(escapeJson(driverName)).append("\",\n");
        sb.append("  \"jdbcUrl\": \"").append(escapeJson(jdbcUrl)).append("\",\n");
        sb.append("  \"startedAt\": \"").append(escapeJson(startedAt)).append("\",\n");
        sb.append("  \"totalServletRequests\": ").append(totalRequests).append(",\n");
        sb.append("  \"activeSessions\": ").append(activeSessions).append(",\n");
        if (errorMessage != null) {
            sb.append("  \"error\": \"").append(escapeJson(errorMessage)).append("\",\n");
        }
        sb.append("  \"tableRowCounts\": {\n");
        int idx = 0;
        for (Map.Entry<String, Long> entry : tableCounts.entrySet()) {
            sb.append("    \"").append(entry.getKey()).append("\": ").append(entry.getValue());
            if (++idx < tableCounts.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("  }\n");
        sb.append("}\n");
        out.print(sb.toString());
    }

    private void writeHtmlResponse(HttpServletResponse resp, boolean healthy, String dbProduct, String dbVersion,
                                   String driverName, String jdbcUrl, String startedAt, long totalRequests,
                                   long activeSessions, Map<String, Long> tableCounts, String errorMessage) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        resp.setStatus(healthy ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        PrintWriter out = resp.getWriter();

        out.println("<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>");
        out.println("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        out.println("<title>System Health Status | QuizMaster</title>");
        out.println("<link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css' rel='stylesheet'>");
        out.println("</head><body class='bg-light'>");
        out.println("<nav class='navbar navbar-dark' style='background:linear-gradient(135deg,#0f172a 0%,#1e1b4b 55%,#312e81 100%);'>");
        out.println("<div class='container'><span class='navbar-brand fw-bold'>QuizMaster &bull; System Health</span>");
        out.println("<div class='d-flex gap-2'>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/quiz-catalog'>Catalog</a>");
        out.println("<a class='btn btn-sm btn-outline-light' href='/servlets/report-export'>Reports</a>");
        out.println("<a class='btn btn-sm btn-warning fw-semibold' href='/'>Main Portal</a>");
        out.println("</div></div></nav>");

        out.println("<main class='container my-4'>");
        out.println("<div class='card shadow-sm border-0 mb-4'><div class='card-body p-4'>");
        out.println("<div class='d-flex justify-content-between align-items-center flex-wrap gap-2 mb-3'>");
        out.println("<div><h3 class='fw-bold mb-1'>Database Connectivity &amp; Schema Status</h3>");
        out.println("<p class='text-muted mb-0'>Live connection pool verification and relational table inventory</p></div>");
        out.println("<span class='badge fs-6 px-3 py-2 bg-" + (healthy ? "success" : "danger") + "'>"
                + (healthy ? "CONNECTION HEALTHY (UP)" : "CONNECTION FAILED (DOWN)") + "</span>");
        out.println("</div>");

        if (errorMessage != null) {
            out.println("<div class='alert alert-danger'>" + escapeHtml(errorMessage) + "</div>");
        }

        out.println("<div class='row g-3 mb-3'>");
        out.println(metricCol("Database Engine", dbProduct + " (" + dbVersion + ")"));
        out.println(metricCol("JDBC Driver", driverName));
        out.println(metricCol("Connection Pool", healthy ? "HikariCP Active" : "Unavailable"));
        out.println(metricCol("Container Started", startedAt));
        out.println("</div>");

        out.println("<div class='d-flex gap-3 flex-wrap small text-muted'>");
        out.println("<span><strong>Total Requests Tracked:</strong> " + totalRequests + "</span>");
        out.println("<span><strong>Active HTTP Sessions:</strong> " + activeSessions + "</span>");
        out.println("</div></div></div>");

        out.println("<div class='card shadow-sm border-0'><div class='card-header bg-white py-3'><h5 class='fw-bold mb-0'>Schema Table Inventory &amp; Live Row Counts</h5></div>");
        out.println("<div class='table-responsive'><table class='table table-hover align-middle mb-0'>");
        out.println("<thead class='table-light'><tr><th>#</th><th>Table Name</th><th>Live Row Count</th><th>Connectivity Status</th></tr></thead><tbody>");
        int i = 1;
        for (Map.Entry<String, Long> entry : tableCounts.entrySet()) {
            long count = entry.getValue();
            out.println("<tr><td>" + (i++) + "</td><td class='fw-semibold'><code>" + escapeHtml(entry.getKey()) + "</code></td>");
            out.println("<td>" + (count >= 0 ? count : "N/A") + "</td>");
            out.println("<td><span class='badge bg-" + (count >= 0 ? "success-subtle text-success border border-success-subtle" : "warning") + "'>"
                    + (count >= 0 ? "Accessible" : "Unavailable") + "</span></td></tr>");
        }
        out.println("</tbody></table></div></div></main></body></html>");
    }

    private String metricCol(String label, String value) {
        return "<div class='col-md-6 col-lg-3'><div class='p-3 bg-white border rounded h-100'>"
                + "<div class='small text-muted fw-semibold'>" + escapeHtml(label) + "</div>"
                + "<div class='fw-bold text-dark text-break'>" + escapeHtml(value) + "</div></div></div>";
    }

    private String getContextAttrString(String key, String fallback) {
        if (getServletContext() == null) return fallback;
        Object val = getServletContext().getAttribute(key);
        return val != null ? val.toString() : fallback;
    }

    private long getContextCounter(String key) {
        if (getServletContext() == null) return 0L;
        Object val = getServletContext().getAttribute(key);
        if (val instanceof AtomicLong al) return al.get();
        if (val instanceof AtomicInteger ai) return ai.get();
        return 0L;
    }

    private String sanitizeJdbcUrl(String url) {
        if (url == null) return "Unknown";
        int qIdx = url.indexOf('?');
        return qIdx > 0 ? url.substring(0, qIdx) : url;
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
}
