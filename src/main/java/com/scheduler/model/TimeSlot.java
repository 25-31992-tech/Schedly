package com.scheduler.model;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** One block on the fixed time menu, e.g. 7:00 AM - 10:00 AM. */
public class TimeSlot implements Comparable<TimeSlot> {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("h:mm a");

    private int id;
    private LocalTime startTime;
    private LocalTime endTime;

    public TimeSlot() { }

    public TimeSlot(int id, LocalTime startTime, LocalTime endTime) {
        this.id = id;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    /** Sorting: earlier start first, then earlier end (so 1:00 PM comes after 10:00 AM, not before). */
    @Override
    public int compareTo(TimeSlot other) {
        int byStart = startTime.compareTo(other.startTime);
        return byStart != 0 ? byStart : endTime.compareTo(other.endTime);
    }

    /** True if the two slots share any minute. 7-10 and 10-1 do NOT overlap. */
    public boolean overlaps(TimeSlot other) {
        return other != null
                && startTime.isBefore(other.endTime)
                && other.startTime.isBefore(endTime);
    }

    /** Length of the slot, e.g. 90 for 7:00-8:30. */
    public long getDurationMinutes() {
        return java.time.Duration.between(startTime, endTime).toMinutes();
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    @Override
    public String toString() {
        return startTime.format(FMT) + " - " + endTime.format(FMT);
    }
}
