package com.scheduler.model;

import java.util.List;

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

    public abstract Role getRole();

    public abstract List<String> getAllowedActions();

    public abstract String getDisplayName();

    public boolean canEdit() {
        return false; 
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
