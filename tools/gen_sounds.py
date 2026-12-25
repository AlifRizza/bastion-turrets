#!/usr/bin/env python3
"""Placeholder SFX synthesiser for Bastion Turrets (docs/PLAN.md 5.7).

PLACEHOLDER ONLY: every sound generated here must be replaced with real SFX before release (see README).
Output is mono OGG Vorbis, because Minecraft only attenuates mono sounds with distance.
Seeded, so re-running reproduces the same audio. Add a sound by writing a function that returns float
samples in [-1, 1] at RATE, list it in SOUNDS, then register it in sounds.json and BastionSounds.
Loops (idle hum, spin) crossfade their end into their start so they repeat without a click.

    pip install numpy soundfile
    python3 tools/gen_sounds.py           # only writes missing files: sounds replaced with real SFX survive
    python3 tools/gen_sounds.py --force   # rewrites every placeholder
"""
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bastion/sounds"


# --- primitives -------------------------------------------------------------------------------

def n(sec): return int(RATE * sec)
def t(sec): return np.arange(n(sec)) / RATE
def noise(sec, seed): return np.random.default_rng(seed).uniform(-1, 1, n(sec))
def sweep(sec, f0, f1, shape="exp"):
    tt = t(sec)
    f = f0 * (f1 / f0) ** (tt / sec) if shape == "exp" else f0 + (f1 - f0) * tt / sec
    return np.sin(2 * np.pi * np.cumsum(f) / RATE)
def env(sec, attack, decay):
    tt = t(sec)
    return np.minimum(tt / max(attack, 1e-4), 1) * np.exp(-np.maximum(tt - attack, 0) / decay)
def onepole_lp(x, cutoff):
    a = np.exp(-2 * np.pi * cutoff / RATE); y = np.empty_like(x); acc = 0.0
    for i, s in enumerate(x):
        acc = (1 - a) * s + a * acc; y[i] = acc
    return y
def hp(x, cutoff): return x - onepole_lp(x, cutoff)
def bp(x, lo, hi): return hp(onepole_lp(x, hi), lo)
def pad(x, sec): return np.concatenate([x, np.zeros(max(0, n(sec) - len(x)))])[:n(sec)]
def norm(x, peak=0.9): return x / (np.max(np.abs(x)) + 1e-9) * peak
def fade_out(x, sec=0.02):
    k = min(len(x), n(sec)); x = x.copy(); x[-k:] *= np.linspace(1, 0, k); return x
def loopable(x, xfade=0.05):
    """Crossfade the end into the start so the file loops without a click."""
    k = n(xfade); out = x[k:].copy(); out[-k:] = out[-k:] * np.linspace(1, 0, k) + x[:k] * np.linspace(0, 1, k); return out
def jitter(seed):  # small per-variant timbre change
    return 1 + (np.random.default_rng(seed).random() - 0.5) * 0.12

# --- sounds -----------------------------------------------------------------------------------

def debug_ping():
    """Fase 0 pipeline check: a short descending synth ping with a soft click."""
    length = 0.6
    tone = sweep(length, 1760, 1320) * env(length, 0.004, 0.12)
    click = onepole_lp(noise(length, 1), 3000) * env(length, 0.001, 0.008)
    return norm(tone + 0.6 * click)


# --- Gun (cyan, precision) ---------------------------------------------------------------
def gun_fire(v):
    j = jitter(100 + v); L = 0.7
    crack = bp(noise(L, 101 + v), 900, 7000) * env(L, 0.001, 0.035)
    thump = sweep(L, 140 * j, 48) * env(L, 0.002, 0.09)
    zap = sweep(L, 2600 * j, 700) * env(L, 0.001, 0.05) * 0.35
    tail = onepole_lp(noise(L, 103 + v), 1800) * env(L, 0.01, 0.22) * 0.5
    return fade_out(norm(crack + 0.9 * thump + zap + tail))
def gun_fire_tail(v):
    L = 1.2
    body = onepole_lp(noise(L, 110 + v), 700) * env(L, 0.01, 0.35)
    thump = sweep(L, 90, 40) * env(L, 0.005, 0.18)
    return fade_out(norm(body + 0.6 * thump, 0.7))
def gun_lock():
    L = 0.3
    beep = lambda start: pad(np.zeros(n(start)), start).tolist() + (np.sin(2 * np.pi * 1760 * t(0.06)) * env(0.06, 0.003, 0.03)).tolist()
    a = np.array(beep(0.0)); b = np.array(beep(0.1))
    return fade_out(norm(pad(a, L) + pad(b, L) * 1.0, 0.6))
def deploy():
    L = 0.9
    whir = sweep(L, 260, 620, "lin") * 0.5 + np.sign(sweep(L, 130, 310, "lin")) * 0.12
    whir = onepole_lp(whir, 2500) * np.minimum(t(L) / 0.05, 1) * np.clip((0.7 - t(L)) / 0.1, 0, 1)
    clack = np.zeros(n(L)); s = n(0.62); c = hp(noise(0.12, 130), 1200) * env(0.12, 0.0005, 0.02) + sweep(0.12, 400, 180) * env(0.12, 0.001, 0.03)
    clack[s:s + len(c)] = c
    return fade_out(norm(whir + clack, 0.75))
def idle_hum():
    L = 2.0  # 80 Hz and harmonics: whole cycles in 2 s, so the loop is seamless
    tt = t(L + 0.05)
    hum = np.sin(2 * np.pi * 80 * tt) + 0.4 * np.sin(2 * np.pi * 160 * tt) + 0.15 * np.sin(2 * np.pi * 400 * tt)
    hum *= 0.8 + 0.2 * np.sin(2 * np.pi * 0.5 * tt)
    return norm(loopable(hum), 0.35)
def servo_loop():
    L = 1.0
    tt = t(L + 0.05)
    motor = np.sign(np.sin(2 * np.pi * 180 * tt)) * 0.3 + np.sin(2 * np.pi * 360 * tt) * 0.5
    motor = onepole_lp(motor, 1600) + onepole_lp(noise(L + 0.05, 140), 900) * 0.15
    return norm(loopable(motor), 0.4)

# --- Machine Gun (amber, spin-up) --------------------------------------------------------
def mg_fire(v):
    j = jitter(200 + v); L = 0.25
    crack = bp(noise(L, 201 + v), 1200, 8000) * env(L, 0.0005, 0.018)
    thump = sweep(L, 180 * j, 70) * env(L, 0.001, 0.04)
    zap = sweep(L, 1900 * j, 900) * env(L, 0.001, 0.025) * 0.3
    return fade_out(norm(crack + 0.8 * thump + zap, 0.85))
def mg_spin(direction):
    L = 1.0 if direction == "up" else 1.5
    f0, f1 = (120, 1100) if direction == "up" else (1100, 90)
    whine = sweep(L, f0, f1) * 0.6 + sweep(L, f0 * 2, f1 * 2) * 0.2
    gear = np.sign(sweep(L, f0 / 4, f1 / 4)) * 0.12
    e = np.minimum(t(L) / 0.04, 1) * (np.clip((L - t(L)) / 0.3, 0, 1) if direction == "down" else 1)
    return fade_out(norm(onepole_lp(whine + gear, 4000) * e, 0.6))
