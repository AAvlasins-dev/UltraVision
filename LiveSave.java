package lv.ultravision.camera;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;

final class LiveSave {
 static void copy(ContentResolver cr,Uri input,long stamp,int power,int style)throws IOException{
  Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(cr,input),(dec,header,src)->{
   dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);dec.setMutableRequired(true);
   dec.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
  });
  Uri pending=null;
  try{
   Grade g=new Grade(style,power);
   int w=b.getWidth();int[] row=new int[w],up=new int[w],down=new int[w],out=new int[w];
   b.getPixels(row,0,w,0,0,w,1);System.arraycopy(row,0,up,0,w);
   for(int y=0;y<b.getHeight();y++){
    b.getPixels(down,0,w,0,Math.min(y+1,b.getHeight()-1),w,1);g.line(up,row,down,out);
    b.setPixels(out,0,w,0,y,w,1);int[] tmp=up;up=row;row=down;down=tmp;
   }
   ContentValues cv=new ContentValues();
   cv.put("_display_name","UV_"+stamp+"_"+Grade.tags[style]+"_"+power+".jpg");
   cv.put("mime_type","image/jpeg");cv.put("relative_path","DCIM/UltraVision");cv.put("is_pending",1);
   pending=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
   if(pending==null)throw new IOException();
   try(OutputStream stream=cr.openOutputStream(pending)){
    if(!b.compress(Bitmap.CompressFormat.JPEG,98,stream))throw new IOException();
   }
   cv.clear();cv.put("is_pending",0);
   if(cr.update(pending,cv,null,null)!=1)throw new IOException();
   pending=null;
  }finally{
   b.recycle();if(pending!=null)try{cr.delete(pending,null,null);}catch(Exception ignored){}
  }
 }
}
