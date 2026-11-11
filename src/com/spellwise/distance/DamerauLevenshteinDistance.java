package com.spellwise.distance;

/**
 * Damerau-Levenshtein distance (OSA variant): like Levenshtein, but swapping two
 * neighbouring letters ("teh" -> "the") costs 1 edit instead of 2.
 */
public class DamerauLevenshteinDistance extends LevenshteinDistance {

    @Override
    public String name() {
        return "Damerau-Levenshtein";
    }

    /** Turns on the swap rule in the shared DP. */
    @Override
    protected boolean allowsTransposition() {
        return true;
    }
}
