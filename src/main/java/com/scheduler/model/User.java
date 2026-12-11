package com.scheduler.model;

import java.util.List;

/**
 * ABSTRACTION + INHERITANCE: every account is a User, but you never create a plain
 * User. You create an Admin, Teacher or Student. Each one answers the abstract
 * methods differently (POLYMORPHISM), e.g. getAllowedActions() decides which
 * sidebar items appear after login.
 */
public abstract class User {

    private int id;
    private String username;
    private String passwordHash;
    private String salt;

    protected User() { }

    protected User(int id, String username, String passwordHash, String salt) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.salt = salt;
    }

    /** Which kind of account this is. */
    public abstract Role getRole();

    /** Sidebar menu items this account may open, in display order. */
    public abstract List<String> getAllowedActions();

    /** Friendly name shown in the top bar, e.g. "Signed in as Ms. Eliza Batumbakal". */
    public abstract String getDisplayName();

    /**
     * Is this schedule entry "mine"? Used by the teacher and student screens to show
     * only their own classes and exams. Each account type answers differently (POLYMORPHISM).
     */
    public abstract boolean isInvolvedIn(ScheduleEntry entry);

    /**
     * The first password an account gets (POLYMORPHISM): admin123 for the admin,
     * Scheduly123 for teachers, the student number for students. Teachers and students
     * must change it the first time they log in.
     */
    public abstract String getDefaultPassword();

    public boolean canEdit() {
        return false; // only Admin overrides this
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getSalt() { return salt; }
    public void setSalt(String salt) { this.salt = salt; }

    @Override
    public String toString() {
        return username + " (" + getRole() + ")";
    }
}
