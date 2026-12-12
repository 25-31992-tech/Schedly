package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.DbErrors;

/**
 * CODE REUSE: the layout every data screen shares (Persons, Rooms, Time slots,
 * Subjects...): title, search box, sortable table on the left, details form on
 * the right with Save / Clear / Delete.
 *
 * A subclass only says WHAT is different: its columns, its form fields, and how
 * to read/validate the form. This class handles everything else.
 *
 * Subclasses must call initialize() as the LAST line of their constructor
 * (after their own fields exist).
 *
 * How it works for the user: click a row to edit it, "Add" to start a new one.
 */
public abstract class CrudPanel<T> extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    protected static final Color ERROR_RED = UiTheme.ERROR_RED;

    private DefaultTableModel model;
    private TableRowSorter<DefaultTableModel> sorter;
    private JTable table;
    private final JTextField searchField = new JTextField(22);
    private final JLabel countLabel = new JLabel(" ");
    private final JLabel formTitle = new JLabel();
    private final JPanel formFields = new JPanel(new GridBagLayout());
    private final JButton deleteButton = UiTheme.danger(new JButton("Delete"));
    private final JLabel formAlert = new JLabel();
    private final List<JLabel> errorLabels = new ArrayList<>();
    private final List<JComponent> inputs = new ArrayList<>();

    private List<T> items = new ArrayList<>();
    private T editing; // null = adding a new item
    private int nextFormRow = 0;

    // ---------- What each screen must provide ----------

    /** Screen heading, e.g. "Persons". */
    protected abstract String getTitle();

    /** Singular, lowercase, e.g. "person". Used in buttons and messages. */
    protected abstract String getItemName();

    protected abstract String[] getColumnNames();

    /** One table row for one item, in the same order as getColumnNames(). */
    protected abstract Object[] toRow(T item);

    protected abstract CrudDao<T> getDao();

    protected abstract int getId(T item);

    /** Add the form fields using addField(...). */
    protected abstract void buildForm();

    /** Put an existing item's values into the form (when a row is clicked). */
    protected abstract void fillForm(T item);

    /** Reset the form fields to empty/default. */
    protected abstract void clearFormFields();

    /**
     * Validate the form and build an item from it. Show errors with
     * showError(...) and return null if anything is wrong.
     * @param id 0 for a new item, the existing id when editing
     */
    protected abstract T readForm(int id);

    /**
     * Column names of this screen's CSV template, e.g. {"Full name", "Title"}.
     * Return null (the default) if the screen has no CSV import.
     */
    protected String[] getCsvHeaders() {
        return null;
    }

    /**
     * Turns one CSV row (same order as getCsvHeaders) into a new item.
     * Throw IllegalArgumentException with a message if the row is invalid;
     * failIf(...) makes that a one-liner.
     */
    protected T parseCsvRow(String[] values) {
        throw new UnsupportedOperationException("No CSV import for " + getTitle());
    }

    /** For parseCsvRow: if the Validator returned an error, reject the row with it. */
    protected static void failIf(String validatorError) {
        if (validatorError != null) {
            throw new IllegalArgumentException(validatorError);
        }
    }

    /** True = show Export CSV and Print buttons under the table (the schedules use this). */
    protected boolean hasExportAndPrint() {
        return false;
    }

    /** Extra controls for the toolbar row (Exam schedule: date + Generate). Null = none. */
    protected JComponent buildToolbarExtras() {
        return null;
    }

    /** How an imported row is saved. Accounts overrides it to hash the password first. */
    protected void saveImported(T item) throws SQLException {
        getDao().insert(item);
    }

    /** Called when a new CSV file is previewed (Time slots uses it to reset its overlap check). */
    protected void resetCsvImport() {
        // nothing by default
    }

    /** Reload dropdown choices (e.g. the Section list on Students). Called on every refresh. */
    protected void loadLookups() throws SQLException {
        // nothing by default
    }

    /** Optional hook before deleting. Return false (after telling the user why) to stop it. */
    protected boolean canDelete(T item) {
        return true;
    }

    /** Asks "are you sure?" before deleting. Accounts overrides it to ask for a password. */
    protected boolean confirmDelete(T item) {
        int answer = JOptionPane.showConfirmDialog(this,
                "Delete " + getItemName() + " \"" + item + "\"?\nThis cannot be undone.",
                "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return answer == JOptionPane.YES_OPTION;
    }

    /** The item currently loaded in the form, or null when adding a new one. */
    protected final T getEditing() {
        return editing;
    }

    /** Optional hook before saving (Rooms uses this for the capacity warning). */
    protected boolean confirmSave(T item, boolean isNew) {
        return true;
    }

    // ---------- Building the screen ----------

    protected final void initialize() {
        // Person 1's design: search + buttons on top, "desk calendar" table on the left,
        // rounded form card on the right. (No big title: the orange sidebar item shows where you are.)
        setLayout(new BorderLayout(32, 20));
        setBorder(BorderFactory.createEmptyBorder(20, 32, 20, 32));
        add(buildTableArea(), BorderLayout.CENTER);
        add(buildFormArea(), BorderLayout.EAST);

        buildForm();
        formFields.add(Box.createVerticalGlue(), gbc(nextFormRow++, 1.0));
        RoundedPanel.seeThrough(formFields); // panels inside the form (e.g. the date picker) show the card color
        startNew();
        refresh();
    }

    private JPanel buildTableArea() {
        model = new DefaultTableModel(getColumnNames(), 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                // IDs sort as numbers (2 before 10), times and days in real order (REQ-12)
                return TableTools.sortClass(this, column);
            }
        };
        table = new JTable(model);
        table.setRowHeight(46);
        table.getTableHeader().setReorderingAllowed(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        String[] names = getColumnNames();
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals("ID") || names[i].equals("Units")) {
                table.getColumnModel().getColumn(i).setMaxWidth(70); // small numbers: keep narrow
            }
        }
        sorter = TableTools.sorter(model);
        table.setRowSorter(sorter); // click a column header to sort
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                edit(items.get(table.convertRowIndexToModel(table.getSelectedRow())));
            }
        });

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applySearch(); }
            @Override public void removeUpdate(DocumentEvent e) { applySearch(); }
            @Override public void changedUpdate(DocumentEvent e) { applySearch(); }
        });
        UiTheme.searchField(searchField);
        // REQ-13: suggest matching values from the table while typing
        AutoComplete.attach(searchField, this::searchSuggestions);

        JButton addButton = UiTheme.primary(new JButton("Add " + capitalize(getItemName())));
        addButton.addActionListener(e -> startNew());

        searchField.setPreferredSize(new Dimension(420, 46));

        // labels on top, every control centered on one line; Add / Import pushed to the right
        List<JComponent> left = new ArrayList<>();
        left.add(new UiTheme.Labeled("Search", searchField));
        JComponent extras = buildToolbarExtras();
        if (extras instanceof UiTheme.Labeled) {
            left.add(extras);
        } else if (extras != null) {
            for (java.awt.Component c : extras.getComponents()) {
                left.add((JComponent) c);
            }
        }
        List<JComponent> right = new ArrayList<>();
        right.add(sized(addButton));
        if (getCsvHeaders() != null) {
            JButton importButton = UiTheme.secondary(new JButton("Import CSV"));
            importButton.addActionListener(e -> openCsvImport());
            right.add(sized(importButton));
        }
        JPanel searchRow = UiTheme.toolbar(left, right);

        UiTheme.footnote(countLabel);

        JPanel area = new JPanel(new BorderLayout(0, 14));
        area.add(searchRow, BorderLayout.NORTH);
        area.add(new BinderCard(new JScrollPane(table)), BorderLayout.CENTER);
        if (hasExportAndPrint()) {
            JButton export = UiTheme.secondary(new JButton("Export CSV"));
            export.addActionListener(e -> TableTools.exportCsv(this, table, getTitle()));
            JButton print = UiTheme.secondary(new JButton("Print"));
            print.addActionListener(e -> TableTools.print(this, table, getTitle()));
            JPanel bottom = new JPanel(new BorderLayout());
            JPanel outButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            outButtons.add(export);
            outButtons.add(print);
            bottom.add(countLabel, BorderLayout.WEST);
            bottom.add(outButtons, BorderLayout.EAST);
            area.add(bottom, BorderLayout.SOUTH);
        } else {
            area.add(countLabel, BorderLayout.SOUTH);
        }
        return area;
    }

    private JPanel buildFormArea() {
        formTitle.setFont(UiTheme.font(UiTheme.Weight.BOLD, 22f));
        formTitle.setHorizontalAlignment(JLabel.CENTER);
        formTitle.setBorder(BorderFactory.createEmptyBorder(22, 16, 14, 16));

        JButton saveButton = UiTheme.primary(new JButton("Save"));
        saveButton.addActionListener(e -> save());
        JButton clearButton = UiTheme.secondary(new JButton("Clear"));
        clearButton.setBackground(java.awt.Color.WHITE);
        clearButton.addActionListener(e -> startNew());
        deleteButton.addActionListener(e -> deleteSelected());

        JPanel buttons = new JPanel(new java.awt.GridLayout(1, 3, 8, 0)); // three equal buttons
        for (JButton b : new JButton[] {saveButton, clearButton, deleteButton}) {
            b.setMargin(new java.awt.Insets(6, 6, 6, 6)); // so "Delete" fits even when the scrollbar shows
            buttons.add(sized(b));
        }

        // orange bar under the card title, edge to edge
        JPanel bar = new JPanel();
        bar.setBackground(UiTheme.ORANGE);
        bar.setPreferredSize(new Dimension(10, 9));

        JPanel head = new JPanel(new BorderLayout());
        head.add(formTitle, BorderLayout.CENTER);
        head.add(bar, BorderLayout.SOUTH);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(14, 20, 20, 20));
        formFields.setAlignmentX(LEFT_ALIGNMENT);
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        body.add(formFields);
        formAlert.setOpaque(true);
        formAlert.setBackground(new Color(0xFDECEF));
        formAlert.setForeground(ERROR_RED);
        formAlert.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
        formAlert.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ERROR_RED), BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        formAlert.setAlignmentX(LEFT_ALIGNMENT);
        formAlert.setVisible(false);
        body.add(formAlert);
        body.add(Box.createVerticalStrut(12));
        body.add(buttons);

        RoundedPanel card = new RoundedPanel(new BorderLayout(), 48, UiTheme.SAND, UiTheme.LINE);
        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        RoundedPanel.seeThrough(card);
        bar.setOpaque(true);
        formAlert.setOpaque(true);

        // The card scrolls when the window is too short for all its fields (e.g. New Exam on a laptop),
        // so Save / Clear / Delete can always be reached.
        ScrollableColumn column = new ScrollableColumn();
        column.add(card, BorderLayout.NORTH);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(column,
                javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setPreferredSize(new Dimension(350, 0));
        wrapper.setBorder(BorderFactory.createEmptyBorder(52, 0, 0, 0)); // starts level with the table's orange band
        wrapper.add(scroll, BorderLayout.CENTER);
        return wrapper;
    }

    /** Buttons in the design are tall and roomy. */
    private static JButton sized(JButton b) {
        Dimension d = b.getPreferredSize();
        b.setPreferredSize(new Dimension(Math.max(d.width, 96), 44));
        return b;
    }

    /** "time slot" -> "Time Slot", for button and card titles. */
    private static String capitalize(String s) {
        StringBuilder sb = new StringBuilder();
        for (String word : s.split(" ")) {
            if (!word.isEmpty()) {
                sb.append(sb.length() > 0 ? " " : "").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return sb.toString();
    }

    /**
     * Adds "Label / input / red error text" to the form.
     * @return the error label, to pass to showError(...) later
     */
    protected JLabel addField(String label, JComponent input) {
        JLabel error = new JLabel(" ");
        error.setForeground(ERROR_RED);
        error.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 12f));
        formFields.add(UiTheme.fieldLabel(label), gbc(nextFormRow++, 0));
        if (input instanceof javax.swing.JTextField || input instanceof javax.swing.JComboBox) {
            input.setPreferredSize(new Dimension(10, 36));
        }
        formFields.add(input, gbc(nextFormRow++, 0));
        formFields.add(error, gbc(nextFormRow++, 0));
        errorLabels.add(error);
        inputs.add(input);
        return error;
    }

    private static GridBagConstraints gbc(int row, double weighty) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.weightx = 1;
        c.weighty = weighty;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(2, 0, 2, 0);
        return c;
    }

    /**
     * Shows (or clears) an error under a field and outlines it red.
     * @return true if there was NO error, so you can write: ok &= showError(...)
     */
    protected boolean showError(JComponent input, JLabel errorLabel, String message) {
        errorLabel.setText(message == null ? " " : message);
        input.putClientProperty("JComponent.outline", message == null ? null : "error"); // FlatLaf red border
        return message == null;
    }

    /** A red box above the buttons for problems with the whole form, e.g. a schedule conflict. */
    protected void showFormAlert(String message) {
        if (message == null) {
            formAlert.setVisible(false);
        } else {
            formAlert.setText("<html><div style='width:220px'>" + message.replace("&", "&amp;")
                    .replace("<", "&lt;") + "</div></html>");
            formAlert.setVisible(true);
        }
    }

    /** A grey line of extra information inside the form (e.g. the units hint). */
    protected JLabel addInfoLine() {
        JLabel info = new JLabel(" ");
        info.setForeground(UiTheme.MUTED);
        formFields.add(info, gbc(nextFormRow++, 0));
        return info;
    }

    private void clearErrors() {
        showFormAlert(null);
        for (int i = 0; i < errorLabels.size(); i++) {
            showError(inputs.get(i), errorLabels.get(i), null);
        }
    }

    // ---------- Actions ----------

    /** Reloads everything from the database. */
    @Override
    public final void refresh() {
        try {
            loadLookups();
            items = getDao().findAll();
        } catch (SQLException e) {
            items = new ArrayList<>();
            JOptionPane.showMessageDialog(this, "Could not load data:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
        model.setRowCount(0);
        for (T item : items) {
            model.addRow(toRow(item));
        }
        updateCount();
    }

    private void openCsvImport() {
        CsvImportDialog<T> dialog = new CsvImportDialog<>(SwingUtilities.getWindowAncestor(this),
                getItemName(), getCsvHeaders(), this::parseCsvRow, this::saveImported,
                e -> DbErrors.friendly(e, getItemName()));
        dialog.setOnNewPreview(this::resetCsvImport);
        dialog.setVisible(true); // waits here until the dialog closes
        if (dialog.getImportedCount() > 0) {
            refresh();
            startNew();
        }
    }

    /** Every distinct value in the table (all rows, all columns), for auto-complete. */
    private List<String> searchSuggestions() {
        java.util.Set<String> values = new java.util.LinkedHashSet<>();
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

    private void applySearch() {
        String text = searchField.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null
                : RowFilter.regexFilter("(?i)" + Pattern.quote(text))); // (?i) = ignore case
        updateCount();
    }

    private void updateCount() {
        int shown = table.getRowCount();
        String name = getItemName();
        String plural = items.size() == 1 ? name
                : name.endsWith("s") || name.endsWith("x") || name.endsWith("ch") ? name + "es" : name + "s";
        countLabel.setText((shown == items.size() ? items.size() + " " + plural
                : shown + " of " + items.size() + " " + plural) + " \u00b7 Click a row to edit it. Click a column header to sort.");
    }

    private void startNew() {
        editing = null;
        table.clearSelection();
        clearErrors();
        clearFormFields();
        formTitle.setText("New " + capitalize(getItemName()));
        deleteButton.setEnabled(false);
        if (!inputs.isEmpty()) {
            inputs.get(0).requestFocusInWindow();
        }
    }

    private void edit(T item) {
        editing = item;
        clearErrors();
        fillForm(item);
        formTitle.setText("Edit " + capitalize(getItemName()));
        deleteButton.setEnabled(true);
    }

    private void save() {
        clearErrors();
        boolean isNew = editing == null;
        T item = readForm(isNew ? 0 : getId(editing));
        if (item == null || !confirmSave(item, isNew)) {
            return; // validation failed or the user said no
        }
        try {
            if (isNew) {
                getDao().insert(item);
            } else {
                getDao().update(item);
            }
            refresh();
            selectById(getId(item));
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, DbErrors.friendly(e, getItemName()),
                    "Could not save", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void deleteSelected() {
        if (editing == null || !canDelete(editing) || !confirmDelete(editing)) {
            return;
        }
        try {
            getDao().delete(getId(editing));
            refresh();
            startNew();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, DbErrors.friendly(e, getItemName()),
                    "Could not delete", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** After saving, keep the saved row selected so the user sees it. */
    private void selectById(int id) {
        for (int i = 0; i < items.size(); i++) {
            if (getId(items.get(i)) == id) {
                int viewRow = table.convertRowIndexToView(i);
                if (viewRow >= 0) {
                    table.setRowSelectionInterval(viewRow, viewRow);
                    table.scrollRectToVisible(table.getCellRect(viewRow, 0, true));
                }
                return;
            }
        }
        startNew();
    }

    /** A see-through panel that fills the scroll pane's width and only scrolls up and down. */
    private static final class ScrollableColumn extends JPanel implements javax.swing.Scrollable {
        private static final long serialVersionUID = 1L;

        ScrollableColumn() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6)); // room for the scrollbar
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }

        @Override public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) { return 18; }

        @Override public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) { return r.height - 40; }

        @Override public boolean getScrollableTracksViewportWidth() { return true; }

        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
