#!/bin/sh
# Собирает Vexel.app из готового бинарника: package.sh <бинарник> <iPhoneOS|iPhoneSimulator> <куда>
set -eu
here=$(cd "$(dirname "$0")" && pwd)
app="$3/Vexel.app"
rm -rf "$app"
mkdir -p "$app/assets"
cp "$1" "$app/Vexel"
chmod +x "$app/Vexel"
for d in fonts lang icons; do cp -R "$here/../app/src/main/assets/$d" "$app/assets/$d"; done
cp "$here"/icon/*.png "$app/"
sed "s/@PLATFORM@/$2/" "$here/Info.plist" > "$app/Info.plist"
codesign --force --sign - "$app"
