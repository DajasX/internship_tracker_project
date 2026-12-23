package com.tracker.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** An application to a single internship. */
public class Application {
    private Long id;
    private String company;
    private String position;
    private String url;
    private Status status;
    private LocalDate appliedDate;
    private String notes;
    private String requirements;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Application() {
    }

    public Application(String company, String position, String url) {
        this.company = company;
        this.position = position;
        this.url = url;
        this.status = Status.APPLIED;
        this.appliedDate = LocalDate.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }

    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public LocalDate getAppliedDate() { return appliedDate; }
    public void setAppliedDate(LocalDate appliedDate) { this.appliedDate = appliedDate; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    /** Skills from the posting, separated by commas. */
    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
