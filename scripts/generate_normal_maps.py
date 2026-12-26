#!/usr/bin/env python3
"""
Photo-Realistic Texture Enhancement & Sobel Tangent-Space Normal Map Generator.
1. Incorporates real high-res photographic patches from the 3 Zepasa reference images
   into key hero textures (LABORATÓRIO sign, ZEPASA banner, server rack, chemical lake,
   peeling damp concrete).
2. Generates crisp 256x256 Tangent-Space Normal Maps (*_nrm.png) for ALL 17 architectural
   textures so the OpenGL ES 3.0 PBR shader renders real normal-mapped bump highlights
   under the flashlight and point lights!
"""
import math
import os
from PIL import Image, ImageEnhance, ImageOps

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(ROOT, "assets", "textures")
UP_DIR = "/home/antigravity/upload/e944e9ae-a0e2-434b-add0-8311b89f2579"

REF_LAB = os.path.join(UP_DIR, "photo-20261226-164601-pwwwun.png")
REF_EXT = os.path.join(UP_DIR, "photo-20261226-164601-nreosp.jpg")
REF_SRV = os.path.join(UP_DIR, "photo-20261226-164601-u3ww2j.jpg")


def make_seamless(im):
    """Mirror-tile 2x2 then resize to 512x512 so photo patches wrap seamlessly on walls/water!"""
    w, h = im.size
    hw, hh = w // 2, h // 2
    q = im.resize((hw, hh), Image.Resampling.LANCZOS)
    out = Image.new("RGB", (w, h))
    out.paste(q, (0, 0))
    out.paste(ImageOps.mirror(q), (hw, 0))
    out.paste(ImageOps.flip(q), (0, hh))
    out.paste(ImageOps.flip(ImageOps.mirror(q)), (hw, hh))
    return out


def upgrade_hero_photo_textures():
    if os.path.exists(REF_LAB):
        im = Image.open(REF_LAB).convert("RGB")
        w, h = im.size
        # 1. Real photorealistic "LABORATÓRIO" plaque + rusty door texture!
        lab_crop = im.crop((int(w * 0.59), int(h * 0.21), int(w * 0.78), int(h * 0.65)))
        lab_crop = ImageEnhance.Contrast(lab_crop).enhance(1.15)
        lab_crop.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(TEX_DIR, "sign_lab.png"), optimize=True)

        # 2. Real photorealistic murky chemical water from Reference Photo 1!
        water_crop = im.crop((int(w * 0.30), int(h * 0.68), int(w * 0.74), int(h * 0.98)))
        make_seamless(water_crop.resize((512, 512), Image.Resampling.LANCZOS)).save(
            os.path.join(TEX_DIR, "chem_lake.png"), optimize=True)

        # 3. Real photorealistic damp mossy subsoil concrete wall from Reference Photo 1!
        wall_crop = im.crop((int(w * 0.05), int(h * 0.20), int(w * 0.38), int(h * 0.62)))
        make_seamless(wall_crop.resize((512, 512), Image.Resampling.LANCZOS)).save(
            os.path.join(TEX_DIR, "subsoil_concrete.png"), optimize=True)
        print("[PHOTO-TEX] Upgraded sign_lab, chem_lake, subsoil_concrete from Reference Photo 1")

    if os.path.exists(REF_EXT):
        im = Image.open(REF_EXT).convert("RGB")
        w, h = im.size
        # 4. Real photorealistic ZEPASA exterior sign & facade!
        zep_crop = im.crop((int(w * 0.34), int(h * 0.16), int(w * 0.66), int(h * 0.36)))
        zep_crop = ImageEnhance.Sharpness(zep_crop).enhance(1.25)
        zep_crop.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(TEX_DIR, "sign_zepasa.png"), optimize=True)

        # 5. Real photorealistic broken factory window wall!
        win_crop = im.crop((int(w * 0.34), int(h * 0.30), int(w * 0.66), int(h * 0.62)))
        win_crop.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(TEX_DIR, "window_wall.png"), optimize=True)

        # 6. Real photorealistic weathered brick factory wall!
        brk_crop = im.crop((int(w * 0.08), int(h * 0.14), int(w * 0.32), int(h * 0.56)))
        make_seamless(brk_crop.resize((512, 512), Image.Resampling.LANCZOS)).save(
            os.path.join(TEX_DIR, "brick_factory.png"), optimize=True)
        print("[PHOTO-TEX] Upgraded sign_zepasa, window_wall, brick_factory from Reference Photo 2")

    if os.path.exists(REF_SRV):
        im = Image.open(REF_SRV).convert("RGB")
        w, h = im.size
        # 7. Real photorealistic rusted open server rack!
        srv_crop = im.crop((int(w * 0.39), int(h * 0.28), int(w * 0.62), int(h * 0.88)))
        srv_crop.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(TEX_DIR, "computer_rack.png"), optimize=True)

        # 8. Real photorealistic peeling damp concrete!
        con_crop = im.crop((int(w * 0.04), int(h * 0.26), int(w * 0.36), int(h * 0.72)))
        make_seamless(con_crop.resize((512, 512), Image.Resampling.LANCZOS)).save(
            os.path.join(TEX_DIR, "concrete_dirty.png"), optimize=True)
        print("[PHOTO-TEX] Upgraded computer_rack, concrete_dirty from Reference Photo 3")


