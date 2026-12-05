package com.scheduler.ui;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javax.swing.JLabel;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.TimeSlotDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.TimeSlot;

/**
 * The menu of time blocks classes and exams pick from. Accepts "7:00 AM", "7AM" or "07:00".
 * Slots MAY overlap (7:00-8:30 and 7:00-10:00 can both exist, for subjects of different
 * lengths). Double-booking is still prevented when a class or exam is saved: ConflictChecker
 * compares the actual times, not just the slot ids.
 */
public class TimeSlotsPanel extends CrudPanel<TimeSlot> {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("h:mm a");

    private final transient TimeSlotDAO dao = new TimeSlotDAO();
    private final JTextField startField = new JTextField();
    private final JTextField endField = new JTextField();
    private JLabel startError;
    private JLabel endError;

    public TimeSlotsPanel() {
        initialize();
    }

    @Override protected String getTitle() { return "Time slots"; }
    @Override protected String getItemName() { return "time slot"; }
    @Override protected String[] getColumnNames() { return new String[] {"ID", "Start", "End", "Duration"}; }
    @Override protected CrudDao<TimeSlot> getDao() { return dao; }
    @Override protected int getId(TimeSlot t) { return t.getId(); }

    @Override
    protected Object[] toRow(TimeSlot t) {
        return new Object[] {t.getId(), new TimeCell(t.getStartTime()), new TimeCell(t.getEndTime()),
                new DurationCell(t.getDurationMinutes())};
    }

    @Override
    protected void buildForm() {
        startError = addField("Start time (e.g. 7:00 AM)", startField);
        endError = addField("End time (e.g. 10:00 AM)", endField);
    }

    @Override
    protected void fillForm(TimeSlot t) {
        startField.setText(t.getStartTime().format(SHOW));
        endField.setText(t.getEndTime().format(SHOW));
    }

    @Override
    protected void clearFormFields() {
        startField.setText("");
        endField.setText("");
    }

    @Override
    protected TimeSlot readForm(int id) {
        boolean ok = showError(startField, startError, Validator.validateTime(startField.getText(), "Start time"));
        ok &= showError(endField, endError, Validator.validateTime(endField.getText(), "End time"));
        if (!ok) {
            return null;
        }
        if (!showError(endField, endError, Validator.validateTimeRange(startField.getText(), endField.getText()))) {
            return null;
        }
        return new TimeSlot(id, Validator.parseTime(startField.getText()),
                Validator.parseTime(endField.getText()));
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Start time", "End time"};
    }

    @Override
    protected TimeSlot parseCsvRow(String[] values) {
        failIf(Validator.validateTimeRange(values[0], values[1]));
        return new TimeSlot(0, Validator.parseTime(values[0]), Validator.parseTime(values[1]));
    }

    /** Shows "1 hr 30 min" but sorts by length in minutes. */
    private record DurationCell(long minutes) implements Comparable<DurationCell> {
        @Override
        public int compareTo(DurationCell other) {
            return Long.compare(minutes, other.minutes);
        }

        @Override
        public String toString() {
            long h = minutes / 60;
            long m = minutes % 60;
            return (h > 0 ? h + " hr" + (h > 1 ? "s" : "") : "") + (h > 0 && m > 0 ? " " : "")
                    + (m > 0 ? m + " min" : "");
        }
    }

    /** Shows "7:00 AM" but sorts by real time (so 1:00 PM comes after 10:00 AM). */
    private record TimeCell(LocalTime time) implements Comparable<TimeCell> {
        @Override
        public int compareTo(TimeCell other) {
            return time.compareTo(other.time);
        }

        @Override
        public String toString() {
            return time.format(SHOW);
        }
    }
}
