#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
mkdir -p build plugins
if [ -z "${API_CP:-}" ]; then
  API_CP=build/api.jar
  if [ ! -f "$API_CP" ]; then
    curl -fLsS https://hub.spigotmc.org/nexus/content/repositories/snapshots/org/spigotmc/spigot-api/1.20.1-R0.1-SNAPSHOT/spigot-api-1.20.1-R0.1-20230921.163938-66-shaded.jar -o "$API_CP"
  fi
  echo "465c8fce2efa60da5517c312dcc57c957908c608f23f92b14216caecc0e85713  $API_CP"|sha256sum -c -
fi
classes=$(mktemp -d build/classes.XXXXXX)
trap 'rm -rf "$classes"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -source 17 -target 17 -encoding UTF-8 -cp "$API_CP" -d "$classes" src/*.java test/*.java
java -cp "$classes:$API_CP" id.xiero.crac.CheckTest
rm "$classes/id/xiero/crac/"CheckTest*.class
python3 - "$classes" <<'PY'
import sys,zipfile,pathlib
with zipfile.ZipFile('plugins/CrAntiCheat-1.1.0.jar','w',8) as z:
 for base in [pathlib.Path(sys.argv[1]),pathlib.Path('resources')]:
  for f in sorted(base.rglob('*')):
   if f.is_file():
    info=zipfile.ZipInfo(f.relative_to(base).as_posix())
    z.writestr(info,f.read_bytes(),compress_type=8)
PY
sha256sum plugins/*.jar > SHA256SUMS
