#!/usr/bin/env python3
"""
Procedural Asset Generator for Projeto Zepasa (Android OpenGL ES 3.0).
Generates:
  1. 256x256 industrial textures (PNG -> mipmapped ETC2/ETC1 .pkm via etc1tool)
  2. App launcher icons (hdpi/xhdpi/xxhdpi)
  3. 16-bit 22050Hz mono WAV sound effects for every mechanic in the GDD
"""
import math
import os
import random
import struct
import subprocess
import wave
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(ROOT, "assets", "textures")
TMP_TEX = os.path.join(ROOT, "build", "tmp_tex")
SFX_DIR = os.path.join(ROOT, "assets", "sfx")
ETC1TOOL = "/opt/android-sdk/platform-tools/etc1tool"

os.makedirs(TEX_DIR, exist_ok=True)
os.makedirs(TMP_TEX, exist_ok=True)
os.makedirs(SFX_DIR, exist_ok=True)

rng = random.Random(42077)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(v)))


def value_noise_2d(w, h, scale=16, seed=1):
    r = random.Random(seed)
    gw = max(2, w // scale + 2)
    gh = max(2, h // scale + 2)
    grid = [[r.random() for _ in range(gw)] for _ in range(gh)]
    out = [[0.0] * w for _ in range(h)]
    for y in range(h):
        fy = (y / float(scale))
        y0 = int(fy) % (gw - 1)
        y1 = (y0 + 1) % (gw - 1)
        ty = fy - int(fy)
        ty = ty * ty * (3 - 2 * ty)
        for x in range(w):
            fx = (x / float(scale))
            x0 = int(fx) % (gw - 1)
            x1 = (x0 + 1) % (gw - 1)
            tx = fx - int(fx)
            tx = tx * tx * (3 - 2 * tx)
            a = grid[y0][x0] * (1 - tx) + grid[y0][x1] * tx
            b = grid[y1][x0] * (1 - tx) + grid[y1][x1] * tx
            out[y][x] = a * (1 - ty) + b * ty
    return out


def fbm(w, h, seed=1):
    n1 = value_noise_2d(w, h, 32, seed)
    n2 = value_noise_2d(w, h, 16, seed + 17)
    n3 = value_noise_2d(w, h, 8, seed + 53)
    out = [[0.0] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            out[y][x] = n1[y][x] * 0.55 + n2[y][x] * 0.30 + n3[y][x] * 0.15
    return out


def make_concrete(size=256, base=(128, 126, 118), stain=(72, 78, 56), seed=10, cracks=True, damp=False):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, size, seed)
    n2 = fbm(size, size, seed + 99)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            s = n2[y][x]
            grit = rng.uniform(-7, 7)
            r = base[0] * (0.78 + 0.42 * v) + grit
            g = base[1] * (0.78 + 0.42 * v) + grit
            b = base[2] * (0.78 + 0.42 * v) + grit
            if s > 0.58:
                t = (s - 0.58) / 0.42
                r = r * (1 - t * 0.55) + stain[0] * (t * 0.55)
                g = g * (1 - t * 0.55) + stain[1] * (t * 0.55)
                b = b * (1 - t * 0.55) + stain[2] * (t * 0.55)
            if damp and y > size * 0.55:
                dt = (y - size * 0.55) / (size * 0.45)
                r *= (1 - 0.35 * dt)
                g *= (1 - 0.30 * dt)
                b *= (1 - 0.32 * dt)
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    # Panel seams
    d.line([(0, 0), (size - 1, 0)], fill=(55, 55, 52), width=2)
    d.line([(0, size // 2), (size - 1, size // 2)], fill=(65, 65, 60), width=1)
    if cracks:
        for _ in range(5):
            cx, cy = rng.randint(10, size - 10), rng.randint(10, size - 10)
            for _ in range(8):
                nx = cx + rng.randint(-14, 14)
                ny = cy + rng.randint(-14, 14)
                d.line([(cx, cy), (nx, ny)], fill=(38, 36, 34), width=1)
                cx, cy = nx, ny
    return img


def make_brick(size=256):
    img = make_concrete(size, base=(108, 102, 92), stain=(62, 74, 48), seed=21, cracks=False)
    d = ImageDraw.Draw(img)
    bh = 16
    bw = 32
    for row in range(size // bh):
        y = row * bh
        offset = (bw // 2) if (row % 2 == 1) else 0
        for col in range(-1, size // bw + 2):
            x = col * bw + offset
            shade = rng.randint(-18, 18)
            col_r = clamp(124 + shade)
            col_g = clamp(68 + shade * 0.6)
            col_b = clamp(52 + shade * 0.5)
            d.rectangle([x + 2, y + 2, x + bw - 2, y + bh - 2], fill=(col_r, col_g, col_b))
    # Add moss streaks like Zepasa exterior photo
    n = fbm(size, size, 202)
    px = img.load()
    for y in range(size):
        for x in range(size):
            if n[y][x] > 0.66:
                r, g, b = px[x, y]
                t = (n[y][x] - 0.66) / 0.34
                px[x, y] = (clamp(r * (1 - t * 0.6) + 46 * t * 0.6),
                            clamp(g * (1 - t * 0.6) + 84 * t * 0.6),
                            clamp(b * (1 - t * 0.6) + 38 * t * 0.6))
    return img


def make_rust_metal(size=256):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, size, 33)
    n2 = fbm(size, size, 77)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            rust = n2[y][x]
            base_r, base_g, base_b = 82 * (0.7 + 0.5 * v), 84 * (0.7 + 0.5 * v), 86 * (0.7 + 0.5 * v)
            if rust > 0.42:
                t = (rust - 0.42) / 0.58
                base_r = base_r * (1 - t) + (135 + 30 * v) * t
                base_g = base_g * (1 - t) + (62 + 18 * v) * t
                base_b = base_b * (1 - t) + (30 + 10 * v) * t
            px[x, y] = (clamp(base_r), clamp(base_g), clamp(base_b))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, size - 3, size - 3], outline=(42, 30, 24), width=3)
    for rx in (14, size - 14):
        for ry in range(16, size, 32):
            d.ellipse([rx - 3, ry - 3, rx + 3, ry + 3], fill=(45, 35, 30), outline=(140, 82, 48))
    return img


def make_frost_pipe(size=256):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, size, 44)
    n2 = fbm(size, size, 88)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            ice = n2[y][x]
            r = 95 + 50 * v
            g = 115 + 55 * v
            b = 132 + 60 * v
            if ice > 0.40:
                t = (ice - 0.40) / 0.60
                r = r * (1 - t) + 228 * t
                g = g * (1 - t) + 242 * t
                b = b * (1 - t) + 252 * t
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for y in range(0, size, 64):
        d.line([(0, y), (size, y)], fill=(70, 92, 110), width=4)
        d.line([(0, y + 4), (size, y + 4)], fill=(210, 232, 245), width=2)
    return img


def make_fragile_floor(size=256):
    img = make_concrete(size, base=(118, 108, 96), stain=(112, 68, 42), seed=55, cracks=False)
    d = ImageDraw.Draw(img)
    # Rusted metal grating + deep structural fractures
    for i in range(0, size, 32):
        d.line([(i, 0), (i, size)], fill=(64, 52, 44), width=2)
        d.line([(0, i), (size, i)], fill=(64, 52, 44), width=2)
    # Warning hazard stripes on border
    for i in range(-size, size * 2, 24):
        d.line([(i, 0), (i + 16, 16)], fill=(196, 148, 36), width=6)
        d.line([(i, size - 16), (i + 16, size)], fill=(196, 148, 36), width=6)
    # Deep dark cracks radiating from center
    cx, cy = size // 2, size // 2
    for ang in [0.2, 1.1, 2.0, 2.9, 3.8, 4.7, 5.5]:
        px0, py0 = cx, cy
        for step in range(1, 7):
            rad = step * 18
            px1 = int(cx + math.cos(ang + rng.uniform(-0.25, 0.25)) * rad)
            py1 = int(cy + math.sin(ang + rng.uniform(-0.25, 0.25)) * rad)
            d.line([(px0, py0), (px1, py1)], fill=(22, 18, 16), width=3)
            px0, py0 = px1, py1
    return img


def make_cement_water(size=256):
    # 100% opaque dense grey concrete-sludge with subtle swirls & slow bubble rings
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, size, 66)
    n2 = fbm(size, size, 166)
    for y in range(size):
        for x in range(size):
            swirl = math.sin((x * 0.05) + n1[y][x] * 4.5) * 0.5 + 0.5
            v = n1[y][x] * 0.65 + n2[y][x] * 0.25 + swirl * 0.10
            r = 84 + 34 * v
            g = 87 + 34 * v
            b = 85 + 32 * v
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    # Subtle cement bubbles
    for _ in range(18):
        bx = rng.randint(16, size - 16)
        by = rng.randint(16, size - 16)
        br = rng.randint(4, 11)
        d.ellipse([bx - br, by - br, bx + br, by + br], outline=(132, 136, 132), width=1)
        d.ellipse([bx - br + 2, by - br + 2, bx + br - 2, by + br - 2], fill=(72, 76, 74))
    return img


def make_chem_lake(size=256):
    # Murky greenish-yellow chemical lake inspired by Reference Photo 1
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, size, 78)
    n2 = fbm(size, size, 178)
    for y in range(size):
        for x in range(size):
            v = n1[y][x]
            s = n2[y][x]
            r = 58 + 78 * v + (35 if s > 0.68 else 0)
            g = 76 + 96 * v + (42 if s > 0.68 else 0)
            b = 34 + 30 * (1 - v) + (28 if s < 0.25 else 0)  # subtle oil sheen
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for _ in range(14):
        bx = rng.randint(12, size - 12)
        by = rng.randint(12, size - 12)
        br = rng.randint(3, 9)
        d.ellipse([bx - br, by - br, bx + br, by + br], outline=(182, 212, 86), width=1)
    return img


def make_grass(size=256):
    img = Image.new("RGB", (size, size), (36, 58, 28))
    d = ImageDraw.Draw(img)
    for _ in range(420):
        x = rng.randint(0, size - 1)
        y = rng.randint(0, size - 1)
        h = rng.randint(14, 42)
        dx = rng.randint(-10, 10)
        g = rng.randint(68, 128)
        r = rng.randint(28, 66)
        b = rng.randint(18, 42)
        d.line([(x, y), (x + dx, y - h)], fill=(r, g, b), width=2)
    return img


def load_font(sz):
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    ]:
        if os.path.exists(p):
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def make_sign_zepasa(size=256):
    img = make_concrete(size, base=(138, 134, 124), stain=(98, 62, 34), seed=91, cracks=True)
    d = ImageDraw.Draw(img)
    d.rectangle([8, 8, size - 8, size - 8], outline=(62, 42, 28), width=6)
    d.rectangle([16, 18, size - 16, 98], fill=(34, 38, 42), outline=(140, 88, 44), width=3)
    f_big = load_font(42)
    f_med = load_font(18)
    f_sm = load_font(14)
    d.text((28, 34), "ZEPASA", fill=(215, 206, 186), font=f_big)
    d.rectangle([16, 110, size - 16, 166], fill=(155, 118, 28), outline=(30, 26, 20), width=3)
    d.text((24, 118), "DINHEIRO. FAMA.", fill=(24, 22, 18), font=f_med)
    d.text((68, 140), "HISTÓRIA.", fill=(24, 22, 18), font=f_med)
    d.text((24, 184), "RELÓGIOS • N2 • TECH", fill=(45, 42, 38), font=f_sm)
    d.text((24, 210), "PROIBIDA A ENTRADA", fill=(142, 36, 28), font=f_sm)
    return img


def make_sign_lab(size=256):
    # Weathered "LABORATÓRIO" plaque matching Reference Photo 1!
    img = make_concrete(size, base=(165, 152, 132), stain=(118, 60, 26), seed=105, cracks=True)
    d = ImageDraw.Draw(img)
    d.rectangle([6, 6, size - 6, size - 6], outline=(82, 44, 22), width=6)
    f_big = load_font(28)
    f_med = load_font(18)
    f_sm = load_font(14)
    d.rectangle([14, 16, size - 14, 78], fill=(182, 170, 148), outline=(92, 48, 24), width=4)
    d.text((22, 32), "LABORATÓRIO", fill=(68, 34, 18), font=f_big)
    # Hazard warning panel below
    d.rectangle([14, 92, size - 14, 164], fill=(196, 156, 24), outline=(28, 24, 18), width=4)
    d.text((34, 102), "PERIGO: RADIAÇÃO", fill=(22, 18, 14), font=f_med)
    d.text((28, 130), "GÁS CO2 / N2 LÍQUIDO", fill=(120, 20, 16), font=f_sm)
    d.rectangle([14, 178, size - 14, 240], fill=(128, 28, 24), outline=(210, 195, 170), width=3)
    d.text((32, 196), "ACESSO RESTRITO", fill=(235, 225, 200), font=f_med)
    return img


def make_computer_rack(size=256):
    # Inspired by Reference Photo 3 (rusted server cabinet + glowing green CRT monitor area)
    img = make_rust_metal(size)
    d = ImageDraw.Draw(img)
    d.rectangle([12, 12, size - 12, size - 12], fill=(32, 36, 34), outline=(112, 72, 42), width=4)
    # Glowing retro phosphor screen at top half
    d.rectangle([26, 26, size - 26, 128], fill=(14, 48, 28), outline=(76, 86, 78), width=4)
    f_sm = load_font(13)
    d.text((36, 36), "ZEPASA OS v3.4", fill=(78, 232, 118), font=f_sm)
    d.text((36, 56), "> PROJETO FÓSSIL", fill=(78, 232, 118), font=f_sm)
    d.text((36, 76), "> CO2: VAZAMENTO", fill=(232, 178, 56), font=f_sm)
    d.text((36, 96), "> STATUS: CRÍTICO", fill=(232, 78, 62), font=f_sm)
    # Server blades & LEDs at bottom half
    for y in range(142, size - 20, 18):
        d.rectangle([26, y, size - 26, y + 12], fill=(46, 50, 48), outline=(22, 24, 24))
        for lx in range(36, 100, 14):
            led = (60, 220, 90) if rng.random() > 0.35 else (220, 60, 40)
            d.rectangle([lx, y + 4, lx + 5, y + 8], fill=led)
    return img


def make_gold_loot(size=256):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, size, 123)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            r = 188 + 62 * v
            g = 148 + 58 * v
            b = 34 + 34 * v
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    # Watch dial & gears detail
    cx, cy = size // 2, size // 2
    d.ellipse([36, 36, size - 36, size - 36], fill=(235, 226, 198), outline=(168, 122, 24), width=10)
    d.line([(cx, cy), (cx, 66)], fill=(36, 28, 18), width=5)
    d.line([(cx, cy), (cx + 48, cy + 16)], fill=(36, 28, 18), width=4)
    return img


