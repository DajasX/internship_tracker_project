package com.tracker;

import com.tracker.repository.ApplicationRepository;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.repository.SqliteInterviewRepository;
import com.tracker.repository.SqliteSkillRepository;
import com.tracker.service.CsvExporter;
import com.tracker.service.InterviewService;
import com.tracker.service.SkillService;
import com.tracker.service.StatisticsService;
import com.tracker.service.TrackerService;
import com.tracker.ui.ConsoleMenu;
import com.tracker.web.WebApplication;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Starts the console menu, or the web interface if there is a {@code --web} argument. */
public class Main {
    public static void main(String[] args) throws Exception {
        List<String> arguments = new ArrayList<>(List.of(args));
        boolean web = arguments.remove("--web");
        String dbPath = arguments.isEmpty() ? "tracker.db" : arguments.get(0);
        if (web) {
            WebApplication.start(dbPath);
        } else {
            startConsole(dbPath);
        }
    }

    private static void startConsole(String dbPath) throws Exception {
        try (Connection connection = new Database(dbPath).connect()) {
            ApplicationRepository repository = new SqliteApplicationRepository(connection);
            TrackerService tracker = new TrackerService(repository);
            InterviewService interviews = new InterviewService(new SqliteInterviewRepository(connection), tracker);
            SkillService skills = new SkillService(new SqliteSkillRepository(connection), repository, tracker);
            CsvExporter exporter = CsvExporter.forLocale(Locale.getDefault(Locale.Category.FORMAT));
            new ConsoleMenu(tracker, new StatisticsService(repository), interviews, skills, exporter).run();
        }
    }
}
