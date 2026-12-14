package com.spellwise.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.index.TrieSearcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that the checker learns from the user's choices and from words added to the dictionary (temporary folder). */
class LearningTest {

    @TempDir
    Path folder;

    private WordDictionary loadDictionary() throws DictionaryLoadException {
        return WordDictionary.load(WordDictionary.DEFAULT_FILE, folder.resolve("user_words.txt"));
    }

    /** A checker whose learning is saved in the temporary folder. */
    private SpellChecker newChecker(WordDictionary dictionary) {
        DamerauLevenshteinDistance algorithm = new DamerauLevenshteinDistance();
        return new SpellChecker(dictionary, algorithm, new TrieSearcher(dictionary, algorithm),
                LearningModel.load(folder.resolve("learning.txt")));
    }

    @Test
    void acceptedCorrectionBecomesTheTopSuggestion() throws Exception {
        SpellChecker checker = newChecker(loadDictionary());
        assertNotEquals("thaw", checker.suggest("thw").get(0).getWord(), "thaw is not the top suggestion before learning");

        checker.acceptCorrection("thw", "thaw");

        List<Suggestion> after = checker.suggest("thw");
        assertEquals("thaw", after.get(0).getWord());
        assertEquals(6.0, after.get(0).getLearnedBonus(), 1e-9);
    }

    @Test
    void learningIsSavedAndLoadedAgain() throws Exception {
        SpellChecker first = newChecker(loadDictionary());
        first.acceptCorrection("thw", "thaw");
        first.acceptCorrection("thw", "thaw");

        List<String> lines = Files.readAllLines(folder.resolve("learning.txt"), StandardCharsets.UTF_8);
        assertEquals(List.of("thw thaw 2"), lines);

        SpellChecker second = newChecker(loadDictionary());
        assertEquals("thaw", second.suggest("thw").get(0).getWord());
    }

    @Test
    void learningOnlyAppliesToTheSameMisspelling() throws Exception {
        SpellChecker checker = newChecker(loadDictionary());
        String before = checker.suggest("thx").get(0).getWord();
        checker.acceptCorrection("thw", "thaw");
        assertEquals(before, checker.suggest("thx").get(0).getWord());
    }

    @Test
    void ignoredWordCountsAsCorrectOnlyInThisSession() throws Exception {
        SpellChecker checker = newChecker(loadDictionary());
        assertTrue(!checker.isCorrect("zorblax"));
        checker.ignoreWord("Zorblax");
        assertTrue(checker.isCorrect("zorblax"));
        assertTrue(!newChecker(loadDictionary()).isCorrect("zorblax"), "a new session forgets ignored words");
    }

    @Test
    void addedWordIsSuggestedAndRemovedWordIsNot() throws Exception {
        WordDictionary dictionary = loadDictionary();
        SpellChecker checker = newChecker(dictionary);
        assertTrue(checker.suggest("zorblaks").stream().noneMatch(s -> s.getWord().equals("zorblax")));

        dictionary.addUserWord("zorblax"); // the Trie and the cache are updated through the listener
        assertEquals("zorblax", checker.suggest("zorblaks").get(0).getWord());
        assertTrue(checker.isCorrect("zorblax"));

        dictionary.removeUserWord("zorblax");
        assertTrue(checker.suggest("zorblaks").stream().noneMatch(s -> s.getWord().equals("zorblax")));
    }
}
