package com.scheduler.ui;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.PersonDAO;
import com.scheduler.dao.StudentDAO;
import com.scheduler.dao.UserDAO;
import com.scheduler.logic.AuthService;
import com.scheduler.logic.Validator;
import com.scheduler.model.Admin;
import com.scheduler.model.Person;
import com.scheduler.model.Role;
import com.scheduler.model.Student;
import com.scheduler.model.StudentRecord;
import com.scheduler.model.Teacher;
import com.scheduler.model.User;
import com.scheduler.util.PasswordHasher;

/**
 * Login accounts. A Teacher account links to a person, a Student account to a
 * student record, an Admin to nothing. Passwords are hashed before saving.
 * Safety rules: you can't delete yourself, and there is always at least one admin.
 *
 * CSV import columns: Username, Password, Role, Linked to
 *   Linked to = the teacher's full name (Teacher) or the student number (Student), blank for Admin.
 */
public class AccountsPanel extends CrudPanel<User> {

    private static final long serialVersionUID = 1L;
    private static final String[] ROLES = {"Admin", "Teacher", "Student"};

    private final transient User signedIn;
    private final transient UserDAO dao = new UserDAO();
    private final transient PersonDAO personDao = new PersonDAO();
    private final transient StudentDAO studentDao = new StudentDAO();
    private transient List<Person> persons = new ArrayList<>();
    private transient List<StudentRecord> students = new ArrayList<>();
    /** CSV import: passwords typed in the file, hashed only when the row is actually saved. */
    private final transient Map<User, char[]> pendingPasswords = new IdentityHashMap<>();

    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JPasswordField confirmField = new JPasswordField();
    private final JComboBox<String> roleBox = new JComboBox<>(ROLES);
    private final DefaultComboBoxModel<Object> linkModel = new DefaultComboBoxModel<>();
    private final JComboBox<Object> linkBox = new JComboBox<>(linkModel);
    private JLabel usernameError;
    private JLabel passwordError;
    private JLabel confirmError;
    private JLabel linkError;
    private JLabel passwordLabelHint;

    public AccountsPanel(User signedIn) {
        this.signedIn = signedIn;
        roleBox.addActionListener(e -> fillLinkChoices());
        initialize();
    }

    @Override protected String getTitle() { return "Accounts"; }
    @Override protected String getItemName() { return "account"; }
    @Override protected String[] getColumnNames() { return new String[] {"Username", "Role", "Linked to"}; }
    @Override protected CrudDao<User> getDao() { return dao; }
    @Override protected int getId(User u) { return u.getId(); }

    @Override
    protected Object[] toRow(User u) {
        return new Object[] {u.getUsername(), roleLabel(u.getRole()), linkedTo(u)};
    }

    private static String roleLabel(Role role) {
        return ROLES[role.ordinal()];
    }

    private static String linkedTo(User u) {
        if (u instanceof Teacher t && t.getPerson() != null) {
            return t.getPerson().getDisplayName();
        }
        if (u instanceof Student s && s.getRecord() != null) {
            return s.getRecord().getFullName() + " (" + s.getRecord().getSection().getName() + ")";
        }
        return "-";
    }

    /** People and students may have changed on other screens: reload every time. */
    @Override
    protected void loadLookups() throws SQLException {
        persons = personDao.findAll();
        students = studentDao.findAll();
        fillLinkChoices();
    }

    /** The "Linked to" list depends on the role: persons, students, or nothing. */
    private void fillLinkChoices() {
        Object keep = linkBox.getSelectedItem();
        linkModel.removeAllElements();
        String role = (String) roleBox.getSelectedItem();
        if ("Teacher".equals(role)) {
            persons.forEach(linkModel::addElement);
        } else if ("Student".equals(role)) {
            students.forEach(linkModel::addElement);
        }
        linkBox.setEnabled(linkModel.getSize() > 0);
        if (keep != null) {
            selectLink(keep);
        }
    }

    private void selectLink(Object target) {
        for (int i = 0; i < linkModel.getSize(); i++) {
            Object o = linkModel.getElementAt(i);
            boolean same = (o instanceof Person p && target instanceof Person q && p.getId() == q.getId())
                    || (o instanceof StudentRecord a && target instanceof StudentRecord b && a.getId() == b.getId());
            if (same) {
                linkBox.setSelectedIndex(i);
                return;
            }
        }
    }

