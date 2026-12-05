package com.scheduler.ui;

import javax.swing.JLabel;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.SectionDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.Section;

/** Sections. The "Students" column is counted from the students table, not typed in. */
public class SectionsPanel extends CrudPanel<Section> {

    private static final long serialVersionUID = 1L;

    private final transient SectionDAO dao = new SectionDAO();
    private final JTextField nameField = new JTextField();
    private JLabel nameError;

    public SectionsPanel() {
        initialize();
    }

    @Override protected String getTitle() { return "Sections"; }
    @Override protected String getItemName() { return "section"; }
    @Override protected String[] getColumnNames() { return new String[] {"ID", "Section", "Students"}; }
    @Override protected CrudDao<Section> getDao() { return dao; }
    @Override protected int getId(Section s) { return s.getId(); }

    @Override
    protected Object[] toRow(Section s) {
        return new Object[] {s.getId(), s.getName(), s.getStudentCount()};
    }

    @Override
    protected void buildForm() {
        nameError = addField("Section name (e.g. BSIT 3-A)", nameField);
    }

    @Override
    protected void fillForm(Section s) {
        nameField.setText(s.getName());
    }

    @Override
    protected void clearFormFields() {
        nameField.setText("");
    }

    @Override
    protected Section readForm(int id) {
        if (!showError(nameField, nameError, Validator.requireText(nameField.getText(), "Section name"))) {
            return null;
        }
        return new Section(id, nameField.getText().trim().replaceAll("\\s+", " "));
    }

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Section name"};
    }

    @Override
    protected Section parseCsvRow(String[] values) {
        failIf(Validator.requireText(values[0], "Section name"));
        return new Section(0, values[0].replaceAll("\\s+", " "));
    }
}
