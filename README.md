# SpellWise

**Intelligent Spelling Correction using Edit-Distance Dynamic Programming**

OOP with Java (BCD306), Dept. of CSE (Data Science), DSATM

SpellWise is a Java 11 desktop application that finds misspelled words in a text and suggests the best corrections. It measures how different two words are with the edit-distance dynamic-programming algorithm (Levenshtein, or Damerau-Levenshtein, which also counts a swap of two neighbouring letters as one edit), looks for similar words in a dictionary of 128,199 English words, and ranks the candidates by combining their edit distance with how common each word is. A Swing window highlights the mistakes, lets you replace them with one double-click, and can show the whole dynamic-programming table with the path that gives the answer, so the algorithm can be explained step by step. There are no external libraries (JUnit 5 is used only for the tests) and no build tool.

## Features

- **Spell Check tab:** paste or type text, click **Check**, and every misspelled word is highlighted in the text. Select a word in the list to see up to 5 ranked suggestions with their edit distance; double-click a suggestion to replace the word and re-check.
- **Two algorithms:** switch between Levenshtein and Damerau-Levenshtein from the header dropdown; the text is re-checked straight away.
- **DP Table tab:** type two words (or press **Show DP table** on a misspelling) to see the full table, the optimal path in yellow, the answer in bold blue, "Edit distance = N" and the numbered edit steps (Keep, Substitute, Insert, Delete, Swap).
- **Smart ranking:** closer words win, and between equally close words the more common one wins.
- **Keeps your capitalisation:** `Teh` becomes `The`, `TEH` becomes `THE`. Possessives (`John's`), contractions (`don't`) and acronyms (`NASA`) are accepted.
- **Always responsive:** the dictionary loads and the text is checked on background threads, with a progress percentage and a **Cancel** button.
- **Robust:** clear messages for empty states, a 20,000-character text limit, a 30-letter limit in the DP tab, and an error dialog with **Try again** if the word list is missing or damaged.
- **Console mode:** `run.bat --cli` checks lines typed in a terminal.
- **Tested:** 47 JUnit 5 tests in 8 test classes.

## How it works

### 1. Edit distance (dynamic programming)

The edit distance between a source word `s` (length `n`) and a target word `t` (length `m`) is the smallest number of edits that turn `s` into `t`. An edit is an insertion, a deletion or a substitution of one letter. `D[i][j]` is the distance between the first `i` letters of `s` and the first `j` letters of `t`:

```
D[i][0] = i                                   (delete i letters)
D[0][j] = j                                   (insert j letters)

D[i][j] = min( D[i-1][j]   + 1,                            delete   s[i-1]
               D[i][j-1]   + 1,                            insert   t[j-1]
               D[i-1][j-1] + (s[i-1] == t[j-1] ? 0 : 1) )  keep or substitute

Damerau-Levenshtein adds one more candidate:
               D[i-2][j-2] + 1   if s[i-1] == t[j-2] and s[i-2] == t[j-1]    swap two neighbours
```

Example, `teh` to `the` with Damerau-Levenshtein (the distance is the bottom-right cell):

```
        ""   t   h   e
  ""     0   1   2   3
  t      1   0   1   2
  e      2   1   1   1
  h      3   2   1   1      -> distance 1: Keep 't', Swap 'eh' to 'he'
```

- **Time:** O(n·m), one cell per pair of prefixes.
- **Space:** `distance()` keeps only three rows, so it needs O(m) memory. `computeMatrix()` keeps the whole table (O(n·m)) because the DP Table tab shows it.
- **Backtracking:** to find the edit steps, start at the bottom-right cell and walk back to the top-left, each time taking a move that explains the cell's value (Keep, Swap, Substitute, Delete, Insert). The cells visited are the yellow path.
- **One implementation:** the recurrence is written once, in `AbstractEditDistance`. Damerau-Levenshtein only switches the swap rule on.

### 2. Finding and ranking suggestions

