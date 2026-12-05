package com.scheduler.model;

/**
 * A group of students, e.g. "BSIT 3-A". The student count is NOT stored in the
 * sections table (that would break 3NF). The DAO counts the students and fills it in.
 */
public class Section {

    private int id;
    private String name;
    private int studentCount; // computed by the DAO, not a database column

    public Section() { }

    public Section(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getStudentCount() { return studentCount; }
    public void setStudentCount(int studentCount) { this.studentCount = studentCount; }

    @Override
    public String toString() {
        return name;
    }
}
