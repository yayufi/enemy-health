package com.enemyhealth;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Objects;
import net.runelite.client.ui.FontManager;

/** Draws the current target with the previous ones beside, above or below it. */
final class TargetStrip
{
    private static final int ROW = 36, THICK = 20, THICK_ROW = 32;
    /** How far the current enemy's frame reaches from the outline of its thick bar. */
    private static final int FRAME = 4;
    /** The empty space around a bar, both sides together. */
    static final int MARGIN = 17;
    private static final int NAME_X = 21, NAME_Y = 16;
    /** The room a thick bar leaves on both sides of what is inside it. */
    private static final int PADDING = 3;
    private static final int RED = 0xff0000, WHITE = 0xfffef7;
    private static final Font BOLD = FontManager.getRunescapeBoldFont();
    private static final Font BODY = FontManager.getRunescapeFont();
    private static final Font SMALL = FontManager.getRunescapeSmallFont();
    private static final BufferedImage SWORD = glyph(
        "...............kkk", ".............kkkwk", "............kkswwk",
        "...........kkswwsk", "..........kkswwskk", ".........kkswwskk.",
        "........kkswwskk..", ".......kkswwskk...", ".kkk..kkswwskk....",
        ".khkkkkswwskk.....", ".kghkkswwskk......", ".kkghswwskk.......",
        "..kkghsskk........", "..kkoghkk.........", ".kkdokghk.........",
        "kkgokkkdk.........", "khgkk.kkk.........", "kkkk..............");

    private TargetStrip() {}

    /** Every enemy gets the same room, so nothing changes size during a fight. */
    static Dimension size(BarStyle style)
    {
        int cell = style.width + MARGIN, row = row(style);
        return sideways(style) ? new Dimension(cell * style.enemies, row) : new Dimension(cell, row * style.enemies);
    }

    private static int row(BarStyle style)
    {
        return style.thick ? THICK_ROW : ROW;
    }

    private static int barWidth(BarStyle style)
    {
        return style.thick ? style.width + 2 * PADDING : style.width;
    }

