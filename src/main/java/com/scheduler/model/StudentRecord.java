package com.scheduler.model;

/**
 * One row of the students table. Named StudentRecord so it does not clash with
 * Student (the login account type that extends User).
 */
public class StudentRecord {

    private int id;
    private String studentNo;
    private String fullName;
    private Section section;
    private String email; // school email, optional; used to sign up and log in

    public StudentRecord() { }

    public StudentRecord(int id, String studentNo, String fullName, Section section) {
        this.id = id;
        this.studentNo = studentNo;
        this.fullName = fullName;
        this.section = section;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Section getSection() { return section; }
    public void setSection(Section section) { this.section = section; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    @Override
    public String toString() {
        return studentNo + " - " + fullName;
    }
}
