package com.tracker.service;

import com.tracker.model.Status;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatisticsServiceTest {
    private Connection connection;
    private TrackerService tracker;
    private StatisticsService statistics;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        SqliteApplicationRepository repository = new SqliteApplicationRepository(connection);
        tracker = new TrackerService(repository);
        statistics = new StatisticsService(repository);
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    @Test
    void emptyDatabaseGivesZeros() {
        StatisticsService.Stats s = statistics.calculate();

        assertEquals(0, s.total());
        assertEquals(0, s.reachedInterview());
        assertEquals(0.0, s.percent(s.offers()), "no division by zero when there are no applications");
    }

    @Test
    void countsCurrentStatuses() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.add("Yandex", "Java", null, null, null);
        tracker.changeStatus(id, Status.REJECTED, null);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(2, s.total());
        assertEquals(1, s.byCurrentStatus().get(Status.APPLIED));
        assertEquals(1, s.byCurrentStatus().get(Status.REJECTED));
        assertEquals(0, s.byCurrentStatus().get(Status.OFFER));
    }

    @Test
    void interviewCountsEvenIfRejectedLater() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.add("Yandex", "Java", null, null, null);
        tracker.changeStatus(id, Status.INTERVIEW, null);
        tracker.changeStatus(id, Status.REJECTED, null);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(1, s.reachedInterview());
        assertEquals(1, s.rejections());
        assertEquals(50.0, s.percent(s.reachedInterview()));
    }

    @Test
    void returningToInterviewTwiceCountsOnce() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.changeStatus(id, Status.INTERVIEW, "Round 1");
        tracker.changeStatus(id, Status.TEST_TASK, null);
        tracker.changeStatus(id, Status.INTERVIEW, "Round 2");

        assertEquals(1, statistics.calculate().reachedInterview());
    }
}
