package com.scheduler.model;

import java.util.List;

/** Full access to everything. */
public class Admin extends User {

    public Admin() { }

    public Admin(int id, String username, String passwordHash, String salt) {
        super(id, username, passwordHash, salt);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    @Override
    public List<String> getAllowedActions() {
        return List.of("Overview", "People", "Rooms", "Time slots", "Subjects & sections",
                "Exam schedule", "Class schedule", "Accounts", "Backup & Restore");
    }

    @Override
    public String getDisplayName() {
        return "Administrator";
    }

    public static final String DEFAULT_PASSWORD = "admin123";

    @Override
    public String getDefaultPassword() {
        return DEFAULT_PASSWORD;
    }

    /** The admin manages every schedule. */
    @Override
    public boolean isInvolvedIn(ScheduleEntry entry) {
        return true;
    }

    @Override
    public boolean canEdit() {
        return true;
    }
}
