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

    public LoginFrame(String firstRunNote) {
        super(UiTheme.APP_NAME + " - Log in");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 760);
        setMinimumSize(new Dimension(1000, 680));
        setLocationRelativeTo(null);
        normalEcho = passwordField.getEchoChar();

        JCheckBox showPassword = new JCheckBox("Show password");
        showPassword.setFont(UiTheme.font(UiTheme.Weight.SEMIBOLD, 14f));
        showPassword.addActionListener(e -> passwordField.setEchoChar(showPassword.isSelected() ? (char) 0 : normalEcho));

        errorLabel.setForeground(UiTheme.ERROR_RED);
        errorLabel.setFont(UiTheme.font(UiTheme.Weight.SEMIBOLD, 14f));

        JButton loginButton = UiTheme.primary(new JButton("LOG IN"));
        loginButton.setFont(UiTheme.font(UiTheme.Weight.BOLD, 18f));
        loginButton.putClientProperty("FlatLaf.style", "arc: 28; background: #FF6B00; foreground: #FFFFFF;"
                + "borderColor: #FF6B00; hoverBackground: #F26500; pressedBackground: #E05E00");
        loginButton.setPreferredSize(new Dimension(300, 56));
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        loginButton.addActionListener(e -> attemptLogin());
        getRootPane().setDefaultButton(loginButton);

        JLabel footer = new JLabel(firstRunNote != null
                ? "<html><div style='text-align:center;width:300px'>" + firstRunNote + "</div></html>"
                : "- Admin, Teacher, and Student Accounts -", SwingConstants.CENTER);
        footer.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
        footer.setForeground(firstRunNote != null ? UiTheme.OK_GREEN : UiTheme.TEXT);

        JButton signUp = UiTheme.link(new JButton("No account yet? Sign up with your school email"));
        signUp.setFont(UiTheme.font(UiTheme.Weight.MEDIUM, 13f));
        signUp.setForeground(UiTheme.ORANGE_DARK);
        signUp.addActionListener(e -> openSignUp());
        JPanel signUpRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        signUpRow.setOpaque(false);
        signUpRow.add(signUp);

        JPanel card = new JPanel();
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(70, 30, 24, 30));
        addLabeled(card, "Username or school email:", usernameField);
        card.add(Box.createVerticalStrut(18));
        addLabeled(card, "Password:", passwordField);
        card.add(Box.createVerticalStrut(10));
        stretch(showPassword);
        showPassword.setOpaque(false);
        card.add(showPassword);
        card.add(Box.createVerticalStrut(8));
        stretch(errorLabel);
        card.add(errorLabel);
        card.add(Box.createVerticalStrut(16));
        stretch(loginButton);
        card.add(loginButton);
        card.add(Box.createVerticalStrut(10));
        signUpRow.setAlignmentX(LEFT_ALIGNMENT);
        signUpRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, signUpRow.getPreferredSize().height));
        card.add(signUpRow);
        card.add(Box.createVerticalStrut(6));
        stretch(footer);
        card.add(footer);
        Notepad notepad = new Notepad(card);
        notepad.setPreferredSize(new Dimension(460, card.getPreferredSize().height + Notepad.RING_SPACE));

        JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(UiTheme.ORANGE);
        right.add(notepad);

        JPanel left = new BrandPanel();

        JPanel halves = new JPanel(new java.awt.GridLayout(1, 2));
        halves.add(left);
        halves.add(right);
        setContentPane(halves);
    }

    private static final class BrandPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        BrandPanel() {
            super(null);
            setBackground(UiTheme.CREAM);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            super.paintComponent(g);
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int margin = Math.max(28, w / 20);
            int boxW = w - margin * 2;

            // name box
            Font probe = UiTheme.font(UiTheme.Weight.BOLD, 100f);
            float fit = 100f * (boxW * 0.86f) / g2.getFontMetrics(probe).stringWidth(UiTheme.APP_NAME);
            Font nameFont = UiTheme.font(UiTheme.Weight.BOLD, Math.min(120f, fit));
            java.awt.FontMetrics fm = g2.getFontMetrics(nameFont);
            Font tagFont = UiTheme.font(UiTheme.Weight.REGULAR, nameFont.getSize2D() * 0.2f)
                    .deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, 0.4f));
            java.awt.FontMetrics tm = g2.getFontMetrics(tagFont);
            int capH = Math.round(fm.getAscent() * 0.72f);
            int boxTop = Math.max(24, h / 12);
            int boxH = capH + tm.getAscent() + Math.round(nameFont.getSize2D() * 0.75f);
            g2.setColor(UiTheme.SAND);
            g2.fillRoundRect(margin, boxTop, boxW, boxH, 60, 60);
            g2.setColor(UiTheme.LINE);
            g2.drawRoundRect(margin, boxTop, boxW, boxH, 60, 60);
            int textX = margin + Math.round(nameFont.getSize2D() * 0.3f);
            int nameBase = boxTop + Math.round(nameFont.getSize2D() * 0.3f) + capH;
            g2.setColor(UiTheme.ORANGE);
            g2.setFont(nameFont);
            g2.drawString(UiTheme.APP_NAME, textX, nameBase);
            g2.setFont(tagFont);
            g2.drawString(UiTheme.TAGLINE, textX + 4, nameBase + tm.getAscent() + 4);

            // subtitle + orange line
            Font sub = UiTheme.font(UiTheme.Weight.LIGHT, Math.min(26f, boxW / 22f))
                    .deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, 0.12f));
            g2.setFont(sub);
            g2.setColor(UiTheme.TEXT);
            java.awt.FontMetrics sm = g2.getFontMetrics(sub);
            int y = boxTop + boxH + sm.getAscent() + 18;
            g2.drawString("Automated Scheduling System for", margin + 6, y);
            y += sm.getHeight() - 6;
            g2.drawString("Educational Institutions", margin + 6, y);
            y += 26;
            g2.setColor(UiTheme.ORANGE);
            g2.fillRect(margin, y, boxW, 9);

            // half of a big clock, sitting on the bottom edge
            int r = Math.min(boxW / 2, Math.max(80, h - y - 60));
            int cx = margin + boxW / 2;
            int cy = h + r / 6;
            if (cy - r > y + 30) {
                g2.fillOval(cx - r, cy - r, r * 2, r * 2);
                g2.setColor(UiTheme.CREAM);
                int handW = Math.max(18, r / 6);
                int handH = Math.round(r * 0.55f);
                g2.fillRoundRect(cx - handW / 2, cy - r + r * 2 / 5, handW, handH, handW, handW);
            }
            g2.dispose();
        }
    }

    private static final class Notepad extends JPanel {
        private static final long serialVersionUID = 1L;
        static final int RING_SPACE = 34;

        Notepad(JComponent content) {
            super(new java.awt.BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(RING_SPACE, 0, 0, 0));
            add(content);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(UiTheme.LINE);
            g2.fillRoundRect(0, RING_SPACE, w - 1, h - RING_SPACE - 1, 48, 48);
            g2.setColor(UiTheme.CREAM);
            g2.fillRoundRect(5, RING_SPACE + 5, w - 11, h - RING_SPACE - 11, 42, 42);
            for (int i = 1; i <= 3; i++) {
                int x = w / 2 + (i - 2) * 140 - 18;
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(x - 4, 0, 44, 72, 40, 40);
                g2.setColor(UiTheme.LINE);
                g2.drawRoundRect(x - 4, 0, 44, 72, 40, 40);
                g2.setColor(UiTheme.ORANGE);
                g2.fillRoundRect(x + 4, 8, 28, 56, 28, 28);
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(x + 10, 16, 16, 40, 16, 16);
            }
            g2.dispose();
        }
    }

    private static void addLabeled(JPanel card, String label, JComponent input) {
        JLabel l = new JLabel(label);
        l.setFont(UiTheme.font(UiTheme.Weight.BOLD, 19f));
        stretch(l);
        stretch(input);
        input.setBackground(UiTheme.SAND);
        input.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 16f));
        input.putClientProperty("FlatLaf.style", "arc: 24; background: #F4F1ED; margin: 6,14,6,14");
        input.setPreferredSize(new Dimension(300, 56));
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        card.add(l);
        card.add(Box.createVerticalStrut(6));
        card.add(input);
    }

    private static void stretch(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        if (c instanceof JLabel l && l.getHorizontalAlignment() == SwingConstants.CENTER) {
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        }
    }

    private void openSignUp() {
        String email = new SignUpDialog(this).showAndWait();
        if (email != null) {
            usernameField.setText(email);
            passwordField.setText("");
            errorLabel.setText(" ");
            passwordField.requestFocusInWindow();
        }
    }

    private void attemptLogin() {
        char[] password = passwordField.getPassword();
        try {
            User user = auth.login(usernameField.getText(), password);
            if (user == null) {
                errorLabel.setText("Invalid username/email or password.");
                passwordField.setText("");
                passwordField.requestFocusInWindow();
                return;
            }
            if (AuthService.mustChangePassword(user) && !new ChangePasswordDialog(this, user, true).showAndWait()) {
                passwordField.setText("");
                errorLabel.setText("You need to set your own password before continuing.");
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
