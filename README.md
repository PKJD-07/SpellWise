# SpellWise

Intelligent spelling correction engine in Java using edit-distance dynamic programming (Levenshtein & Damerau), Trie-based search and smart ranking, with a Swing GUI and DP table visualiser.

## Team

Team members are listed in `data/team.txt` (one name per line) and shown in the app's About window.

## Requirements

- JDK 11 or newer (no build tool)
- No external libraries except JUnit 5 for tests (included in lib/)

## Build, run, test

Windows:

    build.bat
    run.bat
    test.bat

Linux/macOS (run `chmod +x *.sh` once):

    ./build.sh
    ./run.sh
    ./test.sh

Compiled classes go to `bin/`.

The JUnit jar is already in `lib/`, so no download is needed.

## Data credits

The word list in `data/` comes from pyspellchecker; see `data/NOTICE.txt` for credits and license details.
