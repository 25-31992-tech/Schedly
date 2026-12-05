package com.scheduler.model;

/** A physical room with a seating capacity. */
public class Room extends Resource {

    private String roomCode;
    private int capacity;

    public Room() { }

    public Room(int id, String roomCode, int capacity) {
        super(id);
        this.roomCode = roomCode;
        this.capacity = capacity;
    }

    @Override
    public String getDisplayName() {
        return roomCode;
    }

    @Override
    public String getResourceType() {
        return "Room";
    }

    /** Used by the exam generator: is this room big enough for the section? */
    public boolean canFit(Section section) {
        return section != null && capacity >= section.getStudentCount();
    }

    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
}
