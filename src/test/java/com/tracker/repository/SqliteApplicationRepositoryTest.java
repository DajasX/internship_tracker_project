package com.tracker.repository;

import com.tracker.model.Application;
import com.tracker.model.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that applications are written to SQLite and read back without losing data. */
class SqliteApplicationRepositoryTest {
    private Connection connection;
    private SqliteApplicationRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        repository = new SqliteApplicationRepository(connection);
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    private Application newApplication(String company) {
        Application a = new Application(company, "SWE Intern", "https://example.com/job");
        a.setNotes("Referral");
        a.setAppliedDate(LocalDate.of(2026, 11, 25));
        LocalDateTime now = LocalDateTime.of(2026, 11, 25, 10, 30);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        return a;
    }

    @Test
    void saveAssignsIncreasingIds() {
        Application first = repository.save(newApplication("Google"));
        Application second = repository.save(newApplication("Yandex"));

        assertNotNull(first.getId());
        assertTrue(second.getId() > first.getId());
    }

    @Test
    void savedApplicationIsReadBackWithAllFields() {
        Application saved = repository.save(newApplication("Google"));

        Application read = repository.findById(saved.getId()).orElseThrow();

        assertEquals("Google", read.getCompany());
        assertEquals("SWE Intern", read.getPosition());
        assertEquals("https://example.com/job", read.getUrl());
        assertEquals(Status.APPLIED, read.getStatus());
        assertEquals(LocalDate.of(2026, 11, 25), read.getAppliedDate());
        assertEquals("Referral", read.getNotes());
        assertEquals(LocalDateTime.of(2026, 11, 25, 10, 30), read.getCreatedAt());
    }

    @Test
    void updateOverwritesFields() {
        Application a = repository.save(newApplication("Google"));
        a.setCompany("Alphabet");
        a.setStatus(Status.INTERVIEW);
        a.setUrl(null);

        repository.update(a);

        Application read = repository.findById(a.getId()).orElseThrow();
        assertEquals("Alphabet", read.getCompany());
        assertEquals(Status.INTERVIEW, read.getStatus());
        assertNull(read.getUrl());
    }

    @Test
    void findByIdOfUnknownIdIsEmpty() {
        Optional<Application> result = repository.findById(42);

        assertTrue(result.isEmpty());
    }

    @Test
    void findAllReturnsApplicationsOrderedById() {
        repository.save(newApplication("Google"));
        repository.save(newApplication("Yandex"));

        assertEquals(2, repository.findAll().size());
        assertEquals("Google", repository.findAll().get(0).getCompany());
    }

    @Test
    void deleteOfUnknownIdReturnsFalse() {
        assertFalse(repository.delete(42));
    }

    @Test
    void textWithQuotesIsStoredAsIs() {
        // Values go through "?" parameters, so quotes can't break the SQL query
        Application saved = repository.save(newApplication("O'Reilly'; DROP TABLE applications; --"));

        assertEquals("O'Reilly'; DROP TABLE applications; --",
                repository.findById(saved.getId()).orElseThrow().getCompany());
        assertEquals(1, repository.findAll().size());
    }
}
