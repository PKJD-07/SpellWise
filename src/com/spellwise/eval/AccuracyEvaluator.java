package com.spellwise.eval;

import com.spellwise.context.BigramModel;
import com.spellwise.context.ContextError;
import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import com.spellwise.distance.KeyboardAwareDistance;
import com.spellwise.distance.LevenshteinDistance;
import com.spellwise.engine.AutoCorrectResult;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Measures how good the suggestions are. For every "misspelling correct" pair in
 * data/common_misspellings.txt it asks the SpellChecker for suggestions and checks
 * whether the correct word is first (top-1) or among the first three (top-3), and whether
 * autoCorrect, when it changes the word, changes it to the right one.
 * It does this for six configurations: Levenshtein, Damerau-Levenshtein and Keyboard-aware, each with
 * basic ranking (distance + frequency) and smart ranking (plus Soundex and first letter).
 * The checkers used here have no learned choices and no user words, so the numbers are repeatable.
 */
public final class AccuracyEvaluator {

    /** Where the test pairs live, relative to the project folder. */
    public static final Path DEFAULT_FILE = Paths.get("data", "common_misspellings.txt");

    private static final int WARM_UP_WORDS = 20; // a first run so the JVM is warm before we time anything

    /** One test case: a misspelled word and the word that was meant. */
    public static final class Pair {
        private final String misspelled;
        private final String correct;

        public Pair(String misspelled, String correct) {
            this.misspelled = misspelled;
            this.correct = correct;
        }

        public String getMisspelled() {
            return misspelled;
        }

        public String getCorrect() {
            return correct;
        }
    }

    private final WordDictionary dictionary;
    private final List<Pair> pairs;

    public AccuracyEvaluator(WordDictionary dictionary, List<Pair> pairs) {
        this.dictionary = dictionary;
        this.pairs = pairs;
    }

    /** Loads the standard word list and the standard pairs file, then runs all six configurations. */
    public static List<AccuracyResult> runDefault() throws DictionaryLoadException, IOException {
        WordDictionary dictionary = WordDictionary.load(WordDictionary.DEFAULT_FILE); // no user words
        return new AccuracyEvaluator(dictionary, loadPairs(DEFAULT_FILE)).runAll();
    }

