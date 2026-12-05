package com.scheduler.ui;

import java.awt.BorderLayout;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** One sidebar item, two tabs: Teachers | Students. */
public class PeoplePanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final JTabbedPane tabs = new JTabbedPane();

    public PeoplePanel() {
        super(new BorderLayout());
        tabs.addTab("Teachers", new PersonsPanel());
        tabs.addTab("Students", new StudentsPanel());
        tabs.addChangeListener(e -> refresh()); // e.g. new sections appear in the Students dropdown
        add(tabs, BorderLayout.CENTER);
    }

    @Override
    public void refresh() {
        if (tabs.getSelectedComponent() instanceof Refreshable r) {
            r.refresh();
        }
    }
}
