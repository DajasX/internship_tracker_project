package com.tracker.web;

import com.tracker.repository.ApplicationRepository;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.service.TrackerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.sql.Connection;
import java.sql.SQLException;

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
}
