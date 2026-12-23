package com.tracker.web;

import com.tracker.repository.ApplicationRepository;
import com.tracker.repository.Database;
import com.tracker.repository.InterviewRepository;
import com.tracker.repository.SkillRepository;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.repository.SqliteInterviewRepository;
import com.tracker.repository.SqliteSkillRepository;
import com.tracker.service.CsvExporter;
import com.tracker.service.InterviewService;
import com.tracker.service.SkillService;
import com.tracker.service.StatisticsService;
import com.tracker.service.TrackerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Web interface. Creates the same objects as the console version in Main,
 * but Spring stores them and passes them to constructors.
 */
@SpringBootApplication
public class WebApplication {

    public static void start(String dbPath) {
        SpringApplication.run(WebApplication.class, "--tracker.db=" + dbPath);
    }

    /** Spring closes the connection when the application stops. */
    @Bean
    Connection connection(@Value("${tracker.db}") String dbPath) throws SQLException {
        return new Database(dbPath).connect();
    }

    @Bean
    ApplicationRepository applicationRepository(Connection connection) throws SQLException {
        return new SqliteApplicationRepository(connection);
    }

    @Bean
    TrackerService trackerService(ApplicationRepository repository) {
        return new TrackerService(repository);
    }

    @Bean
    StatisticsService statisticsService(ApplicationRepository repository) {
        return new StatisticsService(repository);
    }

    @Bean
    InterviewRepository interviewRepository(Connection connection) throws SQLException {
        return new SqliteInterviewRepository(connection);
    }

    @Bean
    InterviewService interviewService(InterviewRepository repository, TrackerService tracker) {
        return new InterviewService(repository, tracker);
    }

    @Bean
    SkillRepository skillRepository(Connection connection) throws SQLException {
        return new SqliteSkillRepository(connection);
    }

    @Bean
    SkillService skillService(SkillRepository skills, ApplicationRepository applications, TrackerService tracker) {
        return new SkillService(skills, applications, tracker);
    }

    @Bean
    CsvExporter csvExporter() {
        return CsvExporter.forLocale(Locale.getDefault(Locale.Category.FORMAT));
    }
}
