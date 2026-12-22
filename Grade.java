package lv.ultravision.camera;

// Luma curve and bounded local contrast, on sRGB input. Process three rows at a time.
final class Grade {
 static final String[] names={"Баланс","Тепло","Цвет","Фактура","Gingham","Лазурь","Маки","Розы","Дюны","Графит","Пляж","Гроза","Вуаль","Осень","Скалы","Закат"};
 static final String[] tags={"Mix","Warm","Vivid","Texture","Gingham","Azure","Poppies","Roses","Dunes","Graphite","Beach","Storm","Veil","Autumn","Cliffs","Sunset"};
 static final String[] notes={"Светлее тени, мягче блики, умеренная резкость","Тёплые полутона и мягкий контраст","Глубже тени, насыщеннее приглушённые цвета","Локальный контраст и сдержанная насыщенность","Матовые тени и мягкие персиковые оттенки","Густая синева и яркая зелень","Зелёные поля, алые цветы и золотистый свет","Тёплые блики, яркие розы и сливовые тени","Красный песок, бордовые тени и розовое небо","Стальные полутона и глубокий чёрный","Мягче оранжевые оттенки и прохладнее свет","Затемнение светлых тонов и контраст облаков","Мягкая матовая гамма с лиловыми тенями","Тёмный шоколад и янтарная листва","Холодные тени, синее небо и тёплые камни","Персиковый свет и прохладная дымка"};
 final float[] curve=new float[256],warm=new float[256];
 // Gingham: channel curves, with separate control of neutral tones and highlights.
 static final int[][] anchors={
  {45,51,58,70,82,94,109,126,142,157,173,186,198,206,212,218,237},
  {33,38,48,64,82,102,124,143,158,172,182,191,196,203,208,218,235},
  {46,51,58,72,90,110,130,154,171,184,190,194,200,204,208,220,236}
 };
 static final int[] order={5,6,7,8,9,10,11,4,12,13,14,15,0,1,2,3};
 final Palette palette;
 final boolean gingham;
 final float[][] lut=new float[3][256];
 final float amount,detail,vivid;
 Grade(int style,int power){
  amount=power*.01f;
  gingham=style==4;
  palette=style>=5?new Palette(style):null;
  if(palette!=null){detail=vivid=0;return;}
  if(gingham){
   detail=vivid=0;
   for(int i=0;i<256;i++){
    int j=i>>4;float f=(i&15)/(j==15?15f:16f);
    for(int k=0;k<3;k++)lut[k][i]=anchors[k][j]*(1-f)+anchors[k][j+1]*f;
    curve[i]=Math.max(0,Math.min(1,(i-50)/100f));
   }
   return;
  }
  detail=new float[]{.42f,.06f,.24f,.85f}[style];
  vivid=new float[]{.06f,-.04f,.28f,-.08f}[style];
  for(int i=0;i<256;i++){
   float x=i/255f,mid=4*x*(1-x);
   warm[i]=mid*new float[]{1.9f,8,0,0}[style];
   curve[i]=mid*new float[]{4+13*(.5f-x),4+6*(.5f-x),18*(x-.5f),9*(x-.5f)}[style];
  }
 }
 static int y(int p){return (54*((p>>>16)&255)+183*((p>>>8)&255)+19*(p&255)+128)>>8;}
 static int clip(float f){return Math.max(0,Math.min(255,(int)(f+.5f)));}
 void line(int[] up,int[] center,int[] down,int[] out){
  int w=center.length;
  for(int i=0;i<w;i++){
   int p=center[i],r=(p>>16)&255,g=(p>>8)&255,b=p&255,l=y(p);
   if(palette!=null){out[i]=palette.pixel(r,g,b,l,amount);continue;}
   int chroma=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
   if(gingham){
    float neutral=1-Math.min(1,chroma/52f);
    float mid=curve[l];
    float rr=lut[0][r],gg=lut[1][g],bb=lut[2][b];
    // Reduce channel crossovers on neutral subjects, retain a violet black point.
    float gray=(rr+2*gg+bb)*.25f;
    float mix=.84f*neutral*mid;
    rr+=(gray-rr)*mix;
    gg+=(gray-gg)*mix;
    bb+=(gray-bb)*mix;
    float peach=mid*Math.min(1,Math.max(0,(r-b)/95f));
    bb+=peach*7;
    gg+=peach*3;
    out[i]=0xff000000|(clip(r+amount*(rr-r))<<16)
      |(clip(g+amount*(gg-g))<<8)|clip(b+amount*(bb-b));
    continue;
   }
   float sat=vivid*(1-chroma/255f);
   float edge=l-.25f*(y(up[i])+y(down[i])+y(center[Math.max(0,i-1)])+y(center[Math.min(w-1,i+1)]));
   float mag=Math.abs(edge);
   float boost=Math.min(10,Math.max(0,mag-3))*Math.max(0,1-mag/75)*Math.min(1,l/65f);
   float delta=curve[l]+detail*(edge<0?-boost:boost);
   float t=warm[l];
   out[i]=0xff000000|(clip(r+amount*(delta+t+sat*(r-l)))<<16)
    |(clip(g+amount*(delta+sat*(g-l)))<<8)|clip(b+amount*(delta-t+sat*(b-l)));
  }
 }
}
