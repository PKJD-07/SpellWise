#!/bin/sh
set -e
cd "$(dirname "$0")"
rm -rf bin
mkdir bin
find src -name '*.java' > bin/sources.txt
javac --release 11 -encoding UTF-8 -d bin @bin/sources.txt
rm bin/sources.txt
echo "Build OK"
