package com.scheduler.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.util.Map;

import javax.swing.JComponent;

/**
 * The app logo from the design: a round clock, the app name in bold Poppins, and the
 * spaced-out "SMART SCHEDULE" tagline under it. Drawn in code, so it is sharp at any size.
 */
public class Logo extends JComponent {

    private static final long serialVersionUID = 1L;
    private final Color textColor;
    private final boolean withClock;
    private final Font nameFont;
    private final Font tagFont;

    /** Header version: white clock + white text. */
    public Logo(Color textColor, float nameSize) {
        this(textColor, nameSize, true);
    }

    public Logo(Color textColor, float nameSize, boolean withClock) {
        this.textColor = textColor;
        this.withClock = withClock;
        this.nameFont = UiTheme.font(UiTheme.Weight.BOLD, nameSize);
        Font tag = UiTheme.font(UiTheme.Weight.REGULAR, Math.max(9f, nameSize * 0.24f));
        this.tagFont = tag.deriveFont(Map.of(TextAttribute.TRACKING, 0.35f)); // letter-spaced
        setOpaque(false);
    }

    private int clockSize() {
        return withClock ? Math.round(nameFont.getSize2D() * 1.25f) : 0;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(nameFont);
        int gap = withClock ? Math.round(nameFont.getSize2D() * 0.3f) : 0;
        int w = clockSize() + gap + fm.stringWidth(UiTheme.APP_NAME) + 8;
        int h = Math.max(clockSize(), fm.getAscent() + getFontMetrics(tagFont).getHeight()) + 8;
        return new Dimension(w, h);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int x = 0;
        int mid = getHeight() / 2;
        if (withClock) {
            int d = clockSize();
            int top = mid - d / 2;
            g2.setColor(UiTheme.CREAM);
            g2.fillOval(0, top, d, d);
            g2.setColor(UiTheme.ORANGE);
            g2.setStroke(new BasicStroke(Math.max(3f, d / 11f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = d / 2;
            int cy = top + d / 2;
            g2.drawLine(cx, cy, cx, top + d / 5);            // hour hand up
            g2.drawLine(cx, cy, cx + d / 6, cy + d / 6);      // minute hand down-right
            x = d + Math.round(nameFont.getSize2D() * 0.3f);
        }
        FontMetrics fm = g2.getFontMetrics(nameFont);
        FontMetrics tm = g2.getFontMetrics(tagFont);
        // Poppins capitals fill about 70% of the ascent; the tagline sits right under the letters
        int capH = Math.round(fm.getAscent() * 0.72f);
        int gap = Math.max(3, Math.round(nameFont.getSize2D() * 0.12f));
        int blockH = capH + gap + tm.getAscent();
        int nameBase = mid - blockH / 2 + capH;
        g2.setColor(textColor);
        g2.setFont(nameFont);
        g2.drawString(UiTheme.APP_NAME, x, nameBase);
        g2.setFont(tagFont);
        g2.drawString(UiTheme.TAGLINE, x + Math.round(nameFont.getSize2D() * 0.04f), nameBase + gap + tm.getAscent());
        g2.dispose();
    }
}
