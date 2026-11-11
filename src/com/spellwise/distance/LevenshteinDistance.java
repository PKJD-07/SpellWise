package com.spellwise.distance;

/**
 * Classic Levenshtein distance: insert, delete and substitute each cost 1.
 * All the work is done by AbstractEditDistance; this class only gives it a name.
 */
public class LevenshteinDistance extends AbstractEditDistance {

    @Override
    public String name() {
        return "Levenshtein";
    }
}
