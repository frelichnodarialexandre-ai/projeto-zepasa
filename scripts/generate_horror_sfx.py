#!/usr/bin/env python3
"""
Procedural Horror Sound Designer for Projeto Zepasa v2.1.0.
Synthesizes 8 terrifying atmospheric & reactive horror WAV sound effects:
  - heartbeat.wav          (heavy lub-dub cardiac pulse)
  - ambient_drone.wav      (deep eerie industrial horror sub-bass resonance)
  - thunder.wav            (rolling night storm thunderclap)
  - jumpscare_sting.wav    (sharp dissonant metallic shriek + sub impact)
  - metal_bang.wav         (distant echoing factory pipe/door slam)
  - flashlight_flicker.wav (electrical interference crackle)
  - creature_step.wav      (heavy T-Rex / Velociraptor stomping thud)
  - whisper_static.wav     (unsettling EVP radio static groan)
"""
import math
import os
import random
import struct
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(ROOT, "assets", "sfx")
os.makedirs(SFX_DIR, exist_ok=True)
SR = 22050
rng = random.Random(66613)


def write_wav(name, samples):
    path = os.path.join(SFX_DIR, f"{name}.wav")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        buf = bytearray()
        for s in samples:
            v = max(-32767, min(32767, int(s * 32767)))
            buf += struct.pack("<h", v)
        wf.writeframes(buf)
    print(f"[HORROR-SFX] {name}.wav ({len(samples)/SR:.2f}s)")


def gen_all():
    # 1. Heavy Lub-Dub Heartbeat
    n = int(SR * 0.55)
    s = []
    for i in range(n):
        t = i / SR
        v = 0.0
        # Lub at t=0.0
        if t < 0.18:
            v += math.sin(2 * math.pi * (54 - 22 * t) * t) * math.exp(-t * 20.0) * 0.95
        # Dub at t=0.22
        if t >= 0.20:
            dt = t - 0.20
            v += math.sin(2 * math.pi * (46 - 18 * dt) * dt) * math.exp(-dt * 24.0) * 0.72
        s.append(v)
    write_wav("heartbeat", s)

    # 2. Deep Unsettling Abandoned Factory Drone (2.8s seamless swell)
    n = int(SR * 2.8)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        env = math.sin(math.pi * i / n) ** 0.6
        sub = math.sin(2 * math.pi * 38.0 * t) * 0.35 + math.sin(2 * math.pi * 41.3 * t) * 0.28
        groan = math.sin(2 * math.pi * (92.0 + 12.0 * math.sin(t * 1.4)) * t) * 0.14
        w = rng.uniform(-1, 1)
        lp = lp * 0.94 + w * 0.06
        s.append((sub + groan + lp * 0.55) * env * 0.62)
    write_wav("ambient_drone", s)

    # 3. Rolling Storm Thunderclap (2.2s)
    n = int(SR * 2.2)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        crack = rng.uniform(-1, 1) * math.exp(-t * 16.0) * 0.85
        w = rng.uniform(-1, 1)
        lp = lp * 0.91 + w * 0.09
        rumble = lp * (1.2 + 0.5 * math.sin(t * 7.0)) * math.exp(-t * 1.15)
        boom = math.sin(2 * math.pi * (44.0 - 10.0 * t) * t) * math.exp(-t * 2.2) * 0.6
        s.append(math.tanh((crack + rumble * 1.6 + boom) * 0.9))
    write_wav("thunder", s)

    # 4. Jumpscare Horror Sting (dissonant metallic shriek + sub bass slam!)
    n = int(SR * 0.95)
    s = []
    for i in range(n):
        t = i / SR
        env = min(1.0, t / 0.015) * math.exp(-t * 2.6)
        slam = math.sin(2 * math.pi * (68.0 * math.exp(-t * 3.0) + 26.0) * t) * math.exp(-t * 4.5) * 0.95
        # Dissonant horror tritone / cluster screech
        screech = (
            math.sin(2 * math.pi * (620.0 + 90.0 * math.sin(t * 34)) * t) * 0.32
            + math.sin(2 * math.pi * (877.0 - 110.0 * t) * t) * 0.28
            + math.sin(2 * math.pi * (1245.0 + 60.0 * math.cos(t * 50)) * t) * 0.22
        )
        grit = rng.uniform(-1, 1) * 0.35 * math.exp(-t * 4.0)
        s.append(math.tanh((slam + screech + grit) * env * 1.4))
    write_wav("jumpscare_sting", s)

    # 5. Distant Haunted Metal Bang / Pipe Slam with Warehouse Reverb
    n = int(SR * 1.4)
    s = []
    for i in range(n):
        t = i / SR
        v = 0.0
        for tap, gain in ((0.0, 1.0), (0.24, 0.45), (0.52, 0.22)):
            if t >= tap:
                dt = t - tap
                clang = (
                    math.sin(2 * math.pi * 162 * dt) * 0.5
                    + math.sin(2 * math.pi * 418 * dt) * 0.35
                    + math.sin(2 * math.pi * 743 * dt) * 0.2
                    + rng.uniform(-0.6, 0.6) * math.exp(-dt * 28.0)
                )
                v += clang * math.exp(-dt * 6.5) * gain
        s.append(math.tanh(v * 0.85))
    write_wav("metal_bang", s)

    # 6. Flashlight Electrical Flicker Crackle
    n = int(SR * 0.22)
    s = []
    for i in range(n):
        t = i / SR
        burst = 1.0 if ((int(t * 90) % 3) == 0) else 0.15
        v = (rng.uniform(-1, 1) * 0.75 + math.sin(2 * math.pi * 1800 * t) * 0.25) * burst * math.exp(-t * 8.0)
        s.append(v * 0.7)
    write_wav("flashlight_flicker", s)

    # 7. Heavy Dinosaur Stomp Step (low sub thud)
    n = int(SR * 0.38)
    s = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        thud = math.sin(2 * math.pi * (62 * math.exp(-t * 6.0) + 24) * t) * math.exp(-t * 9.0)
        w = rng.uniform(-1, 1)
        lp = lp * 0.86 + w * 0.14
        s.append(math.tanh((thud * 1.1 + lp * 0.6 * math.exp(-t * 10.0)) * 0.9))
    write_wav("creature_step", s)

    # 8. Creepy Subsoil EVP Whisper Static
    n = int(SR * 1.2)
    s = []
    prev = 0.0
    for i in range(n):
        t = i / SR
        env = math.sin(math.pi * i / n) * (0.4 + 0.6 * abs(math.sin(t * 6.5)))
        w = rng.uniform(-1, 1)
        bp = (w - prev * 0.72) * 0.6
        prev = w
        formant = math.sin(2 * math.pi * (380 + 180 * math.sin(t * 9.0)) * t) * 0.22
        s.append((bp + formant) * env * 0.65)
    write_wav("whisper_static", s)


if __name__ == "__main__":
    gen_all()
    print("[HORROR-SFX] All 8 horror sound effects generated!")
