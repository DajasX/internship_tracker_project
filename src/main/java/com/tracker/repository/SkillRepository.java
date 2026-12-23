package com.tracker.repository;

import java.util.List;

/** Storage for the user's own skills. */
public interface SkillRepository {
    /** All skills in the order the user typed them. */
    List<String> findAll();

    /** Saves the new list instead of the old one. */
    void replaceAll(List<String> skills);
}
