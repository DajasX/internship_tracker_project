package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests run against a real SQLite database kept in memory (":memory:"):
 * every test gets a fresh, empty database, so tests don't affect each other.
 */
class TrackerServiceTest {
    private Connection connection;
    private TrackerService tracker;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        tracker = new TrackerService(new SqliteApplicationRepository(connection));
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    // ---------- add ----------

    @Test
    void addSetsDefaultsAndRecordsCreation() {
        Application a = tracker.add("Google", "SWE Intern", "", "  ", null);

        assertNotNull(a.getId());
        assertEquals(Status.APPLIED, a.getStatus());
        assertEquals(LocalDate.now(), a.getAppliedDate());
        assertNull(a.getUrl(), "blank link should be stored as null");
        assertNull(a.getNotes(), "blank note should be stored as null");

        List<StatusChange> history = tracker.history(a.getId());
        assertEquals(1, history.size());
        assertNull(history.get(0).fromStatus());
        assertEquals(Status.APPLIED, history.get(0).toStatus());
    }

    @Test
    void addTrimsText() {
        Application a = tracker.add("  Google  ", " SWE ", null, null, null);

        assertEquals("Google", a.getCompany());
        assertEquals("SWE", a.getPosition());
    }

    @Test
    void addKeepsGivenDate() {
        LocalDate date = LocalDate.of(2026, 11, 25);

        Application a = tracker.add("Google", "SWE", null, null, date);

        assertEquals(date, tracker.get(a.getId()).getAppliedDate());
    }

    @Test
    void addRejectsMissingCompanyOrPosition() {
        assertThrows(IllegalArgumentException.class, () -> tracker.add("  ", "SWE", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> tracker.add("Google", null, null, null, null));
    }

    @Test
    void addRejectsFutureDate() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        assertThrows(IllegalArgumentException.class,
                () -> tracker.add("Google", "SWE", null, null, tomorrow));
    }

    // ---------- changeStatus ----------

    @Test
    void changeStatusUpdatesApplicationAndHistory() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        tracker.changeStatus(id, Status.INTERVIEW, "Call on Monday");

        assertEquals(Status.INTERVIEW, tracker.get(id).getStatus());
        List<StatusChange> history = tracker.history(id);
        assertEquals(2, history.size());
        StatusChange last = history.get(1);
        assertEquals(Status.APPLIED, last.fromStatus());
        assertEquals(Status.INTERVIEW, last.toStatus());
        assertEquals("Call on Monday", last.comment());
    }

    @Test
    void changeToSameStatusAddsNoHistory() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        tracker.changeStatus(id, Status.APPLIED, null);

        assertEquals(1, tracker.history(id).size());
    }

    // ---------- updateDetails ----------

    @Test
    void updateDetailsChangesOnlyGivenFields() {
        long id = tracker.add("Google", "SWE", "https://example.com", "Referral", null).getId();

        // null = keep the current value
        tracker.updateDetails(id, "Alphabet", null, null, null, null);

        Application a = tracker.get(id);
        assertEquals("Alphabet", a.getCompany());
        assertEquals("SWE", a.getPosition());
        assertEquals("https://example.com", a.getUrl());
        assertEquals("Referral", a.getNotes());
    }

    @Test
    void updateDetailsClearsOptionalFieldsWithEmptyString() {
        long id = tracker.add("Google", "SWE", "https://example.com", "Referral", null).getId();

        tracker.updateDetails(id, null, null, "", "", null);

        Application a = tracker.get(id);
        assertNull(a.getUrl());
        assertNull(a.getNotes());
    }

    @Test
    void updateDetailsDoesNotAllowClearingCompany() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        assertThrows(IllegalArgumentException.class,
                () -> tracker.updateDetails(id, "", null, null, null, null));
    }

    // ---------- get / delete ----------

    @Test
    void getUnknownIdThrows() {
        assertThrows(NoSuchElementException.class, () -> tracker.get(999));
    }

    @Test
    void deleteRemovesApplicationAndItsHistory() {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.changeStatus(id, Status.REJECTED, null);

        assertTrue(tracker.delete(id));

        assertTrue(tracker.all().isEmpty());
        assertTrue(tracker.history(id).isEmpty(), "history should be deleted together with the application");
    }

    // ---------- searchByCompany ----------

    @Test
    void searchIgnoresCaseAndMatchesPartOfName() {
        tracker.add("Google LLC", "SWE", null, null, null);
        tracker.add("Yandex", "Java", null, null, null);
        tracker.add("Googleplex", "QA", null, null, null);

        List<Application> found = tracker.searchByCompany("GOO");

        assertEquals(List.of("Google LLC", "Googleplex"),
                found.stream().map(Application::getCompany).toList());
    }

    @Test
    void searchIgnoresCaseOfNonAsciiLetters() {
        // SQLite's LIKE would fail here: it ignores case only for ASCII letters
        tracker.add("ZÜRICH Insurance", "Data", null, null, null);

        assertEquals(1, tracker.searchByCompany("zürich").size());
    }

    @Test
    void searchWithNoMatchReturnsEmptyList() {
        tracker.add("Google", "SWE", null, null, null);

        assertTrue(tracker.searchByCompany("zzz").isEmpty());
    }

    @Test
    void searchRejectsBlankText() {
        assertThrows(IllegalArgumentException.class, () -> tracker.searchByCompany("  "));
    }

    // ---------- byStatus ----------

    @Test
    void byStatusReturnsOnlyMatchingApplications() {
        long first = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.add("Yandex", "Java", null, null, null);
        tracker.changeStatus(first, Status.OFFER, null);

        List<Application> offers = tracker.byStatus(Status.OFFER);

        assertEquals(1, offers.size());
        assertSame(Status.OFFER, offers.get(0).getStatus());
    }
}
