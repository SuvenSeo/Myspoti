#!/usr/bin/env bash
# Myspoti, GPL-3.0.
# The portable Windows x64 app, made on Linux: a zip with the app's jars (Compose and Skiko
# natives of Windows), a Java runtime for Windows and Myspoti.exe, jpackage's own launcher
# (jpackageapplauncherw.exe from the same JDK, no console window) with the app's icon and its
# app\Myspoti.cfg, as jpackage lays an app out on Windows.
# The runtime is jlinked from the jmods of a Temurin JDK for Windows (adoptium.net) of the same
# major version as the JDK that links, checked against the SHA-256 Adoptium publishes.
#
#   desktop/packaging/make-windows.sh <version>      e.g. 2.4.0-beta.future27
#
# Needs: bash, curl, unzip, zip, python3, and a JDK 17 with jlink (JLINK_JDK, default
# /usr/lib/jvm/java-17-openjdk-amd64 else JAVA_HOME). Environment:
#   MYSPOTI_WINDOWS_WORK  where the JDK for Windows is downloaded and the zip staged
#                           (default ~/.cache/myspoti-windows)
#   OUT_DIR                 where the zip goes (default ~/Myspoti-builds)
#   MYSPOTI_WINDOWS_JDK_ZIP  a JDK zip for Windows already downloaded (its SHA-256 is still checked)
#   GRADLE_OFFLINE=1        never go online for the Gradle dependencies (default: offline first, then online)
set -euo pipefail
version=${1:?the version, e.g. 2.4.0-beta.future27}
here=$(cd "$(dirname "$0")" && pwd)           # desktop/packaging
desktop=$(dirname "$here")                    # desktop
base=$(dirname "$desktop")                    # the Gradle project
work=${MYSPOTI_WINDOWS_WORK:-$HOME/.cache/myspoti-windows}
out_dir=${OUT_DIR:-$HOME/Myspoti-builds}
jdk=${JLINK_JDK:-}
[ -n "$jdk" ] || { [ -x /usr/lib/jvm/java-17-openjdk-amd64/bin/jlink ] && jdk=/usr/lib/jvm/java-17-openjdk-amd64 || jdk=${JAVA_HOME:-}; }
[ -x "$jdk/bin/jlink" ] || { echo "no jlink: give JLINK_JDK (a JDK 17)" >&2; exit 1; }
major=$("$jdk/bin/java" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.specification.version = //p')
numeric=$(printf '%s' "$version" | sed 's/-.*//')
printf '%s' "$numeric" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$' || { echo "version must start with x.y.z: $version" >&2; exit 1; }
# The modules the app loads: the same as nativeDistributions.modules in desktop/build.gradle.kts.
modules=java.base,java.desktop,java.logging,java.naming,java.net.http,java.xml,jdk.crypto.ec,jdk.httpserver,jdk.unsupported
name="Myspoti-$version-windows-x64"
mkdir -p "$work" "$out_dir"

# 1. The app's jars, with the natives of Windows x64.
cd "$base"
gradle_args=(:desktop:windowsAppLibs -PwindowsTarget "-PappVersionName=$version" --console=plain -q)
if [ "${GRADLE_OFFLINE:-}" = 1 ]; then ./gradlew --offline "${gradle_args[@]}"
else ./gradlew --offline "${gradle_args[@]}" 2>/dev/null || ./gradlew "${gradle_args[@]}"; fi
libs="$desktop/build/windows/app"
ls "$libs"/skiko-awt-runtime-windows-x64-*.jar >/dev/null
if ls "$libs" | grep -Eqi 'linux|macos'; then echo "natives of another system in $libs" >&2; exit 1; fi

# 2. A Temurin JDK for Windows x64 of the same major version, its SHA-256 checked.
meta=$(curl -fsSL "https://api.adoptium.net/v3/assets/latest/$major/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse")
read -r release url sum < <(printf '%s' "$meta" | python3 -I -c '
import json, sys
a = json.load(sys.stdin)[0]
print(a["release_name"], a["binary"]["package"]["link"], a["binary"]["package"]["checksum"])')
zipfile=${MYSPOTI_WINDOWS_JDK_ZIP:-$work/$(basename "$url")}
if [ ! -f "$zipfile" ]; then
  curl -fSL --silent --show-error --retry 3 -o "$zipfile.part" "$url" && mv "$zipfile.part" "$zipfile"
fi
echo "$sum  $zipfile" | sha256sum -c - >&2 || { echo "SHA-256 of $zipfile differs from the one adoptium.net publishes ($sum)" >&2; exit 1; }
echo "Windows JDK: $release; linking with $("$jdk/bin/java" -version 2>&1 | head -1)" >&2

jdkdir="$work/jdk-windows"
rm -rf "${jdkdir:?}"; mkdir -p "$jdkdir"
unzip -q "$zipfile" -d "$jdkdir"
jmods=$(echo "$jdkdir"/*/jmods)
[ -d "$jmods" ] || { echo "no jmods in the JDK for Windows" >&2; exit 1; }

# 3. The runtime for Windows, linked here.
stage="$work/stage"
rm -rf "${stage:?}"; mkdir -p "$stage/$name"
root="$stage/$name"
"$jdk/bin/jlink" --module-path "$jmods" --add-modules "$modules" --output "$root/runtime" \
  --strip-debug --no-header-files --no-man-pages --compress=2
[ -f "$root/runtime/bin/javaw.exe" ] || { echo "the runtime has no javaw.exe" >&2; exit 1; }

# 4. The app, its launcher, the scripts (CRLF, as Windows reads them), the icon, the licence.
mkdir -p "$root/app"
cp "$libs"/*.jar "$root/app/"
# Myspoti.exe: jpackage's launcher for windowed apps, from this JDK's jdk.jpackage module, with
# the icon added (set-exe-icon.py). It starts runtime\bin\server\jvm.dll with app\Myspoti.cfg.
launcher="$work/launcher"
rm -rf "${launcher:?}"; mkdir -p "$launcher"
"$jdk/bin/jmod" extract --dir "$launcher" "$jmods/jdk.jpackage.jmod"
template="$launcher/classes/jdk/jpackage/internal/resources/jpackageapplauncherw.exe"
[ -f "$template" ] || { echo "no jpackageapplauncherw.exe in the JDK for Windows" >&2; exit 1; }
python3 -I "$here/set-exe-icon.py" "$template" "$desktop/icons/myspoti.ico" "$root/Myspoti.exe"
{
  printf '[Application]\n'
  printf 'app.mainclass=app.myspoti.desktop.MainKt\n'
  ( cd "$root/app" && LC_ALL=C ls -1 *.jar ) | sed 's/^/app.classpath=$APPDIR\\/'
  printf '\n[JavaOptions]\n'
  for o in "-Djpackage.app-version=$numeric" -Xms128m -Xmx1g -XX:SoftMaxHeapSize=384m -XX:+UseZGC -Xss512k -Dfile.encoding=UTF-8; do
    printf 'java-options=%s\n' "$o"
  done
} | sed 's/$/\r/' > "$root/app/Myspoti.cfg"
for f in Myspoti.cmd Create-Shortcut.cmd README.txt; do
  sed -e "s/@APPVERSION@/$numeric/g" -e "s/@VERSION@/$version/g" -e 's/$/\r/' "$here/windows/$f" > "$root/$f"
done
cp "$desktop/icons/myspoti.ico" "$root/myspoti.ico"
cp "$base/../LICENSE" "$root/LICENSE.txt"
[ ! -f "$base/../THIRD_PARTY_NOTICES.md" ] || cp "$base/../THIRD_PARTY_NOTICES.md" "$root/THIRD_PARTY_NOTICES.md"

# 5. The zip, the same bytes for the same files (fixed dates and order).
stamp=${SOURCE_DATE_EPOCH:-$(git -C "$base" log -1 --format=%ct 2>/dev/null || date +%s)}
find "$stage" -exec touch -h -d "@$stamp" {} +
zipout="$out_dir/$name.zip"
rm -f "$zipout"
( cd "$stage" && find "$name" -type f -o -type l | LC_ALL=C sort | zip -q -X -9 "$zipout" -@ )
unzip -tq "$zipout" >&2
echo "$zipout"
