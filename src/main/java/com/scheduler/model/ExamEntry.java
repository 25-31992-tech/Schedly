package com.scheduler.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * A one-time exam on a specific date. Proctor, room and time slot may be null
 * until the generator (or the admin) fills them in. Until then it shows as TBA.
 */
public class ExamEntry extends ScheduleEntry {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private Person proctor;
    private LocalDate examDate;

    public ExamEntry() { }

    public ExamEntry(int id, Subject subject, Section section, Person proctor,
                     Room room, LocalDate examDate, TimeSlot timeSlot) {
        super(id, subject, section, room, timeSlot);
        this.proctor = proctor;
        this.examDate = examDate;
    }

    @Override
    public Person getPerson() {
        return proctor;
    }

    @Override
    public String getWhenLabel() {
        return examDate != null ? examDate.format(FMT) : "TBA";
    }

    @Override
    public boolean isSameDayAs(ScheduleEntry other) {
        return other instanceof ExamEntry e && examDate != null && examDate.equals(e.examDate);
    }

    @Override
    public String getEntryType() {
        return "Exam";
    }

    public Person getProctor() { return proctor; }
    public void setProctor(Person proctor) { this.proctor = proctor; }

    public LocalDate getExamDate() { return examDate; }
    public void setExamDate(LocalDate examDate) { this.examDate = examDate; }
}
