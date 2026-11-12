package com.spellwise.tests;

import com.spellwise.index.Trie;
import com.spellwise.index.Suggestion;

public class TrieTest {
    public static void main(String[] args) {
        System.out.println("Running Member 2 Trie & DP Pruning Tests...");
        Trie trie = new Trie();
        trie.insert("kitten", 100);
        trie.insert("sitting", 90);
        trie.insert("kitchen", 80);
        trie.insert("bitten", 70);

        // Phase 1 milestone: kitten to sitting must be distance 3
        Trie.SearchResult res = trie.searchFuzzy("kitten", 3);
        boolean foundSitting = false;
        for (Suggestion s : res.suggestions) {
            if ("sitting".equals(s.getWord())) {
                foundSitting = true;
                if (s.getDistance() != 3) {
                    System.err.println("FAIL: Expected distance 3, got " + s.getDistance());
                    System.exit(1);
                }
            }
        }

        if (!foundSitting) {
            System.err.println("FAIL: 'sitting' was not found within distance 3!");
            System.exit(1);
        }

        System.out.println("PASS: Phase 1 'kitten' -> 'sitting' distance = 3 verified!");
        System.out.printf("PASS: Pruned %d subtrees in %.2f us.%n", res.subtreesPruned, res.elapsedMicros);
        System.out.println("ALL MEMBER 2 TESTS PASSED!\n");
    }
}