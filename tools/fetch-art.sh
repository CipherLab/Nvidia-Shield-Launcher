#!/usr/bin/env bash
# Downloads the art picks in tools/art-picks.txt (SteamGridDB community uploads) into
# app/src/main/assets/art as JPEGs. Needs curl and ImageMagick (magick). The images are not
# in the repo; run this, then build.
#
# Each line of art-picks.txt: <package> <hero|capsule|wide> <url>
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/src/main/assets/art
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

while read -r pkg kind url; do
  [[ -z "$pkg" || "$pkg" == \#* ]] && continue
  name=$pkg; [[ "$kind" != hero ]] && name="$pkg.$kind"
  src="$tmp/$name.${url##*.}"
  curl -sSfL -A "Nvidia-Shield-Launcher art fetch" -o "$src" "$url"
  magick "$src" -background black -alpha remove -alpha off -resize '1920x>' -strip -quality 86 "$out/$name.jpg"
  echo "$out/$name.jpg"
done < tools/art-picks.txt
