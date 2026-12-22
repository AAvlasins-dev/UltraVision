set -eu
java -jar ecj.jar -proc:none -1.8 -d checks InstrumentTest.java Instruments.java Darkroom.java DialMath.java DialTest.java Fusion.java FusionTest.java Grade.java Palette.java GradeTest.java
java -cp checks lv.ultravision.camera.GradeTest
java -cp checks lv.ultravision.camera.FusionTest
java -Xmx360m -cp checks lv.ultravision.camera.FusionTest full
java -cp checks lv.ultravision.camera.DialTest
java -cp checks lv.ultravision.camera.InstrumentTest
