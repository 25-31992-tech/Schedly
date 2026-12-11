package com.scheduler.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.scheduler.model.Person;

/** All SQL for the persons table lives here and nowhere else. */
public class PersonDAO implements CrudDao<Person> {

    @Override
    public List<Person> findAll() throws SQLException {
        String sql = "SELECT id, full_name, title, email FROM persons ORDER BY full_name";
        List<Person> list = new ArrayList<>();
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
    public void insert(Person p) throws SQLException {
        String sql = "INSERT INTO persons (full_name, title, email) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getFullName());
            ps.setString(2, p.getTitle());
            ps.setString(3, p.getEmail());
            ps.executeUpdate();
            p.setId(lastInsertId(conn));
        }
    }

    @Override
    public void update(Person p) throws SQLException {
        String sql = "UPDATE persons SET full_name = ?, title = ?, email = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getFullName());
            ps.setString(2, p.getTitle());
            ps.setString(3, p.getEmail());
            ps.setInt(4, p.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM persons WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /** For sign-up: the teacher with this school email, or null. */
    public Person findByEmail(String email) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, full_name, title, email FROM persons WHERE lower(email) = lower(?)")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Turns one database row into a Person object. */
    private Person map(ResultSet rs) throws SQLException {
        Person p = new Person(rs.getInt("id"), rs.getString("full_name"), rs.getString("title"));
        p.setEmail(rs.getString("email"));
        return p;
    }

    /** The id SQLite just gave the new row (must use the same connection). */
    static int lastInsertId(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT last_insert_rowid()");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
