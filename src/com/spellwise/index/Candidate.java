package com.spellwise.index;

import java.util.Objects;

/**
 * One dictionary match returned by an index search, holding the candidate word
 * and its edit distance from the queried word.
 */
public final class Candidate {

    private final String word;
    private final int distance;

    public Candidate(String word, int distance) {
        this.word = Objects.requireNonNull(word, "word");
        this.distance = distance;
    }

    public String getWord() {
        return word;
    }

    public int getDistance() {
        return distance;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Candidate)) {
            return false;
        }
        Candidate that = (Candidate) other;
        return distance == that.distance && word.equals(that.word);
    }

    @Override
    public int hashCode() {
        return Objects.hash(word, distance);
    }

    @Override
    public String toString() {
        return word + " (d=" + distance + ")";
    }
}