package com.spellwise.eval;

/**
 * The score of the context check over the sentences in data/context_errors.txt: how many of the
 * real-word errors it found (with the right better word), and how many false alarms it raised on
 * the same sentences once the error was corrected.
 */
public final class ContextAccuracyResult {

    private final int sentences;
    private final int found;
    private final int falseAlarms;

    ContextAccuracyResult(int sentences, int found, int falseAlarms) {
        this.sentences = sentences;
        this.found = found;
        this.falseAlarms = falseAlarms;
    }

    /** How many sentences with a real-word error were tested. */
    public int getSentences() {
        return sentences;
    }

    /** In how many of them the error was flagged with the right better word. */
    public int getFound() {
        return found;
    }

    /** How many words were wrongly flagged in the corrected sentences. */
    public int getFalseAlarms() {
        return falseAlarms;
    }

    public double getFoundPercent() {
        return sentences == 0 ? 0.0 : 100.0 * found / sentences;
    }

    /** E.g. "Context check: found 30 of 40 real-word errors (75.0%), 2 false alarms". */
    public String summary() {
        return String.format(java.util.Locale.ROOT, "Context check: found %d of %d real-word errors (%.1f%%), %d false alarms",
                found, sentences, getFoundPercent(), falseAlarms);
    }
}
