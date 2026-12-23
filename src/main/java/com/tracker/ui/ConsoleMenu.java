package com.tracker.ui;

import com.tracker.model.Application;
import com.tracker.model.Interview;
import com.tracker.model.InterviewType;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;
import com.tracker.service.CsvExporter;
import com.tracker.service.InterviewService;
import com.tracker.service.SkillService;
import com.tracker.service.StatisticsService;
import com.tracker.service.TrackerService;

import java.io.Console;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/** Text menu in the console. */
public class ConsoleMenu {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM.yyyy");
    /** Strict parser for user input: rejects dates like 31.02.2026 instead of adjusting them. */
    private static final DateTimeFormatter DATE_INPUT =
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE_TIME_INPUT =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private final TrackerService tracker;
    private final StatisticsService statistics;
    private final InterviewService interviews;
    private final SkillService skills;
    private final CsvExporter exporter;
    private final Scanner in;

    public ConsoleMenu(TrackerService tracker, StatisticsService statistics, InterviewService interviews,
                       SkillService skills, CsvExporter exporter) {
        this.tracker = tracker;
        this.statistics = statistics;
        this.interviews = interviews;
        this.skills = skills;
        this.exporter = exporter;
        Console console = System.console();
        Charset charset = console != null ? console.charset() : Charset.defaultCharset();
        this.in = new Scanner(System.in, charset);
    }

