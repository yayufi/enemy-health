package com.enemyhealth;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(EnemyHealthConfig.GROUP)
public interface EnemyHealthConfig extends Config
{
    String GROUP = "enemyhealth";

    @ConfigItem(position = 0, keyName = "showPreview", name = "Show preview",
        description = "Shows a made-up enemy.")
    default boolean showPreview()
    {
        return false;
    }

    // A blank line in the settings.
    @ConfigItem(position = 1, keyName = "space", name = " ", description = "")
    default Void space()
    {
        return null;
    }

    @ConfigSection(position = 2, name = "General settings", description = "Style, size and health.")
    String GENERAL = "general";

    @ConfigItem(position = 0, section = GENERAL, keyName = "barStyle", name = "Style",
        description = "Native: Name above the bar, health inside.<br>"
            + "Modern: Name and health inside the bar.<br>"
            + "Thin: Name and health above the bar.")
    default Look barStyle()
    {
        return Look.THIN;
    }

    // RuneLite saved the wider default of 1.0.1 for everyone as "barWidth", so this has its own key.
    @Range(min = BarStyle.MIN_WIDTH, max = BarStyle.MAX_WIDTH)
    @Units(Units.PIXELS)
    @ConfigItem(position = 1, section = GENERAL, keyName = "width", name = "Width",
        description = "More width fits longer names.")
    default int barWidth()
    {
        return BarStyle.STANDARD_WIDTH;
    }

    @Range(min = BarStyle.MIN_SCALE, max = BarStyle.MAX_SCALE)
    @Units(Units.PERCENT)
    @ConfigItem(position = 2, section = GENERAL, keyName = "scale", name = "Scale",
        description = "Text gets bigger too.")
    default int scale()
    {
        return BarStyle.MIN_SCALE;
    }

    // A blank line in the settings.
    @ConfigItem(position = 3, section = GENERAL, keyName = "space2", name = " ", description = "")
    default Void space2()
    {
        return null;
    }

    @ConfigItem(position = 4, section = GENERAL, keyName = "healthDisplay", name = "Health display",
        description = "Hitpoints: 24/35<br>Percent: 68%<br>Both: 24/35 (68%)<br>None: No numbers.")
    default HealthDisplay healthDisplay()
    {
        return HealthDisplay.HITPOINTS;
    }

    @ConfigItem(position = 5, section = GENERAL, keyName = "showRecentDamage", name = "Show recent damage",
        description = "Shows the last hit in yellow.")
    default boolean showRecentDamage()
    {
        return true;
    }

    @Range(min = 0, max = Integer.MAX_VALUE)
    @Units(Units.SECONDS)
    @ConfigItem(position = 6, section = GENERAL, keyName = "fadeTimer", name = "Fade timer",
        description = "Hides the enemy after the fight.<br>0 keeps it on screen.")
    default int fadeTimer()
    {
        return TargetTracker.DEFAULT_SECONDS;
    }
}