def make_creature_skin(size=256):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, size, 144)
    n2 = fbm(size, size, 244)
    for y in range(size):
        for x in range(size):
            v = n1[y][x]
            s = n2[y][x]
            r = 56 + 44 * v + (60 if s > 0.72 else 0)
            g = 68 + 52 * v + (95 if s > 0.72 else 0)  # irradiated glowing veins
            b = 46 + 24 * v
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for _ in range(80):
        x, y = rng.randint(0, size - 1), rng.randint(0, size - 1)
        d.ellipse([x - 5, y - 5, x + 5, y + 5], outline=(30, 38, 24))
    return img


def make_police_uniform(size=256):
    img = Image.new("RGB", (size, size), (24, 34, 56))
    d = ImageDraw.Draw(img)
    # High-vis reflective tactical vest stripes + badge
    d.rectangle([0, 96, size, 120], fill=(195, 205, 58))
    d.rectangle([0, 140, size, 156], fill=(195, 205, 58))
    d.rectangle([86, 34, 170, 74], fill=(16, 22, 38), outline=(190, 195, 205), width=2)
    f = load_font(20)
    d.text((92, 42), "POLÍCIA", fill=(235, 238, 245), font=f)
    return img


def make_subsoil_concrete(size=256):
    return make_concrete(size, base=(74, 78, 72), stain=(42, 54, 36), seed=155, cracks=True, damp=True)


