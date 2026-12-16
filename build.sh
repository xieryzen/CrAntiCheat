#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p plugins build
version=$(awk -F"'" '/^version: /{print $2}' resources/plugin.yml)
[[ "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-(alpha|beta|rc)\.[1-9][0-9]*)?$ ]] || exit 2
if [[ -z "${API_CP:-}" ]]; then
  fetch() {
    if ! echo "$2  build/$1.jar" | sha256sum -c --status - 2>/dev/null; then
      curl --fail --silent --show-error --location --retry 3 --max-time 180 -A 'CrAntiCheat/1.2 (https://github.com/xieryzen/CrAntiCheat)' "$3" -o "build/$1.jar"
    fi
    echo "$2  build/$1.jar" | sha256sum -c -
  }
  paper=234a9b32098100c6fc116664d64e36ccdb58b5b649af0f80bcccb08b0255eaea
  fetch paper "$paper" "https://fill-data.papermc.io/v1/objects/$paper/paper-1.20.1-196.jar"
  fetch vanilla 3af73a9dc5a102e38147946360dd27d4d70bae7055bf91cf2151cd5d121b79e0 https://piston-data.mojang.com/v1/objects/84194a2f286ef7c14ed7ce0090dba59902951553/server.jar
  for dep in paper vanilla; do
    unzip -qo "build/$dep.jar" 'META-INF/libraries/*.jar' -d "build/$dep"
  done
  API_CP=$(find build/paper build/vanilla -type f -name '*.jar' | sort | paste -sd:)
fi
classes=$(mktemp -d build/classes.XXXXXX)
trap 'rm -rf "$classes"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -source 17 -target 17 -encoding UTF-8 -cp "$API_CP" -d "$classes" src/*.java test/*.java
java -cp "$classes:$API_CP" id.xiero.crac.CheckTest
rm "$classes/id/xiero/crac/"CheckTest*.class
python3 - "$classes" "$version" <<'PY'
import sys,zipfile,pathlib
with zipfile.ZipFile(f"plugins/CrAntiCheat-{sys.argv[2]}.jar",'w',8) as z:
 for base in [pathlib.Path(sys.argv[1]),pathlib.Path('resources')]:
  for f in sorted(base.rglob('*')):
   if f.is_file():
    info=zipfile.ZipInfo(f.relative_to(base).as_posix())
    z.writestr(info,f.read_bytes(),compress_type=8)
PY
sha256sum "plugins/CrAntiCheat-$version.jar" > SHA256SUMS