def generate_normal_map(src_path, dst_path, strength=2.6):
    im = Image.open(src_path).convert("L").resize((256, 256), Image.Resampling.BILINEAR)
    px = im.load()
    w, h = im.size
    out = Image.new("RGB", (w, h))
    opx = out.load()

    for y in range(h):
        ym = (y - 1) % h
        yp = (y + 1) % h
        for x in range(w):
            xm = (x - 1) % w
            xp = (x + 1) % w
            # 3x3 Sobel filter
            tl = px[xm, ym] / 255.0
            t  = px[x,  ym] / 255.0
            tr = px[xp, ym] / 255.0
            l  = px[xm, y]  / 255.0
            r  = px[xp, y]  / 255.0
            bl = px[xm, yp] / 255.0
            b  = px[x,  yp] / 255.0
            br = px[xp, yp] / 255.0

            dx = (tr + 2.0 * r + br) - (tl + 2.0 * l + bl)
            dy = (bl + 2.0 * b + br) - (tl + 2.0 * t + tr)

            nx = -dx * strength
            ny = -dy * strength
            nz = 1.0
            inv = 1.0 / math.sqrt(nx * nx + ny * ny + nz * nz)
            opx[x, y] = (
                int((nx * inv * 0.5 + 0.5) * 255),
                int((ny * inv * 0.5 + 0.5) * 255),
                int((nz * inv * 0.5 + 0.5) * 255),
            )
    out.save(dst_path, format="PNG", optimize=True)


def generate_all_normal_maps():
    names = [
        "concrete_dirty", "brick_factory", "rust_metal", "frost_pipe",
        "fragile_floor", "cement_water", "chem_lake", "grass_overgrown",
        "sign_zepasa", "sign_lab", "computer_rack", "gold_loot",
        "creature_skin", "police_uniform", "subsoil_concrete",
        "fossil_stone", "window_wall",
    ]
    for name in names:
        src = os.path.join(TEX_DIR, f"{name}.png")
        dst = os.path.join(TEX_DIR, f"{name}_nrm.png")
        st = 3.4 if name in ("brick_factory", "fragile_floor", "rust_metal", "window_wall", "fossil_stone") else 2.2
        generate_normal_map(src, dst, strength=st)
    print(f"[NRM] Generated {len(names)} crisp 256x256 Tangent-Space Normal Maps!")


if __name__ == "__main__":
    upgrade_hero_photo_textures()
    generate_all_normal_maps()
