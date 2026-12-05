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
    private final JButton deleteButton = new JButton("Delete");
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
        setLayout(new BorderLayout(24, 16));
        setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));

        JLabel heading = new JLabel(getTitle());
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 26f));
        add(heading, BorderLayout.NORTH);
        add(buildTableArea(), BorderLayout.CENTER);
        add(buildFormArea(), BorderLayout.EAST);

        buildForm();
        formFields.add(Box.createVerticalGlue(), gbc(nextFormRow++, 1.0));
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
                // lets the ID column sort as numbers (2 before 10), not text
                Object v = getRowCount() > 0 ? getValueAt(0, column) : null;
                return v != null ? v.getClass() : Object.class;
            }
        };
        table = new JTable(model);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        String[] names = getColumnNames();
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals("ID") || names[i].equals("Units")) {
                table.getColumnModel().getColumn(i).setMaxWidth(70); // small numbers: keep narrow
            }
        }
        sorter = new TableRowSorter<>(model);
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
        searchField.putClientProperty("JTextField.placeholderText", "Type to filter...");

        JButton addButton = UiTheme.primary(new JButton("Add " + getItemName()));
        addButton.addActionListener(e -> startNew());

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JPanel searchBox = new JPanel(new BorderLayout(0, 4));
        searchBox.add(new JLabel("Search"), BorderLayout.NORTH);
        searchBox.add(searchField, BorderLayout.CENTER);
        searchRow.add(searchBox);
        searchRow.add(Box.createHorizontalStrut(16));
        JPanel addWrap = new JPanel(new BorderLayout());
        addWrap.add(new JLabel(" "), BorderLayout.NORTH); // lines the button up with the field
        addWrap.add(addButton, BorderLayout.CENTER);
        searchRow.add(addWrap);
        if (getCsvHeaders() != null) {
            JButton importButton = new JButton("Import CSV");
            importButton.addActionListener(e -> openCsvImport());
            JPanel importWrap = new JPanel(new BorderLayout());
            importWrap.add(new JLabel(" "), BorderLayout.NORTH);
            importWrap.add(importButton, BorderLayout.CENTER);
            searchRow.add(Box.createHorizontalStrut(8));
            searchRow.add(importWrap);
        }
        JComponent extras = buildToolbarExtras();
        if (extras != null) {
            searchRow.add(Box.createHorizontalStrut(24));
            searchRow.add(extras);
        }

        countLabel.setForeground(Color.GRAY);

        JPanel area = new JPanel(new BorderLayout(0, 12));
        area.add(searchRow, BorderLayout.NORTH);
        area.add(new JScrollPane(table), BorderLayout.CENTER);
        area.add(countLabel, BorderLayout.SOUTH);
        return area;
    }

    private JPanel buildFormArea() {
        formTitle.setFont(formTitle.getFont().deriveFont(Font.PLAIN, 18f));

        JButton saveButton = UiTheme.primary(new JButton("Save"));
        saveButton.addActionListener(e -> save());
        JButton clearButton = new JButton("Clear");
        clearButton.addActionListener(e -> startNew());
        deleteButton.setForeground(ERROR_RED);
        deleteButton.addActionListener(e -> deleteSelected());

        JPanel buttons = new JPanel();
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(saveButton);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(clearButton);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(deleteButton);

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xCCCCCC)),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));
        formTitle.setAlignmentX(LEFT_ALIGNMENT);
        formFields.setAlignmentX(LEFT_ALIGNMENT);
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        box.add(formTitle);
        box.add(Box.createVerticalStrut(12));
        box.add(formFields);
        formAlert.setOpaque(true);
        formAlert.setBackground(new Color(0xFCECEE));
        formAlert.setForeground(new Color(0x8A0018));
        formAlert.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ERROR_RED), BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        formAlert.setAlignmentX(LEFT_ALIGNMENT);
        formAlert.setVisible(false);
        box.add(formAlert);
        box.add(Box.createVerticalStrut(12));
        box.add(buttons);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setPreferredSize(new Dimension(340, 0));
        wrapper.add(box, BorderLayout.NORTH);
        return wrapper;
    }

    /**
     * Adds "Label / input / red error text" to the form.
     * @return the error label, to pass to showError(...) later
     */
    protected JLabel addField(String label, JComponent input) {
        JLabel error = new JLabel(" ");
        error.setForeground(ERROR_RED);
        formFields.add(new JLabel(label), gbc(nextFormRow++, 0));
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
        countLabel.setText(shown == items.size() ? items.size() + " " + plural
                : shown + " of " + items.size() + " " + plural);
    }

    private void startNew() {
        editing = null;
        table.clearSelection();
        clearErrors();
        clearFormFields();
        formTitle.setText("New " + getItemName());
        deleteButton.setEnabled(false);
        if (!inputs.isEmpty()) {
            inputs.get(0).requestFocusInWindow();
        }
    }

    private void edit(T item) {
        editing = item;
        clearErrors();
        fillForm(item);
        formTitle.setText("Edit " + getItemName());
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
}
