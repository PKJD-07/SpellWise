package com.spellwise.index;

/**
 * Member 2: Data Structures
 * Owns package: com.spellwise.index
 */
public class Suggestion {
    private final String word;
    private final int distance;
    private final int frequency;

    public Suggestion(String word, int distance, int frequency) {
        this.word = word;
        this.distance = distance;
        this.frequency = frequency;
    }

    public String getWord() { return word; }
    public int getDistance() { return distance; }
    public int getFrequency() { return frequency; }

    @Override
    public String toString() {
        return word + " (d=" + distance + ", f=" + frequency + ")";
    }
}