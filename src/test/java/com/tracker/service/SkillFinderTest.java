package com.tracker.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillFinderTest {
    private static List<String> find(String text) {
        return SkillFinder.find(text, List.of());
    }

    @Test
    void findsSkillsInEnglishPosting() {
        assertEquals(List.of("REST APIs", "Java", "Spring Boot", "JUnit", "Docker", "SQL", "Git", "Kotlin", "AWS"), find("""
                Your tasks: develop REST APIs with Java and Spring Boot, write tests with JUnit, move services to Docker.
                You know Java and SQL well and have worked with Git. Nice to have: Kotlin, AWS."""));
    }

    @Test
    void findsSkillsInGermanPosting() {
        assertEquals(List.of("Power BI", "Python", "SQL", "pandas", "Tableau", "R"), find("""
                Du baust Dashboards in Power BI und automatisierst Berichte mit Python. Dein Profil: SQL-Kenntnisse,
                Erfahrung mit pandas, Deutsch C1. Von Vorteil: Tableau oder R."""));
    }

    @Test
    void similarNamesAreDifferentSkills() {
        assertEquals(List.of("JavaScript"), find("JavaScript"));
        assertEquals(List.of("C++", "C#", "C"), find("C++, C# and C."));
        assertEquals(List.of("Spring Boot"), find("Spring Boot"));
        assertEquals(List.of("GitHub"), find("GitHub"));
        assertEquals(List.of("Java", "Kotlin"), find("Java/Kotlin"));
        assertEquals(List.of(".NET", "Node.js"), find("(.NET) or Node.js."));
    }

    @Test
    void sameSkillIsListedOnce() {
        assertEquals(List.of("JS", "Postgres"), find("JS, JavaScript, Postgres, PostgreSQL"));
    }

    @Test
    void ordinaryWordsAreNotSkills() {
        assertEquals(List.of(), find("Go to our site, relax for the rest of the day, excel at work in spring. "
                + "We react swiftly. English C1, C-Level, R&D, Vitamin C1. Bring bread and cheese."));
    }

    @Test
    void findsUsersOwnSkills() {
        assertEquals(List.of("jqwik", "Java"), SkillFinder.find("Tests with jqwik in Java", List.of("Jqwik", "java")));
    }
}
