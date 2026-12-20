package com.spellwise.engine;

import com.spellwise.context.BigramModel;
import com.spellwise.context.ContextChecker;
import com.spellwise.context.ContextError;
import com.spellwise.dictionary.DictionaryListener;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import com.spellwise.index.Candidate;
import com.spellwise.index.CandidateSearcher;
import com.spellwise.index.TrieSearcher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The one entry point to spell checking (Facade pattern): it hides the dictionary,
 * the tokenizer, the edit-distance algorithm and the CandidateSearcher behind
 * isCorrect(), suggest() and check(). Uses TrieSearcher by default.
 */
public class SpellChecker {

    private static final int MAX_DISTANCE = 2;
    private static final int MAX_SUGGESTIONS = 5;
    private static final double DISTANCE_PENALTY = 3.0;
    private static final double FREQUENCY_WEIGHT = 5.0;
    private static final double SOUND_BONUS = 0.3;
    private static final double FIRST_LETTER_BONUS = 0.4;
    private static final double LEARNED_BONUS = 6.0; // the user chose this suggestion for this word before
    /** autoCorrect only changes a word if the best suggestion beats the second by this much. */
    private static final double AUTO_CORRECT_MARGIN = 1.0;
    /** How much the context counts: bonus = 0.5 * ln(likelihood between the neighbours) above the least likely suggestion. */
    private static final double CONTEXT_WEIGHT = 0.5;

    private final WordDictionary dictionary;
    private final Tokenizer tokenizer = new Tokenizer();
    private final LearningModel learning;
    /** lowercase words the user chose to ignore in this session */
    private final Set<String> ignored = new HashSet<>();
    /** lowercase word -> its suggestions (lowercase); cleared when the algorithm or searcher changes */
    private final Map<String, List<Suggestion>> cache = new HashMap<>();
    private EditDistance algorithm;
    private CandidateSearcher searcher;
    private boolean smartRanking = true; // false = rank by distance and frequency only
    private BigramModel bigrams;          // null = no context information available
    private ContextChecker contextChecker;
    private volatile boolean contextEnabled = true; // read by the check thread, set by the checkbox

    public SpellChecker(WordDictionary dictionary) {
        this(dictionary, new DamerauLevenshteinDistance());
    }

    public SpellChecker(WordDictionary dictionary, EditDistance algorithm) {
        this(dictionary, algorithm, new TrieSearcher(dictionary, algorithm));
    }

    public SpellChecker(WordDictionary dictionary, EditDistance algorithm, CandidateSearcher searcher) {
        this(dictionary, algorithm, searcher, new LearningModel());
    }

    /** Same as above, with a LearningModel that remembers the user's choices (e.g. one saved in data/learning.txt). */
    public SpellChecker(WordDictionary dictionary, EditDistance algorithm, CandidateSearcher searcher,
                        LearningModel learning) {
        this.dictionary = Objects.requireNonNull(dictionary, "dictionary");
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
        this.searcher = Objects.requireNonNull(searcher, "searcher");
        this.learning = Objects.requireNonNull(learning, "learning");
        this.searcher.setAlgorithm(this.algorithm);
        // Observer: when the user adds or removes a word, old suggestions may be wrong, so forget them
        dictionary.addListener(new DictionaryListener() {
            @Override
            public void wordAdded(String word) {
                cache.clear();
            }

            @Override
            public void wordRemoved(String word) {
                cache.clear();
            }
        });
    }

    /** The user chose "Ignore": this word counts as correct until the program is closed (it is not saved). */
    public void ignoreWord(String word) {
        ignored.add(straightenApostrophes(word).toLowerCase(Locale.ROOT));
    }

    /**
     * The user applied a suggestion: remember it, so next time this suggestion is ranked higher
     * for the same misspelling.
     */
    public void acceptCorrection(String misspelled, String chosen) {
        String straight = straightenApostrophes(misspelled); // same form that suggest() looks up
        learning.record(straight, chosen);
        cache.remove(straight.toLowerCase(Locale.ROOT));
    }

    public WordDictionary getDictionary() {
        return dictionary;
    }