def mg_spin_loop():
    L = 0.5  # pitch-shifted by spin speed in code; 1100 Hz fits whole cycles in 0.5 s
    tt = t(L + 0.05)
    s = np.sin(2 * np.pi * 1100 * tt) * 0.6 + np.sin(2 * np.pi * 2200 * tt) * 0.2 + np.sign(np.sin(2 * np.pi * 275 * tt)) * 0.12
    return norm(loopable(onepole_lp(s, 4000)), 0.5)
def overheat():
    L = 1.8
    hiss = hp(noise(L, 220), 2500) * env(L, 0.02, 0.7)
    alarm = np.zeros(n(L))
    for k in range(3):
        s = n(0.05 + 0.22 * k); b = np.sin(2 * np.pi * 920 * t(0.12)) * env(0.12, 0.004, 0.08)
        alarm[s:s + len(b)] += b * 0.5
    return fade_out(norm(hiss + alarm, 0.75))

# --- Shotgun (magenta, kinetic blast) ----------------------------------------------------
def sg_fire(v):
    j = jitter(300 + v); L = 1.3
    blast = onepole_lp(noise(L, 301 + v), 3500) * env(L, 0.001, 0.12)
    crack = hp(noise(L, 302 + v), 2000) * env(L, 0.0005, 0.03)
    boom = sweep(L, 110 * j, 32) * env(L, 0.003, 0.25)
    zap = sweep(L, 1500 * j, 260) * env(L, 0.001, 0.09) * 0.3
    tail = onepole_lp(noise(L, 303 + v), 600) * env(L, 0.03, 0.45) * 0.6
    return fade_out(norm(blast + crack + 1.1 * boom + zap + tail))
def sg_pump():
    L = 0.95
    out = np.zeros(n(L))
    def clack(at, pitch, seed):
        c = hp(noise(0.1, seed), 1500) * env(0.1, 0.0005, 0.015) + sweep(0.1, pitch, pitch * 0.5) * env(0.1, 0.001, 0.025) * 0.7
        s = n(at); out[s:s + len(c)] += c
    slide = bp(noise(L, 310), 600, 3000) * 0.18 * ((t(L) > 0.05) & (t(L) < 0.32) | (t(L) > 0.45) & (t(L) < 0.7))
    clack(0.30, 520, 311); clack(0.70, 640, 312)
    return fade_out(norm(out + slide, 0.8))
def shell_drop(v):
    L = 0.5
    out = np.zeros(n(L))
    for k, (at, amp) in enumerate(((0.0, 1.0), (0.14, 0.45), (0.23, 0.2))):
        p = 2400 * jitter(320 + v + k)
        c = np.sin(2 * np.pi * p * t(0.12)) * env(0.12, 0.0005, 0.03) + hp(noise(0.12, 321 + v + k), 3000) * env(0.12, 0.0005, 0.006)
        s = n(at); out[s:s + len(c)] += c * amp
    return fade_out(norm(out, 0.5))

# --- Sniper (charged heavy round) --------------------------------------------------------
def sniper_charge():
    L = 1.5  # matches charge_ticks 30: a capacitor whine rising to a lock tone
    tt = t(L)
    whine = sweep(L, 260, 2100) * (0.25 + 0.75 * tt / L) * 0.6
    tremolo = 0.75 + 0.25 * np.sin(2 * np.pi * (6 + 18 * tt / L) * tt)
    hum = onepole_lp(noise(L, 500), 900) * 0.15
    return fade_out(norm((whine * tremolo + hum) * np.minimum(1, tt / 0.08), 0.6), 0.05)
def sniper_fire(v):
    j = jitter(510 + v); L = 2.2
    crack = hp(noise(L, 511 + v), 3000) * env(L, 0.0003, 0.02)
    snap = sweep(L, 3200 * j, 600) * env(L, 0.0005, 0.03) * 0.5
    boom = sweep(L, 95 * j, 30) * env(L, 0.002, 0.35)
    body = onepole_lp(noise(L, 512 + v), 2400) * env(L, 0.001, 0.09)
    tail = onepole_lp(noise(L, 513 + v), 500) * env(L, 0.04, 0.8) * 0.55
    return fade_out(norm(1.2 * crack + snap + 1.1 * boom + body + tail), 0.2)
def sniper_fire_tail():
    L = 2.4
    crack = bp(noise(L, 520), 800, 3000) * env(L, 0.002, 0.04)
    roll = onepole_lp(noise(L, 521), 300) * env(L, 0.05, 0.9)
    return fade_out(norm(crack + roll, 0.7), 0.3)

# --- Rocket launcher ---------------------------------------------------------------------
def rocket_launch(v):
    j = jitter(530 + v); L = 1.4
    thump = sweep(L, 80 * j, 35) * env(L, 0.002, 0.12)
    whoosh = bp(noise(L, 531 + v), 400, 5000) * env(L, 0.03, 0.4) * np.linspace(1.4, 0.4, n(L))
    hiss = hp(noise(L, 532 + v), 4000) * env(L, 0.01, 0.25) * 0.4
    return fade_out(norm(1.2 * thump + whoosh + hiss), 0.15)
def rocket_launch_tail():
    L = 1.8
    return fade_out(norm(onepole_lp(noise(L, 540), 600) * env(L, 0.05, 0.6), 0.6), 0.2)
def rocket_fly():
    L = 1.0  # loop: a rough motor roar with a slow flutter
    tt = t(L + 0.05)
    roar = bp(noise(L + 0.05, 550), 150, 2600) * (0.8 + 0.2 * np.sin(2 * np.pi * 9 * tt))
    return norm(loopable(roar), 0.5)
def rocket_explode(v):
    j = jitter(560 + v); L = 2.8
    boom = sweep(L, 70 * j, 22) * env(L, 0.004, 0.55)
    blast = onepole_lp(noise(L, 561 + v), 2200) * env(L, 0.002, 0.3)
    crack = hp(noise(L, 562 + v), 3000) * env(L, 0.0005, 0.04)
    debris = np.zeros(n(L))
    rng = np.random.default_rng(563 + v)
    for _ in range(14):  # rattling fragments
        at = n(0.15 + rng.random() * 1.2); c = hp(noise(0.05, int(rng.integers(1e6))), 2500) * env(0.05, 0.0005, 0.01)
        debris[at:at + len(c)] += c * rng.uniform(0.1, 0.35)
    rumble = onepole_lp(noise(L, 564 + v), 200) * env(L, 0.08, 1.0) * 0.9
    return fade_out(norm(1.3 * boom + blast + crack + debris + rumble), 0.25)

