package com.scheduler.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;

/**
 * The design's "desk calendar" look around every table: an orange band on top with
 * binder rings, rounded corners, and the table underneath. Drawn in code (no images).
 */
public class BinderCard extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int ARC = 44;
    private static final int RING_TOP = 0;      // rings start at the very top
    private static final int BAND_TOP = 34;     // orange band starts here
    private static final int BAND_HEIGHT = 50;  // ...and is this tall
    private static final int RING_W = 24;
    private static final int RING_H = 52;

    public BinderCard(JComponent content) {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(BAND_TOP + BAND_HEIGHT, 1, 1, 1));
        if (content instanceof JScrollPane sp) {
            sp.setBorder(BorderFactory.createEmptyBorder());
            sp.getViewport().setBackground(UiTheme.SAND);
            if (sp.getViewport().getView() instanceof JTable t) {
                style(t);
            }
        }
        add(content, BorderLayout.CENTER);
    }

    /**
     * Design look for a table: roomy rows, light text with a left margin, bold left-aligned headers.
     * Screens that draw their own cells (the week grid) keep their renderer.
     */
    public static void style(JTable t) {
        t.setFont(UiTheme.font(UiTheme.Weight.LIGHT, 15f));
        t.setRowHeight(Math.max(t.getRowHeight(), 46));
        t.setShowGrid(true);
        t.setGridColor(UiTheme.LINE);
        t.setBackground(UiTheme.SAND);
        t.setSelectionBackground(UiTheme.ORANGE_LIGHT);
        t.setSelectionForeground(UiTheme.TEXT);
        if (t.getDefaultRenderer(Object.class).getClass() == DefaultTableCellRenderer.UIResource.class
                || t.getDefaultRenderer(Object.class).getClass() == DefaultTableCellRenderer.class) {
            DefaultTableCellRenderer cells = new DefaultTableCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public java.awt.Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                        boolean focus, int row, int column) {
                    super.getTableCellRendererComponent(table, value, selected, false, row, column);
                    setHorizontalAlignment(LEFT);
                    setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 8));
                    return this;
                }
            };
            t.setDefaultRenderer(Object.class, cells);
            t.setDefaultRenderer(Number.class, cells);
            t.setDefaultRenderer(Integer.class, cells);
            t.setDefaultRenderer(Double.class, cells);
        }
        JTableHeader header = t.getTableHeader();
        header.setReorderingAllowed(false);
        header.setFont(UiTheme.font(UiTheme.Weight.BOLD, 15f));
        header.setBackground(UiTheme.SAND);
        header.setPreferredSize(new java.awt.Dimension(10, 46));
        TableCellRenderer original = header.getDefaultRenderer();
        header.setDefaultRenderer((table, value, selected, focus, row, column) -> {
            java.awt.Component c = original.getTableCellRendererComponent(table, value, selected, focus, row, column);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(SwingConstants.LEFT);
                l.setFont(UiTheme.font(UiTheme.Weight.BOLD, 15f));
                l.setBackground(UiTheme.SAND);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 1, UiTheme.LINE),
                        BorderFactory.createEmptyBorder(0, 16, 0, 8)));
            }
            return c;
        });
    }

    private RoundRectangle2D body() {
        return new RoundRectangle2D.Float(0, BAND_TOP, getWidth() - 1f, getHeight() - BAND_TOP - 1f, ARC, ARC);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D body = body();
        g2.setColor(UiTheme.SAND);
        g2.fill(body);
        // orange band = the top of the rounded body
        Area band = new Area(body);
        band.intersect(new Area(new Rectangle2D.Float(0, BAND_TOP, getWidth(), BAND_HEIGHT)));
        g2.setColor(UiTheme.ORANGE);
        g2.fill(band);
        g2.dispose();
    }

    /** Rings and the rounded outline go on top of the table, and the corners are trimmed. */
    @Override
    protected void paintChildren(Graphics g) {
        super.paintChildren(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D body = body();

        // hide the table's square corners behind the page color
        Area outside = new Area(new Rectangle2D.Float(0, BAND_TOP + BAND_HEIGHT, getWidth(), getHeight()));
        outside.subtract(new Area(body));
        Color page = getParent() != null ? getParent().getBackground() : UiTheme.CREAM;
        g2.setColor(page);
        g2.fill(outside);

        g2.setColor(UiTheme.LINE);
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(body);

        // binder rings, spread evenly
        int count = Math.max(3, Math.min(6, getWidth() / 200));
        float gap = getWidth() / (float) (count + 1);
        for (int i = 1; i <= count; i++) {
            int x = Math.round(gap * i - RING_W / 2f);
            g2.setColor(UiTheme.ORANGE);
            g2.fillRoundRect(x, RING_TOP, RING_W, RING_H, RING_W, RING_W);
            g2.setColor(new Color(0xF4F2F6));
            g2.fillRoundRect(x + 6, RING_TOP + 8, RING_W - 12, RING_H - 20, RING_W - 12, RING_W - 12);
        }
        g2.dispose();
    }
}
