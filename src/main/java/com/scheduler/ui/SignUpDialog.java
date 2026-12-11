package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.sql.SQLException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.scheduler.logic.AuthService;
import com.scheduler.logic.AuthService.SignUpResult;

/**
 * Sign-up for teachers and students. They only type their school email: the admin must have
 * added it to their record in People first. The account starts with the default password
 * (student number / Scheduly123), which they change right after their first login.
 */
public class SignUpDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient AuthService auth = new AuthService();
    private final JTextField emailField = new JTextField();
    private final JLabel messageLabel = new JLabel(" ");
    private final JButton createButton = UiTheme.primary(new JButton("Create my account"));
    private final JButton closeButton = new JButton("Cancel");
    private String createdEmail;

    public SignUpDialog(Window owner) {
        super(owner, "Sign up", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JLabel heading = new JLabel("Sign up");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        JLabel info = new JLabel("<html><div style='width:320px'>For teachers and students. Enter the school email "
                + "your school gave you. Your first password will be your <b>student number</b> (students) "
                + "or <b>Scheduly123</b> (teachers). You'll pick your own right after you log in.</div></html>");
        emailField.putClientProperty("JTextField.placeholderText", "name@school.edu.ph");
        emailField.setPreferredSize(new Dimension(320, 34));
        emailField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(20, 24, 12, 24));
        for (JComponent c : new JComponent[] {heading, info, new JLabel("School email"), emailField, messageLabel}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            form.add(c);
            form.add(Box.createVerticalStrut(c == info ? 14 : 6));
        }

        createButton.addActionListener(e -> createAccount());
        closeButton.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 24, 20, 24));
        buttons.add(closeButton);
        buttons.add(createButton);
        getRootPane().setDefaultButton(createButton);

        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        setMinimumSize(new Dimension(420, 0));
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** Opens the dialog and waits. Returns the email if an account was made (to fill in the login form), else null. */
    public String showAndWait() {
        setVisible(true);
        return createdEmail;
    }

    private void createAccount() {
        try {
            SignUpResult result = auth.signUp(emailField.getText());
            createdEmail = emailField.getText().trim();
            messageLabel.setForeground(UiTheme.OK_GREEN);
            messageLabel.setText("<html><div style='width:320px'>Your account is ready!<br>"
                    + "Username: <b>" + result.account().getUsername() + "</b> (or use your email)<br>"
                    + "First password: <b>" + result.firstPasswordHint() + "</b></div></html>");
            emailField.setEditable(false);
            createButton.setVisible(false);
            closeButton.setText("Go to log in");
            getRootPane().setDefaultButton(closeButton);
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (SQLException e) {
            showError("Database error: " + e.getMessage());
        }
        pack();
    }

    private void showError(String text) {
        messageLabel.setForeground(UiTheme.ERROR_RED);
        messageLabel.setText("<html><div style='width:320px'>" + text + "</div></html>");
    }
}