# --- Missile launcher (salvos of twelve: short, quick-decaying sounds) ---------------------------
def missile_launch(v):
    j = jitter(600 + v); L = 0.9
    pop = sweep(L, 140 * j, 60) * env(L, 0.002, 0.06)
    hiss = bp(noise(L, 601 + v), 1200, 7000) * env(L, 0.01, 0.22) * np.linspace(1.3, 0.3, n(L))
    whine = sweep(L, 900 * j, 2600) * env(L, 0.02, 0.25) * 0.25
    return fade_out(norm(pop + hiss + whine, 0.8), 0.1)
def missile_reload():
    L = 0.5
    out = np.zeros(n(L))
    for k, (at, pitch) in enumerate(((0.0, 700), (0.16, 980))):  # slide in, latch
        c = hp(noise(0.08, 610 + k), 1500) * env(0.08, 0.0005, 0.012) + sweep(0.08, pitch, pitch * 0.6) * env(0.08, 0.001, 0.02) * 0.6
        s = n(at); out[s:s + len(c)] += c
    slide = bp(noise(L, 612), 500, 2500) * 0.12 * (t(L) < 0.16)
    return fade_out(norm(out + slide, 0.6))
def missile_explode(v):
    j = jitter(620 + v); L = 1.6
    boom = sweep(L, 95 * j, 30) * env(L, 0.003, 0.3)
    blast = onepole_lp(noise(L, 621 + v), 2600) * env(L, 0.002, 0.18)
    crack = hp(noise(L, 622 + v), 3200) * env(L, 0.0005, 0.03)
    rumble = onepole_lp(noise(L, 623 + v), 220) * env(L, 0.05, 0.5) * 0.6
    return fade_out(norm(1.2 * boom + blast + crack + rumble), 0.2)

# --- turret base events ------------------------------------------------------------------
def destroyed():
    L = 2.6
    boom = sweep(L, 90, 24) * env(L, 0.004, 0.5)
    blast = onepole_lp(noise(L, 400), 1800) * env(L, 0.002, 0.35)
    crack = hp(noise(L, 401), 2500) * env(L, 0.0005, 0.05)
    zap = sweep(L, 2200, 180) * env(L, 0.001, 0.2) * 0.35
    rumble = onepole_lp(noise(L, 402), 250) * env(L, 0.05, 0.9) * 0.8
    return fade_out(norm(1.2 * boom + blast + crack + zap + rumble), 0.2)
def tier_up():
    L = 1.2
    out = np.zeros(n(L))
    for k, f in enumerate((523, 659, 784, 1046)):  # rising arpeggio
        s = n(0.09 * k); b = (np.sin(2 * np.pi * f * t(0.5)) + 0.3 * np.sin(4 * np.pi * f * t(0.5))) * env(0.5, 0.004, 0.18)
        out[s:s + len(b)] += b
    whoosh = bp(noise(L, 410), 800, 5000) * env(L, 0.25, 0.25) * 0.25
    return fade_out(norm(out + whoosh, 0.8))
def repair():
    L = 0.8
    out = np.zeros(n(L))
    for k in range(4):  # ratchet clicks then a confirm chirp
        c = hp(noise(0.06, 420 + k), 1800) * env(0.06, 0.0005, 0.01); s = n(0.08 * k); out[s:s + len(c)] += c
    chirp = sweep(0.25, 900, 1500) * env(0.25, 0.005, 0.08); s = n(0.4); out[s:s + len(chirp)] += chirp * 0.7
    return fade_out(norm(out, 0.7))

# --- Tesla Coil ----------------------------------------------------------------------------------
def crackles(L, seed, count, lo, amp, window=(0.0, 1.0)):
    """Short high-passed noise ticks scattered over [window] of the sound: electric crackle, burning wood."""
    out = np.zeros(n(L)); rng = np.random.default_rng(seed)
    for _ in range(count):
        at = n(L * (window[0] + rng.random() * (window[1] - window[0]))); dur = 0.004 + rng.random() * 0.02
        c = hp(noise(dur, int(rng.integers(1e6))), lo) * env(dur, 0.0003, dur / 3)
        out[at:at + len(c)] += c[:len(out) - at] * rng.uniform(*amp)
    return out
def square(sec, f0, f1):
    return np.sign(np.sin(2 * np.pi * np.cumsum(np.linspace(f0, f1, n(sec))) / RATE))
def tesla_charge():
    L = 0.7; ramp = np.linspace(0.2, 1, n(L))
    whine = sweep(L, 180, 900) * ramp * 0.35
    buzz = onepole_lp(square(L, 60, 120), 1800) * 0.12 * ramp
    return fade_out(norm(whine + buzz + crackles(L, 700, 40, 2500, (0.1, 0.6)) * ramp, 0.8), 0.03)
def tesla_zap(v):
    j = jitter(710 + v); L = 0.9
    snap = hp(noise(L, 711 + v), 1500) * env(L, 0.0003, 0.02)
    buzz = onepole_lp(square(L, 120 * j, 110 * j), 2500) * env(L, 0.002, 0.18) * 0.35
    thump = sweep(L, 90 * j, 40) * env(L, 0.002, 0.08) * 0.8
    sizzle = bp(noise(L, 713 + v), 3000, 9000) * env(L, 0.01, 0.3) * 0.25
    return fade_out(norm(snap + crackles(L, 712 + v, 60, 1800, (0.2, 0.9), (0, 0.35)) + buzz + thump + sizzle), 0.1)
def tesla_zap_tail():
    L = 1.4
    return fade_out(norm(onepole_lp(crackles(L, 720, 50, 800, (0.2, 1), (0, 0.4)) + noise(L, 721) * env(L, 0.005, 0.25) * 0.3, 900), 0.6), 0.2)
def tesla_crackle(v):
    L = 0.35
    return fade_out(norm(crackles(L, 730 + v, 14, 2500, (0.2, 1), (0, 0.6)), 0.5), 0.05)

# --- Laser Rifle ---------------------------------------------------------------------------------
def laser_charge():
    L = 2.5; ramp = np.linspace(0, 1, n(L)) ** 1.5
    tt = t(L)
    rise = sweep(L, 160, 1900) * (0.25 + 0.75 * ramp) * (0.75 + 0.25 * np.sin(2 * np.pi * (3 + 22 * ramp) * tt))
    hum = onepole_lp(square(L, 55, 110), 900) * 0.15
    crackle = crackles(L, 830, 30, 3000, (0.05, 0.4), (0.6, 1.0))
    return fade_out(norm(rise + hum + crackle, 0.7), 0.02)
def laser_fire(v):
    j = jitter(840 + v); L = 1.2
    zap = sweep(L, 2600 * j, 260) * env(L, 0.001, 0.18)
    body = sweep(L, 900 * j, 120) * env(L, 0.002, 0.3) * 0.6
    thump = sweep(L, 90, 35) * env(L, 0.002, 0.1)
    burst = hp(noise(L, 841 + v), 1200) * env(L, 0.0005, 0.04) * 0.8
    sizzle = bp(noise(L, 842 + v), 3000, 10000) * env(L, 0.02, 0.45) * 0.3
    return fade_out(norm(zap + body + thump + burst + sizzle), 0.15)
