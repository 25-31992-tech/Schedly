package com.scheduler.model;

/** Days for the weekly class schedule, Monday to Sunday. Stored as text: MON, TUE, ... SUN */
public enum Day {
    MON("Mon"), TUE("Tue"), WED("Wed"), THU("Thu"), FRI("Fri"), SAT("Sat"), SUN("Sun");

    private final String label;

    Day(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
