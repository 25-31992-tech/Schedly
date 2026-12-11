package com.scheduler.ui;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;

import com.github.lgooddatepicker.components.DatePicker;
import com.scheduler.model.ClassEntry;
import com.scheduler.model.Day;
import com.scheduler.model.ExamEntry;
import com.scheduler.model.TimeSlot;
import com.scheduler.model.User;

/**
 * Room assignments for one day (REQ-07/08, room assignment report): which room is used,
 * when, for what, and by whom. Classes come from the weekly schedule (same weekday),
 * exams from that exact date. Online classes are left out because they have no room.
 */
public class RoomAssignmentsPanel extends ScheduleViewPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SHOW_DATE = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy");

    private final DatePicker datePicker = new DatePicker();
    private final JCheckBox onlyMine = new JCheckBox("Only mine", true);

    public RoomAssignmentsPanel(User user) {
        super(user);
        initialize();
    }

    @Override
    protected String getTitle() {
        return "Room assignments";
    }

    @Override
    protected String[] getColumns() {
        return new String[] {"Room", "Time", "What", "Subject", "Section", "Person assigned"};
    }

    @Override
    protected String getReportTitle() {
        return "Room assignments - " + date().format(SHOW_DATE) + (onlyMine.isSelected() ? " - " + user.getDisplayName() : "");
    }

    @Override
    protected String getEmptyMessage() {
        return "No rooms in use on this day" + (onlyMine.isSelected() ? " for you. Untick \"Only mine\" to see all." : ".");
    }

    @Override
    protected void buildToolbarExtras(JPanel toolbar) {
        datePicker.setDateToToday();
        datePicker.addDateChangeListener(e -> refresh());
        onlyMine.addActionListener(e -> refresh());

        JButton prev = new JButton("<");
        prev.setToolTipText("Previous day");
        prev.addActionListener(e -> datePicker.setDate(date().minusDays(1)));
        JButton today = new JButton("Today");
        today.addActionListener(e -> datePicker.setDateToToday());
        JButton next = new JButton(">");
        next.setToolTipText("Next day");
        next.addActionListener(e -> datePicker.setDate(date().plusDays(1)));

        JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
        buttons.add(prev);
        buttons.add(today);
        buttons.add(next);

        toolbar.add(labeled("Date", datePicker));
        toolbar.add(labeled(" ", buttons));
        toolbar.add(labeled(" ", onlyMine));
    }

    /** The chosen date; an empty date picker means today. */
    private LocalDate date() {
        return datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
    }

    @Override
    protected List<Object[]> loadRows() throws SQLException {
        LocalDate d = date();
        Day weekday = Day.values()[d.getDayOfWeek().getValue() - 1]; // MONDAY=1 ... SUNDAY=7
        boolean mineOnly = onlyMine.isSelected();
        List<Object[]> rows = new ArrayList<>();

        for (ClassEntry c : loadClasses()) {
            if (c.getDay() == weekday && c.getRoom() != null && (!mineOnly || user.isInvolvedIn(c))) {
                rows.add(new Object[] {c.getRoom().getRoomCode(), c.getTimeSlot(), "Class (" + c.getClassType() + ")",
                        c.getSubject().getCode(), c.getSection().getName(), c.getTeacher().getDisplayName()});
            }
        }
        for (ExamEntry e : loadExams()) {
            if (!e.isTba() && e.getExamDate().equals(d) && (!mineOnly || user.isInvolvedIn(e))) {
                rows.add(new Object[] {e.getRoom().getRoomCode(), e.getTimeSlot(), "Exam",
                        e.getSubject().getCode(), e.getSection().getName(), e.getProctor().getDisplayName()});
            }
        }
        rows.sort(Comparator.comparing((Object[] r) -> ((TimeSlot) r[1]).getStartTime())
                .thenComparing(r -> r[0].toString()));
        setSubtitle(d.format(SHOW_DATE) + " · " + rows.size() + (rows.size() == 1 ? " booking" : " bookings"));
        return rows;
    }
}
