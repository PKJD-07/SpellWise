package com.spellwise.index;

import com.spellwise.dictionary.WordDictionary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the 100-word benchmark logic used by the Speed tab. */
public class IndexSpeedComparisonTest {

    @Test
    void runsAllThreeMethodsAcross100Queries(@TempDir Path tempDir) throws Exception {
        Path dictFile = tempDir.resolve("words.txt");
        Files.writeString(dictFile,
                "receive 500\nreceipt 300\nseparate 400\ndefinitely 250\nuntil 600\nlibrary 350\n",
                StandardCharsets.UTF_8);

        WordDictionary dict = WordDictionary.load(dictFile);
        IndexSpeedComparison comparison = new IndexSpeedComparison(dict);
        List<IndexSpeedComparison.MethodStats> stats = comparison.run100Words();

        assertEquals(3, stats.size());
        assertEquals("Brute force", stats.get(0).getMethod());
        assertEquals("BK-tree", stats.get(1).getMethod());
        assertEquals("Trie", stats.get(2).getMethod());
        for (IndexSpeedComparison.MethodStats s : stats) {
            assertEquals(100, s.getWordCount());
            assertTrue(s.getTotalDpCells() > 0);
        }
    }
}