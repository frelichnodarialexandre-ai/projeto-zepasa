#!/usr/bin/env python3
"""
glTF 2.0 (.glb) -> OpenGL ES 3.0 Binary Vertex-Color Mesh (.zmesh) Converter.
Reads real sculpted CC0 3D models (Quaternius & Scitizia), applies node hierarchy
transforms, extracts PBR baseColorFactor & embedded PNG/JPEG textures per vertex,
normalizes scale/pivot/facing, and writes ultra-fast binary assets/models/*.zmesh.
"""
import io
import json
import math
import os
import struct
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW_DIR = os.path.join(ROOT, "raw_models")
OUT_DIR = os.path.join(ROOT, "assets", "models")
os.makedirs(OUT_DIR, exist_ok=True)

# Target height (meters), yaw offset (deg) so enemies face +Z, and optional RGB tint multiplier
MODEL_SPECS = {
    "police":          (1.92, 0.0,   (1.18, 1.18, 1.24)),
    "teammate":        (1.86, 0.0,   (1.15, 1.15, 1.15)),
    "snake":           (0.72, 0.0,   (1.15, 1.18, 1.05)),
    "creature":        (1.85, 0.0,   (1.00, 1.32, 0.90)),  # irradiated mutant Velociraptor
    "creature_boss":   (2.30, 0.0,   (0.95, 1.35, 0.85)),  # irradiated mutant T-Rex!
    "loot_sucata":     (0.42, 0.0,   (1.15, 1.15, 1.15)),
    "loot_industrial": (0.62, 0.0,   (1.20, 1.15, 1.10)),
    "loot_watch":      (0.35, 0.0,   (1.38, 1.15, 0.45)),  # luxury 24k gold watch
    "loot_computer":   (0.72, 0.0,   (1.18, 1.18, 1.18)),
    "loot_core":       (0.85, 0.0,   (0.80, 1.35, 1.48)),  # glowing vacuum cyan core
    "loot_fossil":     (0.68, 0.0,   (1.22, 1.15, 0.95)),  # sculpted prehistoric skull
    "eq_flashlight":   (0.38, 0.0,   (1.25, 1.25, 1.25)),
    "eq_geiger":       (0.42, 0.0,   (1.35, 1.18, 0.48)),  # yellow Geiger meter
    "eq_filter":       (0.38, 0.0,   (0.95, 1.22, 1.35)),
    "vacuum_pod":      (2.75, 0.0,   (0.95, 1.25, 1.35)),
    "terminal_large":  (2.15, 0.0,   (1.15, 1.18, 1.15)),
    "n2_tank":         (3.40, 0.0,   (0.90, 1.08, 1.30)),  # frosted cryogenic N2 tank
    "barrel":          (1.05, 0.0,   (1.10, 0.85, 0.68)),  # rusted industrial barrel
    "bush":            (1.35, 0.0,   (0.98, 1.20, 0.88)),  # overgrown yard bushes
    "van":             (2.05, 90.0,  (1.10, 1.08, 1.04)),  # getaway van
    "car":             (1.55, 90.0,  (0.98, 0.80, 0.68)),  # rusted abandoned yard sedan
}

COMP_FMT = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}
TYPE_CNT = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def mat4_identity():
    return [1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1]


def mat4_mul(a, b):
    # Column-major 4x4 multiplication (glTF standard)
    out = [0.0] * 16
    for c in range(4):
        for r in range(4):
            out[c * 4 + r] = (
                a[0 * 4 + r] * b[c * 4 + 0]
                + a[1 * 4 + r] * b[c * 4 + 1]
                + a[2 * 4 + r] * b[c * 4 + 2]
                + a[3 * 4 + r] * b[c * 4 + 3]
            )
    return out


def trs_to_mat4(t, q, s):
    x, y, z, w = q
    xx, yy, zz = x * x, y * y, z * z
    xy, xz, yz = x * y, x * z, y * z
    wx, wy, wz = w * x, w * y, w * z
    sx, sy, sz = s
    return [
        (1 - 2 * (yy + zz)) * sx, (2 * (xy + wz)) * sx,       (2 * (xz - wy)) * sx,       0.0,
        (2 * (xy - wz)) * sy,     (1 - 2 * (xx + zz)) * sy,   (2 * (yz + wx)) * sy,       0.0,
        (2 * (xz + wy)) * sz,     (2 * (yz - wx)) * sz,       (1 - 2 * (xx + yy)) * sz,   0.0,
        t[0],                     t[1],                       t[2],                       1.0,
    ]


def xform_point(m, p):
    x, y, z = p
    return (
        m[0] * x + m[4] * y + m[8] * z + m[12],
        m[1] * x + m[5] * y + m[9] * z + m[13],
        m[2] * x + m[6] * y + m[10] * z + m[14],
    )


