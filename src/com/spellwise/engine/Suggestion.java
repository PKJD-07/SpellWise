package com.spellwise.engine;

import java.util.Objects;

/**
 * One possible correction: the word, how many edits away it is, how common it is,
 * and the score that ranks it. Sorting a list of Suggestions puts the best score first.
 */
public class Suggestion implements Comparable<Suggestion> {

    private final String word;
    private final int distance;
    private final long frequency;
    private final double score;

    public Suggestion(String word, int distance, long frequency, double score) {
        this.word = Objects.requireNonNull(word, "word");
        this.distance = distance;
        this.frequency = frequency;
        this.score = score;
    }

    public String getWord() {
        return word;
    }

    public int getDistance() {
        return distance;
    }

    public long getFrequency() {
        return frequency;
    }

    public double getScore() {
        return score;
    }

    /** Same suggestion with a different spelling of the word (used to copy the user's capitalisation). */
    public Suggestion withWord(String newWord) {
        return new Suggestion(newWord, distance, frequency, score);
    }

    /** Higher score first; equal scores are ordered alphabetically so results are stable. */
    @Override
    public int compareTo(Suggestion other) {
        int byScore = Double.compare(other.score, score);
        return byScore != 0 ? byScore : word.compareTo(other.word);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Suggestion)) {
            return false;
        }
        Suggestion s = (Suggestion) other;
        return distance == s.distance && frequency == s.frequency
                && Double.compare(score, s.score) == 0 && word.equals(s.word);
    }

    @Override
    public int hashCode() {
        return Objects.hash(word, distance, frequency, score);
    }

    @Override
    public String toString() {
        return String.format("%s (distance %d, score %.2f)", word, distance, score);
    }
}
