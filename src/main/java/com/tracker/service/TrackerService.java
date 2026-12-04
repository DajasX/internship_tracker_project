package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.repository.ApplicationRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

/** Business logic: adding applications and changing statuses with history tracking. */
public class TrackerService {
    private final ApplicationRepository repository;

    public TrackerService(ApplicationRepository repository) {
        this.repository = repository;
    }

    public Application add(String company, String position, String url, String notes) {
        if (company == null || company.isBlank()) {
            throw new IllegalArgumentException("Company name is required");
        }
        if (position == null || position.isBlank()) {
            throw new IllegalArgumentException("Position is required");
        }
        Application a = new Application(company.trim(), position.trim(), blankToNull(url));
        a.setNotes(blankToNull(notes));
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

    public List<StatusChange> history(long id) {
        return repository.findHistory(id);
    }

    public boolean delete(long id) {
        return repository.delete(id);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
