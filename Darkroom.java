package lv.ultravision.camera;
final class Darkroom {
 static final String[] title={"Свет","Контраст","Тепло","Зерно","Виньетка"};
 static final int[] zero={50,50,50,0,0};
 final float gain,contrast,warm,grain,shade;
 final boolean bypass;
 Darkroom(int[] n){
  gain=(float)Math.pow(2,(n[0]-50)/55.);contrast=1+(n[1]-50)/85f;warm=(n[2]-50)*.5f;
  grain=n[3]*.28f;shade=n[4]*.0065f;bypass=java.util.Arrays.equals(n,zero);
 }
 void row(int[] rgb,int y,int height){
  if(bypass)return;
  float fy=(2f*y+1)/height-1;
  for(int x=0;x<rgb.length;x++){
   float fx=(2f*x+1)/rgb.length-1,dist=Math.max(0,(fx*fx+fy*fy-.22f)*.56f);
   float light=gain*(1-shade*dist*dist);
   int p=rgb[x],hash=x*741103597+y*192486581;hash^=hash>>>16;hash*=0x45d9f3b;hash^=hash>>>16;
   float noise=((hash&255)-127.5f)*grain/128;
   float bias=128*(1-contrast)+noise;
   float mult=light*contrast;
   rgb[x]=0xff000000|(Grade.clip(((p>>16)&255)*mult+bias+warm)<<16)|(Grade.clip(((p>>8)&255)*mult+bias)<<8)|Grade.clip((p&255)*mult+bias-warm);
  }
 }
}
