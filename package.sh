#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bash build.sh | tee build-output.log
grep '^PASS ' build-output.log > TESTS.txt
sha256sum -c SHA256SUMS
version=$(awk -F"'" '/^version: /{print $2}' resources/plugin.yml)
name="CrAntiCheat-$version"
mkdir -p dist
cp "plugins/$name.jar" dist/
awk -v v="$version" '/^## /{if (found)exit; found=($2==v);next} found{print}' CHANGELOG.md > dist/notes.md
grep -q '[^[:space:]]' dist/notes.md || { echo "Missing changelog for $version"; exit 1; }
printf '\n**Instalasi** — unduh JAR saja, ganti versi lama saat server mati, lalu restart. ZIP mencakup source dan pengujian.\n' >> dist/notes.md
if [[ "$version" == *-* ]]; then echo 'Prarilis untuk server uji. Belum diuji pada server aktif.' >> dist/notes.md; fi
rm -f "dist/$name.zip"
zip -q -r "dist/$name.zip" "plugins/$name.jar" src test resources README.md CHANGELOG.md build.sh package.sh TESTS.txt SHA256SUMS
unzip -tq "dist/$name.zip"
(cd dist && sha256sum "$name.jar" "$name.zip" > SHA256SUMS.txt && sha256sum -c SHA256SUMS.txt)
