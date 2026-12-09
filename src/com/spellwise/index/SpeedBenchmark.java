package com.spellwise.index;

import com.spellwise.distance.EditDistance;
import com.spellwise.distance.LevenshteinDistance;
import java.util.Arrays;
import java.util.List;

/**
 * Command-line benchmark runner comparing brute-force linear scan, BK-tree search,
 * and Trie DP pruning on timing and DP cells filled.
 */
public class SpeedBenchmark {

    public static void runComparison(List<String> dictionary, String query, int maxDistance) {
        EditDistance lev = new LevenshteinDistance();
        Trie trie = new Trie();
        BKTree bkTree = new BKTree(lev);
        for (String w : dictionary) {
            trie.insert(w);
            bkTree.insert(w);
        }

        long linStart = System.nanoTime();
        int linMatches = 0;
        long linCells = 0;
        for (String w : dictionary) {
            linCells += (long) query.length() * w.length();
            if (lev.distance(query, w) <= maxDistance) {
                linMatches++;
            }
        }
        double linMicros = (System.nanoTime() - linStart) / 1000.0;

        Trie.SearchResult trieRes = trie.searchFuzzy(query, maxDistance);
        BKTree.SearchResult bkRes = bkTree.search(query, maxDistance);

        System.out.println("Query: '" + query + "' | maxDistance=" + maxDistance + " | corpus=" + dictionary.size());
        System.out.printf("%-18s | %10s | %12s | %8s%n", "Method", "Time (us)", "DP Cells", "Matches");
        System.out.printf("%-18s | %10.1f | %12d | %8d%n", "Linear Scan", linMicros, linCells, linMatches);
        System.out.printf("%-18s | %10.1f | %12d | %8d%n",
                "Trie + DP", trieRes.getElapsedMicros(), trieRes.getDpCellsFilled(), trieRes.getCandidates().size());
        System.out.printf("%-18s | %10.1f | %12d | %8d%n%n",
                "BK-Tree", bkRes.getElapsedMicros(), bkRes.getDpCellsFilled(), bkRes.getCandidates().size());
    }

    public static void main(String[] args) {
        List<String> sampleDict = Arrays.asList(
                "the", "be", "to", "of", "and", "a", "in", "that", "have", "i",
                "kitten", "sitting", "kitchen", "bitten", "written", "fitting",
                "receipt", "receive", "separate", "definitely", "until", "government",
                "tomorrow", "weird", "necessary", "accommodate", "achieve", "calendar");
        runComparison(sampleDict, "kitten", 3);
        runComparison(sampleDict, "reciept", 2);
    }
}