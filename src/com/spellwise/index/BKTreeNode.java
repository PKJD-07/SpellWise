package com.spellwise.index;

import java.util.HashMap;
import java.util.Map;

/**
 * A node in a Burkhard-Keller metric tree holding one dictionary word and child edges
 * keyed by exact integer edit distance from this word.
 */
final class BKTreeNode {

    final String word;
    final Map<Integer, BKTreeNode> children = new HashMap<>();

    BKTreeNode(String word) {
        this.word = word;
    }
}