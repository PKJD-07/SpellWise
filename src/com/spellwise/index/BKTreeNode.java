package com.spellwise.index;

import java.util.HashMap;
import java.util.Map;

/**
 * Member 2: Data Structures
 * Owns package: com.spellwise.index
 */
public class BKTreeNode {
    public final String word;
    public int frequency;
    public final Map<Integer, BKTreeNode> children;

    public BKTreeNode(String word, int frequency) {
        this.word = word;
        this.frequency = frequency;
        this.children = new HashMap<>();
    }
}