def laser_fire_tail():
    L = 1.6
    return fade_out(norm(onepole_lp(sweep(L, 700, 120) * env(L, 0.005, 0.4) + noise(L, 850) * env(L, 0.005, 0.3) * 0.4, 800), 0.6), 0.2)

# --- Railgun ---------------------------------------------------------------------------------------
def railgun_charge():
    L = 3.0; ramp = np.linspace(0, 1, n(L)) ** 1.4
    tt = t(L)
    whine = sweep(L, 110, 2600) * (0.2 + 0.8 * ramp) * (0.8 + 0.2 * np.sin(2 * np.pi * (4 + 30 * ramp) * tt))
    hum = onepole_lp(square(L, 50, 100), 700) * (0.12 + 0.12 * ramp)
    crackle = crackles(L, 900, 70, 2200, (0.1, 0.7), (0.55, 1.0))
    return fade_out(norm(whine + hum + crackle, 0.75), 0.02)
def railgun_fire(v):
    j = jitter(910 + v); L = 1.8
    crack = hp(noise(L, 911 + v), 2500) * env(L, 0.0002, 0.012) * 1.4
    zap = sweep(L, 4200 * j, 280) * env(L, 0.0005, 0.06) * 0.7
    ring = (np.sin(2 * np.pi * np.cumsum(np.linspace(3100 * j, 2700 * j, n(L))) / RATE)
            + 0.5 * np.sin(2 * np.pi * np.cumsum(np.linspace(4650 * j, 4100 * j, n(L))) / RATE)) * env(L, 0.001, 0.35) * 0.22
    boom = sweep(L, 75 * j, 28) * env(L, 0.002, 0.45) * 1.1
    sizzle = bp(noise(L, 912 + v), 2500, 9000) * env(L, 0.01, 0.6) * 0.25
    return fade_out(norm(crack + zap + ring + boom + sizzle + crackles(L, 913 + v, 40, 2000, (0.1, 0.5), (0.02, 0.4))), 0.15)
def railgun_fire_tail():
    L = 2.2
    rumble = onepole_lp(noise(L, 920), 260) * env(L, 0.01, 0.9) * 1.4
    return fade_out(norm(rumble + sweep(L, 60, 25) * env(L, 0.005, 0.6) + onepole_lp(crackles(L, 921, 30, 600, (0.1, 0.5)), 1200), 0.6), 0.3)
def railgun_impact(v):
    j = jitter(930 + v); L = 1.5
    thump = sweep(L, 85 * j, 30) * env(L, 0.002, 0.3) * 1.2
    crunch = bp(noise(L, 931 + v), 250, 2600) * env(L, 0.001, 0.14)
    gust = bp(noise(L, 932 + v), 400, 1800) * env(L, 0.03, 0.5) * 0.45
    return fade_out(norm(thump + crunch + gust + crackles(L, 933 + v, 30, 1500, (0.1, 0.5), (0.05, 0.6))), 0.15)

# --- Mortar -----------------------------------------------------------------------------------------
def mortar_fire(v):
    j = jitter(950 + v); L = 1.4
    thoomp = sweep(L, 130 * j, 38) * env(L, 0.002, 0.22) * 1.3
    pop = onepole_lp(noise(L, 951 + v), 900) * env(L, 0.001, 0.06)
    hiss = bp(noise(L, 952 + v), 1500, 6000) * env(L, 0.01, 0.4) * 0.2
    clank = np.sin(2 * np.pi * 620 * j * t(L)) * env(L, 0.001, 0.08) * 0.15
    return fade_out(norm(thoomp + pop + hiss + clank), 0.15)
def mortar_fire_tail():
    L = 1.8
    return fade_out(norm(onepole_lp(noise(L, 960), 200) * env(L, 0.01, 0.6) + sweep(L, 70, 30) * env(L, 0.005, 0.4), 0.6), 0.25)

# --- Workstations (PLAN Fase 9) --------------------------------------------------------------------
def ws_loop():
    L = 2.0  # loop: a low machine hum, a servo whir that swells and settles, a faint mechanical tick
    tt = t(L + 0.05)
    hum = (np.sin(2 * np.pi * 55 * tt) + 0.5 * np.sin(2 * np.pi * 110 * tt) + 0.2 * np.sin(2 * np.pi * 165 * tt)) * 0.3
    whir = bp(noise(L + 0.05, 870), 600, 2400) * (0.5 + 0.5 * np.sin(2 * np.pi * 1.0 * tt)) * 0.35
    return norm(loopable(hum + whir + crackles(L + 0.05, 871, 8, 3000, (0.02, 0.08))), 0.5)
def ws_weld():
    L = 0.5
    return fade_out(norm(crackles(L, 880, 30, 2000, (0.2, 1), (0, 0.7)) + bp(noise(L, 881), 2500, 9000) * env(L, 0.01, 0.2) * 0.4, 0.6), 0.05)
def ws_press():
    L = 0.7
    thump = sweep(L, 110, 45) * env(L, 0.003, 0.09)
    clank = hp(noise(L, 890), 1800) * env(L, 0.0005, 0.03) * 0.7
    hiss = bp(noise(L, 891), 1500, 6000) * env(L, 0.08, 0.25) * 0.35 * (t(L) > 0.05)
    return fade_out(norm(thump + clank + hiss, 0.8), 0.08)
def ws_done():
    L = 0.9
    out = np.zeros(n(L))
    for at, f in ((0.0, 880), (0.12, 1320)):  # two-tone chime
        tone = np.sin(2 * np.pi * f * t(L - at)) * env(L - at, 0.004, 0.25)
        out[n(at):] += tone[:len(out) - n(at)]
    return fade_out(norm(out, 0.6), 0.1)

# --- Flamethrower --------------------------------------------------------------------------------
def flame_ignite():
    L = 0.8
    whoomp = onepole_lp(noise(L, 740), 500) * env(L, 0.02, 0.18) * 1.2
    thump = sweep(L, 70, 35) * env(L, 0.005, 0.12)
    hiss = bp(noise(L, 741), 1500, 6000) * env(L, 0.01, 0.3) * 0.3
    return fade_out(norm(whoomp + thump + hiss, 0.85), 0.15)
def flame_loop():
    L = 1.0  # loop: a low roar with a slow flutter, hiss and the odd pop
    tt = t(L + 0.05)
    roar = onepole_lp(noise(L + 0.05, 750), 900) * (0.85 + 0.15 * np.sin(2 * np.pi * 7 * tt))
    hiss = bp(noise(L + 0.05, 751), 2000, 7000) * 0.25
    return norm(loopable(roar + hiss + crackles(L + 0.05, 752, 20, 1200, (0.05, 0.3))), 0.6)
def burning():
    L = 0.9
    return fade_out(norm(crackles(L, 760, 22, 1000, (0.1, 0.8)) + onepole_lp(noise(L, 761), 400) * 0.15, 0.4), 0.1)

