package com.scheduler.logic;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes CSV files (the format Excel saves with "Save As > CSV").
 * Handles commas and quotes inside values, e.g.  "Dela Cruz, Jr.",Mr.
 */
public final class CsvUtil {

    private static final String BOM = "﻿"; // marker Excel adds to UTF-8 files

    private CsvUtil() { }

    /** Every non-empty line of the file, split into values. The first row is the header. */
    public static List<String[]> read(Path file) throws IOException {
        String text = decode(Files.readAllBytes(file));
        if (text.startsWith(BOM)) {
            text = text.substring(1);
        }
        return parse(text);
    }

    /**
     * Excel saves "CSV UTF-8" or plain "CSV" (Windows-1252) depending on which
     * option was picked. Try UTF-8 first, fall back so names like "Peñaflorida" survive.
     */
    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    static List<String[]> parse(String text) {
        List<String[]> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"'); // "" inside quotes means one "
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                addIfNotBlank(rows, row);
                row = new ArrayList<>();
            } else if (c != '\r') {
                field.append(c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            addIfNotBlank(rows, row);
        }
        return rows;
    }

    private static void addIfNotBlank(List<String[]> rows, List<String> row) {
        for (String value : row) {
            if (!value.isBlank()) {
                rows.add(row.toArray(new String[0]));
                return;
            }
        }
    }

    /** Writes a CSV file that Excel opens correctly (UTF-8 with BOM). */
    public static void write(Path file, String[] headers, List<String[]> rows) throws IOException {
        StringBuilder sb = new StringBuilder(BOM);
        appendLine(sb, headers);
        for (String[] row : rows) {
            appendLine(sb, row);
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void appendLine(StringBuilder sb, String[] values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            String v = values[i] == null ? "" : values[i];
            if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
                v = "\"" + v.replace("\"", "\"\"") + "\"";
            }
            sb.append(v);
        }
        sb.append("\r\n");
    }
}
