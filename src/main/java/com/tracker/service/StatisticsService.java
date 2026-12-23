package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.ApplicationRepository;

import java.time.LocalDate;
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

/**
 * Statistics calculated from the status history: conversion funnel,
 * average response time. New metrics (monthly stats, etc.) go here.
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
            if (reachedAny(reached, Status.INTERVIEW, Status.OFFER)) {
                interviews++;
            }
            if (reached.contains(Status.OFFER)) {
                offers++;
            }
            if (reached.contains(Status.REJECTED)) {
                rejections++;
            }
            Long days = daysToResponse(a, history);
            if (days != null) {
                responseDays.add(days);
            }
        }

        return new Stats(apps.size(), current, sent, movedForward, interviews, offers, rejections,
                responseDays.size(), average(responseDays));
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
     * Days from the application date to the first response, or {@code null} if there is
     * no response yet or the dates don't make sense (response before the application).
     */
    private static Long daysToResponse(Application a, List<StatusChange> history) {
        LocalDate sentDate = a.getAppliedDate();
        LocalDate wishlisted = null;
        for (StatusChange c : history) {
            LocalDate date = c.changedAt().toLocalDate();
            if (c.toStatus() == Status.WISHLIST) {
                wishlisted = date;
            } else if (c.fromStatus() == Status.WISHLIST && wishlisted != null
                    && (sentDate == null || !sentDate.isAfter(wishlisted))) {
                // The date was set before the wishlist, so the application was really sent now
                sentDate = date;
            }
            if (RESPONSES.contains(c.toStatus())) {
                if (sentDate == null || date.isBefore(sentDate)) {
                    return null;
                }
                return ChronoUnit.DAYS.between(sentDate, date);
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
     */
    public record Stats(int total, Map<Status, Integer> byCurrentStatus,
                        int sent, int movedForward, int reachedInterview, int offers, int rejections,
                        int responses, OptionalDouble averageResponseDays) {

        /** Percentage of sent applications. */
        public double percent(int part) {
            return percent(part, sent);
        }

        public static double percent(int part, int whole) {
            return whole == 0 ? 0 : part * 100.0 / whole;
        }
    }
}
