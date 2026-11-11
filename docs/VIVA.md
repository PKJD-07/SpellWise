# SpellWise: viva questions and answers

Short answers about this exact code. `n` is the length of the source (misspelled) word and `m` the length of the target (correct) word.

## Dynamic programming and edit distance

**1. What does `D[i][j]` mean?**
The smallest number of edits (insert, delete, substitute) that turn the first `i` letters of the source into the first `j` letters of the target. The answer for the whole words is the bottom-right cell, `D[n][m]`.

**2. State the recurrence.**
`D[i][0] = i` and `D[0][j] = j`; otherwise `D[i][j] = min( D[i-1][j] + 1 (delete), D[i][j-1] + 1 (insert), D[i-1][j-1] + (same letter ? 0 : 1) (keep or substitute) )`. Damerau-Levenshtein adds `D[i-2][j-2] + 1` when `s[i-1] == t[j-2]` and `s[i-2] == t[j-1]` (a swap). It is written once, in `AbstractEditDistance.cell()`.

**3. Why are the first row and column `0..m` and `0..n`?**
They are the base cases. Turning `i` letters into nothing needs `i` deletions, and turning nothing into `j` letters needs `j` insertions.

**4. Why is this dynamic programming and not plain recursion?**
The problem has optimal substructure (the best way to edit two prefixes is built from the best ways to edit shorter prefixes) and overlapping subproblems (each `D[i][j]` is needed by three neighbouring cells). The table computes each cell once, so the work is O(n·m) instead of exponential.

**5. What are the time and space complexity?**
Time is O(n·m), one constant-time step per cell. `distance()` needs only O(m) space because it keeps three rows. `computeMatrix()` keeps the full table, O(n·m) space, because the DP Table tab shows it and the edit steps are found from it.

**6. How do you get O(m) space, and why three rows?**
A cell needs only the row above it, and the swap rule needs the row two above. So `distance()` keeps `twoBack`, `previous` and `current`, and after each row it rotates the three arrays instead of allocating new ones. Plain Levenshtein would manage with two rows; the third is for the swap rule.

**7. What is the difference between Levenshtein and Damerau-Levenshtein?**
Levenshtein allows insert, delete and substitute. Damerau-Levenshtein also allows swapping two neighbouring letters as one edit. For the very common typing mistake `teh` to `the`, Levenshtein gives 2 (two substitutions) and Damerau-Levenshtein gives 1. In the code the only difference is `allowsTransposition()` returning `true`.

**8. Is your Damerau-Levenshtein the "true" one?**
Strictly, it is the Optimal String Alignment (OSA) variant: no substring is edited more than once. True Damerau-Levenshtein needs an extra table over the alphabet and can give a smaller value in rare cases: for `ca` to `abc` OSA gives 3 (my code prints 3) while true Damerau-Levenshtein gives 2. For spelling correction the two almost never differ.

**9. How does backtracking find the edit steps?**
Start at the bottom-right cell and repeat until reaching `(0,0)`: if the letters match and the value equals the diagonal cell, it was a Keep; else if a swap explains the value, it was a Swap; else a diagonal move is a Substitute, moving up is a Delete and moving left is an Insert. The steps are collected backwards, then reversed. The cells visited form the yellow path in the DP Table tab.

**10. Is the optimal path unique?**
No. Several paths can have the same cost. The code always prefers Keep, then Swap, then Substitute, Delete, Insert, so it gives one consistent path; every path ends with the same distance.

## Ranking and the engine

**11. How are suggestions ranked?**
`score = -3 * distance + 5 * ln(frequency + 1) / ln(maxFrequency + 1)`. Only dictionary words whose length differs by at most 2 and whose distance is at most 2 are candidates. The best 5 scores are returned, and ties are broken alphabetically. For `teh`, `the` scores -3 + 5 = 2.00 (distance 1, and the most frequent word), `ten` 0.45 and `tea` 0.03.

**12. Why use word frequency, and why a logarithm?**
Edit distance alone cannot choose between `the`, `ten` and `tea`, which are all 1 edit from `teh`. Frequency says which word people probably meant. Frequencies range from millions to a handful, so the logarithm squeezes them, and dividing by `ln(max + 1)` gives a number between 0 and 1, times 5. That keeps the distance term (-3 per edit) important: a much more common word still cannot beat a closer one by a large margin.

**13. Why only compare words whose length differs by at most 2?**
Edit distance is never smaller than the difference in length, because each insert or delete changes the length by one. A word more than 2 letters longer or shorter cannot be within 2 edits, so most of the 128,199 words are skipped without running the DP.

**14. What is cached, and when is the cache cleared?**
`SpellChecker` caches the suggestions of each lowercase word in a `HashMap`, because an uncached `suggest()` takes about 27 ms and a repeat takes about 0.03 ms. `setAlgorithm()` clears the cache because the results depend on the algorithm.

**15. How does `isCorrect()` decide, and what can it not find?**
A word is correct if its lowercase form is in the dictionary, or it ends in `'s` and the base word is in the dictionary (`John's`), or it is written in capitals (an acronym such as `NASA`). It cannot find real-word errors such as `there` written for `their`, because the word is in the dictionary and the program does not look at the context.

**16. Why is the dictionary a `HashMap<String, Long>`?**
Checking a word is a lookup, which is O(1) on average, and the map also stores the word's frequency for ranking. Words are stored in lowercase, so lookups ignore capitalisation.

## Design and OOP

**17. Why is `SpellChecker` a Facade?**
It hides the tokenizer, the dictionary, the edit-distance algorithm, the cache and the capitalisation rules behind three methods: `isCorrect()`, `suggest()` and `check()`. The window and the console version only use those, so the internals can change without touching the user interface.

**18. Where are the abstract class, inheritance and polymorphism?**
`EditDistance` is the interface. `AbstractEditDistance` implements the DP once (Template Method) with a hook `allowsTransposition()`. `LevenshteinDistance` extends it, and `DamerauLevenshteinDistance` extends `LevenshteinDistance`, overriding the hook and `name()`. `SpellChecker`, `AlgorithmBox` and `DPTablePanel` only know the `EditDistance` type, so changing the algorithm at run time needs no `if` statement; that is polymorphism.

## Threads and exceptions

**19. Why `SwingWorker`, and why only one check at a time?**
Swing draws and handles events on one thread (the Event Dispatch Thread). Slow work there would freeze the window. A `SwingWorker` runs `doInBackground()` on another thread and runs `done()` back on the Swing thread, with progress updates. It is used to load the dictionary, to check the text (`CheckWorker`) and to read `team.txt`. Only one check runs at a time because the suggestion cache is a plain `HashMap`, which is not thread-safe; the Check button becomes **Cancel**, the algorithm dropdown is locked, and cancelling sets an `AtomicBoolean` that the worker checks between words, so the old worker has really stopped before a new one can start.

**20. Which exceptions are used, and why?**
`DictionaryLoadException` is a checked exception (it carries the line number) for a missing or badly formatted word list; the user can fix that, so the compiler forces callers to handle it and the window offers **Try again**. Inside the loader a `NumberFormatException` and an `IOException` are caught and wrapped in it. `Objects.requireNonNull` throws a `NullPointerException` for null arguments (a programmer error). `ExecutionException` and `InterruptedException` come from `SwingWorker.get()`; the first carries the worker's real error, and the second restores the interrupt flag. `MisspellingHighlighter` turns the "impossible" `BadLocationException` into an `IllegalStateException`. `AboutDialog` handles `NoSuchFileException` to say the team file is missing.
