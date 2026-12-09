package com.spellwise.index;

import com.spellwise.distance.EditDistance;
import java.util.List;

/**
 * Strategy interface for finding all dictionary words within a maximum edit distance
 * of a queried word, implemented by brute-force scan and indexed trees.
 */
public interface CandidateSearcher {

    /** Short display label shown in the UI dropdown (e.g. "Trie" or "Brute force"). */
    String name();

    /** Returns every dictionary word within maxDistance edits of word. */
    List<Candidate> search(String word, int maxDistance);

    /** Updates the edit-distance metric (e.g. Levenshtein vs Damerau-Levenshtein). */
    void setAlgorithm(EditDistance algorithm);

    /** Number of DP table cells computed during the most recent search call. */
    long lastDpCellsFilled();
}