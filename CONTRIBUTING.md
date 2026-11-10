# Contributing to SpellWise

SpellWise is a Java 11+ Swing desktop app for spelling correction using edit-distance dynamic programming. These notes apply to every contributor, human or automated.

## Project layout

- `src/com/spellwise/{distance,dictionary,index,engine,ui}` - source packages
- `test/com/spellwise` - tests
- `lib/` - JUnit 5 console launcher jar (committed on purpose)
- `data/` - word lists
- `docs/` - documentation

## Build, run, test

No build tool. Use the scripts in the project root:

| Task  | Windows     | Linux/macOS |
|-------|-------------|-------------|
| Build | `build.bat` | `./build.sh` |
| Run   | `run.bat`   | `./run.sh`   |
| Test  | `test.bat`  | `./test.sh`  |

- Code is compiled with `javac --release 11 -encoding UTF-8` into `bin/`.
- Tests use JUnit 5 via `lib/junit-platform-console-standalone-<version>.jar`, which is already in the repository.
- The test script prints "No tests yet" when `test/` has no `.java` files.

## Project rules

- Java 11+, Swing, no database. The only external library allowed is JUnit 5 (for tests).
- Packages: `distance` (edit distance DP), `dictionary` (word list), `index` (search), `engine` (checker and ranking), `ui` (Swing).
- Every class starts with a short comment explaining its purpose.
- Small steps: one feature per request, then compile and run the tests.
- Explain new code in simple words so a 3rd-semester student can present it.
- Before overwriting or deleting any existing file, read it first and tell the requester what will change.
- Never commit generated files (`bin/`, `*.class`) or personal data files.
- Each member owns their package; do not edit other packages without saying so.
