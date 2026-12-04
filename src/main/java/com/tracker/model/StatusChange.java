package com.tracker.model;

import java.time.LocalDateTime;

/**
 * An entry in the status history. Statistics are calculated from this history:
 * how many reached an interview, how many rejections, how long each stage took, etc.
 *
 * @param fromStatus null for the very first entry (application created)
 */
public record StatusChange(Long id, long applicationId, Status fromStatus, Status toStatus,
                           LocalDateTime changedAt, String comment) {
}
