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
    // Puts a setting's name right beside its box. The empty cell shrinks to the room there is. RuneLite adds
    // the description to the name in the tooltip, so that one has to close the table first.
    String INDENT = "<html><body><table cellpadding=0 cellspacing=0><tr><td width=150></td>"
        + "<td nowrap style='padding-right:7px'>";
    String INDENT_HELP = "</td></tr></table>";

    @ConfigItem(position = 0, keyName = "showPreview", name = "Show preview",
        description = "Shows made-up enemies while you change the settings.")
    default boolean showPreview()
    {
        return false;
    }

    // Blank lines in the settings, to set the groups apart.
    @ConfigItem(position = 1, keyName = "space", name = " ", description = "")
    default Void space()
    {
        return null;
    }

    @ConfigSection(position = 2, name = "General settings", description = "How the overlay looks and what it shows.")
    String GENERAL = "general";

    @ConfigItem(position = 0, section = GENERAL, keyName = "barStyle", name = "Style",
        description = "Changes the look of the overlay.")
    default BarLook barStyle()
    {
        return BarLook.THIN;
    }

    @Range(min = BarStyle.MIN_WIDTH, max = BarStyle.MAX_WIDTH)
    @Units(Units.PIXELS)
    @ConfigItem(position = 1, section = GENERAL, keyName = "barWidth", name = "Width",
        description = "Makes the overlay wider or narrower.")
    default int barWidth()
    {
        return BarStyle.STANDARD_WIDTH;
    }

    @Range(min = BarStyle.MIN_SCALE, max = BarStyle.MAX_SCALE)
    @Units(Units.PERCENT)
    @ConfigItem(position = 2, section = GENERAL, keyName = "scale", name = "Scale",
        description = "Makes everything bigger, text included.")
    default int scale()
    {
        return BarStyle.MIN_SCALE;
    }

    @ConfigItem(position = 3, section = GENERAL, keyName = "secondSpace", name = " ", description = "")
    default Void secondSpace()
    {
        return null;
    }

    @ConfigItem(position = 4, section = GENERAL, keyName = "healthDisplay", name = "Health display",
        description = "Changes how the health is shown.")
    default HealthDisplay healthDisplay()
    {
        return HealthDisplay.HITPOINTS;
    }

    @ConfigItem(position = 5, section = GENERAL, keyName = "showRecentDamage", name = "Show recent damage",
        description = "Highlights the health the enemy just lost.")
    default boolean showRecentDamage()
    {
        return true;
    }

    @Range(min = 0, max = Integer.MAX_VALUE)
    @Units(Units.SECONDS)
    @ConfigItem(position = 6, section = GENERAL, keyName = "fadeTimer", name = "Fade timer",
        description = "How long an enemy stays after the fight, or 0 to keep it.")
    default int fadeTimer()
    {
        return TargetTracker.DEFAULT_SECONDS;
    }

    @ConfigItem(position = 7, section = GENERAL, keyName = "thirdSpace", name = " ", description = "")
    default Void thirdSpace()
    {
        return null;
    }

    @Range(min = 1, max = TargetTracker.SLOTS)
    @ConfigItem(position = 8, section = GENERAL, keyName = "enemiesShown", name = "Enemies shown",
        description = "How many enemies to show, your current one included.")
    default int enemiesShown()
    {
        return 1;
    }

    @ConfigItem(position = 9, section = GENERAL, keyName = "previousEnemies", name = INDENT + "Direction",
        description = INDENT_HELP + "Where your previous enemies go, next to your current one.")
    default PreviousEnemies previousEnemies()
    {
        return PreviousEnemies.LEFT;
    }
}