# --- Repulsor and Repulsor Dome -------------------------------------------------------------------------
def repulsor_charge():
    L = 0.6
    pitch = np.cumsum(np.linspace(180, 620, n(L))) / RATE
    return fade_out(norm(np.sin(2 * np.pi * pitch) * env(L, 0.02, 0.6) * 0.6 + bp(noise(L, 970), 300, 2500) * np.linspace(0, 0.4, n(L))), 0.05)
def repulsor_push(v):
    j = jitter(972 + v); L = 0.9
    whoomp = sweep(L, 160 * j, 45) * env(L, 0.003, 0.25) * 1.2
    gust = bp(noise(L, 973 + v), 250, 2200) * env(L, 0.005, 0.35) * 0.7
    return fade_out(norm(whoomp + gust), 0.15)
def repulsor_push_tail():
    L = 1.2
    return fade_out(norm(onepole_lp(noise(L, 975), 300) * env(L, 0.01, 0.5)), 0.2)
def dome_charge():
    L = 0.6
    pitch = np.cumsum(np.linspace(90, 380, n(L))) / RATE
    return fade_out(norm(np.sin(2 * np.pi * pitch) * env(L, 0.03, 0.6) + sweep(L, 40, 120) * np.linspace(0, 0.6, n(L))), 0.05)
def dome_burst(v):
    j = jitter(978 + v); L = 2.0
    boom = sweep(L, 70 * j, 25) * env(L, 0.004, 0.6) * 1.4
    rush = bp(noise(L, 979 + v), 180, 3000) * env(L, 0.01, 0.8) * 0.8
    return fade_out(norm(boom + rush), 0.3)
def dome_burst_tail():
    L = 2.4
    return fade_out(norm(onepole_lp(noise(L, 981), 160) * env(L, 0.02, 0.9) + sweep(L, 50, 22) * env(L, 0.01, 0.6)), 0.3)

# --- Ion Rifle and Plasma (PLAN "Ion Rifle, Plasma Repeater & Plasma Cannon") -------------------------
def ion_fire(v):
    j = jitter(1100 + v); L = 0.6
    snap = hp(noise(L, 1101 + v), 2000) * env(L, 0.0003, 0.015)
    zap = onepole_lp(square(L, 1400 * j, 300), 5000) * env(L, 0.001, 0.06) * 0.3
    thump = sweep(L, 200 * j, 55) * env(L, 0.002, 0.07) * 0.8
    whoosh = bp(noise(L, 1102 + v), 1200, 6000) * env(L, 0.004, 0.16) * 0.4
    return fade_out(norm(snap + zap + thump + whoosh + crackles(L, 1103 + v, 16, 2500, (0.1, 0.5), (0, 0.35))), 0.08)
def plasma_repeater_fire(v):
    j = jitter(1120 + v); L = 0.3
    thoom = sweep(L, 320 * j, 90) * env(L, 0.002, 0.06)
    bubble = sweep(L, 900 * j, 300) * env(L, 0.002, 0.04) * (0.6 + 0.4 * np.sin(2 * np.pi * 60 * t(L))) * 0.4
    hiss = bp(noise(L, 1121 + v), 2000, 8000) * env(L, 0.002, 0.05) * 0.3
    return fade_out(norm(thoom + bubble + hiss), 0.05)
def plasma_vent():
    L = 1.5
    hiss = hp(noise(L, 1140), 2200) * env(L, 0.03, 0.6)
    hum = sweep(L, 240, 90) * env(L, 0.01, 0.5) * 0.3
    return fade_out(norm(hiss + hum + crackles(L, 1141, 10, 3000, (0.1, 0.4), (0.4, 1.0)), 0.75), 0.2)
def plasma_cannon_charge():
    L = 1.0; ramp = np.linspace(0, 1, n(L)) ** 1.3; tt = t(L)
    roar = bp(noise(L, 1150), 200, 1800) * ramp * 0.6
    throb = sweep(L, 60, 140) * (0.6 + 0.4 * np.sin(2 * np.pi * (4 + 14 * ramp) * tt)) * ramp * 0.6
    return fade_out(norm(roar + throb, 0.8), 0.03)
def plasma_cannon_fire(v):
    j = jitter(1160 + v); L = 1.4
    whumm = sweep(L, 160 * j, 38) * env(L, 0.003, 0.22)
    roar = bp(noise(L, 1161 + v), 150, 1500) * env(L, 0.005, 0.35) * 0.6
    pulse = sweep(L, 420 * j, 140) * env(L, 0.004, 0.3) * (0.6 + 0.4 * np.sin(2 * np.pi * 18 * t(L))) * 0.3
    return fade_out(norm(whumm + roar + pulse), 0.2)
def plasma_cannon_hit(v):
    j = jitter(1170 + v); L = 1.6
    blast = sweep(L, 130 * j, 32) * env(L, 0.002, 0.25)
    splash = bp(noise(L, 1171 + v), 300, 6000) * env(L, 0.002, 0.3) * 0.7
    sizzle = bp(noise(L, 1172 + v), 3000, 10000) * env(L, 0.02, 0.6) * 0.3
    return fade_out(norm(blast + splash + sizzle), 0.25)



# --- Early game (PLAN "Turret early game"): wood, springs, strings and air; no hum, no hit sounds ----------
def cobblestone_fire(v):
    """Spring cannon: a wooden thunk, the spring's twang and the stone whooshing off."""
    j = jitter(1200 + v); L = 0.6; tt = t(L)
    thunk = sweep(L, 170 * j, 70) * env(L, 0.002, 0.05)
    knock = bp(noise(L, 1201 + v), 300, 2500) * env(L, 0.001, 0.02) * 0.8
    twang = np.sin(2 * np.pi * 240 * j * tt + 3 * np.sin(2 * np.pi * 7 * tt)) * env(L, 0.003, 0.12) * 0.35
    whoosh = bp(noise(L, 1202 + v), 400, 3000) * env(L, 0.03, 0.08) * 0.4
    return fade_out(norm(thunk + knock + twang + whoosh), 0.08)
def snowball_fire(v):
    """Crank drum: a soft fwump of snow leaving a barrel and a ratchet click, short enough for five a second."""
    j = jitter(1210 + v); L = 0.2
    fwump = onepole_lp(noise(L, 1211 + v), 1200) * env(L, 0.002, 0.03)
    pop = sweep(L, 260 * j, 120) * env(L, 0.001, 0.025) * 0.6
    click = hp(noise(L, 1212 + v), 2500) * env(L, 0.0005, 0.006) * 0.5
    return fade_out(norm(fwump + pop + click, 0.8), 0.03)
def potato_fire(v):
    """Spud gun: a hollow pneumatic foomp out of the iron pipe, then a hiss of air."""
    j = jitter(1220 + v); L = 0.8
    foomp = sweep(L, 130 * j, 55) * env(L, 0.003, 0.08)
    pipe = np.sin(2 * np.pi * 310 * j * t(L)) * env(L, 0.002, 0.05) * 0.4  # the pipe's hollow ring
    blast = bp(noise(L, 1221 + v), 150, 1800) * env(L, 0.002, 0.06) * 0.8
    hiss = hp(noise(L, 1222 + v), 2500) * env(L, 0.02, 0.2) * 0.25
    return fade_out(norm(foomp + pipe + blast + hiss), 0.1)
