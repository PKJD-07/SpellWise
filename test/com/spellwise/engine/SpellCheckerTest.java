package com.spellwise.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Checks the spell checker end to end against the real word list. */
class SpellCheckerTest {

    private static SpellChecker checker;

    @BeforeAll
    static void loadDictionary() throws DictionaryLoadException {
        checker = new SpellChecker(WordDictionary.load());
    }

    private static String top(String word) {
        return checker.suggest(word).get(0).getWord();
    }

    @Test
    void topSuggestionsForCommonMisspellings() {
        assertEquals("receive", top("recieve"));
        assertEquals("definitely", top("definately"));
        assertEquals("separate", top("seperate"));
    }

    @Test
    void keepsTheUsersCapitalisation() {
        assertEquals("The", top("Teh"));
        assertEquals("THE", top("TEH"));
        assertEquals("the", top("teh"));
    }

    @Test
    void sentenceHasThreeMisspellings() {
        List<Misspelling> found = checker.check("I recieved a leter from my freind");
        List<String> words = found.stream().map(m -> m.getToken().getWord()).collect(Collectors.toList());
        assertEquals(List.of("recieved", "leter", "freind"), words);
        assertEquals("received", found.get(0).getSuggestions().get(0).getWord());
    }

    @Test
    void tokenPositionsPointIntoTheText() {
        String text = "I recieved a leter";
        Misspelling first = checker.check(text).get(0);
        assertEquals("recieved", text.substring(first.getToken().getStart(), first.getToken().getEnd()));
    }

    @Test
    void possessivesAndAcronymsAreCorrect() {
        assertTrue(checker.isCorrect("John's"));
        assertTrue(checker.isCorrect("NASA"));
        assertTrue(checker.isCorrect("don't"));
        assertTrue(checker.check("John's report for NASA").isEmpty());
    }

    @Test
    void realMisspellingsAreNotCorrect() {
        assertFalse(checker.isCorrect("recieve"));
        assertFalse(checker.isCorrect("Zzxqv"));
    }

    @Test
    void suggestionsAreAtMostFiveAndSortedBestFirst() {
        List<Suggestion> suggestions = checker.suggest("recieve");
        assertTrue(suggestions.size() <= 5);
        for (int i = 1; i < suggestions.size(); i++) {
            assertTrue(suggestions.get(i - 1).getScore() >= suggestions.get(i).getScore());
            assertTrue(suggestions.get(i).getDistance() <= 2);
        }
    }

    @Test
    void repeatedCallsGiveTheSameAnswer() {
        assertEquals(checker.suggest("seperate"), checker.suggest("seperate"));
    }
}
