package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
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
    private static final Color SELECTED_BG = UiTheme.PRIMARY;

    private final transient User user;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, JLabel> navItems = new LinkedHashMap<>();
    private final Map<String, JComponent> openedScreens = new HashMap<>();
    private JPanel sidebar;

    /** @param onLogout what to do when "Log out" is clicked (Step 7: show login again) */
    public MainFrame(User user, Runnable onLogout) {
        super("Scheduler");
        this.user = user;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1280, 800);
        setLocationRelativeTo(null);

        JPanel main = new JPanel(new BorderLayout());
        main.add(buildTopBar(onLogout), BorderLayout.NORTH);
        main.add(content, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(buildSidebar(), BorderLayout.WEST);
        add(main, BorderLayout.CENTER);

        showScreen(user.getAllowedActions().get(0));
    }

    private JPanel buildSidebar() {
        sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(230, 0));

        JLabel appName = new JLabel("Scheduler");
        appName.setFont(appName.getFont().deriveFont(Font.BOLD, 20f));
        appName.setBorder(BorderFactory.createEmptyBorder(24, 20, 24, 20));
        sidebar.add(appName);

        for (String action : user.getAllowedActions()) {
            JLabel item = new JLabel(action);
            item.setOpaque(true);
            item.setFont(item.getFont().deriveFont(15f));
            item.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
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

    private JPanel buildTopBar(Runnable onLogout) {
        JLabel who = new JLabel("Signed in as " + user.getDisplayName() + "  |  ");
        who.setForeground(Color.DARK_GRAY);
        JButton logout = UiTheme.link(new JButton("Log out"));
        logout.addActionListener(e -> {
            dispose();
            onLogout.run();
        });

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(who);
        right.add(logout);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(8, 32, 0, 24));
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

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
            label.setForeground(selected ? Color.WHITE : Color.DARK_GRAY);
        });
        
        sidebar.repaint();
    }

    protected JComponent createScreen(String action) {
        return switch (action) {
            case "People" -> new PeoplePanel();
            case "Rooms" -> new RoomsPanel();
            case "Time slots" -> new TimeSlotsPanel();
            case "Subjects & sections" -> new SubjectsSectionsPanel();
            case "Accounts" -> new AccountsPanel(user);
            case "Class schedule" -> new ClassSchedulePanel();
            case "Exam schedule" -> new ExamSchedulePanel();
            default -> comingSoon(action);
        };
    }

    private static JComponent comingSoon(String action) {
        JLabel label = new JLabel(action + " - coming soon", SwingConstants.CENTER);
        label.setFont(label.getFont().deriveFont(18f));
        label.setForeground(Color.GRAY);
        return label;
    }
}
