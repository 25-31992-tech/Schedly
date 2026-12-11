package com.scheduler.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** A date shown as "Dec 10, 2026" that still SORTS by real date (Dec 9 before Dec 10). REQ-12 */
public record ShowDate(LocalDate date) implements Comparable<ShowDate> {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM d, yyyy");

    @Override
    public int compareTo(ShowDate other) {
        return date.compareTo(other.date);
    }

    @Override
    public String toString() {
        return date.format(FMT);
    }
}
