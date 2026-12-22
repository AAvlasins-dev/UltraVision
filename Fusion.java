package lv.ultravision.camera;

// Independent of Android. Pixel coordinates refer to the first (anchor) frame.
final class Fusion {
 interface Raster {
  int width(); int height();
  void read(int y,int[] row);
  void write(int y,int[] row);
 }
 static final class Shift {
  final int x,y;
  final boolean valid;
  Shift(int x,int y,boolean ok){this.x=x;this.y=y;valid=ok;}
 }
 static final class Plane {
  final int w,h;
  final byte[] a;
  Plane(int w,int h){this.w=w;this.h=h;a=new byte[w*h];}
  Plane(Raster r){
   this(r.width(),r.height());int[] line=new int[w];
   for(int y=0;y<h;y++){
    r.read(y,line);
    for(int x=0;x<w;x++){int p=line[x];a[y*w+x]=(byte)((54*((p>>>16)&255)+183*((p>>>8)&255)+19*(p&255))>>8);}
   }
  }
  Plane half(){
   Plane p=new Plane(w/2,h/2);
   for(int y=0;y<p.h;y++)for(int x=0;x<p.w;x++){
    int j=2*(y*w+x);
    p.a[y*p.w+x]=(byte)(((a[j]&255)+(a[j+1]&255)+(a[j+w]&255)+(a[j+w+1]&255)+2)>>2);
   }
   return p;
  }
  double loss(Plane other,int dx,int dy){
   int margin=Math.min(80,Math.min(w,h)/5);
   if(Math.abs(dx)>=margin||Math.abs(dy)>=margin)return 999;
   int stride=Math.max(2,Math.min(w,h)/260),sum=0,n=0;
   int delta=dy*w+dx;
   for(int y=margin;y<h-margin;y+=stride){
    for(int x=margin+y%stride;x<w-margin;x+=stride){
     int i=y*w+x;
     sum+=Math.min(32,Math.abs((a[i]&255)-(other.a[i+delta]&255)));n++;
    }
   }
   return sum/(double)Math.max(1,n);
  }
 }
 static Plane[] pyramid(Raster r){
  Plane[] p=new Plane[4];p[0]=new Plane(r);
  for(int j=1;j<4;j++)p[j]=p[j-1].half();
  return p;
 }
 static Shift match(Plane[] a,Raster frame){
  Plane[] b=pyramid(frame);int dx=0,dy=0;
  for(int l=3;l>=0;l--){
   int x0=2*dx,y0=2*dy,rad=l==3?8:2;double best=Double.MAX_VALUE;
   for(int y=y0-rad;y<=y0+rad;y++)for(int x=x0-rad;x<=x0+rad;x++){
    double score=a[l].loss(b[l],x,y)+.003*(Math.abs(x)+Math.abs(y));
    if(score<best){best=score;dx=x;dy=y;}
   }
  }
  double err=a[0].loss(b[0],dx,dy);
  return new Shift(dx,dy,err<16&&a[2].loss(b[2],Math.round(dx/4f),Math.round(dy/4f))<10);
 }
 // Ignore strong differences, progressively taper smaller ones. Check chroma as well as luma.
 static int distance(int a,int b){
  return Math.max(Math.abs((a&255)-(b&255)),Math.max(Math.abs(((a>>8)&255)-((b>>8)&255)),Math.abs(((a>>16)&255)-((b>>16)&255))));
 }
 static int trust(int[] a,int[] b,int x,int j,int limit){
  if(j<1||j>=a.length-1||x<1||x>=a.length-1)return 0;
  int d=distance(a[x],b[j]);
  if(d>=limit)return 0;
  int near=distance(a[x-1],b[j-1])+distance(a[x+1],b[j+1]);
  int diff=Math.max(d,(near+2*d)/4);
  return Math.min(256,Math.max(0,(limit-diff)*512/limit));
 }
 static int combine(int a,int b,int c,int u,int v){
  int n=256+u+v;
  int p=0xff000000;
  for(int k=0;k<=16;k+=8){
   int channel=(((a>>>k)&255)*256+((b>>>k)&255)*u+((c>>>k)&255)*v+n/2)/n;
   p|=channel<<k;
  }
  return p;
 }
 static final class Report {
  Shift[] shifts=new Shift[2];int used=1,coverage;
 }
 static Report run(Raster ref,Raster b,Raster c,int iso){
  Report result=new Report();
  int w=ref.width(),h=ref.height();
  if(w<160||h<160)throw new IllegalArgumentException("Small image");
  Plane[] base=pyramid(ref);
  Raster[] extras={b,c};int[][] rows=new int[2][w];int[] a=new int[w],out=new int[w];
  for(int k=0;k<2;k++){
   Raster f=extras[k];
   Shift t=f!=null&&f.width()==w&&f.height()==h?match(base,f):new Shift(0,0,false);
   result.shifts[k]=t;if(t.valid)result.used++;
  }
  if(result.used==1)return result;
  int limit=Math.min(46,20+(int)Math.sqrt(Math.max(0,iso)*.32));
  long merged=0;
  int[] offsets=new int[2];
  for(int y=0;y<h;y++){
   for(int k=0;k<2;k++){
    Shift t=result.shifts[k];int yy=y+t.y;
    offsets[k]=-w;
    if(t.valid&&yy>=0&&yy<h){extras[k].read(yy,rows[k]);offsets[k]=t.x;}
   }
   ref.read(y,a);
   for(int x=0;x<w;x++){
    int j=x+offsets[0],i=x+offsets[1];
    int u=trust(a,rows[0],x,j,limit),v=trust(a,rows[1],x,i,limit);
    if(u+v==0){out[x]=a[x];continue;}
    merged++;
    out[x]=combine(a[x],u>0?rows[0][j]:0,v>0?rows[1][i]:0,u,v);
   }
   ref.write(y,out);
  }
  result.coverage=(int)(100L*merged/(w*h));
  return result;
 }
}
