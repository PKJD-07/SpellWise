package com.spellwise.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import com.spellwise.eval.AccuracyEvaluator;
import com.spellwise.eval.ContextAccuracyResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks the word-pair probabilities, the real-word errors (their / there ...) and the context re-ranking. */
class ContextTest {

    private static SpellChecker checker;

    @BeforeAll
    static void loadEverything() throws Exception {
        WordDictionary dictionary = WordDictionary.load(WordDictionary.DEFAULT_FILE);
        checker = new SpellChecker(dictionary);
        checker.setBigramModel(BigramModel.load(dictionary));
    }

    // ---------- real-word errors ----------

    @Test
    void parkedThereCarIsFlaggedAsTheirCar() {
        List<ContextError> errors = checker.checkContext("I parked there car outside");
        assertEquals(1, errors.size());
        assertEquals("there", errors.get(0).getToken().getWord());
        assertEquals("their", errors.get(0).getSuggestion());
        assertTrue(errors.get(0).getSuggestionProbability() > errors.get(0).getWrittenProbability());
    }

    @Test
    void wentThereYesterdayIsNotFlagged() {
        assertTrue(checker.checkContext("I went there yesterday").isEmpty());
    }

    @Test
    void betterThenThatIsFlaggedAsThan() {
        List<ContextError> errors = checker.checkContext("This is better then that");
        assertEquals(1, errors.size());
        assertEquals("then", errors.get(0).getToken().getWord());
        assertEquals("than", errors.get(0).getSuggestion());
        assertTrue(errors.get(0).explain().contains("more likely than"), errors.get(0).explain());
    }

    @Test
    void theErrorKeepsTheCapitalLetterAndThePositionOfTheWord() {
        String text = "Their is a spider on the wall.";
        ContextError error = checker.checkContext(text).get(0);
        assertEquals("There", error.getSuggestion());
        assertEquals("Their", text.substring(error.getToken().getStart(), error.getToken().getEnd()));
    }

    @Test
    void aSentenceEndStopsTheContext() {
        // "Then" starts a new sentence, so it is judged with its own neighbours, not with "wait"
        assertTrue(checker.checkContext("I will wait. Then we can go home").isEmpty());
    }

    @Test
    void contextOffMeansNoRealWordErrors() {
        checker.setContextEnabled(false);
        try {
            assertTrue(checker.checkContext("I parked there car outside").isEmpty());
        } finally {
            checker.setContextEnabled(true);
        }
    }

    @Test
    void confusionSetsKnowTheTenCommonSets() {
        ConfusionSets sets = ConfusionSets.defaults();
        assertTrue(sets.alternativesOf("there").containsAll(List.of("their", "they're")));
        assertTrue(sets.alternativesOf("Than").contains("then"));
        assertTrue(sets.alternativesOf("quiet").contains("quite"));
        assertTrue(sets.alternativesOf("table").isEmpty());
    }

    // ---------- the model and the re-ranking (tiny dictionary, so the numbers are predictable) ----------

    private static WordDictionary tinyDictionary(Path folder) throws Exception {
        Path words = folder.resolve("words.txt");
        Files.write(words, List.of("the 100", "cat 100", "cot 100", "cut 100"), StandardCharsets.UTF_8);
        return WordDictionary.load(words);
    }

    @Test
    void aSeenPairIsMoreLikelyThanAnUnseenOneAndNothingIsZero(@TempDir Path folder) throws Exception {
        BigramModel model = new BigramModel(Map.of("the cut", 20), tinyDictionary(folder));
        assertTrue(model.probability("the", "cut") > model.probability("the", "cat"));
        assertTrue(model.probability("the", "cat") > 0);
        assertTrue(model.probabilityNext("the", "cut") > model.probabilityNext("the", "cat"));
        assertTrue(model.probability(null, "the") > 0); // start of a sentence
    }

    @Test
    void contextMovesTheFittingSuggestionToTheTopAndExplainsIt(@TempDir Path folder) throws Exception {
        WordDictionary dictionary = tinyDictionary(folder);
        SpellChecker small = new SpellChecker(dictionary);
        assertEquals("cat", small.suggest("cxt").get(0).getWord()); // all tie, so alphabetical order

        small.setBigramModel(new BigramModel(Map.of("the cut", 20), dictionary));
        List<Suggestion> ranked = small.suggest("cxt", "the", null);
        assertEquals("cut", ranked.get(0).getWord());
        assertTrue(ranked.get(0).getContextBonus() > 0);
        assertTrue(ranked.get(0).explain().contains("context +"), ranked.get(0).explain());
        assertEquals(3, ranked.size());

        // without neighbours or with context off nothing changes
        assertEquals("cat", small.suggest("cxt").get(0).getWord());
        small.setContextEnabled(false);
        assertEquals("cat", small.suggest("cxt", "the", null).get(0).getWord());
    }

    @Test
    void explainShowsTheContextPartOnlyWhenThereIsOne() {
        Suggestion plain = new Suggestion("receive", 1, 100, -3.0, 5.0, 0.3, 0.4, 0.0);
        assertFalse(plain.explain().contains("context"));
        Suggestion withContext = new Suggestion("receive", 1, 100, -3.0, 5.0, 0.3, 0.4, 0.0, 1.5);
        assertTrue(withContext.explain().endsWith("context +1.5"), withContext.explain());
        assertEquals(plain.getScore() + 1.5, withContext.getScore(), 1e-9);
    }

    @Test
    void usualSuggestionsStayTheSameWithContextOn() {
        assertEquals("receive", checker.suggest("recieve").get(0).getWord());
        assertEquals("received", checker.check("I recieved a leter").get(0).getSuggestions().get(0).getWord());
    }

    // ---------- the accuracy numbers ----------

    @Test
    void contextAccuracyOnTheTestSentences() throws Exception {
        ContextAccuracyResult result = AccuracyEvaluator.runContextDefault();
        assertTrue(result.getSentences() >= 40, "sentences: " + result.getSentences());
        assertTrue(result.getFoundPercent() >= 50.0, result.summary());
        assertTrue(result.getFalseAlarms() <= 6, result.summary());
    }
}
