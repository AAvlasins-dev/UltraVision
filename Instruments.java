package lv.ultravision.camera;
// Modified 2026-12-22. Java ports, see assets/NOTICE.txt. GPL-3.0-only combined work.
final class Instruments {
 // Photon Camera LevelIndicatorState.kt (Apache-2.0)
 double x,y,z,angle,bx,by;
 boolean bubble,aligned;
 long previous;
 void gravity(float[] v,long time){
  if(v.length<3||!Float.isFinite(v[0]+v[1]+v[2]))return;
  if(Math.hypot(Math.hypot(v[0],v[1]),v[2])<.001){previous=0;return;}
  if(time<=previous)return;
  double a=previous==0?1:1-Math.exp(-(time-previous)/150000000.0);
  previous=time;x+=a*(v[0]-x);y+=a*(v[1]-y);z+=a*(v[2]-z);
  double planar=Math.hypot(x,y),tilt=Math.toDegrees(Math.atan2(planar,Math.abs(z)));
  bubble=bubble?tilt<40:tilt<=30;
  double raw=Math.toDegrees(Math.atan2(x,y));
  angle=raw-90*Math.rint(raw/90);aligned=bubble?tilt<1:Math.abs(angle)<3;
  double f=planar==0?0:Math.min(1,tilt/40)/planar;bx=x*f;by=-y*f;
 }
 // FILCamera PreviewMeter.kt (GPL-3.0-only), CPU reduction on a 96 × 128 preview.
 final float[] linear=new float[256],weight=new float[96*128];
 final int[] histogram=new int[64];
 double total,ev;
 int peak;
 Instruments(){
  for(int i=0;i<256;i++){double c=i/255.;linear[i]=(float)(c<.04045?c/12.92:Math.pow((c+.055)/1.055,2.4));}
  for(int i=0;i<weight.length;i++){
   double a=(i%96-48)/128.,b=(i/96-64)/128.;
   weight[i]=(float)Math.exp(-(a*a+b*b)/.08);total+=weight[i];
  }
 }
 void meter(int[] rgb){
  java.util.Arrays.fill(histogram,0);peak=1;double sum=0;
  for(int i=0;i<weight.length;i++){
   int c=rgb[i],r=c>>16&255,g=c>>8&255,b=c&255;
   sum+=weight[i]*(.21348993*linear[r]+.71272146*linear[g]+.07381137*linear[b]);
   peak=Math.max(peak,++histogram[(54*r+183*g+19*b)>>10]);
  }
  double mean=sum/total;ev=mean<=1e-8?0:Math.log(.184/mean)/Math.log(2);
 }
}
