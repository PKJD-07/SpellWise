package com.spellwise.index;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.EditDistance;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Linear-scan searcher that compares the queried word directly against every dictionary
 * word of compatible length (extracted from the original SpellChecker loop).
 */
public class BruteForceSearcher implements CandidateSearcher {

    private final WordDictionary dictionary;
    private EditDistance algorithm;
    private long lastDpCellsFilled;

    public BruteForceSearcher(WordDictionary dictionary, EditDistance algorithm) {
        this.dictionary = Objects.requireNonNull(dictionary, "dictionary");
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
    }

    @Override
    public String name() {
        return "Brute force";
    }

    @Override
    public void setAlgorithm(EditDistance algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
    }

    @Override
    public long lastDpCellsFilled() {
        return lastDpCellsFilled;
    }

    @Override
    public List<Candidate> search(String word, int maxDistance) {
        if (maxDistance < 0) {
            lastDpCellsFilled = 0L;
            return Collections.emptyList();
        }
        String clean = word == null ? "" : word.trim().toLowerCase(Locale.ROOT);
        List<Candidate> found = new ArrayList<>();
        long cells = 0L;

        for (String candidate : dictionary.allWords()) {
            if (Math.abs(candidate.length() - clean.length()) > maxDistance) {
                continue; // too different in length to be within maxDistance edits
            }
            cells += (long) clean.length() * candidate.length();
            int distance = algorithm.distance(clean, candidate);
            if (distance <= maxDistance) {
                found.add(new Candidate(candidate, distance));
            }
        }

        lastDpCellsFilled = cells;
        found.sort((a, b) -> {
            int byDist = Integer.compare(a.getDistance(), b.getDistance());
            return byDist != 0 ? byDist : a.getWord().compareTo(b.getWord());
        });
        return Collections.unmodifiableList(found);
    }
}