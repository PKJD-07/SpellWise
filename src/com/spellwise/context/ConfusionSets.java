package com.spellwise.context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Groups of words that are easy to mix up (their / there / they're). Every word in a group is
 * spelled correctly, so only the sentence around it can tell if it is the wrong one.
 */
public final class ConfusionSets {

    private static final String[][] COMMON_SETS = {
        {"their", "there", "they're"},
        {"your", "you're"},
        {"its", "it's"},
        {"then", "than"},
        {"to", "too", "two"},
        {"affect", "effect"},
        {"lose", "loose"},
        {"weather", "whether"},
        {"accept", "except"},
        {"quiet", "quite"},
    };

    private final Map<String, Set<String>> alternatives = new HashMap<>();

    /** Takes each inner list as one set of confusable words. */
    public ConfusionSets(List<List<String>> sets) {
        for (List<String> set : sets) {
            for (String word : set) {
                Set<String> others = new LinkedHashSet<>();
                for (String other : set) {
                    if (!other.equalsIgnoreCase(word)) {
                        others.add(other.toLowerCase(Locale.ROOT));
                    }
                }
                alternatives.put(word.toLowerCase(Locale.ROOT), others);
            }
        }
    }

    /** The ten common sets. */
    public static ConfusionSets defaults() {
        List<List<String>> sets = new ArrayList<>();
        for (String[] set : COMMON_SETS) {
            sets.add(List.of(set));
        }
        return new ConfusionSets(sets);
    }

    /** The other words in the word's set (empty if the word is in no set). */
    public Set<String> alternativesOf(String word) {
        return alternatives.getOrDefault(word.replace('’', '\'').toLowerCase(Locale.ROOT), Set.of());
    }
}
