package com.tracker.model;

/**
 * Stages of an internship application.
 * The order only matters for display; any status can change to any other.
 */
public enum Status {
    WISHLIST("Wishlist", false),
    APPLIED("Applied", false),
    TEST_TASK("Test task", false),
    INTERVIEW("Interview", false),
    OFFER("Offer", true),
    REJECTED("Rejected", true),
    WITHDRAWN("Withdrawn", true);

    private final String title;
    private final boolean finalStage;

    Status(String title, boolean finalStage) {
        this.title = title;
        this.finalStage = finalStage;
    }

    public String title() {
        return title;
    }

    /** Final status: the process for this position is over. */
    public boolean isFinal() {
        return finalStage;
    }
}
