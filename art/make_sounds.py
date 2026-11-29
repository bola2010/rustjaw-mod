"""Synthesises every Rustjaw sound from scratch (numpy) and writes mono OGG files.

All sounds are original: FM/noise synthesis, no samples.
"""
import os

import numpy as np
import soundfile as sf
from scipy.signal import butter, lfilter

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rustjaw", "sounds")
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(1983)


def t_(dur):
    return np.arange(int(SR * dur)) / SR


def env(n, a=0.01, r=0.2, sustain=1.0):
    e = np.ones(n) * sustain
    na, nr = int(SR * a), int(SR * r)
    if na:
        e[:na] = np.linspace(0, sustain, na)
    if nr:
        e[-nr:] *= np.linspace(1, 0, nr) ** 2
    return e


def bp(x, lo, hi, order=3):
    b, a = butter(order, [lo / (SR / 2), hi / (SR / 2)], btype="band")
    return lfilter(b, a, x)


def lp(x, f, order=3):
    b, a = butter(order, f / (SR / 2), btype="low")
    return lfilter(b, a, x)


def hp(x, f, order=2):
    b, a = butter(order, f / (SR / 2), btype="high")
    return lfilter(b, a, x)


def norm(x, peak=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def save(name, x, peak=0.9):
    x = norm(x, peak)
    fade = min(len(x), int(SR * 0.01))
    x[-fade:] *= np.linspace(1, 0, fade)
    data = x.astype(np.float32)
    # libsndfile's vorbis encoder overflows the stack on large single writes (Windows) -> chunk it
    with sf.SoundFile(os.path.join(OUT, name + ".ogg"), "w", SR, 1, format="OGG", subtype="VORBIS") as f:
        for i in range(0, len(data), 2048):
            f.write(data[i:i + 2048])


def distort(x, drive):
    return np.tanh(x * drive)


def metal_hit(dur=0.6, base=180, partials=(1, 2.76, 5.4, 8.93, 13.3), decay=6.0):
    t = t_(dur)
    x = sum(np.sin(2 * np.pi * base * p * t + rng.uniform(0, 6)) * np.exp(-t * decay * (1 + i * 0.6)) / (1 + i * 0.5)
            for i, p in enumerate(partials))
    click = rng.normal(0, 1, len(t)) * np.exp(-t * 90)
    return x + 0.6 * hp(click, 2000)


# ---------------------------------------------------------------- jumpscare
def scream(seed):
    r = np.random.default_rng(seed)
    dur = 1.9
    t = t_(dur)
    # pitch: lunge up, then wavering shriek, then collapse
    f0 = 260 + 900 * (1 - np.exp(-t * 18)) - 260 * np.clip(t - 1.2, 0, None)
    f0 += 40 * np.sin(2 * np.pi * 7.5 * t) + 25 * r.normal(0, 1, len(t)).cumsum() / np.sqrt(len(t)) * 30
    phase = 2 * np.pi * np.cumsum(f0) / SR
    voices = []
    for det in (1.0, 1.013, 0.987, 1.51, 0.5):
        mod = np.sin(phase * det * 2.01) * 3.5
        voices.append(np.sin(phase * det + mod))
    tone = sum(voices)
    noise = r.normal(0, 1, len(t))
    hiss = bp(noise, 1800, 7000) * 2.5
    grind = bp(noise * np.sign(np.sin(2 * np.pi * 37 * t)), 200, 1400) * 1.5
    x = distort(tone * 0.7 + hiss + grind, 3.5)
    e = env(len(t), a=0.012, r=0.55)
    x *= e
    # metal impact at the start
    hit = metal_hit(0.8, 140, decay=4.0)
    x[:len(hit)] += 2.2 * hit
    sub = np.sin(2 * np.pi * 48 * t) * np.exp(-t * 3) * 1.6
    return x + sub


save("jumpscare_scream_1", scream(1))
save("jumpscare_scream_2", scream(2))

# ---------------------------------------------------------------- footsteps
for i in range(3):
    t = t_(0.55)
    thud = np.sin(2 * np.pi * (70 + 15 * i) * t * (1 - 0.3 * t)) * np.exp(-t * 14)
    clank = metal_hit(0.55, 220 + 40 * i, decay=9)
    servo = bp(rng.normal(0, 1, len(t)), 600, 1800) * np.exp(-((t - 0.12) * 18) ** 2) * 0.6
    save(f"footstep_{i + 1}", thud * 1.6 + clank * 0.45 + servo, 0.85)

# ---------------------------------------------------------------- servo whirr
for i in range(2):
    dur = 0.9 + 0.3 * i
    t = t_(dur)
    f = 320 + 180 * np.sin(np.pi * t / dur) + 60 * i
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = np.sign(np.sin(ph)) * 0.25 + np.sin(ph * 2.0) * 0.4
    x += bp(rng.normal(0, 1, len(t)), 900, 3000) * 0.35
    x *= (0.7 + 0.3 * np.sin(2 * np.pi * 31 * t))  # gear chatter
    x = lp(x, 4000) * env(len(t), 0.05, 0.25)
    save(f"servo_{i + 1}", x, 0.6)

# ---------------------------------------------------------------- jaw clack
t = t_(0.35)
clack = metal_hit(0.35, 520, partials=(1, 2.4, 4.1), decay=22) + metal_hit(0.35, 300, decay=18) * 0.5
save("jaw_clack", clack, 0.8)

# ---------------------------------------------------------------- stinger (spotted you)
dur = 3.0
t = t_(dur)
cluster = sum(np.sin(2 * np.pi * f * t + 3 * np.sin(2 * np.pi * 5.5 * t + k)) for k, f in
              enumerate((311, 329.6, 349.2, 466.2, 493.9, 622)))
scrape = bp(rng.normal(0, 1, len(t)), 2500, 6000) * (np.sin(2 * np.pi * 13 * t) > 0)
x = (cluster * 0.4 + scrape * 0.8) * env(len(t), 0.02, 1.8)
x += np.sin(2 * np.pi * 41 * t) * np.exp(-t * 1.2) * 1.2  # boom
save("stinger", distort(x, 1.6))

# ---------------------------------------------------------------- music box (original melody)
notes = [  # (semitones from A4, beats) - an original, slightly "wrong" minor waltz
    (3, 1), (7, 1), (10, 1), (8, 2), (7, 1), (3, 1), (2, 1), (-2, 2), (0, 1),
    (3, 1), (7, 1), (12, 1), (11, 2), (8, 1), (7, 1), (6, 1), (3, 3),
]
beat = 0.42
total = sum(b for _, b in notes) * beat + 2.5
t_all = t_(total)
x = np.zeros_like(t_all)
pos = 0.0
for k, (semi, beats) in enumerate(notes):
    f = 440 * 2 ** (semi / 12) * (1 + 0.006 * np.sin(k * 2.3))  # warped tuning
    n0 = int(pos * SR)
    t = t_(2.4)
    tone = (np.sin(2 * np.pi * f * t) + 0.45 * np.sin(2 * np.pi * f * 3.98 * t) * np.exp(-t * 9)
            + 0.25 * np.sin(2 * np.pi * f * 6.9 * t) * np.exp(-t * 14)) * np.exp(-t * 2.6)
    tone *= env(len(t), 0.002, 0.3)
    end = min(len(x), n0 + len(t))
    x[n0:end] += tone[:end - n0]
    pos += beats * beat * (1 + 0.08 * k / len(notes))  # winding down
# slow pitch sag (spring running out) via resampling
idx = np.cumsum(1 - 0.12 * (t_all / total) ** 2)
x = np.interp(idx[idx < len(x) - 1], np.arange(len(x)), x)
x = x + 0.02 * bp(rng.normal(0, 1, len(x)), 3000, 8000)  # mechanism hiss
save("music_box", x, 0.7)

# ---------------------------------------------------------------- whispers
for i in range(3):
    dur = 2.2 + 0.5 * i
    t = t_(dur)
    n = rng.normal(0, 1, len(t))
    x = np.zeros_like(t)
    syll_t = 0.0
    while syll_t < dur - 0.25:
        L = rng.uniform(0.12, 0.3)
        a, b = int(syll_t * SR), int((syll_t + L) * SR)
        f1, f2 = rng.uniform(400, 900), rng.uniform(1200, 2600)
        seg = bp(n[a:b], f1 * 0.8, f1 * 1.25) + 0.8 * bp(n[a:b], f2 * 0.85, f2 * 1.15)
        seg += 0.6 * hp(n[a:b], 4500) * (rng.random() < 0.4)  # sibilant
        x[a:b] += seg * np.hanning(b - a)
        syll_t += L + rng.uniform(0.02, 0.15)
    x *= env(len(t), 0.2, 0.6)
    save(f"whisper_{i + 1}", x, 0.6)

# ---------------------------------------------------------------- static burst
t = t_(1.2)
x = rng.normal(0, 1, len(t)) * (0.6 + 0.4 * (np.sin(2 * np.pi * 60 * t) > 0.3))
x = bp(x, 300, 9000) * env(len(t), 0.005, 0.4)
x += 0.4 * np.sin(2 * np.pi * 1000 * t) * (t < 0.25) * (np.sin(2 * np.pi * 9 * t) > 0)  # dying tone
save("static_burst", x, 0.6)

# ---------------------------------------------------------------- heartbeat
t = t_(1.0)
beat_ = lambda d: np.sin(2 * np.pi * 52 * (t - d)) * np.exp(-np.clip(t - d, 0, None) * 18) * (t >= d)
x = beat_(0.0) + 0.7 * beat_(0.22)
save("heartbeat", lp(x, 200), 0.9)

# ---------------------------------------------------------------- ambient drone / distant groan
dur = 9.0
t = t_(dur)
drone = sum(np.sin(2 * np.pi * f * t + 0.8 * np.sin(2 * np.pi * 0.07 * (k + 1) * t)) for k, f in enumerate((55, 55.7, 82.6, 110.9)))
groan_f = 90 + 25 * np.sin(2 * np.pi * 0.21 * t) + 10 * np.sin(2 * np.pi * 1.3 * t)
groan = np.sin(2 * np.pi * np.cumsum(groan_f) / SR) * (0.5 + 0.5 * np.sin(np.pi * t / dur))
air = lp(rng.normal(0, 1, len(t)), 500) * 0.8
x = (drone * 0.35 + groan * 0.4 + air) * env(len(t), 1.5, 2.5)
save("ambient_drone", x, 0.7)

# distant metallic bang (doors slamming somewhere)
t = t_(2.5)
x = metal_hit(2.5, 95, decay=1.6) + 0.5 * metal_hit(2.5, 61, decay=1.2)
x = lp(x, 1500)
echo = np.zeros_like(x)
for d, g in ((0.31, 0.5), (0.67, 0.3), (1.1, 0.15)):
    n = int(d * SR)
    echo[n:] += x[:-n] * g
save("distant_bang", x + echo, 0.7)

# ---------------------------------------------------------------- hurt / death
t = t_(0.5)
save("hurt", metal_hit(0.5, 260, decay=10) + bp(rng.normal(0, 1, len(t)), 1500, 5000) * np.exp(-t * 20) * 0.6, 0.8)
dur = 2.4
t = t_(dur)
f = 420 * np.exp(-t * 1.4) + 30
x = np.sin(2 * np.pi * np.cumsum(f) / SR) * env(len(t), 0.01, 0.8)
x += 0.5 * np.sign(np.sin(2 * np.pi * np.cumsum(f * 0.5) / SR)) * env(len(t), 0.01, 0.8)
x += metal_hit(dur, 120, decay=2.5) * 0.8
save("death", lp(x, 3000), 0.85)

# ---------------------------------------------------------------- remote click
t = t_(0.18)
save("remote_click", hp(rng.normal(0, 1, len(t)), 2500) * np.exp(-t * 80) + np.sin(2 * np.pi * 1800 * t) * np.exp(-t * 60) * 0.5, 0.6)

print("sounds written to", os.path.abspath(OUT))
print(sorted(os.listdir(OUT)))
