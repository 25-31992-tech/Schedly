package com.scheduler.logic;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.scheduler.model.TimeSlot;

/**
 * Checks user input before anything reaches the database.
 * Every method returns an error message to show under the field,
 * or null if the input is fine. The screens and the CSV importer both use this,
 * so the same rules apply everywhere.
 */
public final class Validator {

    /** Accepted time formats: 07:00, 7:00, 13:30, 7:00 AM, 7:00AM, 7 AM, 7AM. */
    private static final List<DateTimeFormatter> TIME_FORMATS = List.of(
            DateTimeFormatter.ofPattern("H:mm"),
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("ha", Locale.ENGLISH));

    private static final DateTimeFormatter DB_TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");
    private static final int MAX_TEXT = 100;
    private static final int MIN_PASSWORD = 6;

    private Validator() { }

    // ---------- Text ----------

    /** "Full name is required." for blank input; also caps the length. */
    public static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return fieldName + " is required.";
        }
        if (value.trim().length() > MAX_TEXT) {
            return fieldName + " must be at most " + MAX_TEXT + " characters.";
        }
        return null;
    }

    /** For dropdowns: "Please choose a room." */
    public static String requireSelection(Object selected, String fieldName) {
        return selected == null ? "Please choose a " + fieldName.toLowerCase() + "." : null;
    }

    /** Letters (including ñ and accents), spaces and . , ' - only. */
    private static final Pattern NAME_CHARS = Pattern.compile("[\\p{L} .,'-]+");
    private static final Pattern STUDENT_NO = Pattern.compile("\\d+(-\\d+)*");

    /**
     * Full names of teachers and students: at least two words (first and last name),
     * letters only, no numbers. "Dela Cruz, John Jr." and "Maria Peñaflorida" are fine.
     */
    public static String validatePersonName(String value, String fieldName) {
        String error = requireText(value, fieldName);
        if (error != null) {
            return error;
        }
        String name = value.trim();
        if (!NAME_CHARS.matcher(name).matches()) {
            return fieldName + " can only have letters, spaces and . , ' - (no numbers).";
        }
        long words = java.util.Arrays.stream(name.split("[\\s,]+"))
                .filter(w -> w.codePoints().anyMatch(Character::isLetter)).count();
        if (words < 2) {
            return fieldName + " needs at least a first and a last name.";
        }
        return null;
    }

    /** Digits, optionally split by dashes, e.g. 23-00001. Catches the letter O typed for zero. */
    public static String validateStudentNumber(String value) {
        String error = requireText(value, "Student number");
        if (error != null) {
            return error;
        }
        if (!STUDENT_NO.matcher(value.trim()).matches() || value.trim().length() > 20) {
            return "Student number can only have digits and dashes, e.g. 23-00001 (check for the letter O).";
        }
        return null;
    }

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    /** School email: optional (blank is fine), but if typed it must look like name@school.edu. */
    public static String validateEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        if (email.trim().length() > MAX_TEXT || !EMAIL.matcher(email.trim()).matches()) {
            return "Enter a valid email, like juan.delacruz@school.edu.ph.";
        }
        return null;
    }

    /** Blank email becomes null (no email), otherwise trimmed and lowercase so matching is easy. */
    public static String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public static String validateUsername(String username) {
        String error = requireText(username, "Username");
        if (error != null) {
            return error;
        }
        if (!USERNAME.matcher(username.trim()).matches()) {
            return "Username must be 3-30 characters: letters, numbers, dot, dash or underscore only.";
        }
        return null;
    }

    public static String validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            return "Password is required.";
        }
        if (password.length() < MIN_PASSWORD) {
            return "Password must be at least " + MIN_PASSWORD + " characters.";
        }
        return null;
    }

    // ---------- Numbers ----------

    /** For capacity: must be a whole number greater than 0. */
    public static String validatePositiveInt(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return fieldName + " is required.";
        }
        try {
            int n = Integer.parseInt(value.trim());
            if (n <= 0) {
                return fieldName + " must be greater than 0.";
            }
            return null;
        } catch (NumberFormatException e) {
            return fieldName + " must be a whole number.";
        }
    }

    /** For units: a whole number from min to max, e.g. 1 to 6. */
    public static String validateIntRange(String value, String fieldName, int min, int max) {
        if (value == null || value.isBlank()) {
            return fieldName + " is required.";
        }
        try {
            int n = Integer.parseInt(value.trim());
            if (n < min || n > max) {
                return fieldName + " must be from " + min + " to " + max + ".";
            }
            return null;
        } catch (NumberFormatException e) {
            return fieldName + " must be a whole number.";
        }
    }

    // ---------- Times ----------

    /** Turns "7AM", "7:00 am", "13:30"... into a LocalTime. Returns null if it can't. */
    public static LocalTime parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String cleaned = value.trim().toUpperCase(Locale.ENGLISH).replaceAll("\\s+", " ");
        for (DateTimeFormatter format : TIME_FORMATS) {
            try {
                return LocalTime.parse(cleaned, format);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }

    /** The one format we store in the database: "07:00". Zero-padded so text comparison works. */
    public static String toDbTime(LocalTime time) {
        return time.format(DB_TIME);
    }

    public static String validateTime(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return fieldName + " is required.";
        }
        if (parseTime(value) == null) {
            return fieldName + " is not a valid time (\"" + value.trim() + "\"). Use e.g. 7:00 AM or 13:30.";
        }
        return null;
    }

    /** Checks both times, then that end is after start. */
    public static String validateTimeRange(String start, String end) {
        String error = validateTime(start, "Start time");
        if (error != null) {
            return error;
        }
        error = validateTime(end, "End time");
        if (error != null) {
            return error;
        }
        if (!parseTime(end).isAfter(parseTime(start))) {
            return "End time must be after start time.";
        }
        return null;
    }

    /**
     * Optional rule: checks a slot against existing ones for overlaps.
     * Slots ARE allowed to overlap (a 7:00-8:30 and a 7:00-10:00 slot can both
     * exist); ConflictChecker stops two bookings from overlapping instead.
     */
    public static String validateNoSlotOverlap(TimeSlot candidate, List<TimeSlot> existing) {
        for (TimeSlot slot : existing) {
            if (slot.getId() != candidate.getId() && slot.overlaps(candidate)) {
                return "This time slot overlaps with " + slot + ".";
            }
        }
        return null;
    }

    // ---------- Dates ----------

    /** For CSV import: dates must be YYYY-MM-DD, e.g. 2026-12-15. */
    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static String validateDate(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return fieldName + " is required.";
        }
        if (parseDate(value) == null) {
            return fieldName + " is not a valid date (\"" + value.trim() + "\"). Use YYYY-MM-DD.";
        }
        return null;
    }
}
