#!/bin/sh
set -e
cd "$(dirname "$0")"
./build.sh
java -cp bin com.spellwise.Main "$@"
