package com.spellwise.dictionary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks adding and removing the user's own words, using a temporary folder instead of the real data/ folder. */
class UserWordsTest {

    @TempDir
    Path folder;

    private WordDictionary load() throws DictionaryLoadException {
        return WordDictionary.load(WordDictionary.DEFAULT_FILE, folder.resolve("user_words.txt"));
    }

    @Test
    void userWordsSurviveAReload() throws Exception {
        WordDictionary first = load();
        assertFalse(first.contains("zorblax"));
        assertTrue(first.addUserWord("Zorblax")); // saved in lowercase
        assertTrue(first.contains("zorblax"));

        List<String> lines = Files.readAllLines(folder.resolve("user_words.txt"), StandardCharsets.UTF_8);
        assertEquals(List.of("zorblax"), lines);

        WordDictionary second = load();
        assertTrue(second.contains("zorblax"));
        assertTrue(second.userWords().contains("zorblax"));
    }

    @Test
    void removedWordsStayRemovedAfterAReload() throws Exception {
        WordDictionary first = load();
        first.addUserWord("zorblax");
        assertTrue(first.removeUserWord("zorblax"));
        assertFalse(first.contains("zorblax"));

        assertFalse(load().contains("zorblax"));
    }

    @Test
    void wordsWithDigitsOrSymbolsAreRejected() throws Exception {
        WordDictionary dictionary = load();
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord("abc123"));
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord("hello!"));
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord("  "));
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord(null));
        assertFalse(dictionary.contains("abc123"));
        assertFalse(Files.exists(folder.resolve("user_words.txt")), "nothing is saved for a rejected word");
    }

    @Test
    void builtInWordsAreNotAddedTwiceOrRemoved() throws Exception {
        WordDictionary dictionary = load();
        assertFalse(dictionary.addUserWord("the"));
        assertFalse(dictionary.removeUserWord("the"));
        assertTrue(dictionary.contains("the"));
    }

    @Test
    void listenersAreToldAboutAddsAndRemoves() throws Exception {
        WordDictionary dictionary = load();
        List<String> events = new ArrayList<>();
        dictionary.addListener(new DictionaryListener() {
            @Override
            public void wordAdded(String word) {
                events.add("added " + word);
            }

            @Override
            public void wordRemoved(String word) {
                events.add("removed " + word);
            }
        });
        dictionary.addUserWord("zorblax");
        dictionary.removeUserWord("zorblax");
        assertEquals(List.of("added zorblax", "removed zorblax"), events);
    }

    @Test
    void apostropheInsideAWordIsAllowedButNotAtTheEnds() throws Exception {
        WordDictionary dictionary = load();
        assertTrue(dictionary.addUserWord("zorb'lax"));
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord("'zorblax"));
        assertThrows(InvalidWordException.class, () -> dictionary.addUserWord("zorblax'"));
    }

    @Test
    void aBuiltInWordInTheUserFileIsNotTreatedAsAUserWord() throws Exception {
        Files.write(folder.resolve("user_words.txt"), List.of("the"), StandardCharsets.UTF_8);
        WordDictionary dictionary = load();
        assertFalse(dictionary.removeUserWord("the"));
        assertTrue(dictionary.contains("the"));
    }

    @Test
    void badLinesInTheUserFileAreIgnored() throws IOException, DictionaryLoadException {
        Files.write(folder.resolve("user_words.txt"), List.of("zorblax", "abc123", "", "quux"), StandardCharsets.UTF_8);
        WordDictionary dictionary = load();
        assertTrue(dictionary.contains("zorblax"));
        assertTrue(dictionary.contains("quux"));
        assertFalse(dictionary.contains("abc123"));
    }
}
