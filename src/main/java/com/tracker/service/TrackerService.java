package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.ApplicationRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

/** Business logic: adding applications and changing statuses with history tracking. */
public class TrackerService {
    private final ApplicationRepository repository;

    public TrackerService(ApplicationRepository repository) {
        this.repository = repository;
    }

    /** @param appliedDate date the application was sent; {@code null} means today */
    public Application add(String company, String position, String url, String notes, LocalDate appliedDate) {
        Application a = new Application(requireText(company, "Company name"),
                requireText(position, "Position"), blankToNull(url));
        a.setNotes(blankToNull(notes));
        a.setAppliedDate(appliedDate == null ? LocalDate.now() : checkDate(appliedDate));
        LocalDateTime now = LocalDateTime.now();
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        repository.save(a);
        repository.addStatusChange(new StatusChange(null, a.getId(), null, a.getStatus(), now, "Created"));
        return a;
    }

    public Application changeStatus(long id, Status newStatus, String comment) {
        Application a = get(id);
        Status old = a.getStatus();
        if (old == newStatus) {
            return a;
        }
        LocalDateTime now = LocalDateTime.now();
        a.setStatus(newStatus);
        a.setUpdatedAt(now);
        repository.update(a);
        repository.addStatusChange(new StatusChange(null, id, old, newStatus, now, blankToNull(comment)));
        return a;
    }

    /**
     * Updates only the fields that are passed: {@code null} keeps the current value,
     * an empty string clears an optional field (link, note).
     * Status is changed only via {@link #changeStatus}.
     */
    public Application updateDetails(long id, String company, String position, String url, String notes,
                                     LocalDate appliedDate) {
        Application a = get(id);
        if (company != null) {
            a.setCompany(requireText(company, "Company name"));
        }
        if (position != null) {
            a.setPosition(requireText(position, "Position"));
        }
        if (url != null) {
            a.setUrl(blankToNull(url));
        }
        if (notes != null) {
            a.setNotes(blankToNull(notes));
        }
        if (appliedDate != null) {
            a.setAppliedDate(checkDate(appliedDate));
        }
        a.setUpdatedAt(LocalDateTime.now());
        repository.update(a);
        return a;
    }

    public Application get(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Application with id=" + id + " not found"));
    }

    public List<Application> all() {
        return repository.findAll();
    }

    public List<Application> byStatus(Status status) {
        return repository.findByStatus(status);
    }

    /** Case-insensitive search by part of the company name. */
    public List<Application> searchByCompany(String query) {
        return repository.findByCompany(requireText(query, "Search text"));
    }

    public List<StatusChange> history(long id) {
        return repository.findHistory(id);
    }

    public boolean delete(long id) {
        return repository.delete(id);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private static LocalDate checkDate(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Application date can't be in the future");
        }
        return date;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
