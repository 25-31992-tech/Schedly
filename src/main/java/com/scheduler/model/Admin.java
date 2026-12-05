package com.scheduler.model;

import java.util.List;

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
        return List.of("People", "Rooms", "Time slots", "Subjects & sections",
                "Exam schedule", "Class schedule", "Reports",
                "Accounts", "Backup & Restore");
    }

    @Override
    public String getDisplayName() {
        return "Administrator";
    }

    @Override
    public boolean canEdit() {
        return true;
    }
}
