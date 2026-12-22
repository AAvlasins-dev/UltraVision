package lv.ultravision.camera;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;
import java.nio.ByteBuffer;

final class StackIO {
 final byte[][] extra=new byte[2][];
 int count,iso;
 String lens;
 Uri original;
 long stamp;
 static final class Frame implements Fusion.Raster {
  final Bitmap b;
  Frame(ImageDecoder.Source src,boolean mutable)throws IOException{
   b=ImageDecoder.decodeBitmap(src,(d,header,s)->{
    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);d.setMutableRequired(mutable);
    d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
   });
  }
  public int width(){return b.getWidth();}
  public int height(){return b.getHeight();}
  public void read(int y,int[] row){b.getPixels(row,0,width(),0,y,width(),1);}
  public void write(int y,int[] row){b.setPixels(row,0,width(),0,y,width(),1);}
 }
 String process(ContentResolver cr)throws IOException{
  Frame[] frames=new Frame[3];Uri pending=null;
  try{
   frames[0]=new Frame(ImageDecoder.createSource(cr,original),true);
   for(int i=0;i<2;i++){
    if(extra[i]!=null)frames[i+1]=new Frame(ImageDecoder.createSource(ByteBuffer.wrap(extra[i])),false);
    extra[i]=null;
   }
   Fusion.Report report=Fusion.run(frames[0],frames[1],frames[2],iso);
   if(report.used==1||report.coverage<20)return "Кадры не совпали • сохранён только оригинал";
   ContentValues cv=new ContentValues();
   cv.put("_display_name","UV_"+stamp+"_Fusion.jpg");cv.put("mime_type","image/jpeg");
   cv.put("relative_path","DCIM/UltraVision");cv.put("is_pending",1);
   pending=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
   if(pending==null)throw new IOException();
   try(OutputStream out=cr.openOutputStream(pending)){
    if(!frames[0].b.compress(Bitmap.CompressFormat.JPEG,98,out))throw new IOException();
   }
   cv.clear();cv.put("is_pending",0);
   if(cr.update(pending,cv,null,null)!=1)throw new IOException();
   pending=null;
   return "Fusion • "+report.used+" из 3 кадров • "+report.coverage+"% пикселей\nОригинал и результат в DCIM/UltraVision";
  }finally{
   for(Frame f:frames)if(f!=null)f.b.recycle();
   if(pending!=null)try{cr.delete(pending,null,null);}catch(Exception ignored){}
  }
 }
}
