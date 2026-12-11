package com.scheduler.ui;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JPanel;

import com.scheduler.model.ExamEntry;
import com.scheduler.model.Teacher;
import com.scheduler.model.User;

/**
 * Exams for teachers ("My exams" = exams I proctor) and students ("Exam schedule" =
 * my section's exams, TBA ones included). REQ-07/08.
 */
public class MyExamsPanel extends ScheduleViewPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SHOW_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private final JCheckBox upcomingOnly = new JCheckBox("Upcoming only", true);

    public MyExamsPanel(User user) {
        super(user);
        initialize();
    }

    @Override
    protected String getTitle() {
        return user instanceof Teacher ? "My exams" : "Exam schedule";
    }

    @Override
    protected String[] getColumns() {
        return new String[] {"Date", "Day", "Time", "Subject", "Section", "Room", "Proctor", "Status"};
    }

    @Override
    protected String getEmptyMessage() {
        return upcomingOnly.isSelected() ? "No upcoming exams. Untick \"Upcoming only\" to see past ones."
                : "No exams yet.";
    }

    @Override
    protected void buildToolbarExtras(JPanel toolbar) {
        upcomingOnly.addActionListener(e -> refresh());
        toolbar.add(labeled(" ", upcomingOnly));
    }

    @Override
    protected List<Object[]> loadRows() throws SQLException {
        LocalDate today = LocalDate.now();
        List<Object[]> rows = new ArrayList<>();
        int tba = 0;
        List<ExamEntry> exams = new ArrayList<>(loadExams());
        // by date, then time (TBA last on that date)
        exams.sort(Comparator.comparing(ExamEntry::getExamDate)
                .thenComparing(e -> e.isTba() ? LocalTime.MAX : e.getTimeSlot().getStartTime()));
        for (ExamEntry e : exams) {
            if (!user.isInvolvedIn(e) || (upcomingOnly.isSelected() && e.getExamDate().isBefore(today))) {
                continue;
            }
            boolean isTba = e.isTba();
            tba += isTba ? 1 : 0;
            rows.add(new Object[] {new ShowDate(e.getExamDate()), weekday(e.getExamDate()),
                    isTba ? "TBA" : e.getTimeSlot(),
                    e.getSubject().getCode(), e.getSection().getName(),
                    isTba ? "TBA" : e.getRoom().getRoomCode(), isTba ? "TBA" : e.getProctor().getDisplayName(),
                    isTba ? "TBA" : "Scheduled"});
        }
        setSubtitle(rows.size() + (rows.size() == 1 ? " exam" : " exams")
                + (tba > 0 ? " · " + tba + " still TBA (time and room not set yet)" : ""));
        return rows;
    }

    private static String weekday(LocalDate d) {
        String name = d.getDayOfWeek().toString();
        return name.charAt(0) + name.substring(1, 3).toLowerCase();
    }
}
