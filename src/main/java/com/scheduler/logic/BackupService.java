package com.scheduler.logic;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.scheduler.dao.DBConnection;
import com.scheduler.dao.SchemaUpgrade;

/**
 * Data backup and restore (REQ-11). No Swing here, so it can be explained and tested on its own.
 *
 * Backup  = SQLite's "VACUUM INTO", which writes a clean, complete copy of the database
 *           even while the app is running.
 * Restore = check the file really is a Scheduly backup, make a safety backup of the current
 *           data first, then copy the chosen file over scheduler.db.
 *
 * The app opens a new connection for every query and closes it right after
 * (try-with-resources), so nothing is holding the file open when we replace it.
 */
public class BackupService {

    /** Tables every Scheduly database must have. */
    public static final List<String> REQUIRED_TABLES = List.of("persons", "rooms", "time_slots", "subjects",
            "sections", "students", "users", "class_schedules", "exams");

    public static final String FOLDER = "backups";
    private static final String BACKUP_PREFIX = "scheduly_";
    private static final String SAFETY_PREFIX = "before-restore_";
    private static final String TERM_PREFIX = "term_";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /** One backup file in the backups folder. */
    public record BackupFile(Path path, LocalDateTime made, long sizeBytes) {
        public String getName() {
            return path.getFileName().toString();
        }

        /** What kind of backup it is, from its file name. */
        public String getKind() {
            String name = getName();
            if (name.startsWith(SAFETY_PREFIX)) {
                return "Safety copy (made before a restore)";
            }
            return name.startsWith(TERM_PREFIX) ? "End of term (old schedules)" : "Backup";
        }
    }

    private final Path dbFile;
    private final Path folder;

    /** Uses the real database file of the app and a "backups" folder next to it. */
    public BackupService() throws SQLException {
        this(currentDbFile(), null);
    }

    /** For tests: any database file and backups folder. */
    public BackupService(Path dbFile, Path folder) {
        this.dbFile = dbFile.toAbsolutePath();
        Path parent = this.dbFile.getParent();
        this.folder = folder != null ? folder : (parent != null ? parent.resolve(FOLDER) : Paths.get(FOLDER));
    }

