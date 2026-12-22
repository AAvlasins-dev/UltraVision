package lv.ultravision.camera;
import java.util.Random;
public class FusionTest {
 static int w=960,h=720;
 static int scene(int x,int y){
  int value=55+Math.floorMod(x/39*13+y/37*53+(x/39)*(y/37)*7,118);
  return value;
 }
 static class TestFrame implements Fusion.Raster{
  int[] data=new int[w*h];
  TestFrame(int seed,int dx,int dy){
   Random r=new Random(seed);
   for(int y=0;y<h;y++)for(int x=0;x<w;x++){
    int p=scene(x-dx,y-dy)+r.nextInt(21)-10;
    data[y*w+x]=0xff000000|p*65793;
   }
  }
  public int width(){return w;}
  public int height(){return h;}
  public void read(int y,int[] row){System.arraycopy(data,w*y,row,0,w);}
  public void write(int y,int[] row){System.arraycopy(row,0,data,w*y,w);}
  double rmse(){
   double total=0;
   for(int y=0;y<h;y++)for(int x=0;x<w;x++){int d=(data[y*w+x]&255)-scene(x,y);total+=d*d;}
   return Math.sqrt(total/data.length);
  }
  void box(int off){
   for(int y=190;y<265;y++)for(int x=off;x<off+65;x++)data[y*w+x]=0xfffc190a;
  }
 }
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  if(args.length>0){w=4080;h=3060;}
  TestFrame a=new TestFrame(1,0,0),b=new TestFrame(2,13,-9),c=new TestFrame(3,-11,6);
  double before=a.rmse();Fusion.Report r=Fusion.run(a,b,c,400);
  System.out.printf("%dx%d: (%d,%d) (%d,%d), %.3f -> %.3f RMSE, %d%% coverage%n",w,h,r.shifts[0].x,r.shifts[0].y,r.shifts[1].x,r.shifts[1].y,before,a.rmse(),r.coverage);
  check(r.used==3&&a.rmse()<before*.8&&r.shifts[0].x==13&&r.shifts[0].y==-9&&r.shifts[1].x==-11&&r.shifts[1].y==6);
  w=960;h=720;a=new TestFrame(10,0,0);b=new TestFrame(11,0,0);c=new TestFrame(12,0,0);
  a.box(200);b.box(340);c.box(480);r=Fusion.run(a,b,c,400);
  check(r.used==3);
  for(int y=190;y<265;y++)for(int x=200;x<265;x++){
   check(a.data[w*y+x]==0xfffc190a);
   check((a.data[w*y+x+140]&255)>30&&(a.data[w*y+x+280]&255)>30);
  }
  java.util.Arrays.fill(b.data,0xffffffff);
  int[] copy=a.data.clone();
  check(Fusion.run(a,b,null,100).used==1&&java.util.Arrays.equals(a.data,copy));
  check(Fusion.run(a,null,new TestFrame(99,0,0),100).used==2);
  System.out.println("Moving object, bad exposure rejection, missing frame OK");
 }
}