def encode_pkm_mipmaps(name, img):
    """
    Encode 256 -> 128 -> 64 -> 32 -> 16 -> 8 -> 4 into a single packed binary
    .mkm (custom tiny container: magic 'ZPKM', uint16 w, uint16 h, uint16 levels,
    followed by raw ETC1/ETC2 compressed bytes for each mip level!).
    """
    levels = []
    cur = img.convert("RGB")
    w, h = cur.size
    lvl_idx = 0
    while w >= 4 and h >= 4:
        png_path = os.path.join(TMP_TEX, f"{name}_m{lvl_idx}.png")
        pkm_path = os.path.join(TMP_TEX, f"{name}_m{lvl_idx}.pkm")
        cur.save(png_path)
        subprocess.run([ETC1TOOL, png_path, "--encode", "-o", pkm_path], check=True, stdout=subprocess.DEVNULL)
        with open(pkm_path, "rb") as f:
            raw = f.read()
        # Strip standard 16-byte PKM header to keep pure ETC1/ETC2 blocks
        payload = raw[16:]
        levels.append((w, h, payload))
        if w == 4 and h == 4:
            break
        w = max(4, w // 2)
        h = max(4, h // 2)
        cur = cur.resize((w, h), Image.Resampling.BILINEAR)
        lvl_idx += 1

    out_path = os.path.join(TEX_DIR, f"{name}.zpkm")
    with open(out_path, "wb") as f:
        f.write(b"ZPKM")
        f.write(struct.pack("<HHH", img.size[0], img.size[1], len(levels)))
        for lw, lh, payload in levels:
            f.write(struct.pack("<HHI", lw, lh, len(payload)))
            f.write(payload)
    return out_path


def generate_textures():
    textures = {
        "concrete_dirty": make_concrete(256, (132, 130, 120), (74, 82, 54), seed=11),
        "brick_factory": make_brick(256),
        "rust_metal": make_rust_metal(256),
        "frost_pipe": make_frost_pipe(256),
        "fragile_floor": make_fragile_floor(256),
        "cement_water": make_cement_water(256),
        "chem_lake": make_chem_lake(256),
        "grass_overgrown": make_grass(256),
        "sign_zepasa": make_sign_zepasa(256),
        "sign_lab": make_sign_lab(256),
        "computer_rack": make_computer_rack(256),
        "gold_loot": make_gold_loot(256),
        "creature_skin": make_creature_skin(256),
        "police_uniform": make_police_uniform(256),
        "subsoil_concrete": make_subsoil_concrete(256),
    }
    for name, img in textures.items():
        path = encode_pkm_mipmaps(name, img)
        print(f"[TEX] Generated ETC2 mipmapped {name} -> {os.path.getsize(path)} bytes")


def generate_icons():
    # Crisp industrial Zepasa app icon
    base = Image.new("RGB", (192, 192), (24, 28, 26))
    d = ImageDraw.Draw(base)
    d.rectangle([8, 8, 184, 184], fill=(38, 42, 36), outline=(196, 152, 36), width=8)
    # Factory silhouette
    d.rectangle([28, 72, 164, 168], fill=(92, 58, 44), outline=(28, 22, 18), width=3)
    for wx in range(42, 156, 28):
        for wy in range(86, 150, 26):
            d.rectangle([wx, wy, wx + 16, wy + 16], fill=(18, 24, 22))
    # Radiation glow under factory
    d.rectangle([28, 152, 164, 172], fill=(118, 152, 46))
    f_big = load_font(34)
    f_sm = load_font(15)
    d.text((24, 24), "ZEPASA", fill=(235, 222, 182), font=f_big)
    d.text((34, 155), "PROJETO", fill=(18, 24, 16), font=f_sm)

    for folder, sz in [("mipmap-hdpi", 72), ("mipmap-xhdpi", 96), ("mipmap-xxhdpi", 144)]:
        p = os.path.join(ROOT, "res", folder, "ic_launcher.png")
        base.resize((sz, sz), Image.Resampling.LANCZOS).save(p)
        print(f"[ICON] Generated {p}")


def write_wav(name, samples, sr=22050):
    path = os.path.join(SFX_DIR, f"{name}.wav")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        buf = bytearray()
        for s in samples:
            v = max(-32767, min(32767, int(s * 32767)))
            buf += struct.pack("<h", v)
        wf.writeframes(buf)
    print(f"[SFX] Generated {name}.wav ({len(samples)} samples)")


def generate_sfx():
    sr = 22050

    # 1. Footstep concrete (short punchy thud)
    n = int(sr * 0.14)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 36.0)
        tone = math.sin(2 * math.pi * (95 - 50 * t) * t) * 0.65
        grit = rng.uniform(-1, 1) * 0.35 * math.exp(-t * 55.0)
        s.append((tone + grit) * env * 0.8)
    write_wav("step_concrete", s)

    # 2. Footstep grass (rustling high-pass noise)
    n = int(sr * 0.22)
    s = []
    prev = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * i / n) * math.exp(-t * 6.0)
        w = rng.uniform(-1, 1)
        hp = w - prev * 0.75
        prev = w
        s.append(hp * env * 0.7)
    write_wav("step_grass", s)

    # 3. Footstep sludge (heavy squelch in água-cimento)
    n = int(sr * 0.26)
    s = []
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * i / n) * math.exp(-t * 5.0)
        bub = math.sin(2 * math.pi * (140 + 260 * math.sin(t * 28)) * t) * 0.45
        sl = rng.uniform(-1, 1) * 0.45
        s.append((bub + sl) * env * 0.85)
    write_wav("step_sludge", s)

    # 4. Metal creak / crack warning
    n = int(sr * 0.55)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 4.5) * (0.6 + 0.4 * math.sin(t * 42))
        f = 180 + 95 * math.sin(t * 11) + 40 * math.sin(t * 37)
        val = (math.sin(2 * math.pi * f * t) + 0.5 * math.sin(2 * math.pi * f * 2.7 * t)) * 0.5
        crack = rng.uniform(-1, 1) * (0.4 if int(t * 25) % 4 == 0 else 0.1)
        s.append((val + crack) * env * 0.75)
    write_wav("creak", s)

    # 5. Floor / ceiling collapse crash (huge low rumble + debris)
    n = int(sr * 1.15)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 2.6)
        w = rng.uniform(-1, 1)
        lp = lp * 0.82 + w * 0.18
        boom = math.sin(2 * math.pi * (55 * math.exp(-t * 2.0) + 28) * t) * math.exp(-t * 4.0)
        debris = w * 0.45 * math.exp(-t * 3.5) * (0.5 + 0.5 * math.sin(t * 55))
        s.append((lp * 1.2 + boom * 0.9 + debris) * env * 0.85)
    write_wav("collapse", s)

    # 6. Vacuum chamber decompression "PSSSHHH!"
    n = int(sr * 1.30)
    s = []
    prev = 0.0
    for i in range(n):
        t = i / sr
        attack = min(1.0, t / 0.04)
        env = attack * math.exp(-t * 2.2)
        w = rng.uniform(-1, 1)
        hp = w - prev * 0.65
        prev = w
        pop = math.sin(2 * math.pi * 120 * t) * math.exp(-t * 45.0) * 0.9
        whistle = math.sin(2 * math.pi * (2400 - 1100 * t) * t) * 0.12 * env
        s.append((hp * 0.95 * env + pop + whistle) * 0.85)
    write_wav("vacuum_pssh", s)

    # 7. Geiger click (ultra sharp impulse)
    n = int(sr * 0.025)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 260.0)
        v = (math.sin(2 * math.pi * 3200 * t) + rng.uniform(-0.8, 0.8)) * env
        s.append(v * 0.9)
    write_wav("geiger_click", s)

    # 8. Water drip (infiltration ping)
    n = int(sr * 0.16)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 28.0)
        f = 780 + 1850 * t
        s.append(math.sin(2 * math.pi * f * t) * env * 0.7)
    write_wav("drip", s)

    # 9. Electric spark
    n = int(sr * 0.28)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 14.0) * (1.0 if int(t * 60) % 2 == 0 else 0.35)
        buzz = math.sin(2 * math.pi * 120 * t) * 0.35 + rng.uniform(-1, 1) * 0.65
        s.append(buzz * env * 0.8)
    write_wav("spark", s)

    # 10. Gold watch alarm ring (high-pitched metallic beep-beep)
    n = int(sr * 0.65)
    s = []
    for i in range(n):
        t = i / sr
        pulse = 1.0 if (int(t * 10) % 2 == 0) else 0.0
        v = math.sin(2 * math.pi * 2680 * t) + 0.4 * math.sin(2 * math.pi * 5360 * t)
        s.append(v * pulse * 0.55)
    write_wav("watch_alarm", s)

    # 11. Snake hiss / strike
    n = int(sr * 0.50)
    s = []
    prev = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * i / n) * (0.7 + 0.3 * math.sin(t * 35))
        w = rng.uniform(-1, 1)
        hp = w - prev * 0.85
        prev = w
        s.append(hp * env * 0.85)
    write_wav("snake_hiss", s)

    # 12. Police radio chatter / alert squelch + whistle
    n = int(sr * 0.75)
    s = []
    for i in range(n):
        t = i / sr
        if t < 0.12 or t > 0.62:
            # Radio squelch burst
            s.append(rng.uniform(-0.7, 0.7) * 0.55)
        else:
            # Urgent dual-tone alert
            f = 880 if int(t * 8) % 2 == 0 else 1180
            s.append((math.sin(2 * math.pi * f * t) * 0.45 + rng.uniform(-0.2, 0.2)) * 0.75)
    write_wav("police_alert", s)

    # 13. Radiation creature deformed dinosaur roar
    n = int(sr * 1.10)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / sr
        env = min(1.0, t / 0.12) * math.exp(-t * 1.7)
        f = 135 - 55 * t + 24 * math.sin(t * 28)
        growl = math.sin(2 * math.pi * f * t) + 0.6 * math.sin(2 * math.pi * f * 1.52 * t)
        growl = math.tanh(growl * 1.8)
        w = rng.uniform(-1, 1)
        lp = lp * 0.7 + w * 0.3
        s.append((growl * 0.7 + lp * 0.45) * env * 0.85)
    write_wav("creature_roar", s)

    # 14. Gas hiss (N2 / CO2)
    n = int(sr * 0.60)
    s = []
    prev = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * i / n)
        w = rng.uniform(-1, 1)
        hp = w - prev * 0.6
        prev = w
        s.append(hp * env * 0.55)
    write_wav("gas_hiss", s)

    # 15. Computer boot / cooler chime
    n = int(sr * 0.45)
    s = []
    for i in range(n):
        t = i / sr
        f = 520 if t < 0.15 else (780 if t < 0.30 else 1040)
        env = math.exp(-(t % 0.15) * 14.0)
        s.append(math.sin(2 * math.pi * f * t) * env * 0.55)
    write_wav("computer_boot", s)

    # 16. Pickup / drop thump
    n = int(sr * 0.12)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 32.0)
        s.append(math.sin(2 * math.pi * (240 + 180 * t) * t) * env * 0.6)
    write_wav("pickup", s)

    # 17. Fossil crack
    n = int(sr * 0.30)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 16.0)
        snap = (rng.uniform(-1, 1) * 0.8 + math.sin(2 * math.pi * 620 * t) * 0.4) * env
        s.append(snap * 0.9)
    write_wav("fossil_crack", s)

    # 18. Radio PTT squelch beep
    n = int(sr * 0.12)
    s = []
    for i in range(n):
        t = i / sr
        s.append((math.sin(2 * math.pi * 1480 * t) * 0.35 + rng.uniform(-0.4, 0.4)) * 0.65)
    write_wav("radio_click", s)

    # 19. CO2 heavy gasp
    n = int(sr * 0.55)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * i / n) ** 1.5
        w = rng.uniform(-1, 1)
        lp = lp * 0.85 + w * 0.15
        s.append(lp * env * 0.95)
    write_wav("co2_breath", s)


if __name__ == "__main__":
    generate_textures()
    generate_icons()
    generate_sfx()
    print("[ASSETS] All assets generated successfully!")
