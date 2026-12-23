package com.tracker.repository;

import com.tracker.model.Interview;

import java.time.LocalDateTime;
import java.util.List;

/** Storage for interviews. */
public interface InterviewRepository {
    /** Saves a new interview and returns it with the assigned id. */
    Interview save(Interview interview);

    /** All interviews of an application, earliest first. */
    List<Interview> findByApplication(long applicationId);

    /** Interviews scheduled at {@code from} or later, earliest first. */
    List<Interview> findFrom(LocalDateTime from);

    boolean delete(long id);
}
