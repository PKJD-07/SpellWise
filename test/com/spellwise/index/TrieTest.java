package com.spellwise.index;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for Trie fuzzy search, pruning behavior, and Damerau transposition support. */
public class TrieTest {

    @Test
    void kittenToSittingHasDistanceThree() {
        Trie trie = new Trie();
        trie.insert("sitting");
        trie.insert("kitchen");

        Trie.SearchResult res = trie.searchFuzzy("kitten", 3);
        Candidate sitting = res.getCandidates().stream()
                .filter(c -> "sitting".equals(c.getWord()))
                .findFirst()
                .orElse(null);

        assertTrue(sitting != null, "Expected 'sitting' within distance 3");
        assertEquals(3, sitting.getDistance());
    }

    @Test
    void exactMatchHasDistanceZero() {
        Trie trie = new Trie();
        trie.insert("receive");
        trie.insert("receipt");

        Trie.SearchResult res = trie.searchFuzzy("receive", 2);
        assertEquals("receive", res.getCandidates().get(0).getWord());
        assertEquals(0, res.getCandidates().get(0).getDistance());
    }

    @Test
    void noMatchReturnsEmptyList() {
        Trie trie = new Trie();
        trie.insert("library");
        trie.insert("science");

        Trie.SearchResult res = trie.searchFuzzy("zzzzzz", 2);
        assertTrue(res.getCandidates().isEmpty());
    }

    @Test
    void emptyWordFindsOnlyShortWordsWithinDistance() {
        Trie trie = new Trie();
        trie.insert("a");
        trie.insert("to");
        trie.insert("library");

        Trie.SearchResult res = trie.searchFuzzy("", 1);
        assertEquals(1, res.getCandidates().size());
        assertEquals("a", res.getCandidates().get(0).getWord());
        assertEquals(1, res.getCandidates().get(0).getDistance());
    }

    @Test
    void pruningSkipsUnrelatedSubtrees() {
        Trie trie = new Trie();
        trie.insert("library");
        trie.insert("xylo");
        trie.insert("xylophone");
        trie.insert("xylophonist");
        trie.insert("zebra");
        trie.insert("zebrafish");

        Trie.SearchResult res = trie.searchFuzzy("libary", 1);
        assertEquals(1, res.getCandidates().size());
        assertEquals("library", res.getCandidates().get(0).getWord());
        assertTrue(res.getSubtreesPruned() > 0, "Expected unrelated prefixes to be pruned");
        assertTrue(res.getNodesVisited() < trie.getNodeCount(), "Expected fewer nodes visited than total nodes");
    }

    @Test
    void damerauTranspositionScoresAdjacentSwapAsOne() {
        Trie trie = new Trie();
        trie.insert("the");

        Trie.SearchResult lev = trie.searchFuzzy("teh", 2, false);
        Trie.SearchResult dam = trie.searchFuzzy("teh", 2, true);

        assertEquals(2, lev.getCandidates().get(0).getDistance());
        assertEquals(1, dam.getCandidates().get(0).getDistance());
    }
}