package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.ExamEntry;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.Section;
import com.scheduler.model.Subject;
import com.scheduler.model.TimeSlot;

public class ExamDAO implements CrudDao<ExamEntry> {

    private static final String SELECT = """
            SELECT e.id, e.exam_date,
                   sub.id AS sub_id, sub.code AS sub_code, sub.name AS sub_name, sub.units AS sub_units,
                   sec.id AS sec_id, sec.name AS sec_name,
                   (SELECT COUNT(*) FROM students st WHERE st.section_id = sec.id) AS sec_count,
                   p.id AS p_id, p.full_name AS p_name, p.title AS p_title,
                   r.id AS r_id, r.code AS r_code, r.capacity AS r_capacity,
                   ts.id AS ts_id, ts.start_time, ts.end_time
            FROM exams e
            JOIN subjects sub ON sub.id = e.subject_id
            JOIN sections sec ON sec.id = e.section_id
            LEFT JOIN persons p ON p.id = e.proctor_id
            LEFT JOIN rooms r ON r.id = e.room_id
            LEFT JOIN time_slots ts ON ts.id = e.time_slot_id
            ORDER BY e.exam_date, ts.start_time IS NULL, ts.start_time, sec.name, sub.code
            """;

    @Override
    public List<ExamEntry> findAll() throws SQLException {
        List<ExamEntry> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    @Override
    public void insert(ExamEntry e) throws SQLException {
        String sql = "INSERT INTO exams (subject_id, section_id, exam_date, proctor_id, room_id, time_slot_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, e);
            ps.executeUpdate();
            e.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(ExamEntry e) throws SQLException {
        String sql = "UPDATE exams SET subject_id = ?, section_id = ?, exam_date = ?, proctor_id = ?, room_id = ?, "
                + "time_slot_id = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, e);
            ps.setInt(7, e.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM exams WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void fill(PreparedStatement ps, ExamEntry e) throws SQLException {
        ps.setInt(1, e.getSubject().getId());
        ps.setInt(2, e.getSection().getId());
        ps.setString(3, e.getExamDate().toString()); // YYYY-MM-DD
        if (e.isTba()) {
            ps.setNull(4, Types.INTEGER);
            ps.setNull(5, Types.INTEGER);
            ps.setNull(6, Types.INTEGER);
        } else {
            ps.setInt(4, e.getProctor().getId());
            ps.setInt(5, e.getRoom().getId());
            ps.setInt(6, e.getTimeSlot().getId());
        }
    }

    private ExamEntry map(ResultSet rs) throws SQLException {
        Subject subject = new Subject(rs.getInt("sub_id"), rs.getString("sub_code"), rs.getString("sub_name"),
                rs.getInt("sub_units"));
        Section section = new Section(rs.getInt("sec_id"), rs.getString("sec_name"));
        section.setStudentCount(rs.getInt("sec_count"));
        Person proctor = rs.getObject("p_id") == null ? null
                : new Person(rs.getInt("p_id"), rs.getString("p_name"), rs.getString("p_title"));
        Room room = rs.getObject("r_id") == null ? null
                : new Room(rs.getInt("r_id"), rs.getString("r_code"), rs.getInt("r_capacity"));
        TimeSlot slot = rs.getObject("ts_id") == null ? null
                : new TimeSlot(rs.getInt("ts_id"), LocalTime.parse(rs.getString("start_time")),
                        LocalTime.parse(rs.getString("end_time")));
        return new ExamEntry(rs.getInt("id"), subject, section, proctor, room,
                LocalDate.parse(rs.getString("exam_date")), slot);
    }
}
