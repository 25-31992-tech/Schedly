package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import com.github.lgooddatepicker.components.DatePicker;
import com.scheduler.dao.CrudDao;
import com.scheduler.dao.ExamDAO;
import com.scheduler.dao.PersonDAO;
import com.scheduler.dao.RoomDAO;
import com.scheduler.dao.SectionDAO;
import com.scheduler.dao.SubjectDAO;
import com.scheduler.dao.TimeSlotDAO;
import com.scheduler.logic.ConflictChecker;
import com.scheduler.logic.GenerationResult;
import com.scheduler.logic.RandomExamScheduler;
import com.scheduler.logic.ScheduleConflictException;
import com.scheduler.logic.SchedulingStrategy;
import com.scheduler.logic.Validator;
import com.scheduler.model.ExamEntry;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.Section;
import com.scheduler.model.Subject;
import com.scheduler.model.TimeSlot;

/**
 * Exam schedule. Step 1: add exams (subject + section + date); they start as TBA.
 * Step 2: pick a date and click Generate: the SchedulingStrategy fills in proctor,
 * room and time. Exams that can't be placed stay TBA with the reason.
 * Any exam can also be edited by hand; ConflictChecker guards every save.
 */
public class ExamSchedulePanel extends CrudPanel<ExamEntry> {

    private static final long serialVersionUID = 1L;
    private static final String TBA = "TBA";
    private static final DateTimeFormatter SHOW_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private final transient ExamDAO dao = new ExamDAO();
    private final transient SubjectDAO subjectDao = new SubjectDAO();
    private final transient SectionDAO sectionDao = new SectionDAO();
    private final transient PersonDAO personDao = new PersonDAO();
    private final transient RoomDAO roomDao = new RoomDAO();
    private final transient TimeSlotDAO slotDao = new TimeSlotDAO();
    /** The screen only knows the interface: swap in another generator here. */
    private final transient SchedulingStrategy generator = new RandomExamScheduler();

    private final DefaultComboBoxModel<Subject> subjects = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Section> sections = new DefaultComboBoxModel<>();
    /** These three hold "TBA" (a String) first, then the real choices. */
    private final DefaultComboBoxModel<Object> proctors = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Object> rooms = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Object> slots = new DefaultComboBoxModel<>();
    private final JComboBox<Subject> subjectBox = new JComboBox<>(subjects);
    private final JComboBox<Section> sectionBox = new JComboBox<>(sections);
    private final DatePicker examDate = new DatePicker();
    private final JComboBox<Object> proctorBox = new JComboBox<>(proctors);
    private final JComboBox<Object> roomBox = new JComboBox<>(rooms);
    private final JComboBox<Object> slotBox = new JComboBox<>(slots);
    private final DatePicker generateDate = new DatePicker();
    private JLabel subjectError;
    private JLabel sectionError;
    private JLabel dateError;
    private JLabel assignError;

    /** During CSV import: exams already on the board (DB + accepted rows). */
    private final transient List<ExamEntry> csvTaken = new java.util.ArrayList<>();

    public ExamSchedulePanel() {
        generateDate.setDateToToday();
        initialize();
    }

    @Override protected String getTitle() { return "Exam schedule"; }
    @Override protected String getItemName() { return "exam"; }
    @Override protected CrudDao<ExamEntry> getDao() { return dao; }
    @Override protected boolean hasExportAndPrint() { return true; }
    @Override protected int getId(ExamEntry e) { return e.getId(); }

    @Override
    protected String[] getColumnNames() {
        return new String[] {"Subject", "Section", "Proctor", "Room", "Time", "Date", "Status"};
    }

    @Override
    protected Object[] toRow(ExamEntry e) {
        boolean tba = e.isTba();
        return new Object[] {e.getSubject().getCode(), e.getSection().getName(),
                tba ? TBA : e.getProctor().getDisplayName(), tba ? TBA : e.getRoom().getRoomCode(),
                tba ? TBA : e.getTimeSlot().toString(), new DateCell(e.getExamDate()), tba ? "TBA" : "Scheduled"};
    }

