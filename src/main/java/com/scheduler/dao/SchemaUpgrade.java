package com.scheduler.dao;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Brings an older scheduler.db up to date without deleting anyone's data.
 * Runs at startup right after DBInitializer. Safe to run every time: it only adds what is missing.
 *
 * Dec 2026: school email on teachers (persons) and students, for sign-up and email login.
 * (SQLite can't add a UNIQUE column to an existing table, so the "unique" part is a unique index.
 * Several NULLs are still allowed, so the email stays optional.)
 */
public final class SchemaUpgrade {

    /** Columns this class can add to an older database ("table.column"), so older backups can still be restored. */
    public static final java.util.Set<String> ADDED_COLUMNS = java.util.Set.of("persons.email", "students.email");

    private SchemaUpgrade() { }

    public static void apply() throws SQLException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
            addColumnIfMissing(st, "persons", "email", "TEXT");
            addColumnIfMissing(st, "students", "email", "TEXT");
            st.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_persons_email ON persons(email)");
            st.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_students_email ON students(email)");
            // Dec 2026: online classes saved before the room rule may still have a room. Online = no room.
            st.executeUpdate("UPDATE class_schedules SET room_id = NULL WHERE class_type = 'ONLINE' AND room_id IS NOT NULL");
        }
    }

    private static void addColumnIfMissing(Statement st, String table, String column, String type) throws SQLException {
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return;
                }
            }
        }
        st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
    }
}
