package com.spellwise.index;

import com.spellwise.dictionary.DictionaryListener;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import java.util.List;
import java.util.Objects;

/**
 * Indexed searcher backed by a Trie that shares dynamic programming rows across common
 * prefixes and prunes subtrees whose minimum edit distance exceeds maxDistance.
 * It also listens to the dictionary (Observer pattern), so words the user adds or removes
 * are added to or removed from the Trie right away.
 */
public class TrieSearcher implements CandidateSearcher, DictionaryListener {

    private final Trie trie;
    private boolean allowTransposition;
    private long lastDpCellsFilled;

    public TrieSearcher(WordDictionary dictionary, EditDistance algorithm) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(algorithm, "algorithm");
        this.trie = new Trie();
        for (String word : dictionary.allWords()) {
            this.trie.insert(word);
        }
        this.allowTransposition = algorithm instanceof DamerauLevenshteinDistance;
        dictionary.addListener(this);
    }

    @Override
    public void wordAdded(String word) {
        trie.insert(word);
    }

    @Override
    public void wordRemoved(String word) {
        trie.remove(word);
    }

    @Override
    public String name() {
        return "Trie";
    }

    @Override
    public void setAlgorithm(EditDistance algorithm) {
        Objects.requireNonNull(algorithm, "algorithm");
        this.allowTransposition = algorithm instanceof DamerauLevenshteinDistance;
    }

    @Override
    public long lastDpCellsFilled() {
        return lastDpCellsFilled;
    }

    @Override
    public List<Candidate> search(String word, int maxDistance) {
        Trie.SearchResult result = trie.searchFuzzy(word, maxDistance, allowTransposition);
        lastDpCellsFilled = result.getDpCellsFilled();
        return result.getCandidates();
    }
}