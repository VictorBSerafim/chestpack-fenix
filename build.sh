#!/bin/sh
# Usage: ./build.sh JDK21_BIN PAPER_LIBRARIES_DIR VANE_JARS_DIR
# On Linux and macOS run it with PATHSEP=: in front. The result is out/chestpack-fenix-1.1.0.jar.
set -e
cd "$(dirname "$0")"
rm -rf out
mkdir -p out/classes
CP="$(find "$2" "$3" -name '*.jar' | tr '\n' "${PATHSEP:-;}")"
"$1/javac" -proc:none -encoding UTF-8 --release 21 -Xlint:all,-classfile,-path -cp "$CP" -d out/classes src/fenix/chestpack/*.java
cp resources/* out/classes/
"$1/jar" cf out/chestpack-fenix-1.1.0.jar -C out/classes . src
