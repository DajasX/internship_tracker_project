package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.ApplicationRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Statistics calculated from the status history: conversion funnel,
 * average response time, results by month.
 */
public class StatisticsService {
    /** Statuses that mean the company has answered. */
    private static final Set<Status> RESPONSES =
            EnumSet.of(Status.TEST_TASK, Status.INTERVIEW, Status.OFFER, Status.REJECTED);

    private final ApplicationRepository repository;

    public StatisticsService(ApplicationRepository repository) {
        this.repository = repository;
    }

    public Stats calculate() {
        List<Application> apps = repository.findAll();
        Map<Long, List<StatusChange>> historyByApp = new HashMap<>();
        for (StatusChange c : repository.findAllHistory()) {
            historyByApp.computeIfAbsent(c.applicationId(), k -> new ArrayList<>()).add(c);
        }

        Map<Status, Integer> current = new EnumMap<>(Status.class);
        for (Status s : Status.values()) {
            current.put(s, 0);
        }
        int sent = 0;
        int movedForward = 0;
        int interviews = 0;
        int offers = 0;
        int rejections = 0;
        List<Long> responseDays = new ArrayList<>();
        SortedMap<YearMonth, MonthStats> byMonth = new TreeMap<>();

        for (Application a : apps) {
            current.merge(a.getStatus(), 1, Integer::sum);

            List<StatusChange> history = historyByApp.getOrDefault(a.getId(), List.of());
            Set<Status> reached = EnumSet.noneOf(Status.class);
            for (StatusChange c : history) {
                reached.add(c.toStatus());
            }
            if (!wasSent(a, reached)) {
                continue;
            }
            // Stages can be skipped, so reaching a later stage counts for the earlier ones too
            sent++;
            if (reachedAny(reached, Status.TEST_TASK, Status.INTERVIEW, Status.OFFER)) {
                movedForward++;
            }
            int interview = reachedAny(reached, Status.INTERVIEW, Status.OFFER) ? 1 : 0;
            int offer = reached.contains(Status.OFFER) ? 1 : 0;
            int rejection = reached.contains(Status.REJECTED) ? 1 : 0;
            interviews += interview;
            offers += offer;
            rejections += rejection;

            LocalDate sentDate = sentDate(a, history);
            if (sentDate != null) {
                byMonth.merge(YearMonth.from(sentDate),
                        new MonthStats(1, interview, offer, rejection), MonthStats::plus);
            }
            Long days = daysToResponse(sentDate, history);
            if (days != null) {
                responseDays.add(days);
            }
        }

        return new Stats(apps.size(), current, sent, movedForward, interviews, offers, rejections,
                responseDays.size(), average(responseDays), byMonth);
    }

    /**
     * Every application starts as Applied, even if it is moved to Wishlist right away,
     * so Applied in the history of a Wishlist application doesn't mean it was sent.
     */
    private static boolean wasSent(Application a, Set<Status> reached) {
        return !Collections.disjoint(reached, RESPONSES)
                || (reached.contains(Status.APPLIED) && a.getStatus() != Status.WISHLIST);
    }

    private static boolean reachedAny(Set<Status> reached, Status... stages) {
        return !Collections.disjoint(reached, List.of(stages));
    }

    /**
     * The date the application was sent. If it waited in the wishlist and the date was set
     * before that, the application was really sent when it left the wishlist.
     */
    private static LocalDate sentDate(Application a, List<StatusChange> history) {
        LocalDate sentDate = a.getAppliedDate();
        LocalDate wishlisted = null;
        for (StatusChange c : history) {
            LocalDate date = c.changedAt().toLocalDate();
            if (c.toStatus() == Status.WISHLIST) {
                wishlisted = date;
            } else if (c.fromStatus() == Status.WISHLIST && wishlisted != null
                    && (sentDate == null || !sentDate.isAfter(wishlisted))) {
                sentDate = date;
            }
            if (RESPONSES.contains(c.toStatus())) {
                break; // a response means it had already been sent
            }
        }
        return sentDate;
    }

    /**
     * Days from the sent date to the first response, or {@code null} if there is
     * no response yet or the dates don't make sense (response before the application).
     */
    private static Long daysToResponse(LocalDate sentDate, List<StatusChange> history) {
        for (StatusChange c : history) {
            if (RESPONSES.contains(c.toStatus())) {
                LocalDate date = c.changedAt().toLocalDate();
                return sentDate == null || date.isBefore(sentDate) ? null : ChronoUnit.DAYS.between(sentDate, date);
            }
        }
        return null;
    }

    private static OptionalDouble average(Collection<Long> values) {
        return values.stream().mapToLong(Long::longValue).average();
    }

    /**
     * @param sent                applications that were really sent (not just in the wishlist)
     * @param movedForward        got a test task, an interview or an offer
     * @param reachedInterview    got an interview or an offer
     * @param responses           applications with a known response time
     * @param averageResponseDays empty if there are no responses yet
     * @param byMonth             results by the month applications were sent, oldest first;
     *                            months without applications are skipped
     */
    public record Stats(int total, Map<Status, Integer> byCurrentStatus,
                        int sent, int movedForward, int reachedInterview, int offers, int rejections,
                        int responses, OptionalDouble averageResponseDays,
                        SortedMap<YearMonth, MonthStats> byMonth) {

        /** Percentage of sent applications. */
        public double percent(int part) {
            return percent(part, sent);
        }

        public static double percent(int part, int whole) {
            return whole == 0 ? 0 : part * 100.0 / whole;
        }
    }

    /** Applications sent in one month and what they led to, even if the result came later. */
    public record MonthStats(int sent, int interviews, int offers, int rejections) {

        private MonthStats plus(MonthStats other) {
            return new MonthStats(sent + other.sent, interviews + other.interviews,
                    offers + other.offers, rejections + other.rejections);
        }
    }
}