1. **Tokenize:** the text is split into words with their positions. Apostrophes inside words are kept (`don't`); words with digits, email addresses and URLs are skipped.
2. **Is the word correct?** It is correct if the lowercase word is in the dictionary, or it ends in `'s` and the base word is in the dictionary, or it is written in capitals (an acronym).
3. **Candidates:** every dictionary word whose length differs by at most 2 and whose edit distance is at most 2. (Two words whose lengths differ by more than 2 cannot be within 2 edits, so most words are skipped without running the DP.)
4. **Score** each candidate (`f` is the word's frequency, `fmax` the largest frequency in the dictionary):

   ```
   score = -3 * distance + 5 * ln(f + 1) / ln(fmax + 1)
   ```

   The second term is between 0 and 5, so a closer word wins, and among equally close words the more common one wins. Example: for `teh`, `the` has distance 1 and is the most common word, so it scores -3 + 5 = 2.00, while `ten` scores 0.45 and `tea` 0.03.
5. **Result:** the 5 best candidates, with the user's capitalisation applied. Results are cached per word (and the cache is cleared when the algorithm changes).

## Build, run and test

Requirements: JDK 11 or newer. No build tool and no downloads: the JUnit jar is already in `lib/`. Start the scripts from the project folder (they find `data/en_words.txt` relative to it).

| Task | Windows | Linux / macOS (run `chmod +x *.sh` once) |
|------|---------|-------------------------------------------|
| Build | `build.bat` | `./build.sh` |
| Run the window | `run.bat` | `./run.sh` |
| Run in the console | `run.bat --cli` | `./run.sh --cli` |
| Run all tests | `test.bat` | `./test.sh` |

All scripts compile with `javac --release 11 -encoding UTF-8` into `bin/`. Console mode example (an empty line quits):

```
> I recieved a leter from my freind
  recieved -> received, relieved, believed, receive, relieve
  leter -> later, letter, meter, lever, peter
  freind -> friend, find, friends, remind, fried
```

## Project structure

```
SpellWise/
├── src/com/spellwise/
│   ├── Main.java                 entry point: opens the window, or the console with --cli
│   ├── distance/                 edit distance (the dynamic programming)
│   │   ├── EditDistance.java             interface: name(), distance(), computeMatrix()
│   │   ├── AbstractEditDistance.java     the one DP implementation (Template Method)
│   │   ├── LevenshteinDistance.java      insert, delete, substitute
│   │   ├── DamerauLevenshteinDistance.java   adds the swap of two neighbouring letters
│   │   └── DistanceMatrix.java           the table, the backtracking path and the edit steps
│   ├── dictionary/               the word list
│   │   ├── WordDictionary.java           loads data/en_words.txt into a HashMap (word -> frequency)
│   │   └── DictionaryLoadException.java  checked exception that carries the bad line number
│   ├── index/                    reserved for a faster candidate search (empty for now)
│   ├── engine/                   checking and ranking
│   │   ├── SpellChecker.java             Facade: isCorrect(), suggest(), check(), setAlgorithm()
│   │   ├── Tokenizer.java, Token.java    splits text into words with positions
│   │   ├── Suggestion.java               a correction with its distance, frequency and score
│   │   └── Misspelling.java              a wrong word plus its suggestions
│   └── ui/                       the Swing window
│       ├── MainFrame.java                header, tabs, status bar; loads the dictionary in the background
│       ├── SpellCheckPanel.java, ResultsPanel.java, MisspellingHighlighter.java   the Spell Check tab
│       ├── DPTablePanel.java, DPTableModel.java, DPCellRenderer.java              the DP Table tab
│       ├── CheckWorker.java              the background check (progress and cancel)
│       ├── AboutDialog.java              About window (team read from data/team.txt)
│       └── AlgorithmBox, StatusBar, Theme, ListRenderers, PlaceholderList,
│           LengthLimitFilter, DocumentChangeListener   small helpers
├── test/com/spellwise/           JUnit 5 tests, one package per source package
├── data/                         en_words.txt, team.txt, common_misspellings.txt, credits
├── lib/                          JUnit 5 console launcher (committed on purpose)
├── docs/                         VIVA.md and screenshots
└── build / run / test scripts    .bat for Windows, .sh for Linux and macOS
```

## OOP concepts used

| Concept | Where | How it is used |
|---------|-------|----------------|
| Interface | `EditDistance` | One contract (`name`, `distance`, `computeMatrix`) for every algorithm, so the engine and the UI do not care which one they use |
| Abstract class | `AbstractEditDistance` | Holds the single DP implementation (Template Method); the hook `allowsTransposition()` is the only thing subclasses change |
| Inheritance chain | `LevenshteinDistance` extends `AbstractEditDistance`; `DamerauLevenshteinDistance` extends `LevenshteinDistance` | Damerau-Levenshtein reuses everything and overrides `allowsTransposition()` and `name()` |
| Polymorphism | `SpellChecker`, `AlgorithmBox`, `DPTablePanel` | They hold an `EditDistance`; `setAlgorithm()` swaps the behaviour at run time without `if` statements |
| Encapsulation | `Token`, `Suggestion`, `DistanceMatrix`, `WordDictionary` | Private final fields with getters; the dictionary returns an unmodifiable view; results are immutable |
| Packages | `distance`, `dictionary`, `engine`, `ui` (and reserved `index`) | One package per responsibility; each team member owns one |
| Exceptions | `DictionaryLoadException` (checked, with a line number) | Missing or bad word list is reported to the UI, which offers **Try again**; see `docs/VIVA.md` for the others |
| Collections | `HashMap<String, Long>`, `HashMap` cache, `List`, `Set`, `DefaultListModel` | Fast word lookup, cached suggestions, sorted suggestion lists, list models for the GUI |
| Multithreading | `CheckWorker`, the dictionary loader in `MainFrame`, `AboutDialog` | `SwingWorker` runs slow work off the Swing thread; `AtomicBoolean` is used for cancelling |
| File I/O | `WordDictionary.load`, `AboutDialog` | `Files.newBufferedReader` in try-with-resources for the word list; `Files.readAllLines` for `team.txt`; UTF-8 everywhere |
| Design patterns | `SpellChecker` (Facade), `AbstractEditDistance` (Template Method) | One simple entry point for the UI and console; one algorithm skeleton with a single variable step |

## Screenshots

Add the pictures to `docs/screenshots/` with these names:

![Spell Check tab](docs/screenshots/spellcheck.png)

![DP Table tab](docs/screenshots/dptable.png)

## Team

OOP with Java (BCD306), Dept. of CSE (Data Science), DSATM.

Team members are listed in `data/team.txt` (one name per line, `#` starts a comment) and are shown in the app's **About** window. Edit that file to change the names.

## Viva preparation

`docs/VIVA.md` has 20 likely questions about this code, with short answers.

## Data credits

- `data/en_words.txt` is a filtered copy of the English word-frequency list of the **pyspellchecker** project, version 0.9.1 (https://github.com/barrust/pyspellchecker), Copyright (c) 2018-2021 Tyler Barrus, released under the MIT License (see `data/LICENSE-pyspellchecker.txt`). The frequencies come from the OpenSubtitles 2018 corpus.
- `data/common_misspellings.txt` was written by the SpellWise team (a collection of real misspellings; the code does not use it yet).
- Full details and the changes made to the word list are in `data/NOTICE.txt`.
