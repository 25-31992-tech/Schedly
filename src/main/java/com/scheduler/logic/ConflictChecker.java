package com.scheduler.logic;

import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Room;
import com.scheduler.model.ScheduleEntry;

/**
 * The FIRST line of defense against double-booking (the database UNIQUE
 * constraints are the second). Used by manual edits AND by the generator.
 */
public final class ConflictChecker {

    private ConflictChecker() { }

    /**
     * Throws if the candidate clashes with any existing entry, or if its room
     * is too small for its section. Does nothing if the candidate is fine
     * (or still TBA).
     */
    public static void check(ScheduleEntry candidate, List<? extends ScheduleEntry> existing)
            throws ScheduleConflictException {
        if (candidate.isTba()) {
            return;
        }
        Room room = candidate.getRoom();
        if (room != null && !room.canFit(candidate.getSection())) { // online classes have no room
            throw new ScheduleConflictException(
                    "Room " + room.getDisplayName() + " (" + room.getCapacity() + " seats) is too small for "
                    + candidate.getSection().getName() + " (" + candidate.getSection().getStudentCount()
                    + " students).", null);
        }
        for (ScheduleEntry other : existing) {
            String clash = candidate.findConflictWith(other);
            if (clash != null) {
                throw new ScheduleConflictException("Conflict: " + clash, other);
            }
        }
    }

    /** Same check, but answers true/false. Handy for the generator's retry loop. */
    public static boolean isFree(ScheduleEntry candidate, List<? extends ScheduleEntry> existing) {
        try {
            check(candidate, existing);
            return true;
        } catch (ScheduleConflictException e) {
            return false;
        }
    }

    /**
     * Option B (capacity edits): after the admin changes a room's capacity, list
     * the existing bookings in that room whose section no longer fits.
     * Empty list = safe to save without asking.
     */
    public static List<ScheduleEntry> findBookingsTooBigFor(Room editedRoom,
                                                            List<? extends ScheduleEntry> bookings) {
        List<ScheduleEntry> problems = new ArrayList<>();
        for (ScheduleEntry entry : bookings) {
            if (entry.getRoom() != null && entry.getRoom().isSameAs(editedRoom)
                    && !editedRoom.canFit(entry.getSection())) {
                problems.add(entry);
            }
        }
        return problems;
    }
}
