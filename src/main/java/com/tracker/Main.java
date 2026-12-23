package com.tracker;

import com.tracker.repository.ApplicationRepository;
import com.tracker.repository.Database;
import com.tracker.repository.SqliteApplicationRepository;
import com.tracker.repository.SqliteInterviewRepository;
import com.tracker.service.CsvExporter;
import com.tracker.service.InterviewService;
import com.tracker.service.StatisticsService;
import com.tracker.service.TrackerService;
import com.tracker.ui.ConsoleMenu;

import java.sql.Connection;
import java.util.Locale;

public class Main {
    public static void main(String[] args) throws Exception {
        String dbPath = args.length > 0 ? args[0] : "tracker.db";
        try (Connection connection = new Database(dbPath).connect()) {
            ApplicationRepository repository = new SqliteApplicationRepository(connection);
            TrackerService tracker = new TrackerService(repository);
            InterviewService interviews = new InterviewService(new SqliteInterviewRepository(connection), tracker);
            CsvExporter exporter = CsvExporter.forLocale(Locale.getDefault(Locale.Category.FORMAT));
            new ConsoleMenu(tracker, new StatisticsService(repository), interviews, exporter).run();
        }
    }
}
