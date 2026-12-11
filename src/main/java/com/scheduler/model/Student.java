package com.scheduler.model;

import java.util.List;

/**
 * A login account for a student. Linked to one StudentRecord (a row in the
 * students table), and through it to the student's Section. View-only.
 */
public class Student extends User {

    private StudentRecord record;

    public Student() { }

    public Student(int id, String username, String passwordHash, String salt, StudentRecord record) {
        super(id, username, passwordHash, salt);
        this.record = record;
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    @Override
    public List<String> getAllowedActions() {
        return List.of("My classes", "Exam schedule", "Room assignments");
    }

    @Override
    public String getDisplayName() {
        return record != null ? record.getFullName() : getUsername();
    }

    /** Shortcut used by the student screens: "show schedules for MY section". */
    public Section getSection() {
        return record != null ? record.getSection() : null;
    }

    /** A student's first password is their own student number. */
    @Override
    public String getDefaultPassword() {
        return record == null ? null : record.getStudentNo();
    }

    /** Classes and exams of my section (TBA exams included). */
    @Override
    public boolean isInvolvedIn(ScheduleEntry entry) {
        Section mine = getSection();
        return mine != null && entry.getSection() != null && entry.getSection().getId() == mine.getId();
    }

    public StudentRecord getRecord() { return record; }
    public void setRecord(StudentRecord record) { this.record = record; }
}
