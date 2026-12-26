#!/usr/bin/env python3
"""
High-Definition Mobile Asset Generator for Projeto Zepasa v1.1.0.
Generates:
  1. Crisp 512x512 richly detailed RGBA/RGB PNG textures (loaded with GL_LINEAR_MIPMAP_LINEAR)
     inspired directly by the 3 Zepasa reference artworks.
  2. App launcher icons (hdpi/xhdpi/xxhdpi)
  3. 19 procedural 16-bit WAV sound effects
"""
import math
import os
import random
import struct
import wave
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(ROOT, "assets", "textures")
SFX_DIR = os.path.join(ROOT, "assets", "sfx")

os.makedirs(TEX_DIR, exist_ok=True)
os.makedirs(SFX_DIR, exist_ok=True)

rng = random.Random(202699)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(v)))


def load_font(sz):
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    ]:
        if os.path.exists(p):
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def noise_grid(size, cell, seed):
    r = random.Random(seed)
    g = max(2, size // cell)
    vals = [[r.random() for _ in range(g)] for _ in range(g)]
    out = [[0.0] * size for _ in range(size)]
    for y in range(size):
        fy = (y / float(cell))
        y0 = int(fy) % g
        y1 = (y0 + 1) % g
        ty = fy - int(fy)
        ty = ty * ty * (3 - 2 * ty)
        for x in range(size):
            fx = (x / float(cell))
            x0 = int(fx) % g
            x1 = (x0 + 1) % g
            tx = fx - int(fx)
            tx = tx * tx * (3 - 2 * tx)
            a = vals[y0][x0] * (1 - tx) + vals[y0][x1] * tx
            b = vals[y1][x0] * (1 - tx) + vals[y1][x1] * tx
            out[y][x] = a * (1 - ty) + b * ty
    return out


def fbm(size, seed):
    n1 = noise_grid(size, size // 8, seed)
    n2 = noise_grid(size, size // 16, seed + 17)
    n3 = noise_grid(size, size // 32, seed + 53)
    out = [[0.0] * size for _ in range(size)]
    for y in range(size):
        for x in range(size):
            out[y][x] = n1[y][x] * 0.52 + n2[y][x] * 0.32 + n3[y][x] * 0.16
    return out


def make_concrete(size=512, base=(134, 132, 122), moss=(54, 72, 42), grime=(52, 48, 42), seed=10, damp=False, panels=True):
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, seed)
    n2 = fbm(size, seed + 99)
    for y in range(size):
        y_frac = y / float(size)
        for x in range(size):
            v = n[y][x]
            s = n2[y][x]
            # Fine plaster micro-grain
            grain = ((x * 37 ^ y * 91) & 15) - 7.5
            r = base[0] * (0.72 + 0.48 * v) + grain * 0.8
            g = base[1] * (0.72 + 0.48 * v) + grain * 0.8
            b = base[2] * (0.72 + 0.48 * v) + grain * 0.8
            # Peeling plaster / grime patches
            if s > 0.58:
                t = (s - 0.58) / 0.42
                r = r * (1 - t * 0.65) + moss[0] * (t * 0.65)
                g = g * (1 - t * 0.65) + moss[1] * (t * 0.65)
                b = b * (1 - t * 0.65) + moss[2] * (t * 0.65)
            elif s < 0.28:
                t = (0.28 - s) / 0.28
                r = r * (1 - t * 0.45) + grime[0] * (t * 0.45)
                g = g * (1 - t * 0.45) + grime[1] * (t * 0.45)
                b = b * (1 - t * 0.45) + grime[2] * (t * 0.45)
            # Vertical water drip streaks + bottom damp AO
            streak = math.sin(x * 0.11 + n[y][x] * 3.0) * 0.5 + 0.5
            if streak > 0.82:
                dark = 0.82
                r *= dark; g *= dark; b *= dark
            if damp and y_frac > 0.55:
                dt = (y_frac - 0.55) / 0.45
                r *= (1 - 0.42 * dt)
                g *= (1 - 0.36 * dt)
                b *= (1 - 0.38 * dt)
            px[x, y] = (clamp(r), clamp(g), clamp(b))

    d = ImageDraw.Draw(img)
    if panels:
        # Architectural concrete formwork seams + tie holes
        for py in (0, size // 2):
            d.line([(0, py), (size, py)], fill=(38, 36, 34), width=3)
            d.line([(0, py + 3), (size, py + 3)], fill=(165, 162, 152), width=1)
        for px_line in (0, size // 2):
            d.line([(px_line, 0), (px_line, size)], fill=(44, 42, 38), width=2)
        for hx in (size // 4, 3 * size // 4):
            for hy in (size // 4, 3 * size // 4):
                d.ellipse([hx - 5, hy - 5, hx + 5, hy + 5], fill=(32, 30, 28), outline=(92, 88, 82))
    # Cracks
    for _ in range(7):
        cx, cy = rng.randint(20, size - 20), rng.randint(20, size - 20)
        for _ in range(12):
            nx = cx + rng.randint(-22, 22)
            ny = cy + rng.randint(-22, 22)
            d.line([(cx, cy), (nx, ny)], fill=(28, 26, 24), width=2)
            cx, cy = nx, ny
    return img


def make_brick_factory(size=512):
    # Industrial weathered red-brown factory brick with dark mortar, concrete pilaster strip, and ivy moss
    img = make_concrete(size, base=(86, 82, 74), moss=(42, 68, 34), seed=21, panels=False)
    d = ImageDraw.Draw(img)
    bh = 24
    bw = 56
    for row in range(size // bh + 1):
        y = row * bh
        off = (bw // 2) if (row % 2 == 1) else 0
        for col in range(-1, size // bw + 2):
            x = col * bw + off
            sh = rng.randint(-22, 20)
            # Weathered red/terracotta/brown brick variation
            br = clamp(128 + sh)
            bg = clamp(66 + sh * 0.65)
            bb = clamp(48 + sh * 0.5)
            d.rectangle([x + 3, y + 3, x + bw - 3, y + bh - 3], fill=(br, bg, bb))
            # Top bevel highlight & bottom shadow
            d.line([(x + 3, y + 3), (x + bw - 3, y + 3)], fill=(clamp(br + 24), clamp(bg + 18), clamp(bb + 14)), width=1)
            d.line([(x + 3, y + bh - 3), (x + bw - 3, y + bh - 3)], fill=(clamp(br - 32), clamp(bg - 22), clamp(bb - 18)), width=2)
    # Ivy & moss creeping over brick (like Reference Photo 2!)
    n = fbm(size, 202)
    px = img.load()
    for y in range(size):
        for x in range(size):
            if n[y][x] > 0.62:
                r, g, b = px[x, y]
                t = min(1.0, (n[y][x] - 0.62) / 0.28)
                px[x, y] = (
                    clamp(r * (1 - t * 0.72) + 38 * t * 0.72),
                    clamp(g * (1 - t * 0.72) + 86 * t * 0.72),
                    clamp(b * (1 - t * 0.72) + 32 * t * 0.72),
                )
    return img


def make_rust_metal(size=512):
    # Industrial corrugated / riveted steel plate with rich orange-brown oxidation (like Reference Photo 1 door!)
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, 33)
    n2 = fbm(size, 77)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            rust = n2[y][x]
            # Brushed steel grain
            brush = math.sin(y * 0.45) * 6.0
            r = 76 * (0.7 + 0.5 * v) + brush
            g = 80 * (0.7 + 0.5 * v) + brush
            b = 84 * (0.7 + 0.5 * v) + brush
            if rust > 0.36:
                t = min(1.0, (rust - 0.36) / 0.50)
                r = r * (1 - t) + (148 + 42 * v) * t
                g = g * (1 - t) + (64 + 26 * v) * t
                b = b * (1 - t) + (26 + 14 * v) * t
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    # Heavy industrial door frame & recessed panels
    d.rectangle([4, 4, size - 5, size - 5], outline=(34, 24, 18), width=6)
    d.rectangle([14, 14, size - 15, size - 15], outline=(118, 72, 42), width=2)
    d.line([(0, size // 2), (size, size // 2)], fill=(38, 28, 22), width=5)
    d.line([(0, size // 2 + 4), (size, size // 2 + 4)], fill=(142, 86, 48), width=2)
    for rx in (24, size - 24):
        for ry in range(28, size, 48):
            d.ellipse([rx - 6, ry - 6, rx + 6, ry + 6], fill=(32, 24, 20), outline=(165, 98, 52), width=2)
            d.ellipse([rx - 3, ry - 4, rx, ry - 1], fill=(195, 140, 96))
    return img


def make_frost_pipe(size=512):
    # Frosted cryogenic N2 metal pipes with crystalline ice crust & cold cyan-blue sheen
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, 44)
    n2 = fbm(size, 88)
    for y in range(size):
        for x in range(size):
            v = n[y][x]
            ice = n2[y][x]
            r = 86 + 52 * v
            g = 114 + 58 * v
            b = 138 + 66 * v
            if ice > 0.36:
                t = min(1.0, (ice - 0.36) / 0.45)
                sparkle = 18 if ((x * 13 ^ y * 29) & 31) == 0 else 0
                r = r * (1 - t) + (226 + sparkle) * t
                g = g * (1 - t) + (242 + sparkle) * t
                b = b * (1 - t) + (254 + sparkle) * t
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for y in range(0, size, 96):
        d.rectangle([0, y, size, y + 10], fill=(56, 78, 96))
        d.line([(0, y + 11), (size, y + 11)], fill=(224, 242, 255), width=3)
    return img


def make_fragile_floor(size=512):
    # Cracked concrete + exposed rebar + black/yellow hazard border so players clearly read fragile slabs!
    img = make_concrete(size, base=(116, 108, 98), moss=(96, 62, 38), seed=55, panels=False)
    d = ImageDraw.Draw(img)
    # Metal rebar grid peeking through
    for i in range(0, size, 48):
        d.line([(i, 0), (i, size)], fill=(68, 48, 36), width=3)
        d.line([(0, i), (size, i)], fill=(68, 48, 36), width=3)
    # Crisp industrial yellow/black caution border
    d.rectangle([0, 0, size - 1, 24], fill=(28, 24, 20))
    d.rectangle([0, size - 25, size - 1, size - 1], fill=(28, 24, 20))
    for i in range(-size, size * 2, 36):
        d.polygon([(i, 0), (i + 18, 0), (i + 34, 24), (i + 16, 24)], fill=(214, 162, 28))
        d.polygon([(i, size - 24), (i + 18, size - 24), (i + 34, size), (i + 16, size)], fill=(214, 162, 28))
    # Deep dramatic structural fractures in center
    cx, cy = size // 2, size // 2
    for ang in [0.15, 0.85, 1.55, 2.35, 3.1, 3.9, 4.75, 5.55]:
        px0, py0 = cx, cy
        for step in range(1, 10):
            rad = step * 24
            px1 = int(cx + math.cos(ang + rng.uniform(-0.22, 0.22)) * rad)
            py1 = int(cy + math.sin(ang + rng.uniform(-0.22, 0.22)) * rad)
            d.line([(px0, py0), (px1, py1)], fill=(18, 14, 12), width=max(2, 7 - step // 2))
            d.line([(px0 + 2, py0 + 2), (px1 + 2, py1 + 2)], fill=(165, 152, 138), width=1)
            px0, py0 = px1, py1
    return img


def make_cement_water(size=512):
    # Opaque dense grey-green concrete sludge with swirls, grit, and trapped bubbles!
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, 66)
    n2 = fbm(size, 166)
    for y in range(size):
        for x in range(size):
            swirl = math.sin(x * 0.032 + n1[y][x] * 5.2) * 0.5 + 0.5
            v = n1[y][x] * 0.60 + n2[y][x] * 0.25 + swirl * 0.15
            r = 82 + 42 * v
            g = 86 + 44 * v
            b = 83 + 40 * v
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for _ in range(36):
        bx = rng.randint(24, size - 24)
        by = rng.randint(24, size - 24)
        br = rng.randint(5, 16)
        d.ellipse([bx - br, by - br, bx + br, by + br], outline=(146, 152, 148), width=2)
        d.ellipse([bx - br + 3, by - br + 3, bx + br - 3, by + br - 3], fill=(64, 68, 66))
        d.ellipse([bx - br // 2, by - br // 2, bx - br // 4, by - br // 4], fill=(182, 188, 184))
    return img


def make_chem_lake(size=512):
    # Murky greenish-yellow chemical lake with oily iridescent sheen (matching Reference Photo 1!)
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, 78)
    n2 = fbm(size, 178)
    for y in range(size):
        for x in range(size):
            v = n1[y][x]
            s = n2[y][x]
            r = 52 + 88 * v + (42 if s > 0.66 else 0)
            g = 74 + 112 * v + (48 if s > 0.66 else 0)
            b = 26 + 30 * (1 - v) + (48 if s < 0.24 else 0)
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for _ in range(32):
        bx = rng.randint(18, size - 18)
        by = rng.randint(18, size - 18)
        br = rng.randint(4, 14)
        d.ellipse([bx - br, by - br, bx + br, by + br], outline=(196, 232, 92), width=2)
    return img


def make_grass(size=512):
    # Rich layered wild weeds, ferns, and moss
    img = Image.new("RGB", (size, size), (28, 48, 22))
    d = ImageDraw.Draw(img)
    for _ in range(1100):
        x = rng.randint(0, size - 1)
        y = rng.randint(0, size - 1)
        h = rng.randint(24, 82)
        dx = rng.randint(-18, 18)
        g = rng.randint(68, 148)
        r = rng.randint(28, 76)
        b = rng.randint(16, 42)
        d.line([(x, y), (x + dx, y - h)], fill=(r, g, b), width=rng.randint(2, 4))
    return img


def make_sign_zepasa(size=512):
    img = make_concrete(size, base=(142, 136, 124), moss=(96, 56, 28), seed=91, panels=False)
    d = ImageDraw.Draw(img)
    d.rectangle([14, 14, size - 14, size - 14], outline=(68, 42, 24), width=10)
    d.rectangle([28, 30, size - 28, 190], fill=(28, 34, 38), outline=(168, 108, 46), width=6)
    f_huge = load_font(88)
    f_med = load_font(34)
    f_sm = load_font(24)
    d.text((52, 62), "ZEPASA", fill=(232, 220, 190), font=f_huge)
    d.rectangle([28, 212, size - 28, 326], fill=(184, 138, 28), outline=(24, 20, 16), width=5)
    d.text((48, 226), "DINHEIRO. FAMA.", fill=(20, 18, 14), font=f_med)
    d.text((134, 272), "HISTÓRIA.", fill=(20, 18, 14), font=f_med)
    d.text((48, 362), "RELÓGIOS • NITROGÊNIO • TECH", fill=(36, 32, 28), font=f_sm)
    d.rectangle([28, 412, size - 28, 474], fill=(138, 28, 24), outline=(228, 216, 192), width=4)
    d.text((58, 428), "ÁREA INTERDITADA — POLÍCIA", fill=(242, 232, 210), font=f_sm)
    return img


def make_sign_lab(size=512):
    # Exact Reference Photo 1 "LABORATÓRIO" rusted enamel sign + radiation warning!
    img = make_concrete(size, base=(174, 162, 140), moss=(124, 58, 24), seed=105, panels=False)
    d = ImageDraw.Draw(img)
    d.rectangle([12, 12, size - 12, size - 12], outline=(82, 42, 20), width=10)
    f_big = load_font(56)
    f_med = load_font(32)
    f_sm = load_font(24)
    d.rectangle([24, 26, size - 24, 152], fill=(192, 180, 154), outline=(92, 46, 22), width=7)
    d.text((44, 56), "LABORATÓRIO", fill=(68, 32, 16), font=f_big)
    d.rectangle([24, 178, size - 24, 328], fill=(214, 168, 24), outline=(24, 20, 14), width=6)
    d.text((62, 196), "☢ PERIGO: RADIAÇÃO", fill=(20, 18, 12), font=f_med)
    d.text((48, 256), "GÁS CO2  •  N2 LÍQUIDO", fill=(134, 22, 18), font=f_sm)
    d.rectangle([24, 356, size - 24, 476], fill=(136, 26, 22), outline=(224, 212, 188), width=5)
    d.text((78, 396), "ACESSO RESTRITO", fill=(242, 232, 210), font=f_med)
    return img


def make_computer_rack(size=512):
    # Reference Photo 3 inspired rusted supercomputer cabinet with glowing CRT + server blades & cables
    img = make_rust_metal(size)
    d = ImageDraw.Draw(img)
    d.rectangle([22, 22, size - 22, size - 22], fill=(26, 30, 28), outline=(128, 78, 42), width=8)
    # Glowing retro CRT screen
    d.rectangle([48, 48, size - 48, 250], fill=(10, 44, 24), outline=(74, 86, 78), width=8)
    # CRT scanlines
    for sy in range(52, 246, 4):
        d.line([(52, sy), (size - 52, sy)], fill=(16, 62, 34), width=1)
    f_sm = load_font(24)
    d.text((68, 66), "ZEPASA OS v3.4", fill=(88, 246, 132), font=f_sm)
    d.text((68, 106), "> PROJETO FÓSSIL", fill=(88, 246, 132), font=f_sm)
    d.text((68, 146), "> CO2: VAZAMENTO", fill=(246, 192, 62), font=f_sm)
    d.text((68, 186), "> RADIAÇÃO: CRÍTICA", fill=(246, 86, 68), font=f_sm)
    # Server blades, vent grilles, cables, LEDs
    for y in range(274, size - 36, 36):
        d.rectangle([48, y, size - 48, y + 24], fill=(42, 46, 44), outline=(18, 20, 20), width=2)
        for vx in range(240, size - 64, 14):
            d.line([(vx, y + 4), (vx, y + 20)], fill=(20, 22, 22), width=3)
        for lx in range(66, 200, 24):
            led = (64, 238, 96) if rng.random() > 0.35 else (238, 64, 44)
            d.ellipse([lx, y + 6, lx + 11, y + 17], fill=led)
    return img


def make_gold_loot(size=512):
    # Brushed luxury 24k gold + ornate watch dial face
    img = Image.new("RGB", (size, size))
    px = img.load()
    n = fbm(size, 123)
    for y in range(size):
        sheen = math.sin(y * 0.06) * 16.0
        for x in range(size):
            v = n[y][x]
            r = 196 + 56 * v + sheen
            g = 154 + 54 * v + sheen * 0.8
            b = 34 + 34 * v
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    cx, cy = size // 2, size // 2
    d.ellipse([64, 64, size - 64, size - 64], fill=(242, 234, 208), outline=(168, 118, 22), width=18)
    d.ellipse([86, 86, size - 86, size - 86], outline=(112, 82, 28), width=4)
    for h in range(12):
        a = h * math.pi / 6.0
        d.line([(cx + math.cos(a) * 124, cy + math.sin(a) * 124),
                (cx + math.cos(a) * 150, cy + math.sin(a) * 150)], fill=(36, 28, 18), width=6)
    d.line([(cx, cy), (cx, 128)], fill=(28, 22, 14), width=10)
    d.line([(cx, cy), (cx + 96, cy + 32)], fill=(28, 22, 14), width=8)
    d.ellipse([cx - 12, cy - 12, cx + 12, cy + 12], fill=(176, 128, 26))
    return img


def make_creature_skin(size=512):
    # Mutated scaly reptilian hide with glowing bioluminescent irradiated veins
    img = Image.new("RGB", (size, size))
    px = img.load()
    n1 = fbm(size, 144)
    n2 = fbm(size, 244)
    for y in range(size):
        for x in range(size):
            v = n1[y][x]
            s = n2[y][x]
            r = 46 + 44 * v + (75 if s > 0.70 else 0)
            g = 62 + 58 * v + (135 if s > 0.70 else 0)
            b = 38 + 24 * v + (22 if s > 0.70 else 0)
            px[x, y] = (clamp(r), clamp(g), clamp(b))
    d = ImageDraw.Draw(img)
    for y in range(0, size, 24):
        off = 12 if (y // 24) % 2 else 0
        for x in range(0, size, 24):
            d.arc([x + off - 12, y - 12, x + off + 12, y + 12], 0, 180, fill=(24, 34, 20), width=2)
    return img


def make_police_uniform(size=512):
    img = Image.new("RGB", (size, size), (20, 30, 52))
    d = ImageDraw.Draw(img)
    # Fabric texture + tactical vest pockets + reflective high-vis bands + gold badge
    for y in range(0, size, 8):
        d.line([(0, y), (size, y)], fill=(24, 36, 62), width=2)
    d.rectangle([0, 190, size, 226], fill=(212, 226, 64))
    d.rectangle([0, 250, size, 276], fill=(212, 226, 64))
    d.rectangle([140, 62, 372, 146], fill=(14, 20, 36), outline=(210, 216, 228), width=5)
    f = load_font(44)
    d.text((168, 78), "POLÍCIA", fill=(240, 244, 250), font=f)
    # Gold shield badge
    d.polygon([(80, 74), (112, 74), (118, 114), (96, 136), (74, 114)], fill=(224, 184, 48), outline=(120, 88, 18))
    return img


def make_subsoil_concrete(size=512):
    return make_concrete(size, base=(68, 74, 66), moss=(36, 56, 32), grime=(28, 30, 28), seed=155, damp=True)


def make_fossil_stone(size=512):
    # Ancient amber/limestone matrix with sculpted dinosaur bone ivory ribs
    img = make_concrete(size, base=(146, 128, 96), moss=(96, 76, 48), grime=(72, 56, 36), seed=311, panels=False)
    d = ImageDraw.Draw(img)
    # Spine + ribs silhouette
    d.line([(64, size // 2), (size - 64, size // 2)], fill=(238, 228, 198), width=22)
    for rx in range(110, size - 100, 44):
        d.arc([rx - 20, 120, rx + 24, size - 120], 240, 120, fill=(232, 220, 186), width=14)
    # Skull shape on right
    d.ellipse([size - 165, size // 2 - 58, size - 48, size // 2 + 52], fill=(242, 232, 202), outline=(88, 72, 48), width=6)
    d.ellipse([size - 122, size // 2 - 28, size - 90, size // 2 + 4], fill=(42, 34, 24))
    return img


def make_window_wall(size=512):
    # Zepasa brick facade with dark broken industrial multi-pane window frames (Reference Photo 2!)
    img = make_brick_factory(size)
    d = ImageDraw.Draw(img)
    # Concrete horizontal lintel & sill
    d.rectangle([0, 0, size, 44], fill=(138, 134, 124), outline=(56, 54, 48), width=3)
    d.rectangle([0, size - 44, size, size], fill=(132, 128, 118), outline=(56, 54, 48), width=3)
    # Two large recessed broken factory windows
    for wx0, wx1 in [(36, 232), (280, 476)]:
        d.rectangle([wx0, 68, wx1, size - 68], fill=(14, 18, 20), outline=(44, 46, 48), width=8)
        # Iron muntin grid
        for gx in range(wx0 + 48, wx1, 48):
            d.line([(gx, 68), (gx, size - 68)], fill=(54, 58, 56), width=4)
        for gy in range(68 + 64, size - 68, 64):
            d.line([(wx0, gy), (wx1, gy)], fill=(54, 58, 56), width=4)
        # Jagged remaining glass shards reflecting overcast sky
        d.polygon([(wx0 + 8, 76), (wx0 + 62, 76), (wx0 + 28, 148)], fill=(96, 114, 118))
        d.polygon([(wx1 - 8, size - 76), (wx1 - 74, size - 76), (wx1 - 24, size - 165)], fill=(86, 102, 106))
    return img


def generate_textures():
    # Clean old .zpkm so APK only carries crisp 512x512 PNGs
    for fn in os.listdir(TEX_DIR):
        if fn.endswith(".zpkm") or fn.endswith(".png"):
            os.remove(os.path.join(TEX_DIR, fn))

    textures = {
        "concrete_dirty": make_concrete(512, (138, 135, 124), (58, 78, 44), (56, 52, 46), seed=11),
        "brick_factory": make_brick_factory(512),
        "rust_metal": make_rust_metal(512),
        "frost_pipe": make_frost_pipe(512),
        "fragile_floor": make_fragile_floor(512),
        "cement_water": make_cement_water(512),
        "chem_lake": make_chem_lake(512),
        "grass_overgrown": make_grass(512),
        "sign_zepasa": make_sign_zepasa(512),
        "sign_lab": make_sign_lab(512),
        "computer_rack": make_computer_rack(512),
        "gold_loot": make_gold_loot(512),
        "creature_skin": make_creature_skin(512),
        "police_uniform": make_police_uniform(512),
        "subsoil_concrete": make_subsoil_concrete(512),
        "fossil_stone": make_fossil_stone(512),
        "window_wall": make_window_wall(512),
    }
    for name, img in textures.items():
        out = os.path.join(TEX_DIR, f"{name}.png")
        img.save(out, format="PNG", optimize=True)
        print(f"[TEX-HD] Generated 512x512 {name}.png -> {os.path.getsize(out)//1024} KB")


if __name__ == "__main__":
    generate_textures()
    print("[ASSETS] HD 512x512 textures generated!")