def arrow_launcher_fire(v):
    """Ballista rack: six strings snap together into a low twang over a wooden thunk."""
    j = jitter(1230 + v); L = 0.9; tt = t(L); strings = np.zeros(n(L))
    for k in range(6):  # six strings, a hair apart
        s = n(0.004 * k); f = (95 + 9 * k) * j
        string = (np.sin(2 * np.pi * f * tt) + 0.5 * np.sin(4 * np.pi * f * tt) + 0.25 * np.sin(6 * np.pi * f * tt)) * env(L, 0.001, 0.18)
        strings[s:] += string[:len(strings) - s] / 6
    snap = hp(noise(L, 1231 + v), 1800) * env(L, 0.0005, 0.01) * 0.9
    thunk = sweep(L, 150 * j, 60) * env(L, 0.002, 0.06) * 0.8
    whoosh = bp(noise(L, 1232 + v), 500, 4000) * env(L, 0.02, 0.12) * 0.3
    return fade_out(norm(strings + snap + thunk + whoosh), 0.15)
def makeshift_place():
    """Makeshift base set down (or a weapon mounted on it): a wooden knock, then planks creaking as they settle."""
    L = 0.8; tt = t(L)
    knock = bp(noise(L, 1240), 200, 2000) * env(L, 0.001, 0.03) + sweep(L, 160, 80) * env(L, 0.002, 0.04) * 0.7
    rate = 45 + 30 * np.sin(2 * np.pi * 1.1 * tt)  # stick-slip: a pulse train whose rate wanders
    pulses = (np.sin(2 * np.pi * np.cumsum(rate) / RATE) > 0.97).astype(float)
    creak = bp(pulses, 300, 1800) * np.clip((tt - 0.12) / 0.08, 0, 1) * np.exp(-np.maximum(tt - 0.3, 0) / 0.25) * 2.5
    return fade_out(norm(knock + creak, 0.8), 0.08)
def makeshift_destroyed():
    """Makeshift base destroyed: planks crunch and splinter apart over a heavy thud, loose pieces clatter down."""
    L = 1.6
    thud = sweep(L, 110, 40) * env(L, 0.003, 0.15)
    crunch = bp(noise(L, 1250), 250, 3500) * env(L, 0.002, 0.12) * 0.8
    splinters = crackles(L, 1251, 60, 900, (0.2, 0.9), (0.0, 0.45))
    clatter = crackles(L, 1252, 14, 400, (0.1, 0.5), (0.35, 0.9))
    return fade_out(norm(thud + crunch + splinters + clatter), 0.2)


def hub_online():
    """Control Hub online: a short servo whirr under two rising chime tones."""
    L = 1.2
    whirr = bp(noise(L, 401), 300, 1400) * env(L, 0.05, 0.35) * 0.35
    c1 = np.sin(2 * np.pi * 784 * t(L)) * env(L, 0.005, 0.18)
    c2 = pad(np.concatenate([np.zeros(n(0.18)), np.sin(2 * np.pi * 1175 * t(L - 0.18)) * env(L - 0.18, 0.005, 0.3)]), L)
    return fade_out(norm(whirr + 0.5 * c1 + 0.6 * c2))


def hub_offline():
    """Control Hub offline: a falling power-down tone over a soft relay click."""
    L = 1.0
    tone = sweep(L, 900, 180) * env(L, 0.005, 0.35)
    click = onepole_lp(noise(L, 402), 2500) * env(L, 0.001, 0.01)
    return fade_out(norm(tone + 0.5 * click))


def hub_dish_loop():
    """Satellite dish while online: a low 120 Hz hum and a slow servo whirr, loopable."""
    L = 3.0
    hum = np.sin(2 * np.pi * 120 * t(L)) * 0.5 + np.sin(2 * np.pi * 240 * t(L)) * 0.2
    whirr = bp(noise(L, 403), 500, 1800) * (0.5 + 0.5 * np.sin(2 * np.pi * (1 / L) * t(L))) * 0.25
    return norm(loopable(hum + whirr), 0.6)


def hub_ui_select():
    """Hub screen pick: a tiny beep."""
    L = 0.12
    return fade_out(norm(np.sin(2 * np.pi * 1320 * t(L)) * env(L, 0.002, 0.03), 0.7))

# --- Javelin Missile (PLAN "Turret 3x3"): one big missile every 8 seconds --------------------------
def javelin_launch(v):
    """Cold launch: a deep gas thump out of the silo and a long hiss, then the engine catching with a ragged roar."""
    j = jitter(1700 + v); L = 2.2
    tt = t(L)
    thump = sweep(L, 55 * j, 28) * env(L, 0.003, 0.2)
    gas = bp(noise(L, 1701 + v), 300, 4000) * env(L, 0.02, 0.5) * np.linspace(1.3, 0.3, n(L))
    ignite = bp(noise(L, 1702 + v), 120, 2400) * np.clip((tt - 0.25) / 0.15, 0, 1) * np.exp(-np.maximum(tt - 0.4, 0) * 1.6)
    return fade_out(norm(1.3 * thump + gas + 0.9 * ignite), 0.3)
def javelin_fly():
    L = 1.0  # loop: a heavy, low engine roar with a slow flutter
    tt = t(L + 0.05)
    roar = bp(noise(L + 0.05, 1710), 70, 1800) * (0.8 + 0.2 * np.sin(2 * np.pi * 7 * tt))
    return norm(loopable(roar), 0.55)
def javelin_dive():
    """The dive (~1 s): a falling whistle that rises and swells; the client raises its pitch as well."""
    L = 1.1
    whistle = sweep(L, 650, 1500) * np.linspace(0.2, 1.0, n(L))
    air = bp(noise(L, 1720), 800, 5000) * np.linspace(0.1, 0.8, n(L)) * 0.5
    return fade_out(norm(whistle + air, 0.7), 0.05)
def javelin_explode(v):
    """The rocket blast, bigger and deeper, with a long rolling tail."""
    j = jitter(1730 + v); L = 3.8
    boom = sweep(L, 50 * j, 18) * env(L, 0.004, 0.8)
    blast = onepole_lp(noise(L, 1731 + v), 1800) * env(L, 0.002, 0.45)
    crack = hp(noise(L, 1732 + v), 2800) * env(L, 0.0005, 0.05)
    rumble = onepole_lp(noise(L, 1733 + v), 150) * env(L, 0.1, 1.6) * 1.1
    return fade_out(norm(1.4 * boom + blast + crack + rumble), 0.4)
