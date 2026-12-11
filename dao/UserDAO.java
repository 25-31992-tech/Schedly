package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Admin;
import com.scheduler.model.Person;
import com.scheduler.model.Role;
import com.scheduler.model.Section;
import com.scheduler.model.Student;
import com.scheduler.model.StudentRecord;
import com.scheduler.model.Teacher;
import com.scheduler.model.User;

/**
 * Accounts. Reading a row builds the RIGHT subclass (Admin, Teacher or Student)
 * from the role column, so the rest of the app just works with User.
 */
public class UserDAO implements CrudDao<User> {

    private static final String SELECT = """
            SELECT u.id, u.username, u.password_hash, u.salt, u.role,
                   p.id AS p_id, p.full_name AS p_name, p.title AS p_title, p.email AS p_email,
                   st.id AS st_id, st.student_number AS st_number, st.full_name AS st_name, st.email AS st_email,
                   sec.id AS sec_id, sec.name AS sec_name
            FROM users u
            LEFT JOIN persons p ON p.id = u.person_id
            LEFT JOIN students st ON st.id = u.student_id
            LEFT JOIN sections sec ON sec.id = st.section_id
            """;

    @Override
    public List<User> findAll() throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT + " ORDER BY u.role, u.username");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    /** For login. Returns null if there is no such username. */
    public User findByUsername(String username) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT + " WHERE u.username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** For login and sign-up: the account of the teacher or student with this school email, or null. */
    public User findByEmail(String email) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT
                     + " WHERE lower(p.email) = lower(?) OR lower(st.email) = lower(?)")) {
            ps.setString(1, email);
            ps.setString(2, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Changes only the password (used by "Change password"). */
    public void updatePassword(int userId, String passwordHash, String salt) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET password_hash = ?, salt = ? WHERE id = ?")) {
            ps.setString(1, passwordHash);
            ps.setString(2, salt);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    /** Fresh copy of one account (e.g. to check the signed-in admin's CURRENT password). */
    public User findById(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT + " WHERE u.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public int countUsers() throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    @Override
    public void insert(User u) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, salt, role, person_id, student_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, u);
            ps.executeUpdate();
            u.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(User u) throws SQLException {
        String sql = "UPDATE users SET username = ?, password_hash = ?, salt = ?, role = ?, "
                + "person_id = ?, student_id = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, u);
            ps.setInt(7, u.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /** Parameters 1-6, shared by insert and update. */
    private void fill(PreparedStatement ps, User u) throws SQLException {
        ps.setString(1, u.getUsername());
        ps.setString(2, u.getPasswordHash());
        ps.setString(3, u.getSalt());
        ps.setString(4, u.getRole().name());
        if (u instanceof Teacher t && t.getPerson() != null) {
            ps.setInt(5, t.getPerson().getId());
        } else {
            ps.setNull(5, Types.INTEGER);
        }
        if (u instanceof Student s && s.getRecord() != null) {
            ps.setInt(6, s.getRecord().getId());
        } else {
            ps.setNull(6, Types.INTEGER);
        }
    }

    /** One row -> Admin, Teacher or Student, depending on the role column. */
    private User map(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String username = rs.getString("username");
        String hash = rs.getString("password_hash");
        String salt = rs.getString("salt");
        return switch (Role.valueOf(rs.getString("role"))) {
            case ADMIN -> new Admin(id, username, hash, salt);
            case TEACHER -> {
                Person p = new Person(rs.getInt("p_id"), rs.getString("p_name"), rs.getString("p_title"));
                p.setEmail(rs.getString("p_email"));
                yield new Teacher(id, username, hash, salt, p);
            }
            case STUDENT -> {
                StudentRecord s = new StudentRecord(rs.getInt("st_id"), rs.getString("st_number"),
                        rs.getString("st_name"), new Section(rs.getInt("sec_id"), rs.getString("sec_name")));
                s.setEmail(rs.getString("st_email"));
                yield new Student(id, username, hash, salt, s);
            }
        };
    }
}
