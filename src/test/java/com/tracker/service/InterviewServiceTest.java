package com.tracker.service;

import com.tracker.model.Interview;
import com.tracker.model.InterviewType;
import com.tracker.model.Status;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.repository.SqliteInterviewRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0, 30);

    private Connection connection;
    private TrackerService tracker;
    private InterviewService interviews;
    private long appId;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        tracker = new TrackerService(new SqliteApplicationRepository(connection));
        interviews = new InterviewService(new SqliteInterviewRepository(connection), tracker);
        appId = tracker.add("Google", "SWE", null, null, null).getId();
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    private Interview add(LocalDateTime at) {
        return interviews.add(appId, at, InterviewType.TECHNICAL, null, null);
    }

    private List<Long> upcomingIds() {
        return interviews.upcoming(NOW).stream().map(u -> u.interview().id()).toList();
    }

    @Test
    void savesAllFields() {
        LocalDateTime at = LocalDateTime.of(2026, 12, 25, 14, 30);
        Interview saved = interviews.add(appId, at, InterviewType.HR, " https://example.com/call ", "Ask about team");

        assertEquals(List.of(saved), interviews.forApplication(appId));
        assertEquals(new Interview(saved.id(), appId, at, InterviewType.HR,
                "https://example.com/call", "Ask about team"), saved);
    }

    @Test
    void blankOptionalFieldsBecomeNull() {
        Interview i = interviews.add(appId, NOW, InterviewType.OTHER, "", " ");

        assertNull(i.link());
        assertNull(i.notes());
    }

    @Test
    void rejectsMissingApplicationAndDate() {
        assertThrows(NoSuchElementException.class,
                () -> interviews.add(999, NOW, InterviewType.HR, null, null));
        assertThrows(IllegalArgumentException.class, () -> add(null));
    }

    @Test
    void upcomingIsSortedAndSkipsPast() {
        Interview later = add(NOW.plusMonths(1));
        Interview soon = add(NOW.plusHours(1));
        add(NOW.minusDays(1));

        assertEquals(List.of(soon.id(), later.id()), upcomingIds());
        assertEquals("Google", interviews.upcoming(NOW).get(0).application().getCompany());
    }

    @Test
    void interviewStartingThisMinuteIsUpcoming() {
        Interview now = add(LocalDateTime.of(2026, 12, 23, 12, 0));
        add(LocalDateTime.of(2026, 12, 23, 11, 59));

        assertEquals(List.of(now.id()), upcomingIds());
    }

    @Test
    void closedApplicationsAreNotUpcoming() {
        add(NOW.plusDays(1));
        tracker.changeStatus(appId, Status.REJECTED, null);

        assertTrue(interviews.upcoming(NOW).isEmpty());
        assertEquals(1, interviews.forApplication(appId).size(), "still visible in the application history");
    }

    @Test
    void deletesInterview() {
        Interview i = add(NOW.plusDays(1));

        assertTrue(interviews.delete(i.id()));
        assertFalse(interviews.delete(i.id()));
        assertTrue(upcomingIds().isEmpty());
    }

    @Test
    void deletingApplicationDeletesItsInterviews() {
        add(NOW.plusDays(1));
        tracker.delete(appId);

        assertTrue(interviews.forApplication(appId).isEmpty());
        assertTrue(interviews.upcoming(NOW).isEmpty());
    }
}
