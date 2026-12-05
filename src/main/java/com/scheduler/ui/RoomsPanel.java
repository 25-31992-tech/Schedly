package com.scheduler.ui;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;

import com.scheduler.dao.CrudDao;
import com.scheduler.dao.RoomDAO;
import com.scheduler.logic.Validator;
import com.scheduler.model.Room;

/** Rooms screen. Lowering a capacity warns about bookings that would no longer fit (option B). */
public class RoomsPanel extends CrudPanel<Room> {

    private static final long serialVersionUID = 1L;

    private final transient RoomDAO dao = new RoomDAO();
    private final JTextField codeField = new JTextField();
    private final JTextField capacityField = new JTextField();
    private JLabel codeError;
    private JLabel capacityError;

    public RoomsPanel() {
        initialize();
    }

    @Override protected String getTitle() { return "Rooms"; }
    @Override protected String getItemName() { return "room"; }
    @Override protected String[] getColumnNames() { return new String[] {"ID", "Room code", "Capacity"}; }
    @Override protected CrudDao<Room> getDao() { return dao; }
    @Override protected int getId(Room r) { return r.getId(); }

    @Override
    protected Object[] toRow(Room r) {
        return new Object[] {r.getId(), r.getRoomCode(), r.getCapacity()};
    }

    @Override
    protected void buildForm() {
        codeError = addField("Room code", codeField);
        capacityError = addField("Capacity (seats)", capacityField);
    }

    @Override
    protected void fillForm(Room r) {
        codeField.setText(r.getRoomCode());
        capacityField.setText(String.valueOf(r.getCapacity()));
    }

    @Override
    protected void clearFormFields() {
        codeField.setText("");
        capacityField.setText("");
    }

    @Override
    protected Room readForm(int id) {
        boolean ok = showError(codeField, codeError, Validator.requireText(codeField.getText(), "Room code"));
        ok &= showError(capacityField, capacityError,
                Validator.validatePositiveInt(capacityField.getText(), "Capacity"));
        if (!ok) {
            return null;
        }
        return new Room(id, normalizeCode(codeField.getText()), Integer.parseInt(capacityField.getText().trim()));
    }

    /** "rm 002" -> "RM 002", so the same room can't be added twice with different casing. */
    private static String normalizeCode(String code) {
        return code.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ENGLISH);
    }

    /** OPTION B: when editing, warn if existing bookings would no longer fit, and let the admin decide. */
    @Override
    protected boolean confirmSave(Room room, boolean isNew) {
        if (isNew) {
            return true;
        }
        List<String> problems;
        try {
            problems = dao.findBookingsThatWouldNotFit(room.getId(), room.getCapacity());
        } catch (SQLException e) {
            return true; // couldn't check; the save itself will report any real error
        }
        if (problems.isEmpty()) {
            return true;
        }
        StringBuilder msg = new StringBuilder(room.getRoomCode() + " would be too small for "
                + problems.size() + " existing booking(s):\n\n");
        problems.stream().limit(8).forEach(p -> msg.append("• ").append(p).append('\n'));
        if (problems.size() > 8) {
            msg.append("...and ").append(problems.size() - 8).append(" more.\n");
        }
        msg.append("\nThose bookings will stay, but you should move them. Save anyway?");
        return JOptionPane.showConfirmDialog(this, msg.toString(), "Capacity warning",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    // ---------- CSV import ----------

    @Override
    protected String[] getCsvHeaders() {
        return new String[] {"Room code", "Capacity"};
    }

    @Override
    protected Room parseCsvRow(String[] values) {
        failIf(Validator.requireText(values[0], "Room code"));
        failIf(Validator.validatePositiveInt(values[1], "Capacity"));
        return new Room(0, normalizeCode(values[0]), Integer.parseInt(values[1]));
    }
}
