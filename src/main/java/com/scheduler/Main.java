package com.scheduler;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.scheduler.dao.DBInitializer;
import com.scheduler.dao.SchemaUpgrade;
import com.scheduler.logic.AuthService;
import com.scheduler.ui.LoginFrame;
import com.scheduler.ui.UiTheme;

public class Main {

    public static void main(String[] args) {
        UiTheme.install();
        boolean firstRun;
        try {
            DBInitializer.initialize();
            SchemaUpgrade.apply(); 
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