    /** Reads "misspelling correct" lines; blank lines and lines starting with # are skipped. */
    public static List<Pair> loadPairs(Path file) throws IOException {
        List<Pair> pairs = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            if (parts.length == 2) {
                pairs.add(new Pair(parts[0].toLowerCase(Locale.ROOT), parts[1].toLowerCase(Locale.ROOT)));
            }
        }
        return pairs;
    }

    // ---------- context check (real-word errors) ----------

    /** Where the real-word error sentences live, relative to the project folder. */
    public static final Path CONTEXT_FILE = Paths.get("data", "context_errors.txt");

    /** One sentence with a real-word error: the wrong word that is written and the word that was meant. */
    public static final class ContextCase {
        private final String sentence;
        private final String wrong;
        private final String right;

        public ContextCase(String sentence, String wrong, String right) {
            this.sentence = sentence;
            this.wrong = wrong;
            this.right = right;
        }

        String corrected() {
            Matcher match = Pattern.compile("(?<![\\p{L}'])" + Pattern.quote(wrong) + "(?![\\p{L}'])",
                    Pattern.CASE_INSENSITIVE).matcher(sentence);
            return match.find() ? sentence.substring(0, match.start()) + right + sentence.substring(match.end()) : sentence;
        }
    }

    /** Loads the word list, the word pairs and the sentences, then measures the context check. */
    public static ContextAccuracyResult runContextDefault() throws DictionaryLoadException, IOException {
        WordDictionary dictionary = WordDictionary.load(WordDictionary.DEFAULT_FILE);
        SpellChecker checker = new SpellChecker(dictionary);
        checker.setBigramModel(BigramModel.load(dictionary));
        return evaluateContext(checker, loadContextCases(CONTEXT_FILE));
    }

    /** Reads "sentence | wrong | right" lines; blank lines and lines starting with # are skipped. */
    public static List<ContextCase> loadContextCases(Path file) throws IOException {
        List<ContextCase> cases = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] parts = trimmed.split("\\s*\\|\\s*");
            if (parts.length == 3) {
                cases.add(new ContextCase(parts[0], parts[1].toLowerCase(Locale.ROOT), parts[2].toLowerCase(Locale.ROOT)));
            }
        }
        return cases;
    }

    /** Counts the errors found in the wrong sentences and the words flagged in the corrected ones. */
    public static ContextAccuracyResult evaluateContext(SpellChecker checker, List<ContextCase> cases) {
        int found = 0;
        int falseAlarms = 0;
        for (ContextCase test : cases) {
            for (ContextError error : checker.checkContext(test.sentence)) {
                if (error.getToken().getWord().equalsIgnoreCase(test.wrong)
                        && error.getSuggestion().equalsIgnoreCase(test.right)) {
                    found++;
                    break;
                }
            }
            falseAlarms += checker.checkContext(test.corrected()).size();
        }
        return new ContextAccuracyResult(cases.size(), found, falseAlarms);
    }

    /** Levenshtein basic, Levenshtein smart, Damerau basic, Damerau smart (in this order). */
    public List<AccuracyResult> runAll() {
        List<AccuracyResult> results = new ArrayList<>();
        for (EditDistance algorithm : List.of(new LevenshteinDistance(), new DamerauLevenshteinDistance(),
                new KeyboardAwareDistance())) {
            SpellChecker checker = new SpellChecker(dictionary, algorithm);
            warmUp(checker);
            results.add(evaluate(checker, algorithm.name(), false));
            results.add(evaluate(checker, algorithm.name(), true));
        }
        return results;
    }

    private void warmUp(SpellChecker checker) {
        for (int i = 0; i < Math.min(WARM_UP_WORDS, pairs.size()); i++) {
            checker.suggest(pairs.get(i).getMisspelled());
        }
    }

    private AccuracyResult evaluate(SpellChecker checker, String algorithmName, boolean smart) {
        checker.setSmartRanking(smart); // also empties the cache, so every word is really searched
        int top1 = 0;
        int top3 = 0;
        int acted = 0;
        int right = 0;
        long nanos = 0;
        for (Pair pair : pairs) {
            long start = System.nanoTime();
            List<Suggestion> suggestions = checker.suggest(pair.getMisspelled());
            nanos += System.nanoTime() - start;

            int rank = rankOf(suggestions, pair.getCorrect());
            if (rank == 0) {
                top1++;
            }
            if (rank >= 0 && rank < 3) {
                top3++;
            }

            AutoCorrectResult auto = checker.autoCorrect(pair.getMisspelled());
            if (!auto.getChanges().isEmpty()) {
                acted++;
                if (auto.getCorrectedText().equalsIgnoreCase(pair.getCorrect())) {
                    right++;
                }
            }
        }
        double avgMillis = pairs.isEmpty() ? 0.0 : nanos / 1_000_000.0 / pairs.size();
        return new AccuracyResult(algorithmName + (smart ? " + smart" : " + basic"),
                pairs.size(), top1, top3, acted, right, avgMillis);
    }

    /** Position (0 = first) of the word in the suggestions, or -1 if it is not there. */
    private static int rankOf(List<Suggestion> suggestions, String word) {
        for (int i = 0; i < suggestions.size(); i++) {
            if (suggestions.get(i).getWord().equalsIgnoreCase(word)) {
                return i;
            }
        }
        return -1;
    }

    /** The results as a plain-text table (used by "run.bat --eval"). */
    public static String formatTable(List<AccuracyResult> results) {
        StringBuilder table = new StringBuilder();
        table.append(String.format(Locale.ROOT, "%-30s %8s %8s %18s %19s %10s%n",
                "Configuration", "Top-1", "Top-3", "Auto-corrected", "Auto-correct right", "ms / word"));
        for (AccuracyResult r : results) {
            table.append(String.format(Locale.ROOT, "%-30s %7.1f%% %7.1f%% %18d %18.1f%% %10.3f%n",
                    r.getName(), r.getTop1Percent(), r.getTop3Percent(),
                    r.getAutoActed(), r.getAutoRightPercent(), r.getAvgMillisPerWord()));
        }
        if (!results.isEmpty()) {
            table.append(String.format(Locale.ROOT, "(%d misspellings from %s)%n", results.get(0).getWords(), DEFAULT_FILE));
        }
        return table.toString();
    }
}
