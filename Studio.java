package lv.ultravision.camera;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.io.*;

public class Studio extends Activity {
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Handler main=new Handler(Looper.getMainLooper());
 final int amber=0xffffcd68,night=0xff0c0e12;
 volatile int seq;
 boolean hold,busy;
 int style,power;
 final int[] settings=Darkroom.zero.clone();
 int selected=0;
 TextView valueLabel;
 SeekBar tune;
 void showControl(){
  valueLabel.setText(Darkroom.title[selected]+"  "+(settings[selected]-Darkroom.zero[selected]));
 }
 Bitmap source,render;
 Uri input;
 ImageView picture;
 LinearLayout page;
 TextView note,meter;
 Button[] tabs=new Button[Grade.names.length];
 Button save;
 SeekBar slider;
 int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
 LinearLayout row(int ht){
  LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);page.addView(r,-1,dp(ht));return r;
 }
 TextView label(int ht,int size,int color){
  TextView t=new TextView(this);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER);
  row(ht).addView(t,-1,-1);return t;
 }
 void skin(Button b,boolean selected){
  GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(18));d.setColor(selected?amber:0xff232730);
  b.setBackground(d);b.setTextColor(selected?night:Color.WHITE);
 }
 Button button(LinearLayout r,String text,View.OnClickListener l){
  Button b=new Button(this);b.setText(text);b.setTextSize(14);b.setAllCaps(false);b.setPadding(0,0,0,0);b.setOnClickListener(l);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(dp(2),dp(3),dp(2),dp(3));r.addView(b,p);skin(b,false);return b;
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);input=getIntent().getData();
  SharedPreferences prefs=getPreferences(0);style=prefs.getInt("style05",5);power=prefs.getInt("power05",100);
  page=new LinearLayout(this);page.setOrientation(1);page.setBackgroundColor(night);page.setPadding(dp(9),0,dp(9),dp(9));
  label(40,14,amber).setText("ULTRAVISION   /   ПРОЯВКА");
  picture=new ImageView(this);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
  page.addView(picture,new LinearLayout.LayoutParams(-1,0,1));
  picture.setOnTouchListener((v,e)->{
   hold=e.getActionMasked()==MotionEvent.ACTION_DOWN||e.getActionMasked()==MotionEvent.ACTION_MOVE;
   picture.setImageBitmap(hold||render==null?source:render);caption();return true;
  });
  meter=label(37,13,amber);
  HorizontalScrollView rail=new HorizontalScrollView(this);rail.setHorizontalScrollBarEnabled(false);page.addView(rail,-1,dp(51));
  LinearLayout styles=new LinearLayout(this);rail.addView(styles,-2,-1);
  for(int k:Grade.order){
   Button t=tabs[k]=button(styles,Grade.names[k],v->{
    if(!busy){style=k;refresh();rail.smoothScrollTo(v.getLeft()-(rail.getWidth()-v.getWidth())/2,0);}
   });
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(94),-1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));t.setLayoutParams(lp);
  }
  rail.post(()->rail.scrollTo(tabs[style].getLeft()-(rail.getWidth()-tabs[style].getWidth())/2,0));
  note=label(47,14,Color.WHITE);
  slider=new SeekBar(this);slider.setMax(100);slider.setProgress(power);slider.setProgressTintList(android.content.res.ColorStateList.valueOf(amber));slider.setThumbTintList(android.content.res.ColorStateList.valueOf(amber));
  row(45).addView(slider,-1,-1);
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&!busy){power=n;refresh();}}
  });
  HorizontalScrollView bar=new HorizontalScrollView(this);bar.setHorizontalScrollBarEnabled(false);
  page.addView(bar,-1,dp(43));LinearLayout tools=new LinearLayout(this);bar.addView(tools,-2,-1);
  valueLabel=label(26,13,amber);showControl();
  tune=new SeekBar(this);tune.setMax(100);tune.setProgress(50);row(38).addView(tune,-1,-1);
  tune.setProgressTintList(android.content.res.ColorStateList.valueOf(amber));tune.setThumbTintList(android.content.res.ColorStateList.valueOf(amber));
  tune.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&!busy){settings[selected]=n;showControl();refresh();}}
  });
  for(int i=0;i<6;i++){
   final int k=i;Button tool=button(tools,i==5?"Сброс":Darkroom.title[i],v->{
    if(busy)return;
    if(k==5){System.arraycopy(Darkroom.zero,0,settings,0,5);refresh();}else selected=k;
    tune.setProgress(settings[selected]);showControl();
   });
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(88),-1);lp.setMargins(dp(2),dp(1),dp(2),dp(1));tool.setLayoutParams(lp);
  }
  LinearLayout controls=row(55);
  button(controls,"К камере",v->finish());
  save=button(controls,"Сохранить копию",v->saveCopy());skin(save,true);
  setContentView(page);refresh();
  worker.execute(()->{
   try{Bitmap small=load(true);main.post(()->{if(!isDestroyed()){source=small;picture.setImageBitmap(source);refresh();}});}
   catch(Exception|OutOfMemoryError e){main.post(()->note.setText("Файл не открылся. Попробуй JPEG."));}
  });
 }
 void caption(){meter.setText(hold?"ОРИГИНАЛ":Grade.names[style]+"  "+power+"%    •    Удерживай фото для сравнения");}
 Bitmap load(boolean small)throws IOException{
  return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),input),(dec,header,src)->{
   int w=header.getSize().getWidth(),h=header.getSize().getHeight();
   double ratio=Math.min(1,Math.sqrt((small?1100000.:13000000.)/((double)w*h)));
   if(ratio<1)dec.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
   dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);dec.setMutableRequired(true);
   dec.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
  });
 }
 void refresh(){
  for(int i=0;i<tabs.length;i++)skin(tabs[i],style==i);caption();save.setEnabled(false);
  note.setText(source==null?"Загрузка…":Grade.notes[style]);
  int token=++seq;int k=style,n=power;Darkroom recipe=new Darkroom(settings);if(source==null)return;
  main.postDelayed(()->{
   if(token!=seq||isDestroyed())return;
   worker.execute(()->{
    if(token!=seq)return;
    try{
     Bitmap result=source.copy(Bitmap.Config.ARGB_8888,true);apply(result,new Grade(k,n),recipe,token);
     main.post(()->{
      if(token!=seq){result.recycle();return;}
      render=result;if(!hold)picture.setImageBitmap(result);save.setEnabled(true);
     });
    }catch(Exception|OutOfMemoryError e){main.post(()->note.setText("Ошибка предпросмотра"));}
   });
  },65);
 }
 void apply(Bitmap b,Grade grade,Darkroom recipe,int token){
  int w=b.getWidth(),h=b.getHeight();int[] a=new int[w],c=new int[w],d=new int[w],out=new int[w];
  b.getPixels(c,0,w,0,0,w,1);System.arraycopy(c,0,a,0,w);
  for(int y=0;y<h;y++){
   if(token>=0&&token!=seq)return;
   b.getPixels(d,0,w,0,Math.min(h-1,y+1),w,1);
   grade.line(a,c,d,out);recipe.row(out,y,h);b.setPixels(out,0,w,0,y,w,1);
   int[] tmp=a;a=c;c=d;d=tmp;
  }
 }
 void saveCopy(){
  if(busy||source==null)return;
  busy=true;tune.setEnabled(false);save.setEnabled(false);slider.setEnabled(false);note.setText("Обработка и сохранение…");
  int k=style,n=power;Darkroom recipe=new Darkroom(settings);
  getPreferences(0).edit().putInt("style05",k).putInt("power05",n).apply();
  worker.execute(()->{
   ContentResolver cr=getContentResolver();Uri uri=null;Bitmap full=null;
   try{
    full=load(false);apply(full,new Grade(k,n),recipe,-1);
    ContentValues cv=new ContentValues();cv.put("_display_name","UV_"+System.currentTimeMillis()+"_"+Grade.tags[k]+"_"+n+".jpg");
    cv.put("mime_type","image/jpeg");cv.put("relative_path","DCIM/UltraVision");cv.put("is_pending",1);
    uri=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException();
    try(OutputStream out=cr.openOutputStream(uri)){if(!full.compress(Bitmap.CompressFormat.JPEG,97,out))throw new IOException();}
    cv.clear();cv.put("is_pending",0);if(cr.update(uri,cv,null,null)!=1)throw new IOException();
    String msg="Сохранено • "+full.getWidth()+" × "+full.getHeight()+" • DCIM/UltraVision";done(msg);
   }catch(Exception|OutOfMemoryError e){
    if(uri!=null)try{cr.delete(uri,null,null);}catch(Exception ignored){}
    done("Ошибка записи • "+e.getClass().getSimpleName());
   }finally{if(full!=null)full.recycle();}
  });
 }
 void done(String text){main.post(()->{busy=false;tune.setEnabled(true);slider.setEnabled(true);save.setEnabled(true);note.setText(text);});}
 protected void onDestroy(){seq++;worker.shutdown();super.onDestroy();}
}
