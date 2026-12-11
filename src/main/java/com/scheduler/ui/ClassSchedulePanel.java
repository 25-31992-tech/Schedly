package com.scheduler.ui;

import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;

import com.scheduler.dao.ClassScheduleDAO;
import com.scheduler.dao.CrudDao;
import com.scheduler.dao.PersonDAO;
import com.scheduler.dao.RoomDAO;
import com.scheduler.dao.SectionDAO;
import com.scheduler.dao.SubjectDAO;
import com.scheduler.dao.TimeSlotDAO;
import com.scheduler.logic.ConflictChecker;
import com.scheduler.logic.ScheduleConflictException;
import com.scheduler.logic.Validator;
import com.scheduler.model.ClassEntry;
import com.scheduler.model.ClassType;
import com.scheduler.model.Day;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.Section;
import com.scheduler.model.Subject;
import com.scheduler.model.TimeSlot;

/**
 * Weekly class schedule. One row = one meeting (OOP101 on Mon and Wed is two rows).
 * Saving runs ConflictChecker: no teacher, room or section in two places at once,
 * and the room must fit the section. Each meeting has a type (Lecture/Discussion, Online,
 * Laboratory), so a hybrid subject can meet face-to-face one day and online another.
 * Online meetings need no room. The units hint counts lecture/online 1 hour = 1 unit,
 * laboratory 3 hours = 1 unit.
 */
public class ClassSchedulePanel extends CrudPanel<ClassEntry> {

    private static final long serialVersionUID = 1L;
    /** The "no room" choice for online classes. Never saved: it becomes NULL in the database. */
    private static final Room NO_ROOM = new Room(0, "None (online class)", Integer.MAX_VALUE);

    private final transient ClassScheduleDAO dao = new ClassScheduleDAO();
    private final transient SubjectDAO subjectDao = new SubjectDAO();
    private final transient SectionDAO sectionDao = new SectionDAO();
    private final transient PersonDAO personDao = new PersonDAO();
    private final transient RoomDAO roomDao = new RoomDAO();
    private final transient TimeSlotDAO slotDao = new TimeSlotDAO();

    private final DefaultComboBoxModel<Subject> subjects = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Section> sections = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Person> teachers = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Room> rooms = new DefaultComboBoxModel<>();
    /** Every real room. The Room dropdown shows these, or only NO_ROOM for online classes. */
    private transient List<Room> allRooms = new ArrayList<>();
    /** The last real room picked, restored when switching back from Online. */
    private transient Room lastRealRoom;
    private final DefaultComboBoxModel<TimeSlot> slots = new DefaultComboBoxModel<>();
    private final JComboBox<Subject> subjectBox = new JComboBox<>(subjects);
    private final JComboBox<Section> sectionBox = new JComboBox<>(sections);
    private final JComboBox<Person> teacherBox = new JComboBox<>(teachers);
    private final JComboBox<Room> roomBox = new JComboBox<>(rooms);
    private final JComboBox<Day> dayBox = new JComboBox<>(Day.values());
    private final JComboBox<ClassType> typeBox = new JComboBox<>(ClassType.values());
    private final JComboBox<TimeSlot> slotBox = new JComboBox<>(slots);
    private JLabel subjectError;
    private JLabel sectionError;
    private JLabel teacherError;
    private JLabel roomError;
    private JLabel slotError;
    private JLabel unitsHint;

    /** Everything already on the board while a CSV is previewed (DB rows + accepted file rows). */
    private final transient List<ClassEntry> csvTaken = new ArrayList<>();

    public ClassSchedulePanel() {
        initialize();
        // the hint updates as soon as the subject, section or time changes
        subjectBox.addActionListener(e -> updateUnitsHint());
        sectionBox.addActionListener(e -> updateUnitsHint());
        slotBox.addActionListener(e -> updateUnitsHint());
        typeBox.addActionListener(e -> {
            updateRoomChoices(); // Online -> no room; Lecture/Laboratory -> real rooms only
            updateUnitsHint();
        });
        roomBox.addActionListener(e -> {
            if (roomBox.getSelectedItem() instanceof Room r && r != NO_ROOM) {
                lastRealRoom = r;
            }
        });
    }

    @Override protected String getTitle() { return "Class schedule"; }
    @Override protected String getItemName() { return "class"; }
    @Override protected CrudDao<ClassEntry> getDao() { return dao; }
    @Override protected boolean hasExportAndPrint() { return true; }
    @Override protected int getId(ClassEntry c) { return c.getId(); }

