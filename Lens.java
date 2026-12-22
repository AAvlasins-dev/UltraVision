package lv.ultravision.camera;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.util.Arrays;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import static android.hardware.camera2.CaptureRequest.*;

public class Lens extends Activity implements TextureView.SurfaceTextureListener {
 Console ui;
 final int gold=0xffffcf36, muted=0xff21242b, dark=0xff050506;
 final Handler h=new Handler(Looper.getMainLooper());
 final ExecutorService io=Executors.newSingleThreadExecutor();
 ZoomDial dial;
 boolean queued;
 void zoomChanged(float z){
  if(queued)return;
  queued=true;
  view.postOnAnimation(()->{queued=false;if(ready&&session!=null&&mode!=2)preview();});
 }
 final Button[] modes=new Button[5];
 Button shutter; TextView status,info;TextureView view;
 CameraDevice device;CameraCaptureSession session;CameraCharacteristics specs;
 ImageReader reader; Surface monitor;
 int mode=4,epoch,rotation; boolean live,opening,ready;
 Shot shot; String first="";
 OrientationEventListener tilt;
 FrameLayout previewLayer;
 LinearLayout liveBar;
 SeekBar intensity;
 TextView strengthLabel;
 int strength=100;
 boolean gpu=false;
 static final class LiveGpu {
  final RuntimeShader shader;
  LiveGpu(int k){shader=new RuntimeShader(LiveCurve.source(k));}
  void show(View layer,int n){
   shader.setFloatUniform("strength",n*.01f);
   layer.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader,"camera"));
   layer.invalidate();
  }
 }
 final LiveGpu[] filters=new LiveGpu[Grade.names.length];
 int style=4;
 HorizontalScrollView rail;
 LinearLayout strip;
 final FrameLayout[] boxes=new FrameLayout[Grade.names.length];
 final ImageView[] thumbs=new ImageView[Grade.names.length];
 long nextFrame;
 void buildFilm(LinearLayout page){
  rail=new HorizontalScrollView(this);rail.setHorizontalScrollBarEnabled(false);
  page.addView(rail,-1,dp(79));
  strip=new LinearLayout(this);rail.addView(strip,-2,-1);
  for(int k:Grade.order){
   FrameLayout box=boxes[k]=new FrameLayout(this);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(69),-1);
   lp.setMargins(dp(2),dp(3),dp(2),dp(3));strip.addView(box,lp);
   ImageView iv=thumbs[k]=new ImageView(this);
   iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
   GradientDrawable bg=new GradientDrawable();bg.setColor(muted);bg.setCornerRadius(dp(7));
   iv.setBackground(bg);iv.setClipToOutline(true);
   FrameLayout.LayoutParams frame=new FrameLayout.LayoutParams(-1,-1);
   frame.setMargins(dp(3),dp(3),dp(3),dp(3));box.addView(iv,frame);
   if(gpu)try{new LiveGpu(k).show(iv,100);}catch(RuntimeException ex){gpu=false;mode=0;}
   TextView label=new TextView(this);label.setText(Grade.names[k]);label.setTextColor(Color.WHITE);
   label.setGravity(Gravity.CENTER);label.setTextSize(11);label.setSingleLine(true);label.setBackgroundColor(0xa8000000);
   FrameLayout.LayoutParams below=new FrameLayout.LayoutParams(-1,dp(19),Gravity.BOTTOM);
   below.setMargins(dp(4),0,dp(4),dp(4));box.addView(label,below);
   box.setContentDescription(Grade.names[k]);
   box.setOnClickListener(v->{
    if(shot!=null||ui.g.count>0)return;
    rail.smoothScrollTo(box.getLeft()-(rail.getWidth()-box.getWidth())/2,0);
    style=k;getPreferences(0).edit().putInt("filmStyle",k).apply();
    update();if(ready)status.setText(hint());
   });
  }
 }
 void refreshFilm(){
  long now=SystemClock.uptimeMillis();
  if((mode!=4&&!ui.g.chart)||!live||!ready||dial==null||dial.held||shot!=null||now<nextFrame)return;
  nextFrame=now+300;
  try{
   Bitmap sample=view.getBitmap(96,128);
   if(sample!=null){if(ui.g.chart)ui.g.sample(sample);if(mode==4&&ui.expanded)for(ImageView tv:thumbs)tv.setImageBitmap(sample);}
  }catch(RuntimeException ignored){nextFrame=now+2000;}
 }
 void highlight(){
  for(int k=0;k<Grade.names.length;k++){
   GradientDrawable edge=new GradientDrawable();edge.setColor(dark);edge.setCornerRadius(dp(10));
   if(k==style)edge.setStroke(dp(2),gold);
   boxes[k].setBackground(edge);boxes[k].setSelected(k==style);
  }
 }
 int shown=-1;
 void applyLive(){
  int value=mode==4?strength:0;
  liveBar.setVisibility(mode==4&&ui.expanded?View.VISIBLE:View.GONE);
  rail.setVisibility(liveBar.getVisibility());
  intensity.setEnabled(shot==null);
  strengthLabel.setText(Grade.names[style]+" ▾  "+strength+"%");
  if(value+style*101==shown)return;
  shown=value+style*101;highlight();
  if(value==0){previewLayer.setRenderEffect(null);return;}
  if(gpu)try{filters[style].show(previewLayer,value);}catch(RuntimeException err){
   gpu=false;rail.setVisibility(View.GONE);previewLayer.setRenderEffect(null);mode=0;liveBar.setVisibility(View.GONE);
   modes[4].setEnabled(false);status.setText("Live недоступен • выбрана Студия");
  }
 }
 int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
 LinearLayout row(LinearLayout parent,int height){
  LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);parent.addView(r,-1,dp(height));return r;
 }
 TextView title(LinearLayout parent,String text,int size,int color){
  TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);
  parent.addView(t,new LinearLayout.LayoutParams(0,-1,1));return t;
 }
 void paint(Button b,boolean selected){
  GradientDrawable d=new GradientDrawable();d.setColor(selected?gold:muted);d.setCornerRadius(dp(40));b.setBackground(d);b.setTextColor(selected?dark:Color.WHITE);
 }
 Button btn(LinearLayout parent,String name,View.OnClickListener l){
  Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setPadding(0,0,0,0);b.setTextSize(14);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(dp(3),dp(3),dp(3),dp(3));parent.addView(b,p);
  paint(b,false);b.setOnClickListener(l);return b;
 }
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setBackgroundColor(dark);page.setPadding(dp(5),0,dp(5),dp(4));
  ui=new Console(this);ui.header(page);
  FrameLayout frame=new FrameLayout(this);page.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  view=new TextureView(this);previewLayer=new FrameLayout(this);
  frame.addView(previewLayer,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
  previewLayer.addView(view,new FrameLayout.LayoutParams(-1,-1));
  frame.addView(ui.g,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
  frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
   int w=Math.min(r-l,(b-t)*3/4);
   if(w>0&&previewLayer.getLayoutParams().width!=w){previewLayer.setLayoutParams(new FrameLayout.LayoutParams(w,w*4/3,Gravity.CENTER));ui.g.setLayoutParams(new FrameLayout.LayoutParams(w,w*4/3,Gravity.CENTER));}
  });
  view.setSurfaceTextureListener(this);
  if(Build.VERSION.SDK_INT>=33)try{for(int k=0;k<Grade.names.length;k++)filters[k]=new LiveGpu(k);gpu=true;}catch(RuntimeException ignored){}
  if(!gpu)mode=0;
  style=getPreferences(0).getInt("filmStyle",5);buildFilm(page);
  rail.post(()->rail.scrollTo(boxes[style].getLeft()-(rail.getWidth()-boxes[style].getWidth())/2,0));
  liveBar=row(page,39);strengthLabel=title(liveBar,"",13,gold);strengthLabel.setOnClickListener(v->ui.catalog());
  strength=getPreferences(0).getInt("ginghamLive",100);
  intensity=new SeekBar(this);intensity.setMax(100);intensity.setProgress(strength);
  intensity.setProgressTintList(android.content.res.ColorStateList.valueOf(gold));
  intensity.setThumbTintList(android.content.res.ColorStateList.valueOf(gold));
  liveBar.addView(intensity,new LinearLayout.LayoutParams(0,-1,1.65f));
  intensity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&shot==null){strength=n;applyLive();if(ready)status.setText(hint());}}
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){getPreferences(0).edit().putInt("ginghamLive",strength).apply();}
  });
  dial=new ZoomDial(this,this::zoomChanged);
  frame.addView(dial,new FrameLayout.LayoutParams(-1,dp(142),Gravity.BOTTOM));
  info=new TextView(this);info.setTextSize(11);info.setTextColor(Color.WHITE);
  info.setBackgroundColor(0x88000000);info.setPadding(dp(6),dp(3),dp(6),dp(3));
  frame.addView(info,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START));
  LinearLayout tabs=row(page,37);
  for(int j=0;j<5;j++){final int k=new int[]{0,3,4,1,2}[j];modes[k]=btn(tabs,new String[]{"Студия","A/B","RAW","Fusion","Фото"}[k],v->{
   if(shot!=null||ui.g.count>0)return;
   boolean change=(mode==2)!=(k==2);mode=k;
   if(change){close();open();}else if(ready)status.setText(hint());update();
  });}
  for(Button b:modes)b.setTextSize(12);
  modes[4].setEnabled(gpu);
  status=title(row(page,32),"Подключение камеры…",12,0xffc7c7c7);
  LinearLayout bottom=row(page,78);
  ui.dock(bottom,true);shutter=new Button(this);
  bottom.addView(shutter,new LinearLayout.LayoutParams(dp(69),dp(69)));
  ui.dock(bottom,false);
  shutter.setOnClickListener(v->{
   if(checkSelfPermission("android.permission.CAMERA")!=0){ask();return;}
   if(!ready){close();open();return;}
   if(shot==null)ui.fire();
  });
  tilt=new OrientationEventListener(this){public void onOrientationChanged(int d){if(d>=0)rotation=((d+45)/90*90)%360;}};
  update();setContentView(page);if(checkSelfPermission("android.permission.CAMERA")!=0)ask();
 }
 String hint(){return mode==4?(strength>0?"Нажми название фильтра для каталога":"Фильтр выключен • только оригинал"):mode==3?"Три кадра • удерживай телефон неподвижно": mode==1?"Два кадра подряд. Держи телефон неподвижно.":mode==0?"Один кадр • выбор стиля после съёмки":"Один цифровой негатив DNG • только 1×";}
 void update(){
  applyLive();
  if(shot!=null||mode==2)dial.dismiss();
  dial.setVisibility(mode==2?View.GONE:View.VISIBLE);
  dial.setEnabled(shot==null);info.setVisibility(mode==4?View.GONE:View.VISIBLE);
  for(int i=0;i<5;i++){
   modes[i].setBackgroundColor(dark);modes[i].setTextColor(mode==i?gold:Color.WHITE);
   modes[i].setAlpha(modes[i].isEnabled()?1f:.3f);
  }
  ui.sync();
  shutter.setEnabled(shot==null&&!opening);GradientDrawable ring=new GradientDrawable();ring.setShape(GradientDrawable.OVAL);
  ring.setColor(shutter.isEnabled()?Color.WHITE:muted);ring.setStroke(dp(3),mode==4?gold:Color.WHITE);
  android.graphics.drawable.LayerDrawable capture=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{ring,new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)});
  GradientDrawable center=new GradientDrawable();center.setShape(GradientDrawable.OVAL);center.setColor(shutter.isEnabled()?Color.WHITE:muted);
  ring.setColor(dark);capture.setDrawable(1,center);capture.setLayerInset(1,dp(6),dp(6),dp(6),dp(6));shutter.setBackground(capture);
  shutter.setContentDescription(shot!=null?"Сохранение…":opening?"Подключение…":!ready?"Подключить камеру":mode==4?(strength>0?"Снять • "+Grade.names[style]:"Снять без фильтра"):mode==3?"Снять Fusion":mode==1?"Снять пару":mode==2?"Снять DNG":"Снять и выбрать стиль");
 }
 void ask(){requestPermissions(new String[]{"android.permission.CAMERA"},1);}
 public void onRequestPermissionsResult(int code,String[] p,int[] r){
  if(r.length>0&&r[0]==0)open();else status.setText("Разреши доступ к камере в настройках приложения.");
 }
 protected void onResume(){super.onResume();live=true;ui.g.monitor(true);tilt.enable();open();}
 protected void onPause(){dial.dismiss();live=false;ui.g.monitor(false);tilt.disable();close();super.onPause();}
 protected void onDestroy(){io.shutdown();super.onDestroy();}
 public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){open();}
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){close();return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture t){if(mode==4&&strength>0)previewLayer.invalidate();refreshFilm();}
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
 void close(){
  ui.resetCamera();epoch++;ready=opening=false;shot=null;
  if(session!=null)session.close();session=null;
  if(device!=null)device.close();device=null;
  if(reader!=null){ImageReader old=reader;old.setOnImageAvailableListener(null,null);io.execute(old::close);}reader=null;
  if(monitor!=null)monitor.release();monitor=null;
  info.setText("");update();
 }
 void fail(String s){close();status.setText(s+" • нажми затвор для повтора");}
 void open(){
  if(!live||opening||device!=null||!view.isAvailable()||checkSelfPermission("android.permission.CAMERA")!=0)return;
  opening=true;update();status.setText("Подключение…");final int e=++epoch;
  try{
   CameraManager mgr=getSystemService(CameraManager.class);specs=mgr.getCameraCharacteristics("0");ui.camera();
   Size best=null;
   for(Size s:specs.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(SurfaceTexture.class))
    if(s.getWidth()*3==s.getHeight()*4&&s.getWidth()<=1440&&(best==null||s.getWidth()>best.getWidth()))best=s;
   if(best==null)best=new Size(640,480);
   SurfaceTexture st=view.getSurfaceTexture();st.setDefaultBufferSize(best.getWidth(),best.getHeight());monitor=new Surface(st);
   reader=ImageReader.newInstance(4080,3060,mode==2?ImageFormat.RAW_SENSOR:ImageFormat.JPEG,2);
   reader.setOnImageAvailableListener(r->{if(e==epoch&&reader==r)receive(r);},h);
   mgr.openCamera("0",new CameraDevice.StateCallback(){
    public void onDisconnected(CameraDevice d){d.close();if(epoch==e)fail("Камера отключена");}
    public void onError(CameraDevice d,int n){d.close();if(epoch==e)fail("Камера • ошибка "+n);}
    public void onOpened(CameraDevice d){
     if(epoch!=e){d.close();return;}device=d;
     try{d.createCaptureSession(Arrays.asList(monitor,reader.getSurface()),new CameraCaptureSession.StateCallback(){
      public void onConfigured(CameraCaptureSession s){
       if(epoch!=e){s.close();return;}session=s;opening=false;ready=true;status.setText(hint());update();preview();
      }
      public void onConfigureFailed(CameraCaptureSession s){if(epoch==e)fail("Формат недоступен");}
     },h);}catch(Exception ex){fail(ex.getClass().getSimpleName());}
    }
   },h);
   h.postDelayed(()->{if(e==epoch&&opening)fail("Нет ответа камеры");},9000);
  }catch(Exception ex){fail(ex.getClass().getSimpleName());}
 }
 void common(CaptureRequest.Builder b){
  ui.common(b);b.set(CONTROL_ZOOM_RATIO,mode==2?1f:dial.zoom);b.set(CONTROL_AF_MODE,CONTROL_AF_MODE_CONTINUOUS_PICTURE);
 }
 String id(CaptureResult r){String v=r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);return v==null?"—":v;}
 void preview(){
  try{
   CaptureRequest.Builder b=device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);common(b);b.addTarget(monitor);
   session.setRepeatingRequest(b.build(),new CameraCaptureSession.CaptureCallback(){
    public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest c,TotalCaptureResult r){
     if(s!=session||shot!=null)return;
     String text="ISO "+r.get(CaptureResult.SENSOR_SENSITIVITY)+"     •     "+r.get(CaptureResult.LENS_FOCAL_LENGTH)+" мм     •     ID "+id(r);
     if((mode!=4||ui.stats)&&!text.equals(info.getText().toString()))info.setText(text);
    }
   },h);
  }catch(Exception ex){fail("Предпросмотр • "+ex.getClass().getSimpleName());}
 }
 static class Shot{
  long stamp;int angle,orientation;boolean second,raw,writing;
  int livePower,filmStyle;StackIO stack;TotalCaptureResult result;Image image;
 }
 void snap(boolean second,long stamp,int angle,StackIO stack){
  Shot q=new Shot();q.filmStyle=style;q.livePower=mode==4?strength:-1;q.stack=stack;q.stamp=stamp;q.angle=angle;q.raw=mode==2;q.second=second;shot=q;update();
  status.setText(stack!=null?"Fusion • кадр "+(stack.count+1)+" из 3":mode==1?(second?"Кадр B • минимум обработки":"Кадр A • авто"):"Сохранение…");
  try{
   q.orientation=(specs.get(CameraCharacteristics.SENSOR_ORIENTATION)+angle)%360;
   CaptureRequest.Builder b=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
   b.addTarget(reader.getSurface());common(b);
   if(!q.raw){b.set(JPEG_ORIENTATION,q.orientation);b.set(JPEG_QUALITY,(byte)98);}
   if(second){b.set(EDGE_MODE,EDGE_MODE_OFF);b.set(NOISE_REDUCTION_MODE,NOISE_REDUCTION_MODE_MINIMAL);}
   session.capture(b.build(),new CameraCaptureSession.CaptureCallback(){
    public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest req,TotalCaptureResult r){
     if(shot==q){q.result=r;write(q);}
    }
    public void onCaptureFailed(CameraCaptureSession s,CaptureRequest req,CaptureFailure f){
     if(shot==q)fail("Ошибка съёмки "+f.getReason());
    }
   },h);
   h.postDelayed(()->{if(shot==q&&!q.writing)fail("Нет данных кадра");},10000);
  }catch(Exception e){fail("Съёмка • "+e.getClass().getSimpleName());}
 }
 void receive(ImageReader r){
  try{
   Image img=r.acquireNextImage();if(img==null)return;
   if(shot==null||shot.image!=null){img.close();return;}
   shot.image=img;write(shot);
  }catch(Exception ex){fail("Чтение • "+ex.getClass().getSimpleName());}
 }
 void write(Shot q){
  if(q.writing||q.result==null||q.image==null)return;q.writing=true;
  if(q.stack!=null&&q.stack.count>0){extraFrame(q);return;}
  String tag=q.raw?"RAW":q.second?"B":"A";
  String desc=tag+" ID "+id(q.result)+(q.raw?"":" • NR "+q.result.get(CaptureResult.NOISE_REDUCTION_MODE)+" / E "+q.result.get(CaptureResult.EDGE_MODE));
  String name="UV_"+q.stamp+"_"+tag+(q.raw?".dng":".jpg");
  CameraCharacteristics meta=specs;
  io.execute(()->{
   ContentResolver cr=getContentResolver();Uri uri=null;
   try(Image image=q.image){
    ContentValues cv=new ContentValues();
    cv.put("_display_name",name);cv.put("mime_type",q.raw?"image/x-adobe-dng":"image/jpeg");
    cv.put("relative_path","DCIM/UltraVision");cv.put("is_pending",1);
    uri=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
    if(uri==null)throw new java.io.IOException();
    try(OutputStream out=cr.openOutputStream(uri)){
     if(q.raw){
      try(DngCreator d=new DngCreator(meta,q.result)){
       d.setOrientation(new int[]{1,6,3,8}[q.orientation/90]);d.writeImage(out,image);
      }
     }else{
      ByteBuffer bytes=image.getPlanes()[0].getBuffer();byte[] part=new byte[65536];
      while(bytes.hasRemaining()){int n=Math.min(part.length,bytes.remaining());bytes.get(part,0,n);out.write(part,0,n);}
     }
    }
    cv.clear();cv.put("is_pending",0);if(cr.update(uri,cv,null,null)!=1)throw new java.io.IOException();
   }catch(Exception ex){
    if(uri!=null)try{cr.delete(uri,null,null);}catch(Exception ignored){}
    h.post(()->{if(shot==q)fail("Запись • "+ex.getClass().getSimpleName());});return;
   }
   if(q.livePower>=0){
    String message="Сохранён оригинал";
    if(q.livePower>0)try{
     LiveSave.copy(cr,uri,q.stamp,q.livePower,q.filmStyle);
     message="Сохранены "+Grade.names[q.filmStyle]+" "+q.livePower+"% и оригинал";
    }catch(Exception|OutOfMemoryError ex){message="Сохранён только оригинал • "+ex.getClass().getSimpleName();}
    final String result=message;
    h.post(()->{if(shot==q){shot=null;update();status.setText(result);}});
    return;
   }
   final Uri saved=uri;h.post(()->{
    if(shot!=q)return;
    if(q.stack!=null){
     StackIO stack=q.stack;stack.count=1;stack.stamp=q.stamp;stack.original=saved;
     stack.lens=id(q.result);Integer iso=q.result.get(CaptureResult.SENSOR_SENSITIVITY);
     stack.iso=iso==null?100:iso;
     snap(false,q.stamp,q.angle,stack);
    }else if(mode==1&&!q.second){first=desc+"\n";snap(true,q.stamp,q.angle,null);}
    else{shot=null;update();status.setText("Сохранено • "+first+desc);if(mode==0&&live)edit(saved);}
   });
  });
 }
 void extraFrame(Shot q){
  StackIO stack=q.stack;
  if(stack.count==2)status.setText("Fusion • совмещение и снижение шума…");
  io.execute(()->{
   try{
    try(Image image=q.image){
     if(stack.lens.equals(id(q.result))){
      ByteBuffer bytes=image.getPlanes()[0].getBuffer();
      byte[] data=new byte[bytes.remaining()];bytes.get(data);stack.extra[stack.count-1]=data;
     }
    }
    if(++stack.count<3){
     h.post(()->{if(shot==q)snap(false,q.stamp,q.angle,stack);});return;
    }
    String result=stack.process(getContentResolver());
    h.post(()->{if(shot==q){shot=null;update();status.setText(result);}});
   }catch(Exception|OutOfMemoryError err){
    h.post(()->{if(shot==q){shot=null;update();status.setText("Оригинал сохранён • "+err.getClass().getSimpleName());}});
   }
  });
 }
 void edit(Uri uri){startActivity(new Intent(this,Studio.class).setData(uri));}
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==11&&result==RESULT_OK&&data!=null&&data.getData()!=null)edit(data.getData());
 }
}
