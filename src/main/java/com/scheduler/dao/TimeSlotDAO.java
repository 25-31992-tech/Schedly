package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.logic.Validator;
import com.scheduler.model.TimeSlot;

/** Times are stored as zero-padded "HH:MM" text, e.g. "07:00", "13:30". */
public class TimeSlotDAO implements CrudDao<TimeSlot> {

    @Override
    public List<TimeSlot> findAll() throws SQLException {
        List<TimeSlot> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, start_time, end_time FROM time_slots ORDER BY start_time");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new TimeSlot(rs.getInt("id"),
                        LocalTime.parse(rs.getString("start_time")),
                        LocalTime.parse(rs.getString("end_time"))));
            }
        }
        return list;
    }

    @Override
    public void insert(TimeSlot t) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO time_slots (start_time, end_time) VALUES (?, ?)")) {
            ps.setString(1, Validator.toDbTime(t.getStartTime()));
            ps.setString(2, Validator.toDbTime(t.getEndTime()));
            ps.executeUpdate();
            t.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(TimeSlot t) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE time_slots SET start_time = ?, end_time = ? WHERE id = ?")) {
            ps.setString(1, Validator.toDbTime(t.getStartTime()));
            ps.setString(2, Validator.toDbTime(t.getEndTime()));
            ps.setInt(3, t.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM time_slots WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
