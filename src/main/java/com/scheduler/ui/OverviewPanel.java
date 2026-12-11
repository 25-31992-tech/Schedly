package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import com.github.lgooddatepicker.components.DatePicker;
import com.scheduler.dao.ClassScheduleDAO;
import com.scheduler.dao.ExamDAO;
import com.scheduler.dao.PersonDAO;
import com.scheduler.dao.RoomDAO;
import com.scheduler.dao.SectionDAO;
import com.scheduler.dao.StudentDAO;
import com.scheduler.dao.SubjectDAO;
import com.scheduler.dao.UserDAO;
import com.scheduler.logic.AuthService;
import com.scheduler.model.ClassEntry;
import com.scheduler.model.Day;
import com.scheduler.model.ExamEntry;
import com.scheduler.model.Role;
import com.scheduler.model.Section;
import com.scheduler.model.User;
import com.scheduler.util.PasswordHasher;

/**
 * The admin's first screen: counts at a glance, things that need attention,
 * and the reports (room assignments, exam schedule, class schedule) with
 * Export CSV and Print. REQ-15, REQ-16.
 */
public class OverviewPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SHOW_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy");
    private static final String ALL = "All sections";
    static final String ROOMS_REPORT = "Room assignments";
    static final String EXAMS_REPORT = "Exam schedule";
    static final String CLASSES_REPORT = "Class schedule";

    /** Everything the screen shows, loaded in one go. */
    protected record Data(int teachers, int students, int rooms, int subjects, List<Section> sections,
                          List<ClassEntry> classes, List<ExamEntry> exams, List<User> users) { }

    private final JPanel cards = new JPanel(new GridLayout(1, 7, 12, 0));
    private final JPanel attention = new JPanel();
    private final JComboBox<String> reportType = new JComboBox<>(new String[] {ROOMS_REPORT, EXAMS_REPORT, CLASSES_REPORT});
    private final DatePicker reportDate = new DatePicker();
    private final DefaultComboBoxModel<Object> sectionModel = new DefaultComboBoxModel<>();
    private final JComboBox<Object> sectionBox = new JComboBox<>(sectionModel);
    private final JLabel reportTitle = new JLabel(" ");
    private final DefaultTableModel reportModel = new DefaultTableModel() {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return TableTools.sortClass(this, column); // dates, times and days sort in real order
        }
    };
    private final JTable reportTable = new JTable(reportModel);
    private transient Data data;

    public OverviewPanel() {
        super(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        reportDate.setDateToToday();

        JLabel heading = new JLabel("Overview");
        heading.setFont(UiTheme.font(UiTheme.Weight.BOLD, 26f));
        attention.setLayout(new BoxLayout(attention, BoxLayout.Y_AXIS));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {heading, cards, sectionTitle("Needs attention"), attention}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            top.add(c);
            top.add(Box.createVerticalStrut(12));
        }
        add(top, BorderLayout.NORTH);
        add(buildReports(), BorderLayout.CENTER);
        refresh();
    }

    private static JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UiTheme.font(UiTheme.Weight.BOLD, 17f));
        return l;
    }

    // ---------- Reports ----------

    private JPanel buildReports() {
        JButton generate = UiTheme.primary(new JButton("Generate"));
        generate.addActionListener(e -> showReport());
        JButton export = UiTheme.secondary(new JButton("Export CSV"));
        export.addActionListener(e -> TableTools.exportCsv(this, reportTable, reportTitle.getText()));
        JButton print = UiTheme.secondary(new JButton("Print"));
        print.addActionListener(e -> TableTools.print(this, reportTable, reportTitle.getText()));
        reportType.addActionListener(e -> showReport());

        generate.setPreferredSize(new java.awt.Dimension(generate.getPreferredSize().width + 16, 44));
        JPanel controls = UiTheme.toolbar(java.util.List.of(new UiTheme.Labeled("Report", reportType),
                new UiTheme.Labeled("Date (blank = all dates)", reportDate), new UiTheme.Labeled("Section", sectionBox),
                generate), java.util.List.of()); // labels on top, controls centered on one line

        reportTable.setRowSorter(TableTools.sorter(reportModel));
        reportTitle.setFont(UiTheme.font(UiTheme.Weight.SEMIBOLD, 14f));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(export);
        actions.add(print);

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = sectionTitle("Reports");
        for (JComponent c : new JComponent[] {title, controls, reportTitle}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            header.add(c);
            header.add(Box.createVerticalStrut(8));
        }

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(header, BorderLayout.NORTH);
        panel.add(new BinderCard(new JScrollPane(reportTable)), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private static JPanel labeled(String label, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(UiTheme.fieldLabel(label), BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    /** Builds the chosen report from the loaded data, filtered by date and section. */
    void showReport() {
        if (data == null) {
            return;
        }
        String type = (String) reportType.getSelectedItem();
        LocalDate date = reportDate.getDate();
        Section section = sectionBox.getSelectedItem() instanceof Section s ? s : null;
        String sectionText = section == null ? "All sections" : section.getName();
        List<Object[]> rows = new ArrayList<>();
        String[] columns;

        if (ROOMS_REPORT.equals(type)) {
            if (date == null) {
                date = LocalDate.now();
                reportDate.setDate(date); // room assignments are always for one day
            }
            LocalDate d = date;
            Day weekday = toDay(d.getDayOfWeek());
            columns = new String[] {"Room", "Time", "Type", "Subject", "Section", "Person assigned"};
            for (ClassEntry c : data.classes()) {
                if (c.getDay() == weekday && c.getRoom() != null && matches(section, c.getSection())) {
                    rows.add(new Object[] {c.getRoom().getRoomCode(), c.getTimeSlot(), "Class (" + c.getClassType() + ")",
                            c.getSubject().getCode(), c.getSection().getName(), c.getTeacher().getDisplayName()});
                }
            }
            for (ExamEntry e : data.exams()) {
                if (!e.isTba() && e.getExamDate().equals(d) && matches(section, e.getSection())) {
                    rows.add(new Object[] {e.getRoom().getRoomCode(), e.getTimeSlot(), "Exam",
                            e.getSubject().getCode(), e.getSection().getName(), e.getProctor().getDisplayName()});
                }
            }
            rows.sort(Comparator.comparing((Object[] r) -> r[0].toString())
                    .thenComparing(r -> ((com.scheduler.model.TimeSlot) r[1]).getStartTime()));
            reportTitle.setText("Room Assignment Report | " + d.format(SHOW_DATE) + " (" + weekday + ") | " + sectionText);
        } else if (EXAMS_REPORT.equals(type)) {
            columns = new String[] {"Date", "Time", "Subject", "Section", "Room", "Proctor", "Status"};
            for (ExamEntry e : data.exams()) {
                if ((date == null || e.getExamDate().equals(date)) && matches(section, e.getSection())) {
                    rows.add(new Object[] {new ShowDate(e.getExamDate()), e.isTba() ? "TBA" : e.getTimeSlot(),
                            e.getSubject().getCode(), e.getSection().getName(),
                            e.isTba() ? "TBA" : e.getRoom().getRoomCode(),
                            e.isTba() ? "TBA" : e.getProctor().getDisplayName(), e.isTba() ? "TBA" : "Scheduled"});
                }
            }
            reportTitle.setText("Exam Schedule Report | " + (date == null ? "All dates" : date.format(SHOW_DATE))
                    + " | " + sectionText);
        } else {
            columns = new String[] {"Day", "Time", "Subject", "Type", "Section", "Teacher", "Room"};
            for (ClassEntry c : data.classes()) {
                if (matches(section, c.getSection())) {
                    rows.add(new Object[] {c.getDay(), c.getTimeSlot(), c.getSubject().getCode(), c.getClassType(),
                            c.getSection().getName(), c.getTeacher().getDisplayName(),
                            c.getRoom() == null ? "Online" : c.getRoom().getRoomCode()});
                }
            }
            reportTitle.setText("Weekly Class Schedule Report | " + sectionText);
        }

        reportModel.setDataVector(rows.toArray(new Object[0][]), columns);
        reportTable.setRowSorter(TableTools.sorter(reportModel));
        reportTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        reportTable.revalidate(); // new columns: let them fill the width again
        reportTable.doLayout();
        if (rows.isEmpty()) {
            reportTitle.setText(reportTitle.getText() + "  (nothing to show)");
        }
    }

    private static boolean matches(Section filter, Section s) {
        return filter == null || filter.getId() == s.getId();
    }

    private static Day toDay(DayOfWeek d) {
        return Day.values()[d.getValue() - 1]; // MONDAY=1 ... SUNDAY=7, same order as Day
    }

    // ---------- Loading ----------

    /** Reads everything from the database. Overridden in tests. */
    protected Data loadData() throws SQLException {
        return new Data(new PersonDAO().findAll().size(), new StudentDAO().findAll().size(),
                new RoomDAO().findAll().size(), new SubjectDAO().findAll().size(), new SectionDAO().findAll(),
                new ClassScheduleDAO().findAll(), new ExamDAO().findAll(), new UserDAO().findAll());
    }

    @Override
    public final void refresh() {
        try {
            data = loadData();
        } catch (SQLException e) {
            attention.removeAll();
            attention.add(alert("Could not load data: " + e.getMessage(), UiTheme.ERROR_RED));
            revalidate();
            return;
        }
        Object keep = sectionBox.getSelectedItem();
        sectionModel.removeAllElements();
        sectionModel.addElement(ALL);
        data.sections().forEach(sectionModel::addElement);
        if (keep instanceof Section k) {
            for (int i = 0; i < sectionModel.getSize(); i++) {
                if (sectionModel.getElementAt(i) instanceof Section s && s.getId() == k.getId()) {
                    sectionBox.setSelectedIndex(i);
                }
            }
        }
        fillCards();
        fillAttention();
        showReport();
        revalidate();
        repaint();
    }

    private void fillCards() {
        long tba = data.exams().stream().filter(ExamEntry::isTba).count();
        cards.removeAll();
        cards.add(card("Teachers", data.teachers()));
        cards.add(card("Students", data.students()));
        cards.add(card("Rooms", data.rooms()));
        cards.add(card("Subjects", data.subjects()));
        cards.add(card("Classes / week", data.classes().size()));
        cards.add(card("Exams scheduled", data.exams().size() - tba));
        cards.add(card("Exams TBA", tba));
    }

    private static JPanel card(String label, long value) {
        JLabel number = new JLabel(String.valueOf(value));
        number.setFont(UiTheme.font(UiTheme.Weight.BOLD, 30f));
        number.setForeground(UiTheme.ORANGE);
        JLabel name = new JLabel(label);
        name.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
        name.setForeground(UiTheme.TEXT);
        JPanel p = new RoundedPanel(new BorderLayout(0, 0), 28, UiTheme.SAND, UiTheme.LINE);
        p.setBorder(BorderFactory.createEmptyBorder(10, 18, 12, 14));
        p.add(number, BorderLayout.NORTH);
        p.add(name, BorderLayout.SOUTH);
        return p;
    }

    /** Warnings an admin should act on. Package-private so tests can check the wording. */
    List<String> attentionItems() {
        List<String> items = new ArrayList<>();
        List<ExamEntry> tba = data.exams().stream().filter(ExamEntry::isTba).toList();
        if (!tba.isEmpty()) {
            StringBuilder sb = new StringBuilder(tba.size() + (tba.size() == 1 ? " exam is" : " exams are")
                    + " still TBA (Exam schedule): ");
            tba.stream().limit(4).forEach(e -> sb.append(e.getSubject().getCode()).append(" ")
                    .append(e.getSection().getName()).append(" on ").append(e.getExamDate().format(SHOW_DATE)).append("; "));
            if (tba.size() > 4) {
                sb.append("...");
            }
            items.add(sb.toString().replaceAll("; $", ""));
        }
        // units covered per subject + section, from the class schedule
        Map<String, double[]> units = new LinkedHashMap<>();
        for (ClassEntry c : data.classes()) {
            String key = c.getSubject().getCode() + " for " + c.getSection().getName();
            units.computeIfAbsent(key, k -> new double[] {0, c.getSubject().getUnits()})[0] += c.getUnitsCovered();
        }
        units.forEach((key, u) -> {
            if (u[0] + 0.001 < u[1]) {
                items.add(key + ": " + fmt(u[0]) + " of " + fmt(u[1]) + " units scheduled per week (Class schedule)");
            } else if (u[0] > u[1] + 0.001) {
                items.add(key + ": " + fmt(u[0]) + " units scheduled, more than its " + fmt(u[1]) + " units (Class schedule)");
            }
        });
        // admins still on the default password (only admins are checked: hashing is slow on purpose)
        for (User u : data.users()) {
            if (u.getRole() == Role.ADMIN
                    && PasswordHasher.matches(AuthService.DEFAULT_PASSWORD.toCharArray(), u.getSalt(), u.getPasswordHash())) {
                items.add("Admin account \"" + u.getUsername() + "\" still uses the default password (Accounts)");
            }
        }
        return items;
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format("%.1f", d);
    }

    private void fillAttention() {
        attention.removeAll();
        List<String> items = attentionItems();
        if (items.isEmpty()) {
            attention.add(alert("Nothing needs attention. All exams are scheduled and every subject has its full units.",
                    UiTheme.OK_GREEN));
        } else {
            items.forEach(i -> attention.add(alert(i, new Color(0xB25E00))));
        }
        attention.add(alert("No conflicts: double-bookings are blocked every time something is saved.",
                UiTheme.OK_GREEN));
    }

    /** One line under "Needs attention", with a colored dot in front (Poppins has no check or warning signs). */
    private static JLabel alert(String text, Color color) {
        JLabel l = new JLabel(text);
        l.setForeground(color);
        l.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 14f));
        l.setIconTextGap(10);
        l.setIcon(new javax.swing.Icon() {
            @Override
            public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillOval(x, y, 10, 10);
                g2.dispose();
            }

            @Override public int getIconWidth() { return 10; }

            @Override public int getIconHeight() { return 10; }
        });
        l.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        return l;
    }
}
