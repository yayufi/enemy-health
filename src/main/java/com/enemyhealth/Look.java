package com.enemyhealth;

/** What the overlay looks like. */
public enum Look
{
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
