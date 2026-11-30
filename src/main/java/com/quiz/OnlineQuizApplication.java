package com.quiz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;

/**
 * Entry point for the Online Quiz Management System.
 * Enables Jakarta Servlet component scanning (@WebServlet, @WebListener)
 * alongside Spring Boot REST controllers and Spring Security.
 */
@SpringBootApplication
@ServletComponentScan(basePackages = "com.quiz.servlet")
public class OnlineQuizApplication {

    public static void main(String[] args) {
        SpringApplication.run(OnlineQuizApplication.class, args);
        System.out.println("\n=================================================================");
        System.out.println(" Online Quiz Management System is Running!");
        System.out.println(" Application URL:     http://localhost:8080");
        System.out.println(" Admin Credentials:   admin / admin123");
        System.out.println(" Creator Credentials: teacher / teacher123");
        System.out.println(" Student Credentials: student / student123");
        System.out.println("=================================================================\n");
    }
}
