package com.spellwise.context;

import com.spellwise.engine.Token;
import java.util.Locale;
import java.util.Objects;

/**
 * A correctly spelled word that is probably the wrong word, e.g. "there" in "I parked there car".
 * It keeps the better word and how likely the written and the better word are in this context.
 */
public final class ContextError {

    private final Token token;
    private final String suggestion;
    private final double writtenProbability;
    private final double suggestionProbability;
    private final String writtenPhrase;
    private final String suggestionPhrase;

    public ContextError(Token token, String suggestion, double writtenProbability, double suggestionProbability,
                        String writtenPhrase, String suggestionPhrase) {
        this.token = Objects.requireNonNull(token, "token");
        this.suggestion = Objects.requireNonNull(suggestion, "suggestion");
        this.writtenProbability = writtenProbability;
        this.suggestionProbability = suggestionProbability;
        this.writtenPhrase = writtenPhrase;
        this.suggestionPhrase = suggestionPhrase;
    }

    public Token getToken() {
        return token;
    }

    /** The better word, with the capitalisation of the written one. */
    public String getSuggestion() {
        return suggestion;
    }

    /** How likely the written word is between its neighbours. */
    public double getWrittenProbability() {
        return writtenProbability;
    }

    /** How likely the better word is between the same neighbours. */
    public double getSuggestionProbability() {
        return suggestionProbability;
    }

    /** How many times more likely the better word is. */
    public double getRatio() {
        return suggestionProbability / writtenProbability;
    }

    /** E.g. "'their car' is 40x more likely than 'there car'". */
    public String explain() {
        double ratio = getRatio();
        String times = ratio >= 10 ? String.format(Locale.ROOT, "%.0f", ratio) : String.format(Locale.ROOT, "%.1f", ratio);
        return "'" + suggestionPhrase + "' is " + times + "x more likely than '" + writtenPhrase + "'";
    }

    @Override
    public String toString() {
        return token.getWord() + " -> " + suggestion + " (" + explain() + ")";
    }
}
