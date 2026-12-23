package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.repository.Database;
import com.tracker.repository.RepositoryException;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.repository.SqliteSkillRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkillServiceTest {
    private Connection connection;
    private TrackerService tracker;
    private SkillService skills;

    @BeforeEach
    void setUp() throws Exception {
        connection = new Database(":memory:").connect();
        SqliteApplicationRepository repository = new SqliteApplicationRepository(connection);
        tracker = new TrackerService(repository);
        skills = new SkillService(new SqliteSkillRepository(connection), repository, tracker);
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    private long applicationWith(String requirements) {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        skills.setRequirements(id, requirements);
        return id;
    }

    private SkillService.Match match(long id) {
        return skills.matches(List.of(tracker.get(id))).get(id);
    }

    @Test
    void savesSkillsInOrderWithoutRepeats() {
        skills.setMySkills(" Java,SQL ;\n Spring   Boot\r\njava, , JS, JavaScript");
        assertEquals(List.of("Java", "SQL", "Spring Boot", "JS"), skills.mySkills());

        skills.setMySkills("Git");
        assertEquals(List.of("Git"), skills.mySkills());
    }

    @Test
    void comparesRequirementsWithMySkills() {
        skills.setMySkills("Java, SQL, Git");
        SkillService.Match m = match(applicationWith("java, Spring, Docker"));

        assertEquals(List.of("java"), m.have());
        assertEquals(List.of("Spring", "Docker"), m.missing());
        assertEquals(3, m.total());
        assertEquals(33, m.percent());
    }

    @Test
    void synonymsAreTheSameSkillInBothDirections() {
        skills.setMySkills("JS, PostgreSQL, k8s");

        assertEquals(100, match(applicationWith("JavaScript, Postgres, Kubernetes")).percent());
    }

    @Test
    void similarNamesAreDifferentSkills() {
        skills.setMySkills("Java, C");

        assertEquals(0, match(applicationWith("JavaScript, C++, C#")).percent());
    }

    @Test
    void noMatchWithoutRequirementsOrSkills() {
        long id = applicationWith("Java");
        assertNull(match(id), "my skills are not entered yet");

        skills.setMySkills("Java");
        assertEquals(100, match(id).percent());
        assertNull(match(applicationWith(" , ")), "no requirements");
    }

    @Test
    void nullKeepsRequirementsAndEmptyClears() {
        long id = applicationWith("Java, Spring");

        skills.setRequirements(id, null);
        assertEquals("Java, Spring", tracker.get(id).getRequirements());

        skills.setRequirements(id, "");
        assertNull(tracker.get(id).getRequirements());
    }

    @Test
    void otherChangesKeepRequirements() {
        long id = applicationWith("Java");

        tracker.changeStatus(id, Status.INTERVIEW, null);
        tracker.updateDetails(id, "Alphabet", null, null, null, null);

        assertEquals("Java", tracker.get(id).getRequirements());
    }

    @Test
    void failedSaveKeepsOldSkills() throws Exception {
        skills.setMySkills("Java, SQL");
        SqliteSkillRepository repository = new SqliteSkillRepository(connection);

        // The second value breaks NOT NULL after the first one is already written
        assertThrows(RepositoryException.class, () -> repository.replaceAll(Arrays.asList("Git", null)));

        assertEquals(List.of("Java", "SQL"), skills.mySkills());
    }

    @Test
    void openingOldDatabaseAddsRequirements() throws Exception {
        try (Connection old = new Database(":memory:").connect()) {
            try (var st = old.createStatement()) {
                st.execute("""
                        CREATE TABLE applications (id INTEGER PRIMARY KEY AUTOINCREMENT, company TEXT NOT NULL,
                            position TEXT NOT NULL, url TEXT, status TEXT NOT NULL, applied_date TEXT, notes TEXT,
                            created_at TEXT NOT NULL, updated_at TEXT NOT NULL)""");
                st.execute("""
                        INSERT INTO applications (company, position, status, created_at, updated_at)
                        VALUES ('Google', 'SWE', 'APPLIED', '2026-01-01T10:00', '2026-01-01T10:00')""");
            }
            SqliteApplicationRepository repository = new SqliteApplicationRepository(old);

            Application a = repository.findAll().get(0);
            assertEquals("Google", a.getCompany());
            assertNull(a.getRequirements());
            a.setRequirements("Java");
            repository.update(a);
            assertEquals("Java", new SqliteApplicationRepository(old).findAll().get(0).getRequirements());
        }
    }

    @Test
    void countsMissingSkillsMostFrequentFirst() {
        skills.setMySkills("Java");
        applicationWith("Java, Docker, K8s");
        applicationWith("Spring, Kubernetes");
        applicationWith("Java");
        applicationWith("");

        assertEquals(List.of(new SkillService.MissingSkill("K8s", 2), new SkillService.MissingSkill("Docker", 1),
                new SkillService.MissingSkill("Spring", 1)), skills.missingSkills());
    }

    @Test
    void noMissingSkillsUntilMySkillsAreEntered() {
        applicationWith("Docker");

        assertEquals(List.of(), skills.missingSkills());
    }
}
