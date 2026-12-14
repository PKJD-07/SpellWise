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

    /**
     * Distance with fractional costs (used for ranking). Most algorithms have only whole-number
     * costs, so by default this is just distance(); KeyboardAwareDistance overrides it.
     */
    default double weightedDistance(String source, String target) {
        return distance(source, target);
    }

    /** Same distance, but also returns the full DP table and the edit steps (for visualising). */
    DistanceMatrix computeMatrix(String source, String target);
}