    @Override
    protected void buildForm() {
        usernameError = addField("Username", usernameField);
        passwordError = addField("Password", passwordField);
        passwordLabelHint = passwordError; // also used for the "leave blank" hint when editing
        confirmError = addField("Confirm password (type it again)", confirmField);
        addField("Role", roleBox);
        linkError = addField("Linked to (teacher or student)", linkBox);
    }

    @Override
    protected void fillForm(User u) {
        usernameField.setText(u.getUsername());
        passwordField.setText("");
        confirmField.setText("");
        // The real password is never shown: only its salted hash is stored. The dots say "one is set".
        String dots = "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022";
        passwordField.putClientProperty("JTextField.placeholderText", dots);
        confirmField.putClientProperty("JTextField.placeholderText", dots);
        if (PasswordHasher.matches(AuthService.DEFAULT_PASSWORD.toCharArray(), u.getSalt(), u.getPasswordHash())) {
            passwordLabelHint.setText("\u26A0 Still the default password. Set a new one.");
            passwordLabelHint.setForeground(UiTheme.ERROR_RED);
        } else {
            passwordLabelHint.setText("Own password set. Leave both blank to keep it.");
            passwordLabelHint.setForeground(UiTheme.MUTED);
        }
        roleBox.setSelectedIndex(u.getRole().ordinal()); // refills the link list
        if (u instanceof Teacher t) {
            selectLink(t.getPerson());
        } else if (u instanceof Student s) {
            selectLink(s.getRecord());
        }
    }

    @Override
    protected void clearFormFields() {
        usernameField.setText("");
        passwordField.setText("");
        confirmField.setText("");
        passwordField.putClientProperty("JTextField.placeholderText", null); // new account: no password yet
        confirmField.putClientProperty("JTextField.placeholderText", null);
        passwordLabelHint.setForeground(UiTheme.ERROR_RED);
        roleBox.setSelectedIndex(1); // Teacher is the most common new account
    }

    @Override
    protected User readForm(int id) {
        User existing = getEditing();
        passwordLabelHint.setForeground(UiTheme.ERROR_RED);
        boolean ok = showError(usernameField, usernameError, Validator.validateUsername(usernameField.getText()));

        char[] typed = passwordField.getPassword();
        char[] again = confirmField.getPassword();
        boolean keepOldPassword = existing != null && typed.length == 0 && again.length == 0;
        if (!keepOldPassword) {
            String pwError = Validator.validatePassword(new String(typed));
            ok &= showError(passwordField, passwordError, pwError);
            if (pwError == null) {
                ok &= showError(confirmField, confirmError,
                        java.util.Arrays.equals(typed, again) ? null : "Passwords do not match.");
            }
        }
        java.util.Arrays.fill(again, '\0');

        String role = (String) roleBox.getSelectedItem();
        Object link = linkBox.getSelectedItem();
        String linkMsg = null;
        if ("Teacher".equals(role) && link == null) {
            linkMsg = persons.isEmpty() ? "Add the teacher in People first." : "Choose which teacher this is.";
        } else if ("Student".equals(role) && link == null) {
            linkMsg = students.isEmpty() ? "Add the student in People first." : "Choose which student this is.";
        }
        ok &= showError(linkBox, linkError, linkMsg);
        if (!ok) {
            return null;
        }

        String salt = keepOldPassword ? existing.getSalt() : PasswordHasher.newSalt();
        String hash = keepOldPassword ? existing.getPasswordHash() : PasswordHasher.hash(typed, salt);
        String username = AuthService.normalizeUsername(usernameField.getText());
        return switch (role) {
            case "Teacher" -> new Teacher(id, username, hash, salt, (Person) link);
            case "Student" -> new Student(id, username, hash, salt, (StudentRecord) link);
            default -> new Admin(id, username, hash, salt);
        };
    }

    /** Never leave the system without an admin. */
    @Override
    protected boolean confirmSave(User user, boolean isNew) {
        User before = getEditing();
        if (!isNew && before.getRole() == Role.ADMIN && user.getRole() != Role.ADMIN && adminCount() <= 1) {
            warn("This is the only admin account. Make another account an admin first.");
            return false;
        }
        return true;
    }

    @Override
    protected boolean canDelete(User user) {
        if (signedIn != null && user.getId() == signedIn.getId()) {
            warn("You can't delete the account you are signed in with.");
            return false;
        }
        if (user.getRole() == Role.ADMIN && adminCount() <= 1) {
            warn("This is the only admin account, so it can't be deleted.");
            return false;
        }
        return true;
    }

