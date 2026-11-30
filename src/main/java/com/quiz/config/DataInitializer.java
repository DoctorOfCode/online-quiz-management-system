package com.quiz.config;

import com.quiz.model.*;
import com.quiz.repository.*;
import com.quiz.service.SystemSettingsService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Populates initial seed data (Users, Categories, Quizzes, Questions, Sample Attempts & System Settings)
 * on application startup when the database is empty.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final FeedbackRepository feedbackRepository;
    private final SystemSettingsService systemSettingsService;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           CategoryRepository categoryRepository,
                           QuizRepository quizRepository,
                           QuestionRepository questionRepository,
                           QuizAttemptRepository attemptRepository,
                           FeedbackRepository feedbackRepository,
                           SystemSettingsService systemSettingsService,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.feedbackRepository = feedbackRepository;
        this.systemSettingsService = systemSettingsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Ensure persisted system settings row exists
        systemSettingsService.getOrCreateEntity();

        if (userRepository.count() > 0) {
            return; // Data already initialized
        }

        System.out.println(">>> Initializing Online Quiz System sample data...");

        // 1. Seed Users
        User admin = new User("admin", "admin@quizsystem.com", passwordEncoder.encode("admin123"), "System Administrator", Role.ROLE_ADMIN);
        User teacher = new User("teacher", "teacher@quizsystem.com", passwordEncoder.encode("teacher123"), "Prof. Robert Smith", Role.ROLE_TEACHER);
        User student = new User("student", "student@quizsystem.com", passwordEncoder.encode("student123"), "Alice Johnson", Role.ROLE_STUDENT);
        User student2 = new User("rohit", "rohit@quizsystem.com", passwordEncoder.encode("student123"), "Rohit Sharma", Role.ROLE_STUDENT);

        userRepository.saveAll(List.of(admin, teacher, student, student2));

        // 2. Seed Categories
        Category javaCategory = new Category("Java Programming", "Core Java, OOPs, Collections, Concurrency, and JVM concepts.");
        Category springCategory = new Category("Spring Boot Framework", "Spring Boot 3, Spring Data JPA, REST APIs, and Security.");
        Category webCategory = new Category("Web Technologies & SQL", "Jakarta Servlets, HTTP protocol, SQL databases, and JDBC optimization.");

        categoryRepository.saveAll(List.of(javaCategory, springCategory, webCategory));

        // 3. Seed Quiz 1: Java Core Foundations (APPROVED, STANDARD)
        Quiz javaQuiz = new Quiz("Java Core Foundations", "Test your core Java knowledge on data types, immutability, collections, and memory management.", 10, 60, true, javaCategory);
        javaQuiz.setCreator(teacher);
        javaQuiz.setScoringMode("STANDARD");
        javaQuiz.setStatus(QuizStatus.APPROVED);
        quizRepository.save(javaQuiz);

        Question q1 = new Question("Which of the following is NOT a Java primitive data type?", QuestionType.SINGLE_CHOICE, 2, "String is a class in Java (java.lang.String), whereas int, boolean, and double are primitives.", javaQuiz);
        q1.addOption(new Option("int", false));
        q1.addOption(new Option("boolean", false));
        q1.addOption(new Option("String", true));
        q1.addOption(new Option("double", false));
        questionRepository.save(q1);

        Question q2 = new Question("In Java, String objects are immutable.", QuestionType.TRUE_FALSE, 1, "True. Once a String object is created in memory, its value cannot be modified. Any modification creates a new String instance.", javaQuiz);
        q2.addOption(new Option("True", true));
        q2.addOption(new Option("False", false));
        questionRepository.save(q2);

        Question q3 = new Question("Which of the following interfaces extend the java.util.Collection interface?", QuestionType.MULTIPLE_CHOICE, 3, "List and Set extend Collection. Map is part of the Collections Framework but has its own independent hierarchy.", javaQuiz);
        q3.addOption(new Option("java.util.List", true));
        q3.addOption(new Option("java.util.Set", true));
        q3.addOption(new Option("java.util.Map", false));
        q3.addOption(new Option("java.lang.Thread", false));
        questionRepository.save(q3);

        Question q4 = new Question("Which garbage collector is enabled by default in Java 9 through modern LTS releases?", QuestionType.SINGLE_CHOICE, 2, "G1 (Garbage-First) GC was made the default collector starting with Java 9.", javaQuiz);
        q4.addOption(new Option("Serial Garbage Collector", false));
        q4.addOption(new Option("Parallel Garbage Collector", false));
        q4.addOption(new Option("Garbage-First (G1) Garbage Collector", true));
        q4.addOption(new Option("Z Garbage Collector (ZGC)", false));
        questionRepository.save(q4);

        Question q5 = new Question("A single Java class can implement multiple interfaces.", QuestionType.TRUE_FALSE, 1, "True. Java supports multiple interface implementation using the 'implements' keyword.", javaQuiz);
        q5.addOption(new Option("True", true));
        q5.addOption(new Option("False", false));
        questionRepository.save(q5);

        javaQuiz.getQuestions().addAll(List.of(q1, q2, q3, q4, q5));
        javaQuiz.recalculateTotalMarks();
        quizRepository.save(javaQuiz);

        // 4. Seed Quiz 2: Spring Boot 3 & REST Architecture (APPROVED, STANDARD)
        Quiz springQuiz = new Quiz("Spring Boot 3 & REST Architecture", "Demonstrate your understanding of Spring Boot auto-configuration, dependency injection, and RESTful web services.", 15, 60, false, springCategory);
        springQuiz.setCreator(teacher);
        springQuiz.setScoringMode("STANDARD");
        springQuiz.setStatus(QuizStatus.APPROVED);
        quizRepository.save(springQuiz);

        Question sq1 = new Question("What is the primary purpose of the @SpringBootApplication annotation?", QuestionType.SINGLE_CHOICE, 2, "@SpringBootApplication combines @Configuration, @EnableAutoConfiguration, and @ComponentScan with default attributes.", springQuiz);
        sq1.addOption(new Option("It configures Spring Security with OAuth2 by default", false));
        sq1.addOption(new Option("It aggregates @Configuration, @EnableAutoConfiguration, and @ComponentScan", true));
        sq1.addOption(new Option("It instructs Hibernate to automatically create DB schemas", false));
        sq1.addOption(new Option("It runs the application inside an embedded Docker container", false));
        questionRepository.save(sq1);

        Question sq2 = new Question("Which HTTP status code is standard for successful resource creation via POST?", QuestionType.SINGLE_CHOICE, 2, "HTTP 201 Created indicates that the request has succeeded and led to the creation of a resource.", springQuiz);
        sq2.addOption(new Option("200 OK", false));
        sq2.addOption(new Option("201 Created", true));
        sq2.addOption(new Option("204 No Content", false));
        sq2.addOption(new Option("301 Moved Permanently", false));
        questionRepository.save(sq2);

        Question sq3 = new Question("Spring Boot web applications require an externally installed Apache Tomcat instance to run.", QuestionType.TRUE_FALSE, 1, "False. Spring Boot includes an embedded server (Tomcat by default) packaged inside the executable JAR.", springQuiz);
        sq3.addOption(new Option("True", false));
        sq3.addOption(new Option("False", true));
        questionRepository.save(sq3);

        Question sq4 = new Question("Which annotations are Spring stereotype annotations used to mark beans?", QuestionType.MULTIPLE_CHOICE, 3, "@Component, @Service, and @Repository are stereotype annotations. @Entity is a JPA annotation.", springQuiz);
        sq4.addOption(new Option("@Component", true));
        sq4.addOption(new Option("@Service", true));
        sq4.addOption(new Option("@Repository", true));
        sq4.addOption(new Option("@Entity", false));
        questionRepository.save(sq4);

        springQuiz.getQuestions().addAll(List.of(sq1, sq2, sq3, sq4));
        springQuiz.recalculateTotalMarks();
        quizRepository.save(springQuiz);

        // 5. Seed Quiz 3: Servlets, JDBC & SQL Mastery (APPROVED, NEGATIVE_MARKING)
        Quiz webQuiz = new Quiz("Jakarta Servlets, JDBC & SQL Mastery", "Competitive assessment on HttpServlet lifecycle, PreparedStatement security, and relational database normalization (-1 penalty for wrong answers).", 10, 50, false, webCategory);
        webQuiz.setCreator(admin);
        webQuiz.setScoringMode("NEGATIVE_MARKING");
        webQuiz.setStatus(QuizStatus.APPROVED);
        quizRepository.save(webQuiz);

        Question wq1 = new Question("Which JDBC interface prevents SQL injection by precompiling parameterized SQL queries?", QuestionType.SINGLE_CHOICE, 2, "PreparedStatement precompiles SQL statements and escapes parameter values safely.", webQuiz);
        wq1.addOption(new Option("java.sql.Statement", false));
        wq1.addOption(new Option("java.sql.PreparedStatement", true));
        wq1.addOption(new Option("java.sql.DriverManager", false));
        wq1.addOption(new Option("javax.sql.RowSet", false));
        questionRepository.save(wq1);

        Question wq2 = new Question("Which Jakarta Servlet lifecycle methods are called once vs per request?", QuestionType.SINGLE_CHOICE, 2, "init() and destroy() run once during servlet lifecycle; service()/doGet()/doPost() run per HTTP request.", webQuiz);
        wq2.addOption(new Option("init() runs per request; service() runs once", false));
        wq2.addOption(new Option("init() runs once on initialization; service() handles each request", true));
        wq2.addOption(new Option("doGet() runs once on startup", false));
        wq2.addOption(new Option("destroy() runs after every GET request", false));
        questionRepository.save(wq2);

        Question wq3 = new Question("A FOREIGN KEY constraint enforces referential integrity between child and parent tables.", QuestionType.TRUE_FALSE, 2, "True. Foreign keys ensure child rows reference valid primary/unique keys in the parent table.", webQuiz);
        wq3.addOption(new Option("True", true));
        wq3.addOption(new Option("False", false));
        questionRepository.save(wq3);

        webQuiz.getQuestions().addAll(List.of(wq1, wq2, wq3));
        webQuiz.recalculateTotalMarks();
        quizRepository.save(webQuiz);

        // 6. Seed Quiz 4: Java Concurrency & Multithreading (PENDING_APPROVAL - For Admin approval workflow)
        Quiz concurrencyQuiz = new Quiz("Java Concurrency & Multithreading Mastery", "Advanced thread synchronization, Executors, locks, and atomic variables in Java.", 12, 70, false, javaCategory);
        concurrencyQuiz.setCreator(teacher);
        concurrencyQuiz.setScoringMode("STANDARD");
        concurrencyQuiz.setStatus(QuizStatus.PENDING_APPROVAL);
        quizRepository.save(concurrencyQuiz);

        Question cq1 = new Question("Which package contains the concurrent collections and ExecutorService in Java?", QuestionType.SINGLE_CHOICE, 2, "java.util.concurrent was introduced in Java 5 and holds concurrency utilities.", concurrencyQuiz);
        cq1.addOption(new Option("java.lang.concurrent", false));
        cq1.addOption(new Option("java.util.concurrent", true));
        cq1.addOption(new Option("java.io.threads", false));
        cq1.addOption(new Option("javax.threading", false));
        questionRepository.save(cq1);

        concurrencyQuiz.getQuestions().add(cq1);
        concurrencyQuiz.recalculateTotalMarks();
        quizRepository.save(concurrencyQuiz);

        // 7. Seed Sample Attempts with full AttemptAnswer breakdown for Review & Leaderboard
        QuizAttempt sampleAttempt = new QuizAttempt(student, javaQuiz);
        sampleAttempt.setScore(6);
        sampleAttempt.setTotalMarks(9);
        sampleAttempt.setTotalQuestions(5);
        sampleAttempt.setCorrectAnswers(4);
        sampleAttempt.setTimeTakenSeconds(245L);
        sampleAttempt.setStatus(AttemptStatus.COMPLETED);
        sampleAttempt.setPassed(true);
        sampleAttempt.setStartedAt(LocalDateTime.now().minusHours(2));
        sampleAttempt.setCompletedAt(LocalDateTime.now().minusHours(2).plusMinutes(4));

        sampleAttempt.addAnswer(new AttemptAnswer(sampleAttempt, q1, String.valueOf(q1.getOptions().get(2).getId()), true, 2));
        sampleAttempt.addAnswer(new AttemptAnswer(sampleAttempt, q2, String.valueOf(q2.getOptions().get(0).getId()), true, 1));
        sampleAttempt.addAnswer(new AttemptAnswer(sampleAttempt, q3, String.valueOf(q3.getOptions().get(0).getId()), false, 0));
        sampleAttempt.addAnswer(new AttemptAnswer(sampleAttempt, q4, String.valueOf(q4.getOptions().get(2).getId()), true, 2));
        sampleAttempt.addAnswer(new AttemptAnswer(sampleAttempt, q5, String.valueOf(q5.getOptions().get(0).getId()), true, 1));
        attemptRepository.save(sampleAttempt);

        QuizAttempt sampleAttempt2 = new QuizAttempt(student2, javaQuiz);
        sampleAttempt2.setScore(9);
        sampleAttempt2.setTotalMarks(9);
        sampleAttempt2.setTotalQuestions(5);
        sampleAttempt2.setCorrectAnswers(5);
        sampleAttempt2.setTimeTakenSeconds(180L);
        sampleAttempt2.setStatus(AttemptStatus.COMPLETED);
        sampleAttempt2.setPassed(true);
        sampleAttempt2.setStartedAt(LocalDateTime.now().minusHours(1));
        sampleAttempt2.setCompletedAt(LocalDateTime.now().minusHours(1).plusMinutes(3));

        sampleAttempt2.addAnswer(new AttemptAnswer(sampleAttempt2, q1, String.valueOf(q1.getOptions().get(2).getId()), true, 2));
        sampleAttempt2.addAnswer(new AttemptAnswer(sampleAttempt2, q2, String.valueOf(q2.getOptions().get(0).getId()), true, 1));
        sampleAttempt2.addAnswer(new AttemptAnswer(sampleAttempt2, q3, q3.getOptions().get(0).getId() + "," + q3.getOptions().get(1).getId(), true, 3));
        sampleAttempt2.addAnswer(new AttemptAnswer(sampleAttempt2, q4, String.valueOf(q4.getOptions().get(2).getId()), true, 2));
        sampleAttempt2.addAnswer(new AttemptAnswer(sampleAttempt2, q5, String.valueOf(q5.getOptions().get(0).getId()), true, 1));
        attemptRepository.save(sampleAttempt2);

        // 8. Seed Sample Feedback
        Feedback feedback1 = new Feedback(student, javaQuiz, 5, "Excellent questions covering core JVM and String pool concepts! Really helped me prepare.");
        Feedback feedback2 = new Feedback(student2, javaQuiz, 4, "Challenging multiple choice questions. The explanations provided after submission are very clear.");
        Feedback feedback3 = new Feedback(student, webQuiz, 5, "Great practical test of PreparedStatements, Servlet lifecycle, and negative marking!");
        feedbackRepository.saveAll(List.of(feedback1, feedback2, feedback3));

        System.out.println(">>> Sample data successfully populated: Admin (admin/admin123), Teacher (teacher/teacher123), Student (student/student123)");
    }
}