    private static boolean sideways(BarStyle style)
    {
        return style.side == PreviousEnemies.LEFT || style.side == PreviousEnemies.RIGHT;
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

    static void paint(Graphics2D g, TargetTracker.Entry[] targets, Point[] fills, BarStyle style)
    {
        // A single bar is always the current enemy, so there is nothing to tell apart.
        boolean several = Arrays.stream(targets).filter(Objects::nonNull).count() > 1;
        for (int i = 0; i < targets.length; i++)
        {
            if (targets[i] == null) continue;
            Point at = cell(i, style);
            cell(g, targets[i], fills[i], at.x, at.y, style, i == 0, several);
        }
    }

    private static Point cell(int index, BarStyle style)
    {
        boolean backwards = style.side == PreviousEnemies.LEFT || style.side == PreviousEnemies.ABOVE;
        int place = backwards ? style.enemies - 1 - index : index;
        return sideways(style) ? new Point(place * (style.width + MARGIN), 0) : new Point(0, place * row(style));
    }

    /** The bottom-left corner of the current target's name, as the player sees it. */
    static Point name(BarStyle style)
    {
        Point at = cell(0, style);
        // The game's letters start one pixel in and end two above the line they are drawn on.
        at.translate(9 + NAME_X + 1, NAME_Y - 2 + (style.thick ? FRAME : 0));
        return at;
    }

    private static String hp(TargetTracker.Entry target, int hp, boolean estimated, BarStyle style)
    {
        if (!target.known()) return "";
        return (style.currentHealth ? (estimated ? "~" : "") + hp : "") + (style.maxHealth ? "/" + target.max : "");
    }

    private static void cell(Graphics2D g, TargetTracker.Entry target, Point fill, int x, int y, BarStyle style,
        boolean current, boolean several)
    {
        x += 9;
        if (style.thick)
        {
            // Every thick bar leaves room for the frame, so they all line up.
            y += FRAME;
            thickBar(g, x - PADDING, y + 1, barWidth(style), fill, current && several);
        }
        else bar(g, x, y + 21, barWidth(style), fill);
        // Only the current enemy has the sword. The other names start where it would be.
        int nameX = current ? NAME_X : 1;
        if (current) g.drawImage(SWORD, x, y + (style.thick ? 2 : 3), null);
        FontMetrics bold = g.getFontMetrics(BOLD), body = g.getFontMetrics(BODY), small = g.getFontMetrics(SMALL);
        String hp = hp(target, target.hp, target.estimated, style), percent = "";
        // Without a known maximum, the percentage is the only reading there is.
        if (style.percentage || !target.known() && style.currentHealth)
        {
            percent = (target.estimated && !target.known() ? "~" : "") + target.percent + "%";
        }

        // Make room for the longest numbers this enemy can show, so its name stays put as they change.
        // The game's health bar has at least 30 steps, so smaller amounts are never an estimate.
        String most = hp(target, target.max, target.estimated || target.max >= 30, style);
        int room = style.width - nameX;
        if (!percent.isEmpty()) room -= 5 + bold.stringWidth(target.known() ? "100%" : "~100%");
        if (!most.isEmpty()) room -= 5;
        // Bold is the easiest to read. Try smaller fonts for the health, then for the name, before cutting it short.
        int name = bold.stringWidth(target.name);
        Font hpFont = name + widest(bold, most) <= room ? BOLD : name + widest(body, most) <= room ? BODY : SMALL;
        room -= widest(g.getFontMetrics(hpFont), most);
        Font nameFont = name <= room ? BOLD : SMALL;

        int percentX = x + style.width + 1 - bold.stringWidth(percent);
        int hpX = percentX - (percent.isEmpty() ? 0 : 5) - g.getFontMetrics(hpFont).stringWidth(hp);
        // A red name is hard to read on a thick bar, so there the sword and the frame mark it.
        int nameColor = current && !style.thick ? RED : WHITE;
        text(g, nameFont, fit(g.getFontMetrics(nameFont), target.name, room), x + nameX, y + NAME_Y, nameColor);
        text(g, hpFont, hp, hpX, y + NAME_Y, 0xfff8dc);
        text(g, BOLD, percent, percentX, y + NAME_Y, 0xfffef7);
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
    private static void thickBar(Graphics2D g, int x, int y, int w, Point fill, boolean framed)
    {
        int h = THICK, n = fill.x, damage = fill.y - n;
        if (framed) frame(g, x, y, w);
        else lowerEdge(g, x, y + h + 1, w);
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

    /** Marks the current enemy's thick bar with a thin red line between two thicker black ones. */
    private static void frame(Graphics2D g, int x, int y, int w)
    {
        box(g, x - 5, y - 5, w + 10, THICK + 10, 0x120f0c);
        box(g, x - 3, y - 3, w + 6, THICK + 6, RED);
        box(g, x - 2, y - 2, w + 4, THICK + 4, 0x120f0c);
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

    private static void text(Graphics2D g, Font font, String value, int x, int y, int rgb)
    {
        g.setFont(font);
        g.setColor(new Color(0x100c08));
        g.drawString(value, x + 1, y + 1);
        g.setColor(new Color(rgb));
        g.drawString(value, x, y);
    }

    private static void box(Graphics2D g, int x, int y, int w, int h, int rgb)
    {
        g.setColor(new Color(rgb));
        g.fillRect(x, y, w, h);
    }

    private static BufferedImage glyph(String... rows)
    {
        int[] colors = {0x100d09, 0xffeaa3, 0xdd941d, 0x9f5715, 0xfdf5dc, 0xd5cbb3, 0x887d6a};
        BufferedImage icon = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++)
        {
            for (int x = 0; x < rows[y].length(); x++)
            {
                int index = "khgowsd".indexOf(rows[y].charAt(x));
                if (index >= 0) icon.setRGB(x, y, 0xff000000 | colors[index]);
            }
        }
        return icon;
    }
}