    /** Asks the open connection which file it uses, so we never guess the path. */
    private static Path currentDbFile() throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            String url = c.getMetaData().getURL(); // e.g. jdbc:sqlite:scheduler.db
            return Paths.get(url.substring(url.indexOf("sqlite:") + "sqlite:".length()));
        }
    }

    public Path getFolder() {
        return folder;
    }

    public Path getDbFile() {
        return dbFile;
    }

    // ---------- Backup ----------

    /** Makes a new timestamped backup in the backups folder and returns it. */
    public Path backupNow() throws SQLException, IOException {
        return makeBackup(BACKUP_PREFIX);
    }

    /** Saves a copy anywhere the user picks (e.g. a flash drive). */
    public void saveCopyTo(Path target) throws SQLException, IOException {
        Files.deleteIfExists(target); // VACUUM INTO refuses to overwrite a file
        vacuumInto(target);
    }

    private Path makeBackup(String prefix) throws SQLException, IOException {
        Files.createDirectories(folder);
        String stamp = LocalDateTime.now().format(STAMP);
        Path target = folder.resolve(prefix + stamp + ".db");
        for (int n = 2; Files.exists(target); n++) { // two backups in the same second
            target = folder.resolve(prefix + stamp + "_" + n + ".db");
        }
        vacuumInto(target);
        return target;
    }

    private void vacuumInto(Path target) throws SQLException {
        String path = target.toAbsolutePath().toString().replace("'", "''");
        try (Connection c = open(dbFile); Statement st = c.createStatement()) {
            st.execute("VACUUM INTO '" + path + "'");
        }
    }

    // ---------- New term ----------

    /** How many class meetings and exams a new term would clear: {classes, exams}. */
    public int[] countSchedules() throws SQLException {
        try (Connection c = open(dbFile); Statement st = c.createStatement();
                ResultSet rs = st.executeQuery(
                        "SELECT (SELECT COUNT(*) FROM class_schedules), (SELECT COUNT(*) FROM exams)")) {
            return rs.next() ? new int[] {rs.getInt(1), rs.getInt(2)} : new int[] {0, 0};
        }
    }

    /**
     * New semester / school year: saves the old term as a labeled backup, then clears ONLY the
     * class schedules and exams. People, students, rooms, time slots, subjects, sections and
     * accounts stay. Returns the backup, which can be restored to look at the old term again.
     */
    public Path startNewTerm(String label) throws SQLException, IOException {
        String safeLabel = label == null ? "" : label.trim().replaceAll("[^A-Za-z0-9-]+", "-").replaceAll("^-+|-+$", "");
        Path archive = makeBackup(TERM_PREFIX + (safeLabel.isEmpty() ? "" : safeLabel + "_"));
        try (Connection c = open(dbFile)) {
            c.setAutoCommit(false); // both deletes happen, or neither does
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM exams");
                st.executeUpdate("DELETE FROM class_schedules");
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
        return archive;
    }

    /** A guess for the label of the term that is ending, e.g. "1st sem 2026-2027" in December. */
    public static String suggestTermLabel(java.time.LocalDate today) {
        int y = today.getYear();
        int m = today.getMonthValue();
        if (m >= 8) {
            return "1st sem " + y + "-" + (y + 1);       // August to December
        }
        return (m <= 5 ? "2nd sem " : "Summer ") + (y - 1) + "-" + y; // January to May, June to July
    }

    // ---------- List ----------

    /** All .db files in the backups folder, newest first. */
    public List<BackupFile> listBackups() throws IOException {
        List<BackupFile> list = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return list;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.db")) {
            for (Path p : files) {
                LocalDateTime made = LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(),
                        ZoneId.systemDefault());
                list.add(new BackupFile(p, made, Files.size(p)));
            }
        }
        list.sort(Comparator.comparing(BackupFile::made).reversed());
        return list;
    }

    // ---------- Restore ----------

    /**
     * Throws IllegalArgumentException with a plain-English reason if the file can't be restored:
     * not a database, not a Scheduly database, made by an older version, or has no admin account.
     */
    public void checkBackup(Path file) throws IOException, SQLException {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("That file doesn't exist anymore.");
        }
        byte[] header = new byte[16];
        try (InputStream in = Files.newInputStream(file)) {
            if (in.readNBytes(header, 0, 16) < 16
                    || !new String(header, StandardCharsets.US_ASCII).startsWith("SQLite format 3")) {
                throw new IllegalArgumentException("That file is not a database backup.");
            }
        }
        try (Connection backup = open(file); Connection current = open(dbFile)) {
            Set<String> tables = tableNames(backup);
            for (String table : REQUIRED_TABLES) {
                if (!tables.contains(table)) {
                    throw new IllegalArgumentException("That database is not a Scheduly backup (no \"" + table + "\" table).");
                }
                Set<String> missing = new LinkedHashSet<>(columnNames(current, table));
                missing.removeAll(columnNames(backup, table));
                missing.removeIf(col -> SchemaUpgrade.ADDED_COLUMNS.contains(table + "." + col)); // added after restoring
                if (!missing.isEmpty()) {
                    throw new IllegalArgumentException("That backup is from an older version of Scheduly ("
                            + table + " has no " + String.join(", ", missing) + " column).");
                }
            }
            try (Statement st = backup.createStatement();
                    ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")) {
                if (!rs.next() || rs.getInt(1) == 0) {
                    throw new IllegalArgumentException("That backup has no admin account, so no one could log in after restoring it.");
                }
            }
        }
    }

    /**
     * Replaces the current data with the backup. A safety backup of the current data is made
     * first and returned, so a wrong restore can be undone by restoring that file.
     */
    public Path restore(Path file) throws IOException, SQLException {
        checkBackup(file);
        Path safety = makeBackup(SAFETY_PREFIX);
        Path source = Files.isSameFile(file, dbFile) ? safety : file; // restoring the live file onto itself: nothing to do
        Files.copy(source, dbFile, StandardCopyOption.REPLACE_EXISTING);
        Files.deleteIfExists(Paths.get(dbFile + "-journal")); // a leftover journal must not be applied to the new file
        if (dbFile.equals(currentDbFile().toAbsolutePath())) {
            SchemaUpgrade.apply(); // an older backup gets the newer columns (e.g. school email) right away
        }
        return safety;
    }

    public void delete(BackupFile backup) throws IOException {
        Files.deleteIfExists(backup.path());
    }

    // ---------- helpers ----------

    private static Connection open(Path file) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
    }

    private static Set<String> tableNames(Connection c) throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        try (Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rs.next()) {
                names.add(rs.getString(1).toLowerCase());
            }
        }
        return names;
    }

    private static Set<String> columnNames(Connection c, String table) throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                names.add(rs.getString("name").toLowerCase());
            }
        }
        return names;
    }

    /** "12.4 KB" style size for the table. */
    public static String readableSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        return kb < 1024 ? String.format("%.1f KB", kb) : String.format("%.1f MB", kb / 1024);
    }
}
