package com.spellwise.dictionary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that the real word list loads, and that bad or missing files are reported clearly. */
class WordDictionaryTest {

    @Test
    void loadsMoreThan100000Words() throws DictionaryLoadException {
        WordDictionary dictionary = WordDictionary.load();
        assertTrue(dictionary.size() > 100_000, "size was " + dictionary.size());
    }

    @Test
    void knowsWordsAndFrequencies() throws DictionaryLoadException {
        WordDictionary dictionary = WordDictionary.load();
        assertTrue(dictionary.contains("the"));
        assertTrue(dictionary.contains("The"), "lookup ignores capitals");
        assertFalse(dictionary.contains("recieve"));
        assertTrue(dictionary.frequency("the") > 0);
        assertEquals(0, dictionary.frequency("recieve"));
        assertTrue(dictionary.maxFrequency() >= dictionary.frequency("the"));
        assertTrue(dictionary.allWords().contains("receive"));
    }

    @Test
    void missingFileThrows() {
        assertThrows(DictionaryLoadException.class, () -> WordDictionary.load(Paths.get("data", "does_not_exist.txt")));
    }

    @Test
    void skipsCommentsAndBlankLines(@TempDir Path dir) throws IOException, DictionaryLoadException {
        Path file = write(dir, "# comment\n\ncat 10\n   \n# another\ndog 20\n");
        WordDictionary dictionary = WordDictionary.load(file);
        assertEquals(2, dictionary.size());
        assertEquals(20, dictionary.maxFrequency());
    }

    @Test
    void badLineReportsItsLineNumber(@TempDir Path dir) throws IOException {
        Path file = write(dir, "# comment\n\ncat 10\nthis line has too many parts\n");
        DictionaryLoadException e = assertThrows(DictionaryLoadException.class, () -> WordDictionary.load(file));
        assertEquals(4, e.getLineNumber());
    }

    @Test
    void nonNumericFrequencyReportsItsLineNumber(@TempDir Path dir) throws IOException {
        Path file = write(dir, "cat 10\ndog many\n");
        DictionaryLoadException e = assertThrows(DictionaryLoadException.class, () -> WordDictionary.load(file));
        assertEquals(2, e.getLineNumber());
    }

    private static Path write(Path dir, String content) throws IOException {
        return Files.write(dir.resolve("words.txt"), content.getBytes(StandardCharsets.UTF_8));
    }
}
