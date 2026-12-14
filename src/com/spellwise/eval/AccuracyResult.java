package com.spellwise.eval;

/**
 * The scores of one configuration (algorithm + ranking) over the whole misspelling list:
 * how often the right word was first or in the top 3, how often auto-correct acted and was right,
 * and the average time to find the suggestions for one word.
 */
public final class AccuracyResult {

    private final String name;
    private final int words;
    private final int top1;
    private final int top3;
    private final int autoActed;
    private final int autoRight;
    private final double avgMillisPerWord;

    AccuracyResult(String name, int words, int top1, int top3, int autoActed, int autoRight, double avgMillisPerWord) {
        this.name = name;
        this.words = words;
        this.top1 = top1;
        this.top3 = top3;
        this.autoActed = autoActed;
        this.autoRight = autoRight;
        this.avgMillisPerWord = avgMillisPerWord;
    }

    /** E.g. "Damerau-Levenshtein + smart". */
    public String getName() {
        return name;
    }

    public int getWords() {
        return words;
    }

    /** Percent (0-100) of words whose correct word was the first suggestion. */
    public double getTop1Percent() {
        return percent(top1, words);
    }

    /** Percent (0-100) of words whose correct word was among the first three suggestions. */
    public double getTop3Percent() {
        return percent(top3, words);
    }

    /** How many words auto-correct changed at all (it skips unclear ones). */
    public int getAutoActed() {
        return autoActed;
    }

    /** Percent (0-100) of the words auto-correct changed that it changed to the right word. */
    public double getAutoRightPercent() {
        return percent(autoRight, autoActed);
    }

    public double getAvgMillisPerWord() {
        return avgMillisPerWord;
    }

    private static double percent(int part, int whole) {
        return whole == 0 ? 0.0 : 100.0 * part / whole;
    }
}
