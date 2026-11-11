package com.spellwise.index;

import java.util.*;

/**
 * Member 2: Builds Speed Comparison
 * Owns package: com.spellwise.index
 *
 * Runs microsecond benchmarks comparing:
 * 1. Linear Scan (Brute-Force DP)
 * 2. Trie + DP Pruned Search
 * 3. BK-Tree Metric Search
 */
public class SpeedBenchmark {

    /**
     * Built-in Levenshtein distance for Linear Scan benchmark.
     * Keeps Member 2 independent so build.bat succeeds without external package errors!
     */
    public static int computeLevenshtein(String s1, String s2) {
        if (s1 == null || s2 == null) return -1;
        int m = s1.length();
        int n = s2.length();
        int[] dp = new int[n + 1];
        for (int j = 0; j <= n; j++) dp[j] = j;
        for (int i = 1; i <= m; i++) {
            int[] next = new int[n + 1];
            next[0] = i;
            char c1 = s1.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                int cost = (c1 == s2.charAt(j - 1)) ? 0 : 1;
                next[j] = Math.min(next[j - 1] + 1, Math.min(dp[j] + 1, dp[j - 1] + cost));
            }
            dp = next;
        }
        return dp[n];
    }

    public static void runComparison(List<String> dictionary, String query, int maxDistance) {
        System.out.println("==================================================");
        System.out.println("   MEMBER 2: DATA STRUCTURES SPEED COMPARISON     ");
        System.out.println("   Query: '" + query + "' | Max Distance: " + maxDistance + " | Corpus: " + dictionary.size() + " words");
        System.out.println("==================================================");

        // Build data structures
        Trie trie = new Trie();
        BKTree bkTree = new BKTree();
        for (String w : dictionary) {
            trie.insert(w, 1);
            bkTree.insert(w, 1);
        }

        // 1. Linear Scan
        long linStart = System.nanoTime();
        int linMatches = 0;
        int linComps = 0;
        for (String w : dictionary) {
            linComps++;
            if (computeLevenshtein(query, w) <= maxDistance) {
                linMatches++;
            }
        }
        double linMicros = (System.nanoTime() - linStart) / 1000.0;

        // 2. Trie + DP
        Trie.SearchResult trieRes = trie.searchFuzzy(query, maxDistance);

        // 3. BK Tree
        BKTree.SearchResult bkRes = bkTree.search(query, maxDistance);

        System.out.printf("%-20s | %-12s | %-14s | %-10s%n", "Method", "Time (us)", "Nodes/Words", "Matches");
        System.out.println("------------------------------------------------------------------");
        System.out.printf("%-20s | %10.1f us | %14d | %10d%n", "Linear Scan", linMicros, linComps, linMatches);
        System.out.printf("%-20s | %10.1f us | %14d | %10d%n", "Trie + DP Pruned", trieRes.elapsedMicros, trieRes.nodesVisited, trieRes.suggestions.size());
        System.out.printf("%-20s | %10.1f us | %14d | %10d%n", "BK-Tree Metric", bkRes.elapsedMicros, bkRes.nodesVisited, bkRes.suggestions.size());
        System.out.println("------------------------------------------------------------------");

        double speedup = linMicros / Math.max(1.0, trieRes.elapsedMicros);
        System.out.printf(">> Trie + DP is %.1fx faster than Linear Scan!%n", speedup);
        System.out.printf(">> Pruning rate: %.1f%% of Trie subtrees skipped.%n",
            ((double) trieRes.subtreesPruned / Math.max(1, trieRes.nodesVisited)) * 100.0);
        System.out.println("==================================================\n");
    }

    public static void main(String[] args) {
        List<String> sampleDict = Arrays.asList(
            "the", "be", "to", "of", "and", "a", "in", "that", "have", "i",
            "kitten", "sitting", "kitchen", "bitten", "written", "fitting",
            "receipt", "receive", "separate", "definitely", "until", "government",
            "tomorrow", "weird", "necessary", "accommodate", "achieve", "calendar",
            "algorithm", "structure", "dynamic", "programming", "complexity", "index"
        );
        runComparison(sampleDict, "kitten", 3);
        runComparison(sampleDict, "reciept", 2);
    }
}