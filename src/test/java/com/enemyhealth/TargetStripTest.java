package com.enemyhealth;

import java.awt.Point;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class TargetStripTest
{
    private static final int CELL = 172, WHITE = 0xfffffef7, HEALTH = 0xfffff8dc, BOX_TEXT = 0xffeaeaea;

    private static TargetTracker.Entry entry(String name, int hp, int max)
    {
        return new TargetTracker.Entry(name, hp, max, 100 * hp / max);
    }

    private static BarStyle style(int width)
    {
        return style(Look.THIN, width, HealthDisplay.HITPOINTS);
    }

    private static BarStyle style(Look look, int width, HealthDisplay display)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public Look barStyle() { return look; }
            @Override public int barWidth() { return width; }
            @Override public HealthDisplay healthDisplay() { return display; }
        });
    }

    private static BufferedImage paint(TargetTracker.Entry target, BarStyle style)
    {
        return BarOverlay.paint(target, target == null ? null : TargetStrip.fill(target, style, 0), style, null);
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
                BufferedImage image = paint(target, style(Look.THIN, width, HealthDisplay.BOTH));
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

    private static BufferedImage numbers(TargetTracker.Entry target, HealthDisplay display)
    {
        return paint(target, style(Look.THIN, 155, display));
    }

    /** How much of the text line is used, right of the short name "Cow". */
    private static int used(BufferedImage image)
    {
        int left = image.getWidth();
        for (int x = image.getWidth() - 1; x > 60; x--) if (!empty(image.getSubimage(x, 0, 1, 20), 0, 1)) left = x;
        return image.getWidth() - left;
    }

    @Test public void theHealthDisplayPicksTheNumbers()
    {
        assertEquals(HealthDisplay.HITPOINTS, new EnemyHealthConfig() {}.healthDisplay());
        TargetTracker.Entry cow = entry("Cow", 367, 600);
        int none = used(numbers(cow, HealthDisplay.NONE)), hitpoints = used(numbers(cow, HealthDisplay.HITPOINTS));
        int percent = used(numbers(cow, HealthDisplay.PERCENT)), both = used(numbers(cow, HealthDisplay.BOTH));
        assertEquals(0, none);
        assertTrue(percent > 0 && hitpoints > percent && both > hitpoints + percent);
        // The percentage stays with a dead enemy, and an unknown maximum still gives a reading.
        assertTrue(used(numbers(entry("Cow", 0, 8), HealthDisplay.PERCENT)) > 0);
        TargetTracker.Entry unknown = new TargetTracker.Entry("Cow", -1, -1, 62);
        assertTrue(used(numbers(unknown, HealthDisplay.HITPOINTS)) > 0);
        assertEquals(0, used(numbers(unknown, HealthDisplay.NONE)));
    }

    @Test public void thePercentageIsOnlyInParenthesesAfterTheHealth()
    {
        TargetTracker.Entry cow = entry("Cow", 21, 30), unknown = new TargetTracker.Entry("Cow", -1, -1, 70);
        // Alone it looks the same with and without a known maximum.
        BufferedImage alone = numbers(cow, HealthDisplay.PERCENT);
        assertTrue(same(alone, numbers(unknown, HealthDisplay.PERCENT)));
        assertTrue(same(alone, numbers(unknown, HealthDisplay.BOTH)));
        // The parentheses push the number away from the edge.
        int right = CELL - 9;
        BufferedImage both = numbers(cow, HealthDisplay.BOTH);
        assertFalse(same(alone.getSubimage(right - 20, 0, 20, 20), both.getSubimage(right - 20, 0, 20, 20)));
    }

    /** With hardly any room, the most health an enemy can have goes first. */
    @Test public void hugeNumbersFitInEveryStyle()
    {
        for (Look look : Look.values())
        {
            BufferedImage image = paint(entry("Boss", 15_000, 15_000), style(look, BarStyle.MIN_WIDTH, HealthDisplay.BOTH));
            assertEquals(137, image.getWidth());
            assertTrue(empty(image, 0, 5));
            assertTrue(empty(image, 9 + BarStyle.MIN_WIDTH + 4, image.getWidth()));
            // Another maximum changes nothing, because only the health that is left is on screen.
            assertTrue(same(image, paint(new TargetTracker.Entry("Boss", 15_000, 15_000_000, 100),
                style(look, BarStyle.MIN_WIDTH, HealthDisplay.BOTH))));
        }
    }

    /** Whether the same text is in the same spot. The bars themselves can differ. */
    private static boolean same(BufferedImage a, BufferedImage b)
    {
        for (int x = 0; x < a.getWidth(); x++)
        {
            for (int y = 0; y < a.getHeight(); y++) if (text(a.getRGB(x, y)) != text(b.getRGB(x, y))) return false;
        }
        return true;
    }

    private static boolean text(int rgb)
    {
        return rgb == WHITE || rgb == HEALTH || rgb == BOX_TEXT;
    }

    @Test public void everyLetterHasAShadowAndOnlyThinOnesAnOutline()
    {
        for (Look look : Look.values())
        {
            BufferedImage image = paint(entry("Abyssal demon", 21, 30), style(look, 155, HealthDisplay.BOTH));
            int letters = 0, bare = 0;
            for (int x = 9; x < CELL - 1; x++)
            {
                for (int y = 1; y < image.getHeight() - 1; y++)
                {
                    int rgb = image.getRGB(x, y);
                    if (!text(rgb)) continue;
                    letters++;
                    int shadow = image.getRGB(x + 1, y + 1);
                    assertTrue(x + "," + y, shadow == rgb || shadow == 0xff000000);
                    for (int[] next : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}})
                    {
                        int beside = image.getRGB(x + next[0], y + next[1]);
                        if (beside != rgb && beside != 0xff000000) bare++;
                    }
                }
            }
            assertTrue(letters > 200);
            assertEquals(look == Look.THIN, bare == 0);
        }
    }

    @Test public void aLongNameIsCutBeforeThePercentageIs()
    {
        TargetTracker.Entry king = entry("Eldric the Ice King", 367, 600), cow = entry("Cow", 367, 600);
        BufferedImage with = numbers(king, HealthDisplay.BOTH), without = numbers(king, HealthDisplay.HITPOINTS);
        int nameWith = Integer.parseInt(name(with.getSubimage(0, 0, CELL - 40, 20)).split("-")[1]), nameWithout = Integer.parseInt(name(without).split("-")[1]);
        assertTrue(nameWith < nameWithout);
        // The last 30 pixels hold the percentage, the same one that a short name gets.
        BufferedImage expected = numbers(cow, HealthDisplay.BOTH);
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
        assertEquals(Look.THIN, new EnemyHealthConfig() {}.barStyle());
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Cow", 0, 8), entry("Cow", 8, 8),
            entry("Cow", 3, 8).hitFrom(1, 0), entry("Eldric the Ice King", 367, 600)})
        {
            BufferedImage image = paint(target, style(Look.THICK, 155, HealthDisplay.BOTH));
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

    @Test public void theNativeBoxHasTheNameAboveTheHealthInTheMiddle()
    {
        for (int width : new int[]{BarStyle.MIN_WIDTH, 155, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
        {
            for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Cow", 3, 8).hitFrom(1, 0),
                entry("Eldric the Ice King", 367, 600), new TargetTracker.Entry("Imp", -1, -1, 62)})
            {
                BufferedImage image = paint(target, style(Look.NATIVE, width, HealthDisplay.BOTH));
                assertEquals(width + 17, image.getWidth());
                assertEquals(50, image.getHeight());
                for (int y = 0; y < 50; y++)
                {
                    for (int x = 0; x < width + 17; x++)
                    {
                        assertEquals(x + "," + y, x >= 5 && x < width + 13 && y >= 4 && y < 46, image.getRGB(x, y) != 0);
                    }
                }
                for (int[] line : new int[][]{{5, 22}, {24, 41}})
                {
                    int from = -1, to = -1;
                    for (int x = 0; x < width + 17; x++)
                    {
                        for (int y = line[0]; y < line[1]; y++)
                        {
                            if (image.getRGB(x, y) != BOX_TEXT) continue;
                            if (from < 0) from = x;
                            to = x;
                        }
                    }
                    assertTrue(target.name + width, from >= 9 && Math.abs(from + to - (width + 17)) <= 4);
                }
            }
        }
    }

    @Test public void theOtherStylesReportWhereTheNameIs()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        BarStyle thin = style(Look.THIN, 155, HealthDisplay.BOTH), thick = style(Look.THICK, 155, HealthDisplay.BOTH);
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
            @Override public Look barStyle() { return Look.THIN; }
            @Override public int barWidth() { return 155; }
            @Override public boolean showRecentDamage() { return damage; }
        });
        BufferedImage image = BarOverlay.paint(target, TargetStrip.fill(target, style, cycle), style, null);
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
