package com.scheduler.model;

import java.util.Locale;

/**
 * How ONE class meeting is held. Stored in class_schedules.class_type, so a hybrid
 * subject can meet face-to-face on Monday and online on Wednesday.
 * Units covered per week follow the usual CHED convention:
 * lecture/online 1 hour = 1 unit, laboratory 3 hours = 1 unit.
 */
public enum ClassType {
    LECTURE("Lecture/Discussion", 60, true),
    ONLINE("Online", 60, false),
    LABORATORY("Laboratory", 180, true);

    private final String label;
    private final int minutesPerUnit;
    private final boolean needsRoom;

    ClassType(String label, int minutesPerUnit, boolean needsRoom) {
        this.label = label;
        this.minutesPerUnit = minutesPerUnit;
        this.needsRoom = needsRoom;
    }

    /** How many units a meeting of this length covers, e.g. a 3-hour lab = 1.0 unit. */
    public double unitsCovered(long minutes) {
        return (double) minutes / minutesPerUnit;
    }

    /** Online classes don't use a physical room. */
    public boolean needsRoom() {
        return needsRoom;
    }

    /** For CSV import: accepts Lecture, Discussion, Lec, Online, Lab, Laboratory... Returns null if unknown. */
    public static ClassType parse(String text) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ENGLISH);
        if (t.startsWith("lec") || t.startsWith("disc")) {
            return LECTURE;
        }
        if (t.startsWith("onl")) {
            return ONLINE;
        }
        if (t.startsWith("lab")) {
            return LABORATORY;
        }
        return null;
    }

    @Override
    public String toString() {
        return label;
    }
}
