package com.scheduler.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class DBConnection {

    private static final String DB_FILE = "scheduler.db";
    private static final String URL = "jdbc:sqlite:" + DB_FILE;

    private DBConnection() { } 

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    public static String getDbFile() {
        return DB_FILE;
    }
}