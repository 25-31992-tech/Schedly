package com.scheduler.ui;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * SMART AUTO-COMPLETE (REQ-13): while the user types in a search box, a small
 * list drops down with matching values from the table (e.g. "RM 0" suggests
 * RM 001, RM 002). Clicking a suggestion, or pressing Enter on it, fills the box.
 */
public final class AutoComplete {

    private static final int MAX_SUGGESTIONS = 8;

    private AutoComplete() { }

    /**
     * @param field  the search box
     * @param values supplies the words to suggest from (asked again on every keystroke)
     */
    public static void attach(JTextField field, Supplier<List<String>> values) {
        JPopupMenu popup = new JPopupMenu();
        popup.setFocusable(false); // keep typing in the field while the list is open
        boolean[] filling = {false}; // true while WE change the text, so we don't re-open the list

        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { later(); }
            @Override public void removeUpdate(DocumentEvent e) { later(); }
            @Override public void changedUpdate(DocumentEvent e) { later(); }

            private void later() {
                if (!filling[0]) {
                    SwingUtilities.invokeLater(() -> show(field, popup, values, filling));
                }
            }
        });
        // Down arrow moves into the list; Escape closes it
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    popup.setVisible(false);
                } else if (e.getKeyCode() == KeyEvent.VK_DOWN && popup.isVisible()
                        && popup.getComponentCount() > 0) {
                    popup.setFocusable(true);
                    ((JMenuItem) popup.getComponent(0)).requestFocusInWindow();
                }
            }
        });
    }

    private static void show(JTextField field, JPopupMenu popup, Supplier<List<String>> values,
                             boolean[] filling) {
        popup.setVisible(false);
        popup.removeAll();
        popup.setFocusable(false);
        String typed = field.getText().trim().toLowerCase(Locale.ENGLISH);
        if (typed.isEmpty() || !field.isShowing()) {
            return;
        }
        for (String match : matches(values.get(), typed)) {
            JMenuItem item = new JMenuItem(match);
            item.addActionListener(e -> {
                filling[0] = true;
                field.setText(match);
                filling[0] = false;
                popup.setVisible(false);
                field.requestFocusInWindow();
            });
            popup.add(item);
        }
        if (popup.getComponentCount() > 0) {
            popup.setPopupSize(Math.max(field.getWidth(), 220), popup.getPreferredSize().height);
            popup.show(field, 0, field.getHeight());
            field.requestFocusInWindow();
        }
    }

    /** Distinct values that start with (or contain) what was typed; starts-with first. Package-private for tests. */
    static List<String> matches(List<String> all, String typedLower) {
        Set<String> starts = new LinkedHashSet<>();
        Set<String> contains = new LinkedHashSet<>();
        for (String v : all) {
            if (v == null || v.isBlank()) {
                continue;
            }
            String lower = v.toLowerCase(Locale.ENGLISH);
            if (lower.equals(typedLower)) {
                continue; // already typed in full
            }
            if (lower.startsWith(typedLower)) {
                starts.add(v);
            } else if (lower.contains(typedLower)) {
                contains.add(v);
            }
        }
        List<String> result = new ArrayList<>(starts);
        result.addAll(contains);
        return result.size() > MAX_SUGGESTIONS ? result.subList(0, MAX_SUGGESTIONS) : result;
    }
}
