package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

import com.scheduler.model.User;

/**
 * The main window: sidebar on the left, current screen on the right.
 * The sidebar comes from user.getAllowedActions(), so Admin, Teacher and Student
 * each get their own menu without a single if-statement on the role (polymorphism).
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final Color SIDEBAR_BG = UiTheme.SIDEBAR_BG;
    private static final Color SELECTED_BG = UiTheme.ORANGE;

    private final transient User user;
    private final transient Runnable onLogout;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, JLabel> navItems = new LinkedHashMap<>();
    private final Map<String, JComponent> openedScreens = new HashMap<>();
    private JPanel sidebar;
    private JButton menuButton;

    /** @param onLogout what to do when "Log out" is clicked (Step 7: show login again) */
    public MainFrame(User user, Runnable onLogout) {
        super(UiTheme.APP_NAME);
        this.user = user;
        this.onLogout = onLogout;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1280, 800);
        setLocationRelativeTo(null);

        // Design: orange header across the top, sidebar on the left, screen on the right.
        content.setBackground(UiTheme.CREAM);
        JPanel below = new JPanel(new BorderLayout());
        below.add(buildSidebar(), BorderLayout.WEST);
        below.add(content, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(buildTopBar(), BorderLayout.NORTH);
        add(below, BorderLayout.CENTER);

        showScreen(user.getAllowedActions().get(0));
    }

    private JPanel buildSidebar() {
        sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(245, 0));
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.LINE));

        JLabel heading = new JLabel("Scheduler");
        heading.setFont(UiTheme.font(UiTheme.Weight.BOLD, 28f));
        heading.setForeground(UiTheme.TEXT);
        heading.setBorder(BorderFactory.createEmptyBorder(22, 32, 14, 20));
        sidebar.add(heading);

        for (String action : user.getAllowedActions()) {
            JLabel item = new JLabel(titleCase(action));
            item.setOpaque(true);
            item.setFont(UiTheme.font(UiTheme.Weight.LIGHT, 17f));
            item.setBorder(BorderFactory.createEmptyBorder(12, 32, 12, 20));
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 53));
            item.setAlignmentX(LEFT_ALIGNMENT);
            item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            item.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    showScreen(action);
                }
            });
            navItems.put(action, item);
            sidebar.add(item);
        }
        sidebar.add(Box.createVerticalGlue());
        return sidebar;
    }

    /** Hides or shows the sidebar so the current screen can use the full width. */
    private void toggleSidebar() {
        sidebar.setVisible(!sidebar.isVisible());
        menuButton.setToolTipText((sidebar.isVisible() ? "Hide" : "Show") + " menu (Ctrl+B)");
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private JPanel buildTopBar() {
        menuButton = new JButton(new MenuIcon());
        menuButton.setToolTipText("Hide menu (Ctrl+B)");
        menuButton.setBorderPainted(false);
        menuButton.setContentAreaFilled(false);
        menuButton.setFocusable(false);
        menuButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        menuButton.addActionListener(e -> toggleSidebar());

        // Ctrl+B works from any screen, like in most apps.
        getRootPane().registerKeyboardAction(e -> toggleSidebar(),
                KeyStroke.getKeyStroke(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JLabel who = headerText("Signed in as " + user.getDisplayName() + "  |  ");
        JLabel changePassword = headerLink("Change password", () -> {
            if (new ChangePasswordDialog(this, user, false).showAndWait()) {
                JOptionPane.showMessageDialog(this, "Your password was changed.", "Change password",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });
        JLabel logout = headerLink("Log out", this::logOut);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        for (JComponent c : new JComponent[] {who, changePassword, headerText("  |  "), logout}) {
            c.setAlignmentY(CENTER_ALIGNMENT);
            right.add(c);
        }

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(menuButton);
        left.add(Box.createHorizontalStrut(8));
        left.add(new Logo(Color.WHITE, 46));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UiTheme.ORANGE);
        bar.setPreferredSize(new Dimension(10, 104));
        bar.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 40));
        bar.add(left, BorderLayout.WEST);
        JPanel rightCenter = new JPanel(new java.awt.GridBagLayout()); // centers vertically
        rightCenter.setOpaque(false);
        rightCenter.add(right);
        bar.add(rightCenter, BorderLayout.EAST);
        return bar;
    }

    private static JLabel headerText(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Color.WHITE);
        l.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 17f));
        l.setAlignmentY(CENTER_ALIGNMENT);
        return l;
    }

    /**
     * White underlined link. Same font and no button padding as the "Signed in as" text,
     * so everything in the header sits on one line.
     */
    /**
     * A clickable, underlined white word in the header. It is a label (not a button) so it has the
     * same height as "Signed in as..." and everything sits on one center line.
     */
    private static JLabel headerLink(String text, Runnable action) {
        JLabel l = headerText(text);
        l.setFont(l.getFont().deriveFont(java.util.Map.of(java.awt.font.TextAttribute.UNDERLINE,
                java.awt.font.TextAttribute.UNDERLINE_ON)));
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                action.run();
            }
        });
        return l;
    }

    /** "Exam schedule" -> "Exam Schedule", like the design's sidebar. */
    private static String titleCase(String s) {
        StringBuilder sb = new StringBuilder();
        for (String w : s.split(" ")) {
            sb.append(sb.length() > 0 ? " " : "")
                    .append(w.length() > 1 ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
        }
        return sb.toString();
    }

    /** Opens a screen. Each screen is only built the first time it is opened. */
    private void showScreen(String action) {
        JComponent screen = openedScreens.get(action);
        if (screen == null) {
            screen = createScreen(action);
            openedScreens.put(action, screen);
            content.add(screen, action);
        } else if (screen instanceof Refreshable r) {
            r.refresh(); // reopening a screen shows the latest data
        }
        cards.show(content, action);
        navItems.forEach((name, label) -> {
            boolean selected = name.equals(action);
            label.setBackground(selected ? SELECTED_BG : SIDEBAR_BG);
            label.setForeground(selected ? Color.WHITE : UiTheme.TEXT);
            label.setFont(UiTheme.font(selected ? UiTheme.Weight.BOLD : UiTheme.Weight.LIGHT, 17f));
        });
        // On Windows display scaling (125%, 150%) repainting only the label can leave
        // a 1-pixel strip of the old dark background behind. Repaint the whole sidebar.
        sidebar.repaint();
    }

    /** Maps a sidebar item to its screen. New screens get added here, step by step. */
    /** Closes this window and shows the login screen again (also used after a restore). */
    private void logOut() {
        dispose();
        onLogout.run();
    }

    protected JComponent createScreen(String action) {
        return switch (action) {
            case "Overview" -> new OverviewPanel();
            case "People" -> new PeoplePanel();
            case "Rooms" -> new RoomsPanel();
            case "Time slots" -> new TimeSlotsPanel();
            case "Subjects & sections" -> new SubjectsSectionsPanel();
            case "Accounts" -> new AccountsPanel(user);
            case "Class schedule" -> new ClassSchedulePanel();
            // Admin's "Exam schedule" edits exams; a student's one only shows their section's exams.
            case "Exam schedule" -> user.canEdit() ? new ExamSchedulePanel() : new MyExamsPanel(user);
            // Teacher and student screens (Step 11)
            case "Backup & Restore" -> new BackupPanel(user, this::logOut);
            case "My classes" -> new MyClassesPanel(user);
            case "My exams" -> new MyExamsPanel(user);
            case "Room assignments" -> new RoomAssignmentsPanel(user);
            default -> comingSoon(action);
        };
    }

    private static JComponent comingSoon(String action) {
        JLabel label = new JLabel(action + " - coming soon", SwingConstants.CENTER);
        label.setFont(label.getFont().deriveFont(18f));
        label.setForeground(Color.GRAY);
        return label;
    }

    /** The three-line "hamburger" icon, drawn in code so it looks the same on every PC. */
    private static final class MenuIcon implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.WHITE);
            for (int i = 0; i < 3; i++) {
                g2.fillRoundRect(x + 2, y + 3 + i * 6, 18, 3, 3, 3);
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() { return 22; }

        @Override
        public int getIconHeight() { return 20; }
    }
}
