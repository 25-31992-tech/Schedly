package com.scheduler.ui;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.SectionDAO;
import com.scheduler.dao.StudentDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.Section;
import com.scheduler.model.StudentRecord;

/** Students, each in one section. Sections must exist first. */
public class StudentsPanel extends CrudPanel<StudentRecord> {

    private static final long serialVersionUID = 1L;

    private final transient StudentDAO dao = new StudentDAO();
    private final transient SectionDAO sectionDao = new SectionDAO();
    private final JTextField numberField = new JTextField();
    private final JTextField nameField = new JTextField();
    private final DefaultComboBoxModel<Section> sectionModel = new DefaultComboBoxModel<>();
    private final JComboBox<Section> sectionBox = new JComboBox<>(sectionModel);
    private final JTextField emailField = new JTextField();
    /** Lowercase section name -> section, for CSV import. */
    private final transient Map<String, Section> sectionsByName = new HashMap<>();
    private JLabel numberError;
    private JLabel nameError;
    private JLabel sectionError;
    private JLabel emailError;

    public StudentsPanel() {
        initialize();
    }

    @Override protected String getTitle() { return "Students"; }
    @Override protected String getItemName() { return "student"; }
    @Override protected String[] getColumnNames() {
        return new String[] {"ID", "Student no.", "Full name", "Section", "School email"};
    }
    @Override protected CrudDao<StudentRecord> getDao() { return dao; }
    @Override protected int getId(StudentRecord s) { return s.getId(); }

    @Override
    protected Object[] toRow(StudentRecord s) {
        return new Object[] {s.getId(), s.getStudentNo(), s.getFullName(), s.getSection().getName(),
                s.getEmail() == null ? "" : s.getEmail()};
    }

    /** Sections may have been added on the Sections tab, so reload them every time. */
    @Override
    protected void loadLookups() throws SQLException {
        Section selected = (Section) sectionBox.getSelectedItem();
        List<Section> sections = sectionDao.findAll();
        sectionModel.removeAllElements();
        sectionsByName.clear();
        for (Section s : sections) {
            sectionModel.addElement(s);
            sectionsByName.put(s.getName().toLowerCase(Locale.ENGLISH), s);
        }
        if (selected != null) {
            selectSection(selected.getId());
        }
    }

    private void selectSection(int sectionId) {
        for (int i = 0; i < sectionModel.getSize(); i++) {
            if (sectionModel.getElementAt(i).getId() == sectionId) {
                sectionBox.setSelectedIndex(i);
                return;
            }
        }
    }

    @Override
    protected void buildForm() {
        numberError = addField("Student number", numberField);
        nameError = addField("Full name", nameField);
        sectionError = addField("Section", sectionBox);
        emailField.putClientProperty("JTextField.placeholderText", "Optional - needed to sign up");
        emailError = addField("School email", emailField);
    }

    @Override
    protected void fillForm(StudentRecord s) {
        numberField.setText(s.getStudentNo());
        nameField.setText(s.getFullName());
        selectSection(s.getSection().getId());
        emailField.setText(s.getEmail() == null ? "" : s.getEmail());
    }

    @Override
    protected void clearFormFields() {
        numberField.setText("");
        nameField.setText("");
        sectionBox.setSelectedIndex(sectionModel.getSize() > 0 ? 0 : -1);
        emailField.setText("");
    }

    @Override
    protected StudentRecord readForm(int id) {
        boolean ok = showError(numberField, numberError,
                Validator.validateStudentNumber(numberField.getText()));
        ok &= showError(nameField, nameError, Validator.validatePersonName(nameField.getText(), "Full name"));
        String sectionMsg = sectionModel.getSize() == 0
                ? "Add a section first (Sections tab)." : Validator.requireSelection(sectionBox.getSelectedItem(), "Section");
        ok &= showError(sectionBox, sectionError, sectionMsg);
        ok &= showError(emailField, emailError, Validator.validateEmail(emailField.getText()));
        if (!ok) {
            return null;
        }
        StudentRecord s = new StudentRecord(id, numberField.getText().trim(), nameField.getText().trim(),
                (Section) sectionBox.getSelectedItem());
        s.setEmail(Validator.normalizeEmail(emailField.getText()));
        return s;
    }

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Student number", "Full name", "Section", "School email"};
    }

    @Override
    protected StudentRecord parseCsvRow(String[] values) {
        failIf(Validator.validateStudentNumber(values[0]));
        failIf(Validator.validatePersonName(values[1], "Full name"));
        failIf(Validator.requireText(values[2], "Section"));
        Section section = sectionsByName.get(values[2].replaceAll("\\s+", " ").toLowerCase(Locale.ENGLISH));
        if (section == null) {
            throw new IllegalArgumentException("Section \"" + values[2] + "\" doesn't exist. Add it first.");
        }
        failIf(Validator.validateEmail(values[3]));
        StudentRecord s = new StudentRecord(0, values[0], values[1], section);
        s.setEmail(Validator.normalizeEmail(values[3]));
        return s;
    }
}