def javelin_doors(opening):
    """The silo's blast doors: a hydraulic hiss and a deep clunk (at the end as they lock open, harder as they slam shut)."""
    L = 0.9
    hiss = bp(noise(L, 1740 + opening), 900, 6000) * env(L, 0.01, 0.25) * 0.5
    clunk = np.zeros(n(L))
    k = n(0.45 if opening else 0.5)
    clunk[k:] = (sweep(L, 90, 45) * env(L, 0.002, 0.12))[:len(clunk) - k]
    return fade_out(norm(hiss + (1.0 if opening else 1.5) * clunk, 0.7), 0.05)

# --- Brood Cannon (PLAN "Turret 3x3"): a capsule every 6 seconds, spiders that bite and burst ----------
def brood_fire(v):
    """A deep pneumatic thump out of a fat barrel, a short hiss of gas."""
    j = jitter(1800 + v); L = 1.2
    thump = sweep(L, 70 * j, 32) * env(L, 0.003, 0.18)
    gas = bp(noise(L, 1801 + v), 400, 4500) * env(L, 0.01, 0.3) * np.linspace(1.2, 0.2, n(L))
    return fade_out(norm(1.4 * thump + 0.7 * gas), 0.15)
def brood_capsule_land():
    """A heavy metal pod hitting the ground: a dull thud and a short clank."""
    L = 0.7
    thud = sweep(L, 90, 40) * env(L, 0.002, 0.12)
    clank = hp(noise(L, 1810), 1800) * env(L, 0.001, 0.05) * 0.5
    return fade_out(norm(thud + clank), 0.1)
def brood_capsule_open():
    """Hydraulic petals: a hiss of gas, then three clicks as they lock open."""
    L = 0.9
    out = bp(noise(L, 1820), 900, 6000) * env(L, 0.02, 0.35) * 0.6
    for k, at in enumerate((0.3, 0.38, 0.46)):
        c = hp(noise(0.05, 1821 + k), 2500) * env(0.05, 0.0005, 0.012)
        s0 = n(at); out[s0:s0 + len(c)] += c
    return fade_out(norm(out, 0.7))
def spider_bite(v):
    """A needle stab: a quick metallic click and a wet thunk."""
    j = jitter(1830 + v); L = 0.3
    click = hp(noise(L, 1831 + v), 3000) * env(L, 0.0005, 0.015)
    thunk = sweep(L, 260 * j, 120) * env(L, 0.002, 0.05) * 0.6
    return fade_out(norm(click + thunk, 0.7))
def spider_leap():
    """A robot spider's leap (0.6.0): a sharp hydraulic kick and a short rising whoosh."""
    L = 0.35
    kick = sweep(L, 220, 90) * env(L, 0.001, 0.04)
    whoosh = bp(noise(L, 1960), 600, 4000) * env(L, 0.03, 0.15) * 0.6
    return fade_out(norm(kick + whoosh, 0.6), 0.05)
def spider_step(v):
    """One skittering step of a robot spider: two or three light metal ticks."""
    L = 0.2
    ticks = np.zeros(n(L))
    for i, at in enumerate((0.0, 0.045, 0.09)[:2 + v % 2]):
        k = n(at)
        ticks[k:] += (hp(noise(L, 1750 + 3 * v + i), 3000) * env(L, 0.0005, 0.012))[:len(ticks) - k]
    return fade_out(norm(ticks, 0.4), 0.03)
def spider_burst(v):
    """A small sharp blast with a rattle of parts."""
    j = jitter(1840 + v); L = 1.0
    boom = sweep(L, 110 * j, 40) * env(L, 0.003, 0.15)
    crack = hp(noise(L, 1841 + v), 2800) * env(L, 0.0005, 0.03)
    rattle = hp(noise(L, 1842 + v), 2000) * env(L, 0.05, 0.2) * 0.3
    return fade_out(norm(boom + crack + rattle), 0.15)

# --- Hive Carrier (PLAN "Turret 3x3"): waves of drones, their fans, guns and dives ------------------------
def hive_launch():
    """Bay doors sliding and three drones lifting off: a hydraulic slide, then rising fan whines."""
    L = 1.6
    tt = t(L)
    slide = bp(noise(L, 1900), 300, 3000) * env(L, 0.02, 0.25) * 0.6
    whine = sum(sweep(L, 300 + 60 * k, 900 + 80 * k) * np.clip((tt - 0.3 - 0.15 * k) / 0.3, 0, 1) * np.exp(-np.maximum(tt - 1.0, 0) * 3) for k in range(3))
    return fade_out(norm(slide + 0.4 * whine, 0.7), 0.2)
def drone_hum():
    L = 1.0  # loop: four small fans, a buzzing whir with a slow beat
    tt = t(L + 0.05)
    whir = bp(noise(L + 0.05, 1910), 300, 3500) * (0.85 + 0.15 * np.sin(2 * np.pi * 6 * tt))
    tone = np.sin(2 * np.pi * 180 * tt) * 0.25
    return norm(loopable(whir + tone), 0.45)
def drone_shot(v):
    """A small fast gun: a sharp crack, very short."""
    j = jitter(1920 + v); L = 0.25
    crack = hp(noise(L, 1921 + v), 2200) * env(L, 0.0005, 0.03)
    thump = sweep(L, 300 * j, 120) * env(L, 0.001, 0.04) * 0.5
    return fade_out(norm(crack + thump, 0.7))
def drone_kamikaze(v):
    """A rising whine as it dives, then a sharp blast."""
    j = jitter(1930 + v); L = 1.6
    tt = t(L)
    whine = sweep(L, 600 * j, 1800) * np.clip(0.45 - tt, 0, 1) * 1.5
    boom = np.concatenate([np.zeros(n(0.4)), sweep(L - 0.4, 100 * j, 35) * env(L - 0.4, 0.003, 0.25)])
    crack = np.concatenate([np.zeros(n(0.4)), hp(noise(L - 0.4, 1931 + v), 2800) * env(L - 0.4, 0.0005, 0.03)])
    return fade_out(norm(0.4 * whine + boom + crack), 0.2)

def research_complete():
    """Research done in the Turret Codex (0.6.0): a soft rising two-note chime with a short shimmer."""
    L = 0.8
    tt = t(L)
    note = lambda f, start: np.sin(2 * np.pi * f * tt) * np.clip((tt - start) / 0.01, 0, 1) * np.exp(-np.maximum(tt - start, 0) * 5) * (tt >= start)
    shimmer = bp(noise(L, 1940), 3000, 8000) * env(L, 0.15, 0.3) * 0.08
    return fade_out(norm(note(660, 0) + note(990, 0.14) + 0.3 * note(1980, 0.14) + shimmer, 0.6), 0.1)

