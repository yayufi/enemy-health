package com.enemyhealth;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class EnlargeTest
{
    @Test public void fullSizesRepeatEveryPixelExactly()
    {
        TargetTracker.Entry[] cow = {new TargetTracker.Entry("Cow", 3, 8, 37), null, null};
        BarStyle style = new BarStyle(new EnemyHealthConfig()
        {
            @Override public int enemiesShown() { return 3; }
            @Override public int barWidth() { return 155; }
            @Override public BarLook barStyle() { return BarLook.THIN; }
        });
        BufferedImage bar = BarOverlay.paint(cow, BarOverlay.fills(cow, style, 0), style);
        assertSame(bar, BarOverlay.enlarge(bar, new Dimension(516, 36)));
        for (int times = 2; times <= 3; times++)
        {
            BufferedImage big = BarOverlay.enlarge(bar, new Dimension(516 * times, 36 * times));
            for (int y = 0; y < big.getHeight(); y++)
            {
                for (int x = 0; x < big.getWidth(); x++)
                {
                    assertEquals(bar.getRGB(x / times, y / times), big.getRGB(x, y));
                }
            }
        }
        BufferedImage between = BarOverlay.enlarge(bar, new Dimension(774, 54));
        assertEquals(774, between.getWidth());
        assertEquals(54, between.getHeight());
        // The middle of the current enemy's bar, on the right.
        assertEquals(0xff, between.getRGB(774 - 100, 37) >>> 24);
    }
}