    @Override
    protected String[] getColumnNames() {
        return new String[] {"Subject", "Type", "Units", "Section", "Teacher", "Room", "Day", "Time"};
    }

    @Override
    protected Object[] toRow(ClassEntry c) {
        // Day and SlotCell sort in real order (Mon before Tue, 7:00 before 10:00), not alphabetically
        return new Object[] {c.getSubject().getCode(), c.getClassType(), c.getSubject().getUnits(),
                c.getSection().getName(), c.getTeacher().getDisplayName(),
                c.getRoom() == null ? "Online" : c.getRoom().getRoomCode(), c.getDay(), new SlotCell(c.getTimeSlot())};
    }

    /** Dropdown choices come from the other screens, so reload them every time. */
    @Override
    protected void loadLookups() throws SQLException {
        reload(subjects, subjectBox, subjectDao.findAll(), Subject::getId);
        reload(sections, sectionBox, sectionDao.findAll(), Section::getId);
        reload(teachers, teacherBox, personDao.findAll(), Person::getId);
        allRooms = roomDao.findAll();
        updateRoomChoices();
        reload(slots, slotBox, slotDao.findAll(), TimeSlot::getId);
    }

    /** Refills a dropdown but keeps the same choice selected (matched by id). */
    private static <T> void reload(DefaultComboBoxModel<T> model, JComboBox<T> box, List<T> items,
                                   ToIntFunction<T> id) {
        @SuppressWarnings("unchecked")
        T keep = (T) box.getSelectedItem();
        model.removeAllElements();
        items.forEach(model::addElement);
        if (keep != null) {
            select(box, id.applyAsInt(keep), id);
        }
    }

    private static <T> void select(JComboBox<T> box, int wantedId, ToIntFunction<T> id) {
        for (int i = 0; i < box.getItemCount(); i++) {
            if (id.applyAsInt(box.getItemAt(i)) == wantedId) {
                box.setSelectedIndex(i);
                return;
            }
        }
    }

    @Override
    protected void buildForm() {
        subjectError = addField("Subject", subjectBox);
        sectionError = addField("Section", sectionBox);
        teacherError = addField("Teacher", teacherBox);
        addField("Type of class", typeBox);
        roomError = addField("Room", roomBox);
        addField("Day", dayBox);
        slotError = addField("Time slot", slotBox);
        unitsHint = addInfoLine();
    }

    /**
     * THE RULE: an Online class has no room (the box is locked to "None");
     * a Lecture/Discussion or Laboratory class must use a real room.
     */
    private void updateRoomChoices() {
        ClassType type = (ClassType) typeBox.getSelectedItem();
        Room keep = lastRealRoom;
        rooms.removeAllElements();
        if (type != null && !type.needsRoom()) {
            rooms.addElement(NO_ROOM);
            roomBox.setEnabled(false);
            return;
        }
        allRooms.forEach(rooms::addElement);
        roomBox.setEnabled(!allRooms.isEmpty());
        if (keep != null) {
            select(roomBox, keep.getId(), Room::getId);
        }
        if (roomBox.getSelectedIndex() < 0 && rooms.getSize() > 0) {
            roomBox.setSelectedIndex(0);
        }
    }

    @Override
    protected void fillForm(ClassEntry c) {
        select(subjectBox, c.getSubject().getId(), Subject::getId);
        select(sectionBox, c.getSection().getId(), Section::getId);
        select(teacherBox, c.getTeacher().getId(), Person::getId);
        typeBox.setSelectedItem(c.getClassType()); // first: it decides which rooms are listed
        if (c.getRoom() != null) {
            lastRealRoom = c.getRoom();
            select(roomBox, c.getRoom().getId(), Room::getId);
        }
        dayBox.setSelectedItem(c.getDay());
        select(slotBox, c.getTimeSlot().getId(), TimeSlot::getId);
        updateUnitsHint();
    }

    @Override
    protected void clearFormFields() {
        for (JComboBox<?> box : List.of(subjectBox, sectionBox, teacherBox, slotBox)) {
            box.setSelectedIndex(box.getItemCount() > 0 ? 0 : -1);
        }
        lastRealRoom = null;
        dayBox.setSelectedIndex(0);
        typeBox.setSelectedItem(ClassType.LECTURE);
        updateRoomChoices(); // lecture: first real room
        updateUnitsHint();
    }

