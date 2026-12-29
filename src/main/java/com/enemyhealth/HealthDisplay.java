package com.enemyhealth;

/** Which numbers show an enemy's health. The settings save these names, so only the labels can change. */
public enum HealthDisplay
{
    HITPOINTS("Hitpoints"),
    PERCENT("Percent"),
    BOTH("Both"),
    NONE("None");

    private final String label;

    HealthDisplay(String label)
    {
        this.label = label;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
