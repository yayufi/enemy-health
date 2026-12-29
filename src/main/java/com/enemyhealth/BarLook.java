package com.enemyhealth;

/** What the bars look like. The settings save these names, so only the labels can change. */
public enum BarLook
{
    /** A boxed bar with the name on its own line above the health. */
    NATIVE("Native"),
    /** A high bar with everything inside, which was the default up to 1.0.1. */
    THICK("Modern"),
    /** A slim bar with the name above it. */
    THIN("Thin");

    private final String label;

    BarLook(String label)
    {
        this.label = label;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
