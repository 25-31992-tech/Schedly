package com.scheduler.logic;

import java.sql.SQLException;
import java.util.Locale;

import com.scheduler.dao.PersonDAO;
import com.scheduler.dao.StudentDAO;
import com.scheduler.dao.UserDAO;
import com.scheduler.model.Admin;
import com.scheduler.model.Person;
import com.scheduler.model.Student;
import com.scheduler.model.StudentRecord;
import com.scheduler.model.Teacher;
import com.scheduler.model.User;
import com.scheduler.util.PasswordHasher;

/**
 * Login (username or school email), sign-up for teachers and students, changing passwords,
 * and the one default admin account created on the very first run.
 */
public final class AuthService {

    public static final String DEFAULT_ADMIN = "admin";
    public static final String DEFAULT_PASSWORD = Admin.DEFAULT_PASSWORD;

    private final UserDAO userDao = new UserDAO();
    private final PersonDAO personDao = new PersonDAO();
    private final StudentDAO studentDao = new StudentDAO();

    /** What sign-up tells the new user: their username and what their first password is. */
    public record SignUpResult(User account, String firstPasswordHint) { }

    /**
     * Returns the signed-in user, or null if the username or password is wrong.
     * (We never say WHICH one was wrong, so nobody can guess usernames.)
     */
    public User login(String usernameOrEmail, char[] password) throws SQLException {
        if (usernameOrEmail == null || usernameOrEmail.isBlank() || password == null || password.length == 0) {
            return null;
        }
        // Teachers and students can type their school email instead of their username.
        String typed = usernameOrEmail.trim();
        User user = typed.contains("@") ? userDao.findByEmail(typed) : userDao.findByUsername(normalizeUsername(typed));
        if (user == null) {
            return null;
        }
        return PasswordHasher.matches(password, user.getSalt(), user.getPasswordHash()) ? user : null;
    }

    /**
     * Re-confirms the password of an account that is already signed in
     * (used before risky actions such as deleting an account).
     * Reads the account fresh from the database, in case the password was just changed.
     */
    public boolean checkPassword(int userId, char[] password) throws SQLException {
        if (password == null || password.length == 0) {
            return false;
        }
        User user = userDao.findById(userId);
        return user != null && PasswordHasher.matches(password, user.getSalt(), user.getPasswordHash());
    }

    /**
     * First run only: if there are no accounts at all, create admin / admin123
     * so someone can log in. Returns true if it was created.
     */
    public boolean ensureDefaultAdmin() throws SQLException {
        if (userDao.countUsers() > 0) {
            return false;
        }
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash(DEFAULT_PASSWORD.toCharArray(), salt);
        userDao.insert(new Admin(0, DEFAULT_ADMIN, hash, salt));
        return true;
    }

    /** Usernames are stored lowercase, so "Admin" and "admin" are the same account. */
    public static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ENGLISH);
    }

    // ---------- Default passwords ----------

    /** Is this account still using its default password (admin123 / Scheduly123 / student number)? */
    public static boolean isDefaultPassword(User user) {
        String def = user.getDefaultPassword();
        return def != null && PasswordHasher.matches(def.toCharArray(), user.getSalt(), user.getPasswordHash());
    }

    /** Teachers and students must pick their own password before using the app. Admins are only reminded. */
    public static boolean mustChangePassword(User user) {
        return !user.canEdit() && isDefaultPassword(user);
    }

    // ---------- Sign up ----------

    /**
     * Activates the account of a teacher or student the admin already added in People.
     * The school email must be on their record. The account starts with the default password
     * (student number / Scheduly123), which must be changed at the first login.
     * Throws IllegalArgumentException with a message for the user if it can't be done.
     */
    public SignUpResult signUp(String email) throws SQLException {
        String error = Validator.requireText(email, "School email");
        if (error == null) {
            error = Validator.validateEmail(email);
        }
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        String clean = Validator.normalizeEmail(email);

        User existing = userDao.findByEmail(clean);
        if (existing != null) {
            throw new IllegalArgumentException("You already have an account (username: " + existing.getUsername()
                    + "). Log in with your username or this email.");
        }

        StudentRecord student = studentDao.findByEmail(clean);
        Person teacher = student == null ? personDao.findByEmail(clean) : null;
        if (student == null && teacher == null) {
            throw new IllegalArgumentException("That email isn't on the school list yet. "
                    + "Ask the admin to add it to your record in People.");
        }

        String salt = PasswordHasher.newSalt();
        User account;
        String hint;
        if (student != null) {
            account = new Student(0, null, null, salt, student);
            account.setUsername(uniqueUsername(student.getStudentNo()));
            hint = "your student number (" + student.getStudentNo() + ")";
        } else {
            account = new Teacher(0, null, null, salt, teacher);
            account.setUsername(uniqueUsername(clean.substring(0, clean.indexOf('@'))));
            hint = Teacher.DEFAULT_PASSWORD;
        }
        account.setPasswordHash(PasswordHasher.hash(account.getDefaultPassword().toCharArray(), salt));
        userDao.insert(account);
        return new SignUpResult(account, hint);
    }

    /** juan.dela-cruz -> juan.dela-cruz, or juan.dela-cruz2 if that username is taken. */
    private String uniqueUsername(String wanted) throws SQLException {
        String base = normalizeUsername(wanted).replaceAll("[^a-z0-9._-]", ".");
        if (base.length() > 27) {
            base = base.substring(0, 27);
        }
        while (base.length() < 3) {
            base += "0";
        }
        String name = base;
        for (int n = 2; userDao.findByUsername(name) != null; n++) {
            name = base + n;
        }
        return name;
    }

    // ---------- Change password ----------

    /**
     * Changes the password after checking the current one. Returns null if it worked,
     * or a message saying what to fix.
     */
    public String changePassword(User user, char[] current, char[] newPassword, char[] confirm) throws SQLException {
        if (!checkPassword(user.getId(), current)) {
            return "Your current password is incorrect.";
        }
        String error = Validator.validatePassword(new String(newPassword));
        if (error != null) {
            return error;
        }
        if (!java.util.Arrays.equals(newPassword, confirm)) {
            return "The new passwords don't match.";
        }
        if (user.getDefaultPassword() != null && user.getDefaultPassword().equals(new String(newPassword))) {
            return "Pick a password different from your default one.";
        }
        if (java.util.Arrays.equals(newPassword, current)) {
            return "The new password must be different from the current one.";
        }
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash(newPassword, salt);
        userDao.updatePassword(user.getId(), hash, salt);
        user.setSalt(salt);
        user.setPasswordHash(hash);
        return null;
    }
}
