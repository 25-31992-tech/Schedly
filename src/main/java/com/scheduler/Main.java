package com.scheduler;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatLightLaf;
import com.scheduler.dao.DBInitializer;
import com.scheduler.logic.AuthService;
import com.scheduler.ui.LoginFrame;

public class Main {

    public static void main(String[] args) {
        FlatLightLaf.setup();
        boolean firstRun;
        try {
            DBInitializer.initialize();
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
