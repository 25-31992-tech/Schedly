package com.scheduler.ui;

import java.awt.Color;
import java.awt.Cursor;

import javax.swing.JButton;


public final class UiTheme {

    public static final Color PRIMARY = new Color(0x222222);
    public static final Color SIDEBAR_BG = new Color(0xF2F2F2);
    public static final Color BORDER = new Color(0xCCCCCC);
    public static final Color ERROR_RED = new Color(0xB00020);
    public static final Color OK_GREEN = new Color(0x1B7F3B);
    public static final Color MUTED = Color.GRAY;
    public static final String APP_NAME = "Schedly.";

    private UiTheme() { }


    public static JButton primary(JButton b) {
        b.setBackground(PRIMARY);
        b.setForeground(Color.WHITE);
        return b;
    }

    public static JButton link(JButton b) {
        b.setText("<html><u>" + b.getText() + "</u></html>");
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
