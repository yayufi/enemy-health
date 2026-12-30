package com.enemyhealth;

import java.awt.Point;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class TargetStripTest
{
    private static final int CELL = 172, WHITE = 0xfffffef7, HEALTH = 0xfffff8dc;

    private static TargetTracker.Entry entry(String name, int hp, int max)
    {
        return new TargetTracker.Entry(name, hp, max, 100 * hp / max);
    }

    private static BarStyle style(int width, boolean... shown)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public boolean thinBars() { return true; }
            @Override public int barWidth() { return width; }
            @Override public boolean showCurrentHealth() { return shown.length == 0 || shown[0]; }
            @Override public boolean showMaxHealth() { return shown.length == 0 || shown[1]; }
            @Override public boolean showPercentage() { return shown.length > 0 && shown[2]; }
        });
    }

    private static BufferedImage paint(TargetTracker.Entry target, BarStyle style)
    {
        return BarOverlay.paint(target, target == null ? null : TargetStrip.fill(target, style, 0), style);
    }

    private static BufferedImage draw(TargetTracker.Entry target)
    {
        return paint(target, style(155));
    }

    private static boolean has(BufferedImage image, int from, int to, int color)
    {
        for (int x = from; x < to; x++)
        {
            for (int y = 0; y < 20; y++) if (image.getRGB(x, y) == color) return true;
        }
        return false;
    }

    private static boolean empty(BufferedImage image, int from, int to)
    {
        for (int x = from; x < to; x++)
        {
            for (int y = 0; y < image.getHeight(); y++) if (image.getRGB(x, y) != 0) return false;
        }
        return true;
    }

    @Test public void theNameIsWhiteAndNothingShowsWithoutAnEnemy()
    {
        for (int hp : new int[]{0, 3, 8}) assertTrue(has(draw(entry("Cow", hp, 8)), 9, 30, WHITE));
        assertEquals(CELL, draw(null).getWidth());
        assertTrue(empty(draw(null), 0, CELL));
    }

    @Test public void everyBarIsTheSameSizeWhateverTheNameAndHealth()
    {
        TargetTracker.Entry[] all = {entry("Cow", 8, 8), entry("Eldric the Ice King", 600, 600),
            entry("Crazy archaeologist", 225, 225), new TargetTracker.Entry("Someone with a name", -1, -1, 100)};
        for (TargetTracker.Entry target : all)
        {
            for (int width : new int[]{BarStyle.MIN_WIDTH, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
            {
                BufferedImage image = paint(target, style(width, true, true, true));
                assertEquals(width + 17, image.getWidth());
                // The whole green part, with only the outline beside it. Text stays inside too.
                for (int x = 9; x < 9 + width; x++) assertNotEquals(0, image.getRGB(x, 25));
                assertTrue(empty(image, 0, 8));
                assertTrue(empty(image, 9 + width + 2, image.getWidth()));
            }
        }
    }

    /** The leftmost and rightmost pixels of a single enemy's name, so the space that it takes. */
    private static String name(BufferedImage image)
    {
        int from = -1, to = -1;
        for (int x = 0; x < image.getWidth(); x++)
        {
            if (!has(image, x, x + 1, WHITE)) continue;
            if (from < 0) from = x;
            to = x;
        }
        return from + "-" + to;
    }

    @Test public void aNameNeverChangesWhileTheHealthDoes()
    {
        for (String name : new String[]{"Cow", "Abyssal demon", "Greater demon", "Crazy archaeologist", "Eldric the Ice King"})
        {
            for (int max : new int[]{8, 87, 150, 600, 1500})
            {
                String full = name(draw(entry(name, max, max)));
                for (int hp = 1; hp < max; hp += Math.max(1, max / 40)) assertEquals(full, name(draw(entry(name, hp, max))));
            }
        }
    }

    /** Draws one enemy with the current health, max health and percentage switched on or off. */
    private static BufferedImage numbers(TargetTracker.Entry target, boolean current, boolean max, boolean percent)
    {
        return paint(target, style(155, current, max, percent));
    }

    /** How much of the text line is used, right of the short name "Cow". */
    private static int used(BufferedImage image)
    {
        int left = image.getWidth();
        for (int x = image.getWidth() - 1; x > 60; x--) if (!empty(image.getSubimage(x, 0, 1, 20), 0, 1)) left = x;
        return image.getWidth() - left;
    }

    @Test public void eachHealthNumberHasItsOwnSwitch()
    {
        EnemyHealthConfig defaults = new EnemyHealthConfig() {};
        assertTrue(defaults.showCurrentHealth() && defaults.showMaxHealth() && !defaults.showPercentage());
        TargetTracker.Entry cow = entry("Cow", 367, 600);
        int none = used(numbers(cow, false, false, false)), current = used(numbers(cow, true, false, false));
        int max = used(numbers(cow, false, true, false)), percent = used(numbers(cow, false, false, true));
        int both = used(numbers(cow, true, true, false)), all = used(numbers(cow, true, true, true));
        assertEquals(0, none);
        assertTrue(current > 0 && max > current && both > max && percent > 0 && all > both);
        // The percentage stays with a dead enemy, and an unknown maximum still gives a reading.
        assertTrue(used(numbers(entry("Cow", 0, 8), false, false, true)) > 0);
        TargetTracker.Entry unknown = new TargetTracker.Entry("Cow", -1, -1, 62);
        assertTrue(used(numbers(unknown, true, true, false)) > 0);
        assertEquals(0, used(numbers(unknown, false, false, false)));
    }

    @Test public void thePercentageIsOnlyInParenthesesAfterTheHealth()
    {
        TargetTracker.Entry cow = entry("Cow", 21, 30), unknown = new TargetTracker.Entry("Cow", -1, -1, 70);
        // Alone it looks the same with and without a known maximum.
        BufferedImage alone = numbers(cow, false, false, true);
        assertTrue(same(alone, numbers(unknown, false, false, true)));
        assertTrue(same(alone, numbers(unknown, true, true, true)));
        // The parentheses push the number away from the edge.
        int right = CELL - 9;
        for (boolean max : new boolean[]{false, true})
        {
            BufferedImage both = numbers(cow, true, max, true);
            assertFalse(same(alone.getSubimage(right - 20, 0, 20, 20), both.getSubimage(right - 20, 0, 20, 20)));
            assertTrue(used(both) > used(alone) + used(numbers(cow, true, max, false)));
        }
    }

    private static boolean same(BufferedImage a, BufferedImage b)
    {
        // The bars themselves differ a little, because a percentage is rounded.
        for (int x = 0; x < a.getWidth(); x++) for (int y = 0; y < 20; y++) if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    @Test public void everyLetterHasABlackOutline()
    {
        for (boolean thick : new boolean[]{false, true})
        {
            BufferedImage image = paint(entry("Abyssal demon", 21, 30), thick(thick));
            int letters = 0;
            for (int x = 9; x < CELL - 1; x++)
            {
                for (int y = 1; y < 24; y++)
                {
                    int rgb = image.getRGB(x, y);
                    if (rgb != WHITE && rgb != HEALTH) continue;
                    letters++;
                    for (int[] next : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {1, 1}})
                    {
                        int beside = image.getRGB(x + next[0], y + next[1]);
                        assertTrue(x + "," + y, beside == rgb || beside == 0xff000000);
                    }
                }
            }
            assertTrue(letters > 200);
        }
    }

    @Test public void aLongNameIsCutBeforeThePercentageIs()
    {
        TargetTracker.Entry king = entry("Eldric the Ice King", 367, 600), cow = entry("Cow", 367, 600);
        BufferedImage with = numbers(king, true, true, true), without = numbers(king, true, true, false);
        int nameWith = Integer.parseInt(name(with.getSubimage(0, 0, CELL - 40, 20)).split("-")[1]), nameWithout = Integer.parseInt(name(without).split("-")[1]);
        assertTrue(nameWith < nameWithout);
        // The last 30 pixels hold the percentage, the same one that a short name gets.
        BufferedImage expected = numbers(cow, true, true, true);
        for (int x = CELL - 30; x < CELL; x++)
        {
            for (int y = 0; y < 20; y++) assertEquals(expected.getRGB(x, y), with.getRGB(x, y));
        }
    }

    @Test public void namesAreWholeAtTheDefaultWidthAndNeverChangeFont()
    {
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Corrupted Scorpion", 38, 38),
            entry("Crystalline Spider", 6, 12), entry("Abyssal demon", 150, 150), entry("Unicorn", 9, 19)})
        {
            String roomy = name(paint(target, style(BarStyle.MAX_WIDTH)));
            assertEquals(target.name, roomy, name(paint(target, style(BarStyle.STANDARD_WIDTH))));
        }
        // A cut name starts with the same bold letters as a whole one.
        TargetTracker.Entry king = entry("Eldric the Ice King", 600, 600);
        BufferedImage cut = paint(king, style(155)), whole = paint(king, style(BarStyle.MAX_WIDTH));
        assertNotEquals(name(whole), name(cut));
        for (int x = 9; x < 50; x++) for (int y = 0; y < 19; y++) assertEquals(whole.getRGB(x, y), cut.getRGB(x, y));
    }

    private static BarStyle thick(boolean thick)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int barWidth() { return 155; }
            @Override public boolean showPercentage() { return true; }
            @Override public boolean thinBars() { return !thick; }
        });
    }

    /** The first column and the last row with this color, so a name's bottom-left corner. */
    private static String corner(BufferedImage image, int color)
    {
        int left = image.getWidth(), bottom = -1;
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                if (image.getRGB(x, y) != color) continue;
                left = Math.min(left, x);
                bottom = y;
            }
        }
        return left + "," + bottom;
    }

    @Test public void aThickBarHoldsTheNameAndTheHealth()
    {
        assertTrue(new EnemyHealthConfig() {}.thinBars());
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Cow", 0, 8), entry("Cow", 8, 8),
            entry("Cow", 3, 8).hitFrom(1, 0), entry("Eldric the Ice King", 367, 600)})
        {
            BufferedImage image = paint(target, thick(true));
            assertEquals(CELL, image.getWidth());
            assertEquals(32, image.getHeight());
            // One solid block from edge to edge, and nothing outside it.
            for (int y = 0; y < 32; y++)
            {
                for (int x = 0; x < CELL; x++)
                {
                    boolean outline = x >= 5 && x < 168 && y >= 4 && y < 26;
                    boolean edge = x >= 6 && x < 167 && y == 26;
                    assertEquals(x + "," + y, outline || edge, image.getRGB(x, y) != 0);
                }
            }
            assertTrue(has(image, 9, 30, WHITE));
        }
    }

    @Test public void bothStylesReportWhereTheNameIs()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        BarStyle thin = thick(false), thick = thick(true);
        Point before = TargetStrip.name(thin), after = TargetStrip.name(thick);
        String name = corner(paint(cow, thin), WHITE);
        int x = Integer.parseInt(name.split(",")[0]) + after.x - before.x;
        int y = Integer.parseInt(name.split(",")[1]) + after.y - before.y;
        assertEquals(x + "," + y, corner(paint(cow, thick), WHITE));
    }

    /** How many pixels of the bar are green, yellow and dark red. */
    private static String colors(TargetTracker.Entry target, int cycle, boolean damage)
    {
        BarStyle style = new BarStyle(new EnemyHealthConfig()
        {
            @Override public boolean thinBars() { return true; }
            @Override public int barWidth() { return 155; }
            @Override public boolean showRecentDamage() { return damage; }
        });
        BufferedImage image = BarOverlay.paint(target, TargetStrip.fill(target, style, cycle), style);
        int green = 0, yellow = 0, red = 0;
        for (int x = 9; x < 9 + style.width; x++)
        {
            int rgb = image.getRGB(x, 25);
            if (rgb == 0xffc79a1c) yellow++;
            else if (rgb == 0xff691c18) red++;
            else green++;
        }
        return green + " " + yellow + " " + red;
    }

    @Test public void recentDamageIsYellowWaitsAndThenRunsOut()
    {
        assertTrue(new EnemyHealthConfig() {}.showRecentDamage());
        // From 124 to 62 of 155 pixels.
        TargetTracker.Entry hit = entry("Cow", 40, 100).hitFrom(0.8, 1000);
        for (int cycle : new int[]{1000, 1030, 1060}) assertEquals("62 62 31", colors(hit, cycle, true));
        assertEquals("62 31 62", colors(hit, 1070, true));
        for (int cycle : new int[]{1080, 5000}) assertEquals("62 0 93", colors(hit, cycle, true));
        for (int cycle : new int[]{1000, 1070, 5000}) assertEquals("62 0 93", colors(hit, cycle, false));
        // The last hit on an enemy, and one from full health.
        assertEquals("0 31 124", colors(entry("Cow", 0, 100).hitFrom(0.2, 1000), 1000, true));
        assertEquals("62 93 0", colors(entry("Cow", 40, 100).hitFrom(1, 1000), 1000, true));
    }
}
