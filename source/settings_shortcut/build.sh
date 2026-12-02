#!/usr/bin/env bash
# Compila "Ajustes Android". Necesita: JDK 17, android.jar (platform 28) y build-tools (d8, aapt2, zipalign, apksigner).
#   AJ=/ruta/android.jar BT=/ruta/build-tools ./build.sh
set -euo pipefail
cd "$(dirname "$0")"
: "${AJ:?ruta a android.jar}"; : "${BT:?ruta a build-tools}"
KS="${KS:-ks.jks}"   # keystore propio; si no existe se crea uno
rm -rf build && mkdir -p build/classes build/compiled
javac -encoding UTF-8 --release 8 -cp "$AJ" -d build/classes $(find src -name '*.java')
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --lib "$AJ" --min-api 24 --output build $(find build/classes -name '*.class')
"$BT/aapt2" compile --dir res -o build/res.zip   # --dir: anda igual en Linux y en Windows (Git Bash)
"$BT/aapt2" link -I "$AJ" --manifest AndroidManifest.xml build/res.zip -o build/base.apk --min-sdk-version 24 --target-sdk-version 27
(cd build && jar uf base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=AjustesAndroid" >/dev/null 2>&1
java -jar "$BT/lib/apksigner.jar" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --min-sdk-version 24 --out ajustes-android.apk build/aligned.apk
echo "listo: ajustes-android.apk"
