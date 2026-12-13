package com.spellwise.dictionary;

/**
 * Observer pattern: anything that must react when the user adds or removes a word
 * (the spell checker's cache, the Trie index) implements this and registers with the WordDictionary.
 */
public interface DictionaryListener {

    /** A word (lowercase) was added to the dictionary. */
    void wordAdded(String word);

    /** A word (lowercase) was removed from the dictionary. */
    void wordRemoved(String word);
}
