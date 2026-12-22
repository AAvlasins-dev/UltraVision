set -eu
java -jar ecj.jar -proc:none -1.8 -d checks Check.java Grade.java Palette.java LiveCurve.java
for k in $(seq 0 15); do
 java -cp checks lv.ultravision.camera.LiveCurve $k > effect.sksl
 java -cp checks lv.ultravision.camera.Check $k > check.bin
 python check.py
done
