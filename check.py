import numpy as np, skia
a=np.fromfile('check.bin','>u4').reshape(4,256,256)
rgb=lambda x:((x[:,:,None]>>np.array([16,8,0,24]))&255).astype('uint8')
img=skia.Image.fromarray(rgb(a[0]),colorType=skia.ColorType.kRGBA_8888_ColorType)
e=skia.RuntimeEffect.MakeForShader(open('effect.sksl').read())
for k in range(3):
 b=skia.RuntimeShaderBuilder(e);b.setChild('camera',img.makeShader());b.setUniform('strength',k*.5)
 s=skia.Surface(256,256);p=skia.Paint();p.setShader(b.makeShader());s.getCanvas().drawPaint(p)
 diff=np.abs(s.makeImageSnapshot().toarray(colorType=skia.ColorType.kRGBA_8888_ColorType).astype(int)-rgb(a[k+1]))
 diff=diff[1:-1,1:-1];print(k*50,diff.max(),diff.mean());assert diff.max()<=1
