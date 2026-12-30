package com.enemyhealth;

/** What the bar looks like. */
public enum Look
{
    /** The layout of the game's own boss bar. */
    NATIVE("Native"),
    /** A high bar with everything inside. */
    THICK("Modern"),
    /** A slim bar with the name above it. */
    THIN("Thin");

    private final String label;

    Look(String label)
    {
        this.label = label;
    }

    @Override public String toString()
    {
        return label;
    }
}
