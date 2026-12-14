package com.spellwise.eval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.WordDictionary;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks the accuracy evaluation on the real misspelling list, and the file reading on a small temporary file. */
class AccuracyEvaluatorTest {

    @Test
    void damerauWithSmartRankingFindsTheRightWordFirstAtLeast80Percent() throws Exception {
        List<AccuracyResult> results = AccuracyEvaluator.runDefault();
        assertEquals(6, results.size());

        AccuracyResult damerauSmart = results.get(3);
        assertEquals("Damerau-Levenshtein + smart", damerauSmart.getName());
        assertTrue(damerauSmart.getTop1Percent() >= 80.0, "top-1 was " + damerauSmart.getTop1Percent() + "%");
        assertTrue(damerauSmart.getTop3Percent() >= damerauSmart.getTop1Percent());
    }

    @Test
    void tinyDictionaryGivesPredictableNumbers(@TempDir Path folder) throws Exception {
        Path words = folder.resolve("words.txt");
        Files.write(words, List.of("the 1000", "receive 100", "believe 100", "recipe 50"), StandardCharsets.UTF_8);
        List<AccuracyEvaluator.Pair> pairs = List.of(
                new AccuracyEvaluator.Pair("teh", "the"),
                new AccuracyEvaluator.Pair("recieve", "receive"),
                new AccuracyEvaluator.Pair("beleive", "believe"));

        List<AccuracyResult> results = new AccuracyEvaluator(WordDictionary.load(words), pairs).runAll();

        assertEquals(6, results.size());
        for (AccuracyResult r : results) {
            assertEquals(3, r.getWords());
            assertTrue(r.getTop3Percent() >= r.getTop1Percent());
        }
        // Damerau counts a swapped pair of letters as one edit, so all three words are found first
        assertEquals(100.0, results.get(2).getTop1Percent(), 0.001);
        assertEquals(100.0, results.get(3).getTop1Percent(), 0.001);
    }

    @Test
    void noPairsGivesZeroPercentWithoutCrashing(@TempDir Path folder) throws Exception {
        Path words = folder.resolve("words.txt");
        Files.write(words, List.of("the 1000"), StandardCharsets.UTF_8);

        List<AccuracyResult> results = new AccuracyEvaluator(WordDictionary.load(words), List.of()).runAll();

        assertEquals(6, results.size());
        assertEquals(0.0, results.get(0).getTop1Percent(), 0.001);
        assertEquals(0.0, results.get(0).getAutoRightPercent(), 0.001);
    }

    @Test
    void readsPairsAndSkipsCommentsAndBlankLines(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("pairs.txt");
        Files.write(file, List.of("# comment", "", "Recieve receive", "teh the"), StandardCharsets.UTF_8);

        List<AccuracyEvaluator.Pair> pairs = AccuracyEvaluator.loadPairs(file);

        assertEquals(2, pairs.size());
        assertEquals("recieve", pairs.get(0).getMisspelled());
        assertEquals("receive", pairs.get(0).getCorrect());
    }
}
