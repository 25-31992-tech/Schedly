package com.scheduler.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.sql.SQLException;
import java.util.Arrays;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import com.scheduler.logic.AuthService;
import com.scheduler.model.User;

public class LoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final transient AuthService auth = new AuthService();
    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JLabel errorLabel = new JLabel(" ");
    private final char normalEcho;

    /** @param firstRunNote shown under the button the very first time (default admin hint), or null */
    public LoginFrame(String firstRunNote) {
        super(UiTheme.APP_NAME + " - Log in");                                 
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 700);
        setMinimumSize(new Dimension(700, 560));
        setLocationRelativeTo(null);
        normalEcho = passwordField.getEchoChar();

        JLabel title = new JLabel(UiTheme.APP_NAME, SwingConstants.CENTER);    
        title.setFont(title.getFont().deriveFont(Font.BOLD, 30f));
        JLabel subtitle = new JLabel("Automated Scheduling System for Educational Institutions", SwingConstants.CENTER);
        subtitle.setForeground(Color.DARK_GRAY);

        JCheckBox showPassword = new JCheckBox("Show password");
        showPassword.addActionListener(e -> passwordField.setEchoChar(showPassword.isSelected() ? (char) 0 : normalEcho));

        errorLabel.setForeground(UiTheme.ERROR_RED);

        JButton loginButton = UiTheme.primary(new JButton("Log in"));
        loginButton.setPreferredSize(new Dimension(300, 40));
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        loginButton.addActionListener(e -> attemptLogin());
        getRootPane().setDefaultButton(loginButton); 

        JLabel footer = new JLabel(firstRunNote != null
                ? "<html><div style='text-align:center;width:260px'>" + firstRunNote + "</div></html>"
                : "Admin, teacher and student accounts", SwingConstants.CENTER);
        footer.setForeground(firstRunNote != null ? UiTheme.OK_GREEN : UiTheme.MUTED);

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x555555)),
                BorderFactory.createEmptyBorder(32, 36, 32, 36)));
        for (JComponent c : new JComponent[] {title, subtitle}) {
            stretch(c);
            card.add(c);
        }
        card.add(Box.createVerticalStrut(24));
        addLabeled(card, "Username", usernameField);
        card.add(Box.createVerticalStrut(12));
        addLabeled(card, "Password", passwordField);
        card.add(Box.createVerticalStrut(6));
        stretch(showPassword);
        showPassword.setOpaque(false);
        card.add(showPassword);
        card.add(Box.createVerticalStrut(6));
        stretch(errorLabel);
        card.add(errorLabel);
        card.add(Box.createVerticalStrut(10));
        stretch(loginButton);
        card.add(loginButton);
        card.add(Box.createVerticalStrut(14));
        stretch(footer);
        card.add(footer);
        card.setPreferredSize(new Dimension(420, card.getPreferredSize().height));

        JPanel background = new JPanel(new GridBagLayout());
        background.setBackground(UiTheme.SIDEBAR_BG);
        background.add(card);
        setContentPane(background);
    }

    private static void addLabeled(JPanel card, String label, JComponent input) {
        JLabel l = new JLabel(label);
        stretch(l);
        stretch(input);
        input.setPreferredSize(new Dimension(300, 36));
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        card.add(l);
        card.add(Box.createVerticalStrut(4));
        card.add(input);
    }

    private static void stretch(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        if (c instanceof JLabel l && l.getHorizontalAlignment() == SwingConstants.CENTER) {
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        }
    }

    private void attemptLogin() {
        char[] password = passwordField.getPassword();
        try {
            User user = auth.login(usernameField.getText(), password);
            if (user == null) {
                errorLabel.setText("Invalid username or password.");
                passwordField.setText("");
                passwordField.requestFocusInWindow();
                return;
            }
            dispose();
            new MainFrame(user, () -> new LoginFrame(null).setVisible(true)).setVisible(true);
        } catch (SQLException e) {
            errorLabel.setText("Database error: " + e.getMessage());
        } finally {
            Arrays.fill(password, '\0'); 
        }
    }
}
