package com.enemyhealth;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

/** The layout of the game's own boss bar. */
public class NativeLookTest
{
    private static final int ORANGE = 0xffff981f, RED = 0xffff0000, GOLD = 0xffdd941d, WHITE = 0xffeaeaea, GREEN = 0xff1f7f2c, DAMAGE = 0xff747474;
    private int enemies = 1, width = 180;
    private HealthDisplay display = HealthDisplay.HITPOINTS;
    private BarLook look = BarLook.NATIVE;
    private PreviousEnemies side = PreviousEnemies.LEFT;

    private BarStyle style()
    {
        int enemies = this.enemies, width = this.width;
        HealthDisplay display = this.display;
        BarLook look = this.look;
        PreviousEnemies side = this.side;
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return enemies; }
            @Override public PreviousEnemies previousEnemies() { return side; }
            @Override public BarLook barStyle() { return look; }
            @Override public HealthDisplay healthDisplay() { return display; }
            @Override public int barWidth() { return width; }
        });
    }

    private static TargetTracker.Entry entry(String name, int hp, int max)
    {
        return new TargetTracker.Entry(name, hp, max, 100 * hp / max);
    }

    private static BufferedImage paint(BarStyle style, TargetTracker.Entry... targets)
    {
        return BarOverlay.paint(targets, BarOverlay.fills(targets, style, 0), style);
    }

    private static int count(BufferedImage image, int color)
    {
        int count = 0;
        for (int rgb : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
        {
            if (rgb == color) count++;
        }
        return count;
    }

    private static boolean same(BufferedImage a, BufferedImage b)
    {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++)
        {
            for (int x = 0; x < a.getWidth(); x++) if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        }
        return true;
    }

    @Test public void moreEnemiesNeverChangeTheBox()
    {
        assertEquals(new Dimension(197, 50), TargetStrip.size(style()));
        enemies = 2;
        assertEquals(new Dimension(2 * 197, 50), TargetStrip.size(style()));
    }

    @Test public void theHealthIsWrittenInFourWays()
    {
        int[] ink = new int[4];
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Cow", 367, 600), new TargetTracker.Entry("Cow", -1, -1, 62)})
        {
            for (HealthDisplay display : HealthDisplay.values())
            {
                this.display = display;
                ink[display.ordinal()] = count(paint(style(), target), WHITE);
            }
            // Without numbers, only the name is left.
            for (int i = 0; i < 3; i++) assertTrue(ink[i] > ink[HealthDisplay.NONE.ordinal()]);
            if (target.known()) assertTrue(ink[2] > ink[0] && ink[0] > ink[1]);
        }
    }

    @Test public void aSwordMarksTheCurrentEnemyBesideOthers()
    {
        enemies = 3;
        for (PreviousEnemies side : PreviousEnemies.values())
        {
            this.side = side;
            TargetTracker.Entry cow = entry("Cow", 5, 8).hitFrom(1, 0);
            BufferedImage alone = paint(style(), cow, null, null), all = paint(style(), cow, cow, cow);
            // Every name is white, and a single enemy needs no mark.
            for (int color : new int[]{RED, ORANGE, 0xffc79a1c})
            {
                assertEquals(0, count(alone, color));
                assertEquals(0, count(all, color));
            }
            assertTrue(count(all, DAMAGE) > 0 && count(all, GREEN) > 0);
            assertEquals(0, count(alone, GOLD));
            boolean end = side == PreviousEnemies.LEFT || side == PreviousEnemies.ABOVE;
            boolean row = side == PreviousEnemies.LEFT || side == PreviousEnemies.RIGHT;
            int x = end && row ? 2 * 197 : 0, y = end && !row ? 2 * 50 : 0;
            // At the left side of the current enemy's box and nowhere else.
            int name = 0;
            while (count(alone.getSubimage(x + name, y + 5, 1, 18), WHITE) == 0) name++;
            assertTrue(count(all, GOLD) > 0);
            assertEquals(count(all, GOLD), count(all.getSubimage(x + 10, y + 5, 18, 18), GOLD));
            // The name and everything else stay where they were.
            assertTrue(same(alone.getSubimage(x + name, y, 197 - name, 50), all.getSubimage(x + name, y, 197 - name, 50)));
            assertTrue(same(alone.getSubimage(x, y + 23, 197, 27), all.getSubimage(x, y + 23, 197, 27)));
        }
    }

    @Test public void theSwordNeverCoversTheNameOrTheBox()
    {
        enemies = 2;
        side = PreviousEnemies.RIGHT;
        for (int width : new int[]{BarStyle.MIN_WIDTH, 150, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
        for (String who : new String[]{"Cow", "Eldric the Ice King"})
        {
            this.width = width;
            TargetTracker.Entry king = new TargetTracker.Entry(who, 1111, 1500, 74);
            BufferedImage image = paint(style(), king, king);
            String at = who + " " + width;
            int cell = width + 17, room = 18, gold = 0, white = cell;
            for (int x = 0; x < cell; x++)
            {
                BufferedImage column = image.getSubimage(x, 5, 1, room);
                if (count(column, GOLD) > 0) gold = x;
                if (count(column, WHITE) > 0) white = Math.min(white, x);
            }
            assertTrue(at, gold > 0 && gold < white);
            // The lines around the box and the health below are the same as beside it.
            assertEquals(at, 0, count(image.getSubimage(cell, 0, cell, image.getHeight()), GOLD));
            for (int y = 4; y < image.getHeight() - 4; y++)
            {
                assertEquals(at, 0xff191511, image.getRGB(5, y));
                assertEquals(at, 0xff191511, image.getRGB(width + 12, y));
            }
            for (int x = 5; x < width + 13; x++) assertEquals(at, 0xff191511, image.getRGB(x, 4));
            int below = 5 + room;
            assertTrue(at, same(image.getSubimage(0, below, cell, image.getHeight() - below),
                image.getSubimage(cell, below, cell, image.getHeight() - below)));
        }
    }

    @Test public void everythingStaysInsideTheBox()
    {
        display = HealthDisplay.BOTH;
        for (int width : new int[]{BarStyle.MIN_WIDTH, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
        {
            this.width = width;
            BufferedImage image = paint(style(), new TargetTracker.Entry("Eldric the Ice King", 1111, 1500, 74));
            String at = "" + width;
            assertTrue(at, count(image, WHITE) > 0);
            for (int y = 0; y < image.getHeight(); y++)
            {
                for (int x = 0; x < image.getWidth(); x++)
                {
                    boolean box = x >= 5 && x < width + 13 && y >= 4 && y < image.getHeight() - 4;
                    assertEquals(at + " " + x + "," + y, box, image.getRGB(x, y) != 0);
                    // The line around the box is never covered.
                    boolean line = box && (x == 5 || x == width + 12 || y == 4 || y == image.getHeight() - 5);
                    if (line) assertEquals(at, 0xff191511, image.getRGB(x, y));
                }
            }
        }
    }

    /** How far the lowest pixel of this color is above the spot that stays put. */
    private static int above(BufferedImage image, int color, Point spot)
    {
        for (int y = image.getHeight() - 1; y >= 0; y--)
        {
            for (int x = 0; x < image.getWidth(); x++) if (image.getRGB(x, y) == color) return spot.y - y;
        }
        throw new AssertionError("no name");
    }

    @Test public void theNameStandsOnTheSameLineAsInTheOtherLayouts()
    {
        enemies = 3;
        // Only the name is written.
        display = HealthDisplay.NONE;
        for (PreviousEnemies side : PreviousEnemies.values())
        {
            this.side = side;
            look = BarLook.NATIVE;
            Point here = TargetStrip.name(style());
            int boxed = above(paint(style(), entry("Cow", 5, 8), null, null), WHITE, here);
            look = BarLook.THIN;
            Point there = TargetStrip.name(style());
            assertEquals(above(paint(style(), entry("Cow", 5, 8), null, null), 0xfffffef7, there), boxed);
            assertEquals(there.x, here.x);
        }
    }
}
