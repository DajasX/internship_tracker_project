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
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatisticsServiceTest {
    private static final LocalDate SENT = LocalDate.of(2026, 9, 1);

    private Connection connection;
    private SqliteApplicationRepository repository;
    private TrackerService tracker;
    private StatisticsService statistics;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        repository = new SqliteApplicationRepository(connection);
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

    @Test
    void funnelCountsEveryStage() {
        application(Status.APPLIED);
        application(Status.APPLIED, Status.REJECTED);
        application(Status.APPLIED, Status.TEST_TASK);
        application(Status.APPLIED, Status.TEST_TASK, Status.INTERVIEW, Status.OFFER);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(4, s.sent());
        assertEquals(2, s.movedForward());
        assertEquals(1, s.reachedInterview());
        assertEquals(1, s.offers());
        assertEquals(1, s.rejections());
    }

    @Test
    void skippedStagesStillCountInFunnel() {
        application(Status.APPLIED, Status.OFFER);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(1, s.movedForward());
        assertEquals(1, s.reachedInterview());
        assertEquals(1, s.offers());
    }

    @Test
    void wishlistIsNotSent() {
        application(Status.APPLIED, Status.WISHLIST);
        application(Status.APPLIED, Status.INTERVIEW);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(2, s.total());
        assertEquals(1, s.sent());
        assertEquals(100.0, s.percent(s.reachedInterview()));
    }

    @Test
    void averageResponseTimeUsesFirstResponse() {
        // First response after 1 day here and after 10 days below
        application(Status.APPLIED, Status.TEST_TASK, Status.INTERVIEW, Status.OFFER);
        Application slow = application(Status.APPLIED);
        change(slow, Status.APPLIED, Status.REJECTED, SENT.plusDays(10));

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(2, s.responses());
        assertEquals(5.5, s.averageResponseDays().getAsDouble());
    }

    @Test
    void noResponseTimeWithoutResponses() {
        application(Status.APPLIED);
        application(Status.APPLIED, Status.WITHDRAWN);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(0, s.responses());
        assertTrue(s.averageResponseDays().isEmpty());
    }

    @Test
    void timeInWishlistIsNotResponseTime() {
        Application a = application(Status.APPLIED, Status.WISHLIST);
        change(a, Status.WISHLIST, Status.APPLIED, SENT.plusDays(30));
        change(a, Status.APPLIED, Status.INTERVIEW, SENT.plusDays(34));

        assertEquals(4.0, statistics.calculate().averageResponseDays().getAsDouble());
    }

    @Test
    void dateEditedAfterWishlistIsKept() {
        Application a = application(Status.APPLIED, Status.WISHLIST);
        change(a, Status.WISHLIST, Status.APPLIED, SENT.plusDays(30));
        change(a, Status.APPLIED, Status.INTERVIEW, SENT.plusDays(34));
        a.setAppliedDate(SENT.plusDays(28));
        repository.update(a);

        assertEquals(6.0, statistics.calculate().averageResponseDays().getAsDouble());
    }

    @Test
    void responseBeforeApplicationDateIsIgnored() {
        Application a = application(Status.APPLIED, Status.REJECTED);
        a.setAppliedDate(SENT.plusDays(5));
        repository.update(a);

        StatisticsService.Stats s = statistics.calculate();

        assertEquals(0, s.responses());
        assertEquals(1, s.rejections());
    }

    @Test
    void groupsResultsByMonthSent() {
        application(Status.APPLIED, Status.INTERVIEW, Status.OFFER);
        application(Status.APPLIED, Status.INTERVIEW, Status.REJECTED);
        Application november = application(Status.APPLIED);
        november.setAppliedDate(LocalDate.of(2026, 11, 30));
        repository.update(november);
        Application lastYear = application(Status.APPLIED);
        lastYear.setAppliedDate(LocalDate.of(2025, 11, 1));
        repository.update(lastYear);

        var byMonth = statistics.calculate().byMonth();

        assertEquals(List.of(YearMonth.of(2025, 11), YearMonth.of(2026, 9), YearMonth.of(2026, 11)),
                List.copyOf(byMonth.keySet()), "oldest first, same month of different years is separate");
        assertEquals(new StatisticsService.MonthStats(2, 2, 1, 1), byMonth.get(YearMonth.of(2026, 9)));
        assertEquals(new StatisticsService.MonthStats(1, 0, 0, 0), byMonth.get(YearMonth.of(2026, 11)));
    }

    @Test
    void resultCountsInMonthSentNotMonthReceived() {
        Application a = application(Status.APPLIED);
        change(a, Status.APPLIED, Status.REJECTED, SENT.plusMonths(2));

        var byMonth = statistics.calculate().byMonth();

        assertEquals(1, byMonth.size());
        assertEquals(1, byMonth.get(YearMonth.from(SENT)).rejections());
    }

    @Test
    void wishlistCountsInMonthItWasSent() {
        application(Status.APPLIED, Status.WISHLIST);
        Application sentLater = application(Status.APPLIED, Status.WISHLIST);
        change(sentLater, Status.WISHLIST, Status.APPLIED, SENT.plusMonths(1));

        var byMonth = statistics.calculate().byMonth();

        assertEquals(1, byMonth.size());
        assertEquals(1, byMonth.get(YearMonth.of(2026, 10)).sent());
    }

    /** Saves an application sent on {@link #SENT} that gets a new status every day. */
    private Application application(Status... statuses) {
        Application a = new Application("Company", "Intern", null);
        a.setAppliedDate(SENT);
        a.setCreatedAt(SENT.atTime(10, 0));
        a.setUpdatedAt(SENT.atTime(10, 0));
        repository.save(a);
        Status previous = null;
        for (int i = 0; i < statuses.length; i++) {
            change(a, previous, statuses[i], SENT.plusDays(i));
            previous = statuses[i];
        }
        return a;
    }

    private void change(Application a, Status from, Status to, LocalDate date) {
        a.setStatus(to);
        repository.update(a);
        repository.addStatusChange(new StatusChange(null, a.getId(), from, to, date.atTime(10, 0), null));
    }
}
