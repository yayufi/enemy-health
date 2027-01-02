package com.enemyhealth;

/** What the overlay looks like. */
public enum Look
{
    /** A slim bar with the name above it. */
    THIN("Thin"),
    /** A high bar with everything inside. */
    THICK("Modern"),
    /** The layout of the game's own boss bar. */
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