    public CandidateSearcher getSearcher() {
        return searcher;
    }

    /** Switches the candidate searcher (e.g. Trie vs Brute force) and clears cached suggestions. */
    public void setSearcher(CandidateSearcher searcher) {
        this.searcher = Objects.requireNonNull(searcher, "searcher");
        this.searcher.setAlgorithm(this.algorithm);
        cache.clear();
    }

    /**
     * Smart ranking (the default) adds the Soundex and first-letter bonuses to the score; basic ranking
     * uses only distance and frequency. Used by the accuracy evaluation to compare the two.
     */
    public void setSmartRanking(boolean smartRanking) {
        this.smartRanking = smartRanking;
        cache.clear();
    }

    public boolean isSmartRanking() {
        return smartRanking;
    }

    /** Switches the edit-distance algorithm. Old suggestions were made with the old one, so the cache is emptied. */
    public void setAlgorithm(EditDistance algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
        this.searcher.setAlgorithm(this.algorithm);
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
        if (dictionary.contains(lower) || ignored.contains(lower)) {
            return true;
        }
        if (lower.endsWith("'s") && dictionary.contains(lower.substring(0, lower.length() - 2))) {
            return true;
        }
        return isAllCapitals(straight);
    }

    /**
     * The best corrections for a word: dictionary words that are at most 2 edits away,
     * ranked by score = -3 * distance + 5 * log(frequency + 1) / log(maxFrequency + 1)
     * + 0.3 if it sounds alike (same Soundex) + 0.4 if it starts with the same letter
     * + 6 if the user chose this suggestion for this word before (see acceptCorrection).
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

    /** Gives the checker the word-pair counts it needs for context (null removes them). */
    public void setBigramModel(BigramModel model) {
        this.bigrams = model;
        this.contextChecker = model == null ? null : new ContextChecker(model);
    }

    public boolean hasContextModel() {
        return bigrams != null;
    }

    /** Context on (the default) or off. Off means suggestions are ranked as before and real-word errors are not looked for. */
    public void setContextEnabled(boolean enabled) {
        this.contextEnabled = enabled;
    }

    public boolean isContextEnabled() {
        return contextEnabled;
    }

    private boolean usesContext() {
        return contextEnabled && bigrams != null;
    }

    /**
     * Like suggest(word), but suggestions that fit between the previous and the next word rank higher:
     * context bonus = 0.5 x ln(P(suggestion | prev) x P(next | suggestion)), measured above the least likely
     * suggestion so the bonus is never negative. prev is "&lt;s&gt;" or null at the start of a sentence, next is null at its end.
     */
    public List<Suggestion> suggest(String word, String prev, String next) {
        List<Suggestion> base = suggest(word);
        if (!usesContext() || base.size() < 2) {
            return base;
        }
        double[] logLikelihood = new double[base.size()];
        double lowest = Double.MAX_VALUE;
        for (int i = 0; i < base.size(); i++) {
            String candidate = base.get(i).getWord();
            double p = bigrams.probability(prev, candidate);
            if (next != null) {
                p *= bigrams.probabilityNext(candidate, next);
            }
            logLikelihood[i] = Math.log(p);
            lowest = Math.min(lowest, logLikelihood[i]);
        }
        List<Suggestion> ranked = new ArrayList<>(base.size());
        for (int i = 0; i < base.size(); i++) {
            ranked.add(base.get(i).withContextBonus(CONTEXT_WEIGHT * (logLikelihood[i] - lowest)));
        }
        Collections.sort(ranked);
        return Collections.unmodifiableList(ranked);
    }

    /** Suggestions for the token at this position, ranked with the words around it in the same sentence. */
    public List<Suggestion> suggestInContext(String text, List<Token> tokens, int index) {
        String word = tokens.get(index).getWord();
        if (!usesContext()) {
            return suggest(word);
        }
        return suggest(word, ContextChecker.previousWord(text, tokens, index), ContextChecker.nextWord(text, tokens, index));
    }

