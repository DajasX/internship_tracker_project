package com.tracker.web;

import com.tracker.model.Application;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * What the user typed in the application form. The date stays text here, so that
 * a wrong one can be shown back to the user together with an error message.
 */
public record ApplicationForm(String company, String position, String url, String notes, String requirements,
                              String appliedDate) {

    static ApplicationForm empty() {
        return new ApplicationForm("", "", "", "", "", LocalDate.now().toString());
    }

    static ApplicationForm of(Application a) {
        return new ApplicationForm(a.getCompany(), a.getPosition(), a.getUrl(), a.getNotes(), a.getRequirements(),
                a.getAppliedDate() == null ? "" : a.getAppliedDate().toString());
    }

    /** Browsers send dates as yyyy-mm-dd. Returns {@code null} if the field is empty. */
    LocalDate date() {
        if (appliedDate == null || appliedDate.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(appliedDate);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid application date");
        }
    }
}
