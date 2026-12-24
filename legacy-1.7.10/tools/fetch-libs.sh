#!/bin/sh
# Extracts the exact compile/runtime mods from the Forbidden Series pack (TEOF-7.3) into libs/.
# Usage: tools/fetch-libs.sh <Immersive Engineering jar> [path/to/TEOF-7.3-FIX-MANUAL.zip]
# The Immersive Engineering in that pack is too old: build the 1.7.10-backport branch of Akashiic/ImmersiveEngineering
# (gradlew build) and give the jar without "dev" or "sources" in its name.
set -e
IE_JAR="$(realpath "${1:?which Immersive Engineering jar?}")"
PACK="${2:+$(realpath "$2")}"
cd "$(dirname "$0")/.."
ZIP="${PACK:-build/TEOF-7.3-FIX-MANUAL.zip}"
if [ ! -f "$ZIP" ]; then
  mkdir -p build
  curl -L -o "$ZIP" https://github.com/Akashiic/Technic-Forbidden/releases/download/TEOF-7.3/TEOF-7.3-FIX-MANUAL.zip
fi
mkdir -p libs build/pack
unzip -o -q -j "$ZIP" \
  '.minecraft/mods/NotEnoughItems-2.9.17-GTNH.jar' \
  '.minecraft/mods/CodeChickenCore-1.5.2.jar' \
  '.minecraft/mods/CoFHCore-*3.1.4-329.jar' \
  '.minecraft/mods/CoFHLib-*1.2.1-185.jar' \
  '.minecraft/mods/CraftTweaker-5ea8b73.jar' -d build/pack
cp "$IE_JAR" libs/ImmersiveEngineering-auto-workbench-test-1-r3.jar
cp build/pack/NotEnoughItems-2.9.17-GTNH.jar \
   build/pack/CodeChickenCore-1.5.2.jar build/pack/CraftTweaker-5ea8b73.jar libs/
cp "build/pack/CoFHCore-[1.7.10]3.1.4-329.jar" libs/CoFHCore-3.1.4-329.jar
cp "build/pack/CoFHLib-[1.7.10]1.2.1-185.jar" libs/CoFHLib-1.2.1-185.jar
ls -l libs
