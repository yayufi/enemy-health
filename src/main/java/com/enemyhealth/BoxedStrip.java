package com.enemyhealth;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import static com.enemyhealth.TargetStrip.box;

/** Draws an enemy as a boxed bar with the name on its own line above the health. */
final class BoxedStrip
{
    /** The room for the name and for the health, and all of it with the lines. */
    private static final int NAME_ROOM = 18, BAR_ROOM = 17, BOX_HEIGHT = NAME_ROOM + BAR_ROOM + 7;
    /** The left side of the box, and the empty space above and below it. */
    private static final int LEFT = 5, SPACE = 4;
    /** From the side of the box to the inside of the bar: a line, the box, and the line around the bar. */
    private static final int INSET = 5;
    /** Where the name starts in the other layouts. */
    private static final int NAME_X = 11;
    private static final int LINE = 0x191511, BOX = 0x3e3529, WHITE = 0xeaeaea;
    private static final BufferedImage SWORD = glyph(
        "...............kkk", ".............kkkwk", "............kkswwk",
        "...........kkswwsk", "..........kkswwskk", ".........kkswwskk.",
        "........kkswwskk..", ".......kkswwskk...", ".kkk..kkswwskk....",
        ".khkkkkswwskk.....", ".kghkkswwskk......", ".kkghswwskk.......",
        "..kkghsskk........", "..kkoghkk.........", ".kkdokghk.........",
        "kkgokkkdk.........", "khgkk.kkk.........", "kkkk..............");

    private BoxedStrip() {}

    static int height()
    {
        return BOX_HEIGHT + 2 * SPACE;
    }

    static int barWidth(BarStyle style)
    {
        return style.width + 8 - 2 * INSET;
    }

    static void paintBar(Graphics2D g, Point cell, Point fill, BarStyle style)
    {
        int left = cell.x + LEFT, top = cell.y + SPACE;
        int x = left + INSET, y = top + NAME_ROOM + 2, w = barWidth(style), h = BAR_ROOM;
        box(g, left, top, style.width + 8, BOX_HEIGHT, LINE);
        box(g, left + 1, top + 1, style.width + 6, BOX_HEIGHT - 2, BOX);
        box(g, x - 1, y - 1, w + 2, h + 2, LINE);
        box(g, x, y, w, h, 0x691c18);
        box(g, x, y, fill.y, h, 0xc79a1c);
        box(g, x, y, fill.x, h, 0x1f7f2c);
    }

    /**
     * The spot that stays put when the settings change. A name in the middle moves with its length, so
     * this is where the other layouts have their name, on the line that this one stands on.
     */
    static Point name(Point cell, BarStyle style)
    {
        double top = cell.y + SPACE + 1 + (NAME_ROOM - Letters.ROOM) / 2.0;
        return new Point((int) Math.round((cell.x + NAME_X) * style.scale),
            (int) (Math.round(top * style.scale) + Math.round(Letters.BOTTOM * style.scale)));
    }

    /** The sword on the left marks the current enemy beside others. A single one doesn't need it. */
    static void paintText(Graphics2D g, TargetTracker.Entry target, Point cell, BarStyle style, boolean sword)
    {
        int room = barWidth(style);
        int swordRoom = sword ? SWORD.getWidth() + 2 : 0;
        String name = Letters.fit(target.name, room - swordRoom);
        text(g, name, cell, SPACE + 1, NAME_ROOM, style, swordRoom);
        if (sword)
        {
            double top = cell.y + SPACE + 1 + (NAME_ROOM - SWORD.getHeight()) / 2.0;
            BarOverlay.draw(g, SWORD, Math.round((cell.x + LEFT + INSET) * style.scale), Math.round(top * style.scale), style.scale);
        }

        // Decided by the longest numbers this enemy can show, so nothing changes size during a fight.
        // Without enough room, the health that is left matters more than the most it can be.
        boolean max = Letters.widest(health(target, target.max, 100, true, style)) <= room;
        text(g, health(target, target.hp, target.percent, max, style), cell,
            SPACE + NAME_ROOM + 3, BAR_ROOM, style, 0);
    }

    /** Written the way the game does it, such as 96 / 150. */
    private static String health(TargetTracker.Entry target, int hp, int percent, boolean max, BarStyle style)
    {
        // Without a known maximum, the percentage is the only reading there is.
        if (!target.known()) return style.percentage || style.hitpoints ? percent + "%" : "";
        if (!style.hitpoints) return style.percentage ? percent + "%" : "";
        return hp + (max ? " / " + target.max : "") + (style.percentage ? " (" + percent + "%)" : "");
    }

    /** One line in the middle of its room, which starts this far down. A long name moves over for the sword. */
    private static void text(Graphics2D g, String value, Point cell, int y, int room, BarStyle style, int sword)
    {
        if (value.isEmpty()) return;
        int width = Letters.width(value);
        double x = cell.x + LEFT + Math.max((style.width + 8 - width) / 2.0, sword == 0 ? 0 : INSET + sword);
        double top = cell.y + y + (room - Letters.ROOM) / 2.0;
        BarOverlay.draw(g, Letters.draw(value, WHITE, 0), Math.round(x * style.scale), Math.round(top * style.scale), style.scale);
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
