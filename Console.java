package lv.ultravision.camera;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.MeteringRectangle;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import static android.hardware.camera2.CaptureRequest.*;

final class Console {
 final Lens a;
 final Guide g;
 final SharedPreferences prefs;
 Button grid,timer,tools,level,film,library;
 TextView mini;
 int seconds,ev,wb=1,low,high,focusToken;
 float step=1;
 boolean expanded=true,stats=false;
 MeteringRectangle[] target;
 Console(Lens lens){
  a=lens;g=new Guide(a);prefs=a.getPreferences(0);
  g.grid=prefs.getInt("grid",0);g.level=prefs.getBoolean("level",false);g.chart=prefs.getBoolean("chart",false);
  stats=prefs.getBoolean("stats",false);
  g.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_UP)focus(e.getX(),e.getY());return true;});
 }
 Button chip(LinearLayout row,String text,Runnable action){
  Button b=a.btn(row,text,v->{if(a.shot==null&&g.count==0)action.run();});b.setTextSize(12);b.setSingleLine();return b;
 }
 void skin(Button b,boolean selected){
  GradientDrawable d=new GradientDrawable();d.setColor(selected?0xff403518:0xff1a1b1e);d.setCornerRadius(a.dp(18));b.setBackground(d);b.setTextColor(selected?a.gold:0xfff0f1f3);
 }
 void header(LinearLayout page){
  LinearLayout r=a.row(page,46);
  grid=chip(r,"Сетка",()->{g.grid=(g.grid+1)%3;sync();});
  level=chip(r,"Уровень",()->{g.level=!g.level;g.monitor(a.live);sync();});
  timer=chip(r,"Таймер",()->{seconds=seconds==0?3:seconds==3?10:0;sync();});
  tools=chip(r,"PRO",this::panel);
 }
 void dock(LinearLayout row,boolean left){
  if(left){
   library=chip(row,"Галерея",()->a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),11));
   row.addView(new Space(a),a.dp(16),1);
  }else{
   row.addView(new Space(a),a.dp(16),1);
   film=chip(row,"Плёнки",()->{
    if(a.mode!=4){if(a.gpu){expanded=true;a.modes[4].performClick();}else panel();}
    else{expanded=!expanded;a.update();if(expanded)center();}
   });
   film.setOnLongClickListener(v->{catalog();return true;});
  }
 }
 void center(){a.rail.post(()->{View v=a.boxes[a.style];a.rail.scrollTo(v.getLeft()-(a.rail.getWidth()-v.getWidth())/2,0);});}
 void sync(){
  g.invalidate();grid.setText(new String[]{"Сетка","3 × 3","φ  Сетка"}[g.grid]);timer.setText(seconds==0?"Таймер":seconds+" сек");
  skin(grid,g.grid!=0);skin(level,g.level);skin(timer,seconds>0);skin(tools,g.chart||stats||ev!=0||wb!=1);
  if(film!=null){skin(film,a.mode==4&&expanded);film.setText(a.mode==4&&expanded?"Скрыть":"Плёнки");}
  if(a.info!=null)a.info.setVisibility(stats||a.mode!=4?0:8);
  prefs.edit().putInt("grid",g.grid).putBoolean("level",g.level).putBoolean("chart",g.chart).putBoolean("stats",stats).apply();
 }
 void camera(){
  android.util.Range<Integer> range=a.specs.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
  android.util.Rational ratio=a.specs.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
  low=range==null?0:range.getLower();high=range==null?0:range.getUpper();step=ratio==null?1:ratio.floatValue();
  ev=Math.max(low,Math.min(high,ev));
 }
 boolean hasWB(int n){
  if(a.specs==null)return n==1;
  int[] list=a.specs.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
  if(list!=null)for(int w:list)if(w==n)return true;return false;
 }
 void common(CaptureRequest.Builder b){
  if(high>low)b.set(CONTROL_AE_EXPOSURE_COMPENSATION,ev);
  if(hasWB(wb))b.set(CONTROL_AWB_MODE,wb);
  if(target!=null){
   Integer af=a.specs.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF),ae=a.specs.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE);
   if(af!=null&&af>0)b.set(CONTROL_AF_REGIONS,target);
   if(ae!=null&&ae>0)b.set(CONTROL_AE_REGIONS,target);
  }
 }
 void focus(float x,float y){
  if(!a.ready||a.shot!=null||g.count>0)return;
  Rect r=a.specs.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
  if(r==null)return;
  float u=x/g.getWidth(),v=y/g.getHeight();
  Integer rotation=a.specs.get(CameraCharacteristics.SENSOR_ORIENTATION);
  if(rotation!=null&&rotation==270){u=1-u;v=1-v;}
  int size=Math.min(r.width(),r.height())/9;
  int sx=r.left+Math.round(v*(r.width()-size)),sy=r.top+Math.round((1-u)*(r.height()-size));
  sx=Math.max(r.left,Math.min(r.right-size,sx));sy=Math.max(r.top,Math.min(r.bottom-size,sy));
  target=new MeteringRectangle[]{new MeteringRectangle(sx,sy,size,size,950)};
  g.focus(x,y);a.preview();int id=++focusToken;
  a.h.postDelayed(()->{if(id==focusToken){target=null;if(a.ready&&a.shot==null)a.preview();}},3200);
 }
 void fire(){
  if(g.count>0){cancel();a.status.setText(a.hint());return;}
  g.count=seconds;tick.run();
 }
 final Runnable tick=new Runnable(){public void run(){
  if(!a.live||!a.ready||a.shot!=null){cancel();return;}
  g.invalidate();
  if(g.count>0){a.status.setText("Нажми затвор для отмены");a.h.postDelayed(next,1000);}
  else{a.first="";a.snap(false,System.currentTimeMillis(),a.rotation,a.mode==3?new StackIO():null);}
 }};
 final Runnable next=new Runnable(){public void run(){g.count--;tick.run();}};
 void cancel(){a.h.removeCallbacks(next);g.count=0;g.invalidate();}
 void resetCamera(){cancel();target=null;focusToken++;}
 void revise(){sync();if(a.ready&&a.shot==null)a.preview();}
 void panel(){
  Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
  LinearLayout col=new LinearLayout(a);col.setOrientation(1);int pad=a.dp(14);col.setPadding(pad,pad,pad,pad);
  GradientDrawable bg=new GradientDrawable();bg.setColor(0xff111316);bg.setCornerRadius(a.dp(26));col.setBackground(bg);
  LinearLayout bar=a.row(col,44);a.title(bar,"PRO   •   4:3",14,a.gold);chip(bar,"Готово",dialog::dismiss);
  LinearLayout actions=a.row(col,46);
  chip(actions,g.chart?"✓ Гистограмма":"Гистограмма",()->{g.chart=!g.chart;revise();dialog.dismiss();});
  chip(actions,stats?"✓ Данные":"Данные",()->{stats=!stats;revise();dialog.dismiss();});
  TextView label=a.title(a.row(col,32),"",14,Color.WHITE);
  SeekBar slider=new SeekBar(a);slider.setMax(high-low);slider.setProgress(ev-low);slider.setEnabled(high>low);
  slider.setProgressTintList(android.content.res.ColorStateList.valueOf(a.gold));slider.setThumbTintList(android.content.res.ColorStateList.valueOf(a.gold));
  col.addView(slider,-1,a.dp(42));
  Runnable display=()->label.setText(high>low?String.format(Locale.US,"Экспозиция   %+.1f EV",ev*step):"Коррекция EV недоступна");
  display.run();
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int n,boolean user){if(user){ev=low+n;display.run();a.zoomChanged(0);}}
  });
  a.title(a.row(col,32),"Баланс белого",13,Color.LTGRAY);
  LinearLayout row=a.row(col,44);
  int[] ids={1,5,6,2};String[] names={"Авто","День","Облака","Лампа"};
  for(int j=0;j<4;j++){int id=ids[j];if(hasWB(id)){Button b=chip(row,names[j],()->{wb=id;revise();dialog.dismiss();});skin(b,wb==id);}}
  a.title(a.row(col,37),"Мои настройки  •  удерживай для записи",12,a.gold);
  row=a.row(col,46);
  for(int j=1;j<=3;j++){
   String key="memory"+j;
   Button b=chip(row,"C"+j+"  "+prefs.getString(key,"＋"),()->{
    if(!prefs.contains(key)){Toast.makeText(a,"Удерживай ячейку для записи",0).show();return;}
    a.style=prefs.getInt(key+"s",4);a.strength=prefs.getInt(key+"p",100);a.intensity.setProgress(a.strength);
    ev=Math.max(low,Math.min(high,prefs.getInt(key+"e",0)));wb=prefs.getInt(key+"w",1);
    prefs.edit().putInt("filmStyle",a.style).putInt("ginghamLive",a.strength).apply();
    expanded=true;if(a.mode!=4&&a.gpu)a.modes[4].performClick();
    a.update();center();revise();dialog.dismiss();
   });
   final int slot=j;
   b.setOnLongClickListener(v->{String name=Grade.names[a.style];prefs.edit().putString(key,name).putInt(key+"s",a.style).putInt(key+"p",a.strength).putInt(key+"e",ev).putInt(key+"w",wb).apply();b.setText("C"+slot+"  "+name);Toast.makeText(a,"Настройки сохранены",0).show();return true;});
  }
  row=a.row(col,45);
  chip(row,"Сброс EV и WB",()->{ev=0;wb=1;revise();dialog.dismiss();});
  chip(row,"О проекте",()->{
   try(java.util.Scanner sc=new java.util.Scanner(a.getAssets().open("NOTICE.txt"),"UTF-8")){
    new AlertDialog.Builder(a).setTitle("UltraVision 0.9").setMessage(sc.useDelimiter("\\A").next()).setPositiveButton("OK",null).show();
   }catch(Exception ignored){}
  });
  ScrollView scroll=new ScrollView(a);scroll.addView(col);dialog.setContentView(scroll);
  Window window=dialog.getWindow();window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.setGravity(Gravity.BOTTOM);window.setDimAmount(.32f);
  dialog.setOnDismissListener(d->sync());dialog.show();window.setLayout(-1,-2);
 }
 void catalog(){
  if(!a.gpu||a.shot!=null||g.count>0||!a.ready)return;
  final Bitmap sample;
  try{sample=a.view.getBitmap(192,256);}catch(RuntimeException e){return;}
  if(sample==null)return;
  Dialog dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
  LinearLayout page=new LinearLayout(a);page.setOrientation(1);page.setBackgroundColor(a.dark);int gap=a.dp(5);page.setPadding(gap,gap,gap,gap);
  LinearLayout head=a.row(page,49);a.title(head,"ПЛЁНКИ    /    16",15,a.gold);chip(head,"К камере",dialog::dismiss);
  a.title(a.row(page,32),"Удерживай стиль, чтобы отметить его звездой",13,Color.LTGRAY);
  ScrollView sc=new ScrollView(a);page.addView(sc,-1,-1);LinearLayout rows=new LinearLayout(a);rows.setOrientation(1);sc.addView(rows);
  LinearLayout row=null;int n=0;
  boolean[] fav=new boolean[Grade.names.length];
  for(int i:Grade.order)fav[i]=prefs.getBoolean("fav"+i,false);
  for(int pass=0;pass<2;pass++)for(int k:Grade.order){
   if(fav[k]!=(pass==0))continue;
   if(n++%3==0)row=a.row(rows,Math.round(a.getResources().getDisplayMetrics().widthPixels/a.getResources().getDisplayMetrics().density*.38f)+30);
   LinearLayout tile=new LinearLayout(a);tile.setOrientation(1);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(gap,gap,gap,gap);row.addView(tile,lp);
   ImageView iv=new ImageView(a);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setImageBitmap(sample);
   tile.addView(iv,new LinearLayout.LayoutParams(-1,0,1));new Lens.LiveGpu(k).show(iv,100);
   TextView label=a.title(a.row(tile,28),"",13,a.style==k?a.gold:Color.WHITE);
   label.setText((fav[k]?"★  ":"")+Grade.names[k]);
   tile.setOnLongClickListener(v->{fav[k]=!fav[k];prefs.edit().putBoolean("fav"+k,fav[k]).apply();label.setText((fav[k]?"★  ":"")+Grade.names[k]);return true;});
   tile.setOnClickListener(v->{expanded=true;if(a.mode!=4)a.modes[4].performClick();a.boxes[k].performClick();center();dialog.dismiss();});
  }
  while(n++%3!=0)row.addView(new Space(a),new LinearLayout.LayoutParams(0,1,1));
  dialog.setContentView(page);dialog.show();
 }
}
