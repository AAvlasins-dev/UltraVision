package lv.ultravision.camera;
import android.content.*;
import android.graphics.*;
import android.hardware.*;
import android.view.*;
final class Guide extends View implements SensorEventListener{
 final Instruments data=new Instruments();
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 final float u;
 final int[] pixels=new int[96*128];
 boolean level,chart;
 int grid,count;
 float fx,fy;
 long until;
 SensorManager sm;
 Guide(Context c){super(c);u=getResources().getDisplayMetrics().density;sm=c.getSystemService(SensorManager.class);}
 void monitor(boolean live){
  sm.unregisterListener(this);data.previous=0;
  if(live&&level){Sensor a=sm.getDefaultSensor(Sensor.TYPE_GRAVITY);if(a==null)a=sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);if(a!=null)sm.registerListener(this,a,SensorManager.SENSOR_DELAY_UI);}
  invalidate();
 }
 public void onAccuracyChanged(Sensor s,int acc){}
 public void onSensorChanged(SensorEvent event){data.gravity(event.values,event.timestamp);invalidate();}
 void sample(Bitmap b){b.getPixels(pixels,0,96,0,0,96,128);data.meter(pixels);invalidate();}
 void focus(float x,float y){fx=x;fy=y;until=android.os.SystemClock.uptimeMillis()+1100;invalidate();postInvalidateDelayed(1150);}
 protected void onDraw(Canvas c){
  float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2;
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(u*.8f);p.setColor(0x70ffffff);
  if(grid!=0)for(int i=1;i<3;i++){float k=grid==1?i/3f:i==1?.382f:.618f;c.drawLine(w*k,0,w*k,h,p);c.drawLine(0,h*k,w,h*k,p);}
  if(level&&data.previous>0){
   p.setColor(0xccffffff);p.setStrokeWidth(1.7f*u);
   if(data.bubble)c.drawCircle(cx,cy,26*u,p);else c.drawLine(cx-48*u,cy,cx+48*u,cy,p);
   p.setColor(data.aligned?0xff61edb0:0xffffcd48);p.setStrokeWidth(3*u);
   if(data.bubble)c.drawCircle(cx+(float)data.bx*22*u,cy+(float)data.by*22*u,5*u,p);
   else{c.save();c.rotate((float)data.angle,cx,cy);c.drawLine(cx-32*u,cy,cx+32*u,cy,p);c.restore();}
  }
  if(until>android.os.SystemClock.uptimeMillis()){
   p.setColor(0xffffd260);p.setStrokeWidth(1.6f*u);float r=29*u;c.drawRoundRect(fx-r,fy-r,fx+r,fy+r,u*6,u*6,p);
  }
  p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
  if(chart&&data.peak>0){
   float x=w-u*110,y=u*47;
   p.setColor(0xa0111418);c.drawRoundRect(x-5*u,6*u,w-6*u,y+20*u,7*u,7*u,p);
   p.setColor(0xfff0f3f5);for(int i=0;i<64;i++){float bar=35*u*(float)Math.sqrt(data.histogram[i]/(double)data.peak);c.drawRect(x+i*1.52f*u,y-bar,x+(i+1)*1.52f*u,y,p);}
   p.setTextSize(10*u);c.drawText(String.format(java.util.Locale.US,"Центр  %+.1f EV",data.ev),x+49*u,y+14*u,p);
  }
  if(count>0){p.setColor(Color.WHITE);p.setShadowLayer(6,1,1,Color.BLACK);p.setTextSize(78*u);c.drawText(""+count,cx,cy+22*u,p);p.clearShadowLayer();}
 }
}
