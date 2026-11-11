package com.spellwise.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The word list: every known English word (lowercase) with how often it is used.
 * Loaded once from a text file with one "word frequency" pair per line.
 */
public class WordDictionary {

    /** Where the word list lives, relative to the project folder. */
    public static final Path DEFAULT_FILE = Paths.get("data", "en_words.txt");

    private final Map<String, Long> frequencies;
    private final long maxFrequency;

    private WordDictionary(Map<String, Long> frequencies, long maxFrequency) {
        this.frequencies = frequencies;
        this.maxFrequency = maxFrequency;
    }

    /** Loads data/en_words.txt. */
    public static WordDictionary load() throws DictionaryLoadException {
        return load(DEFAULT_FILE);
    }

    /**
     * Reads the file line by line. Blank lines and lines starting with # are skipped.
     * Any other line must be exactly "word frequency" with a whole-number frequency.
     */
    public static WordDictionary load(Path file) throws DictionaryLoadException {
        if (!Files.isRegularFile(file)) {
            throw new DictionaryLoadException("Word list not found: " + file, 0);
        }
        Map<String, Long> map = new HashMap<>();
        long max = 0;
        int lineNumber = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && !line.isEmpty() && line.charAt(0) == 0xFEFF) {
                    line = line.substring(1); // ignore a UTF-8 byte-order mark
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\s+");
                if (parts.length != 2) {
                    throw new DictionaryLoadException("Expected \"word frequency\" but found: " + trimmed, lineNumber);
                }
                long frequency;
                try {
                    frequency = Long.parseLong(parts[1]);
                } catch (NumberFormatException e) {
                    throw new DictionaryLoadException("Frequency is not a whole number: " + parts[1], lineNumber, e);
                }
                if (frequency < 0) {
                    throw new DictionaryLoadException("Frequency must not be negative: " + parts[1], lineNumber);
                }
                map.merge(parts[0].toLowerCase(Locale.ROOT), frequency, Math::max);
                max = Math.max(max, frequency);
            }
        } catch (IOException e) {
            throw new DictionaryLoadException("Cannot read " + file + ": " + e.getMessage(), lineNumber, e);
        }
        return new WordDictionary(map, max);
    }

    /** True if the word (any capitalisation) is in the list. */
    public boolean contains(String word) {
        return word != null && frequencies.containsKey(word.toLowerCase(Locale.ROOT));
    }

    /** How often the word is used, or 0 if it is not in the list. */
    public long frequency(String word) {
        return word == null ? 0L : frequencies.getOrDefault(word.toLowerCase(Locale.ROOT), 0L);
    }

    public int size() {
        return frequencies.size();
    }

    /** Every word in the list (read-only). */
    public Set<String> allWords() {
        return Collections.unmodifiableSet(frequencies.keySet());
    }

    /** The highest frequency in the list (used to scale scores). */
    public long maxFrequency() {
        return maxFrequency;
    }
}
