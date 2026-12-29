package com.enemyhealth;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(EnemyHealthConfig.GROUP)
public interface EnemyHealthConfig extends Config
{
    String GROUP = "enemyhealth";

    @ConfigItem(position = 2, keyName = "showCurrentHealth", name = "Show current health",
        description = "Show how much health the enemy has left.<br>"
            + "If RuneLite doesn't know an enemy's max health, this shows a percentage.")
    default boolean showCurrentHealth()
    {
        return true;
    }

    @ConfigItem(position = 3, keyName = "showMaxHealth", name = "Show max health",
        description = "Show how much health the enemy has when it is full.")
    default boolean showMaxHealth()
    {
        return true;
    }

    @ConfigItem(position = 4, keyName = "showPercentage", name = "Show percentage",
        description = "Show the enemy's health as a percentage.<br>Raise Width if this cuts off long names.")
    default boolean showPercentage()
    {
        return false;
    }

    @ConfigItem(position = 5, keyName = "showRecentDamage", name = "Show recent damage",
        description = "Show the health an enemy just lost in yellow for a moment.")
    default boolean showRecentDamage()
    {
        return true;
    }

    @Range(min = 0, max = Integer.MAX_VALUE)
    @Units(Units.SECONDS)
    @ConfigItem(position = 6, keyName = "fadeTimer", name = "Fade timer",
        description = "How long an enemy stays after you leave it or it dies.<br>"
            + "Enter seconds, or 0 to keep it until your next enemy.")
    default int fadeTimer()
    {
        return TargetTracker.DEFAULT_SECONDS;
    }

    // RuneLite saved the defaults of 1.0.1 for everyone, so settings with a new default have a new key.
    @ConfigItem(position = 7, keyName = "thinStyle", name = "Thin style",
        description = "Use a slimmer style with the name and health on top.")
    default boolean thinBars()
    {
        return true;
    }

    @Range(min = BarStyle.MIN_WIDTH, max = BarStyle.MAX_WIDTH)
    @Units(Units.PIXELS)
    @ConfigItem(position = 8, keyName = "width", name = "Width",
        description = "Make the overlay wider or narrower.<br>More width leaves more room for long names.")
    default int barWidth()
    {
        return BarStyle.STANDARD_WIDTH;
    }

    @Range(min = BarStyle.MIN_SCALE, max = BarStyle.MAX_SCALE)
    @Units(Units.PERCENT)
    @ConfigItem(position = 9, keyName = "scale", name = "Scale",
        description = "Make everything bigger, text included.<br>100%, 200% and 300% are the sharpest.")
    default int scale()
    {
        return BarStyle.MIN_SCALE;
    }

    // A blank line in the settings, to set the preview apart.
    @ConfigItem(position = 10, keyName = "space", name = " ", description = "")
    default Void space()
    {
        return null;
    }

    @ConfigItem(position = 11, keyName = "showPreview", name = "Show preview",
        description = "Show a made-up enemy while you move the overlay or change its settings.<br>"
            + "A real enemy takes its place during a fight.")
    default boolean showPreview()
    {
        return false;
    }
}
