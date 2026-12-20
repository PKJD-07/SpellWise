package com.spellwise.context;

import com.spellwise.dictionary.WordDictionary;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Knows how often two words stand next to each other (from data/bigrams.txt) and turns that
 * into probabilities with add-one (Laplace) smoothing, so a pair that was never seen still gets
 * a small, non-zero chance:
 *
 *   P(word | prev) = (count(prev word) + 1) / (count(prev) + V)
 *
 * count(prev) comes from the dictionary's word frequencies, scaled down to the size of the book
 * corpus (the dictionary counts are much bigger than the book counts); V is the number of dictionary words.
 */
public final class BigramModel {

    /** Where the pair counts live, relative to the project folder. */
    public static final Path DEFAULT_FILE = Paths.get("data", "bigrams.txt");

    private final Map<String, Integer> pairCounts;
    private final WordDictionary dictionary;
    private final double scale;      // book-corpus words per dictionary count
    private final double startCount; // how many sentence starts the corpus had
    private final double vocabulary; // V in the formula

    /** Builds a model from "word1 word2" -> count (used by tests; load() reads the real file). */
    public BigramModel(Map<String, Integer> pairCounts, WordDictionary dictionary) {
        this.pairCounts = new HashMap<>(Objects.requireNonNull(pairCounts, "pairCounts"));
        this.dictionary = Objects.requireNonNull(dictionary, "dictionary");
        double corpusTotal = 0;
        double starts = 0;
        for (Map.Entry<String, Integer> pair : this.pairCounts.entrySet()) {
            corpusTotal += pair.getValue();
            if (pair.getKey().startsWith(BigramBuilder.SENTENCE_START + " ")) {
                starts += pair.getValue();
            }
        }
        double dictionaryTotal = 0;
        for (String word : dictionary.allWords()) {
            dictionaryTotal += dictionary.frequency(word);
        }
        this.scale = dictionaryTotal == 0 ? 0 : corpusTotal / dictionaryTotal;
        this.startCount = starts;
        this.vocabulary = Math.max(1, dictionary.size());
    }

    /** Loads data/bigrams.txt ("word1 word2 count" per line). */
    public static BigramModel load(WordDictionary dictionary) throws IOException {
        return load(DEFAULT_FILE, dictionary);
    }

    public static BigramModel load(Path file, WordDictionary dictionary) throws IOException {
        Map<String, Integer> counts = new HashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split(" ");
                if (parts.length != 3) {
                    continue; // skip blank or damaged lines
                }
                try {
                    counts.put(parts[0] + " " + parts[1], Integer.parseInt(parts[2]));
                } catch (NumberFormatException e) {
                    // damaged line: skip it
                }
            }
        }
        return new BigramModel(counts, dictionary);
    }

    /** How likely "word" is right after "prev" (null or empty prev means the start of a sentence). */
    public double probability(String prev, String word) {
        String first = normalise(prev);
        String second = normalise(word);
        return (count(first, second) + 1.0) / (unigram(first) + vocabulary);
    }

    /** How likely "next" is right after "word". */
    public double probabilityNext(String word, String next) {
        String first = normalise(word);
        return (count(first, normalise(next)) + 1.0) / (unigram(first) + vocabulary);
    }

    /** How many times the pair was seen in the books (0 if it was rare or never). */
    public int count(String first, String second) {
        return pairCounts.getOrDefault(first + " " + second, 0);
    }

    public int size() {
        return pairCounts.size();
    }

    private double unigram(String word) {
        if (word.equals(BigramBuilder.SENTENCE_START)) {
            return startCount;
        }
        return dictionary.frequency(word) * scale;
    }

    private static String normalise(String word) {
        if (word == null || word.isEmpty()) {
            return BigramBuilder.SENTENCE_START;
        }
        return word.replace('’', '\'').toLowerCase(Locale.ROOT);
    }
}
