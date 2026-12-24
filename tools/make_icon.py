"""Android uyarlanabilir simge katmanları (iPhone simgesiyle aynı tasarım). 108dp tuval, xxxhdpi = 432 px."""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import os, sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/mipmap-xxxhdpi"
FONT = os.path.join(os.path.dirname(__file__), "Gelasio-Bold.ttf")
S = 432          # 108dp × 4
K = 4            # çizimi 4 kat büyük yapıp küçült (kenar yumuşatma)
N = S * K

def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

# --- arka plan: çapraz mavi geçiş ---
bg = Image.new("RGB", (S, S))
px = bg.load()
top, bottom = (66, 118, 245), (24, 46, 122)
for y in range(S):
    for x in range(S):
        t = min(1, max(0, (x * 0.35 + y * 0.65) / S))
        px[x, y] = lerp(top, bottom, t)

# --- ön plan: takvim yaprağı + "Aa" ---
# iPhone simgesinde sayfa 632/1024 genişliğinde; burada görünen alan 72dp → sayfa ≈ 46dp
pw = 0.43 * N
L = (N - pw) / 2
R = L + pw
ph = pw * (650 / 632)
T = (N - ph) / 2 - 0.01 * N
B = T + ph
RAD = pw * 100 / 632
u = pw / 632  # iPhone tasarımındaki 1 px

def page_layers():
    page = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    pd = ImageDraw.Draw(page)
    pd.rounded_rectangle((L, T, R, B), RAD, fill=(255, 253, 248, 255))
    mask = Image.new("L", (N, N), 0)
    ImageDraw.Draw(mask).rounded_rectangle((L, T, R, B), RAD, fill=255)
    header = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(header).rectangle((L, T, R, T + 168 * u), fill=(229, 50, 63, 255))
    header.putalpha(Image.composite(header.getchannel("A"), Image.new("L", (N, N), 0), mask))
    page.alpha_composite(header)
    holes = []
    for cx in (L + 165 * u, R - 165 * u):
        holes.append((cx - 24 * u, T + 60 * u, cx + 24 * u, T + 108 * u))
    font = ImageFont.truetype(FONT, int(348 * u))
    d = ImageDraw.Draw(page)
    bbox = d.textbbox((0, 0), "Aa", font=font)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    body_top = T + 168 * u
    cx = (L + R) / 2
    ty = body_top + (B - body_top - th) / 2 - bbox[1] - 26 * u
    text_xy = (cx - tw / 2 - bbox[0], ty)
    uw, uy = 190 * u, ty + bbox[3] + 34 * u
    underline = (cx - uw / 2, uy, cx + uw / 2, uy + 22 * u)
    return page, mask, holes, font, text_xy, underline

page, mask, holes, font, text_xy, underline = page_layers()
fg = Image.new("RGBA", (N, N), (0, 0, 0, 0))
sh = Image.new("RGBA", (N, N), (0, 0, 0, 0))
ImageDraw.Draw(sh).rounded_rectangle((L, T + 22 * u, R, B + 22 * u), RAD, fill=(8, 18, 60, 120))
fg.alpha_composite(sh.filter(ImageFilter.GaussianBlur(26 * u)))
d = ImageDraw.Draw(page)
for h in holes:
    d.ellipse(h, fill=(150, 22, 34, 255))
d.text(text_xy, "Aa", font=font, fill=(27, 42, 94, 255))
d.rounded_rectangle(underline, 11 * u, fill=(229, 50, 63, 255))
fg.alpha_composite(page)

# --- tek renk (Android 13 temalı simge): sayfa dolu, yazı/çizgi/delikler boş ---
mono_a = mask.copy()
md = ImageDraw.Draw(mono_a)
for h in holes:
    md.ellipse(h, fill=0)
md.text(text_xy, "Aa", font=font, fill=0)
md.rounded_rectangle(underline, 11 * u, fill=0)
mono = Image.new("RGBA", (N, N), (255, 255, 255, 0))
mono.putalpha(mono_a)

os.makedirs(OUT, exist_ok=True)
bg.save(os.path.join(OUT, "ic_launcher_bg.png"))
fg.resize((S, S), Image.LANCZOS).save(os.path.join(OUT, "ic_launcher_fg.png"))
mono.resize((S, S), Image.LANCZOS).save(os.path.join(OUT, "ic_launcher_mono.png"))

# önizleme: daire maskeli simge (Pixel) ve yuvarlak kare (Samsung)
prev = Image.new("RGBA", (S * 2 + 40, S), (240, 240, 240, 255))
full = bg.convert("RGBA")
full.alpha_composite(fg.resize((S, S), Image.LANCZOS))
crop = full.crop((S // 6, S // 6, S - S // 6, S - S // 6)).resize((S - 40, S - 40), Image.LANCZOS)
for i, shape in enumerate(("circle", "squircle")):
    m = Image.new("L", crop.size, 0)
    if shape == "circle":
        ImageDraw.Draw(m).ellipse((0, 0, crop.size[0] - 1, crop.size[1] - 1), fill=255)
    else:
        ImageDraw.Draw(m).rounded_rectangle((0, 0, crop.size[0] - 1, crop.size[1] - 1), crop.size[0] * 0.3, fill=255)
    prev.paste(crop, (20 + i * (S + 20), 20), m)
prev.convert("RGB").save(sys.argv[2] if len(sys.argv) > 2 else "/tmp/icon_preview.png")
print("ok")
