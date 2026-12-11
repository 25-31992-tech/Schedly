package com.scheduler;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatLightLaf;
import com.scheduler.dao.DBInitializer;
import com.scheduler.dao.SchemaUpgrade;
import com.scheduler.logic.AuthService;
import com.scheduler.ui.LoginFrame;

/** Starts the app: modern look, create tables if needed, first-run admin, then the login screen. */
public class Main {

    public static void main(String[] args) {
        FlatLightLaf.setup();
        boolean firstRun;
        try {
            DBInitializer.initialize();
            SchemaUpgrade.apply(); // adds new columns (e.g. school email) to an older scheduler.db
            firstRun = new AuthService().ensureDefaultAdmin();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Database setup failed:\n" + e.getMessage(),
                    "Startup error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String note = firstRun
                ? "First run: log in with <b>" + AuthService.DEFAULT_ADMIN + "</b> / <b>"
                  + AuthService.DEFAULT_PASSWORD + "</b>, then change the password in Accounts."
                : null;
        SwingUtilities.invokeLater(() -> new LoginFrame(note).setVisible(true));
    }
}
