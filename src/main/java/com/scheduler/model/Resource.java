package com.scheduler.model;

/**
 * ABSTRACTION: a Resource is anything that can be "booked" at a time slot and so
 * can be double-booked: a Person (teacher/proctor) or a Room. The conflict checker
 * treats both the same way and only asks for getDisplayName() and getResourceType()
 * to build its warning message.
 */
public abstract class Resource {

    private int id;

    protected Resource() { }

    protected Resource(int id) {
        this.id = id;
    }

    /** e.g. "Ms. Eliza Batumbakal" or "RM 002". */
    public abstract String getDisplayName();

    /** e.g. "Teacher" or "Room". Used in messages like "Room RM 002 is already...". */
    public abstract String getResourceType();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    /** Two resources are "the same" if they are the same kind and have the same id. */
    public boolean isSameAs(Resource other) {
        return other != null && getClass() == other.getClass() && id == other.id;
    }

    @Override
    public String toString() {
        return getDisplayName(); // dropdowns (JComboBox) show this text
    }
}