def xform_dir(m, v):
    x, y, z = v
    nx = m[0] * x + m[4] * y + m[8] * z
    ny = m[1] * x + m[5] * y + m[9] * z
    nz = m[2] * x + m[6] * y + m[10] * z
    ln = math.sqrt(nx * nx + ny * ny + nz * nz)
    if ln < 1e-6:
        return (0.0, 1.0, 0.0)
    return (nx / ln, ny / ln, nz / ln)


def read_accessor(gltf, bin_data, acc_idx):
    acc = gltf["accessors"][acc_idx]
    bv = gltf["bufferViews"][acc["bufferView"]]
    fmt_char, comp_bytes = COMP_FMT[acc["componentType"]]
    num_comp = TYPE_CNT[acc["type"]]
    count = acc["count"]
    offset = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = bv.get("byteStride", comp_bytes * num_comp)
    normalized = acc.get("normalized", False)
    scale = 1.0
    if normalized:
        if acc["componentType"] == 5121: scale = 1.0 / 255.0
        elif acc["componentType"] == 5123: scale = 1.0 / 65535.0
    fmt = "<" + fmt_char * num_comp
    elem_size = comp_bytes * num_comp
    out = []
    for i in range(count):
        pos = offset + i * stride
        vals = struct.unpack_from(fmt, bin_data, pos)
        if normalized:
            vals = tuple(v * scale for v in vals)
        out.append(vals[0] if num_comp == 1 else vals)
    return out


def decode_material_image(gltf, bin_data, mat):
    pbr = mat.get("pbrMetallicRoughness", {})
    bct = pbr.get("baseColorTexture")
    if not bct:
        return None
    tex = gltf["textures"][bct["index"]]
    img_def = gltf["images"][tex["source"]]
    if "bufferView" not in img_def:
        return None
    bv = gltf["bufferViews"][img_def["bufferView"]]
    off = bv.get("byteOffset", 0)
    ln = bv["byteLength"]
    raw = bin_data[off : off + ln]
    try:
        im = Image.open(io.BytesIO(raw)).convert("RGB")
        return im
    except Exception:
        return None


def lin_to_srgb(c):
    c = max(0.0, min(1.0, c))
    return pow(c, 1.0 / 2.2)