    public void run() {
        System.out.println("=== Internship Tracker ===");
        while (true) {
            System.out.println();
            System.out.println("1. Add application");
            System.out.println("2. Show all applications");
            System.out.println("3. Filter by status");
            System.out.println("4. Search by company");
            System.out.println("5. Change status");
            System.out.println("6. Edit application");
            System.out.println("7. Application history");
            System.out.println("8. Statistics");
            System.out.println("9. Delete application");
            System.out.println("10. Add interview");
            System.out.println("11. Upcoming interviews");
            System.out.println("12. Delete interview");
            System.out.println("13. Export to CSV");
            System.out.println("14. My skills");
            System.out.println("15. Skill match");
            System.out.println("0. Exit");
            String choice = ask("Choice");
            if (choice == null) {
                return; // input ended
            }
            try {
                switch (choice) {
                    case "1" -> add();
                    case "2" -> printList(tracker.all());
                    case "3" -> printList(tracker.byStatus(askStatus()));
                    case "4" -> printList(tracker.searchByCompany(ask("Company name or part of it")));
                    case "5" -> changeStatus();
                    case "6" -> edit();
                    case "7" -> history();
                    case "8" -> stats();
                    case "9" -> delete();
                    case "10" -> addInterview();
                    case "11" -> upcoming();
                    case "12" -> deleteInterview();
                    case "13" -> exportCsv();
                    case "14" -> editSkills();
                    case "15" -> skillMatch();
                    case "0" -> {
                        System.out.println("Bye!");
                        return;
                    }
                    default -> System.out.println("No such option.");
                }
            } catch (IllegalArgumentException | java.util.NoSuchElementException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void add() {
        String company = ask("Company");
        String position = ask("Position");
        String url = ask("Link (optional)");
        String notes = ask("Note (optional)");
        String requirements = ask("Required skills, separated by commas (optional)");
        LocalDate appliedDate = parseDate(ask("Application date dd.mm.yyyy (Enter = today)"));
        Application a = tracker.add(company, position, url, notes, appliedDate);
        skills.setRequirements(a.getId(), requirements);
        System.out.println("Added, id = " + a.getId());
    }

    private void changeStatus() {
        long id = askId();
        Application a = tracker.get(id);
        System.out.println("Current: " + a.getStatus().title());
        Status status = askStatus();
        String comment = ask("Comment (optional)");
        tracker.changeStatus(id, status, comment);
        System.out.println("Status updated: " + status.title());
    }

    private void edit() {
        long id = askId();
        Application a = tracker.get(id);
        System.out.println("Press Enter to keep the current value, type - to clear an optional field.");
        String company = askChange("Company", a.getCompany(), false);
        String position = askChange("Position", a.getPosition(), false);
        String url = askChange("Link", a.getUrl(), true);
        String notes = askChange("Note", a.getNotes(), true);
        String requirements = askChange("Required skills", a.getRequirements(), true);
        String current = a.getAppliedDate() == null ? "" : a.getAppliedDate().format(DATE);
        LocalDate appliedDate = parseDate(ask("Application date dd.mm.yyyy [" + current + "]"));
        tracker.updateDetails(id, company, position, url, notes, appliedDate);
        skills.setRequirements(id, requirements);
        System.out.println("Application updated.");
    }

    /**
     * Asks for a new value of a field. Returns {@code null} if the user pressed Enter (keep it),
     * an empty string if the user typed "-" for an optional field (clear it), otherwise the new value.
     */
    private String askChange(String prompt, String current, boolean optional) {
        String input = ask(prompt + " [" + (current == null ? "" : current) + "]");
        if (input == null || input.isEmpty()) {
            return null;
        }
        if (optional && input.equals("-")) {
            return "";
        }
        return input;
    }

    /** Parses a date in dd.mm.yyyy format; returns {@code null} for empty input. */
    private LocalDate parseDate(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(input, DATE_INPUT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date, expected format dd.mm.yyyy, e.g. 25.11.2026");
        }
    }

    private void history() {
        long id = askId();
        Application a = tracker.get(id);
        System.out.println(a.getCompany() + " — " + a.getPosition());
        for (StatusChange c : tracker.history(id)) {
            String from = c.fromStatus() == null ? "—" : c.fromStatus().title();
            System.out.printf("  %s  %s → %s%s%n", c.changedAt().format(DATE_TIME), from, c.toStatus().title(),
                    c.comment() == null ? "" : "  (" + c.comment() + ")");
        }
        List<Interview> list = interviews.forApplication(id);
        if (!list.isEmpty()) {
            System.out.println("Interviews:");
            list.forEach(i -> printInterview(i, ""));
        }
    }

    private void stats() {
        StatisticsService.Stats s = statistics.calculate();
        System.out.println("Total applications: " + s.total());
        System.out.println("Current by status:");
        s.byCurrentStatus().forEach((status, count) ->
                System.out.printf("  %-20s %d%n", status.title(), count));
        System.out.println("Conversion funnel:");
        System.out.printf("  %-20s %d%n", "Sent", s.sent());
        printStage("Moved forward", s.movedForward(), s.sent(), s);
        printStage("Interview", s.reachedInterview(), s.movedForward(), s);
        printStage("Offer", s.offers(), s.reachedInterview(), s);
        System.out.printf("Rejections: %d (%.0f%% of sent)%n", s.rejections(), s.percent(s.rejections()));
        if (s.averageResponseDays().isPresent()) {
            System.out.printf("Average response time: %.1f days (responses: %d)%n",
                    s.averageResponseDays().getAsDouble(), s.responses());
        } else {
            System.out.println("Average response time: no responses yet");
        }
        if (!s.byMonth().isEmpty()) {
            System.out.println("By month sent:");
            System.out.printf("  %-9s %6s %11s %7s %11s%n", "Month", "Sent", "Interviews", "Offers", "Rejections");
            s.byMonth().forEach((month, m) -> System.out.printf("  %-9s %6d %11d %7d %11d%n",
                    month.format(MONTH), m.sent(), m.interviews(), m.offers(), m.rejections()));
        }
        printMissingSkills();
    }

    private void printMissingSkills() {
        List<SkillService.MissingSkill> missing = skills.missingSkills();
        if (!missing.isEmpty()) {
            System.out.println("Missing skills (applications that require them):");
            missing.forEach(s -> System.out.printf("  %-20s %d%n", s.name(), s.applications()));
        }
    }

    private void printStage(String title, int count, int previous, StatisticsService.Stats s) {
        System.out.printf("  %-20s %d  %.0f%% of sent, %.0f%% of previous stage%n", title, count,
                s.percent(count), StatisticsService.Stats.percent(count, previous));
    }

    private void delete() {
        long id = askId();
        String confirm = ask("Really delete application " + id + "? (y/n)");
        if ("y".equalsIgnoreCase(confirm)) {
            System.out.println(tracker.delete(id) ? "Deleted." : "Not found.");
        }
    }

    private void addInterview() {
        long id = askId();
        Application a = tracker.get(id);
        System.out.println(a.getCompany() + " — " + a.getPosition());
        LocalDateTime scheduledAt = parseDateTime(ask("Date and time dd.mm.yyyy hh:mm"));
        InterviewType type = askInterviewType();
        String link = ask("Link to the call (optional)");
        String notes = ask("Note (optional)");
        interviews.add(id, scheduledAt, type, link, notes);
        System.out.println("Interview added: " + scheduledAt.format(DATE_TIME));

        Status status = a.getStatus();
        if (status != Status.INTERVIEW && !status.isFinal()
                && "y".equalsIgnoreCase(ask("Change status from " + status.title() + " to Interview? (y/n)"))) {
            tracker.changeStatus(id, Status.INTERVIEW, null);
            System.out.println("Status updated: " + Status.INTERVIEW.title());
        }
    }

    private void upcoming() {
        List<InterviewService.UpcomingInterview> list = interviews.upcoming(LocalDateTime.now());
        if (list.isEmpty()) {
            System.out.println("No upcoming interviews.");
            return;
        }
        list.forEach(u -> printInterview(u.interview(),
                "  " + u.application().getCompany() + " — " + u.application().getPosition()));
    }

    private void deleteInterview() {
        long id = parseInt(ask("Interview id (shown in Upcoming interviews and Application history)"));
        String confirm = ask("Really delete interview " + id + "? (y/n)");
        if ("y".equalsIgnoreCase(confirm)) {
            System.out.println(interviews.delete(id) ? "Deleted." : "Not found.");
        }
    }

    private void exportCsv() {
        List<Application> applications = tracker.all();
        if (applications.isEmpty()) {
            System.out.println("Nothing to export.");
            return;
        }
        String name = ask("File name (Enter = applications.csv)");
        if (name == null) {
            return;
        }
        Path file = Path.of(name.isEmpty() ? "applications.csv" : name).toAbsolutePath();
        if (Files.exists(file)
                && !"y".equalsIgnoreCase(ask(file.getFileName() + " already exists. Replace it? (y/n)"))) {
            System.out.println("Export cancelled.");
            return;
        }
        try {
            exporter.export(applications, file);
            System.out.println("Exported applications: " + applications.size());
            System.out.println("File: " + file);
        } catch (IOException e) {
            System.out.println("Error: can't write to " + file);
        }
    }

    private void editSkills() {
        System.out.println("Press Enter to keep the current list, type - to clear it.");
        String input = askChange("My skills, separated by commas", String.join(", ", skills.mySkills()), true);
        if (input != null) {
            skills.setMySkills(input);
            System.out.println("Skills saved: " + skills.mySkills().size());
        }
    }

    /** Applications with requirements, best match first. */
    private void skillMatch() {
        if (skills.mySkills().isEmpty()) {
            System.out.println("First add your skills (option 14).");
            return;
        }
        List<Application> applications = tracker.all();
        Map<Long, SkillService.Match> matches = skills.matches(applications);
        if (matches.isEmpty()) {
            System.out.println("No applications with required skills. Add them in Edit application (option 6).");
            return;
        }
        applications.stream()
                .filter(a -> matches.containsKey(a.getId()))
                .sorted(Comparator.comparingInt((Application a) -> matches.get(a.getId()).percent()).reversed())
                .forEach(a -> {
                    SkillService.Match m = matches.get(a.getId());
                    System.out.printf("  [%d] %s — %s: %d%% (%d of %d)%s%n", a.getId(), a.getCompany(),
                            a.getPosition(), m.percent(), m.have().size(), m.total(),
                            m.missing().isEmpty() ? "" : ", missing: " + String.join(", ", m.missing()));
                });
    }

    private void printInterview(Interview i, String application) {
        System.out.printf("  [%d] %s  %s%s%s%s%n", i.id(), i.scheduledAt().format(DATE_TIME), i.type().title(),
                application, i.link() == null ? "" : "  " + i.link(),
                i.notes() == null ? "" : "  (" + i.notes() + ")");
    }

    private LocalDateTime parseDateTime(String input) {
        try {
            return LocalDateTime.parse(input == null ? "" : input, DATE_TIME_INPUT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Invalid date and time, expected format dd.mm.yyyy hh:mm, e.g. 25.11.2026 14:30");
        }
    }

    private InterviewType askInterviewType() {
        InterviewType[] values = InterviewType.values();
        for (int i = 0; i < values.length; i++) {
            System.out.println("  " + (i + 1) + ". " + values[i].title());
        }
        int n = parseInt(ask("Type number"));
        if (n < 1 || n > values.length) {
            throw new IllegalArgumentException("No interview type with number " + n);
        }
        return values[n - 1];
    }

    private void printList(List<Application> list) {
        if (list.isEmpty()) {
            System.out.println("Nothing here.");
            return;
        }
        System.out.printf("%-4s %-20s %-25s %-18s %-11s %s%n", "id", "Company", "Position", "Status", "Date", "Link");
        for (Application a : list) {
            System.out.printf("%-4d %-20s %-25s %-18s %-11s %s%n",
                    a.getId(), cut(a.getCompany(), 20), cut(a.getPosition(), 25), a.getStatus().title(),
                    a.getAppliedDate() == null ? "" : a.getAppliedDate().format(DATE),
                    a.getUrl() == null ? "" : a.getUrl());
        }
    }

    private Status askStatus() {
        Status[] values = Status.values();
        for (int i = 0; i < values.length; i++) {
            System.out.println("  " + (i + 1) + ". " + values[i].title());
        }
        int n = parseInt(ask("Status number"));
        if (n < 1 || n > values.length) {
            throw new IllegalArgumentException("No status with number " + n);
        }
        return values[n - 1];
    }

    private long askId() {
        return parseInt(ask("Application id"));
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("A number was expected");
        }
    }

    private String ask(String prompt) {
        System.out.print(prompt + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : null;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
