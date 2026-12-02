#!/usr/bin/env bash
# Builds SetLayout.java into a dex, pushes it and runs it on the device as the
# adb shell user. Arguments are passed through, e.g.:
#   tools/setlayout.sh list
#   tools/setlayout.sh set gpio-keys side_buttons
# Overridable: ANDROID_SDK, BUILD_TOOLS, PLATFORM.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
sdk="${ANDROID_SDK:-$HOME/Android/Sdk}"
bt="$sdk/build-tools/${BUILD_TOOLS:-36.1.0}"
jar="$sdk/platforms/${PLATFORM:-android-36}/android.jar"
out="$here/../build/setlayout"

if ! command -v javac >/dev/null; then
    PATH="$(dirname "$(readlink -f "$(command -v java)")"):$PATH"
fi

mkdir -p "$out/classes"
javac --release 8 -nowarn -cp "$jar" -d "$out/classes" "$here/SetLayout.java"
"$bt/d8" --min-api 21 --lib "$jar" --output "$out" "$out/classes/SetLayout.class"
adb push -q "$out/classes.dex" /data/local/tmp/setlayout.dex
args=""
for a in "$@"; do args+=" '${a//\'/\'\\\'\'}'"; done
adb shell "CLASSPATH=/data/local/tmp/setlayout.dex app_process /system/bin SetLayout$args"
