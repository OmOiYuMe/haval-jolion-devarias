#!/usr/bin/env bash
# Compila Jolion 5 GHz. Necesita: JDK 17, android.jar (platform 28) y build-tools (d8, aapt2, zipalign, apksigner).
#   AJ=/ruta/android.jar BT=/ruta/build-tools ./build.sh
set -euo pipefail
cd "$(dirname "$0")"
: "${AJ:?ruta a android.jar}"; : "${BT:?ruta a build-tools}"
rm -rf build && mkdir -p build/classes build/cf build/assets
# 1) CountryFix -> assets/countryfix.dex (corre con root vía app_process)
javac -encoding UTF-8 --release 8 -cp "$AJ" -d build/cf CountryFix.java
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --lib "$AJ" --min-api 24 --output build/cf build/cf/*.class
mv build/cf/classes.dex build/assets/countryfix.dex
# 2) la app
javac -encoding UTF-8 --release 8 -cp "$AJ" -d build/classes $(find src -name '*.java')
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --lib "$AJ" --min-api 24 --output build $(find build/classes -name '*.class')
"$BT/aapt2" link -I "$AJ" --manifest AndroidManifest.xml -A build/assets -o build/base.apk --min-sdk-version 24 --target-sdk-version 27
(cd build && jar uf base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
[ -f ks.jks ] || keytool -genkeypair -keystore ks.jks -storepass android -keypass android -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Jolion5G" >/dev/null 2>&1
java -jar "$BT/lib/apksigner.jar" sign --ks ks.jks --ks-pass pass:android --key-pass pass:android --min-sdk-version 24 --out jolion5g.apk build/aligned.apk
echo "listo: jolion5g.apk"
