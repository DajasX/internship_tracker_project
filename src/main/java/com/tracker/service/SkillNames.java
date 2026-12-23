package com.tracker.service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads lists of skills and knows which names mean the same skill. */
final class SkillNames {
    /** Other name → main name, all in lower case. */
    private static final Map<String, String> SYNONYMS = new HashMap<>();

    static {
        synonyms("javascript", "js", "ecmascript");
        synonyms("typescript", "ts");
        synonyms("python", "python3", "python 3");
        synonyms("go", "golang");
        synonyms("c#", "csharp", "c sharp");
        synonyms("c++", "cpp");
        synonyms(".net", "dotnet");
        synonyms("html", "html5");
        synonyms("css", "css3");
        synonyms("react", "reactjs", "react.js");
        synonyms("vue", "vuejs", "vue.js");
        synonyms("node.js", "node", "nodejs");
        synonyms("spring boot", "springboot", "spring-boot");
        synonyms("rest", "rest api", "rest apis", "restful", "restful api");
        synonyms("postgresql", "postgres");
        synonyms("sql server", "ms sql", "mssql", "ms sql server", "microsoft sql server");
        synonyms("mongodb", "mongo");
        synonyms("kubernetes", "k8s");
        synonyms("ci/cd", "cicd", "ci cd");
        synonyms("aws", "amazon web services");
        synonyms("gcp", "google cloud", "google cloud platform");
        synonyms("machine learning", "ml");
    }

    private SkillNames() {
    }

    private static void synonyms(String main, String... others) {
        for (String other : others) {
            SYNONYMS.put(other, main);
        }
    }

    /** Names with the same key are the same skill: "JS", "js" and "JavaScript" all give "javascript". */
    static String key(String skill) {
        String name = skill.toLowerCase(Locale.ROOT);
        return SYNONYMS.getOrDefault(name, name);
    }

    /**
     * Splits text into skills by commas, semicolons and line breaks. Repeated skills are
     * dropped, the first spelling stays.
     */
    static List<String> parse(String text) {
        if (text == null) {
            return List.of();
        }
        Map<String, String> byKey = new LinkedHashMap<>();
        for (String part : text.split("[,;\\r\\n]")) {
            String name = part.strip().replaceAll("\\s+", " ");
            if (!name.isEmpty()) {
                byKey.putIfAbsent(key(name), name);
            }
        }
        return List.copyOf(byKey.values());
    }
}
