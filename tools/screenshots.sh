#!/usr/bin/env bash
# Draw the Immersive look's screens to PNG on this machine: no device, no emulator, no network.
#
#   tools/screenshots.sh              render every screen and list the PNGs
#   tools/screenshots.sh --metrics    the same, then measure each PNG with screenshot-metrics.py
#   tools/screenshots.sh --all        rebuild everything first, not only the screens
#
# The tests are ui/harness/ScreenshotsTest.kt (Robolectric draws, Roborazzi writes the PNGs).
# Images land in base/app/build/screenshots/. Needs the Android SDK, as any build does: set
# ANDROID_HOME (default /workspace/android-sdk) or base/local.properties with sdk.dir.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BASE="$ROOT/base"
OUT="$BASE/app/build/screenshots"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/workspace/android-sdk}}"

metrics=0
gradle_args=()
for arg in "$@"; do
    case "$arg" in
        --metrics) metrics=1 ;;
        --rerun) ;;
        --all) gradle_args+=(--rerun-tasks) ;;
        *) echo "unknown option: $arg (try --metrics or --all)" >&2; exit 2 ;;
    esac
done

if [[ ! -d "$SDK/platforms" ]]; then
    echo "Android SDK not found at $SDK: set ANDROID_HOME or add sdk.dir to base/local.properties" >&2
    exit 1
fi

echo "Rendering the Immersive screens (Robolectric + Roborazzi)…"
(
    cd "$BASE"
    # --rerun: always draw again, even when Gradle's last pass is still up to date.
    ANDROID_HOME="$SDK" ./gradlew --quiet --console=plain \
        :app:testDebugUnitTest --tests '*ScreenshotsTest*' --rerun "${gradle_args[@]}"
)

if [[ ! -d "$OUT" ]]; then
    echo "no screenshots at $OUT: the test run did not write any" >&2
    exit 1
fi

echo
echo "Screenshots in ${OUT#"$ROOT"/}:"
python3 - "$OUT" <<'PY'
import os
import sys

try:
    from PIL import Image
except ImportError:  # Pillow is not required just to list what was written.
    Image = None

folder = sys.argv[1]
for name in sorted(f for f in os.listdir(folder) if f.endswith(".png")):
    path = os.path.join(folder, name)
    size = os.path.getsize(path)
    pixels = ""
    if Image is not None:
        with Image.open(path) as image:
            pixels = f"{image.size[0]}×{image.size[1]} px"
    print(f"  {path}  {size / 1024:.0f} KiB  {pixels}".rstrip())
PY

if [[ "$metrics" == 1 ]]; then
    echo
    python3 "$ROOT/tools/screenshot-metrics.py" "$OUT"/*.png
fi
