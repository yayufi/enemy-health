package com.enemyhealth;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

/** Draws the current target. */
final class TargetStrip
{
    private static final int ROW = 36, THICK = 20, THICK_ROW = 32;
    /** The empty space above a thick bar or a box. */
    private static final int SPACE = 4;
    /** The empty space around a bar, both sides together. */
    static final int MARGIN = 17;
    private static final int NAME_X = 1, NAME_Y = 16;
    /** The room a thick bar leaves on both sides of what is inside it. */
    private static final int PADDING = 3;
    /** The native box: its height, its left side, and the room beside and above the bar in it. */
    private static final int BOX = 42, BOX_X = 5, INSET = 5, BAR_Y = 20, BAR = 17;
    private static final int WHITE = 0xfffef7, BOX_TEXT = 0xeaeaea;
    private static final Font BOLD = FontManager.getRunescapeBoldFont();
    /** The font of the game's own boss bar. */
    private static final Font SMALL = FontManager.getRunescapeSmallFont();

    private TargetStrip() {}

    /** Every enemy gets the same room, so nothing changes size during a fight. */
    static Dimension size(BarStyle style)
    {
        return new Dimension(style.width + MARGIN, style.boxed ? BOX + 2 * SPACE : style.thick ? THICK_ROW : ROW);
    }

    private static int barWidth(BarStyle style)
    {
        if (style.boxed) return style.width + 8 - 2 * INSET;
        return style.thick ? style.width + 2 * PADDING : style.width;
    }

    /** Where the green and the yellow part of an enemy's bar end, in pixels. */
    static Point fill(TargetTracker.Entry target, BarStyle style, int cycle)
    {
        int width = barWidth(style), green = pixels(target.health(), width);
        return new Point(green, style.damage ? Math.max(green, pixels(target.damage(cycle), width)) : green);
    }

    // Only a dead enemy has an empty bar, and only a full one a full bar.
    private static int pixels(double part, int width)
    {
        if (part <= 0) return 0;
        return part >= 1 ? width : Math.max(1, Math.min(width - 1, (int) Math.round(width * part)));
    }

    /** The bottom-left corner of the current target's name, as the player sees it. */
    static Point name(BarStyle style)
    {
        // The game's letters start one pixel in and end two above the line they are drawn on.
        // A name in the middle of a box moves with its length, so a box keeps the spot of the other styles.
        return new Point(9 + NAME_X + 1, NAME_Y - 2 + (style.boxed || style.thick ? SPACE : 0));
    }

    private static String health(TargetTracker.Entry target, int hp, int percent, boolean max, BarStyle style)
    {
        // Without a known maximum, the percentage is the only reading there is.
        if (!target.known()) return style.hitpoints || style.percentage ? percent + "%" : "";
        if (!style.hitpoints) return style.percentage ? percent + "%" : "";
        String most = max ? (style.boxed ? " / " : "/") + target.max : "";
        return hp + most + (style.percentage ? " (" + percent + "%)" : "");
    }

    /** A box is filled with the picture of a resource pack, or without one in our own color. */
    static void paint(Graphics2D g, TargetTracker.Entry target, Point fill, BarStyle style, BufferedImage pack)
    {
        g.setFont(style.boxed ? SMALL : BOLD);
        FontMetrics font = g.getFontMetrics();
        int room = style.boxed ? barWidth(style) : style.width - NAME_X;
        // Decided by the longest numbers this enemy can show, so nothing moves as they change.
        // Without enough room, the health that is left matters more than the most it can be.
        boolean max = widest(font, health(target, target.max, 100, true, style)) <= room;
        int most = widest(font, health(target, target.max, 100, max, style));
        String health = health(target, target.hp, target.percent, max, style);
        if (style.boxed)
        {
            box(g, fill, style, pack);
            String name = fit(font, target.name, room);
            text(g, name, middle(font, name, style), SPACE + 16, BOX_TEXT);
            text(g, health, middle(font, health, style), SPACE + BAR_Y + 14, BOX_TEXT);
            return;
        }
        int x = 9, y = 0;
        if (style.thick)
        {
            y = SPACE;
            thickBar(g, x - PADDING, y + 1, barWidth(style), fill);
        }
        else bar(g, x, y + 21, barWidth(style), fill);
        String name = fit(font, target.name, most == 0 ? room : room - 5 - most);
        int healthX = x + style.width + 1 - font.stringWidth(health);
        if (!style.thick)
        {
            outline(g, name, x + NAME_X, y + NAME_Y);
            outline(g, health, healthX, y + NAME_Y);
        }
        text(g, name, x + NAME_X, y + NAME_Y, WHITE);
        text(g, health, healthX, y + NAME_Y, 0xfff8dc);
    }

    /** Where text starts to stand in the middle of the box. */
    private static int middle(FontMetrics font, String text, BarStyle style)
    {
        return BOX_X + (int) Math.round((style.width + 8 - font.stringWidth(text)) / 2.0);
    }

