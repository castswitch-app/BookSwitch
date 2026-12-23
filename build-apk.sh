#!/bin/bash
set -e; cd "$(dirname "$0")"
export JAVA_HOME="$PWD/tools/$(ls tools | grep '^jdk-17' | head -1)"; export PATH="$JAVA_HOME/bin:$PATH"
BT=tools/sdk/build-tools/34.0.0; PLAT=tools/sdk/platforms/android-34/android.jar
VER=1.7.0; CODE=17
rm -rf build; mkdir -p build/gen build/classes build/dex
$BT/aapt2 compile --dir app/src/main/res -o build/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $PLAT --manifest app/src/main/AndroidManifest.xml --java build/gen build/res.zip --min-sdk-version 26 --target-sdk-version 34 --version-code $CODE --version-name $VER
find app/src/main/java build/gen -name '*.java' > build/sources.txt
$JAVA_HOME/bin/javac -encoding UTF-8 -source 17 -target 17 -classpath "$PLAT" -d build/classes @build/sources.txt
$BT/d8 --min-api 26 --lib $PLAT --output build/dex $(find build/classes -name '*.class')
cd build/dex && zip -q ../unsigned.apk classes*.dex && cd ../..
if [ ! -f ${KEYSTORE:-bookswitch.keystore} ]; then $JAVA_HOME/bin/keytool -genkeypair -keystore ${KEYSTORE:-bookswitch.keystore} -alias bookswitch -keyalg RSA -keysize 2048 -validity 10000 -storepass ${KEYSTORE_PASS:-change-me} -keypass ${KEYSTORE_PASS:-change-me} -dname "CN=BookSwitch, O=BookSwitch, C=GB"; fi
$BT/zipalign -f -p 16 build/unsigned.apk build/aligned.apk
$BT/apksigner sign --ks ${KEYSTORE:-bookswitch.keystore} --ks-pass pass:${KEYSTORE_PASS:-change-me} --key-pass pass:${KEYSTORE_PASS:-change-me} --out BookSwitch-v$VER.apk build/aligned.apk
echo "OK BookSwitch-v$VER.apk"
