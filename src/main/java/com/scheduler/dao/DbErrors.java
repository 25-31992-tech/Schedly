package com.scheduler.dao;

import java.sql.SQLException;

public final class DbErrors {

    private DbErrors() { }

    public static String friendly(SQLException e, String itemName) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("FOREIGN KEY")) {
            return "This " + itemName + " is still used somewhere else (a schedule, account or student), "
                    + "so it can't be removed. Remove or change those first.";
        }
        if (msg.contains("UNIQUE")) {
            return "Another " + itemName + " already uses one of these values. "
                    + "Codes, names, usernames and linked people must be unique.";
        }
        if (msg.contains("CHECK")) {
            return "Some values are not allowed for this " + itemName + ". Please check the form.";
        }
        return "Database error: " + msg;
    }
}