    // ---------- Toolbar: date + Generate ----------

    @Override
    protected JComponent buildToolbarExtras() {
        JButton generate = UiTheme.primary(new JButton("Generate schedule"));
        generate.addActionListener(e -> generateFor(generateDate.getDate()));
        generate.setPreferredSize(new java.awt.Dimension(generate.getPreferredSize().width + 8, 44));
        // two toolbar items: the date (with its label) and the button, centered on the search line
        JPanel items = new JPanel();
        items.add(new UiTheme.Labeled("Fill in TBA exams on", generateDate));
        items.add(generate);
        return items;
    }

    private void generateFor(LocalDate date) {
        if (date == null) {
            JOptionPane.showMessageDialog(this, "Pick a date first.");
            return;
        }
        refresh(); // latest teachers, rooms, slots and exams
        try {
            List<ExamEntry> all = getDao().findAll();
            List<ExamEntry> tba = all.stream().filter(e -> e.getExamDate().equals(date) && e.isTba()).toList();
            if (tba.isEmpty()) {
                JOptionPane.showMessageDialog(this, "There are no TBA exams on " + date.format(SHOW_DATE)
                        + ".\nAdd exams for that date first (Add exam), or pick another date.");
                return;
            }
            List<ExamEntry> fixed = all.stream().filter(e -> e.getExamDate().equals(date) && !e.isTba()).toList();
            GenerationResult result = generator.schedule(tba, fixed, itemsOf(proctors, Person.class),
                    itemsOf(rooms, Room.class), itemsOf(slots, TimeSlot.class));
            for (ExamEntry placed : result.placed()) {
                getDao().update(placed);
            }
            refresh();
            showResult(date, tba.size(), result);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not generate: " + e.getMessage(), "Database error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /** The real choices in a dropdown (skipping "TBA"). */
    private static <T> List<T> itemsOf(DefaultComboBoxModel<Object> model, Class<T> type) {
        List<T> list = new java.util.ArrayList<>();
        for (int i = 0; i < model.getSize(); i++) {
            if (type.isInstance(model.getElementAt(i))) {
                list.add(type.cast(model.getElementAt(i)));
            }
        }
        return list;
    }

    private void showResult(LocalDate date, int total, GenerationResult result) {
        StringBuilder msg = new StringBuilder("Scheduled " + result.placed().size() + " of " + total
                + " exams on " + date.format(SHOW_DATE) + ".");
        if (!result.allPlaced()) {
            msg.append("\n\nStill TBA:\n");
            result.failed().forEach(f -> msg.append("• ").append(f.exam().getSubject().getCode()).append(", ")
                    .append(f.exam().getSection().getName()).append(": ").append(f.reason()).append(".\n"));
            msg.append("\nEdit them by hand, or add rooms / time slots and generate again.");
        }
        JOptionPane.showMessageDialog(this, msg.toString(), "Exam schedule generated",
                result.allPlaced() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
    }

    // ---------- Form ----------

    @Override
    protected void loadLookups() throws SQLException {
        reload(subjects, subjectBox, subjectDao.findAll());
        reload(sections, sectionBox, sectionDao.findAll());
        reloadWithTba(proctors, proctorBox, personDao.findAll());
        reloadWithTba(rooms, roomBox, roomDao.findAll());
        reloadWithTba(slots, slotBox, slotDao.findAll());
    }

    private static <T> void reload(DefaultComboBoxModel<T> model, JComboBox<T> box, List<T> items) {
        Object keep = box.getSelectedItem();
        model.removeAllElements();
        items.forEach(model::addElement);
        selectSame(box, keep);
    }

    private static void reloadWithTba(DefaultComboBoxModel<Object> model, JComboBox<Object> box, List<?> items) {
        Object keep = box.getSelectedItem();
        model.removeAllElements();
        model.addElement(TBA);
        items.forEach(model::addElement);
        selectSame(box, keep);
    }

    /** Selects the item with the same id (or "TBA") as the given one. */
    private static void selectSame(JComboBox<?> box, Object wanted) {
        if (wanted == null) {
            return;
        }
        for (int i = 0; i < box.getItemCount(); i++) {
            if (sameItem(box.getItemAt(i), wanted)) {
                box.setSelectedIndex(i);
                return;
            }
        }
    }

    private static boolean sameItem(Object a, Object b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.getClass() != b.getClass()) {
            return false;
        }
        if (a instanceof Subject x) {
            return x.getId() == ((Subject) b).getId();
        }
        if (a instanceof Section x) {
            return x.getId() == ((Section) b).getId();
        }
        if (a instanceof Person x) {
            return x.getId() == ((Person) b).getId();
        }
        if (a instanceof Room x) {
            return x.getId() == ((Room) b).getId();
        }
        if (a instanceof TimeSlot x) {
            return x.getId() == ((TimeSlot) b).getId();
        }
        return a.equals(b); // "TBA"
    }

    @Override
    protected void buildForm() {
        subjectError = addField("Subject", subjectBox);
        sectionError = addField("Section", sectionBox);
        dateError = addField("Exam date", examDate);
        addField("Proctor", proctorBox);
        addField("Room", roomBox);
        assignError = addField("Time slot", slotBox);
        JButton toTba = UiTheme.secondary(new JButton("Set back to TBA"));
        toTba.setBackground(java.awt.Color.WHITE);
        toTba.addActionListener(e -> setAllTba());
        addField(" ", toTba);
    }

    private void setAllTba() {
        proctorBox.setSelectedItem(TBA);
        roomBox.setSelectedItem(TBA);
        slotBox.setSelectedItem(TBA);
    }

    @Override
    protected void fillForm(ExamEntry e) {
        selectSame(subjectBox, e.getSubject());
        selectSame(sectionBox, e.getSection());
        examDate.setDate(e.getExamDate());
        if (e.isTba()) {
            setAllTba();
        } else {
            selectSame(proctorBox, e.getProctor());
            selectSame(roomBox, e.getRoom());
            selectSame(slotBox, e.getTimeSlot());
        }
    }

    @Override
    protected void clearFormFields() {
        subjectBox.setSelectedIndex(subjectBox.getItemCount() > 0 ? 0 : -1);
        sectionBox.setSelectedIndex(sectionBox.getItemCount() > 0 ? 0 : -1);
        examDate.setDate(generateDate.getDate()); // new exams default to the date being worked on
        setAllTba();
    }

    @Override
    protected ExamEntry readForm(int id) {
        boolean ok = showError(subjectBox, subjectError, subjectBox.getItemCount() == 0
                ? "Add subjects first." : Validator.requireSelection(subjectBox.getSelectedItem(), "Subject"));
        ok &= showError(sectionBox, sectionError, sectionBox.getItemCount() == 0
                ? "Add sections first." : Validator.requireSelection(sectionBox.getSelectedItem(), "Section"));
        ok &= showError(examDate, dateError, examDate.getDate() == null ? "Please choose the exam date." : null);

        Object p = proctorBox.getSelectedItem();
        Object r = roomBox.getSelectedItem();
        Object t = slotBox.getSelectedItem();
        int tbaCount = (TBA.equals(p) ? 1 : 0) + (TBA.equals(r) ? 1 : 0) + (TBA.equals(t) ? 1 : 0);
        ok &= showError(slotBox, assignError, tbaCount == 1 || tbaCount == 2
                ? "Set proctor, room and time together, or leave all three as TBA." : null);
        if (!ok) {
            return null;
        }
        ExamEntry exam = tbaCount == 3
                ? new ExamEntry(id, (Subject) subjectBox.getSelectedItem(), (Section) sectionBox.getSelectedItem(),
                        null, null, examDate.getDate(), null)
                : new ExamEntry(id, (Subject) subjectBox.getSelectedItem(), (Section) sectionBox.getSelectedItem(),
                        (Person) p, (Room) r, examDate.getDate(), (TimeSlot) t);
        try {
            ConflictChecker.check(exam, getDao().findAll());
        } catch (ScheduleConflictException e) {
            showFormAlert(e.getMessage());
            return null;
        } catch (SQLException e) {
            showFormAlert("Could not check for conflicts: " + e.getMessage());
            return null;
        }
        return exam;
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Subject code", "Section", "Exam date", "Proctor", "Room", "Start time", "End time"};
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

    /** Proctor, room and times may all be blank: the exam is then imported as TBA. */
    @Override
    protected ExamEntry parseCsvRow(String[] v) {
        Subject subject = find(subjects, s -> s.getCode().equalsIgnoreCase(v[0].replace(" ", "")),
                "No subject with code \"" + v[0] + "\". Add it first.");
        Section section = find(sections, s -> s.getName().equalsIgnoreCase(v[1].replaceAll("\\s+", " ")),
                "No section named \"" + v[1] + "\". Add it first.");
        failIf(Validator.validateDate(v[2], "Exam date"));
        LocalDate date = Validator.parseDate(v[2]);

        int blanks = 0;
        for (int i = 3; i <= 6; i++) {
            blanks += v[i].isEmpty() ? 1 : 0;
        }
        if (blanks == 4) {
            return new ExamEntry(0, subject, section, null, null, date, null); // TBA
        }
        if (blanks > 0) {
            throw new IllegalArgumentException("Fill in proctor, room, start and end time together, "
                    + "or leave all four blank for TBA.");
        }
        String name = v[3].replaceAll("\\s+", " ");
        Person proctor = (Person) findIn(proctors, o -> o instanceof Person x
                && (x.getFullName().equalsIgnoreCase(name) || x.getDisplayName().equalsIgnoreCase(name)),
                "No teacher named \"" + v[3] + "\". Add them in People first.");
        String code = v[4].replaceAll("\\s+", " ");
        Room room = (Room) findIn(rooms, o -> o instanceof Room x && x.getRoomCode().equalsIgnoreCase(code),
                "No room \"" + v[4] + "\". Add it first.");
        failIf(Validator.validateTimeRange(v[5], v[6]));
        LocalTime start = Validator.parseTime(v[5]);
        LocalTime end = Validator.parseTime(v[6]);
        TimeSlot slot = (TimeSlot) findIn(slots, o -> o instanceof TimeSlot x
                && x.getStartTime().equals(start) && x.getEndTime().equals(end),
                "No time slot " + v[5] + " - " + v[6] + ". Add it in Time slots first.");

        ExamEntry exam = new ExamEntry(0, subject, section, proctor, room, date, slot);
        try {
            ConflictChecker.check(exam, csvTaken);
        } catch (ScheduleConflictException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        csvTaken.add(exam);
        return exam;
    }

    private static <T> T find(DefaultComboBoxModel<T> model, Predicate<T> match, String error) {
        for (int i = 0; i < model.getSize(); i++) {
            if (match.test(model.getElementAt(i))) {
                return model.getElementAt(i);
            }
        }
        throw new IllegalArgumentException(error);
    }

    private static Object findIn(DefaultComboBoxModel<Object> model, Predicate<Object> match, String error) {
        return find(model, match, error);
    }

    /** Shows "Dec 15, 2026" but sorts by the real date. */
    private record DateCell(LocalDate date) implements Comparable<DateCell> {
        @Override
        public int compareTo(DateCell o) {
            return date.compareTo(o.date);
        }

        @Override
        public String toString() {
            return date.format(SHOW_DATE);
        }
    }
}
