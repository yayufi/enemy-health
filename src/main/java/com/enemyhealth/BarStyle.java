package com.enemyhealth;

/** The player's settings for how the bar looks, kept within their limits. */
final class BarStyle
{
    static final int STANDARD_WIDTH = 180, MIN_WIDTH = 120, MAX_WIDTH = 400;
    static final int MIN_SCALE = 100, MAX_SCALE = 300;
    final int enemies, width;
    final PreviousEnemies side;
    final boolean currentHealth, maxHealth, percentage, damage, thick, preview;
    final double scale;

    BarStyle(EnemyHealthConfig config)
    {
        enemies = limit(config.enemiesShown(), 1, TargetTracker.SLOTS);
        side = config.previousEnemies();
        currentHealth = config.showCurrentHealth();
        maxHealth = config.showMaxHealth();
        percentage = config.showPercentage();
        damage = config.showRecentDamage();
        thick = !config.thinBars();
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
