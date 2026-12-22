package lv.ultravision.camera;
class InstrumentTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Instruments m=new Instruments();
  m.gravity(new float[]{0,9.81f,0},1);check(!m.bubble&&m.aligned);
  m.gravity(new float[]{5,5,0},5000000000L);check(!m.aligned&&Math.abs(m.angle)>44);
  m.gravity(new float[]{0,0,-9},10000000000L);check(m.bubble&&m.aligned);
  m.gravity(new float[]{0,5.7f,8.2f},15000000000L);check(m.bubble&&!m.aligned);
  m.gravity(new float[]{0,9,0},20000000000L);check(!m.bubble&&m.aligned);
  int[] a=new int[96*128];java.util.Arrays.fill(a,0xff777777);m.meter(a);check(Math.abs(m.ev)<.02&&m.peak==a.length);
  java.util.Arrays.fill(a,0xffffffff);m.meter(a);check(m.ev< -2.4);
  java.util.Arrays.fill(a,0xff111111);m.meter(a);check(m.ev>4);
  int[] orig=a.clone();new Darkroom(Darkroom.zero).row(a,0,128);check(java.util.Arrays.equals(a,orig));
  new Darkroom(new int[]{70,50,80,30,50}).row(a,0,128);check(!java.util.Arrays.equals(a,orig));
  System.out.println("Level, bubble hysteresis, meter, histogram and darkroom OK");
 }
}
