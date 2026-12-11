package com.scheduler.model;

/** A weekly class meeting: happens every week on one Day. */
public class ClassEntry extends ScheduleEntry {

    private Person teacher;
    private Day day;
    private ClassType classType = ClassType.LECTURE;

    public ClassEntry() { }

    public ClassEntry(int id, Subject subject, Section section, Person teacher,
                      Room room, Day day, TimeSlot timeSlot) {
        super(id, subject, section, room, timeSlot);
        this.teacher = teacher;
        this.day = day;
    }

    public ClassEntry(int id, Subject subject, Section section, Person teacher,
                      Room room, Day day, TimeSlot timeSlot, ClassType classType) {
        this(id, subject, section, teacher, room, day, timeSlot);
        this.classType = classType;
    }

    /** Units this meeting covers per week (a 1.5-hour lecture = 1.5, a 3-hour lab = 1.0). */
    public double getUnitsCovered() {
        return getTimeSlot() == null ? 0 : classType.unitsCovered(getTimeSlot().getDurationMinutes());
    }

    @Override
    public Person getPerson() {
        return teacher;
    }

    @Override
    public String getWhenLabel() {
        return day != null ? day.toString() : "TBA";
    }

    @Override
    public boolean isSameDayAs(ScheduleEntry other) {
        return other instanceof ClassEntry c && day != null && day == c.day;
    }

    /** A class is complete without a room if it is an online class. */
    @Override
    public boolean isTba() {
        return getTimeSlot() == null || teacher == null;
    }

    @Override
    public String getEntryType() {
        return "Class";
    }

    public Person getTeacher() { return teacher; }
    public void setTeacher(Person teacher) { this.teacher = teacher; }

    /** Online classes never use a room, even if an old record still has one saved. */
    @Override
    public Room getRoom() {
        return classType != null && !classType.needsRoom() ? null : super.getRoom();
    }

    public ClassType getClassType() { return classType; }
    public void setClassType(ClassType classType) { this.classType = classType; }

    public Day getDay() { return day; }
    public void setDay(Day day) { this.day = day; }
}
