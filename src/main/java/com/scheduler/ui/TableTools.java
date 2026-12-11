package com.scheduler.ui;

import java.awt.Component;
import java.awt.print.PrinterException;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;

import com.scheduler.logic.CsvUtil;

/** Export CSV and Print for any table, exactly as it is shown (filtered and sorted). REQ-15/16. */
public final class TableTools {

    private TableTools() { }

    /** Compares two cells: real order for same-kind values (dates, times, days, numbers), text otherwise. */
    public static final java.util.Comparator<Object> SMART = (a, b) -> {
        if (a == null || b == null) {
            return a == null ? (b == null ? 0 : -1) : 1;
        }
        if (a.getClass() == b.getClass() && a instanceof Comparable) {
            @SuppressWarnings("unchecked")
            int result = ((Comparable<Object>) a).compareTo(b);
            return result;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return Double.compare(x.doubleValue(), y.doubleValue());
        }
        return java.text.Collator.getInstance().compare(a.toString(), b.toString());
    };

    /** A table sorter that never crashes on mixed columns (e.g. times and "TBA") and sorts in real order. REQ-12 */
    public static <M extends javax.swing.table.TableModel> javax.swing.table.TableRowSorter<M> sorter(M model) {
        return new javax.swing.table.TableRowSorter<>(model) {
            @Override
            public java.util.Comparator<?> getComparator(int column) {
                return SMART;
            }
        };
    }

    /**
     * Column type for sorting (REQ-12): if every value in the column is the same sortable kind
     * (TimeSlot, Day, ShowDate, numbers) the table sorts by real order; otherwise by text.
     */
    public static Class<?> sortClass(javax.swing.table.TableModel m, int column) {
        Class<?> found = null;
        for (int r = 0; r < m.getRowCount(); r++) {
            Object v = m.getValueAt(r, column);
            if (v == null) {
                continue;
            }
            if (found == null) {
                found = v.getClass();
            } else if (found != v.getClass()) {
                return Object.class; // mixed, e.g. times and "TBA": sort as text
            }
        }
        return found != null && Comparable.class.isAssignableFrom(found) ? found : Object.class;
    }

    /** Saves the visible rows of the table as a CSV file the user chooses. */
    public static void exportCsv(Component parent, JTable table, String suggestedName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(suggestedName.replaceAll("[^A-Za-z0-9_-]+", "_") + ".csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        try {
            CsvUtil.write(file.toPath(), headers(table), rows(table));
            JOptionPane.showMessageDialog(parent, "Saved " + table.getRowCount() + " rows to " + file.getName() + ".");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(parent, "Could not save the file:\n" + e.getMessage(), "Export failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Opens the printer dialog; the title is printed on every page. */
    public static void print(Component parent, JTable table, String title) {
        try {
            table.print(JTable.PrintMode.FIT_WIDTH, new MessageFormat(title.replace("'", "''")),
                    new MessageFormat("Page {0}"));
        } catch (PrinterException e) {
            JOptionPane.showMessageDialog(parent, "Could not print:\n" + e.getMessage(), "Print failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    static String[] headers(JTable table) {
        String[] h = new String[table.getColumnCount()];
        for (int c = 0; c < h.length; c++) {
            h[c] = table.getColumnName(c);
        }
        return h;
    }

    /** Visible rows in the order shown (after search filter and sorting). */
    static List<String[]> rows(JTable table) {
        List<String[]> rows = new ArrayList<>();
        for (int r = 0; r < table.getRowCount(); r++) {
            String[] row = new String[table.getColumnCount()];
            for (int c = 0; c < row.length; c++) {
                Object v = table.getValueAt(r, c);
                row[c] = v == null ? "" : v.toString();
            }
            rows.add(row);
        }
        return rows;
    }
}
