package com.scheduler.ui;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

import com.scheduler.logic.AuthService;
import com.scheduler.logic.BackupService;
import com.scheduler.logic.BackupService.BackupFile;
import com.scheduler.model.User;

/**
 * Backup & Restore screen for the admin (REQ-11, "Data Backup").
 * All the file work is in BackupService; this class only shows buttons, the list and messages.
 */
public class BackupPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("MMM d, yyyy  h:mm:ss a");

    private final transient User signedIn;
    private final transient Runnable afterRestore;
    private transient BackupService service;
    private transient List<BackupFile> backups = new ArrayList<>();

    private final DefaultTableModel model = new DefaultTableModel(new Object[] {"Backup file", "Made on", "Size", "Kind"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel whereLabel = new JLabel(" ");
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton restoreSelected = new JButton("Restore");
    private final JButton deleteSelected = new JButton("Delete");
    private final JLabel selectedLabel = new JLabel("Click a backup in the list.");
    private final JLabel countLabel = new JLabel(" ");

    /**
     * @param afterRestore what to do after a restore (MainFrame logs out, because the
     *                     accounts in the restored data may be different)
     */
    public BackupPanel(User signedIn, Runnable afterRestore) {
        super(new BorderLayout(32, 14));
        this.signedIn = signedIn;
        this.afterRestore = afterRestore;
        // Person 1's design: buttons on top, backups in the "desk calendar" table,
        // and a card on the right for the selected backup.
        setBorder(BorderFactory.createEmptyBorder(20, 32, 20, 32));
        UiTheme.footnote(whereLabel);
        whereLabel.setForeground(UiTheme.MUTED);

        JButton backupNow = UiTheme.primary(new JButton("Create Backup"));
        backupNow.addActionListener(e -> backupNow());
        JButton saveCopy = UiTheme.secondary(new JButton("Save a copy to..."));
        saveCopy.setToolTipText("Save a backup anywhere, like a flash drive");
        saveCopy.addActionListener(e -> saveCopy());
        restoreSelected.addActionListener(e -> restoreSelected());
        JButton restoreFile = UiTheme.secondary(new JButton("Restore from file..."));
        restoreFile.addActionListener(e -> restoreFromFile());
        deleteSelected.addActionListener(e -> deleteSelected());
        JButton newTerm = UiTheme.secondary(new JButton("Start new term..."));
        newTerm.setToolTipText("Save this term's schedules as a backup, then clear classes and exams");
        newTerm.addActionListener(e -> startNewTerm());
        JButton openFolder = UiTheme.secondary(new JButton("Open folder"));
        openFolder.setToolTipText("Open the backups folder");
        openFolder.addActionListener(e -> openFolder());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        for (JButton b : new JButton[] {backupNow, saveCopy, restoreFile, newTerm, openFolder}) {
            b.setPreferredSize(new java.awt.Dimension(b.getPreferredSize().width + 8, 46));
            buttons.add(b);
        }

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setPreferredWidth(320);
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());

        UiTheme.footnote(countLabel);
        JPanel notes = new JPanel();
        notes.setLayout(new BoxLayout(notes, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {countLabel, whereLabel, statusLabel}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            notes.add(c);
        }
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 20, 0, 0));

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(new BinderCard(new JScrollPane(table)), BorderLayout.CENTER);
        center.add(notes, BorderLayout.SOUTH);

        add(buttons, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(buildSelectedCard(), BorderLayout.EAST);
        refresh();
    }

    /** Right-hand card: which backup is picked, the warning, and Restore / Delete. */
    private JPanel buildSelectedCard() {
        JLabel title = new JLabel("Selected Backup", JLabel.CENTER);
        title.setFont(UiTheme.font(UiTheme.Weight.BOLD, 22f));
        title.setBorder(BorderFactory.createEmptyBorder(22, 16, 14, 16));
        JPanel bar = new JPanel();
        bar.setBackground(UiTheme.ORANGE);
        bar.setPreferredSize(new java.awt.Dimension(10, 9));
        JPanel head = new JPanel(new BorderLayout());
        head.add(title, BorderLayout.CENTER);
        head.add(bar, BorderLayout.SOUTH);

        selectedLabel.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
        JLabel warning = new JLabel("<html><div style='width:190px'>Restoring replaces ALL current data. "
                + "A backup of the current data is made first, and you will be logged out.</div></html>");
        warning.setFont(UiTheme.font(UiTheme.Weight.REGULAR, 13f));
        warning.setForeground(UiTheme.ERROR_RED);
        RoundedPanel warnBox = new RoundedPanel(new BorderLayout(), 20, new java.awt.Color(0xFDECEF), UiTheme.ERROR_RED);
        warnBox.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        warnBox.add(warning);

        UiTheme.primary(restoreSelected);
        UiTheme.danger(deleteSelected);
        JPanel actions = new JPanel(new java.awt.GridLayout(1, 2, 8, 0));
        restoreSelected.setPreferredSize(new java.awt.Dimension(100, 44));
        actions.add(restoreSelected);
        actions.add(deleteSelected);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(16, 20, 20, 20));
        for (JComponent c : new JComponent[] {selectedLabel, warnBox, actions}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            body.add(c);
            body.add(Box.createVerticalStrut(14));
        }

        RoundedPanel card = new RoundedPanel(new BorderLayout(), 48, UiTheme.SAND, UiTheme.LINE);
        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        RoundedPanel.seeThrough(card);
        bar.setOpaque(true);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setPreferredSize(new java.awt.Dimension(330, 0));
        wrapper.setBorder(BorderFactory.createEmptyBorder(34, 0, 0, 0)); // level with the table's orange band
        wrapper.add(card, BorderLayout.NORTH);
        return wrapper;
    }

    /** Overridden in tests to use a temporary database. */
    protected BackupService createService() throws SQLException {
        return new BackupService();
    }

    @Override
    public void refresh() {
        try {
            if (service == null) {
                service = createService();
            }
            whereLabel.setText("Your data: " + service.getDbFile() + "     Backups: " + service.getFolder());
            backups = service.listBackups();
        } catch (SQLException | IOException e) {
            backups = new ArrayList<>();
            status("Could not read the backups: " + e.getMessage(), false);
        }
        model.setRowCount(0);
        for (BackupFile b : backups) {
            model.addRow(new Object[] {b.getName(), b.made().format(SHOW), BackupService.readableSize(b.sizeBytes()),
                    b.getKind()});
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean picked = table.getSelectedRow() >= 0;
        restoreSelected.setEnabled(picked);
        deleteSelected.setEnabled(picked);
        BackupFile b = selected();
        selectedLabel.setText(b == null ? "Click a backup in the list."
                : "<html><div style='width:200px'>Selected: <b>" + b.getName() + "</b><br>" + b.getKind() + "</div></html>");
        countLabel.setText(backups.size() + (backups.size() == 1 ? " backup" : " backups")
                + " \u00b7 Click a row to select it.");
    }

    private BackupFile selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : backups.get(table.convertRowIndexToModel(row));
    }

    // ---------- Actions ----------

    private void backupNow() {
        try {
            Path made = service.backupNow();
            refresh();
            selectByName(made.getFileName().toString());
            status("Backup saved: " + made.getFileName(), true);
        } catch (SQLException | IOException e) {
            status("Backup failed: " + e.getMessage(), false);
        }
    }

    private void saveCopy() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save a copy of the data");
        chooser.setSelectedFile(new File("scheduly_backup_" + LocalDate.now() + ".db"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File target = chooser.getSelectedFile();
        if (!target.getName().contains(".")) {
            target = new File(target.getPath() + ".db");
        }
        if (target.exists() && JOptionPane.showConfirmDialog(this, target.getName() + " already exists. Replace it?",
                "Replace file", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            service.saveCopyTo(target.toPath());
            status("Copy saved: " + target, true);
        } catch (SQLException | IOException e) {
            status("Could not save the copy: " + e.getMessage(), false);
        }
    }

    private void restoreSelected() {
        BackupFile b = selected();
        if (b != null) {
            restore(b.path(), b.getName() + " (" + b.made().format(SHOW) + ")");
        }
    }

    private void restoreFromFile() {
        JFileChooser chooser = new JFileChooser(service.getFolder().toFile());
        chooser.setDialogTitle("Choose a backup to restore");
        chooser.setFileFilter(new FileNameExtensionFilter("Database backups (*.db, *.sqlite)", "db", "sqlite", "sqlite3"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            restore(f.toPath(), f.getName());
        }
    }

    private void restore(Path file, String label) {
        try {
            service.checkBackup(file); // say what's wrong BEFORE asking for the password
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Can't restore this file", JOptionPane.WARNING_MESSAGE);
            return;
        } catch (SQLException | IOException e) {
            JOptionPane.showMessageDialog(this, "Could not read that file: " + e.getMessage(), "Can't restore this file",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!confirmWithPassword("<html>Restore <b>" + label + "</b>?<br><br>"
                + "All current data (people, rooms, schedules, exams and accounts) will be replaced.<br>"
                + "A safety copy of the current data is saved first.<br><br>"
                + "Enter <b>your</b> password (" + signedIn.getUsername() + ") to confirm:</html>")) {
            return;
        }
        try {
            Path safety = service.restore(file);
            JOptionPane.showMessageDialog(this, "<html>Restore done.<br><br>Your old data was saved as <b>"
                    + safety.getFileName() + "</b> in case you need it back.<br><br>Please log in again.</html>",
                    "Restore complete", JOptionPane.INFORMATION_MESSAGE);
            afterRestore.run();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Can't restore this file", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException | IOException e) {
            JOptionPane.showMessageDialog(this, "Restore failed, your current data was not changed.\n" + e.getMessage(),
                    "Restore failed", JOptionPane.ERROR_MESSAGE);
            refresh();
        }
    }

    /** New semester or school year: archive the schedules, then clear them. */
    private void startNewTerm() {
        int[] counts;
        try {
            counts = service.countSchedules();
        } catch (SQLException e) {
            status("Could not read the schedules: " + e.getMessage(), false);
            return;
        }
        if (counts[0] == 0 && counts[1] == 0) {
            JOptionPane.showMessageDialog(this, "There are no class schedules or exams to clear. You're ready for the new term.",
                    "Start new term", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTextField labelField = new JTextField(BackupService.suggestTermLabel(LocalDate.now()), 20);
        JPanel ask = new JPanel(new BorderLayout(0, 8));
        ask.add(new JLabel("<html><div style='width:380px'>This will clear <b>" + counts[0] + " class meeting(s)</b> and <b>"
                + counts[1] + " exam(s)</b> so you can make the new term's schedule.<br><br>"
                + "Teachers, students, rooms, time slots, subjects, sections and accounts are kept.<br>"
                + "The old schedules are saved as a backup first. Restore it anytime to see the old term.<br><br>"
                + "Name of the term that is ending:</div></html>"), BorderLayout.NORTH);
        ask.add(labelField, BorderLayout.CENTER);
        if (JOptionPane.showConfirmDialog(this, ask, "Start new term", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        if (!confirmWithPassword("<html>Clear all class schedules and exams for <b>" + labelField.getText().trim()
                + "</b>?<br><br>Enter <b>your</b> password (" + signedIn.getUsername() + ") to confirm:</html>",
                "Confirm new term", "Nothing was cleared.")) {
            return;
        }
        try {
            Path archive = service.startNewTerm(labelField.getText());
            refresh();
            selectByName(archive.getFileName().toString());
            JOptionPane.showMessageDialog(this, "<html>New term started. Class schedules and exams are now empty.<br><br>"
                    + "The old term was saved as <b>" + archive.getFileName() + "</b>.</html>",
                    "Start new term", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException | IOException e) {
            status("Could not start the new term (nothing was cleared): " + e.getMessage(), false);
        }
    }

    private void deleteSelected() {
        BackupFile b = selected();
        if (b == null || JOptionPane.showConfirmDialog(this, "Delete the backup " + b.getName() + "? This cannot be undone.",
                "Delete backup", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            service.delete(b);
            refresh();
            status("Deleted " + b.getName(), true);
        } catch (IOException e) {
            status("Could not delete it: " + e.getMessage(), false);
        }
    }

    private void openFolder() {
        try {
            File dir = service.getFolder().toFile();
            dir.mkdirs();
            Desktop.getDesktop().open(dir);
        } catch (IOException | UnsupportedOperationException e) {
            status("Open this folder yourself: " + service.getFolder(), false);
        }
    }

    // ---------- helpers ----------

    /** Same idea as deleting an account: type your own password for a risky action. */
    protected boolean confirmWithPassword(String message) {
        return confirmWithPassword(message, "Confirm restore", "Nothing was restored.");
    }

    protected boolean confirmWithPassword(String message, String title, String cancelledText) {
        JPasswordField pw = new JPasswordField(18);
        pw.addAncestorListener(new AncestorListener() {
            @Override public void ancestorAdded(AncestorEvent e) { pw.requestFocusInWindow(); }
            @Override public void ancestorRemoved(AncestorEvent e) { }
            @Override public void ancestorMoved(AncestorEvent e) { }
        });
        JPanel ask = new JPanel(new BorderLayout(0, 8));
        ask.add(new JLabel(message), BorderLayout.NORTH);
        ask.add(pw, BorderLayout.CENTER);
        int answer = JOptionPane.showConfirmDialog(this, ask, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
        char[] typed = pw.getPassword();
        try {
            if (answer != JOptionPane.OK_OPTION) {
                return false;
            }
            if (!new AuthService().checkPassword(signedIn.getId(), typed)) {
                JOptionPane.showMessageDialog(this, "Incorrect password. " + cancelledText, title,
                        JOptionPane.WARNING_MESSAGE);
                return false;
            }
            return true;
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not check the password: " + e.getMessage());
            return false;
        } finally {
            Arrays.fill(typed, '\0');
        }
    }

    private void selectByName(String name) {
        for (int r = 0; r < table.getRowCount(); r++) {
            if (name.equals(table.getValueAt(r, 0))) {
                table.setRowSelectionInterval(r, r);
                return;
            }
        }
    }

    private void status(String text, boolean ok) {
        statusLabel.setForeground(ok ? UiTheme.OK_GREEN : UiTheme.ERROR_RED);
        statusLabel.setText(text);
    }
}
