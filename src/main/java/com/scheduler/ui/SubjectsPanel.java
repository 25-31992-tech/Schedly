package com.scheduler.ui;

import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.SubjectDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.Subject;

public class SubjectsPanel extends CrudPanel<Subject> {

    private static final long serialVersionUID = 1L;

    private final transient SubjectDAO dao = new SubjectDAO();
    private final JTextField codeField = new JTextField();
    private final JTextField nameField = new JTextField();
    private final JTextField unitsField = new JTextField();
    private JLabel codeError;
    private JLabel nameError;
    private JLabel unitsError;

    public SubjectsPanel() {
        initialize();
    }

    @Override protected String getTitle() { return "Subjects"; }
    @Override protected String getItemName() { return "subject"; }
    @Override protected String[] getColumnNames() { return new String[] {"ID", "Code", "Subject name", "Units"}; }
    @Override protected CrudDao<Subject> getDao() { return dao; }
    @Override protected int getId(Subject s) { return s.getId(); }

    @Override
    protected Object[] toRow(Subject s) {
        return new Object[] {s.getId(), s.getCode(), s.getName(), s.getUnits()};
    }

    @Override
    protected void buildForm() {
        codeError = addField("Subject code (e.g. OOP101)", codeField);
        nameError = addField("Subject name", nameField);
        unitsError = addField("Units (1-6)", unitsField);
    }

    @Override
    protected void fillForm(Subject s) {
        codeField.setText(s.getCode());
        nameField.setText(s.getName());
        unitsField.setText(String.valueOf(s.getUnits()));
    }

    @Override
    protected void clearFormFields() {
        codeField.setText("");
        nameField.setText("");
        unitsField.setText("3");
    }

    @Override
    protected Subject readForm(int id) {
        boolean ok = showError(codeField, codeError, Validator.requireText(codeField.getText(), "Subject code"));
        ok &= showError(nameField, nameError, Validator.requireText(nameField.getText(), "Subject name"));
        ok &= showError(unitsField, unitsError, Validator.validateIntRange(unitsField.getText(), "Units", 1, 6));
        return ok ? new Subject(id, normalizeCode(codeField.getText()), nameField.getText().trim(),
                Integer.parseInt(unitsField.getText().trim())) : null;
    }

    private static String normalizeCode(String code) {
        return code.trim().replaceAll("\\s+", "").toUpperCase(Locale.ENGLISH);
    }

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Subject code", "Subject name", "Units"};
    }

    @Override
    protected Subject parseCsvRow(String[] values) {
        failIf(Validator.requireText(values[0], "Subject code"));
        failIf(Validator.requireText(values[1], "Subject name"));
        failIf(Validator.validateIntRange(values[2], "Units", 1, 6));
        return new Subject(0, normalizeCode(values[0]), values[1], Integer.parseInt(values[2]));
    }
}
