package com.enemyhealth;

import java.awt.Point;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class TargetStripTest
{
    private static final int CELL = 172, RED = 0xffff0000, WHITE = 0xfffffef7;

    private static TargetTracker.Entry entry(String name, int hp, int max)
    {
        return new TargetTracker.Entry(name, hp, max, 100 * hp / max, false);
    }

    private static BarStyle style(int enemies, int width, PreviousEnemies layout, boolean... shown)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return enemies; }
            @Override public boolean thinBars() { return true; }
            @Override public int barWidth() { return width; }
            @Override public PreviousEnemies previousEnemies() { return layout; }
            @Override public boolean showCurrentHealth() { return shown.length == 0 || shown[0]; }
            @Override public boolean showMaxHealth() { return shown.length == 0 || shown[1]; }
            @Override public boolean showPercentage() { return shown.length > 0 && shown[2]; }
        });
    }

    private static BufferedImage paint(TargetTracker.Entry[] targets, BarStyle style)
    {
        return BarOverlay.paint(targets, BarOverlay.fills(targets, style, 0), style);
    }

    private static BufferedImage draw(TargetTracker.Entry... targets)
    {
        return paint(targets, style(targets.length, 155, PreviousEnemies.LEFT));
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

    @Test public void currentTargetIsRedOnTheRightAndPreviousOnesAreWhite()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8), dead = entry("Cow", 0, 8);
        BufferedImage image = draw(cow, dead, cow);
        assertTrue(has(image, 2 * CELL + 31, 2 * CELL + 60, RED));
        assertFalse(has(image, 0, 2 * CELL, RED));
        for (int x : new int[]{0, CELL}) assertTrue(has(image, x + 9, x + 30, WHITE));
        assertTrue(empty(draw(cow, null, cow), CELL, 2 * CELL));
        assertTrue(empty(draw(null, null, null), 0, 3 * CELL));
    }

    @Test public void everyBarIsTheSameSizeWhateverTheNameAndHealth()
    {
        TargetTracker.Entry[] all = {entry("Cow", 8, 8), entry("Eldric the Ice King", 600, 600),
            entry("Crazy archaeologist", 225, 225), new TargetTracker.Entry("Someone with a name", -1, -1, 100, true)};
        for (TargetTracker.Entry target : all)
        {
            for (int width : new int[]{BarStyle.MIN_WIDTH, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
            {
                BufferedImage image = paint(new TargetTracker.Entry[]{target},
                    style(1, width, PreviousEnemies.LEFT, true, true, true));
                assertEquals(width + 17, image.getWidth());
                // The whole green part, with only the outline beside it. Text stays inside too.
                for (int x = 9; x < 9 + width; x++) assertNotEquals(0, image.getRGB(x, 25));
                assertTrue(empty(image, 0, 8));
                assertTrue(empty(image, 9 + width + 2, image.getWidth()));
            }
        }
    }

    /** The leftmost and rightmost red pixels, so the space that the name takes. */
    private static String name(BufferedImage image)
    {
        int from = -1, to = -1;
        for (int x = 0; x < image.getWidth(); x++)
        {
            if (!has(image, x, x + 1, RED)) continue;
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

    @Test public void stacksKeepTheCurrentEnemyAtTheirStart()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        TargetTracker.Entry[] two = {cow, cow, null};
        for (PreviousEnemies layout : new PreviousEnemies[]{PreviousEnemies.ABOVE, PreviousEnemies.BELOW})
        {
            BufferedImage image = paint(two, style(3, 155, layout));
            assertEquals(CELL, image.getWidth());
            assertEquals(108, image.getHeight());
            boolean up = layout == PreviousEnemies.ABOVE;
            assertTrue(has(image.getSubimage(0, up ? 72 : 0, CELL, 36), 0, CELL, RED));
            assertTrue(has(image.getSubimage(0, 36, CELL, 36), 9, 30, WHITE));
            assertFalse(has(image.getSubimage(0, 36, CELL, 36), 0, CELL, RED));
            assertTrue(empty(image.getSubimage(0, up ? 0 : 72, CELL, 36), 0, CELL));
        }
        BufferedImage right = paint(two, style(3, 155, PreviousEnemies.RIGHT));
        assertEquals(3 * CELL, right.getWidth());
        assertTrue(has(right, 0, CELL, RED));
        assertTrue(has(right, CELL + 9, CELL + 30, WHITE));
        assertFalse(has(right, CELL, 3 * CELL, RED));
        assertTrue(empty(right, 2 * CELL, 3 * CELL));
    }

    /** Draws one enemy with the current health, max health and percentage switched on or off. */
    private static BufferedImage numbers(TargetTracker.Entry target, boolean current, boolean max, boolean percent)
    {
        return paint(new TargetTracker.Entry[]{target},
            style(1, 155, PreviousEnemies.LEFT, current, max, percent));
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
        TargetTracker.Entry unknown = new TargetTracker.Entry("Cow", -1, -1, 62, true);
        assertTrue(used(numbers(unknown, true, true, false)) > 0);
        assertEquals(0, used(numbers(unknown, false, false, false)));
    }

    @Test public void aLongNameIsCutBeforeThePercentageIs()
    {
        TargetTracker.Entry king = entry("Eldric the Ice King", 367, 600), cow = entry("Cow", 367, 600);
        BufferedImage with = numbers(king, true, true, true), without = numbers(king, true, true, false);
        int nameWith = Integer.parseInt(name(with).split("-")[1]), nameWithout = Integer.parseInt(name(without).split("-")[1]);
        assertTrue(nameWith < nameWithout);
        // The last 30 pixels hold the percentage, the same one that a short name gets.
        BufferedImage expected = numbers(cow, true, true, true);
        for (int x = CELL - 30; x < CELL; x++)
        {
            for (int y = 0; y < 20; y++) assertEquals(expected.getRGB(x, y), with.getRGB(x, y));
        }
    }

    @Test public void aSmallEnemyDoesNotLoseLettersToAnEstimateItNeverShows()
    {
        // Room to spare, but not enough for the bold font.
        BufferedImage wide = paint(new TargetTracker.Entry[]{entry("Crystalline Spider", 6, 12)},
            style(1, 165, PreviousEnemies.LEFT));
        assertEquals(name(wide), name(draw(entry("Crystalline Spider", 6, 12))));
    }

    @Test public void longNamesAreWholeAndBoldAtTheDefaultWidth()
    {
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Corrupted Scorpion", 38, 38),
            entry("Greater Nechryael", 205, 205), entry("Abyssal demon", 150, 150), entry("Crystalline Hunllef", 600, 600)})
        {
            TargetTracker.Entry[] one = {target};
            String roomy = name(paint(one, style(1, BarStyle.MAX_WIDTH, PreviousEnemies.LEFT)));
            assertEquals(target.name, roomy, name(paint(one, style(1, BarStyle.STANDARD_WIDTH, PreviousEnemies.LEFT))));
        }
    }

    private static BarStyle thick(boolean thick, PreviousEnemies layout)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return 3; }
            @Override public int barWidth() { return 155; }
            @Override public PreviousEnemies previousEnemies() { return layout; }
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
        assertFalse(new EnemyHealthConfig() {}.thinBars());
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Cow", 0, 8), entry("Cow", 8, 8),
            entry("Cow", 3, 8).hitFrom(1, 0), entry("Eldric the Ice King", 367, 600)})
        {
            BufferedImage image = paint(new TargetTracker.Entry[]{target, target, null}, thick(true, PreviousEnemies.RIGHT));
            assertEquals(3 * CELL, image.getWidth());
            assertEquals(32, image.getHeight());
            assertTrue(empty(image, 2 * CELL, 3 * CELL));
            for (int cell = 0; cell < 2 * CELL; cell += CELL)
            {
                // One solid block from edge to edge, and nothing outside it.
                for (int y = 0; y < 32; y++)
                {
                    for (int x = 0; x < CELL; x++)
                    {
                        boolean outline = x >= 5 && x < 168 && y >= 4 && y < 26;
                        boolean edge = cell > 0 && x >= 6 && x < 167 && y == 26;
                        boolean frame = cell == 0 && x >= 1 && x < 172 && y < 30;
                        assertEquals(x + "," + y, outline || edge || frame, image.getRGB(cell + x, y) != 0);
                        // A red line one pixel wide, with two black pixels on both sides.
                        boolean inside = x >= 3 && x < 170 && y >= 2 && y < 28;
                        boolean red = frame && inside && (x == 3 || x == 169 || y == 2 || y == 27);
                        assertEquals(x + "," + y, red, image.getRGB(cell + x, y) == RED);
                    }
                }
            }
            assertTrue(has(image, 31, 60, WHITE));
            assertTrue(has(image, CELL + 9, CELL + 30, WHITE));
        }
    }

    @Test public void aSingleThickBarHasNoRedWhateverTheSetting()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            BarStyle style = thick(true, layout);
            assertEquals("-1--1", name(paint(new TargetTracker.Entry[]{cow, null, null}, style)));
            assertNotEquals("-1--1", name(paint(new TargetTracker.Entry[]{cow, cow, null}, style).getSubimage(
                TargetStrip.name(style).x - 31, TargetStrip.name(style).y - 18, CELL, 20)));
        }
    }

    @Test public void onlyTheCurrentEnemyHasTheSword()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        for (boolean thick : new boolean[]{false, true})
        {
            BufferedImage image = paint(new TargetTracker.Entry[]{cow, cow, cow}, thick(thick, PreviousEnemies.RIGHT));
            int gold = 0xffdd941d;
            assertTrue(has(image, 0, CELL, gold));
            assertFalse(has(image, CELL, 3 * CELL, gold));
        }
    }

    @Test public void aThickBarKeepsTheNameInTheSameSpotOfItsRow()
    {
        TargetTracker.Entry[] cow = {entry("Cow", 3, 8), null, null};
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            BarStyle thin = thick(false, layout), thick = thick(true, layout);
            Point before = TargetStrip.name(thin), after = TargetStrip.name(thick);
            String name = corner(paint(cow, thin), RED);
            int x = Integer.parseInt(name.split(",")[0]) + after.x - before.x;
            int y = Integer.parseInt(name.split(",")[1]) + after.y - before.y;
            // The percentage is white too, but further right and no lower.
            assertEquals(x + "," + y, corner(paint(cow, thick), WHITE));
            assertEquals(layout == PreviousEnemies.ABOVE || layout == PreviousEnemies.BELOW ? 96 : 32,
                paint(cow, thick).getHeight());
        }
    }

    /** How many pixels of the bar are green, yellow and dark red. */
    private static String colors(TargetTracker.Entry target, int cycle, boolean damage)
    {
        BarStyle style = new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return 1; }
            @Override public boolean thinBars() { return true; }
            @Override public int barWidth() { return 155; }
            @Override public boolean showRecentDamage() { return damage; }
        });
        TargetTracker.Entry[] one = {target};
        BufferedImage image = BarOverlay.paint(one, BarOverlay.fills(one, style, cycle), style);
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
