package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.repository.ApplicationRepository;
import com.tracker.repository.SkillRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The user's skills, requirements of applications, and how well they match. */
public class SkillService {
    private final SkillRepository skills;
    private final ApplicationRepository applications;
    private final TrackerService tracker;

    public SkillService(SkillRepository skills, ApplicationRepository applications, TrackerService tracker) {
        this.skills = skills;
        this.applications = applications;
        this.tracker = tracker;
    }

    public List<String> mySkills() {
        return skills.findAll();
    }

    /** @param text skills separated by commas or line breaks; replaces the old list */
    public void setMySkills(String text) {
        skills.replaceAll(SkillNames.parse(text));
    }

    /**
     * @param text skills separated by commas or line breaks; {@code null} keeps the current
     *             requirements, an empty string clears them
     */
    public void setRequirements(long applicationId, String text) {
        if (text == null) {
            return;
        }
        Application a = tracker.get(applicationId);
        List<String> required = SkillNames.parse(text);
        a.setRequirements(required.isEmpty() ? null : String.join(", ", required));
        a.setUpdatedAt(LocalDateTime.now());
        applications.update(a);
    }

    /**
     * Finds skills in the text of a job posting and adds them to the requirements.
     * Requirements entered earlier stay. The text itself is not saved.
     */
    public void addRequirementsFromPosting(long applicationId, String posting) {
        Application a = tracker.get(applicationId);
        if (posting == null || posting.isBlank()) {
            throw new IllegalArgumentException("Paste the text of the posting");
        }
        List<String> found = SkillFinder.find(posting, mySkills());
        if (found.isEmpty()) {
            throw new IllegalArgumentException("No known skills found in this text. You can add them in Edit details.");
        }
        String current = a.getRequirements() == null ? "" : a.getRequirements() + ", ";
        setRequirements(applicationId, current + String.join(", ", found));
    }

    /**
     * Matches by application id. There is no match for applications without requirements,
     * and no matches at all until the user has entered their skills.
     */
    public Map<Long, Match> matches(List<Application> list) {
        Set<String> mine = mySkills().stream().map(SkillNames::key).collect(Collectors.toSet());
        Map<Long, Match> result = new LinkedHashMap<>();
        if (mine.isEmpty()) {
            return result;
        }
        for (Application a : list) {
            List<String> have = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            for (String skill : SkillNames.parse(a.getRequirements())) {
                (mine.contains(SkillNames.key(skill)) ? have : missing).add(skill);
            }
            if (!have.isEmpty() || !missing.isEmpty()) {
                result.put(a.getId(), new Match(have, missing));
            }
        }
        return result;
    }

    /**
     * Skills the user doesn't have, with the number of applications that require each one,
     * most frequent first. Different names of a skill are counted together under the first one found.
     */
    public List<MissingSkill> missingSkills() {
        Map<String, MissingSkill> byKey = new LinkedHashMap<>();
        for (Match match : matches(applications.findAll()).values()) {
            for (String skill : match.missing()) {
                byKey.merge(SkillNames.key(skill), new MissingSkill(skill, 1),
                        (old, added) -> new MissingSkill(old.name(), old.applications() + 1));
            }
        }
        return byKey.values().stream()
                .sorted(Comparator.comparingInt(MissingSkill::applications).reversed()
                        .thenComparing(MissingSkill::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @param applications how many applications require this skill */
    public record MissingSkill(String name, int applications) {
    }

    /** Required skills the user has and the ones they don't have yet. */
    public record Match(List<String> have, List<String> missing) {
        public int total() {
            return have.size() + missing.size();
        }

        public int percent() {
            return (int) Math.round(100.0 * have.size() / total());
        }
    }
}
