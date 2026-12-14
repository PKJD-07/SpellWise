package com.spellwise.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The word list: every known English word (lowercase) with how often it is used.
 * Loaded once from a text file with one "word frequency" pair per line.
 */
public class WordDictionary {

    /** Where the word list lives, relative to the project folder. */
    public static final Path DEFAULT_FILE = Paths.get("data", "en_words.txt");

    /** Where the user's own words are saved (one word per line). */
    public static final Path DEFAULT_USER_FILE = Paths.get("data", "user_words.txt");

    /** Words the user adds get this frequency (a modest value so they still rank sensibly). */
    private static final long USER_WORD_FREQUENCY = 1000L;

    private final Map<String, Long> frequencies;
    private final long maxFrequency;
    private final Path userFile; // null = user words are not saved
    private final Set<String> userWords = new TreeSet<>();
    private final List<DictionaryListener> listeners = new CopyOnWriteArrayList<>();

    private WordDictionary(Map<String, Long> frequencies, long maxFrequency, Path userFile) {
        this.frequencies = frequencies;
        this.maxFrequency = maxFrequency;
        this.userFile = userFile;
    }

    /** Loads data/en_words.txt plus the user's own words from data/user_words.txt (if it exists). */
    public static WordDictionary load() throws DictionaryLoadException {
        return load(DEFAULT_FILE, DEFAULT_USER_FILE);
    }

    /** Loads only the given word list; user words are not read or saved. */
    public static WordDictionary load(Path file) throws DictionaryLoadException {
        return load(file, null);
    }

    /** Loads the word list, then the user's words from userFile (a missing file just means no user words yet). */
    public static WordDictionary load(Path file, Path userFile) throws DictionaryLoadException {
        WordDictionary dictionary = readWordList(file, userFile);
        dictionary.loadUserWords();
        return dictionary;
    }

    /**
     * Reads the file line by line. Blank lines and lines starting with # are skipped.
     * Any other line must be exactly "word frequency" with a whole-number frequency.
     */
    private static WordDictionary readWordList(Path file, Path userFile) throws DictionaryLoadException {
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
        return new WordDictionary(map, max, userFile);
    }

    /** Reads the user's words; lines that are not a valid word are ignored so a bad edit cannot stop the app. */
    private void loadUserWords() throws DictionaryLoadException {
        if (userFile == null || !Files.isRegularFile(userFile)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(userFile, StandardCharsets.UTF_8)) {
                String word = line.trim().toLowerCase(Locale.ROOT);
                // only words that were not already in the built-in list count as user words
                if (isValidWord(word) && frequencies.putIfAbsent(word, USER_WORD_FREQUENCY) == null) {
                    userWords.add(word);
                }
            }
        } catch (IOException e) {
            throw new DictionaryLoadException("Cannot read " + userFile + ": " + e.getMessage(), 0, e);
        }
    }

    // ---------- the user's own words ----------

    /**
     * Adds a word to the dictionary and saves it. Returns false if the word is already known.
     * Throws InvalidWordException unless the word is made only of letters.
     */
    public boolean addUserWord(String word) {
        String clean = word == null ? "" : word.trim().toLowerCase(Locale.ROOT).replace('’', '\'');
        if (!isValidWord(clean)) {
            throw new InvalidWordException("Only letters are allowed in a dictionary word: \"" + word + "\"");
        }
        if (frequencies.containsKey(clean)) {
            return false;
        }
        frequencies.put(clean, USER_WORD_FREQUENCY);
        userWords.add(clean);
        if (!saveUserWords()) {
            frequencies.remove(clean); // keep memory and file in step
            userWords.remove(clean);
            throw new UncheckedIOException(new IOException("Could not save " + userFile));
        }
        for (DictionaryListener listener : listeners) {
            listener.wordAdded(clean);
        }
        return true;
    }

    /** Removes a word the user added earlier. Returns false for any other word (the built-in list stays as it is). */
    public boolean removeUserWord(String word) {
        String clean = word == null ? "" : word.trim().toLowerCase(Locale.ROOT);
        if (!userWords.remove(clean)) {
            return false;
        }
        Long oldFrequency = frequencies.remove(clean);
        if (!saveUserWords()) {
            userWords.add(clean);
            frequencies.put(clean, oldFrequency);
            throw new UncheckedIOException(new IOException("Could not save " + userFile));
        }
        for (DictionaryListener listener : listeners) {
            listener.wordRemoved(clean);
        }
        return true;
    }

    /** The words the user added (read-only, alphabetical). */
    public Set<String> userWords() {
        return Collections.unmodifiableSet(userWords);
    }

    /** Registers an Observer that is told whenever a user word is added or removed. */
    public void addListener(DictionaryListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Letters only, at least one; an apostrophe is allowed inside a word (o'clock) but not at its ends. */
    private static boolean isValidWord(String word) {
        if (word.isEmpty()) {
            return false;
        }
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            boolean innerApostrophe = ch == '\'' && i > 0 && i < word.length() - 1;
            if (!Character.isLetter(ch) && !innerApostrophe) {
                return false;
            }
        }
        return true;
    }

    /** Writes the user words, one per line. Returns false if the file could not be written. */
    private boolean saveUserWords() {
        if (userFile == null) {
            return true;
        }
        try {
            Path folder = userFile.toAbsolutePath().getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.write(userFile, userWords, StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            return false;
        }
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
