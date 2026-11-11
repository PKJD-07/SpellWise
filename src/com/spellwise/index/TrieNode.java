package com.spellwise.index;

import java.util.HashMap;
import java.util.Map;

/**
 * Member 2: Data Structures
 * Owns package: com.spellwise.index
 */
public class TrieNode {
    public final char character;
    public final Map<Character, TrieNode> children;
    public boolean isWord;
    public int frequency;
    public String word;

    public TrieNode(char character) {
        this.character = character;
        this.children = new HashMap<>();
        this.isWord = false;
        this.frequency = 0;
        this.word = null;
    }
}