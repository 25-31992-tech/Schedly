package com.scheduler.ui;

import java.awt.Component;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import com.scheduler.model.ClassEntry;
import com.scheduler.model.Day;
import com.scheduler.model.Student;
import com.scheduler.model.TimeSlot;
import com.scheduler.model.User;

/**
 * "My classes" for teachers and students (REQ-07/08): a weekly grid (time slots down,
 * days across) plus a searchable list. Only the user's own classes are shown:
 * user.isInvolvedIn(...) decides that, differently for Teacher and Student.
 */
public class MyClassesPanel extends ScheduleViewPanel {

    private static final long serialVersionUID = 1L;
    private static final Set<Day> WEEKDAYS = EnumSet.range(Day.MON, Day.SAT); // Sunday only if used

    /** One cell of the week grid. toString() is the plain text used by Export CSV. */
    record Cell(List<ClassEntry> classes, boolean forStudent) {
        String line2(ClassEntry c) {
            if (c.getRoom() == null) {
                return "Online";
            }
            return c.getRoom().getRoomCode() + (c.getClassType() == com.scheduler.model.ClassType.LABORATORY ? " (Lab)" : "");
        }

        String line3(ClassEntry c) {
            return forStudent ? c.getTeacher().getDisplayName() : c.getSection().getName();
        }

        String html() {
            return "<html>" + classes.stream()
                    .map(c -> "<b>" + c.getSubject().getCode() + "</b><br>" + line3(c) + "<br>" + line2(c))
                    .collect(Collectors.joining("<br><br>")) + "</html>";
        }

        @Override
        public String toString() {
            return classes.stream().map(c -> c.getSubject().getCode() + " / " + line2(c) + " / " + line3(c))
                    .collect(Collectors.joining("; "));
        }
    }

    private final DefaultTableModel gridModel = new DefaultTableModel() {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable grid = new JTable(gridModel);
    private final JTabbedPane tabs = new JTabbedPane();
    private transient List<ClassEntry> mine = new ArrayList<>();

    public MyClassesPanel(User user) {
        super(user);
        initialize();
    }

    @Override
    protected String getTitle() {
        return "My classes";
    }

    @Override
    protected String[] getColumns() {
        return new String[] {"Day", "Time", "Subject", "Type", "Section", "Teacher", "Room"};
    }

    @Override
    protected String getEmptyMessage() {
        return "No classes assigned to you yet.";
    }

    @Override
    protected List<Object[]> loadRows() throws SQLException {
        mine = loadClasses().stream().filter(user::isInvolvedIn).toList(); // already sorted by day and time
        List<Object[]> rows = new ArrayList<>();
        for (ClassEntry c : mine) {
            rows.add(new Object[] {c.getDay(), c.getTimeSlot(), c.getSubject().getCode() + " - " + c.getSubject().getName(),
                    c.getClassType(), c.getSection().getName(), c.getTeacher().getDisplayName(),
                    c.getRoom() == null ? "Online" : c.getRoom().getRoomCode()});
        }
        long subjects = mine.stream().map(c -> c.getSubject().getId()).distinct().count();
        long sections = mine.stream().map(c -> c.getSection().getId()).distinct().count();
        setSubtitle(mine.size() + (mine.size() == 1 ? " class meeting" : " class meetings") + " a week · "
                + subjects + (subjects == 1 ? " subject" : " subjects") + " · "
                + sections + (sections == 1 ? " section" : " sections"));
        return rows;
    }

    @Override
    protected JComponent buildCenter(JScrollPane tableScroll) {
        grid.setRowSelectionAllowed(false);
        BinderCard.style(grid);
        grid.getTableHeader().setReorderingAllowed(false);
        grid.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                    int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, "", false, false, row, column);
                l.setVerticalAlignment(SwingConstants.TOP);
                l.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
                l.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 14, 6, 6));
                l.setText(value instanceof Cell cell ? cell.html() : value == null ? "" : value.toString());
                return l;
            }
        });
        tabs.setBackground(UiTheme.CREAM);
        tabs.addTab("Week view", page(new BinderCard(new JScrollPane(grid))));
        tabs.addTab("List", page(new BinderCard(tableScroll)));
        return tabs;
    }

    /** Puts a card on the page color, with a little space under the tabs. */
    private static JComponent page(JComponent card) {
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout());
        p.setBackground(UiTheme.CREAM);
        p.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));
        p.add(card);
        return p;
    }

    /** Rebuilds the week grid: one row per time slot used, one column per day. */
    @Override
    protected void afterLoad(List<Object[]> rows) {
        Set<Day> days = EnumSet.copyOf(WEEKDAYS);
        mine.forEach(c -> days.add(c.getDay()));

        TreeMap<String, TimeSlot> slots = new TreeMap<>(); // sorted by start, then end time
        for (ClassEntry c : mine) {
            TimeSlot s = c.getTimeSlot();
            slots.put(s.getStartTime() + "-" + s.getEndTime() + "#" + s.getId(), s);
        }

        List<String> columns = new ArrayList<>();
        columns.add("Time");
        days.forEach(d -> columns.add(java.time.DayOfWeek.of(d.ordinal() + 1)
                .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH))); // Monday, Tuesday...
        boolean forStudent = user instanceof Student;

        List<Object[]> gridRows = new ArrayList<>();
        List<Integer> heights = new ArrayList<>();
        for (TimeSlot slot : slots.values()) {
            Object[] row = new Object[columns.size()];
            row[0] = slot;
            int most = 1;
            int col = 1;
            for (Day d : days) {
                List<ClassEntry> here = mine.stream()
                        .filter(c -> c.getDay() == d && c.getTimeSlot().getId() == slot.getId())
                        .sorted(Comparator.comparing(c -> c.getSubject().getCode())).toList();
                row[col++] = here.isEmpty() ? null : new Cell(here, forStudent);
                most = Math.max(most, here.size());
            }
            gridRows.add(row);
            heights.add(most * 96 + 16); // room for long teacher names that wrap
        }
        gridModel.setDataVector(gridRows.toArray(new Object[0][]), columns.toArray());
        for (int r = 0; r < heights.size(); r++) {
            grid.setRowHeight(r, heights.get(r));
        }
        grid.getColumnModel().getColumn(0).setPreferredWidth(150);
    }

    /** Export and Print use whichever tab is showing. */
    @Override
    protected JTable getOutputTable() {
        return tabs.getSelectedIndex() == 0 ? grid : table;
    }

    /** Searching only makes sense in the list, so jump there when the user types. */
    @Override
    protected void onSearchChanged(String text) {
        if (!text.isEmpty() && tabs.getTabCount() > 1) {
            tabs.setSelectedIndex(1);
        }
    }
}
