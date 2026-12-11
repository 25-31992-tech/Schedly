package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

import com.scheduler.logic.CsvUtil;

/**
 * The "Import CSV" window: 1. choose file  2. preview with errors per row
 * 3. import only the valid rows. Works for any screen: the screen passes in
 * its template columns, how to turn a row into an item, and how to save it.
 */
public class CsvImportDialog<T> extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final Color ERROR_RED = UiTheme.ERROR_RED;
    private static final Color OK_GREEN = UiTheme.OK_GREEN;

    /** Turns one CSV row into an item, or throws IllegalArgumentException with the error. */
    @FunctionalInterface
    public interface RowParser<T> {
        T parse(String[] values);
    }

    /** Saves one item to the database. */
    @FunctionalInterface
    public interface RowSaver<T> {
        void save(T item) throws SQLException;
    }

    private final String itemName;
    private final String[] headers;
    private final transient RowParser<T> parser;
    private final transient RowSaver<T> saver;
    private final transient Function<SQLException, String> dbErrorText;

    private final JTextField fileField = new JTextField(30);
    private final DefaultTableModel previewModel;
    private final JLabel message = new JLabel(" ");
    private final JButton importButton = new JButton("Import valid rows");
    private final transient List<T> validItems = new ArrayList<>();
    private final List<Integer> validRowNumbers = new ArrayList<>();
    private int importedCount = 0;
    private transient Runnable onNewPreview = () -> { };

    public CsvImportDialog(Window owner, String itemName, String[] headers, RowParser<T> parser,
                           RowSaver<T> saver, Function<SQLException, String> dbErrorText) {
        super(owner, "Import " + itemName + "s from CSV", ModalityType.APPLICATION_MODAL);
        this.itemName = itemName;
        this.headers = headers;
        this.parser = parser;
        this.saver = saver;
        this.dbErrorText = dbErrorText;

        String[] columns = new String[headers.length + 2];
        columns[0] = "Row";
        System.arraycopy(headers, 0, columns, 1, headers.length);
        columns[columns.length - 1] = "Status";
        previewModel = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        buildUi();
        setSize(900, 560);
        setLocationRelativeTo(owner);
    }

    /** Runs before each new file is validated (lets a screen reset per-file checks). */
    public void setOnNewPreview(Runnable onNewPreview) {
        this.onNewPreview = onNewPreview;
    }

    /** How many items were saved (0 if cancelled). */
    public int getImportedCount() {
        return importedCount;
    }

    private void buildUi() {
        fileField.setEditable(false);
        JButton browse = UiTheme.secondary(new JButton("Browse"));
        browse.addActionListener(e -> chooseFile());
        JButton template = UiTheme.primary(new JButton("Download template"));
        template.addActionListener(e -> saveTemplate());

        JPanel fileRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fileRow.add(fileField);
        fileRow.add(browse);
        fileRow.add(template);

        JTable preview = new JTable(previewModel);
        preview.getColumnModel().getColumn(0).setMaxWidth(60);
        preview.getColumnModel().getColumn(headers.length + 1).setPreferredWidth(380); // room for errors
        BinderCard previewCard = new BinderCard(new JScrollPane(preview));
        // Status column: green "Ready" pill or a red pill with the reason, like the design
        preview.getColumnModel().getColumn(headers.length + 1).setCellRenderer(new StatusPill());

        message.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));

        JButton cancel = UiTheme.secondary(new JButton("Cancel"));
        cancel.addActionListener(e -> dispose());
        UiTheme.primary(importButton);
        importButton.setEnabled(false);
        importButton.addActionListener(e -> importRows());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(cancel);
        buttons.add(importButton);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(leftAligned(new JLabel("1. Choose file  (first row must be: " + String.join(", ", headers) + ")")));
        top.add(Box.createVerticalStrut(6));
        top.add(leftAligned(fileRow));
        top.add(Box.createVerticalStrut(12));
        top.add(leftAligned(new JLabel("2. Preview")));
        top.add(Box.createVerticalStrut(6));

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        root.add(top, BorderLayout.NORTH);
        root.add(previewCard, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private static JPanel leftAligned(java.awt.Component c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.add(c);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return p;
    }

    private void chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            fileField.setText(file.getName());
            loadPreview(file.toPath());
        }
    }

    private void saveTemplate() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(itemName.replace(' ', '_') + "s_template.csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                CsvUtil.write(chooser.getSelectedFile().toPath(), headers, List.of());
                JOptionPane.showMessageDialog(this, "Template saved. Fill it in with Excel, then save as CSV.");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Could not save the template:\n" + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Reads the file, validates every row, and fills the preview table. */
    void loadPreview(Path file) {
        previewModel.setRowCount(0);
        onNewPreview.run();
        validItems.clear();
        validRowNumbers.clear();
        importButton.setEnabled(false);

        List<String[]> rows;
        try {
            rows = CsvUtil.read(file);
        } catch (IOException ex) {
            showMessage("Could not read the file: " + ex.getMessage(), false);
            return;
        }
        if (rows.isEmpty()) {
            showMessage("The file is empty.", false);
            return;
        }
        if (!headerMatches(rows.get(0))) {
            showMessage("This file doesn't match the template. The first row must be: "
                    + String.join(", ", headers) + ". Use \"Download template\".", false);
            return;
        }

        List<String> problems = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            int rowNumber = i; // row 1 = first row under the header
            String[] values = Arrays.copyOf(rows.get(i), headers.length); // pad missing columns
            for (int c = 0; c < values.length; c++) {
                values[c] = values[c] == null ? "" : values[c].trim();
            }
            Object[] tableRow = new Object[headers.length + 2];
            tableRow[0] = rowNumber;
            System.arraycopy(values, 0, tableRow, 1, values.length);
            for (int c = 0; c < headers.length; c++) {
                if (headers[c].toLowerCase(java.util.Locale.ENGLISH).contains("password") && !values[c].isEmpty()) {
                    tableRow[c + 1] = "\u2022\u2022\u2022\u2022\u2022\u2022"; // never show passwords on screen
                }
            }
            try {
                validItems.add(parser.parse(values));
                validRowNumbers.add(rowNumber);
                tableRow[tableRow.length - 1] = "Ready";
            } catch (IllegalArgumentException ex) {
                tableRow[tableRow.length - 1] = ex.getMessage();
                problems.add("Row " + rowNumber + ": " + ex.getMessage());
            }
            previewModel.addRow(tableRow);
        }

        int total = rows.size() - 1;
        if (problems.isEmpty()) {
            showMessage("All " + total + " rows are ready to import.", true);
        } else {
            String first = problems.get(0) + (problems.size() > 1 ? " (+" + (problems.size() - 1) + " more)" : "");
            showMessage("<html>Validation: " + escape(first) + "<br>" + validItems.size() + " rows ready, "
                    + problems.size() + " row(s) will be skipped.</html>", false);
        }
        importButton.setEnabled(!validItems.isEmpty());
    }

    private boolean headerMatches(String[] header) {
        if (header.length < headers.length) {
            return false;
        }
        for (int i = 0; i < headers.length; i++) {
            if (!headers[i].equalsIgnoreCase(header[i].trim())) {
                return false;
            }
        }
        return true;
    }

    private void importRows() {
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR)); // e.g. hashing passwords
        List<String> failures = new ArrayList<>();
        int saved = 0;
        for (int i = 0; i < validItems.size(); i++) {
            try {
                saver.save(validItems.get(i));
                saved++;
            } catch (SQLException ex) {
                failures.add("Row " + validRowNumbers.get(i) + ": " + dbErrorText.apply(ex));
            }
        }
        importedCount = saved;
        setCursor(java.awt.Cursor.getDefaultCursor());
        StringBuilder sb = new StringBuilder("Imported " + saved + " " + itemName + (saved == 1 ? "." : "s."));
        if (!failures.isEmpty()) {
            sb.append("\n\nNot saved:\n");
            failures.stream().limit(10).forEach(f -> sb.append("• ").append(f).append('\n'));
            if (failures.size() > 10) {
                sb.append("...and ").append(failures.size() - 10).append(" more.");
            }
        }
        JOptionPane.showMessageDialog(this, sb.toString(), "Import finished",
                failures.isEmpty() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        dispose();
    }

    private void showMessage(String text, boolean ok) {
        message.setText(text);
        message.setForeground(ok ? OK_GREEN : ERROR_RED);
        message.setFont(message.getFont().deriveFont(Font.BOLD));
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Draws the Status cell as a rounded pill: green for "Ready", red for a problem. */
    private static final class StatusPill extends javax.swing.table.DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private boolean ok;

        @Override
        public java.awt.Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            ok = "Ready".equals(value);
            setForeground(ok ? new java.awt.Color(0x2E7D32) : UiTheme.ERROR_RED);
            setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
            setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 8));
            setToolTipText(value == null ? null : value.toString());
            return this;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            int textW = getFontMetrics(getFont()).stringWidth(getText());
            int w = Math.min(getWidth() - 16, textW + 28);
            int h = 26;
            g2.setColor(ok ? new java.awt.Color(0xDDF3DF) : new java.awt.Color(0xFDE4E8));
            g2.fillRoundRect(12, (getHeight() - h) / 2, w, h, h, h);
            g2.setColor(ok ? new java.awt.Color(0xB9E2BD) : new java.awt.Color(0xF6BFC9));
            g2.drawRoundRect(12, (getHeight() - h) / 2, w, h, h, h);
            g2.dispose();
            setOpaque(false);
            super.paintComponent(g);
            setOpaque(true);
        }
    }
}
