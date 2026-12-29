package com.enemyhealth;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Objects;

/** Draws the current target with the previous ones beside, above or below it. */
final class TargetStrip
{
    /** What a row needs besides the room for its text: a thin bar, or the frame of a thick one. */
    private static final int THIN_EXTRA = 16, THICK_EXTRA = 12;
    /** How far the current enemy's frame reaches from the outline of its thick bar. */
    private static final int FRAME = 4;
    /** The empty space around a bar, both sides together. */
    static final int MARGIN = 17;
    /** The room a thick bar leaves on both sides of what is inside it. */
    private static final int PADDING = 3;
    private static final int RED = 0xff0000, WHITE = 0xfffef7;
    /** Where a name starts, from the left side of its room. */
    private static final int NAME_X = 1;
    /** The space between the name, the health and the percentage. */
    private static final int GAP = 5;

    private TargetStrip() {}

    /** Every enemy gets the same room, so nothing changes size during a fight. */
    static Dimension size(BarStyle style)
    {
        int cell = style.width + MARGIN, row = row(style);
        return sideways(style) ? new Dimension(cell * style.enemies, row) : new Dimension(cell, row * style.enemies);
    }

    private static int row(BarStyle style)
    {
        if (style.boxed) return BoxedStrip.height();
        return Letters.ROOM + (style.thick ? THICK_EXTRA : THIN_EXTRA);
    }

    private static int barWidth(BarStyle style)
    {
        if (style.boxed) return BoxedStrip.barWidth(style);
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

    // A single bar is always the current enemy, so there is nothing to tell apart.
    private static boolean several(TargetTracker.Entry[] targets)
    {
        return Arrays.stream(targets).filter(Objects::nonNull).count() > 1;
    }

    static void paintBars(Graphics2D g, TargetTracker.Entry[] targets, Point[] fills, BarStyle style)
    {
        boolean several = several(targets);
        for (int i = 0; i < targets.length; i++)
        {
            if (targets[i] == null) continue;
            if (style.boxed)
            {
                BoxedStrip.paintBar(g, cell(i, style), fills[i], style);
                continue;
            }
            Point at = text(i, style);
            if (style.thick) thickBar(g, at.x - PADDING, at.y, barWidth(style), Letters.ROOM, fills[i], i == 0 && several);
            else bar(g, at.x, at.y + Letters.ROOM, barWidth(style), fills[i]);
        }
    }

    /** The names and the health, on top of bars that already have their final size. */
    static void paintText(Graphics2D g, TargetTracker.Entry[] targets, BarStyle style)
    {
        boolean several = several(targets);
        for (int i = 0; i < targets.length; i++)
        {
            if (targets[i] == null) continue;
            if (style.boxed) BoxedStrip.paintText(g, targets[i], cell(i, style), style, i == 0 && several);
            else cell(g, targets[i], text(i, style), style, i == 0 && several);
        }
    }

    private static Point cell(int index, BarStyle style)
    {
        boolean backwards = style.side == PreviousEnemies.LEFT || style.side == PreviousEnemies.ABOVE;
        int place = backwards ? style.enemies - 1 - index : index;
        return sideways(style) ? new Point(place * (style.width + MARGIN), 0) : new Point(0, place * row(style));
    }

    /** The top-left corner of the room for the text, which a thick bar fills. */
    private static Point text(int index, BarStyle style)
    {
        Point at = cell(index, style);
        // Every thick bar leaves room for the frame, so they all line up.
        at.translate(9, 1 + (style.thick ? FRAME : 0));
        return at;
    }

    /** The bottom-left corner of the current target's name, as the player sees it. */
    static Point name(BarStyle style)
    {
        if (style.boxed) return BoxedStrip.name(cell(0, style), style);
        Point at = text(0, style);
        // The game's letters start one pixel in.
        return new Point((int) (Math.round((at.x + NAME_X) * style.scale) + Math.round(style.scale)),
            (int) (Math.round(at.y * style.scale) + Math.round(Letters.BOTTOM * style.scale)));
    }

    private static String hp(TargetTracker.Entry target, int hp, boolean max, BarStyle style)
    {
        if (!target.known() || !style.hitpoints) return "";
        return hp + (max ? "/" + target.max : "");
    }

    private static void cell(Graphics2D g, TargetTracker.Entry target, Point at, BarStyle style, boolean marked)
    {
        String percent = "";
        // Without a known maximum, the percentage is the only reading there is.
        if (style.percentage || !target.known() && style.hitpoints)
        {
            percent = target.percent + "%";
        }

        // Make room for the longest numbers this enemy can show, so its name stays put as they change.
        boolean max = true;
        String mostPercent = percent.isEmpty() ? "" : "100%";
        int room = style.width - NAME_X;
        int numbers = numbers(hp(target, target.max, true, style), mostPercent);
        // Without enough room, the health that is left matters more than the most it can be.
        if (style.hitpoints && numbers > room)
        {
            max = false;
            numbers = numbers(hp(target, target.max, false, style), mostPercent);
        }
        int nameRoom = numbers == 0 ? room : room - GAP - numbers;

        String hp = hp(target, target.hp, max, style);
        int percentX = at.x + style.width + 1 - Letters.width(percent);
        int hpX = percentX - (percent.isEmpty() ? 0 : GAP) - Letters.width(hp);
        // A red name is hard to read on a thick bar, so there the frame marks it.
        int nameColor = marked && !style.thick ? RED : WHITE;
        text(g, Letters.fit(target.name, nameRoom), at.x + NAME_X, at.y, style, nameColor);
        text(g, hp, hpX, at.y, style, 0xfff8dc);
        text(g, percent, percentX, at.y, style, 0xfffef7);
    }

    /** The width of the health and the percentage. */
    private static int numbers(String hp, String percent)
    {
        return Letters.widest(hp) + (hp.isEmpty() || percent.isEmpty() ? 0 : GAP) + Letters.width(percent);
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
    private static void thickBar(Graphics2D g, int x, int y, int w, int h, Point fill, boolean framed)
    {
        int n = fill.x, damage = fill.y - n;
        if (framed) frame(g, x, y, w, h);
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
    private static void frame(Graphics2D g, int x, int y, int w, int h)
    {
        box(g, x - 5, y - 5, w + 10, h + 10, 0x120f0c);
        box(g, x - 3, y - 3, w + 6, h + 6, RED);
        box(g, x - 2, y - 2, w + 4, h + 4, 0x120f0c);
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

    private static void text(Graphics2D g, String value, int x, int y, BarStyle style, int rgb)
    {
        if (value.isEmpty()) return;
        BarOverlay.draw(g, Letters.draw(value, rgb, 0x100c08), Math.round(x * style.scale), Math.round(y * style.scale), style.scale);
    }

    static void box(Graphics2D g, int x, int y, int w, int h, int rgb)
    {
        g.setColor(new Color(rgb));
        g.fillRect(x, y, w, h);
    }
}
