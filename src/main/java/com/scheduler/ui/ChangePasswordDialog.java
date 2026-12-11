package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.sql.SQLException;
import java.util.Arrays;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

import com.scheduler.logic.AuthService;
import com.scheduler.model.User;

/**
 * Change password. Two ways it opens:
 *  - forced: right after a teacher/student logs in with their default password. They can't skip it
 *    (the only other button is "Log out"), and we don't ask for the current password because they just typed it.
 *  - normal: from "Change password" in the top bar, for any account. Asks for the current password first.
 */
public class ChangePasswordDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient User user;
    private final boolean forced;
    private final transient AuthService auth = new AuthService();
    private final JPasswordField currentField = new JPasswordField();
    private final JPasswordField newField = new JPasswordField();
    private final JPasswordField confirmField = new JPasswordField();
    private final JLabel errorLabel = new JLabel(" ");
    private boolean changed;

    public ChangePasswordDialog(Window owner, User user, boolean forced) {
        super(owner, forced ? "Set your own password" : "Change password", ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.forced = forced;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JLabel heading = new JLabel(forced ? "Welcome, " + user.getDisplayName() + "!" : "Change password");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        JLabel info = new JLabel(forced
                ? "<html><div style='width:300px'>You're using your default password. Pick your own password "
                        + "(at least 6 characters) before continuing.</div></html>"
                : "<html><div style='width:300px'>Signed in as <b>" + user.getUsername() + "</b>.</div></html>");
        errorLabel.setForeground(UiTheme.ERROR_RED);

        char echo = newField.getEchoChar();
        JCheckBox show = new JCheckBox("Show passwords");
        show.addActionListener(e -> {
            char c = show.isSelected() ? (char) 0 : echo;
            currentField.setEchoChar(c);
            newField.setEchoChar(c);
            confirmField.setEchoChar(c);
        });

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(20, 24, 12, 24));
        add(form, heading, 6);
        add(form, info, 14);
        if (!forced) {
            addLabeled(form, "Current password", currentField);
        }
        addLabeled(form, "New password", newField);
        addLabeled(form, "Confirm new password", confirmField);
        add(form, show, 4);
        add(form, errorLabel, 0);

        JButton save = UiTheme.primary(new JButton("Save password"));
        save.addActionListener(e -> save());
        JButton cancel = new JButton(forced ? "Log out" : "Cancel");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 24, 20, 24));
        buttons.add(cancel);
        buttons.add(save);
        getRootPane().setDefaultButton(save);

        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** Opens the dialog and waits. Returns true if the password was changed. */
    public boolean showAndWait() {
        setVisible(true);
        return changed;
    }

    private void save() {
        // Forced = they just logged in with the default password, so that IS the current password.
        char[] current = forced ? user.getDefaultPassword().toCharArray() : currentField.getPassword();
        char[] fresh = newField.getPassword();
        char[] confirm = confirmField.getPassword();
        try {
            String error = auth.changePassword(user, current, fresh, confirm);
            if (error != null) {
                errorLabel.setText(error);
                return;
            }
            changed = true;
            dispose();
        } catch (SQLException e) {
            errorLabel.setText("Database error: " + e.getMessage());
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(fresh, '\0');
            Arrays.fill(confirm, '\0');
        }
    }

    private static void addLabeled(JPanel form, String label, JPasswordField field) {
        field.setPreferredSize(new Dimension(300, 34));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        add(form, new JLabel(label), 4);
        add(form, field, 12);
    }

    private static void add(JPanel form, JComponent c, int gapAfter) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        form.add(c);
        form.add(Box.createVerticalStrut(gapAfter));
    }
}
