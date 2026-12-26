package com.enemyhealth;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

/** Draws the current target with the previous ones beside, above or below it. */
final class TargetStrip
{
    static final int ROW = 36;
    /** The empty space on both sides of a bar. Three standard bars fit beside the minimap in fixed mode. */
    static final int MARGIN = 17;
    private static final int NAME_X = 21, NAME_Y = 16;
    private static final int RED = 0xff0000, WHITE = 0xfffef7;
    private static final Font BOLD = FontManager.getRunescapeBoldFont();
    private static final Font BODY = FontManager.getRunescapeFont();
    private static final Font SMALL = FontManager.getRunescapeSmallFont();
    private static final BufferedImage SWORDS = glyph(
        "kkk............kkk", "kwkkk........kkkwk", "kwwskk......kkswwk",
        "kswwskk....kkswwsk", "kkswwskk..kkswwskk", ".kkswwskkkkswwskk.",
        "..kkswwskkswwskk..", "...kkswwskkwskk...", ".kkkkkswwskkkkkkk.",
        ".khkkkkswwskkkkhk.", ".kghkkkkswwskkhgk.", ".kkghswkkswwshgkk.",
        "..kkghsskksshgkk..", "..kkoghkkkkhgokk..", ".kkdokghkkhgkodkk.",
        "kkgokkkdkkdkkkogkk", "khgkk.kkkkkk.kkghk", "kkkk..........kkkk");

    private TargetStrip() {}

    /** Every enemy gets the same room, so nothing changes size during a fight. */
    static Dimension size(BarStyle style)
    {
        int cell = style.width + MARGIN;
        return sideways(style) ? new Dimension(cell * style.enemies, ROW) : new Dimension(cell, ROW * style.enemies);
    }

    private static boolean sideways(BarStyle style)
    {
        return style.side == PreviousEnemies.LEFT || style.side == PreviousEnemies.RIGHT;
    }

    /** Where the green and the yellow part of an enemy's bar end, in pixels. */
    static Point fill(TargetTracker.Entry target, BarStyle style, int cycle)
    {
        int green = pixels(target.health(), style.width);
        return new Point(green, style.damage ? Math.max(green, pixels(target.damage(cycle), style.width)) : green);
    }

    // Only a dead enemy has an empty bar, and only a full one a full bar.
    private static int pixels(double part, int width)
    {
        if (part <= 0) return 0;
        return part >= 1 ? width : Math.max(1, Math.min(width - 1, (int) Math.round(width * part)));
    }

    static void paint(Graphics2D g, TargetTracker.Entry[] targets, Point[] fills, BarStyle style)
    {
        for (int i = 0; i < targets.length; i++)
        {
            if (targets[i] == null) continue;
            Point at = cell(i, style);
            cell(g, targets[i], fills[i], at.x, at.y, style, i == 0 ? RED : WHITE);
        }
    }

    private static Point cell(int index, BarStyle style)
    {
        boolean backwards = style.side == PreviousEnemies.LEFT || style.side == PreviousEnemies.ABOVE;
        int place = backwards ? style.enemies - 1 - index : index;
        return sideways(style) ? new Point(place * (style.width + MARGIN), 0) : new Point(0, place * ROW);
    }

    /** The bottom-left corner of the current target's name, as the player sees it. */
    static Point name(BarStyle style)
    {
        Point at = cell(0, style);
        // The game's letters start one pixel in and end two above the line they are drawn on.
        at.translate(9 + NAME_X + 1, NAME_Y - 2);
        return at;
    }

    private static String hp(TargetTracker.Entry target, int hp, boolean estimated, BarStyle style)
    {
        if (!target.known()) return "";
        return (style.currentHealth ? (estimated ? "~" : "") + hp : "") + (style.maxHealth ? "/" + target.max : "");
    }

    private static void cell(Graphics2D g, TargetTracker.Entry target, Point fill, int x, int y, BarStyle style,
        int nameColor)
    {
        x += 9;
        g.drawImage(SWORDS, x, y + 3, null);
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
        int room = style.width - NAME_X;
        if (!percent.isEmpty()) room -= 5 + bold.stringWidth(target.known() ? "100%" : "~100%");
        if (!most.isEmpty()) room -= 5;
        // Try the smaller game font for the health, then for the name, before cutting the name short.
        int name = bold.stringWidth(target.name);
        Font hpFont = name + widest(body, most) <= room ? BODY : SMALL;
        room -= widest(g.getFontMetrics(hpFont), most);
        Font nameFont = name <= room ? BOLD : SMALL;

        int percentX = x + style.width + 1 - bold.stringWidth(percent);
        int hpX = percentX - (percent.isEmpty() ? 0 : 5) - g.getFontMetrics(hpFont).stringWidth(hp);
        text(g, nameFont, fit(g.getFontMetrics(nameFont), target.name, room), x + NAME_X, y + NAME_Y, nameColor);
        text(g, hpFont, hp, hpX, y + NAME_Y, 0xfff8dc);
        text(g, BOLD, percent, percentX, y + NAME_Y, 0xfffef7);
        bar(g, x, y + 21, style.width, fill);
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
        box(g, x - 1, y - 1, w + 2, h + 2, 0x120f0c);
        box(g, x, y + h + 1, w, 1, 0x655542);
        box(g, x, y, w, h, 0x691c18);
        box(g, x, y, w, 1, 0x431313);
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
