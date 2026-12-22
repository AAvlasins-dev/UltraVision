package lv.ultravision.camera;
public class DialTest {
 public static void main(String[] args){
  for(float start:new float[]{.6f,1,1.3f,2,3,5,8,10}){
   if(DialMath.turn(start,10)!=.6f||DialMath.turn(start,-10)!=10)throw new AssertionError();
   for(int i=6;i<=100;i++){
    float target=i/10f;
    if(Math.abs(DialMath.turn(start,-DialMath.angle(target,start))-target)>.00001)throw new AssertionError();
   }
   if(DialMath.turn(start,-.1)<start||DialMath.turn(start,.1)>start)throw new AssertionError();
  }
  System.out.println("760 dial positions, direction and bounds OK");
 }
}
