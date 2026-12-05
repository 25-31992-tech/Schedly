package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Room;

public class RoomDAO implements CrudDao<Room> {

    @Override
    public List<Room> findAll() throws SQLException {
        List<Room> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, code, capacity FROM rooms ORDER BY code");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Room(rs.getInt("id"), rs.getString("code"), rs.getInt("capacity")));
            }
        }
        return list;
    }

    @Override
    public void insert(Room r) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO rooms (code, capacity) VALUES (?, ?)")) {
            ps.setString(1, r.getRoomCode());
            ps.setInt(2, r.getCapacity());
            ps.executeUpdate();
            r.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(Room r) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE rooms SET code = ?, capacity = ? WHERE id = ?")) {
            ps.setString(1, r.getRoomCode());
            ps.setInt(2, r.getCapacity());
            ps.setInt(3, r.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM rooms WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /**
     * Option B: the classes and exams already booked in this room whose section
     * has MORE students than newCapacity. Empty list = safe to save.
     */
    public List<String> findBookingsThatWouldNotFit(int roomId, int newCapacity) throws SQLException {
        String sql = """
                SELECT kind, subject, section, when_text, students FROM (
                    SELECT 'Class' AS kind, sub.code AS subject, sec.name AS section,
                           cs.day AS when_text,
                           (SELECT COUNT(*) FROM students st WHERE st.section_id = sec.id) AS students
                    FROM class_schedules cs
                    JOIN subjects sub ON sub.id = cs.subject_id
                    JOIN sections sec ON sec.id = cs.section_id
                    WHERE cs.room_id = ?
                    UNION ALL
                    SELECT 'Exam', sub.code, sec.name, e.exam_date,
                           (SELECT COUNT(*) FROM students st WHERE st.section_id = sec.id)
                    FROM exams e
                    JOIN subjects sub ON sub.id = e.subject_id
                    JOIN sections sec ON sec.id = e.section_id
                    WHERE e.room_id = ?
                ) WHERE students > ?
                ORDER BY kind, when_text
                """;
        List<String> problems = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomId);
            ps.setInt(2, roomId);
            ps.setInt(3, newCapacity);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    problems.add(rs.getString("kind") + " " + rs.getString("subject") + ", "
                            + rs.getString("section") + " (" + rs.getInt("students") + " students), "
                            + rs.getString("when_text"));
                }
            }
        }
        return problems;
    }
}
