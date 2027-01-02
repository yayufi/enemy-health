package com.enemyhealth;

/** What the overlay looks like. */
public enum Look
{
    /** A slim bar with the name above it. */
    THIN("Thin"),
    /** A high bar with everything inside. */
    THICK("Modern"),
    /** A box with the name above the bar and the health inside the bar. */
    NATIVE("Native");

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
