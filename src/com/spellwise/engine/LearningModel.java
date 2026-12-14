package com.spellwise.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Remembers which suggestion the user picked for which misspelling, and how many times.
 * It is saved in data/learning.txt, one "misspelled chosen count" line per pair, and loaded on startup.
 * The SpellChecker gives a suggestion a bonus when the user chose it before for the same misspelling.
 */
public class LearningModel {

    /** Where the choices are saved, relative to the project folder. */
    public static final Path DEFAULT_FILE = Paths.get("data", "learning.txt");

    /** "misspelled chosen" (lowercase, one space) -> how many times the user chose it. */
    private final Map<String, Integer> counts = new TreeMap<>();
    private final Path file; // null = keep everything in memory only

    /** A model that is not saved anywhere (used by tests and by the simple SpellChecker constructors). */
    public LearningModel() {
        this.file = null;
    }

    private LearningModel(Path file) {
        this.file = file;
    }

    /** Loads data/learning.txt (an empty model if the file does not exist yet). */
    public static LearningModel load() {
        return load(DEFAULT_FILE);
    }

    /** Loads the given file; lines that are not "word word number" are ignored. */
    public static LearningModel load(Path file) {
        LearningModel model = new LearningModel(file);
        if (!Files.isRegularFile(file)) {
            return model;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length != 3) {
                    continue;
                }
                try {
                    int count = Integer.parseInt(parts[2]);
                    if (count > 0) {
                        model.counts.merge(key(parts[0], parts[1]), count, Integer::sum);
                    }
                } catch (NumberFormatException e) {
                    // skip a damaged line instead of refusing to start
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
        return model;
    }

    /** The user chose "chosen" for "misspelled": count it and save. */
    public void record(String misspelled, String chosen) {
        if (misspelled == null || chosen == null || misspelled.isBlank() || chosen.isBlank()) {
            return;
        }
        counts.merge(key(misspelled, chosen), 1, Integer::sum);
        save();
    }

    /** How many times the user chose "chosen" for "misspelled" (0 if never). */
    public int count(String misspelled, String chosen) {
        return counts.getOrDefault(key(misspelled, chosen), 0);
    }

    private static String key(String misspelled, String chosen) {
        return misspelled.trim().toLowerCase(Locale.ROOT) + " " + chosen.trim().toLowerCase(Locale.ROOT);
    }

    private void save() {
        if (file == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            lines.add(entry.getKey() + " " + entry.getValue());
        }
        try {
            Path folder = file.toAbsolutePath().getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save " + file, e);
        }
    }
}
