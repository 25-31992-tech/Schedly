package com.scheduler.logic;

import com.scheduler.model.ScheduleEntry;

/**
 * CUSTOM EXCEPTION: thrown when saving an entry would double-book a room,
 * teacher or section, or put a section in a room that is too small.
 * The screen catches it and shows getMessage() in the red conflict box.
 */
public class ScheduleConflictException extends Exception {

    private static final long serialVersionUID = 1L;

    private final transient ScheduleEntry clashingEntry; // may be null for capacity problems

    public ScheduleConflictException(String message, ScheduleEntry clashingEntry) {
        super(message);
        this.clashingEntry = clashingEntry;
    }

    /** The entry already on the board that caused the clash (null if not applicable). */
    public ScheduleEntry getClashingEntry() {
        return clashingEntry;
    }
}