    /** Correctly spelled but probably wrong words (their / there ...). Empty when context is off. */
    public List<ContextError> checkContext(String text, List<Token> tokens) {
        if (!usesContext()) {
            return Collections.emptyList();
        }
        List<ContextError> errors = new ArrayList<>();
        for (ContextError error : contextChecker.check(text, tokens)) {
            if (!ignored.contains(error.getToken().getWord().toLowerCase(Locale.ROOT))) {
                errors.add(error);
            }
        }
        return errors;
    }

    /** Same, for a plain text. */
    public List<ContextError> checkContext(String text) {
        return checkContext(text, tokenizer.tokenize(text));
    }

    /** Finds every misspelled word in the text, each with its suggestions (ranked with context if it is on). */
    public List<Misspelling> check(String text) {
        List<Misspelling> result = new ArrayList<>();
        List<Token> tokens = tokenizer.tokenize(text);
        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);
            if (!isCorrect(token.getWord())) {
                result.add(new Misspelling(token, suggestInContext(text, tokens, i)));
            }
        }
        return result;
    }

    /**
     * Replaces misspelled words with their best suggestion, but only when we are fairly sure:
     * the best score must beat the second best by at least 1.0 (or be the only suggestion).
     * Words with no suggestion, or with a close call, are left as they are and counted as skipped.
     */
    public AutoCorrectResult autoCorrect(String text) {
        StringBuilder corrected = new StringBuilder();
        List<String> changes = new ArrayList<>();
        int skipped = 0;
        int copiedUpTo = 0; // text before this position is already in "corrected"
        for (Token token : tokenizer.tokenize(text)) {
            if (isCorrect(token.getWord())) {
                continue;
            }
            List<Suggestion> suggestions = suggest(token.getWord());
            if (!isClearWinner(suggestions)) {
                skipped++;
                continue;
            }
            String replacement = suggestions.get(0).getWord();
            corrected.append(text, copiedUpTo, token.getStart()).append(replacement);
            copiedUpTo = token.getEnd();
            changes.add(token.getWord() + " -> " + replacement);
        }
        corrected.append(text, copiedUpTo, text.length());
        return new AutoCorrectResult(corrected.toString(), changes, skipped);
    }

    /** True if there is a best suggestion that is clearly better than the runner-up. */
    private static boolean isClearWinner(List<Suggestion> suggestions) {
        if (suggestions.isEmpty()) {
            return false;
        }
        if (suggestions.size() == 1) {
            return true;
        }
        // small tolerance so a gap of exactly 1.0 is not lost to rounding
        return suggestions.get(0).getScore() - suggestions.get(1).getScore() >= AUTO_CORRECT_MARGIN - 1e-9;
    }

    /** Delegates candidate lookup to the configured CandidateSearcher, then ranks matches. */
    private List<Suggestion> findSuggestions(String lower) {
        List<Candidate> candidates = searcher.search(lower, MAX_DISTANCE);
        double logMax = Math.log(dictionary.maxFrequency() + 1.0);
        String sound = Soundex.encode(lower);
        List<Suggestion> found = new ArrayList<>(candidates.size());
        for (Candidate candidate : candidates) {
            String candidateWord = candidate.getWord();
            long frequency = dictionary.frequency(candidateWord);
            double popularity = logMax == 0 ? 0 : Math.log(frequency + 1.0) / logMax;
            // whole number for most algorithms, 0.5 steps for the keyboard-aware one
            double distance = algorithm.weightedDistance(lower, candidateWord);
            double distancePart = -DISTANCE_PENALTY * distance;
            double frequencyPart = FREQUENCY_WEIGHT * popularity;
            boolean soundsAlike = smartRanking && !sound.isEmpty() && sound.equals(Soundex.encode(candidateWord));
            boolean sameFirstLetter = smartRanking && !candidateWord.isEmpty() && candidateWord.charAt(0) == lower.charAt(0);
            found.add(new Suggestion(candidateWord, distance, frequency, distancePart, frequencyPart,
                    soundsAlike ? SOUND_BONUS : 0, sameFirstLetter ? FIRST_LETTER_BONUS : 0,
                    learning.count(lower, candidateWord) > 0 ? LEARNED_BONUS : 0));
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
        return word.replace('\u2019', '\'');
    }
}