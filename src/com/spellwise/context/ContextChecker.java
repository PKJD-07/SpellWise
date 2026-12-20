package com.spellwise.context;

import com.spellwise.engine.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Finds real-word errors. For each word that belongs to a confusion set it asks the BigramModel
 * how likely the word and each alternative are between the previous and the next word. If an
 * alternative is more than "threshold" times more likely, the word is reported as a ContextError.
 */
public final class ContextChecker {

    /**
     * The better word must be more than this many times more likely. With add-one smoothing and a corpus of
     * about 40 books, a pair seen 3 times against one never seen is only about 4x, so 10x would miss most errors.
     */
    public static final double DEFAULT_THRESHOLD = 4.0;

    /** Text between two words that ends a sentence: . ! ? or a blank line. */
    private static final Pattern SENTENCE_BREAK = Pattern.compile("[.!?]|\\n\\s*\\n");

    private final BigramModel model;
    private final ConfusionSets sets;
    private final double threshold;

    public ContextChecker(BigramModel model, ConfusionSets sets, double threshold) {
        this.model = Objects.requireNonNull(model, "model");
        this.sets = Objects.requireNonNull(sets, "sets");
        this.threshold = threshold;
    }

    public ContextChecker(BigramModel model) {
        this(model, ConfusionSets.defaults(), DEFAULT_THRESHOLD);
    }

    /** Checks every word of the text. */
    public List<ContextError> check(String text, List<Token> tokens) {
        List<ContextError> errors = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            ContextError error = checkWord(text, tokens, i);
            if (error != null) {
                errors.add(error);
            }
        }
        return errors;
    }

    private ContextError checkWord(String text, List<Token> tokens, int index) {
        Token token = tokens.get(index);
        String word = normalise(token.getWord());
        if (sets.alternativesOf(word).isEmpty()) {
            return null;
        }
        String prev = previousWord(text, tokens, index); // "<s>" at the start of a sentence
        String next = nextWord(text, tokens, index);     // null at the end of a sentence
        if (next == null && prev.equals(BigramBuilder.SENTENCE_START)) {
            return null; // a one-word sentence has no context
        }
        double written = likelihood(prev, word, next);
        String best = null;
        double bestLikelihood = 0;
        for (String alternative : sets.alternativesOf(word)) {
            double likelihood = likelihood(prev, alternative, next);
            if (likelihood > bestLikelihood) {
                best = alternative;
                bestLikelihood = likelihood;
            }
        }
        if (best == null || bestLikelihood / written <= threshold) {
            return null;
        }
        String[] phrases = phrases(prev, word, best, next);
        return new ContextError(token, matchCapitalisation(token.getWord(), best), written, bestLikelihood,
                phrases[0], phrases[1]);
    }

    /** P(word | prev) x P(next | word); the second part is left out at the end of a sentence. */
    private double likelihood(String prev, String word, String next) {
        double p = model.probability(prev, word);
        return next == null ? p : p * model.probabilityNext(word, next);
    }

    /** The two short phrases shown to the user: the side (before or after the word) that tells most. */
    private String[] phrases(String prev, String written, String better, String next) {
        boolean useNext;
        if (next == null) {
            useNext = false;
        } else if (prev.equals(BigramBuilder.SENTENCE_START)) {
            useNext = true;
        } else {
            double before = model.probability(prev, better) / model.probability(prev, written);
            double after = model.probabilityNext(better, next) / model.probabilityNext(written, next);
            useNext = Math.abs(Math.log(after)) >= Math.abs(Math.log(before));
        }
        if (useNext) {
            return new String[] {written + " " + next, better + " " + next};
        }
        String start = prev.equals(BigramBuilder.SENTENCE_START) ? "" : prev + " ";
        return new String[] {start + written, start + better};
    }

    // ---------- neighbours (also used by the SpellChecker to re-rank suggestions) ----------

    /** The word before the token in the same sentence, or "<s>" if the token starts a sentence. */
    public static String previousWord(String text, List<Token> tokens, int index) {
        if (index == 0 || isBreak(text, tokens.get(index - 1), tokens.get(index))) {
            return BigramBuilder.SENTENCE_START;
        }
        return normalise(tokens.get(index - 1).getWord());
    }

    /** The word after the token in the same sentence, or null if the token ends a sentence. */
    public static String nextWord(String text, List<Token> tokens, int index) {
        if (index == tokens.size() - 1 || isBreak(text, tokens.get(index), tokens.get(index + 1))) {
            return null;
        }
        return normalise(tokens.get(index + 1).getWord());
    }

    private static boolean isBreak(String text, Token first, Token second) {
        return SENTENCE_BREAK.matcher(text.substring(first.getEnd(), second.getStart())).find();
    }

    private static String normalise(String word) {
        return word.replace('’', '\'').toLowerCase(Locale.ROOT);
    }

    private static String matchCapitalisation(String original, String word) {
        if (original.length() > 1 && original.equals(original.toUpperCase(Locale.ROOT))) {
            return word.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(original.charAt(0))) {
            return Character.toUpperCase(word.charAt(0)) + word.substring(1);
        }
        return word;
    }
}
