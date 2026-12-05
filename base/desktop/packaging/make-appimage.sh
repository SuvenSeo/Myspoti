#!/usr/bin/env bash
# Myspoti, GPL-3.0.
# One file for Linux: the app as jpackage builds it (`./gradlew :desktop:packageAppImage`, a
# folder), put in an AppDir and joined to AppImage's own runtime (github.com/AppImage/type2-runtime,
# file runtime-x86_64; give its path). Needs mksquashfs.
#
#   desktop/packaging/make-appimage.sh /path/to/runtime-x86_64 [version]
set -euo pipefail
runtime=${1:?the path of AppImage runtime-x86_64}
version=${2:-dev}
here=$(cd "$(dirname "$0")/.." && pwd)
app="$here/build/compose/binaries/main/app/myspoti"
[ -x "$app/bin/myspoti" ] || { echo "build it first: ./gradlew :desktop:packageAppImage" >&2; exit 1; }
out="$here/build/appimage"
dir="$out/AppDir"
rm -rf "$dir"; mkdir -p "$dir/opt"
cp -a "$app" "$dir/opt/myspoti"
cp "$here/icons/myspoti.png" "$dir/myspoti.png"
cp "$here/icons/myspoti.png" "$dir/.DirIcon"
cat > "$dir/myspoti.desktop" <<'EOF'
[Desktop Entry]
Type=Application
Name=Myspoti
Comment=Music player (from Myspoti)
Exec=myspoti %U
Icon=myspoti
Categories=AudioVideo;Audio;Player;
Terminal=false
StartupWMClass=app-myspoti-desktop-MainKt
EOF
cat > "$dir/AppRun" <<'EOF'
#!/bin/sh
here=$(dirname "$(readlink -f "$0")")
exec "$here/opt/myspoti/bin/myspoti" "$@"
EOF
chmod +x "$dir/AppRun"
image="$out/Myspoti-$version-x86_64.AppImage"
rm -f "$out/myspoti.squashfs" "$image"
mksquashfs "$dir" "$out/myspoti.squashfs" -root-owned -noappend -comp zstd -quiet
cat "$runtime" "$out/myspoti.squashfs" > "$image"
chmod +x "$image"
rm -f "$out/myspoti.squashfs"
echo "$image"
