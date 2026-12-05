package com.scheduler.model;

import java.util.List;

/** A login account that belongs to one Person (a teacher/employee). View-only. */
public class Teacher extends User {

    private Person person;

    public Teacher() { }

    public Teacher(int id, String username, String passwordHash, String salt, Person person) {
        super(id, username, passwordHash, salt);
        this.person = person;
    }

    @Override
    public Role getRole() {
        return Role.TEACHER;
    }

    @Override
    public List<String> getAllowedActions() {
        return List.of("My classes", "My exams", "Room assignments");
    }

    @Override
    public String getDisplayName() {
        return person != null ? person.getDisplayName() : getUsername();
    }

    public Person getPerson() { return person; }
    public void setPerson(Person person) { this.person = person; }
}