SOUNDS = {
    "debug/ping.ogg": debug_ping,
    **{f"gun/fire_{v}.ogg": (lambda v=v: gun_fire(v)) for v in range(3)},
    **{f"gun/fire_tail_{v}.ogg": (lambda v=v: gun_fire_tail(v)) for v in range(2)},
    "gun/lock.ogg": gun_lock, "turret/deploy.ogg": deploy, "turret/idle_hum.ogg": idle_hum, "turret/servo_loop.ogg": servo_loop,
    **{f"machine_gun/fire_{v}.ogg": (lambda v=v: mg_fire(v)) for v in range(3)},
    "machine_gun/spin_up.ogg": lambda: mg_spin("up"), "machine_gun/spin_down.ogg": lambda: mg_spin("down"),
    "machine_gun/spin_loop.ogg": mg_spin_loop, "machine_gun/overheat.ogg": overheat,
    **{f"shotgun/fire_{v}.ogg": (lambda v=v: sg_fire(v)) for v in range(3)},
    "sniper/charge.ogg": sniper_charge, "sniper/fire_tail.ogg": sniper_fire_tail,
    **{f"sniper/fire_{v}.ogg": (lambda v=v: sniper_fire(v)) for v in range(2)},
    **{f"rocket/launch_{v}.ogg": (lambda v=v: rocket_launch(v)) for v in range(2)},
    "rocket/launch_tail.ogg": rocket_launch_tail, "rocket/fly.ogg": rocket_fly,
    **{f"rocket/explode_{v}.ogg": (lambda v=v: rocket_explode(v)) for v in range(2)},
    **{f"missile/launch_{v}.ogg": (lambda v=v: missile_launch(v)) for v in range(2)},
    "missile/reload.ogg": missile_reload,
    **{f"missile/explode_{v}.ogg": (lambda v=v: missile_explode(v)) for v in range(2)},
    "turret/destroyed.ogg": destroyed, "turret/tier_up.ogg": tier_up, "turret/repair.ogg": repair,
    "tesla/charge.ogg": tesla_charge, **{f"tesla/zap_{v}.ogg": (lambda v=v: tesla_zap(v)) for v in range(2)},
    "tesla/zap_tail.ogg": tesla_zap_tail, **{f"tesla/crackle_{v}.ogg": (lambda v=v: tesla_crackle(v)) for v in range(2)},
    "laser/charge.ogg": laser_charge, **{f"laser/fire_{v}.ogg": (lambda v=v: laser_fire(v)) for v in range(2)},
    "laser/fire_tail.ogg": laser_fire_tail,
    "railgun/charge.ogg": railgun_charge, **{f"railgun/fire_{v}.ogg": (lambda v=v: railgun_fire(v)) for v in range(2)},
    "railgun/fire_tail.ogg": railgun_fire_tail,
    **{f"mortar/fire_{v}.ogg": (lambda v=v: mortar_fire(v)) for v in range(2)}, "mortar/fire_tail.ogg": mortar_fire_tail,
    **{f"railgun/impact_{v}.ogg": (lambda v=v: railgun_impact(v)) for v in range(2)},
    "workstation/loop.ogg": ws_loop, "workstation/weld.ogg": ws_weld, "workstation/press.ogg": ws_press, "workstation/done.ogg": ws_done,
    **{f"flamethrower/ignite_{v}.ogg": flame_ignite for v in range(2)}, "flamethrower/loop.ogg": flame_loop, "flamethrower/burning.ogg": burning,
    "shotgun/pump.ogg": sg_pump, **{f"shotgun/shell_{v}.ogg": (lambda v=v: shell_drop(v)) for v in range(2)},
    "repulsor/charge.ogg": repulsor_charge, **{f"repulsor/push_{v}.ogg": (lambda v=v: repulsor_push(v)) for v in range(2)},
    "repulsor/push_tail.ogg": repulsor_push_tail, "repulsor/dome_charge.ogg": dome_charge,
    **{f"repulsor/dome_burst_{v}.ogg": (lambda v=v: dome_burst(v)) for v in range(2)}, "repulsor/dome_burst_tail.ogg": dome_burst_tail,
    **{f"ion/fire_{v}.ogg": (lambda v=v: ion_fire(v)) for v in range(2)},
    **{f"plasma/repeater_fire_{v}.ogg": (lambda v=v: plasma_repeater_fire(v)) for v in range(3)},
    "plasma/vent.ogg": plasma_vent, "plasma/cannon_charge.ogg": plasma_cannon_charge,
    **{f"plasma/cannon_fire_{v}.ogg": (lambda v=v: plasma_cannon_fire(v)) for v in range(2)},
    **{f"plasma/cannon_hit_{v}.ogg": (lambda v=v: plasma_cannon_hit(v)) for v in range(2)},
    "control_hub/online.ogg": hub_online, "control_hub/offline.ogg": hub_offline,
    "control_hub/dish_loop.ogg": hub_dish_loop, "control_hub/ui_select.ogg": hub_ui_select,
    **{f"cobblestone/fire_{v}.ogg": (lambda v=v: cobblestone_fire(v)) for v in range(2)},
    **{f"snowball/fire_{v}.ogg": (lambda v=v: snowball_fire(v)) for v in range(3)},
    **{f"potato/fire_{v}.ogg": (lambda v=v: potato_fire(v)) for v in range(2)},
    **{f"arrow_launcher/fire_{v}.ogg": (lambda v=v: arrow_launcher_fire(v)) for v in range(2)},
    "makeshift_base/place.ogg": makeshift_place, "makeshift_base/destroyed.ogg": makeshift_destroyed,
    **{f"javelin/launch_{v}.ogg": (lambda v=v: javelin_launch(v)) for v in range(2)}, "javelin/fly.ogg": javelin_fly,
    "javelin/dive.ogg": javelin_dive, **{f"javelin/explode_{v}.ogg": (lambda v=v: javelin_explode(v)) for v in range(2)},
    **{f"brood/fire_{v}.ogg": (lambda v=v: brood_fire(v)) for v in range(2)}, "brood/capsule_land.ogg": brood_capsule_land,
    "brood/capsule_open_0.ogg": brood_capsule_open, "brood/capsule_open_1.ogg": brood_capsule_open, **{f"brood/spider_bite_{v}.ogg": (lambda v=v: spider_bite(v)) for v in range(2)},
    **{f"brood/spider_burst_{v}.ogg": (lambda v=v: spider_burst(v)) for v in range(2)},
    "hive/launch.ogg": hive_launch, "hive/drone_hum.ogg": drone_hum, **{f"hive/drone_shot_{v}.ogg": (lambda v=v: drone_shot(v)) for v in range(2)},
    **{f"hive/drone_kamikaze_{v}.ogg": (lambda v=v: drone_kamikaze(v)) for v in range(2)},
    "research/complete.ogg": research_complete, "brood/spider_leap.ogg": spider_leap,
    "javelin/doors_open.ogg": lambda: javelin_doors(1), "javelin/doors_close.ogg": lambda: javelin_doors(0),
    **{f"brood/spider_step_{v}.ogg": (lambda v=v: spider_step(v)) for v in range(4)},
}

if __name__ == "__main__":
    # Only missing files: a sound already replaced with real SFX (docs/SOUND_SHEET.md) survives a re-run.
    force = "--force" in sys.argv
    for rel, make in SOUNDS.items():
        path = OUT / rel
        if path.exists() and not force:
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        sf.write(path, make(), RATE, format="OGG", subtype="VORBIS")
        print("wrote", path.relative_to(OUT.parents[5]))
