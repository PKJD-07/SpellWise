package com.spellwise.distance;

/**
 * Common contract for every edit-distance algorithm, so the engine and the UI
 * can use Levenshtein or Damerau-Levenshtein without knowing which one it is.
 */
public interface EditDistance {

    /** Short display name of the algorithm, e.g. "Levenshtein". */
    String name();

    /** Minimum number of edits needed to turn source into target. */
    int distance(String source, String target);

    /** Same distance, but also returns the full DP table and the edit steps (for visualising). */
    DistanceMatrix computeMatrix(String source, String target);
}
