package com.spellwise.distance;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * Computes the Levenshtein distance three ways so we can compare them: plain recursion,
 * recursion with memoization, and the DP table. Each method counts its work and its time,
 * to show why dynamic programming is needed.
 */
public final class EditDistanceComparison {

    /** Plain recursion is exponential, so words longer than this are refused. */
    public static final int MAX_RECURSION_LENGTH = 10;

    /** Untimed runs before measuring, and timed runs that are averaged. */
    public static final int WARM_UP_RUNS = 3;
    public static final int TIMED_RUNS = 5;

    /** What one method found: the distance, how much work it did and how long it took. */
    public static final class Result {
        private final String method;
        private final int distance;
        private final long work; // function calls, or cells filled for the DP table
        private final long cacheHits; // only used by memoization, otherwise 0
        private final long nanos;

        Result(String method, int distance, long work, long cacheHits, long nanos) {
            this.method = method;
            this.distance = distance;
            this.work = work;
            this.cacheHits = cacheHits;
            this.nanos = nanos;
        }

        public String getMethod() {
            return method;
        }

        public int getDistance() {
            return distance;
        }

        /** Function calls (recursion, memoization) or cells filled (DP table). */
        public long getWork() {
            return work;
        }

        public long getCacheHits() {
            return cacheHits;
        }

        public long getNanos() {
            return nanos;
        }
    }

    private EditDistanceComparison() {
    }

    // ---------- 1. plain recursion ----------

    /** Plain recursion: every call splits into 3 more calls, and the same pairs are redone again and again. */
    public static Result recursion(String source, String target) {
        checkWords(source, target);
        if (source.length() > MAX_RECURSION_LENGTH || target.length() > MAX_RECURSION_LENGTH) {
            throw new IllegalArgumentException("Plain recursion is exponential: words must have at most "
                    + MAX_RECURSION_LENGTH + " letters.");
        }
        long[] calls = new long[1];
        int distance = recurse(source, target, source.length(), target.length(), calls); // counts the calls
        long nanos = averageNanos(() ->
                recurse(source, target, source.length(), target.length(), new long[1]));
        return new Result("Plain recursion", distance, calls[0], 0, nanos);
    }

    /** Distance between the first i letters of source and the first j letters of target. */
    private static int recurse(String s, String t, int i, int j, long[] calls) {
        calls[0]++;
        if (i == 0) {
            return j; // insert j letters
        }
        if (j == 0) {
            return i; // delete i letters
        }
        int substituteCost = s.charAt(i - 1) == t.charAt(j - 1) ? 0 : 1;
        return Math.min(recurse(s, t, i - 1, j, calls) + 1, // delete
               Math.min(recurse(s, t, i, j - 1, calls) + 1, // insert
                        recurse(s, t, i - 1, j - 1, calls) + substituteCost)); // keep or substitute
    }

    // ---------- 2. recursion with memoization ----------

    /** Same recursion, but each answer is saved the first time, so no pair is computed twice. */
    public static Result memoization(String source, String target) {
        checkWords(source, target);
        long[] counts = new long[2]; // [0] = calls, [1] = cache hits
        int distance = memoRun(source, target, counts);
        long nanos = averageNanos(() -> memoRun(source, target, new long[2]));
        return new Result("Memoization", distance, counts[0], counts[1], nanos);
    }

    /** One complete memoized run with a fresh cache. */
    private static int memoRun(String source, String target, long[] counts) {
        int[][] memo = new int[source.length() + 1][target.length() + 1];
        for (int[] row : memo) {
            Arrays.fill(row, -1); // -1 means "not computed yet"
        }
        return memoRecurse(source, target, source.length(), target.length(), memo, counts);
    }

    private static int memoRecurse(String s, String t, int i, int j, int[][] memo, long[] counts) {
        counts[0]++;
        if (memo[i][j] >= 0) {
            counts[1]++; // answer already saved
            return memo[i][j];
        }
        int answer;
        if (i == 0) {
            answer = j;
        } else if (j == 0) {
            answer = i;
        } else {
            int substituteCost = s.charAt(i - 1) == t.charAt(j - 1) ? 0 : 1;
            answer = Math.min(memoRecurse(s, t, i - 1, j, memo, counts) + 1,
                     Math.min(memoRecurse(s, t, i, j - 1, memo, counts) + 1,
                              memoRecurse(s, t, i - 1, j - 1, memo, counts) + substituteCost));
        }
        memo[i][j] = answer;
        return answer;
    }

    // ---------- 3. the DP table ----------

    /** The existing bottom-up DP: fills the table once, (n+1) x (m+1) cells. */
    public static Result table(String source, String target) {
        checkWords(source, target);
        LevenshteinDistance levenshtein = new LevenshteinDistance();
        // only the distance computation is timed; finding the path (backtracking) is not
        int distance = levenshtein.distance(source, target);
        long nanos = averageNanos(() -> levenshtein.distance(source, target));
        long cells = (long) (source.length() + 1) * (target.length() + 1);
        return new Result("DP table", distance, cells, 0, nanos);
    }

    /** 3 untimed warm-up runs (so the JVM has compiled the code), then the average of 5 timed runs. */
    private static long averageNanos(IntSupplier run) {
        for (int i = 0; i < WARM_UP_RUNS; i++) {
            run.getAsInt();
        }
        long total = 0;
        for (int i = 0; i < TIMED_RUNS; i++) {
            long start = System.nanoTime();
            run.getAsInt();
            total += System.nanoTime() - start;
        }
        return total / TIMED_RUNS;
    }

    private static void checkWords(String source, String target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
    }
}
