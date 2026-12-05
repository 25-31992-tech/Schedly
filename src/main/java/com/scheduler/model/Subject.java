package com.scheduler.model;

/** A course, e.g. OOP101 - Object-Oriented Programming, 3 units. */
public class Subject {

    private int id;
    private String code;
    private String name;
    private int units;

    public Subject() { }

    public Subject(int id, String code, String name, int units) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.units = units;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getUnits() { return units; }
    public void setUnits(int units) { this.units = units; }

    @Override
    public String toString() {
        return code + " - " + name;
    }
}
