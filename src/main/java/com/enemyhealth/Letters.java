package com.enemyhealth;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

/** The game's bold font. */
final class Letters
{
    /** The room that keeps the text in its middle, which is also how high a thick bar is. */
    static final int ROOM = 20;
    /** The line that text is drawn on, from the top of its room. */
    private static final int BASELINE = 15;
    /** From the top of the room to where the letters end. */
    static final int BOTTOM = BASELINE - 2;
    private static final Font FONT = FontManager.getRunescapeBoldFont();
    private static final FontMetrics METRICS = metrics();

    private Letters() {}

    private static FontMetrics metrics()
    {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        FontMetrics metrics = g.getFontMetrics(FONT);
        g.dispose();
        return metrics;
    }

    static int width(String value)
    {
        return METRICS.stringWidth(value);
    }

    /** The width with every digit as wide as the widest one. */
    static int widest(String numbers)
    {
        int digit = 0, width = 0;
        for (char c = '0'; c <= '9'; c++) digit = Math.max(digit, METRICS.charWidth(c));
        for (char c : numbers.toCharArray()) width += Character.isDigit(c) ? digit : METRICS.charWidth(c);
        return width;
    }

    static String fit(String name, int room)
    {
        if (width(name) <= room) return name;
        String cut = cut(name, room - width("..."));
        // With hardly any room, letters say more than dots.
        return cut.length() < 3 ? cut(name, room) : cut + "...";
    }

    private static String cut(String name, int room)
    {
        int end = name.length();
        while (end > 0 && width(name.substring(0, end)) > room) end--;
        return name.substring(0, end).trim();
    }

    /** The text with a shadow to its lower right. */
    static BufferedImage draw(String value, int rgb, int shadow)
    {
        BufferedImage line = new BufferedImage(width(value) + 2, ROOM + 1, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = line.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setFont(FONT);
        g.setColor(new Color(shadow));
        g.drawString(value, 1, BASELINE + 1);
        g.setColor(new Color(rgb));
        g.drawString(value, 0, BASELINE);
        g.dispose();
        return line;
    }
}
