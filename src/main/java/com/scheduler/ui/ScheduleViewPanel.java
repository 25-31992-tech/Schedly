package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import com.scheduler.dao.ClassScheduleDAO;
import com.scheduler.dao.DbErrors;
import com.scheduler.model.ClassEntry;
import com.scheduler.model.ExamEntry;
import com.scheduler.model.User;

/**
 * Base screen for the TEACHER and STUDENT views (read-only). ABSTRACTION: it handles the
 * title, search box (with auto-complete), sortable table, Export CSV and Print. Each
 * subclass only says which columns it has and which rows to show.
 * Like CrudPanel, every subclass must call initialize() as the LAST line of its constructor.
 */
public abstract class ScheduleViewPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    protected final transient User user;
    private final DefaultTableModel model = new DefaultTableModel() {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false; // view only
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return TableTools.sortClass(this, column); // dates, times and days sort in real order
        }
    };
    protected final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = TableTools.sorter(model);
    private final JTextField searchField = new JTextField(22);
    private final JLabel countLabel = new JLabel(" ");
    private final JLabel messageLabel = new JLabel(" ");
    private final JLabel subtitleLabel = new JLabel(" ");

    protected ScheduleViewPanel(User user) {
        super(new BorderLayout(0, 14));
        this.user = user;
    }

    // ---------- What each screen must answer ----------

    /** Screen title, e.g. "My classes". */
    protected abstract String getTitle();

    /** Table column names. */
    protected abstract String[] getColumns();

    /** The rows to show, already filtered to this user. */
    protected abstract List<Object[]> loadRows() throws SQLException;

    // ---------- Optional hooks ----------

    /** Extra inputs next to the search box (a date picker, a checkbox...). */
    protected void buildToolbarExtras(JPanel toolbar) { }

    /** What goes in the middle of the screen. By default just the table. */
    protected JComponent buildCenter(JScrollPane tableScroll) {
        return new BinderCard(tableScroll);
    }

    /** Called after the rows are loaded, e.g. to rebuild the weekly grid. */
    protected void afterLoad(List<Object[]> rows) { }

    /** The table that Export and Print use (the week grid overrides this when it is showing). */
    protected JTable getOutputTable() {
        return table;
    }

    /** Title printed on top of the page and used as the CSV file name. */
    protected String getReportTitle() {
        return getTitle() + " - " + user.getDisplayName();
    }

    /** Text shown when there is nothing to list. */
    protected String getEmptyMessage() {
        return "Nothing scheduled yet.";
    }

    // ---------- Data loading (overridden in tests) ----------

    protected List<ClassEntry> loadClasses() throws SQLException {
        return new ClassScheduleDAO().findAll();
    }

    protected List<ExamEntry> loadExams() throws SQLException {
        return new com.scheduler.dao.ExamDAO().findAll();
    }

    // ---------- Building the screen ----------

    protected final void initialize() {
        setBorder(BorderFactory.createEmptyBorder(20, 32, 20, 32));

        // Person 1's design: search + Print + Export on top, the "desk calendar" table,
        // and a short summary line under it. (No big title: the orange sidebar item shows where you are.)
        UiTheme.footnote(subtitleLabel);
        UiTheme.searchField(searchField);
        searchField.setPreferredSize(new Dimension(360, 46));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applySearch(); }
            @Override public void removeUpdate(DocumentEvent e) { applySearch(); }
            @Override public void changedUpdate(DocumentEvent e) { applySearch(); }
        });
        AutoComplete.attach(searchField, this::searchSuggestions); // REQ-13

        JButton print = UiTheme.primary(new JButton("Print"));
        print.addActionListener(e -> TableTools.print(this, getOutputTable(), getReportTitle()));
        JButton export = UiTheme.secondary(new JButton("Export CSV"));
        export.addActionListener(e -> TableTools.exportCsv(this, getOutputTable(), getReportTitle()));
        for (JButton b : new JButton[] {print, export}) {
            b.setPreferredSize(new Dimension(Math.max(140, b.getPreferredSize().width), 46));
        }

        // One row, everything lined up at the top so the small labels sit on the same line.
        JPanel extras = new JPanel();
        buildToolbarExtras(extras);
        List<JComponent> items = new ArrayList<>();
        items.add(labeled("Search", searchField));
        items.add(print);
        items.add(export);
        for (Component c : extras.getComponents()) {
            items.add((JComponent) c);
        }
        JPanel toolbar = UiTheme.toolbar(items, List.of()); // labels on top, controls centered on one line

        JPanel top = new JPanel(new BorderLayout());
        top.add(toolbar, BorderLayout.CENTER);

        table.setRowSorter(sorter);
        table.getTableHeader().setReorderingAllowed(false);
        UiTheme.footnote(countLabel);
        countLabel.setForeground(UiTheme.MUTED);
        messageLabel.setForeground(UiTheme.MUTED);
        messageLabel.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottom.add(subtitleLabel);
        bottom.add(Box.createHorizontalStrut(12));
        bottom.add(countLabel);
        bottom.add(Box.createHorizontalStrut(12));
        bottom.add(messageLabel);

        add(top, BorderLayout.NORTH);
        add(buildCenter(new JScrollPane(table)), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh();
    }

    /** An input with a small label above it, for the toolbar (" " = no label). */
    protected static JPanel labeled(String label, JComponent input) {
        return new UiTheme.Labeled(label, input);
    }

    /** Small grey line under the title, e.g. "BSIT 2109 · 12 classes a week". */
    protected void setSubtitle(String text) {
        subtitleLabel.setText(text == null || text.isBlank() ? " " : text);
    }

    @Override
    public final void refresh() {
        List<Object[]> rows;
        try {
            rows = loadRows();
            messageLabel.setText(rows.isEmpty() ? getEmptyMessage() : " ");
        } catch (SQLException e) {
            rows = new ArrayList<>();
            messageLabel.setText("Could not load: " + DbErrors.friendly(e, "schedule"));
        }
        model.setDataVector(rows.toArray(new Object[0][]), getColumns());
        afterLoad(rows);
        applySearch();
    }

    private void applySearch() {
        String text = searchField.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
        int shown = table.getRowCount();
        int all = model.getRowCount();
        countLabel.setText(shown == all ? " " : "Showing " + shown + " of " + all);
        onSearchChanged(text);
    }

    /** Lets the classes screen jump to the list when the user starts searching. */
    protected void onSearchChanged(String text) { }

    private List<String> searchSuggestions() {
        Set<String> values = new LinkedHashSet<>();
        for (int r = 0; r < model.getRowCount(); r++) {
            for (int c = 0; c < model.getColumnCount(); c++) {
                Object v = model.getValueAt(r, c);
                if (v != null && !(v instanceof Number)) {
                    values.add(v.toString());
                }
            }
        }
        return new ArrayList<>(values);
    }
}
