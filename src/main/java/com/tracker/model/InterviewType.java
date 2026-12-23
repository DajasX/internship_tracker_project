package com.tracker.model;

/** Kinds of interviews. */
public enum InterviewType {
    HR("HR"),
    TECHNICAL("Technical"),
    FINAL("Final"),
    OTHER("Other");

    private final String title;

    InterviewType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
