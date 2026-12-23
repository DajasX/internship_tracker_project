package com.tracker.model;

import java.time.LocalDateTime;

/**
 * An interview for an application. One application can have several.
 *
 * @param id   null until the interview is saved
 * @param link link to the call, may be null
 */
public record Interview(Long id, long applicationId, LocalDateTime scheduledAt, InterviewType type,
                        String link, String notes) {
}
