package com.quiz.servlet;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.ServletRequestEvent;
import jakarta.servlet.ServletRequestListener;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Jakarta Servlet Lifecycle & Session Listener.
 * Tracks container startup timestamp, active HTTP sessions, and total served requests
 * inside ServletContext attributes for real-time servlet diagnostics.
 */
@WebListener
public class PlatformContextListener implements ServletContextListener, HttpSessionListener, ServletRequestListener {

    public static final String ATTR_STARTED_AT = "quizPlatformStartedAt";
    public static final String ATTR_ACTIVE_SESSIONS = "quizPlatformActiveSessions";
    public static final String ATTR_TOTAL_REQUESTS = "quizPlatformTotalRequests";

    private final AtomicInteger activeSessions = new AtomicInteger(0);
    private final AtomicLong totalRequests = new AtomicLong(0);

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ServletContext ctx = sce.getServletContext();
        ctx.setAttribute(ATTR_STARTED_AT, Instant.now().toString());
        ctx.setAttribute(ATTR_ACTIVE_SESSIONS, activeSessions);
        ctx.setAttribute(ATTR_TOTAL_REQUESTS, totalRequests);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // Cleanup attributes on shutdown
        ServletContext ctx = sce.getServletContext();
        ctx.removeAttribute(ATTR_STARTED_AT);
        ctx.removeAttribute(ATTR_ACTIVE_SESSIONS);
        ctx.removeAttribute(ATTR_TOTAL_REQUESTS);
    }

    @Override
    public void sessionCreated(HttpSessionEvent se) {
        activeSessions.incrementAndGet();
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        activeSessions.updateAndGet(val -> Math.max(0, val - 1));
    }

    @Override
    public void requestInitialized(ServletRequestEvent sre) {
        totalRequests.incrementAndGet();
    }
}
