package com.scheduler.logic;

import java.sql.SQLException;
import java.util.Locale;

import com.scheduler.dao.UserDAO;
import com.scheduler.model.Admin;
import com.scheduler.model.User;
import com.scheduler.util.PasswordHasher;

/** Login, and the one default account created on the very first run. */
public final class AuthService {

    public static final String DEFAULT_ADMIN = "admin";
    public static final String DEFAULT_PASSWORD = "admin123";

    private final UserDAO userDao = new UserDAO();

    /**
     * Returns the signed-in user, or null if the username or password is wrong.
     * (We never say WHICH one was wrong, so nobody can guess usernames.)
     */
    public User login(String username, char[] password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            return null;
        }
        User user = userDao.findByUsername(normalizeUsername(username));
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
}
