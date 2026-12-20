package com.spellwise.engine;

import java.util.Locale;
import java.util.Objects;

/**
 * One possible correction: the word, how many edits away it is, how common it is,
 * and the score that ranks it. The score is the sum of six parts (distance, frequency,
 * sound, first letter, learned, context) which are all kept, so explain() can show why it ranks here.
 * Sorting a list of Suggestions puts the best score first.
 */
public class Suggestion implements Comparable<Suggestion> {

    private final String word;
    private final double distance;
    private final long frequency;
    private final double distancePart;
    private final double frequencyPart;
    private final double soundBonus;
    private final double firstLetterBonus;
    private final double learnedBonus;
    private final double contextBonus;
    private final double score;

    public Suggestion(String word, double distance, long frequency, double distancePart, double frequencyPart,
                      double soundBonus, double firstLetterBonus, double learnedBonus) {
        this(word, distance, frequency, distancePart, frequencyPart, soundBonus, firstLetterBonus, learnedBonus, 0.0);
    }

    /** Same, plus the bonus for how well the word fits between its neighbours (0 when context is not used). */
    public Suggestion(String word, double distance, long frequency, double distancePart, double frequencyPart,
                      double soundBonus, double firstLetterBonus, double learnedBonus, double contextBonus) {
        this.word = Objects.requireNonNull(word, "word");
        this.distance = distance;
        this.frequency = frequency;
        this.distancePart = distancePart;
        this.frequencyPart = frequencyPart;
        this.soundBonus = soundBonus;
        this.firstLetterBonus = firstLetterBonus;
        this.learnedBonus = learnedBonus;
        this.contextBonus = contextBonus;
        this.score = distancePart + frequencyPart + soundBonus + firstLetterBonus + learnedBonus + contextBonus;
    }

    public String getWord() {
        return word;
    }

    /** Edit distance; a whole number except with the keyboard-aware algorithm (e.g. 0.5). */
    public double getDistance() {
        return distance;
    }

    /** The distance for display: "1" for a whole number, "0.5" otherwise. */
    public String distanceText() {
        return distance == Math.rint(distance) ? String.valueOf((long) distance)
                : String.format(Locale.ROOT, "%.1f", distance);
    }

    public long getFrequency() {
        return frequency;
    }

    public double getScore() {
        return score;
    }

    public double getDistancePart() {
        return distancePart;
    }

    public double getFrequencyPart() {
        return frequencyPart;
    }

    public double getSoundBonus() {
        return soundBonus;
    }

    public double getFirstLetterBonus() {
        return firstLetterBonus;
    }

    public double getLearnedBonus() {
        return learnedBonus;
    }

    public double getContextBonus() {
        return contextBonus;
    }

    /**
     * The score broken into its parts, e.g.
     * "distance -3.0, frequency +5.0, sounds alike +0.3, same first letter +0.4".
     * A bonus that is zero is left out.
     */
    public String explain() {
        StringBuilder text = new StringBuilder();
        text.append(part("distance", distancePart));
        text.append(", ").append(part("frequency", frequencyPart));
        if (soundBonus != 0) {
            text.append(", ").append(part("sounds alike", soundBonus));
        }
        if (firstLetterBonus != 0) {
            text.append(", ").append(part("same first letter", firstLetterBonus));
        }
        if (learnedBonus != 0) {
            text.append(", ").append(part("learned", learnedBonus));
        }
        if (contextBonus != 0) {
            text.append(", ").append(part("context", contextBonus));
        }
        return text.toString();
    }

    /** "name +1.5" (always with a sign; "+0.0" instead of "-0.0"). */
    private static String part(String name, double value) {
        return name + " " + String.format(Locale.ROOT, "%+.1f", value + 0.0);
    }

    /** Same suggestion with a different spelling of the word (used to copy the user's capitalisation). */
    public Suggestion withWord(String newWord) {
        return new Suggestion(newWord, distance, frequency, distancePart, frequencyPart,
                soundBonus, firstLetterBonus, learnedBonus, contextBonus);
    }

    /** Same suggestion with a context bonus (how well it fits between the neighbouring words). */
    public Suggestion withContextBonus(double bonus) {
        return new Suggestion(word, distance, frequency, distancePart, frequencyPart,
                soundBonus, firstLetterBonus, learnedBonus, bonus);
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
        return Double.compare(distance, s.distance) == 0 && frequency == s.frequency
                && Double.compare(score, s.score) == 0 && word.equals(s.word);
    }

    @Override
    public int hashCode() {
        return Objects.hash(word, distance, frequency, score);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s (distance %s, score %.2f)", word, distanceText(), score);
    }
}
