package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.ClassEntry;
import com.scheduler.model.ClassType;
import com.scheduler.model.Day;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.Section;
import com.scheduler.model.Subject;
import com.scheduler.model.TimeSlot;

/** Weekly class meetings, read back as complete ClassEntry objects (subject, section, teacher...). */
public class ClassScheduleDAO implements CrudDao<ClassEntry> {

    private static final String SELECT = """
            SELECT cs.id, cs.day, cs.class_type,
                   sub.id AS sub_id, sub.code AS sub_code, sub.name AS sub_name, sub.units AS sub_units,
                   sec.id AS sec_id, sec.name AS sec_name,
                   (SELECT COUNT(*) FROM students st WHERE st.section_id = sec.id) AS sec_count,
                   p.id AS p_id, p.full_name AS p_name, p.title AS p_title,
                   r.id AS r_id, r.code AS r_code, r.capacity AS r_capacity,
                   ts.id AS ts_id, ts.start_time, ts.end_time
            FROM class_schedules cs
            JOIN subjects sub ON sub.id = cs.subject_id
            JOIN sections sec ON sec.id = cs.section_id
            JOIN persons p ON p.id = cs.teacher_id
            LEFT JOIN rooms r ON r.id = cs.room_id   -- online classes have no room
            JOIN time_slots ts ON ts.id = cs.time_slot_id
            """;

    /** Mon..Sat order, then by start time. */
    private static final String ORDER = """
             ORDER BY sec.name,
                      CASE cs.day WHEN 'MON' THEN 1 WHEN 'TUE' THEN 2 WHEN 'WED' THEN 3
                                  WHEN 'THU' THEN 4 WHEN 'FRI' THEN 5 WHEN 'SAT' THEN 6 ELSE 7 END,
                      ts.start_time
            """;

    @Override
    public List<ClassEntry> findAll() throws SQLException {
        List<ClassEntry> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT + ORDER);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    @Override
    public void insert(ClassEntry c) throws SQLException {
        String sql = "INSERT INTO class_schedules (subject_id, section_id, teacher_id, room_id, day, time_slot_id, "
                + "class_type) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, c);
            ps.executeUpdate();
            c.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(ClassEntry c) throws SQLException {
        String sql = "UPDATE class_schedules SET subject_id = ?, section_id = ?, teacher_id = ?, room_id = ?, "
                + "day = ?, time_slot_id = ?, class_type = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            fill(ps, c);
            ps.setInt(8, c.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM class_schedules WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void fill(PreparedStatement ps, ClassEntry c) throws SQLException {
        ps.setInt(1, c.getSubject().getId());
        ps.setInt(2, c.getSection().getId());
        ps.setInt(3, c.getTeacher().getId());
        if (c.getRoom() != null) {
            ps.setInt(4, c.getRoom().getId());
        } else {
            ps.setNull(4, java.sql.Types.INTEGER); // online class
        }
        ps.setString(5, c.getDay().name());
        ps.setInt(6, c.getTimeSlot().getId());
        ps.setString(7, c.getClassType().name());
    }

    private ClassEntry map(ResultSet rs) throws SQLException {
        Subject subject = new Subject(rs.getInt("sub_id"), rs.getString("sub_code"), rs.getString("sub_name"),
                rs.getInt("sub_units"));
        Section section = new Section(rs.getInt("sec_id"), rs.getString("sec_name"));
        section.setStudentCount(rs.getInt("sec_count"));
        Person teacher = new Person(rs.getInt("p_id"), rs.getString("p_name"), rs.getString("p_title"));
        Room room = rs.getObject("r_id") == null ? null
                : new Room(rs.getInt("r_id"), rs.getString("r_code"), rs.getInt("r_capacity"));
        TimeSlot slot = new TimeSlot(rs.getInt("ts_id"), LocalTime.parse(rs.getString("start_time")),
                LocalTime.parse(rs.getString("end_time")));
        return new ClassEntry(rs.getInt("id"), subject, section, teacher, room, Day.valueOf(rs.getString("day")), slot,
                ClassType.valueOf(rs.getString("class_type")));
    }
}
