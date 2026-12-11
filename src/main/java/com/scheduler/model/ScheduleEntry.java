package com.scheduler.model;

/**
 * ABSTRACTION: one "piece on the board". A ClassEntry (weekly) and an ExamEntry
 * (one date) share subject, section, room and time slot, and the rule that
 * nothing may be double-booked. The difference is WHEN they happen and WHO is in
 * charge, so those parts are abstract and each subclass answers them its own way.
 */
public abstract class ScheduleEntry {

    private int id;
    private Subject subject;
    private Section section;
    private Room room;
    private TimeSlot timeSlot;

    protected ScheduleEntry() { }

    protected ScheduleEntry(int id, Subject subject, Section section, Room room, TimeSlot timeSlot) {
        this.id = id;
        this.subject = subject;
        this.section = section;
        this.room = room;
        this.timeSlot = timeSlot;
    }

    /** The teacher (class) or the proctor (exam). */
    public abstract Person getPerson();

    /** "Mon" for a class, "Nov 26, 2026" for an exam. Shown in tables and messages. */
    public abstract String getWhenLabel();

    /** True if this entry and the other one happen on the same day/date. */
    public abstract boolean isSameDayAs(ScheduleEntry other);

    /** "Class" or "Exam". */
    public abstract String getEntryType();

    /** An entry with no room, person or slot yet is "TBA" (only exams can be). */
    public boolean isTba() {
        return room == null || timeSlot == null || getPerson() == null;
    }

    /**
     * THE RULE: two entries clash if they are on the same day, their time slots
     * overlap, and they share a room, a person or a section.
     * Returns a message naming the clash, or null if there is no clash.
     */
    public String findConflictWith(ScheduleEntry other) {
        if (other == null || other == this || (id != 0 && id == other.id)) {
            return null; // never conflict with yourself (matters when editing)
        }
        if (isTba() || other.isTba()) {
            return null; // TBA entries are not on the board yet
        }
        if (!isSameDayAs(other) || !timeSlot.overlaps(other.timeSlot)) {
            return null;
        }
        Room mine = getRoom(); // getRoom(), not the field: ClassEntry says online classes have no room
        if (mine != null && mine.isSameAs(other.getRoom())) {
            return describeClash(mine, other);
        }
        if (getPerson().isSameAs(other.getPerson())) {
            return describeClash(getPerson(), other);
        }
        if (section != null && other.section != null && section.getId() == other.section.getId()) {
            return "Section " + section.getName() + " already has " + other.describe() + ".";
        }
        return null;
    }

    private String describeClash(Resource resource, ScheduleEntry other) {
        return resource.getResourceType() + " " + resource.getDisplayName()
                + " is already assigned to " + other.describe() + ".";
    }

    /** e.g. "Class OOP101 - Object-Oriented Programming, BSIT 3-A, Mon 7:00 AM - 10:00 AM" */
    public String describe() {
        return getEntryType() + " " + subject + ", " + section + ", "
                + getWhenLabel() + " " + (timeSlot != null ? timeSlot : "TBA");
    }

    @Override
    public String toString() {
        return describe(); // used in "Delete ...?" confirmations
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public Subject getSubject() { return subject; }
    public void setSubject(Subject subject) { this.subject = subject; }

    public Section getSection() { return section; }
    public void setSection(Section section) { this.section = section; }

    public Room getRoom() { return room; }
    public void setRoom(Room room) { this.room = room; }

    public TimeSlot getTimeSlot() { return timeSlot; }
    public void setTimeSlot(TimeSlot timeSlot) { this.timeSlot = timeSlot; }
}
