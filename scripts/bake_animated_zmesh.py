#!/usr/bin/env python3
"""
Real glTF 2.0 Skeletal Animation Baker (.glb -> indexed GPU Morph .zanim)
+ Static 3D Prop Converter (.glb -> .zmesh) for Projeto Zepasa v2.0.0!

Evaluates true Linear Blend Skinning (JOINTS_0, WEIGHTS_0, inverseBindMatrices,
bone hierarchy TRS + quaternion slerp) from Blender/Quaternius .glb rigs:
  - Velociraptor (Walk, Run, Attack)
  - T-Rex (Walk, Run, Attack)
  - Angry Cobra (Walk, Attack)
  - SWAT Police Officer (retargeted real Walk & Run from Quaternius humanoid rig!)
  - Punk Teammate (retargeted real Walk & Run from Quaternius humanoid rig!)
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

COMP_FMT = {
    5120: ("b", 1), 5121: ("B", 1), 5122: ("h", 2),
    5123: ("H", 2), 5125: ("I", 4), 5126: ("f", 4),
}
TYPE_CNT = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def load_glb(path):
    with open(path, "rb") as f:
        data = f.read()
    pos = 12
    gltf, bin_data = None, b""
    while pos < len(data):
        clen, ctype = struct.unpack_from("<II", data, pos)
        pos += 8
        chunk = data[pos : pos + clen]
        pos += clen
        if ctype == 0x4E4F534A:
            gltf = json.loads(chunk.decode("utf-8"))
        elif ctype == 0x004E4942:
            bin_data = chunk
    return gltf, bin_data


def read_accessor(gltf, bin_data, acc_idx):
    acc = gltf["accessors"][acc_idx]
    bv = gltf["bufferViews"][acc["bufferView"]]
    fc, cb = COMP_FMT[acc["componentType"]]
    nc = TYPE_CNT[acc["type"]]
    cnt = acc["count"]
    off = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = bv.get("byteStride", cb * nc)
    norm = acc.get("normalized", False)
    sc = (1.0 / 255.0 if acc["componentType"] == 5121 else (1.0 / 65535.0 if acc["componentType"] == 5123 else 1.0)) if norm else 1.0
    fmt = "<" + fc * nc
    out = []
    for i in range(cnt):
        vals = struct.unpack_from(fmt, bin_data, off + i * stride)
        if norm:
            vals = tuple(v * sc for v in vals)
        out.append(vals[0] if nc == 1 else vals)
    return out


def mat4_id():
    return [1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1]


def mat4_mul(a, b):
    out = [0.0] * 16
    for c in range(4):
        c4 = c * 4
        b0, b1, b2, b3 = b[c4], b[c4+1], b[c4+2], b[c4+3]
        for r in range(4):
            out[c4 + r] = a[r]*b0 + a[4+r]*b1 + a[8+r]*b2 + a[12+r]*b3
    return out


def trs_to_mat4(t, q, s):
    x, y, z, w = q
    ln = math.sqrt(x*x + y*y + z*z + w*w)
    if ln > 1e-6:
        x /= ln; y /= ln; z /= ln; w /= ln
    xx, yy, zz = x*x, y*y, z*z
    xy, xz, yz = x*y, x*z, y*z
    wx, wy, wz = w*x, w*y, w*z
    sx, sy, sz = s
    return [
        (1 - 2*(yy+zz))*sx, 2*(xy+wz)*sx,     2*(xz-wy)*sx,     0.0,
        2*(xy-wz)*sy,       (1 - 2*(xx+zz))*sy, 2*(yz+wx)*sy,   0.0,
        2*(xz+wy)*sz,       2*(yz-wx)*sz,     (1 - 2*(xx+yy))*sz, 0.0,
        t[0],               t[1],             t[2],             1.0,
    ]


def quat_slerp(q0, q1, t):
    dot = q0[0]*q1[0] + q0[1]*q1[1] + q0[2]*q1[2] + q0[3]*q1[3]
    if dot < 0.0:
        q1 = (-q1[0], -q1[1], -q1[2], -q1[3])
        dot = -dot
    if dot > 0.9995:
        r = tuple(q0[i] + t*(q1[i] - q0[i]) for i in range(4))
        ln = math.sqrt(sum(c*c for c in r))
        return tuple(c/ln for c in r)
    th0 = math.acos(max(-1.0, min(1.0, dot)))
    th = th0 * t
    s0 = math.cos(th) - dot * math.sin(th) / math.sin(th0)
    s1 = math.sin(th) / math.sin(th0)
    return tuple(s0*q0[i] + s1*q1[i] for i in range(4))


def vec3_lerp(a, b, t):
    return (a[0]+(b[0]-a[0])*t, a[1]+(b[1]-a[1])*t, a[2]+(b[2]-a[2])*t)


def xform_pt(m, p):
    x, y, z = p
    return (
        m[0]*x + m[4]*y + m[8]*z + m[12],
        m[1]*x + m[5]*y + m[9]*z + m[13],
        m[2]*x + m[6]*y + m[10]*z + m[14],
    )


def xform_nrm(m, n):
    x, y, z = n
    nx = m[0]*x + m[4]*y + m[8]*z
    ny = m[1]*x + m[5]*y + m[9]*z
    nz = m[2]*x + m[6]*y + m[10]*z
    ln = math.sqrt(nx*nx + ny*ny + nz*nz)
    return (nx/ln, ny/ln, nz/ln) if ln > 1e-6 else (0.0, 1.0, 0.0)


def lin_to_srgb(c):
    return pow(max(0.0, min(1.0, c)), 1.0 / 2.2)


def sample_anim_channels(anim_gltf, anim_bin, anim_name, t_sec, by_name=False):
    """Returns dict[node_idx_or_name -> {'translation':..., 'rotation':..., 'scale':...}] at t_sec."""
    target_anim = None
    for a in anim_gltf.get("animations", []):
        if a.get("name", "") == anim_name or anim_name in a.get("name", ""):
            target_anim = a
            break
    if target_anim is None:
        return {}, 1.0

    nodes = anim_gltf["nodes"]
    samplers = target_anim["samplers"]
    max_t = 0.0
    ch_data = []
    for ch in target_anim["channels"]:
        tgt = ch["target"]
        if "node" not in tgt:
            continue
        key = nodes[tgt["node"]].get("name", "") if by_name else tgt["node"]
        path = tgt["path"]
        smp = samplers[ch["sampler"]]
        times = read_accessor(anim_gltf, anim_bin, smp["input"])
        vals = read_accessor(anim_gltf, anim_bin, smp["output"])
        if times:
            max_t = max(max_t, times[-1])
        ch_data.append((key, path, times, vals))

    dur = max(max_t, 0.05)
    t = t_sec % dur
    overrides = {}
    for key, path, times, vals in ch_data:
        if not times:
            continue
        if t <= times[0]:
            v = vals[0]
        elif t >= times[-1]:
            v = vals[-1]
        else:
            lo, hi = 0, len(times) - 1
            while lo + 1 < hi:
                mid = (lo + hi) // 2
                if times[mid] <= t:
                    lo = mid
                else:
                    hi = mid
            frac = (t - times[lo]) / max(times[hi] - times[lo], 1e-6)
            if path == "rotation":
                v = quat_slerp(vals[lo], vals[hi], frac)
            else:
                v = vec3_lerp(vals[lo], vals[hi], frac)
        overrides.setdefault(key, {})[path] = v
    return overrides, dur


def compute_node_worlds(gltf, overrides=None, retarget_rotation_only=False):
    nodes = gltf["nodes"]
    n = len(nodes)
    parents = [-1] * n
    for i, nd in enumerate(nodes):
        for ch in nd.get("children", []):
            parents[ch] = i

    local_m = []
    for i, nd in enumerate(nodes):
        key = nd.get("name", "") if retarget_rotation_only else i
        if "matrix" in nd and (not overrides or key not in overrides):
            local_m.append(nd["matrix"])
        else:
            t = nd.get("translation", [0.0, 0.0, 0.0])
            q = nd.get("rotation", [0.0, 0.0, 0.0, 1.0])
            s = nd.get("scale", [1.0, 1.0, 1.0])
            if overrides and key in overrides:
                ov = overrides[key]
                if "rotation" in ov:
                    q = ov["rotation"]
                if not retarget_rotation_only:
                    if "translation" in ov:
                        t = ov["translation"]
                    if "scale" in ov:
                        s = ov["scale"]
            local_m.append(trs_to_mat4(t, q, s))

    worlds = [None] * n
    def get_world(i):
        if worlds[i] is not None:
            return worlds[i]
        p = parents[i]
        if p < 0:
            worlds[i] = local_m[i]
        else:
            worlds[i] = mat4_mul(get_world(p), local_m[i])
        return worlds[i]

    for i in range(n):
        get_world(i)
    return worlds


def bake_animated_model(name, glb_name, target_h, tint, clips_spec, anim_source_glb=None):
    """
    clips_spec: list of (clip_anim_name, num_frames)
    Writes assets/models/<name>.zanim (indexed GPU keyframe morph format).
    """
    gltf, bin_data = load_glb(os.path.join(RAW_DIR, f"{glb_name}.glb"))
    retarget = anim_source_glb is not None
    if retarget:
        anim_gltf, anim_bin = load_glb(os.path.join(RAW_DIR, f"{anim_source_glb}.glb"))
    else:
        anim_gltf, anim_bin = gltf, bin_data

    nodes = gltf["nodes"]
    mats = gltf.get("materials", [])
    skins = gltf.get("skins", [])
    skin_ibms = [read_accessor(gltf, bin_data, sk["inverseBindMatrices"]) for sk in skins]

    # Collect all mesh primitives once (unified indexed vertex table!)
    prim_records = []
    unified_colors = []
    unified_indices = []
    base_v = 0

    for ni, nd in enumerate(nodes):
        if "mesh" not in nd:
            continue
        mesh = gltf["meshes"][nd["mesh"]]
        skin_idx = nd.get("skin", -1)
        for prim in mesh["primitives"]:
            if prim.get("mode", 4) != 4:
                continue
            attrs = prim["attributes"]
            pos = read_accessor(gltf, bin_data, attrs["POSITION"])
            nrm = read_accessor(gltf, bin_data, attrs["NORMAL"]) if "NORMAL" in attrs else [(0,1,0)]*len(pos)
            jnts = read_accessor(gltf, bin_data, attrs["JOINTS_0"]) if "JOINTS_0" in attrs else None
            wgts = read_accessor(gltf, bin_data, attrs["WEIGHTS_0"]) if "WEIGHTS_0" in attrs else None
            idx = read_accessor(gltf, bin_data, prim["indices"]) if "indices" in prim else list(range(len(pos)))

            mi = prim.get("material", -1)
            col = (0.78, 0.78, 0.78)
            if 0 <= mi < len(mats):
                bcf = mats[mi].get("pbrMetallicRoughness", {}).get("baseColorFactor", [1,1,1,1])
                col = (lin_to_srgb(bcf[0]), lin_to_srgb(bcf[1]), lin_to_srgb(bcf[2]))

            prim_records.append((ni, skin_idx, pos, nrm, jnts, wgts, base_v))
            for _ in range(len(pos)):
                unified_colors.append(col)
            for k in idx:
                unified_indices.append(base_v + k)
            base_v += len(pos)

    total_verts = base_v

    def eval_pose(overrides):
        worlds = compute_node_worlds(gltf, overrides, retarget_rotation_only=retarget)
        # Precompute joint matrices per skin
        skin_jmats = []
        for si, sk in enumerate(skins):
            ibms = skin_ibms[si]
            jm = []
            for ji, jnode in enumerate(sk["joints"]):
                jm.append(mat4_mul(worlds[jnode], ibms[ji]))
            skin_jmats.append(jm)

        out_pos = [None] * total_verts
        out_nrm = [None] * total_verts
        for ni, skin_idx, pos, nrm, jnts, wgts, bv in prim_records:
            if skin_idx >= 0 and jnts is not None and wgts is not None:
                jm = skin_jmats[skin_idx]
                for vi in range(len(pos)):
                    j0, j1, j2, j3 = jnts[vi]
                    w0, w1, w2, w3 = wgts[vi]
                    wsum = w0 + w1 + w2 + w3
                    if wsum < 1e-5:
                        w0, w1, w2, w3 = 1.0, 0.0, 0.0, 0.0
                    else:
                        inv = 1.0 / wsum
                        w0 *= inv; w1 *= inv; w2 *= inv; w3 *= inv
                    # Blend 4 joint matrices
                    m0, m1, m2, m3 = jm[j0], jm[j1], jm[j2], jm[j3]
                    bm = [m0[k]*w0 + m1[k]*w1 + m2[k]*w2 + m3[k]*w3 for k in range(16)]
                    out_pos[bv + vi] = xform_pt(bm, pos[vi])
                    out_nrm[bv + vi] = xform_nrm(bm, nrm[vi])
            else:
                wm = worlds[ni]
                for vi in range(len(pos)):
                    out_pos[bv + vi] = xform_pt(wm, pos[vi])
                    out_nrm[bv + vi] = xform_nrm(wm, nrm[vi])
        return out_pos, out_nrm

    # Evaluate all frames across all clips
    all_frames = []
    clip_meta = []
    for anim_name, nframes in clips_spec:
        _, dur = sample_anim_channels(anim_gltf, anim_bin, anim_name, 0.0, by_name=retarget)
        start_f = len(all_frames)
        for fi in range(nframes):
            t = (fi / float(nframes)) * dur
            ov, _ = sample_anim_channels(anim_gltf, anim_bin, anim_name, t, by_name=retarget)
            all_frames.append(eval_pose(ov))
        clip_meta.append((start_f, nframes, dur))

    # Normalize consistently across ALL frames using Frame 0 bounds!
    ref_pos = all_frames[0][0]
    minx = min(p[0] for p in ref_pos); maxx = max(p[0] for p in ref_pos)
    miny = min(p[1] for p in ref_pos); maxy = max(p[1] for p in ref_pos)
    minz = min(p[2] for p in ref_pos); maxz = max(p[2] for p in ref_pos)
    cx = (minx + maxx) * 0.5
    cz = (minz + maxz) * 0.5
    sc = target_h / max(maxy - miny, 1e-4)

    # Also compute global max abs coordinate for int16 quantization
    max_abs = 0.01
    norm_frames = []
    for fpos, fnrm in all_frames:
        np_list = []
        for px, py, pz in fpos:
            x = (px - cx) * sc
            y = (py - miny) * sc
            z = (pz - cz) * sc
            max_abs = max(max_abs, abs(x), abs(y), abs(z))
            np_list.append((x, y, z))
        norm_frames.append((np_list, fnrm))

    # Write compact indexed binary .zanim!
    # Header: 'ZANM', uint32 vCount, uint32 idxCount, uint16 frameCount, uint16 clipCount, float posScale
    # Clips: clipCount * (uint16 start, uint16 len, float duration)
    # Indices: idxCount * uint16
    # Colors: vCount * 3 uint8 RGB
    # Frames: frameCount * vCount * (int16 px, int16 py, int16 pz, int8 nx, int8 ny, int8 nz) [9 bytes/vert!]
    assert total_verts < 65535, f"Too many vertices for uint16 index: {total_verts}"
    pos_scale = max_abs * 1.02
    inv_pos = 32767.0 / pos_scale

    out_path = os.path.join(OUT_DIR, f"{name}.zanim")
    buf = bytearray()
    buf += b"ZANM"
    buf += struct.pack("<IIHHf", total_verts, len(unified_indices), len(norm_frames), len(clip_meta), pos_scale)
    for sf, nf, dur in clip_meta:
        buf += struct.pack("<HHf", sf, nf, dur)
    for idx in unified_indices:
        buf += struct.pack("<H", idx)
    for vi, (r, g, b) in enumerate(unified_colors):
        y0 = norm_frames[0][0][vi][1]
        ao = 0.82 + 0.18 * min(1.0, max(0.0, y0) / max(target_h * 0.35, 0.1))
        cr = max(0, min(255, int(r * tint[0] * ao * 255)))
        cg = max(0, min(255, int(g * tint[1] * ao * 255)))
        cb = max(0, min(255, int(b * tint[2] * ao * 255)))
        buf += struct.pack("<BBB", cr, cg, cb)
    for fpos, fnrm in norm_frames:
        for vi in range(total_verts):
            x, y, z = fpos[vi]
            nx, ny, nz = fnrm[vi]
            ix = max(-32767, min(32767, int(round(x * inv_pos))))
            iy = max(-32767, min(32767, int(round(y * inv_pos))))
            iz = max(-32767, min(32767, int(round(z * inv_pos))))
            inx = max(-127, min(127, int(round(nx * 127.0))))
            iny = max(-127, min(127, int(round(ny * 127.0))))
            inz = max(-127, min(127, int(round(nz * 127.0))))
            buf += struct.pack("<hhhbbb", ix, iy, iz, inx, iny, inz)

    with open(out_path, "wb") as f:
        f.write(buf)
    print(f"[ZANIM] {name:15s} -> {total_verts:4d} verts, {len(unified_indices)//3:4d} tris, {len(norm_frames):2d} frames ({len(clip_meta)} clips) | {len(buf)//1024:4d} KB")


def convert_extra_static_props():
    import convert_glb_to_zmesh as conv
    extra_specs = {
        "ind_door":       (3.40, 0.0,  (1.05, 0.96, 0.90)),
        "ind_fence":      (2.40, 0.0,  (0.95, 0.90, 0.85)),
        "ind_pipe":       (3.00, 0.0,  (1.05, 0.95, 0.90)),
        "street_lamp":    (5.20, 0.0,  (1.05, 1.05, 1.05)),
        "ceil_lamp":      (0.45, 0.0,  (1.25, 1.18, 0.98)),
        "steel_pillar":   (5.80, 0.0,  (1.00, 0.95, 0.90)),
        "rail_long":      (1.15, 0.0,  (1.05, 0.95, 0.85)),
        "hazard_sign":    (1.20, 0.0,  (1.25, 1.15, 0.85)),
        "cctv_monitor":   (0.75, 0.0,  (1.10, 1.18, 1.10)),
        "sci_crate":      (1.15, 0.0,  (1.05, 1.00, 0.95)),
        "sci_crate_long": (1.15, 0.0,  (1.05, 1.00, 0.95)),
        "lab_shelf":      (2.60, 0.0,  (1.05, 1.05, 1.08)),
        "lab_vessel":     (2.20, 0.0,  (0.88, 1.25, 1.05)),
        "gas_can":        (0.55, 0.0,  (1.20, 1.00, 0.95)),
        "trashcan":       (0.95, 0.0,  (1.00, 1.02, 1.00)),
        "tall_grass":     (1.10, 0.0,  (0.95, 1.22, 0.82)),
    }
    for name, (h, yaw, tint) in extra_specs.items():
        conv.convert_one(name, h, yaw, tint)


if __name__ == "__main__":
    # Bake 5 real skeletally-animated characters (Walk, Run, Attack clips!)
    bake_animated_model(
        "police", "police", 1.92, (1.18, 1.18, 1.25),
        [("Walk", 8), ("Run", 8), ("Idle_Gun_Pointing", 4)],
        anim_source_glb="cyber_char",
    )
    bake_animated_model(
        "teammate", "teammate", 1.86, (1.15, 1.15, 1.15),
        [("Walk", 8), ("Run", 8), ("Idle_Neutral", 4)],
        anim_source_glb="cyber_char",
    )
    bake_animated_model(
        "creature", "creature", 1.90, (0.98, 1.32, 0.88),
        [("Velociraptor_Walk", 8), ("Velociraptor_Run", 8), ("Velociraptor_Attack", 6)],
    )
    bake_animated_model(
        "creature_boss", "creature_boss", 2.35, (0.95, 1.35, 0.82),
        [("TRex_Walk", 8), ("TRex_Run", 8), ("TRex_Attack", 6)],
    )
    bake_animated_model(
        "snake", "snake", 0.72, (1.12, 1.18, 1.00),
        [("Snake_Walk", 8), ("Snake_Attack", 6), ("Snake_Idle", 4)],
    )

    # Remove old static .zmesh for the 5 animated models so APK doesn't carry duplicates
    for old in ("police", "teammate", "creature", "creature_boss", "snake"):
        p = os.path.join(OUT_DIR, f"{old}.zmesh")
        if os.path.exists(p):
            os.remove(p)

    # Convert all 16 newly downloaded industrial/architectural 3D props!
    convert_extra_static_props()
    print("=== ALL SKELETAL ANIMATIONS & 37 REAL 3D MODELS READY! ===")
