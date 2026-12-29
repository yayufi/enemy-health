package com.enemyhealth;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

/** The room for the text at every width and scale. */
public class SizesTest
{
    private BarStyle style(int width, int scale, boolean thin, boolean numbers)
    {
        return new BarStyle(new EnemyHealthConfig()
        {
            @Override public int barWidth() { return width; }
            @Override public int scale() { return scale; }
            @Override public BarLook barStyle() { return thin ? BarLook.THIN : BarLook.THICK; }
            @Override public HealthDisplay healthDisplay() { return numbers ? HealthDisplay.BOTH : HealthDisplay.NONE; }
        });
    }

    private static BufferedImage paint(String name, BarStyle style)
    {
        TargetTracker.Entry[] one = {new TargetTracker.Entry(name, 1111, 1500, 74)};
        return BarOverlay.paint(one, BarOverlay.fills(one, style, 0), style);
    }

    /** The first and last column where two pictures differ, or null. */
    private static int[] difference(BufferedImage a, BufferedImage b)
    {
        int from = -1, to = -1;
        for (int x = 0; x < a.getWidth(); x++)
        {
            for (int y = 0; y < a.getHeight(); y++)
            {
                if (a.getRGB(x, y) == b.getRGB(x, y)) continue;
                if (from < 0) from = x;
                to = x;
            }
        }
        return from < 0 ? null : new int[]{from, to};
    }

    @Test public void aNewBarIsThin()
    {
        assertEquals(new Dimension(197, 36), TargetStrip.size(new BarStyle(new EnemyHealthConfig() {})));
        assertEquals(new Dimension(197, 36), TargetStrip.size(style(180, 100, true, true)));
        assertEquals(new Dimension(197, 32), TargetStrip.size(style(180, 100, false, true)));
    }

    @Test public void theNameAndTheHealthNeverOverlapOrLeaveTheBar()
    {
        for (int width : new int[]{BarStyle.MIN_WIDTH, BarStyle.STANDARD_WIDTH, BarStyle.MAX_WIDTH})
        for (int scale : new int[]{100, 150, 200, 300})
        for (boolean thin : new boolean[]{false, true})
        {
            BarStyle on = style(width, scale, thin, true);
            BarStyle off = style(width, scale, thin, false);
            BufferedImage all = paint("Eldric the Ice King", on), numbers = paint("", on), bare = paint("", off);
            String at = width + " " + scale + " " + thin;
            double times = scale / 100.0;
            // Sizes that aren't full can end half a pixel further.
            double end = (9 + width + 2) * times + 1;
            int[] value = difference(numbers, bare), letters = difference(all, numbers);
            assertNotNull(at, value);
            // Nothing starts before the bar, and nothing passes the end of the bar.
            assertTrue(at, value[0] >= 9 * times);
            assertTrue(at + " ends at " + value[1], value[1] < end);
            if (letters != null)
            {
                assertTrue(at, letters[0] >= 9 * times);
                assertTrue(at, letters[1] < value[0]);
            }
            // The first and last rows of the overlay hold no text, only the frame's room or the bar's edge.
            for (int x = 0; x < all.getWidth(); x++)
            {
                assertEquals(at, 0, all.getRGB(x, 0));
                assertEquals(at, bare.getRGB(x, all.getHeight() - 1), all.getRGB(x, all.getHeight() - 1));
            }
        }
    }
}