    /**
     * Deleting an account needs the SIGNED-IN admin's password, so nobody can
     * delete accounts from a computer someone else left logged in.
     */
    @Override
    protected boolean confirmDelete(User user) {
        JPasswordField pw = new JPasswordField(18);
        pw.addAncestorListener(new AncestorListener() { // put the cursor in the field when the dialog opens
            @Override public void ancestorAdded(AncestorEvent e) { pw.requestFocusInWindow(); }
            @Override public void ancestorRemoved(AncestorEvent e) { }
            @Override public void ancestorMoved(AncestorEvent e) { }
        });
        JPanel ask = new JPanel(new java.awt.BorderLayout(0, 8));
        ask.add(new JLabel("<html>Delete account <b>" + user.getUsername() + "</b>? This cannot be undone.<br><br>"
                + "Enter <b>your</b> password (" + signedIn.getUsername() + ") to confirm:</html>"),
                java.awt.BorderLayout.NORTH);
        ask.add(pw, java.awt.BorderLayout.CENTER);

        int answer = JOptionPane.showConfirmDialog(this, ask, "Confirm delete",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        char[] typed = pw.getPassword();
        try {
            if (answer != JOptionPane.OK_OPTION) {
                return false;
            }
            if (!new AuthService().checkPassword(signedIn.getId(), typed)) {
                warn("Incorrect password. The account was not deleted.");
                return false;
            }
            return true;
        } catch (SQLException e) {
            warn("Could not check the password: " + e.getMessage());
            return false;
        } finally {
            java.util.Arrays.fill(typed, '\0');
        }
    }

    private int adminCount() {
        try {
            return (int) dao.findAll().stream().filter(u -> u.getRole() == Role.ADMIN).count();
        } catch (SQLException e) {
            return 0; // unknown: be safe and treat it as "the last one"
        }
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Username", "Password", "Role", "Linked to"};
    }

    @Override
    protected void resetCsvImport() {
        clearPendingPasswords();
    }

    @Override
    protected User parseCsvRow(String[] values) {
        failIf(Validator.validateUsername(values[0]));
        failIf(Validator.validatePassword(values[1]));
        String username = AuthService.normalizeUsername(values[0]);
        String role = values[2].toLowerCase(Locale.ENGLISH);
        User user = switch (role) {
            case "admin" -> new Admin(0, username, null, null);
            case "teacher" -> new Teacher(0, username, null, null, findTeacher(values[3]));
            case "student" -> new Student(0, username, null, null, findStudent(values[3]));
            default -> throw new IllegalArgumentException("Role must be Admin, Teacher or Student (got \""
                    + values[2] + "\").");
        };
        pendingPasswords.put(user, values[1].toCharArray());
        return user;
    }

    /** Matches "Eliza Batumbakal" or "Ms. Eliza Batumbakal", ignoring capitals. */
    private Person findTeacher(String name) {
        failIf(Validator.requireText(name, "Linked to (teacher's full name)"));
        String wanted = name.replaceAll("\\s+", " ").toLowerCase(Locale.ENGLISH);
        List<Person> matches = persons.stream()
                .filter(p -> p.getFullName().toLowerCase(Locale.ENGLISH).equals(wanted)
                        || p.getDisplayName().toLowerCase(Locale.ENGLISH).equals(wanted))
                .toList();
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("No teacher named \"" + name + "\". Add them in People first.");
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException(matches.size() + " teachers are named \"" + name
                    + "\". Add this account by hand.");
        }
        return matches.get(0);
    }

    private StudentRecord findStudent(String studentNo) {
        failIf(Validator.requireText(studentNo, "Linked to (student number)"));
        Map<String, StudentRecord> byNumber = new HashMap<>();
        students.forEach(s -> byNumber.put(s.getStudentNo().toLowerCase(Locale.ENGLISH), s));
        StudentRecord record = byNumber.get(studentNo.toLowerCase(Locale.ENGLISH));
        if (record == null) {
            throw new IllegalArgumentException("No student with number \"" + studentNo
                    + "\". Add them in People first.");
        }
        return record;
    }

    /** Hash the password from the file, then save. */
    @Override
    protected void saveImported(User user) throws SQLException {
        char[] password = pendingPasswords.remove(user);
        String salt = PasswordHasher.newSalt();
        user.setSalt(salt);
        user.setPasswordHash(PasswordHasher.hash(password, salt));
        java.util.Arrays.fill(password, '\0');
        getDao().insert(user);
    }

    private void clearPendingPasswords() {
        pendingPasswords.values().forEach(p -> java.util.Arrays.fill(p, '\0'));
        pendingPasswords.clear();
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "Not allowed", JOptionPane.WARNING_MESSAGE);
    }
}
