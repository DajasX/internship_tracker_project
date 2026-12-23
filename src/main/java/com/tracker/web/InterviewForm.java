package com.tracker.web;

import com.tracker.model.InterviewType;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/** What the user typed in the interview form. */
public record InterviewForm(String scheduledAt, InterviewType type, String link, String notes) {

    static InterviewForm empty() {
        return new InterviewForm("", InterviewType.HR, "", "");
    }

    /** Browsers send date and time as yyyy-mm-ddThh:mm. Returns {@code null} if the field is empty. */
    LocalDateTime dateTime() {
        if (scheduledAt == null || scheduledAt.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(scheduledAt);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date and time");
        }
    }
}
