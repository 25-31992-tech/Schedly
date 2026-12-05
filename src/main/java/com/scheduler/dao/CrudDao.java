package com.scheduler.dao;

import java.sql.SQLException;
import java.util.List;


public interface CrudDao<T> {

    List<T> findAll() throws SQLException;

    void insert(T item) throws SQLException;

    void update(T item) throws SQLException;

    void delete(int id) throws SQLException;
}