    @Override
    protected ClassEntry readForm(int id) {
        boolean ok = showError(subjectBox, subjectError, needs(subjectBox, "Subject", "Subjects & sections"));
        ok &= showError(sectionBox, sectionError, needs(sectionBox, "Section", "Subjects & sections"));
        ok &= showError(teacherBox, teacherError, needs(teacherBox, "Teacher", "People"));
        ok &= showError(roomBox, roomError, roomProblem((ClassType) typeBox.getSelectedItem(),
                (Room) roomBox.getSelectedItem()));
        ok &= showError(slotBox, slotError, needs(slotBox, "Time slot", "Time slots"));
        if (!ok) {
            return null;
        }
        Room room = roomBox.getSelectedItem() == NO_ROOM ? null : (Room) roomBox.getSelectedItem();
        ClassEntry entry = new ClassEntry(id, (Subject) subjectBox.getSelectedItem(),
                (Section) sectionBox.getSelectedItem(), (Person) teacherBox.getSelectedItem(),
                room, (Day) dayBox.getSelectedItem(),
                (TimeSlot) slotBox.getSelectedItem(), (ClassType) typeBox.getSelectedItem());
        try {
            ConflictChecker.check(entry, getDao().findAll()); // compares against the latest saved schedule
        } catch (ScheduleConflictException e) {
            showFormAlert(e.getMessage());
            return null;
        } catch (SQLException e) {
            showFormAlert("Could not check for conflicts: " + e.getMessage());
            return null;
        }
        return entry;
    }

    /** Lecture and laboratory classes need a real room; online classes must have none. */
    private String roomProblem(ClassType type, Room room) {
        if (type != null && !type.needsRoom()) {
            return room == null || room == NO_ROOM ? null
                    : "Online classes don't use a room. Leave the room blank.";
        }
        if (room == null || room == NO_ROOM) {
            return allRooms.isEmpty() ? "Add rooms first (Rooms screen)."
                    : type + " classes need a room.";
        }
        return null;
    }

    private static String needs(JComboBox<?> box, String field, String screen) {
        return box.getItemCount() == 0 ? "Add one in " + screen + " first."
                : Validator.requireSelection(box.getSelectedItem(), field);
    }

    // ---------- Units hint ----------

    /** Units already covered per week for this subject + section, not counting the row being edited. */
    private double unitsScheduled(Subject subject, Section section) {
        ClassEntry editing = getEditing();
        try {
            return getDao().findAll().stream()
                    .filter(c -> c.getSubject().getId() == subject.getId()
                            && c.getSection().getId() == section.getId()
                            && (editing == null || c.getId() != editing.getId()))
                    .mapToDouble(ClassEntry::getUnitsCovered)
                    .sum();
        } catch (SQLException e) {
            return 0;
        }
    }

    private void updateUnitsHint() {
        if (unitsHint == null) {
            return;
        }
        Subject subject = (Subject) subjectBox.getSelectedItem();
        Section section = (Section) sectionBox.getSelectedItem();
        TimeSlot slot = (TimeSlot) slotBox.getSelectedItem();
        ClassType type = (ClassType) typeBox.getSelectedItem();
        if (subject == null || section == null || slot == null || type == null) {
            unitsHint.setText(" ");
            return;
        }
        double total = unitsScheduled(subject, section) + type.unitsCovered(slot.getDurationMinutes());
        int target = subject.getUnits();
        unitsHint.setText("<html><div style='width:220px'>" + subject.getCode() + " for " + section.getName()
                + ": " + units(total) + " of " + target + " units covered per week with this meeting"
                + " (lab: 3 hrs = 1 unit).</div></html>");
        unitsHint.setForeground(total > target + 0.001 ? UiTheme.ERROR_RED
                : Math.abs(total - target) < 0.001 ? UiTheme.OK_GREEN : UiTheme.MUTED);
    }

    /** 1.5 -> "1.5", 3.0 -> "3" */
    private static String units(double u) {
        return u == Math.rint(u) ? String.valueOf((long) u) : String.format("%.1f", u);
    }

