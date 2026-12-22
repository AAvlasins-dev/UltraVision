package lv.ultravision.camera;

// Generate the GPU curve from the same 17 knots used for JPEG export.
final class LiveCurve {
 static String source(int k){
  if(k>=5)return new Palette(k).shader();
  if(k==4)return source();
  Grade g=new Grade(k,100);
  String tone=new String[]{"4.0+13.0*(0.5-x)","4.0+6.0*(0.5-x)","18.0*(x-0.5)","9.0*(x-0.5)"}[k];
  return "uniform shader camera; uniform float strength;"+
   "float luma(float3 c){return floor((dot(c,float3(54.0,183.0,19.0))+128.0)/256.0);}"+
   "float adjacent(float2 xy){return luma(float3(camera.eval(xy).rgb)*255.0);}"+
   "half4 main(float2 pos){float4 p=float4(camera.eval(pos));if(p.a<0.001)return half4(0.0);"+
   "float3 c=p.rgb*255.0/p.a;float l=luma(c);float x=l/255.0;float m=4.0*x*(1.0-x);"+
   "float sat="+g.vivid+"*(1.0-(max(c.r,max(c.g,c.b))-min(c.r,min(c.g,c.b)))/255.0);"+
   "float e=l-0.25*(adjacent(pos+float2(1,0))+adjacent(pos-float2(1,0))+adjacent(pos+float2(0,1))+adjacent(pos-float2(0,1)));"+
   "float mag=abs(e);float d=m*("+tone+")+"+g.detail+"*sign(e)*clamp(mag-3.0,0.0,10.0)*max(0.0,1.0-mag/75.0)*min(1.0,l/65.0);"+
   "float t=m*"+new float[]{1.9f,8,0,0}[k]+";float3 v=c+strength*(float3(d+t,d,d-t)+sat*(c-l));"+
   "return half4(clamp(v/255.0,0.0,1.0)*p.a,p.a);}";
 }
 static String source(){
  int[][] a=Grade.anchors;
  StringBuilder s=new StringBuilder("uniform shader camera; uniform float strength;\n"+
   "half4 main(float2 pos){ float4 p=float4(camera.eval(pos)); if(p.a<0.001) return half4(0.0);"+
   "float3 c=clamp(p.rgb/p.a,0.0,1.0)*255.0; float3 v=float3("+a[0][0]+".0,"+a[1][0]+".0,"+a[2][0]+".0);\n");
  for(int j=0;j<16;j++){
   s.append("v+=float3(");
   for(int k=0;k<3;k++)s.append(k==0?"":",").append(a[k][j+1]-a[k][j]).append(".0");
   s.append(")*clamp((c-").append(16*j).append(".0)/").append(j==15?15:16).append(".0,0.0,1.0);\n");
  }
  return s+"float lum=floor((dot(c,float3(54.0,183.0,19.0))+128.0)/256.0);"+
   "float mid=clamp((lum-50.0)/100.0,0.0,1.0);"+
   "float chroma=max(c.r,max(c.g,c.b))-min(c.r,min(c.g,c.b));"+
   "float gray=dot(v,float3(0.25,0.5,0.25));"+
   "v=mix(v,float3(gray),0.84*mid*clamp(1.0-chroma/52.0,0.0,1.0));"+
   "v+=float3(0.0,3.0,7.0)*mid*clamp((c.r-c.b)/95.0,0.0,1.0);"+
   "return half4(mix(c,v,strength)*(p.a/255.0),p.a);}";
 }
 public static void main(String[] args){System.out.println(source(args.length>0?Integer.parseInt(args[0]):4));}
}
