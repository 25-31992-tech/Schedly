package com.scheduler.dao;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class DBInitializer {

    private DBInitializer() { }

    public static void initialize() throws IOException, SQLException {
        String sql = removeComments(readResource("/schema.sql"));
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement()) {
            for (String statement : sql.split(";")) {
                if (!statement.isBlank()) {
                    st.execute(statement.trim());
                }
            }
        }
    }

    private static String readResource(String path) throws IOException {
        try (InputStream in = DBInitializer.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing file in src/main/resources: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String removeComments(String sql) {
        StringBuilder sb = new StringBuilder();
        for (String line : sql.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}