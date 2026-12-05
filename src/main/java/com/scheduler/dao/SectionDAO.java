package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Section;

/** The student count is COUNTED here, not stored (keeps the database in 3NF). */
public class SectionDAO implements CrudDao<Section> {

    @Override
    public List<Section> findAll() throws SQLException {
        String sql = """
                SELECT sec.id, sec.name, COUNT(st.id) AS student_count
                FROM sections sec
                LEFT JOIN students st ON st.section_id = sec.id
                GROUP BY sec.id, sec.name
                ORDER BY sec.name
                """;
        List<Section> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Section s = new Section(rs.getInt("id"), rs.getString("name"));
                s.setStudentCount(rs.getInt("student_count"));
                list.add(s);
            }
        }
        return list;
    }

    @Override
    public void insert(Section s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO sections (name) VALUES (?)")) {
            ps.setString(1, s.getName());
            ps.executeUpdate();
            s.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(Section s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE sections SET name = ? WHERE id = ?")) {
            ps.setString(1, s.getName());
            ps.setInt(2, s.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM sections WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
