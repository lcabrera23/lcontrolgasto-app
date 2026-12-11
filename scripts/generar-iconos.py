# Genera los iconos del launcher y el logo a partir de docs/icono-original.webp.
# Uso: python scripts/generar-iconos.py docs/icono-original.webp app/src/main/res 0.60
import sys
from PIL import Image, ImageDraw
src, res, escala = sys.argv[1], sys.argv[2], float(sys.argv[3])
im = Image.open(src).convert('RGBA')
tile = im.crop((46, 28, 977, 959))
n = tile.size[0]
m = Image.new('L', (n, n), 0); ImageDraw.Draw(m).rounded_rectangle((0,0,n-1,n-1), radius=int(n*0.2), fill=255)
tile.putalpha(m)
fondo = (0, 26, 70, 255)
from PIL import ImageFilter
ins = 70
interior = im.crop((46+ins, 28+ins, 977-ins, 959-ins))
k = interior.size[0]
pl = Image.new('L', (k, k), 0); ImageDraw.Draw(pl).rounded_rectangle((40,40,k-41,k-41), radius=int(k*0.18), fill=255)
interior.putalpha(pl.filter(ImageFilter.GaussianBlur(30)))
def fg(px):
    c = Image.new('RGBA', (px, px), (0,0,0,0))
    t = interior.resize((round(px*escala*k/n),)*2, Image.LANCZOS)
    o = (px - t.size[0])//2; c.alpha_composite(t, (o, o)); return c
import os
for d, f in {'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}.items():
    p = os.path.join(res, f'mipmap-{d}'); os.makedirs(p, exist_ok=True)
    fg(int(108*f)).save(os.path.join(p,'ic_launcher_foreground.png'))
    # legacy completo (por si algún launcher no usa adaptativo)
    tile.resize((int(48*f),)*2, Image.LANCZOS).save(os.path.join(p,'ic_launcher.png'))
os.makedirs(os.path.join(res,'drawable-nodpi'), exist_ok=True)
tile.resize((384,384), Image.LANCZOS).save(os.path.join(res,'drawable-nodpi','logo_lcontrol.png'))
# vistas previas con máscaras
big = Image.new('RGBA',(432,432),fondo); big.alpha_composite(fg(432))
prev = Image.new('RGBA',(620,300),(240,240,240,255))
for i,(tipo) in enumerate(['circulo','squircle']):
    pass
prev = Image.new('RGBA',(930,300),(240,240,240,255))
for i,(tipo) in enumerate(['circulo','squircle','splash']):
    mk = Image.new('L',(432,432),0); dr = ImageDraw.Draw(mk)
    if tipo=='circulo': dr.ellipse((72,72,360,360),fill=255)
    elif tipo=='splash': dr.ellipse((40,40,392,392),fill=255)
    else: dr.rounded_rectangle((72,72,360,360),radius=90,fill=255)
    v = Image.new('RGBA',(432,432),(0,0,0,0)); v.paste(big,(0,0),mk)
    prev.alpha_composite(v.crop((72,72,360,360)), (10+i*310, 6))
prev.save('preview_icono.png')
