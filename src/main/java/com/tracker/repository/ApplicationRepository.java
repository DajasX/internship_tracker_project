package com.tracker.repository;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;

import java.util.List;
import java.util.Optional;

/**
 * Storage for applications. The interface separates logic from the storage method:
 * SQLite can later be replaced with PostgreSQL or a JSON file.
 */
public interface ApplicationRepository {
    Application save(Application application);

    void update(Application application);

    Optional<Application> findById(long id);

    List<Application> findAll();

    List<Application> findByStatus(Status status);

    /** Applications whose company name contains {@code query}, case-insensitive. */
    List<Application> findByCompany(String query);

    boolean delete(long id);

    void addStatusChange(StatusChange change);

    List<StatusChange> findHistory(long applicationId);

    List<StatusChange> findAllHistory();
}
