package com.tracker.service;

import com.tracker.model.Application;
import com.tracker.model.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvExporterTest {
    private static final String HEADER = "id,Company,Position,Status,Application date,Link,Note,Requirements\r\n";

    private final CsvExporter exporter = new CsvExporter(',');

    private Application application(String company, String notes) {
        Application a = new Application(company, "SWE Intern", null);
        a.setId(1L);
        a.setStatus(Status.TEST_TASK);
        a.setAppliedDate(LocalDate.of(2026, 11, 25));
        a.setNotes(notes);
        return a;
    }

    @Test
    void writesHeaderAndRow() {
        assertEquals(HEADER + "1,Google,SWE Intern,Test task,2026-11-25,,Referral,\r\n",
                exporter.toCsv(List.of(application("Google", "Referral"))));
    }

    @Test
    void missingValuesAreEmpty() {
        Application a = application("Google", null);
        a.setAppliedDate(null);

        assertEquals(HEADER + "1,Google,SWE Intern,Test task,,,,\r\n", exporter.toCsv(List.of(a)));
    }

    @Test
    void quotesSpecialCharacters() {
        Application a = application("Smith, Jones", "Said \"maybe\"");
        a.setRequirements("Java, SQL");
        String csv = exporter.toCsv(List.of(a));

        assertTrue(csv.contains("1,\"Smith, Jones\",SWE Intern"), csv);
        assertTrue(csv.endsWith(",\"Said \"\"maybe\"\"\",\"Java, SQL\"\r\n"), csv);
    }

    @Test
    void separatorDependsOnLocale() {
        List<Application> list = List.of(application("Smith, Jones", null));

        assertTrue(CsvExporter.forLocale(Locale.US).toCsv(list).startsWith("id,Company"));
        String german = CsvExporter.forLocale(Locale.GERMANY).toCsv(list);
        assertTrue(german.startsWith("id;Company"));
        assertTrue(german.contains("1;Smith, Jones;"), "a comma needs no quotes when the separator is a semicolon");
    }

    @Test
    void replacesFileAndKeepsNonEnglishLetters(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("out.csv");
        Files.writeString(file, "old content that is much longer than the new one".repeat(20));

        exporter.export(List.of(application("Zürich Łódź", null)), file);

        assertEquals("\uFEFF" + HEADER + "1,Zürich Łódź,SWE Intern,Test task,2026-11-25,,,\r\n",
                Files.readString(file));
    }
}
