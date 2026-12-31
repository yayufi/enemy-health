package com.enemyhealth;

import org.junit.Test;
import static org.junit.Assert.*;

/** The checkboxes of 1.0.2 decide the defaults of the drop-downs, so nobody's choices are lost. */
public class SettingsTest
{
    private static EnemyHealthConfig saved(boolean thin, boolean current, boolean max, boolean percentage)
    {
        return new EnemyHealthConfig()
        {
            @Override public boolean thinBars() { return thin; }
            @Override public boolean showCurrentHealth() { return current; }
            @Override public boolean showMaxHealth() { return max; }
            @Override public boolean showPercentage() { return percentage; }
        };
    }

    @Test public void theOldStyleCarriesOver()
    {
        assertEquals(Look.THIN, saved(true, true, true, false).barStyle());
        assertEquals(Look.THICK, saved(false, true, true, false).barStyle());
    }

    @Test public void theOldHealthNumbersCarryOver()
    {
        assertEquals(HealthDisplay.HITPOINTS, saved(true, true, true, false).healthDisplay());
        assertEquals(HealthDisplay.HITPOINTS, saved(true, true, false, false).healthDisplay());
        assertEquals(HealthDisplay.HITPOINTS, saved(true, false, true, false).healthDisplay());
        assertEquals(HealthDisplay.BOTH, saved(true, true, true, true).healthDisplay());
        assertEquals(HealthDisplay.PERCENT, saved(true, false, false, true).healthDisplay());
        assertEquals(HealthDisplay.NONE, saved(true, false, false, false).healthDisplay());
    }
}
