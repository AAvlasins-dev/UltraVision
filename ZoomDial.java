package lv.ultravision.camera;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Locale;

final class ZoomDial extends View{
 interface Listener {void changed(float z);}
 final Listener listener;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 final float unit;
 final int gold=0xffffd15a;
 final float[] presets={.6f,1,2,3,5,10};
 final float[] labels={.6f,.8f,1,1.5f,2,3,4,5,7,10};
 float zoom=1,cx,cy,radius,downX,downY;
 double prev;
 int last,slop;
 boolean moving,held;
 String text="1×";
 ZoomDial(Context context,Listener l){
  super(context);listener=l;unit=getResources().getDisplayMetrics().density;
  p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  slop=ViewConfiguration.get(context).getScaledTouchSlop();setClickable(true);
  setContentDescription("Зум. Веди влево, чтобы увеличить, вправо, чтобы уменьшить.");
 }
 static String fmt(float n){
  int tenth=Math.round(n*10);
  return (tenth%10==0?Integer.toString(tenth/10):String.format(Locale.US,"%.1f",tenth/10f).replace('.',','))+"×";
 }
 protected void onSizeChanged(int w,int h,int oldW,int oldH){
  cx=w/2f;radius=w*.72f;cy=radius+unit*16;
 }
 int nearest(float z){
  for(int i=0;i<presets.length;i++)if(Math.abs(Math.log(z/presets[i]))<.025)return i;
  return -1;
 }
 void set(float z){
  if(zoom==z)return;
  zoom=z;text=fmt(z);int k=nearest(z);
  if(k>=0&&last!=k)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
  last=k;invalidate();listener.changed(z);
 }
 void mark(Canvas c,float n,boolean major){
  double a=DialMath.angle(n,zoom);
  if(Math.abs(a)>1.05)return;
  c.save();c.rotate((float)Math.toDegrees(a),cx,cy);
  float top=cy-radius+unit*5;
  p.setColor(major?Color.WHITE:0x88ffffff);p.setStrokeWidth(unit*(major?1.7f:.8f));
  c.drawLine(cx,top,cx,top+(major?13:7)*unit,p);
  if(major){p.setTextSize(12*unit);c.drawText(fmt(n),cx,top+29*unit,p);}
  c.restore();
 }
 protected void onDraw(Canvas c){
  if(radius==0)return;
  if(held){
  p.setStyle(Paint.Style.FILL);p.setColor(0xe5101114);c.drawCircle(cx,cy,radius,p);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(unit);p.setColor(0x55ffffff);c.drawCircle(cx,cy,radius,p);p.setStyle(Paint.Style.FILL);
  for(int i=0;i<labels.length;i++){
   float n=labels[i];mark(c,n,true);
   if(i>0)for(int j=1;j<6;j++)mark(c,labels[i-1]+(n-labels[i-1])*j/6f,false);
  }
  p.setColor(gold);p.setStrokeWidth(3*unit);c.drawLine(cx,5*unit,cx,35*unit,p);
  p.setTextSize(29*unit);c.drawText(text,cx,94*unit,p);return;
  }else{
   float step=Math.min(46*unit,getWidth()/6f);
   float y=getHeight()-30*unit;
   p.setColor(0xc0101114);c.drawRoundRect(cx-3*step,y-22*unit,cx+3*step,y+22*unit,22*unit,22*unit,p);
   int active=0;
   for(int i=1;i<6;i++)if(Math.abs(Math.log(zoom/presets[i]))<Math.abs(Math.log(zoom/presets[active])))active=i;
   for(int i=0;i<6;i++){
    float x=cx+(i-2.5f)*step;
    if(i==active){p.setColor(gold);c.drawCircle(x,y,19*unit,p);}
    p.setColor(i==active?0xff121212:Color.WHITE);p.setTextSize(unit*12);
    c.drawText(i==active?text:fmt(presets[i]).replace("×",""),x,y+4*unit,p);
   }
  }
 }
 void dismiss(){held=false;invalidate();}
 protected void onDetachedFromWindow(){dismiss();super.onDetachedFromWindow();}
 double angle(float x,float y){return Math.atan2(x-cx,Math.max(1,cy-y));}
 public boolean onTouchEvent(MotionEvent event){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||!isEnabled()){
   dismiss();return true;
  }
  float x=event.getX(),y=event.getY(),step=Math.min(46*unit,getWidth()/6f);
  double a=angle(x,y);
  if(action==MotionEvent.ACTION_DOWN){
   if(y<getHeight()-58*unit||Math.abs(x-cx)>3*step)return false;
   held=true;moving=false;downX=x;downY=y;prev=a;last=nearest(zoom);
   getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
  }
  if(!held)return true;
  if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
   if(Math.hypot(x-downX,y-downY)>slop)moving=true;
   if(moving){set(DialMath.turn(zoom,a-prev));prev=a;}
   if(action==MotionEvent.ACTION_UP){
    dismiss();
    if(!moving&&event.getEventTime()-event.getDownTime()<ViewConfiguration.getLongPressTimeout()){
     int i=Math.max(0,Math.min(5,(int)((downX-cx)/step+3)));
     set(presets[i]);performClick();
    }
   }
  }
  return true;
 }
}
