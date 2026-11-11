#!/bin/sh
set -e
cd "$(dirname "$0")"
./build.sh
find test -name '*.java' > bin/tests.txt
if [ ! -s bin/tests.txt ]; then
    echo "No tests yet"
    exit 0
fi
if ! ls lib/junit-platform-console-standalone*.jar >/dev/null 2>&1; then
    echo "Missing JUnit jar: put junit-platform-console-standalone-1.x.jar in lib/"
    exit 1
fi
# Java on Windows (Git Bash) expects ';' between classpath entries, Linux/macOS expect ':'
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) SEP=";" ;;
    *) SEP=":" ;;
esac
javac --release 11 -encoding UTF-8 -cp "bin${SEP}lib/*" -d bin @bin/tests.txt
java -cp "bin${SEP}lib/*" org.junit.platform.console.ConsoleLauncher --scan-class-path bin
