package com.spellwise.index;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for BKTree insertion, distance search, and triangle-inequality pruning. */
public class BKTreeTest {

    @Test
    void kittenToSittingHasDistanceThree() {
        BKTree tree = new BKTree();
        tree.insert("kitten");
        tree.insert("sitting");
        tree.insert("kitchen");

        BKTree.SearchResult res = tree.search("kitten", 3);
        Candidate sitting = res.getCandidates().stream()
                .filter(c -> "sitting".equals(c.getWord()))
                .findFirst()
                .orElse(null);

        assertTrue(sitting != null);
        assertEquals(3, sitting.getDistance());
    }

    @Test
    void exactMatchReturnsDistanceZero() {
        BKTree tree = new BKTree();
        tree.insert("algorithm");
        tree.insert("logarithm");

        BKTree.SearchResult res = tree.search("algorithm", 2);
        assertEquals("algorithm", res.getCandidates().get(0).getWord());
        assertEquals(0, res.getCandidates().get(0).getDistance());
    }

    @Test
    void noMatchWithinDistanceReturnsEmpty() {
        BKTree tree = new BKTree();
        tree.insert("apple");
        tree.insert("orange");

        BKTree.SearchResult res = tree.search("zzzzzz", 2);
        assertTrue(res.getCandidates().isEmpty());
    }

    @Test
    void emptyWordFindsShortWordsWithinMaxDistance() {
        BKTree tree = new BKTree();
        tree.insert("book");
        tree.insert("a");
        tree.insert("to");

        BKTree.SearchResult res = tree.search("", 1);
        assertEquals(1, res.getCandidates().size());
        assertEquals("a", res.getCandidates().get(0).getWord());
    }

    @Test
    void triangleInequalityPrunesOutOfRangeBranches() {
        BKTree tree = new BKTree();
        tree.insert("cat");
        tree.insert("bat");       // dist 1 from root "cat"
        tree.insert("cats");      // dist 1
        tree.insert("encyclopedia"); // dist 11 from "cat" -> outside [d-k, d+k] for query "bat"

        BKTree.SearchResult res = tree.search("bat", 1);
        assertTrue(res.getBranchesPruned() > 0, "Expected far distance branch to be pruned");
        assertTrue(res.getNodesVisited() < tree.getSize());
        assertEquals(2, res.getCandidates().size());
    }
}