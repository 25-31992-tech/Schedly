package com.scheduler.model;

/** A teacher/employee. Can teach classes and proctor exams. */
public class Person extends Resource {

    private String fullName;
    private String title; // Mr., Ms., Dr.
    private String email; // school email, optional; used to sign up and log in

    public Person() { }

    public Person(int id, String fullName, String title) {
        super(id);
        this.fullName = fullName;
        this.title = title;
    }

    @Override
    public String getDisplayName() {
        return (title == null || title.isBlank()) ? fullName : title + " " + fullName;
    }

    @Override
    public String getResourceType() {
        return "Teacher";
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
