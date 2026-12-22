package lv.ultravision.camera;
public class Check {
 public static void main(String[] args)throws Exception{
  int[] a=new int[65536],b=a.clone();java.util.Random r=new java.util.Random(42);
  java.io.DataOutputStream out=new java.io.DataOutputStream(new java.io.BufferedOutputStream(System.out));
  for(int j=0;j<a.length;j++){a[j]=r.nextInt()|0xff000000;out.writeInt(a[j]);}
  for(int n:new int[]{0,50,100}){Grade g=new Grade(args.length==0?4:Integer.parseInt(args[0]),n);int[][] rows=new int[256][256];for(int j=0;j<256;j++)System.arraycopy(a,256*j,rows[j],0,256);for(int j=0;j<256;j++){int[] dst=new int[256];g.line(rows[Math.max(0,j-1)],rows[j],rows[Math.min(255,j+1)],dst);System.arraycopy(dst,0,b,256*j,256);}for(int p:b)out.writeInt(p);}
  out.flush();
 }
}
