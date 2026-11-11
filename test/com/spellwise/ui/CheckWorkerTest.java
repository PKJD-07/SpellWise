package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.engine.SpellChecker;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Checks the background checker: counting words, finding misspellings, empty text and cancelling. */
class CheckWorkerTest {

    private static SpellChecker checker;

    @BeforeAll
    static void loadDictionary() throws DictionaryLoadException {
        checker = new SpellChecker(WordDictionary.load());
    }

    private static CheckWorker.Result run(String text) throws Exception {
        CheckWorker worker = new CheckWorker(checker, text, percent -> { }, result -> { }, error -> { });
        worker.execute();
        return worker.get();
    }

    @Test
    void countsWordsAndFindsTheMisspelledOnes() throws Exception {
        CheckWorker.Result result = run("I recieved a leter");
        assertEquals(4, result.getWordCount());
        assertEquals(2, result.getMisspellings().size());
        assertEquals("recieved", result.getMisspellings().get(0).getToken().getWord());
        assertFalse(result.isCancelled());
    }

    @Test
    void aCorrectTextHasNoMisspellings() throws Exception {
        CheckWorker.Result result = run("This sentence is fine.");
        assertEquals(4, result.getWordCount());
        assertTrue(result.getMisspellings().isEmpty());
    }

    @Test
    void textWithoutWordsHasZeroWords() throws Exception {
        CheckWorker.Result result = run("123 456 ... !!!");
        assertEquals(0, result.getWordCount());
        assertTrue(result.getMisspellings().isEmpty());
    }

    @Test
    void aCancelledCheckStopsAtOnceAndSaysSo() throws Exception {
        CheckWorker worker = new CheckWorker(checker, "I recieved a leter", percent -> { }, result -> { }, error -> { });
        worker.requestCancel();
        worker.execute();
        CheckWorker.Result result = worker.get();
        assertTrue(result.isCancelled());
        assertEquals(0, result.getWordCount());
    }
}
