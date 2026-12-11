package com.scheduler.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

import javax.swing.JPanel;

/** A panel with rounded corners and a thin border: the form card, overview cards, the login note card. */
public class RoundedPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final int arc;
    private final Color fill;
    private final Color outline;

    public RoundedPanel(LayoutManager layout, int arc, Color fill, Color outline) {
        super(layout);
        this.arc = arc;
        this.fill = fill;
        this.outline = outline;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        if (outline != null) {
            g2.setColor(outline);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(0, 0, getWidth() - 2, getHeight() - 2, arc, arc);
        }
        g2.dispose();
    }

    /** Children with their own background would paint square corners: make panels inside see-through. */
    public static void seeThrough(java.awt.Container c) {
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof JPanel p && !(p instanceof RoundedPanel) && !(p instanceof BinderCard)) {
                p.setOpaque(false);
                seeThrough(p);
            }
        }
    }
}
