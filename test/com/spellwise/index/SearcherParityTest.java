package com.spellwise.index;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import com.spellwise.distance.LevenshteinDistance;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Verifies that BruteForceSearcher and TrieSearcher return the exact same words
 * and edit distances for every misspelling in data/common_misspellings.txt.
 */
public class SearcherParityTest {

    private static List<String> loadMisspellings() throws Exception {
        Path file = Paths.get("data", "common_misspellings.txt");
        List<String> misspellings = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            if (parts.length >= 1) {
                misspellings.add(parts[0]);
            }
        }
        assertFalse(misspellings.isEmpty(), "Expected misspellings in data/common_misspellings.txt");
        return misspellings;
    }

    @Test
    void bruteForceAndTrieMatchForAllCommonMisspellingsDamerau() throws Exception {
        WordDictionary dict = WordDictionary.load();
        List<String> misspellings = loadMisspellings();
        EditDistance damerau = new DamerauLevenshteinDistance();

        CandidateSearcher brute = new BruteForceSearcher(dict, damerau);
        CandidateSearcher trie = new TrieSearcher(dict, damerau);

        for (String misspelled : misspellings) {
            assertEquals(
                    brute.search(misspelled, 2),
                    trie.search(misspelled, 2),
                    "Damerau mismatch for word: " + misspelled);
        }
    }

    @Test
    void bruteForceAndTrieMatchForAllCommonMisspellingsLevenshtein() throws Exception {
        WordDictionary dict = WordDictionary.load();
        List<String> misspellings = loadMisspellings();
        EditDistance lev = new LevenshteinDistance();

        CandidateSearcher brute = new BruteForceSearcher(dict, lev);
        CandidateSearcher trie = new TrieSearcher(dict, lev);

        for (String misspelled : misspellings) {
            assertEquals(
                    brute.search(misspelled, 2),
                    trie.search(misspelled, 2),
                    "Levenshtein mismatch for word: " + misspelled);
        }
    }
}