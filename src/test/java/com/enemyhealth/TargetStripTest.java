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
        return new TargetTracker.Entry(name, hp, max, 100 * hp / max);
    }

    private static BarStyle style(int enemies, int width, PreviousEnemies layout)
    {
        return style(enemies, width, layout, HealthDisplay.HITPOINTS);
    }

    private static BarStyle style(int enemies, int width, PreviousEnemies layout, HealthDisplay display)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return enemies; }
            @Override public BarLook barStyle() { return BarLook.THIN; }
            @Override public int barWidth() { return width; }
            @Override public PreviousEnemies previousEnemies() { return layout; }
            @Override public HealthDisplay healthDisplay() { return display; }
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

    @Test public void theCurrentNameIsOnlyRedBesideOthers()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8), dead = entry("Cow", 0, 8);
        BufferedImage image = draw(cow, dead, cow);
        assertTrue(has(image, 2 * CELL + 9, 2 * CELL + 30, RED));
        assertFalse(has(image, 0, 2 * CELL, RED));
        for (int x : new int[]{0, CELL}) assertTrue(has(image, x + 9, x + 30, WHITE));
        for (BufferedImage alone : new BufferedImage[]{draw(cow), draw(cow, null, null)})
        {
            int x = alone.getWidth() - CELL;
            assertTrue(has(alone, x + 9, x + 30, WHITE));
            assertFalse(has(alone, 0, alone.getWidth(), RED));
        }
        assertTrue(empty(draw(cow, null, cow), CELL, 2 * CELL));
        assertTrue(empty(draw(null, null, null), 0, 3 * CELL));
    }

    @Test public void everyBarIsTheSameSizeWhateverTheNameAndHealth()
    {
        TargetTracker.Entry[] all = {entry("Cow", 8, 8), entry("Eldric the Ice King", 600, 600),
            entry("Crazy archaeologist", 225, 225), new TargetTracker.Entry("Someone with a name", -1, -1, 100)};
        for (TargetTracker.Entry target : all)
        {
            for (int width : new int[]{BarStyle.MIN_WIDTH, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
            {
                BufferedImage image = paint(new TargetTracker.Entry[]{target},
                    style(1, width, PreviousEnemies.LEFT, HealthDisplay.BOTH));
                assertEquals(width + 17, image.getWidth());
                // The whole green part, with only the outline beside it. Text stays inside too.
                for (int x = 9; x < 9 + width; x++) assertNotEquals(0, image.getRGB(x, 25));
                assertTrue(empty(image, 0, 8));
                assertTrue(empty(image, 9 + width + 2, image.getWidth()));
            }
        }
    }

    /** The leftmost and rightmost pixels of a single enemy's name, which is white. */
    private static String name(BufferedImage image)
    {
        return name(image, WHITE);
    }

    private static String name(BufferedImage image, int color)
    {
        int from = -1, to = -1;
        for (int x = 0; x < image.getWidth(); x++)
        {
            if (!has(image, x, x + 1, color)) continue;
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

    private static BufferedImage numbers(TargetTracker.Entry target, HealthDisplay display)
    {
        return paint(new TargetTracker.Entry[]{target}, style(1, 155, PreviousEnemies.LEFT, display));
    }

    /** How much of the text line is used, right of the short name "Cow". */
    private static int used(BufferedImage image)
    {
        int left = image.getWidth();
        for (int x = image.getWidth() - 1; x > 60; x--) if (!empty(image.getSubimage(x, 0, 1, 20), 0, 1)) left = x;
        return image.getWidth() - left;
    }

    @Test public void theHealthIsWrittenInFourWays()
    {
        assertEquals(HealthDisplay.HITPOINTS, new EnemyHealthConfig() {}.healthDisplay());
        TargetTracker.Entry cow = entry("Cow", 367, 600);
        int hitpoints = used(numbers(cow, HealthDisplay.HITPOINTS)), percent = used(numbers(cow, HealthDisplay.PERCENT));
        assertEquals(0, used(numbers(cow, HealthDisplay.NONE)));
        assertTrue(percent > 0 && hitpoints > percent && used(numbers(cow, HealthDisplay.BOTH)) > hitpoints);
        // The percentage stays with a dead enemy, and an unknown maximum still gives a reading.
        assertTrue(used(numbers(entry("Cow", 0, 8), HealthDisplay.PERCENT)) > 0);
        TargetTracker.Entry unknown = new TargetTracker.Entry("Cow", -1, -1, 62);
        for (HealthDisplay display : HealthDisplay.values())
        {
            assertEquals(display == HealthDisplay.NONE, used(numbers(unknown, display)) == 0);
        }
    }

    @Test public void aLongNameIsCutBeforeThePercentageIs()
    {
        TargetTracker.Entry king = entry("Eldric the Ice King", 367, 600), cow = entry("Cow", 367, 600);
        BufferedImage with = numbers(king, HealthDisplay.BOTH), without = numbers(king, HealthDisplay.HITPOINTS);
        // The percentage is white too, in the last 40 pixels.
        int nameWith = Integer.parseInt(name(with.getSubimage(0, 0, CELL - 40, 20)).split("-")[1]);
        int nameWithout = Integer.parseInt(name(without).split("-")[1]);
        assertTrue(nameWith < nameWithout);
        // The last 30 pixels hold the percentage, the same one that a short name gets.
        BufferedImage expected = numbers(cow, HealthDisplay.BOTH);
        for (int x = CELL - 30; x < CELL; x++)
        {
            for (int y = 0; y < 20; y++) assertEquals(expected.getRGB(x, y), with.getRGB(x, y));
        }
    }

    /** The shortest bar that shows this enemy's whole name. */
    private static int needed(TargetTracker.Entry target)
    {
        TargetTracker.Entry[] one = {target};
        String whole = name(paint(one, style(1, BarStyle.MAX_WIDTH, PreviousEnemies.LEFT)));
        int width = BarStyle.MIN_WIDTH;
        while (!whole.equals(name(paint(one, style(1, width, PreviousEnemies.LEFT))))) width++;
        return width;
    }

    @Test public void aRoughHealthBarTakesNoRoomFromTheName()
    {
        // From 30 health on, the game's bar can be too rough for an exact number.
        assertEquals(needed(entry("Crystalline Spider", 6, 12)), needed(entry("Crystalline Spider", 15, 30)));
    }

    @Test public void commonNamesAreWholeAtTheDefaultWidth()
    {
        for (TargetTracker.Entry target : new TargetTracker.Entry[]{entry("Black demon", 157, 157),
            entry("Greater demon", 87, 87), entry("Dust devil", 105, 105), entry("Smoke devil", 185, 185),
            entry("Unicorn", 19, 19), entry("Nechryael", 105, 105)})
        {
            assertTrue(target.name, needed(target) <= BarStyle.STANDARD_WIDTH);
        }
    }

    @Test public void theLettersAreTheSameAtEveryWidth()
    {
        TargetTracker.Entry[] demon = {entry("Abyssal demon", 96, 150)};
        BufferedImage wide = paint(demon, style(1, BarStyle.MAX_WIDTH, PreviousEnemies.LEFT));
        for (int width = BarStyle.MIN_WIDTH; width < BarStyle.MAX_WIDTH; width++)
        {
            BufferedImage image = paint(demon, style(1, width, PreviousEnemies.LEFT));
            for (int y = 0; y < 20; y++)
            {
                // The first letter of the name, and the health at the other end.
                for (int x = 0; x < 18; x++) assertEquals(wide.getRGB(x, y), image.getRGB(x, y));
                for (int x = 1; x < 60; x++)
                {
                    assertEquals(wide.getRGB(wide.getWidth() - x, y), image.getRGB(image.getWidth() - x, y));
                }
            }
        }
    }

    @Test public void theShortestBarLeavesOutTheMaximumBeforeAnythingOverlaps()
    {
        // The second enemy, below the part that is looked at, makes the first name red.
        BarStyle both = style(2, BarStyle.MIN_WIDTH, PreviousEnemies.BELOW, HealthDisplay.BOTH);
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        for (int max : new int[]{8, 150, 1500})
        {
            BufferedImage all = paint(new TargetTracker.Entry[]{new TargetTracker.Entry("Cow", 5, max, 60), cow}, both);
            BufferedImage other = paint(new TargetTracker.Entry[]{new TargetTracker.Entry("Cow", 5, max + 1, 60), cow}, both);
            boolean same = true;
            int name = 0, health = all.getWidth();
            for (int y = 0; y < 20; y++)
            {
                for (int x = 0; x < all.getWidth(); x++)
                {
                    same &= all.getRGB(x, y) == other.getRGB(x, y);
                    if (all.getRGB(x, y) == RED) name = Math.max(name, x);
                    if (all.getRGB(x, y) == 0xfffff8dc) health = Math.min(health, x);
                }
            }
            assertTrue(name < health && health < all.getWidth());
            // Another maximum only makes a difference where it is shown.
            assertEquals(max > 150, same);
        }
    }

    private static BarStyle thick(boolean thick, PreviousEnemies layout)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return 3; }
            @Override public int barWidth() { return 155; }
            @Override public PreviousEnemies previousEnemies() { return layout; }
            @Override public HealthDisplay healthDisplay() { return HealthDisplay.BOTH; }
            @Override public BarLook barStyle() { return thick ? BarLook.THICK : BarLook.THIN; }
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
        assertEquals(BarLook.THIN, new EnemyHealthConfig() {}.barStyle());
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
            assertTrue(has(image, 9, 30, WHITE));
            assertTrue(has(image, CELL + 9, CELL + 30, WHITE));
        }
    }

    @Test public void aSingleThickBarHasNoRedWhateverTheSetting()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            BarStyle style = thick(true, layout);
            assertEquals("-1--1", name(paint(new TargetTracker.Entry[]{cow, null, null}, style), RED));
            assertNotEquals("-1--1", name(paint(new TargetTracker.Entry[]{cow, cow, null}, style).getSubimage(
                TargetStrip.name(style).x - 11, TargetStrip.name(style).y - 18, CELL, 20), RED));
        }
    }

    @Test public void theseLooksHaveNoSword()
    {
        TargetTracker.Entry cow = entry("Cow", 3, 8);
        for (boolean thick : new boolean[]{false, true})
        {
            BufferedImage image = paint(new TargetTracker.Entry[]{cow, cow, cow}, thick(thick, PreviousEnemies.RIGHT));
            assertFalse(has(image, 0, 3 * CELL, 0xffdd941d));
        }
    }

    @Test public void aThickBarKeepsTheNameInTheSameSpotOfItsRow()
    {
        TargetTracker.Entry[] cow = {entry("Cow", 3, 8), null, null};
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            BarStyle thin = thick(false, layout), thick = thick(true, layout);
            Point before = TargetStrip.name(thin), after = TargetStrip.name(thick);
            String name = corner(paint(cow, thin), WHITE);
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
            @Override public BarLook barStyle() { return BarLook.THIN; }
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
