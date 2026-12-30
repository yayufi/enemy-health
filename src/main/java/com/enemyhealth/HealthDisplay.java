package com.enemyhealth;

/** Which health numbers the bar shows. */
public enum HealthDisplay
{
    /** What is left and the most it can be. */
    HITPOINTS("Hitpoints"),
    PERCENT("Percent"),
    BOTH("Both"),
    NONE("None");

    private final String label;

    HealthDisplay(String label)
    {
        this.label = label;
    }

    @Override public String toString()
    {
        return label;
    }
}
