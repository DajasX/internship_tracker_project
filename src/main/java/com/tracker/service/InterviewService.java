package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Interview;
import com.tracker.model.InterviewType;
import com.tracker.repository.InterviewRepository;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Business logic for interviews and upcoming events. */
public class InterviewService {
    private final InterviewRepository repository;
    private final TrackerService tracker;

    public InterviewService(InterviewRepository repository, TrackerService tracker) {
        this.repository = repository;
        this.tracker = tracker;
    }

    /** Past dates are allowed, so interviews that already took place can be recorded too. */
    public Interview add(long applicationId, LocalDateTime scheduledAt, InterviewType type,
                         String link, String notes) {
        tracker.get(applicationId); // fails if there is no such application
        if (scheduledAt == null) {
            throw new IllegalArgumentException("Date and time are required");
        }
        return repository.save(new Interview(null, applicationId, scheduledAt, type,
                blankToNull(link), blankToNull(notes)));
    }

    public List<Interview> forApplication(long applicationId) {
        return repository.findByApplication(applicationId);
    }

    /**
     * Interviews from {@code now} on, earliest first. Applications with a final status
     * (offer, rejected, withdrawn) are skipped: the process there is over.
     */
    public List<UpcomingInterview> upcoming(LocalDateTime now) {
        List<UpcomingInterview> result = new ArrayList<>();
        for (Interview i : repository.findFrom(now.truncatedTo(ChronoUnit.MINUTES))) {
            Application a = tracker.get(i.applicationId());
            if (!a.getStatus().isFinal()) {
                result.add(new UpcomingInterview(i, a));
            }
        }
        return result;
    }

    public boolean delete(long id) {
        return repository.delete(id);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public record UpcomingInterview(Interview interview, Application application) {
    }
}