    /** More hours than the units allow is a warning, not an error. */
    @Override
    protected boolean confirmSave(ClassEntry entry, boolean isNew) {
        double total = unitsScheduled(entry.getSubject(), entry.getSection()) + entry.getUnitsCovered();
        int target = entry.getSubject().getUnits();
        if (total <= target + 0.001) {
            return true;
        }
        return JOptionPane.showConfirmDialog(this,
                entry.getSubject().getCode() + " is " + target + " units, but " + entry.getSection().getName()
                        + " would have " + units(total) + " units of class time per week.\nSave anyway?",
                "More hours than units", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                == JOptionPane.YES_OPTION;
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Subject code", "Section", "Teacher", "Type", "Room", "Day", "Start time", "End time"};
    }

    @Override
    protected void resetCsvImport() {
        csvTaken.clear();
        try {
            csvTaken.addAll(getDao().findAll());
        } catch (SQLException ignored) {
            // the database's UNIQUE rules still catch exact double-bookings
        }
    }

    @Override
    protected ClassEntry parseCsvRow(String[] v) {
        Subject subject = find(subjects, s -> s.getCode().equalsIgnoreCase(v[0].replace(" ", "")),
                "No subject with code \"" + v[0] + "\". Add it first.");
        Section section = find(sections, s -> s.getName().equalsIgnoreCase(v[1].replaceAll("\\s+", " ")),
                "No section named \"" + v[1] + "\". Add it first.");
        String teacherName = v[2].replaceAll("\\s+", " ");
        Person teacher = find(teachers, p -> p.getFullName().equalsIgnoreCase(teacherName)
                || p.getDisplayName().equalsIgnoreCase(teacherName), "No teacher named \"" + v[2] + "\". Add them in People first.");
        ClassType type = ClassType.parse(v[3]);
        if (type == null) {
            throw new IllegalArgumentException("Type must be Lecture/Discussion, Online or Laboratory (got \""
                    + v[3] + "\").");
        }
        Room room = parseRoom(type, v[4]);
        Day day = parseDay(v[5]);
        failIf(Validator.validateTimeRange(v[6], v[7]));
        LocalTime start = Validator.parseTime(v[6]);
        LocalTime end = Validator.parseTime(v[7]);
        TimeSlot slot = find(slots, t -> t.getStartTime().equals(start) && t.getEndTime().equals(end),
                "No time slot " + v[6] + " - " + v[7] + ". Add it in Time slots first.");

        ClassEntry entry = new ClassEntry(0, subject, section, teacher, room, day, slot, type);
        try {
            ConflictChecker.check(entry, csvTaken); // also catches clashes between rows of the same file
        } catch (ScheduleConflictException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        csvTaken.add(entry);
        return entry;
    }

    /** Online classes: Room must be blank (or "Online"/"None"). Lecture/Laboratory: a real room. */
    private Room parseRoom(ClassType type, String text) {
        String t = text.trim();
        boolean blank = t.isEmpty() || t.equalsIgnoreCase("online") || t.equalsIgnoreCase("none");
        if (blank) {
            failIf(roomProblem(type, null));
            return null;
        }
        if (!type.needsRoom()) {
            throw new IllegalArgumentException("Online classes don't use a room. Leave Room blank (got \""
                    + text + "\").");
        }
        String wanted = t.replaceAll("\\s+", " ");
        for (Room r : allRooms) {
            if (r.getRoomCode().equalsIgnoreCase(wanted)) {
                return r;
            }
        }
        throw new IllegalArgumentException("No room \"" + text + "\". Add it first.");
    }

    private static <T> T find(DefaultComboBoxModel<T> model, java.util.function.Predicate<T> match, String error) {
        for (int i = 0; i < model.getSize(); i++) {
            if (match.test(model.getElementAt(i))) {
                return model.getElementAt(i);
            }
        }
        throw new IllegalArgumentException(error);
    }

    /** Accepts Mon, MON, Monday... */
    private static Day parseDay(String text) {
        String t = text.trim().toUpperCase(Locale.ENGLISH);
        if (t.length() >= 3) {
            for (Day d : Day.values()) {
                if (t.startsWith(d.name())) {
                    return d;
                }
            }
        }
        throw new IllegalArgumentException("Day must be Mon, Tue, Wed, Thu, Fri, Sat or Sun (got \"" + text + "\").");
    }

    /** Shows "7:00 AM - 8:30 AM" but sorts by start time. */
    private record SlotCell(TimeSlot slot) implements Comparable<SlotCell> {
        @Override
        public int compareTo(SlotCell o) {
            int c = slot.getStartTime().compareTo(o.slot.getStartTime());
            return c != 0 ? c : slot.getEndTime().compareTo(o.slot.getEndTime());
        }

        @Override
        public String toString() {
            return slot.toString();
        }
    }
}