def convert_one(name, target_h, yaw_deg, tint):
    glb_path = os.path.join(RAW_DIR, f"{name}.glb")
    with open(glb_path, "rb") as f:
        data = f.read()
    magic, version, total_len = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67, f"Not GLB: {glb_path}"

    pos = 12
    gltf = None
    bin_data = b""
    while pos < len(data):
        chunk_len, chunk_type = struct.unpack_from("<II", data, pos)
        pos += 8
        chunk = data[pos : pos + chunk_len]
        pos += chunk_len
        if chunk_type == 0x4E4F534A:
            gltf = json.loads(chunk.decode("utf-8"))
        elif chunk_type == 0x004E4942:
            bin_data = chunk

    # Pre-decode material textures
    mats = gltf.get("materials", [])
    mat_images = {}
    for mi, m in enumerate(mats):
        im = decode_material_image(gltf, bin_data, m)
        if im is not None:
            mat_images[mi] = (im.size[0], im.size[1], im.load())

    # Collect world transforms for every node
    nodes = gltf.get("nodes", [])
    scene_idx = gltf.get("scene", 0)
    root_nodes = gltf["scenes"][scene_idx]["nodes"] if "scenes" in gltf else list(range(len(nodes)))

    tris = []  # list of (px, py, pz, nx, ny, nz, r, g, b)

    def visit_node(ni, parent_m):
        node = nodes[ni]
        if "matrix" in node:
            local_m = node["matrix"]
        else:
            t = node.get("translation", [0.0, 0.0, 0.0])
            q = node.get("rotation", [0.0, 0.0, 0.0, 1.0])
            s = node.get("scale", [1.0, 1.0, 1.0])
            local_m = trs_to_mat4(t, q, s)
        world_m = mat4_mul(parent_m, local_m)

        if "mesh" in node:
            mesh = gltf["meshes"][node["mesh"]]
            for prim in mesh["primitives"]:
                if prim.get("mode", 4) != 4:
                    continue
                attrs = prim["attributes"]
                if "POSITION" not in attrs:
                    continue
                positions = read_accessor(gltf, bin_data, attrs["POSITION"])
                normals = read_accessor(gltf, bin_data, attrs["NORMAL"]) if "NORMAL" in attrs else None
                uvs = read_accessor(gltf, bin_data, attrs["TEXCOORD_0"]) if "TEXCOORD_0" in attrs else None
                vcols = read_accessor(gltf, bin_data, attrs["COLOR_0"]) if "COLOR_0" in attrs else None
                if "indices" in prim:
                    indices = read_accessor(gltf, bin_data, prim["indices"])
                else:
                    indices = list(range(len(positions)))

                mat_idx = prim.get("material", -1)
                base_col = (0.78, 0.78, 0.78)
                has_img = mat_idx in mat_images
                if 0 <= mat_idx < len(mats):
                    pbr = mats[mat_idx].get("pbrMetallicRoughness", {})
                    bcf = pbr.get("baseColorFactor", [1.0, 1.0, 1.0, 1.0])
                    if has_img:
                        base_col = (bcf[0], bcf[1], bcf[2])
                    else:
                        base_col = (lin_to_srgb(bcf[0]), lin_to_srgb(bcf[1]), lin_to_srgb(bcf[2]))

                w_pos = [xform_point(world_m, p) for p in positions]
                w_nrm = [xform_dir(world_m, n) for n in normals] if normals else None

                for k in range(0, len(indices) - 2, 3):
                    i0, i1, i2 = indices[k], indices[k + 1], indices[k + 2]
                    p0, p1, p2 = w_pos[i0], w_pos[i1], w_pos[i2]
                    if w_nrm:
                        n0, n1, n2 = w_nrm[i0], w_nrm[i1], w_nrm[i2]
                    else:
                        ux, uy, uz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
                        vx, vy, vz = p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]
                        fnx = uy * vz - uz * vy
                        fny = uz * vx - ux * vz
                        fnz = ux * vy - uy * vx
                        fl = math.sqrt(fnx * fnx + fny * fny + fnz * fnz)
                        fn = (fnx / fl, fny / fl, fnz / fl) if fl > 1e-6 else (0.0, 1.0, 0.0)
                        n0 = n1 = n2 = fn

                    for vi, wp, wn in ((i0, p0, n0), (i1, p1, n1), (i2, p2, n2)):
                        r, g, b = base_col
                        if has_img and uvs is not None:
                            iw, ih, ipx = mat_images[mat_idx]
                            u, v = uvs[vi]
                            tx = int((u % 1.0) * (iw - 1))
                            ty = int((v % 1.0) * (ih - 1))
                            pr, pg, pb = ipx[tx, ty]
                            r *= (pr / 255.0)
                            g *= (pg / 255.0)
                            b *= (pb / 255.0)
                        if vcols is not None:
                            vc = vcols[vi]
                            r *= lin_to_srgb(vc[0])
                            g *= lin_to_srgb(vc[1])
                            b *= lin_to_srgb(vc[2])
                        tris.append((wp[0], wp[1], wp[2], wn[0], wn[1], wn[2], r, g, b))

        for ch in node.get("children", []):
            visit_node(ch, world_m)

    for rn in root_nodes:
        visit_node(rn, mat4_identity())

    assert len(tris) > 0, f"Empty mesh in {glb_path}"

    # Optional yaw rotation + normalize bottom to Y=0, center XZ, scale to target_h!
    rad = math.radians(yaw_deg)
    cy, sy = math.cos(rad), math.sin(rad)

    minx = miny = minz = 1e9
    maxx = maxy = maxz = -1e9
    rot_tris = []
    for px, py, pz, nx, ny, nz, r, g, b in tris:
        rx = px * cy + pz * sy
        rz = -px * sy + pz * cy
        rnx = nx * cy + nz * sy
        rnz = -nx * sy + nz * cy
        if rx < minx: minx = rx
        if rx > maxx: maxx = rx
        if py < miny: miny = py
        if py > maxy: maxy = py
        if rz < minz: minz = rz
        if rz > maxz: maxz = rz
        rot_tris.append((rx, py, rz, rnx, ny, rnz, r, g, b))

    cx = (minx + maxx) * 0.5
    cz = (minz + maxz) * 0.5
    h = max(maxy - miny, 1e-4)
    sc = target_h / h

    out_path = os.path.join(OUT_DIR, f"{name}.zmesh")
    buf = bytearray()
    buf += b"ZMSH"
    buf += struct.pack("<I", len(rot_tris))
    for rx, py, rz, rnx, ny, rnz, r, g, b in rot_tris:
        x = (rx - cx) * sc
        y = (py - miny) * sc
        z = (rz - cz) * sc
        # Subtle contact AO near bottom so sculpted silhouettes pop on mobile!
        ao = 0.80 + 0.20 * min(1.0, y / max(target_h * 0.35, 0.1))
        cr = max(0.0, min(1.0, r * tint[0] * ao))
        cg = max(0.0, min(1.0, g * tint[1] * ao))
        cb = max(0.0, min(1.0, b * tint[2] * ao))
        buf += struct.pack("<fffffffff", x, y, z, rnx, ny, rnz, cr, cg, cb)

    with open(out_path, "wb") as f:
        f.write(buf)
    print(f"[ZMESH] {name:16s} -> {len(rot_tris)//3:5d} tris | {len(buf)//1024:4d} KB")


def main():
    for name, (h, yaw, tint) in MODEL_SPECS.items():
        convert_one(name, h, yaw, tint)
    print("[ZMESH] All 21 real 3D models converted successfully!")


if __name__ == "__main__":
    main()
