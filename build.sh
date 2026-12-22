set -eu
b=${BUILD_TOOLS:-android-15}
jar=${ANDROID_JAR:-android-35/android.jar}
mkdir -p classes dex
java -jar ecj.jar -proc:none -1.8 -encoding UTF-8 -bootclasspath "$jar:$b/core-lambda-stubs.jar" -d classes Instruments.java Guide.java Console.java Darkroom.java Lens.java Studio.java Grade.java Palette.java Fusion.java StackIO.java LiveCurve.java LiveSave.java ZoomDial.java DialMath.java
"$b/d8" --min-api 31 --lib "$jar" --output dex classes/lv/ultravision/camera/*.class
"$b/aapt2" compile --dir res -o compiled.zip
"$b/aapt2" link -A assets -I "$jar" --manifest AndroidManifest.xml -o base.apk compiled.zip
zip -jq base.apk dex/classes.dex
"$b/zipalign" -f 4 base.apk aligned.apk
if ! test -f local.p12; then
umask 077
openssl rand -hex 20 > password
keytool -genkeypair -keystore local.p12 -alias ultra -storepass "$(cat password)" -keyalg RSA -keysize 3072 -validity 5000 -dname "CN=UltraVision Local Test"
fi
"$b/apksigner" sign --ks local.p12 --ks-pass file:password --out UltraVisionCamera.apk aligned.apk
"$b/apksigner" verify --verbose UltraVisionCamera.apk
"$b/aapt" dump permissions UltraVisionCamera.apk
