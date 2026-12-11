package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Section;
import com.scheduler.model.StudentRecord;

public class StudentDAO implements CrudDao<StudentRecord> {

    @Override
    public List<StudentRecord> findAll() throws SQLException {
        String sql = """
                SELECT st.id, st.student_number, st.full_name, st.email, sec.id AS section_id, sec.name AS section_name
                FROM students st
                JOIN sections sec ON sec.id = st.section_id
                ORDER BY sec.name, st.full_name
                """;
        List<StudentRecord> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    @Override
    public void insert(StudentRecord s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO students (student_number, full_name, section_id, email) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, s.getStudentNo());
            ps.setString(2, s.getFullName());
            ps.setInt(3, s.getSection().getId());
            ps.setString(4, s.getEmail());
            ps.executeUpdate();
            s.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(StudentRecord s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE students SET student_number = ?, full_name = ?, section_id = ?, email = ? WHERE id = ?")) {
            ps.setString(1, s.getStudentNo());
            ps.setString(2, s.getFullName());
            ps.setInt(3, s.getSection().getId());
            ps.setString(4, s.getEmail());
            ps.setInt(5, s.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM students WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /** For sign-up: the student with this school email, or null. */
    public StudentRecord findByEmail(String email) throws SQLException {
        String sql = """
                SELECT st.id, st.student_number, st.full_name, st.email, sec.id AS section_id, sec.name AS section_name
                FROM students st
                JOIN sections sec ON sec.id = st.section_id
                WHERE lower(st.email) = lower(?)
                """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private StudentRecord map(ResultSet rs) throws SQLException {
        Section section = new Section(rs.getInt("section_id"), rs.getString("section_name"));
        StudentRecord s = new StudentRecord(rs.getInt("id"), rs.getString("student_number"),
                rs.getString("full_name"), section);
        s.setEmail(rs.getString("email"));
        return s;
    }
}
