#!/usr/bin/env bash
# Copyright (C) 2026 Smart Klicker contributors
#
# This program is free software: you can redistribute it and/or modify
# it under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version.
#
# This program is distributed in the hope that it will be useful,
# but WITHOUT ANY WARRANTY; without even the implied warranty of
# MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
# GNU General Public License for more details.
#
# You should have received a copy of the GNU General Public License
# along with this program.  If not, see <http://www.gnu.org/licenses/>.

# Builds the touch logger and the touch player for the virtual phone, without Gradle: build_tools.sh <output folder>
set -euo pipefail

sources="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$1"
output="$(realpath "$1")"
tools="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -n 1)"
platform="$(ls -d "$ANDROID_HOME"/platforms/android-* | sort -V | tail -n 1)/android.jar"
work="$(mktemp -d)"
cd "$work"

mkdir classes
javac -source 11 -target 11 -Xlint:-options -cp "$platform" -d classes "$sources/TouchLogger.java"
"$tools/d8" --lib "$platform" --min-api 24 --output . $(find classes -name '*.class')
"$tools/aapt2" link -o unsigned.apk -I "$platform" --manifest "$sources/AndroidManifest.xml"
zip -q unsigned.apk classes.dex
"$tools/zipalign" 4 unsigned.apk aligned.apk
keytool -genkeypair -keystore key.jks -storetype PKCS12 -alias key -keyalg RSA -keysize 2048 -validity 100 \
  -storepass password -keypass password -dname "CN=Touch logger" 2> /dev/null
"$tools/apksigner" sign --ks key.jks --ks-pass pass:password --out "$output/touch_logger.apk" aligned.apk

"$ANDROID_NDK_LATEST_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/x86_64-linux-android24-clang" \
  -O2 -Wall -o "$output/touch_player" "$sources/touch_player.c"
