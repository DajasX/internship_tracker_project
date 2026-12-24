package com.tracker.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Finds known skills in the text of a job posting. Works with a list of names, without AI. */
final class SkillFinder {
    /** To teach the program a new skill, add it here. */
    private static final List<String> KNOWN = List.of(
            // Languages
            "Java", "Kotlin", "Scala", "Groovy", "Python", "JavaScript", "JS", "TypeScript", "C++", "C#", "PHP", "Ruby",
            "Golang", "Dart", "MATLAB", "Perl", "Haskell", "SQL", "PL/SQL", "HTML", "HTML5", "CSS", "CSS3", "Bash",
            "PowerShell", "VBA",
            // Frameworks and libraries
            "Spring Boot", "Spring MVC", "Spring Security", "Hibernate", "JPA", "JDBC", "Thymeleaf", "Jakarta EE",
            "Quarkus", "React.js", "ReactJS", "React Native", "Angular", "Vue", "Vue.js", "Svelte", "Next.js",
            "Node.js", "NodeJS", "Express.js", "NestJS", "jQuery", "Bootstrap", "Tailwind", "Django", "Flask", "FastAPI",
            "Laravel", "Symfony", "Ruby on Rails", ".NET", "ASP.NET", "Flutter", "Qt",
            // Data and machine learning
            "Pandas", "NumPy", "SciPy", "scikit-learn", "TensorFlow", "PyTorch", "Keras", "Matplotlib", "Jupyter",
            "Machine Learning", "Deep Learning", "NLP", "Computer Vision", "Apache Spark", "Hadoop", "Kafka", "Airflow",
            "dbt", "Databricks", "Snowflake", "BigQuery", "Power BI", "Tableau", "Looker",
            // Databases
            "PostgreSQL", "Postgres", "MySQL", "MariaDB", "SQLite", "SQL Server", "MS SQL", "MongoDB", "Redis",
            "Elasticsearch", "Cassandra", "Neo4j", "DynamoDB",
            // Tools and infrastructure
            "Git", "GitHub", "GitLab", "Bitbucket", "SVN", "Maven", "Gradle", "npm", "Webpack", "Vite", "Docker",
            "Kubernetes", "K8s", "Terraform", "Ansible", "Jenkins", "GitHub Actions", "CI/CD", "Linux", "Unix",
            "AWS", "Azure", "GCP", "Google Cloud", "Nginx", "RabbitMQ", "Prometheus", "Grafana", "Jira", "Confluence",
            "Figma", "SAP", "Salesforce",
            // Testing
            "JUnit", "Mockito", "Selenium", "Cypress", "Playwright", "pytest", "Postman", "Cucumber",
            // Approaches
            "REST API", "REST APIs", "RESTful", "GraphQL", "gRPC", "Microservices", "Scrum", "Kanban", "DevOps",
            "OOP", "UML", "Android", "iOS", "Unreal Engine");

    /** Also ordinary words or single letters, so they only count when written exactly like this. */
    private static final List<String> EXACT = List.of("C", "R", "Go", "REST", "Spring", "Swift", "Rust", "Excel", "Spark",
            "React", "Helm", "Jest", "SOAP", "Unity");

    private SkillFinder() {
    }

    /**
     * @param more other skills to look for, for example the user's own
     * @return names in the order they appear; each skill once, as it is written in the text
     */
    static List<String> find(String text, List<String> more) {
        List<String> names = new ArrayList<>(KNOWN);
        more.stream().filter(name -> !name.isBlank() && !isExact(name)).forEach(names::add);

        // Longer names first, so "Spring Boot" is not found as "Spring"
        names.sort(Comparator.comparingInt(String::length).reversed());

        // Only whole words: "Java" is not found in "JavaScript", nor "C" in "C++"
        String noLetterBefore = "(?<![\\p{L}\\p{N}_.])";
        String noLetterAfter = "(?![\\p{L}\\p{N}_+#])";
        String notOrdinaryWord = "(?![&'’]|-[Ll]evel| to\\b)"; // "R&D", "C-Level", "Go to"
        String ignoreCase = "(?iu)";

        String known = "(?:" + ignoreCase + anyOf(names) + ")";
        String exact = "(?:" + anyOf(EXACT) + ")" + notOrdinaryWord;
        Pattern pattern = Pattern.compile(noLetterBefore + "(?:" + known + "|" + exact + ")" + noLetterAfter);

        Map<String, String> byKey = new LinkedHashMap<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            byKey.putIfAbsent(SkillNames.key(matcher.group()), matcher.group());
        }
        return List.copyOf(byKey.values());
    }

    /** Java, Kotlin → "Java|Kotlin", which means "Java or Kotlin". */
    private static String anyOf(List<String> names) {
        return names.stream().map(Pattern::quote).collect(Collectors.joining("|"));
    }

    private static boolean isExact(String name) {
        return EXACT.stream().anyMatch(name::equalsIgnoreCase);
    }
}
