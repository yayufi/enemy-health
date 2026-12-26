package com.enemyhealth;

/** Which side of the current enemy the previous ones go. */
public enum PreviousEnemies
{
    LEFT("Left"),
    RIGHT("Right"),
    ABOVE("Above"),
    BELOW("Below");

    private final String label;

    PreviousEnemies(String label)
    {
        this.label = label;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
