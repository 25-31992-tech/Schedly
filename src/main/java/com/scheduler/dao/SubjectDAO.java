package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Subject;

public class SubjectDAO implements CrudDao<Subject> {

    @Override
    public List<Subject> findAll() throws SQLException {
        List<Subject> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, code, name, units FROM subjects ORDER BY code");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Subject(rs.getInt("id"), rs.getString("code"), rs.getString("name"),
                        rs.getInt("units")));
            }
        }
        return list;
    }

    @Override
    public void insert(Subject s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO subjects (code, name, units) VALUES (?, ?, ?)")) {
            ps.setString(1, s.getCode());
            ps.setString(2, s.getName());
            ps.setInt(3, s.getUnits());
            ps.executeUpdate();
            s.setId(PersonDAO.lastInsertId(conn));
        }
    }

    @Override
    public void update(Subject s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE subjects SET code = ?, name = ?, units = ? WHERE id = ?")) {
            ps.setString(1, s.getCode());
            ps.setString(2, s.getName());
            ps.setInt(3, s.getUnits());
            ps.setInt(4, s.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM subjects WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
