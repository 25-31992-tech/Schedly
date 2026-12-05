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
                SELECT st.id, st.student_number, st.full_name, sec.id AS section_id, sec.name AS section_name
                FROM students st
                JOIN sections sec ON sec.id = st.section_id
                ORDER BY sec.name, st.full_name
                """;
        List<StudentRecord> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Section section = new Section(rs.getInt("section_id"), rs.getString("section_name"));
                list.add(new StudentRecord(rs.getInt("id"), rs.getString("student_number"),
                        rs.getString("full_name"), section));
            }
        }
        return list;
    }

    @Override
    public void insert(StudentRecord s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO students (student_number, full_name, section_id) VALUES (?, ?, ?)")) {
            ps.setString(1, s.getStudentNo());
            ps.setString(2, s.getFullName());
            ps.setInt(3, s.getSection().getId());
            ps.executeUpdate();
            s.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(StudentRecord s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE students SET student_number = ?, full_name = ?, section_id = ? WHERE id = ?")) {
            ps.setString(1, s.getStudentNo());
            ps.setString(2, s.getFullName());
            ps.setInt(3, s.getSection().getId());
            ps.setInt(4, s.getId());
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
}