    /** The width with every digit as wide as the widest one. */
    private static int widest(FontMetrics font, String numbers)
    {
        int digit = 0, width = 0;
        for (char c = '0'; c <= '9'; c++) digit = Math.max(digit, font.charWidth(c));
        for (char c : numbers.toCharArray()) width += Character.isDigit(c) ? digit : font.charWidth(c);
        return width;
    }

    private static String fit(FontMetrics font, String name, int room)
    {
        if (font.stringWidth(name) <= room) return name;
        int end = Math.min(name.length(), Math.max(0, room));
        while (end > 0 && font.stringWidth(name.substring(0, end) + "...") > room) end--;
        return end == 0 ? "" : name.substring(0, end).trim() + "...";
    }

    private static void bar(Graphics2D g, int x, int y, int w, Point fill)
    {
        int h = 7, n = fill.x, damage = fill.y - n;
        lowerEdge(g, x, y + h + 1, w);
        empty(g, x, y, w, h);
        if (damage > 0)
        {
            box(g, x + n, y, damage, h, 0xc79a1c);
            box(g, x + n, y, damage, 1, 0xf2dc62);
            box(g, x + n, y + 1, damage, h / 2 - 1, 0xdfb52c);
            box(g, x + n, y + h - 1, damage, 1, 0x8c6712);
        }
        if (n == 0) return;
        box(g, x, y, n, h, 0x259334);
        box(g, x, y, n, 1, 0x68c74c);
        box(g, x, y + 1, n, h / 2 - 1, 0x3caa38);
        box(g, x, y + h - 1, n, 1, 0x176722);
        box(g, x + n - 1, y, 1, h, 0x80cd58);
    }

    /** The same bar with plain, darker colors, so the text on it stays easy to read. */
    private static void thickBar(Graphics2D g, int x, int y, int w, Point fill)
    {
        int h = THICK, n = fill.x, damage = fill.y - n;
        lowerEdge(g, x, y + h + 1, w);
        empty(g, x, y, w, h);
        if (damage > 0)
        {
            box(g, x + n, y, damage, h, 0xc79a1c);
            box(g, x + n, y, damage, 1, 0xf2dc62);
            box(g, x + n, y + h - 1, damage, 1, 0x8c6712);
        }
        if (n == 0) return;
        box(g, x, y, n, h, 0x1f7f2c);
        box(g, x, y, n, 1, 0x4fa83c);
        box(g, x, y + h - 1, n, 1, 0x176722);
        box(g, x + n - 1, y, 1, h, 0x80cd58);
    }

    /** A box with the bar in its lower half. The game repeats the picture of a pack from the top left too. */
    private static void box(Graphics2D g, Point fill, BarStyle style, BufferedImage pack)
    {
        int x = BOX_X + INSET, y = SPACE + BAR_Y, w = barWidth(style);
        box(g, BOX_X, SPACE, style.width + 8, BOX, 0x191511);
        Rectangle inside = new Rectangle(BOX_X + 1, SPACE + 1, style.width + 6, BOX - 2);
        g.setPaint(pack == null ? new Color(0x3e3529)
            : new TexturePaint(pack, new Rectangle(inside.x, inside.y, pack.getWidth(), pack.getHeight())));
        g.fill(inside);
        box(g, x - 1, y - 1, w + 2, BAR + 2, 0x191511);
        box(g, x, y, w, BAR, 0x691c18);
        box(g, x, y, fill.y, BAR, 0xc79a1c);
        box(g, x, y, fill.x, BAR, 0x1f7f2c);
    }

    private static void lowerEdge(Graphics2D g, int x, int y, int w)
    {
        box(g, x, y, w, 1, 0x655542);
    }

    /** The outline and the red left behind by lost health. */
    private static void empty(Graphics2D g, int x, int y, int w, int h)
    {
        box(g, x - 1, y - 1, w + 2, h + 2, 0x120f0c);
        box(g, x, y, w, h, 0x691c18);
        box(g, x, y, w, 1, 0x431313);
    }

    /** Keeps text with only the game behind it readable on snow. */
    private static void outline(Graphics2D g, String value, int x, int y)
    {
        g.setColor(Color.BLACK);
        g.drawString(value, x - 1, y);
        g.drawString(value, x + 1, y);
        g.drawString(value, x, y - 1);
        g.drawString(value, x, y + 1);
    }

    private static void text(Graphics2D g, String value, int x, int y, int rgb)
    {
        g.setColor(Color.BLACK);
        g.drawString(value, x + 1, y + 1);
        g.setColor(new Color(rgb));
        g.drawString(value, x, y);
    }

    private static void box(Graphics2D g, int x, int y, int w, int h, int rgb)
    {
        g.setColor(new Color(rgb));
        g.fillRect(x, y, w, h);
    }
}
