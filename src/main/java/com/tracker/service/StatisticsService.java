package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.ApplicationRepository;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Basic statistics. New metrics (average response time, monthly stats, etc.)
 * go here; they are calculated from the status history.
 */
public class StatisticsService {
    private final ApplicationRepository repository;

    public StatisticsService(ApplicationRepository repository) {
        this.repository = repository;
    }

    public Stats calculate() {
        List<Application> apps = repository.findAll();

        Map<Status, Integer> current = new EnumMap<>(Status.class);
        for (Status s : Status.values()) {
            current.put(s, 0);
        }
        for (Application a : apps) {
            current.merge(a.getStatus(), 1, Integer::sum);
        }

        // How many applications were in a status at least once (e.g. reached an interview)
        Map<Status, Set<Long>> reached = new EnumMap<>(Status.class);
        for (StatusChange c : repository.findAllHistory()) {
            reached.computeIfAbsent(c.toStatus(), k -> new HashSet<>()).add(c.applicationId());
        }

        return new Stats(apps.size(), current,
                reached.getOrDefault(Status.INTERVIEW, Set.of()).size(),
                reached.getOrDefault(Status.OFFER, Set.of()).size(),
                reached.getOrDefault(Status.REJECTED, Set.of()).size());
    }

    public record Stats(int total, Map<Status, Integer> byCurrentStatus,
                        int reachedInterview, int offers, int rejections) {

        public double percent(int part) {
            return total == 0 ? 0 : part * 100.0 / total;
        }
    }
}
