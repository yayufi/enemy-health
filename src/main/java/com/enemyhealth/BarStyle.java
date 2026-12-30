package com.enemyhealth;

/** The player's settings for how the bar looks, kept within their limits. */
final class BarStyle
{
    static final int STANDARD_WIDTH = 180, MIN_WIDTH = 120, MAX_WIDTH = 400;
    static final int MIN_SCALE = 100, MAX_SCALE = 300;
    final int width;
    final boolean hitpoints, percentage, damage, thick, boxed, preview;
    final double scale;

    BarStyle(EnemyHealthConfig config)
    {
        HealthDisplay display = config.healthDisplay();
        hitpoints = display == HealthDisplay.HITPOINTS || display == HealthDisplay.BOTH;
        percentage = display == HealthDisplay.PERCENT || display == HealthDisplay.BOTH;
        damage = config.showRecentDamage();
        boxed = config.barStyle() == Look.NATIVE;
        thick = config.barStyle() == Look.THICK;
        preview = config.showPreview();
        width = limit(config.barWidth(), MIN_WIDTH, MAX_WIDTH);
        scale = limit(config.scale(), MIN_SCALE, MAX_SCALE) / 100.0;
    }

    // Numbers outside the limits can only come from an edited settings file.
    private static int limit(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
