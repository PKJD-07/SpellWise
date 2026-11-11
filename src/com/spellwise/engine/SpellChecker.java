package com.spellwise.engine;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The one entry point to spell checking (Facade pattern): it hides the dictionary,
 * the tokenizer and the edit-distance algorithm behind isCorrect(), suggest() and check().
 */
public class SpellChecker {

    private static final int MAX_LENGTH_GAP = 2;
    private static final int MAX_DISTANCE = 2;
    private static final int MAX_SUGGESTIONS = 5;
    private static final double DISTANCE_PENALTY = 3.0;
    private static final double FREQUENCY_WEIGHT = 5.0;

    private final WordDictionary dictionary;
    private final Tokenizer tokenizer = new Tokenizer();
    /** lowercase word -> its suggestions (lowercase); cleared when the algorithm changes */
    private final Map<String, List<Suggestion>> cache = new HashMap<>();
    private EditDistance algorithm;

    public SpellChecker(WordDictionary dictionary) {
        this(dictionary, new DamerauLevenshteinDistance());
    }

    public SpellChecker(WordDictionary dictionary, EditDistance algorithm) {
        this.dictionary = Objects.requireNonNull(dictionary, "dictionary");
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
    }

    public EditDistance getAlgorithm() {
        return algorithm;
    }

    /** Switches the edit-distance algorithm. Old suggestions were made with the old one, so the cache is emptied. */
    public void setAlgorithm(EditDistance algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
        cache.clear();
    }

    /**
     * A word is correct if it is in the dictionary, or it is a possessive ("John's") of a
     * dictionary word, or it is written in capitals (an acronym such as NASA).
     */
    public boolean isCorrect(String word) {
        String straight = straightenApostrophes(word);
        if (straight.isEmpty()) {
            return true;
        }
        String lower = straight.toLowerCase(Locale.ROOT);
        if (dictionary.contains(lower)) {
            return true;
        }
        if (lower.endsWith("'s") && dictionary.contains(lower.substring(0, lower.length() - 2))) {
            return true;
        }
        return isAllCapitals(straight);
    }

    /**
     * The best corrections for a word: dictionary words of similar length that are at most
     * 2 edits away, ranked by score = -3 * distance + 5 * log(frequency + 1) / log(maxFrequency + 1).
     * So a closer word wins, and between equally close words the more common one wins.
     */
    public List<Suggestion> suggest(String word) {
        String straight = straightenApostrophes(word);
        if (straight.isBlank()) {
            return Collections.emptyList();
        }
        List<Suggestion> lowercase = cache.computeIfAbsent(straight.toLowerCase(Locale.ROOT), this::findSuggestions);
        List<Suggestion> result = new ArrayList<>(lowercase.size());
        for (Suggestion s : lowercase) {
            result.add(s.withWord(matchCapitalisation(straight, s.getWord())));
        }
        return result;
    }

    /** Finds every misspelled word in the text, each with its suggestions. */
    public List<Misspelling> check(String text) {
        List<Misspelling> result = new ArrayList<>();
        for (Token token : tokenizer.tokenize(text)) {
            if (!isCorrect(token.getWord())) {
                result.add(new Misspelling(token, suggest(token.getWord())));
            }
        }
        return result;
    }

    /** The slow part: compare the (lowercase) word with every dictionary word of a similar length. */
    private List<Suggestion> findSuggestions(String lower) {
        double logMax = Math.log(dictionary.maxFrequency() + 1.0);
        List<Suggestion> found = new ArrayList<>();
        for (String candidate : dictionary.allWords()) {
            if (Math.abs(candidate.length() - lower.length()) > MAX_LENGTH_GAP) {
                continue; // too different in length to be within 2 edits
            }
            int distance = algorithm.distance(lower, candidate);
            if (distance > MAX_DISTANCE) {
                continue;
            }
            long frequency = dictionary.frequency(candidate);
            double popularity = logMax == 0 ? 0 : Math.log(frequency + 1.0) / logMax;
            double score = -DISTANCE_PENALTY * distance + FREQUENCY_WEIGHT * popularity;
            found.add(new Suggestion(candidate, distance, frequency, score));
        }
        Collections.sort(found);
        int count = Math.min(MAX_SUGGESTIONS, found.size());
        return Collections.unmodifiableList(new ArrayList<>(found.subList(0, count)));
    }

    /** Teh -> The, TEH -> THE, teh -> the. */
    private static String matchCapitalisation(String original, String suggestion) {
        if (isAllCapitals(original)) {
            return suggestion.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(original.charAt(0))) {
            return Character.toUpperCase(suggestion.charAt(0)) + suggestion.substring(1);
        }
        return suggestion;
    }

    /** At least two letters and no lowercase letters, e.g. NASA. */
    private static boolean isAllCapitals(String word) {
        if (word.length() < 2) {
            return false;
        }
        for (int i = 0; i < word.length(); i++) {
            if (!Character.isUpperCase(word.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String straightenApostrophes(String word) {
        return word.replace('’', '\'');
    }
}
