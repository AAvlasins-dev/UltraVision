package lv.ultravision.camera;
import java.util.*;
public class GradeTest{
 public static void main(String[] args){
  Random rand=new Random(93);int[] a=new int[4080],b=a.clone(),c=a.clone(),out=a.clone();
  for(int[] row:new int[][]{a,b,c})for(int x=0;x<a.length;x++)row[x]=rand.nextInt()|0xff000000;
  Set<Integer> codes=new HashSet<>();
  for(int k=0;k<Grade.names.length;k++){
   new Grade(k,0).line(a,b,c,out);if(!Arrays.equals(out,b))throw new AssertionError();
   Grade g=new Grade(k,100);g.line(a,b,c,out);codes.add(Arrays.hashCode(out));
   if(k<5)for(int color:new int[]{0xff000000,0xffffffff}){int[] p={color};g.line(p,p,p,out);if(out[0]!=(k!=4?color:(color==0xff000000?0xff2d212e:0xffececec)))throw new AssertionError();}
   for(int i=0;i<3060;i++)g.line(a,b,c,out);
   for(int v:out)if((v>>>24)!=255)throw new AssertionError();
  }
  if(codes.size()!=Grade.names.length)throw new AssertionError();
  System.out.println("16 distinct profiles; zero strength, endpoints, opacity, 4080x3060 loops OK");
 }
}
