package com.scheduler.ui;

import java.awt.BorderLayout;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** One sidebar item, two tabs: Subjects | Sections. (Students moved to People.) */
public class SubjectsSectionsPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final JTabbedPane tabs = new JTabbedPane();

    public SubjectsSectionsPanel() {
        super(new BorderLayout());
        tabs.addTab("Subjects", new SubjectsPanel());
        tabs.addTab("Sections", new SectionsPanel());
        // switching tabs reloads, so the data is always current
        tabs.addChangeListener(e -> refresh());
        add(tabs, BorderLayout.CENTER);
    }

    @Override
    public void refresh() {
        if (tabs.getSelectedComponent() instanceof Refreshable r) {
            r.refresh();
        }
    }
}
