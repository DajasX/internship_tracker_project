package com.tracker.service;

import com.tracker.model.Application;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Exports applications to a CSV file that opens in Excel, Numbers or Google Sheets. */
public class CsvExporter {
    /** Tells Excel that the file is in UTF-8, otherwise non-English letters are broken. */
    private static final String BOM = "\uFEFF";
    private static final String NEW_LINE = "\r\n";

    private final char separator;

    public CsvExporter(char separator) {
        this.separator = separator;
    }

    /**
     * Excel expects a semicolon in countries where the comma separates decimals (8,5)
     * and a comma everywhere else.
     */
    public static CsvExporter forLocale(Locale locale) {
        boolean decimalComma = DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',';
        return new CsvExporter(decimalComma ? ';' : ',');
    }

    /** Writes the file, replacing it if it already exists. */
    public void export(List<Application> applications, Path file) throws IOException {
        Files.write(file, toBytes(applications));
    }

    /** Contents of the file, for sending it to a browser. */
    public byte[] toBytes(List<Application> applications) {
        return (BOM + toCsv(applications)).getBytes(StandardCharsets.UTF_8);
    }

    String toCsv(List<Application> applications) {
        StringBuilder csv = new StringBuilder();
        csv.append(row("id", "Company", "Position", "Status", "Application date", "Link", "Note",
                "Requirements"));
        for (Application a : applications) {
            csv.append(row(a.getId(), a.getCompany(), a.getPosition(), a.getStatus().title(),
                    a.getAppliedDate(), a.getUrl(), a.getNotes(), a.getRequirements()));
        }
        return csv.toString();
    }

    private String row(Object... values) {
        List<String> cells = new ArrayList<>();
        for (Object value : values) {
            cells.add(escape(value == null ? "" : value.toString()));
        }
        return cells.stream().collect(Collectors.joining(String.valueOf(separator), "", NEW_LINE));
    }

    /** Values with separators, quotes or line breaks go in quotes; quotes inside are doubled. */
    private String escape(String value) {
        boolean special = value.indexOf(separator) >= 0 || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        return special ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }
}
