package lv.ultravision.camera;

// Input: nine luma knots, chroma scale, then RGB offsets for shadows,
// highlights, blue, foliage, amber, crimson. All in 8-bit sRGB units.
final class Palette {
 static final float[][] data={
  {3,32,68,103,136,168,200,231,255,1.10f, 0,0,1, 0,0,0, -89,-37,-6, -6,30,-21, 0,0,0, 0,0,0},
  {1,26,72,126,170,200,224,242,253,1.26f, -7,3,7, 5,3,-9, -4,3,0, -14,9,-14, 14,3,-6, 21,-7,-5},
  {14,23,39,77,142,189,218,237,251,0.96f, 2,-4,19, 10,2,-14, -4,-3,1, -8,-23,-10, 17,3,-4, 34,-13,-10},
  {5,9,24,65,112,159,200,231,252,1.08f, 13,-6,5, 6,-2,-2, 36,3,-6, 5,-8,0, 19,-14,5, 13,-5,2},
  {4,22,44,68,94,127,161,205,249,1.11f, -2,1,5, -3,1,4, -19,6,9, -3,1,-1, 6,1,-5, 0,0,0},
  {10,42,82,117,145,173,198,219,245,0.84f, 0,2,6, -9,-1,3, -17,5,21, -1,2,3, -7,0,11, -3,0,2},
  {4,36,72,100,121,139,158,186,225,1.11f, 0,0,4, 0,-3,8, -9,-12,-1, 4,12,-6, 9,3,-4, 5,1,2},
  {35,59,86,114,144,174,197,213,225,0.83f, 9,-3,12, 4,1,2, 0,0,5, -5,4,2, 3,0,0, 1,0,0},
  {1,13,39,73,112,154,192,226,252,1.04f, 2,-1,-3, 5,1,-5, -7,0,-1, 10,0,-13, 14,3,-9, 3,0,-1},
  {1,23,54,94,132,170,203,233,255,1.20f, -2,0,4, 2,1,-1, -39,-16,1, 7,13,-8, 8,4,0, 0,0,0},
  {12,38,70,95,119,145,173,204,238,0.91f, 3,0,8, 9,0,-4, -10,-11,-5, -2,-1,1, 17,5,1, 5,1,3}
 };
 final float[] d;
 final float[] tone=new float[256];
 Palette(int index){
  d=data[index-5];
  for(int l=0;l<256;l++){
   int j=l/32;
   tone[l]=d[j]+(d[j+1]-d[j])*(l%32)/(j==7?31f:32f);
  }
 }
 static float sat(float a){return Math.max(0,Math.min(1,a));}
 int pixel(int r,int g,int b,int l,float amount){
  float t=l/255f,s=(1-t)*(1-t),h=t*t,m=4*t*(1-t);
  float blue=m*sat((b-r)/48f)*sat((b-g)/22f);
  float leaf=m*sat((g-b)/30f)*sat((g-r+26)/35f);
  float amber=m*sat((r-b)/55f)*sat((g-b)/27f);
  float red=m*sat((r-g)/74f)*sat((b-g+36)/40f);
  int result=0xff000000;
  for(int k=0;k<3;k++){
   float c=k==0?r:k==1?g:b;
   float v=tone[l]+(c-l)*d[9]+s*d[10+k]+h*d[13+k]+blue*d[16+k]+leaf*d[19+k]+amber*d[22+k]+red*d[25+k];
   result|=Grade.clip(c+amount*(Math.max(0,Math.min(255,v))-c))<<(16-8*k);
  }
  return result;
 }
 String vec(int i){return "float3("+d[i]+","+d[i+1]+","+d[i+2]+")";}
 String shader(){
  StringBuilder sb=new StringBuilder("uniform shader camera; uniform float strength;float unitRange(float x){return clamp(x,0.0,1.0);}"+
   "half4 main(float2 pos){float4 p=float4(camera.eval(pos));if(p.a<0.001)return half4(0.0);"+
   "float3 c=255.0*p.rgb/p.a;float l=floor((dot(c,float3(54.0,183.0,19.0))+128.0)/256.0);float y="+d[0]+";");
  for(int j=0;j<8;j++)sb.append("y+=("+ (d[j+1]-d[j]) +")*unitRange((l-"+(j*32)+".0)/"+(j==7?31:32)+".0);");
  return sb+"float t=l/255.0;float m=4.0*t*(1.0-t);"+
   "float3 v=y+(c-l)*"+d[9]+"+(1.0-t)*(1.0-t)*"+vec(10)+"+t*t*"+vec(13)+
   "+m*unitRange((c.b-c.r)/48.0)*unitRange((c.b-c.g)/22.0)*"+vec(16)+
   "+m*unitRange((c.g-c.b)/30.0)*unitRange((c.g-c.r+26.0)/35.0)*"+vec(19)+
   "+m*unitRange((c.r-c.b)/55.0)*unitRange((c.g-c.b)/27.0)*"+vec(22)+
   "+m*unitRange((c.r-c.g)/74.0)*unitRange((c.b-c.g+36.0)/40.0)*"+vec(25)+";"+
   "return half4(mix(c,clamp(v,0.0,255.0),strength)*(p.a/255.0),p.a);}";
 }
}
