package com.scheduler.ui;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.PersonDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.Person;

/** The "Teachers" tab of People: teachers/employees (the persons table). */
public class PersonsPanel extends CrudPanel<Person> {

    private static final long serialVersionUID = 1L;

    /** Must match the CHECK list in schema.sql exactly. */
    private static final String[] TITLES = {"Mr.", "Ms.", "Mrs.", "Dr.", "Prof."};

    private final transient PersonDAO dao = new PersonDAO();
    private final JTextField nameField = new JTextField();
    private final JComboBox<String> titleBox = new JComboBox<>(TITLES);
    private JLabel nameError;
    private JLabel titleError;

    public PersonsPanel() {
        initialize(); // last line: our fields exist now
    }

    @Override protected String getTitle() { return "Teachers"; }
    @Override protected String getItemName() { return "teacher"; }
    @Override protected String[] getColumnNames() { return new String[] {"ID", "Full name", "Title"}; }
    @Override protected CrudDao<Person> getDao() { return dao; }
    @Override protected int getId(Person p) { return p.getId(); }

    @Override
    protected Object[] toRow(Person p) {
        return new Object[] {p.getId(), p.getFullName(), p.getTitle()};
    }

    @Override
    protected void buildForm() {
        nameError = addField("Full name", nameField);
        titleError = addField("Title", titleBox);
    }

    @Override
    protected void fillForm(Person p) {
        nameField.setText(p.getFullName());
        titleBox.setSelectedItem(p.getTitle());
    }

    @Override
    protected void clearFormFields() {
        nameField.setText("");
        titleBox.setSelectedIndex(0);
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Full name", "Title"};
    }

    @Override
    protected Person parseCsvRow(String[] values) {
        failIf(Validator.validatePersonName(values[0], "Full name"));
        String title = normalizeTitle(values[1]);
        if (title == null) {
            throw new IllegalArgumentException("Title must be Mr., Ms., Mrs., Dr. or Prof. (got \""
                    + values[1] + "\").");
        }
        return new Person(0, values[0], title);
    }

    /** Accepts "ms", "MS", "Ms" or "Ms." and returns the official "Ms."; null if unknown. */
    private static String normalizeTitle(String raw) {
        String cleaned = raw.trim().replace(".", "");
        for (String t : TITLES) {
            if (t.replace(".", "").equalsIgnoreCase(cleaned)) {
                return t;
            }
        }
        return null;
    }

    @Override
    protected Person readForm(int id) {
        boolean ok = showError(nameField, nameError,
                Validator.validatePersonName(nameField.getText(), "Full name"));
        ok &= showError(titleBox, titleError,
                Validator.requireSelection(titleBox.getSelectedItem(), "Title"));
        if (!ok) {
            return null;
        }
        return new Person(id, nameField.getText().trim(), (String) titleBox.getSelectedItem());
    }
}
