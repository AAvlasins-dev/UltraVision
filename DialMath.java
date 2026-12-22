package lv.ultravision.camera;
final class DialMath {
 static final double SCALE=1.10;
 static double angle(double mark,double zoom){return SCALE*Math.log(mark/zoom);}
 static float turn(float old,double radians){
  return (float)Math.min(10,Math.max(.6,old*Math.exp(-radians/SCALE)));
 }
}
