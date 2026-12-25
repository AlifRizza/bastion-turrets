#!/usr/bin/env python3
"""Real SFX for Bastion Turrets cut from the user's source files in sfx/ (docs/SOUND_SHEET.md): each source is decoded
to mono 48 kHz, cut, faded, looped where the event loops, levelled by loudness (RMS dBFS of the whole clip: the
placeholder it replaces +2 dB, peaks capped at -0.5) and written as mono OGG Vorbis into
src/main/resources/assets/bastion/sounds/. Real takes are ~10 dB denser than the synthetic placeholders at the same
peak: levelled by peak they came out twice as loud as the turrets still on placeholders.
Variants are the same take a few percent higher or lower (the game adds its own +-8% on top). Re-run after replacing a
source file; tools/gen_sounds.py only writes missing files, so it never overwrites these.

    pip install numpy soundfile pillow    # and ffmpeg on PATH (decoding, spectrograms)
    python3 tools/cut_sfx.py                                  # cut every source into the mod's sounds
    python3 tools/cut_sfx.py --sheet "minigun.mp3" 0.55 3.4   # waveform + spectrogram with cut marks, to check by eye
"""
import subprocess
import sys
from pathlib import Path

import numpy as np
import soundfile as sf
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "sfx"
OUT = ROOT / "src/main/resources/assets/bastion/sounds"
RATE = 48000


def load(name):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(SRC / name), "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def cut(x, t0, t1=None, fade_in=0.003, fade_out=0.03):
    """x between t0 and t1 seconds (to the end without t1), with short linear fades so no cut clicks."""
    y = x[int(t0 * RATE):None if t1 is None else int(t1 * RATE)].copy()
    a, b = max(1, int(fade_in * RATE)), max(1, int(fade_out * RATE))
    y[:a] *= np.linspace(0, 1, a)
    y[-b:] *= np.linspace(1, 0, b)
    return y


def join(*parts, gap=0.0):
    silence = np.zeros(int(gap * RATE))
    out = [parts[0]]
    for p in parts[1:]:
        out += [silence, p]
    return np.concatenate(out)


def loop(x, crossfade):
    """A seamless loop: the end crossfades (equal power) into the start, so it is len(x) - crossfade long."""
    n = int(crossfade * RATE)
    out = x[:len(x) - n].copy()
    k = np.linspace(0, np.pi / 2, n)
    out[:n] = x[:n] * np.sin(k) + x[len(x) - n:] * np.cos(k)
    return out


def chain(*parts, crossfade):
    """parts one after another, each crossfading (equal power) into the next: one longer stretch of a steady sound."""
    n = int(crossfade * RATE)
    k = np.linspace(0, np.pi / 2, n)
    out = parts[0]
    for p in parts[1:]:
        out = np.concatenate([out[:-n], out[-n:] * np.cos(k) + p[:n] * np.sin(k), p[n:]])
    return out


def texture(x, spans, seconds, grain=0.25, seed=7):
    """A long stretch of a steady sound (an engine roar) that never repeats: random grain-long pieces of the (t0, t1)
    spans, overlapped by half under a sine window (constant power for unrelated pieces, so no pulsing at the grain
    rate). A short loop of the same roar repeats audibly on a long flight (user 10-14)."""
    rng = np.random.default_rng(seed)
    g = int(grain * RATE)
    window = np.sin(np.pi * (np.arange(g) + 0.5) / g)
    pieces = [x[int(a * RATE):int(b * RATE)] for a, b in spans]
    out = np.zeros(int(seconds * RATE) + g)
    for k in range(0, len(out) - g, g // 2):
        piece = pieces[rng.integers(len(pieces))]
        start = rng.integers(0, len(piece) - g)
        out[k:k + g] += piece[start:start + g] * window
    return out[g // 2:g // 2 + int(seconds * RATE)]


def muffle(x, hz):
    """x rolled off above hz (12 dB per octave, no phase shift): the same sound heard from far away."""
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    return np.fft.irfft(np.fft.rfft(x) / (1 + (f / hz) ** 2), len(x))


def pitch(x, factor):
    """Speed and pitch up by factor (a variant: a gunshot a few percent higher or lower still sounds like the same gun)."""
    n = int(len(x) / factor)
    return np.interp(np.arange(n) * factor, np.arange(len(x)), x)


def level(x, rms_db, peak_cap=-0.5):
    """x at rms_db loudness, turned down further if its peak would pass peak_cap dBFS."""
    y = x * (10 ** (rms_db / 20) / max(np.sqrt(np.mean(x ** 2)), 1e-12))
    peak = np.max(np.abs(y))
    return y if peak <= 10 ** (peak_cap / 20) else y * (10 ** (peak_cap / 20) / peak)


def limit(x, ceiling_db=-0.5, knee_db=-6.0):
    """x with only its peaks above knee_db bent (tanh) under ceiling_db: a few ms of a sharp transient (a bowstring's
    snap) that would clip at the take's gain, while a whole-clip level() would turn the rest of it down 4 dB."""
    c, k = 10 ** (ceiling_db / 20), 10 ** (knee_db / 20)
    a = np.abs(x)
    return np.where(a > k, np.sign(x) * (k + (c - k) * np.tanh((a - k) / (c - k))), x)


def scaled(x, t0, t1, rms_db):
    """x turned up or down so its stretch t0-t1 s is at rms_db: clips cut from one take afterwards keep their loudness
    relative to each other (a spin-down that starts as loud as the loop it follows; levelled on its own, its quiet tail
    would have pulled its start 10 dB above the loop)."""
    ref = x[int(t0 * RATE):int(t1 * RATE)]
    return x * (10 ** (rms_db / 20) / np.sqrt(np.mean(ref ** 2)))


def take(name, t0, t1, rms_db, fade_out=0.3):
    """A one-shot take (an SFX generator's) cut t0-t1, its first 0.3 s at rms_db (where a blast or a shot hits), peaks
    limited: takes of one sound made apart start equally loud, whatever their tails."""
    return limit(cut(scaled(load(name), t0, t0 + 0.3, rms_db), t0, t1, fade_in=0.002, fade_out=fade_out))


def write(rel, x):
    path = OUT / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    sf.write(path, x.astype(np.float32), RATE, format="OGG", subtype="VORBIS")  # as gen_sounds.py (ffmpeg may lack libvorbis)
    rms = 20 * np.log10(max(np.sqrt(np.mean(x ** 2)), 1e-9))
    print(f"wrote {rel:32s} {len(x) / RATE:5.2f} s  peak {20 * np.log10(np.max(np.abs(x))):5.1f}  rms {rms:6.1f} dBFS")


def variants(rel_fmt, x, rms_db, factors):
    for i, f in enumerate(factors):
        write(rel_fmt.format(i), level(pitch(x, f) if f != 1 else x, rms_db))


def sheet(name, marks=(), width=2000):
    """sfx/<name> as a waveform over a spectrogram (time left to right, a tick every 0.5 s, low pitches at the bottom),
    with red lines at the seconds in marks, into build/sfx-sheets/<name>.png: the cuts are checked by looking at it,
    since nobody here can listen (spin-up vs firing, a cut inside a shot, a loop seam)."""
    out = ROOT / "build/sfx-sheets" / (Path(name).stem + ".png")
    out.parent.mkdir(parents=True, exist_ok=True)
    wave, spec = out.with_suffix(".wave.png"), out.with_suffix(".spec.png")
    run = lambda graph, path: subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(SRC / name), "-lavfi", graph, str(path)], check=True)
    run(f"aformat=channel_layouts=mono,showwavespic=s={width}x160:colors=white", wave)
    run(f"aformat=channel_layouts=mono,showspectrumpic=s={width}x480:legend=0:scale=log:fscale=log:color=intensity", spec)
    top, bottom = Image.open(wave).convert("RGB"), Image.open(spec).convert("RGB").resize((width, 480))
    img = Image.new("RGB", (width, 160 + 480), (12, 14, 18))
    img.paste(top, (0, 0))
    img.paste(bottom, (0, 160))
    duration = len(load(name)) / RATE
    draw = ImageDraw.Draw(img)
    for t in np.arange(0, duration, 0.5):
        x = int(t / duration * width)
        draw.line([(x, 0), (x, img.height)], fill=(70, 80, 90))
        draw.text((x + 3, 3), f"{t:.1f}", fill=(220, 230, 240))
    for t in marks:
        x = int(t / duration * width)
        draw.line([(x, 0), (x, img.height)], fill=(255, 60, 50), width=3)
        draw.text((x + 4, 145), f"{t:.3f}", fill=(255, 90, 80))
    img.save(out)
    wave.unlink()
    spec.unlink()
    print("wrote", out.relative_to(ROOT))


# --- 0.6.0 hybrid kitbash (CLAUDE.md "Hybrid SFX Design & Sample Kitbashing Workflow") -----------------------------
# Real takes from sfx/ for the body of each shot, earshot renders in sfx/earshot/ for what the takes lack: the bank's
# synthesized sub hits (cut_hit/punch, cut_hit/kick: `earshot sfx render`), new takes of the catalogue's learned
# public-domain recordings (explosion/small pops, shield/block clank: `earshot make --sound ... --seed N`). Nothing is
# played as it was: every layer is cut, pitched, filtered and stacked into a new sound.

def highpass(x, hz):
    """x rolled off below hz (12 dB per octave, no phase shift): thins a layer so it does not muddy the low end."""
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    r = (f / hz) ** 2
    return np.fft.irfft(np.fft.rfft(x) * r / (1 + r), len(x))


def stack(seconds, *layers):
    """layers mixed into seconds of silence: each (signal, at_s, gain_db); the sum's peak is left to level()/limit()."""
    out = np.zeros(int(seconds * RATE))
    for sig, at, gain in layers:
        a = int(at * RATE)
        n = min(len(sig), len(out) - a)
        out[a:a + n] += sig[:n] * 10 ** (gain / 20)
    return out


def peaked(x):
    return x / max(np.max(np.abs(x)), 1e-12)


def finish(x, fade_out, ring=None):
    """A one-shot ready to write: rung down exponentially from its peak with a time constant of ring seconds (so a shot
    cut short to fit a fast fire rate does not stop at -20 dB), no DC (the sub layers carry some), 4 ms / fade_out
    fades, peaks limited, 2 ms of silence each side (Vorbis rings before a transient at sample 0: earshot sfx check)."""
    if ring:
        k = int(np.argmax(np.abs(x)))
        t = np.maximum(np.arange(len(x)) - k, 0) / RATE
        x = x * np.exp(-t / ring)
    x = highpass(x - np.mean(x), 20)
    pad = np.zeros(int(0.002 * RATE))
    return np.concatenate([pad, limit(cut(x, 0, fade_in=0.004, fade_out=fade_out)), pad])


def hybrid_060():
    # Autocannon (8.5 shots a second, user 21:06): the Machine Gun made heavier (user 23:00: "adjustment dari suara machine
    # gun"). Each shot plays the MG barrage's roar from one of three points near its start,
    # 5.7 semitones down so the rotary roar is deeper and longer (0.47 s: the next shots' roar overlaps it, they chain
    # into one heavy barrage); under every shot the bank's sub punch, so each round still lands as a thud in the roar,
    # and the catalogue clank's first 50 ms (high-passed, quiet) for the breech.
    # One gain per take (review 2026-11-22): the roars keep the take's own loudness against each other (no level per
    # shot), the sub and the clank sit under each roar's peak (fixed under the first roar, they swamped the quietest one:
    # earshot read it as a snare), and one trim sets the whole set: the loudest shot's loudest 50 ms near -11.5 dBFS,
    # 1-2 dB over the Machine Gun's (was -9: at 8.5 a second it read louder, not only heavier). Cut points 0.700, 0.715,
    # 0.725 s: earshot's "heavy autocannon" z +3.0..+3.5 there, falling to +1.4..+2.2 past 0.745 (the MG's own 0.755 read as a snare).
    mg = scaled(load("machine_gun_fire.wav"), 0.715, 0.865, -15.0)
    roars = [pitch(cut(mg, t0, 1.05, fade_in=0.002, fade_out=0.06), 0.72) for t0 in (0.700, 0.715, 0.725)]
    sub = peaked(load("earshot/sub_punch.wav"))
    clank = peaked(highpass(pitch(cut(load("earshot/clank.wav"), 0.0, 0.05, fade_in=0.001, fade_out=0.02), 0.8), 600))
    for i, roar in enumerate(roars):
        top = np.max(np.abs(roar))
        shot = finish(stack(0.5, (roar, 0, 0), (sub * top, 0, -4), (clank * top, 0.02, -15)), 0.08)
        write(f"autocannon/fire_{i}.ogg", shot * 10 ** (0.8 / 20))
    # Far away: the MG's distant shots (its trail take, one gain), the same 5.7 semitones down and a little darker; the
    # louder about 4.5 dB under the loudest near shot, as the other far tails.
    trail = scaled(load("machine_gun_fire_trail.wav"), 0.365, 0.528, -15.0)
    for i, (t0, t1) in enumerate(((0.365, 0.442), (0.442, 0.528))):
        far = muffle(pitch(cut(trail, t0, t1 + 0.12, fade_in=0.002, fade_out=0.05), 0.72), 2400)
        write(f"autocannon/fire_tail_{i}.ogg", finish(far, 0.06, ring=0.05) * 10 ** (-2.4 / 20))

    # Flak Cannon (explosive buckshot, user 21:39): one big shotgun boom 3.4 semitones down with the mortar's hollow
    # thoomp and the bank's sub kick under it, then the pellets blowing up: 10 pops (the first 90 ms of the catalogue's
    # small explosions, pitched up 1.35-1.9x so they read small, high-passed) scattered 70-330 ms after the shot, 15 dB
    # and more under the boom (at 9 dB the crackle took the peak and the shot read as a whoosh), each quieter than the last. Three takes with their own crackle (not just a pitch shift).
    boom = peaked(pitch(cut(load("shotgun_fire.wav"), 0.315, 1.25, fade_in=0.002, fade_out=0.3), 0.82))
    thoomp = peaked(cut(load("mortar_generated.wav"), 0.487, 1.05, fade_in=0.002, fade_out=0.25))
    kick = peaked(load("earshot/sub_kick.wav"))
    pops = [peaked(cut(load(f"earshot/pop_{i}.wav"), 0.0, 0.09, fade_in=0.001, fade_out=0.03)) for i in range(3)]
    for v in range(3):
        rng = np.random.default_rng(60 + v)
        crackle = []
        for k, at in enumerate(np.sort(rng.uniform(0.07, 0.33, 10))):
            p = highpass(pitch(pops[rng.integers(3)], rng.uniform(1.35, 1.9)), 900)
            crackle.append((peaked(p), at, -15.0 - 0.6 * k + rng.uniform(-1.5, 1.5)))
        flak = stack(0.95, (boom, 0, 0), (thoomp, 0, -6), (kick, 0, -4), *crackle)
        write(f"flak/fire_{v}.ogg", level(finish(flak, 0.25), -17.5))

    # Anti-Air (3.5 a second from four barrels, user 21:31), rebuilt 23:45 from the user's own take: the audio of a video
    # the user generated of this turret firing ("udah pas suara tembakannya"; sfx/anti_air_turret_video.wav). One gain for
    # the take (its first shot's opening 50 ms at -8 dB; near shots written 0.6 dB under finish()'s ceiling, which the sharp first shot overshoots in
    # Vorbis: the loudest 50 ms of a shot at about -10.7 dBFS, as the Gun's). Its shots come 0.13 to 0.25 s
    # apart, so each is cut just before the next one starts (the first three, the most isolated: z +3.6..+3.75 for "an
    # anti-aircraft autocannon firing"), cleaned below 30 Hz, and given what the take's dry shots lack once cut: an outdoor
    # tail (outdoor(), the shot's reflections off open ground, 9 dB under it), so it does not stop dead between shots.
    video = scaled(load("anti_air_turret_video.wav"), 3.712, 3.762, -8.0)
    for i, (t0, t1) in enumerate(((3.711, 3.948), (3.952, 4.154), (4.163, 4.340))):
        shot = highpass(cut(video, t0, t1, fade_in=0.001, fade_out=0.03), 30)
        out = finish(stack(0.75, (shot, 0, 0), (outdoor(shot, 0.7, 0.16, 3000, seed=i), 0.012, -9)), 0.15)
        write(f"anti_air/fire_{i}.ogg", out * 10 ** (-0.6 / 20))
    # Far away: two later shots of the take, darkened (2.4 kHz), each followed by the take's own roll across the field
    # (the decay after the drone it shot down bursts at 7.6 s, from 7.66 s, past that burst's onset, 8 dB under the
    # shot): the outdoor() tail read as a hum, a copied echo as synthetic (earshot p_real 0.25); this one reads as a
    # distant cannon (z +3.8) and most real (p_real 0.6). 5 dB down: the loudest 50 ms about 4 dB under a near shot,
    # as the Autocannon's and the Machine Gun's far tails.
    for i, (t0, b0) in enumerate(((6.619, 7.66), (6.823, 7.72))):
        shot = peaked(muffle(highpass(cut(video, t0, t0 + 0.14, fade_in=0.002, fade_out=0.04), 40), 2400))
        roll = peaked(muffle(highpass(cut(video, b0, b0 + 1.64, fade_in=0.02, fade_out=0.5), 40), 2000))
        write(f"anti_air/fire_tail_{i}.ogg", finish(stack(1.6, (shot, 0, 0), (roll, 0.03, -8)), 0.4) * 10 ** (-5.0 / 20))

    # Blue Inferno (0.6.0 batch 2, Mk3 of the Flamethrower, spec 2026-11-22): the Flamethrower's own take, one gain for
    # all of it (no level per cut; one trim). Ignite: its two bursts, 2.8 semitones down, 0.6 s each, not overlapping
    # (earshot "a flamethrower roaring" z +3.2 / +3.6, p_real 0.55 / 0.69; a darkened body layer or the bank's sub kick
    # under them read as synthetic, z +2.5..+2.9). Loop: the steady-roar texture 2.5 semitones down with the take itself
    # darkened to 350 Hz 2 dB under it (a heavier roar: z +3.1 against the Mk1 loop's +2.5), looped seamlessly.
    flame = scaled(load("flamethrower_generated.wav"), 1.2, 3.6, -16.0)
    for i, t0 in enumerate((0.29, 6.09)):
        burst = pitch(cut(flame, t0, t0 + 0.6, fade_in=0.002, fade_out=0.3), 0.85)
        write(f"blue_inferno/ignite_{i}.ogg", finish(burst, 0.3) * 10 ** (6.5 / 20))
    roar = pitch(texture(flame, ((1.2, 3.6), (6.4, 8.65)), 6.25), 0.865)
    roar = roar + muffle(roar, 350) * 10 ** (-2 / 20)
    roar = loop(roar, 0.25)
    roar = highpass(roar - np.mean(roar), 20)  # no DC from the dark layer; the FFT filter is circular, so the seam holds
    write("blue_inferno/loop.ogg", level(roar, -15.5, peak_cap=-3.0))

    # Laser Scythe (0.6.0 batch 2, Mk3 of the Laser Rifle, spec 2026-11-22): the Laser Rifle's take (one gain), each of its
    # two shots rebuilt as a sweep 2 semitones down: the discharge's first quarter second, then its pulsing body held on
    # for the beam's one-second sweep (a never-repeating texture of it), then its own ring-out; the charge stays laser.charge.
    laser = scaled(load("laser_rifle_generated.wav"), 3.05, 3.95, -14.5)
    for i, (t0, body, ring) in enumerate(((3.025, (3.12, 3.85), (3.9, 4.95)), (7.937, (8.03, 8.75), (8.8, 10.0)))):
        attack = cut(laser, t0, t0 + 0.28, fade_in=0.002, fade_out=0.06)
        hold = cut(texture(laser, (body,), 1.15, grain=0.25, seed=11 + i), 0, fade_in=0.06, fade_out=0.12)  # 0.2: a comb ring (earshot)
        tail = cut(laser, ring[0], ring[1], fade_in=0.08, fade_out=0.4)
        sweep = stack(2.35, (attack, 0, 0), (hold, 0.2, -1), (tail, 1.25, 0))
        write(f"laser_scythe/sweep_{i}.ogg", finish(pitch(sweep, 0.89), 0.4))
    # Its charge: the Laser Rifle's second charge, 2 semitones down like the sweep, cut so it lasts the Scythe's 40 ticks
    # and ends on the shot (the Rifle's 2.5 s ran half a second into the sweep; ClientTurret speeds it for other charges).
    write("laser_scythe/charge.ogg", finish(pitch(cut(laser, 7.94 - 2.0 * 0.89, 7.94, fade_in=0.05, fade_out=0.02), 0.89), 0.02) * 10 ** (4 / 20))
    executioner_sfx()
    skyguard_sfx()


def executioner_sfx():
    """Executioner (0.6.0 batch 3, Mk3 of the Gun Turret, spec 2026-11-22): the Gun's own take, one gain for all of it.
    Its shot: the whole Gun shot 3 semitones down (bigger, slower), the bank's sub punch under its peak for weight and the
    take's reflections off open ground (outdoor()) 10 dB under it; three takes 2.6-3.4 semitones down, each its own
    reflections; the loudest 50 ms as the Gun's (-10.7 dBFS). Far away: the Gun's distant tail the same 3 semitones down,
    darker, about 4 dB under a near shot as the other 0.6.0 far tails. An execute hit (x3 on a wounded
    target, heard on the target): the Railgun impact take's crack (its 4th impact, first 0.32 s) 2 semitones up so it
    reads small and close, over the bank's sub kick: a short heavy thud, not an explosion."""
    gun = scaled(load("gun_fire.wav"), 0.06, 0.11, -9.0)
    sub = peaked(load("earshot/sub_punch.wav"))
    for i, factor in enumerate((0.84, 0.82, 0.86)):
        shot = cut(pitch(highpass(gun, 30), factor), 0.0, fade_in=0.001, fade_out=0.08)  # high-pass first: the FFT filter wraps the attack into the end
        top = np.max(np.abs(shot))
        peak_at = int(np.argmax(np.abs(shot))) / RATE
        out = stack(1.1, (shot, 0, 0), (sub * top, max(0.0, peak_at - 0.057), -5), (outdoor(shot, 0.9, 0.18, 2800, seed=20 + i), 0.01, -10))
        write(f"executioner/fire_{i}.ogg", finish(out, 0.2))
    tail = scaled(load("rifle_gun_tail.wav"), 0.0, 0.05, -9.0)
    for i, factor in enumerate((0.84, 0.81)):
        far = muffle(pitch(cut(tail, 0.0, 1.0, fade_in=0.002, fade_out=0.15), factor), 2400)
        write(f"executioner/fire_tail_{i}.ogg", finish(far, 0.15) * 10 ** (-3.0 / 20))
    crack = peaked(pitch(cut(load("railgun_impact_generated.wav"), 7.597, 7.917, fade_in=0.001, fade_out=0.12), 1.12))
    kick = peaked(load("earshot/sub_kick.wav"))
    hit = stack(0.6, (crack, 0, 0), (kick, 0.004, -9))  # the kick at -3 read less like an impact (z +3.72 vs +3.89)
    write("executioner/execute.ogg", level(finish(hit, 0.15, ring=0.16), -17.5) * 10 ** (-1.0 / 20))  # loudest 50 ms near the Railgun impact's


def skyguard_sfx():
    """Skyguard (0.6.0 batch 4, Mk3 of the Anti-Air, spec 2026-12-12): the Anti-Air's own take (the user's video audio,
    sfx/anti_air_turret_video.wav), one gain for all of it, the same as the Anti-Air's. A near shot: one of the Anti-Air's
    three cut shots 2 semitones down (a heavier cannon on a bigger mount), the bank's sub punch under its peak for the
    weight, and the take's reflections off open ground (outdoor()) under it so it rolls out instead of stopping dead
    between a pod's shots (2.5 a second each, up to three pods). Far away: the Anti-Air's two far shots with the take's
    own roll after them, the shots 2 semitones down (the roll as it is). Three pods firing together play one shot (TurretFireEffects), so a
    near shot is no louder than the Anti-Air's."""
    video = scaled(load("anti_air_turret_video.wav"), 3.712, 3.762, -8.0)
    sub = peaked(load("earshot/sub_punch.wav"))
    down = 2 ** (-2 / 12)
    for i, (t0, t1) in enumerate(((3.711, 3.948), (3.952, 4.154), (4.163, 4.340))):
        shot = cut(pitch(highpass(cut(video, t0, t1, fade_in=0.001, fade_out=0.03), 30), down), 0.0, fade_in=0.001, fade_out=0.04)
        top = np.max(np.abs(shot))
        peak_at = int(np.argmax(np.abs(shot))) / RATE
        out = stack(0.95, (shot, 0, 0), (sub * top, max(0.0, peak_at - 0.057), -6), (outdoor(shot, 0.8, 0.18, 2800, seed=30 + i), 0.012, -9))
        write(f"skyguard/fire_{i}.ogg", finish(out, 0.2) * 10 ** (-2.2 / 20))  # the take's trim: no shot over -1.4 dBTP
    for i, (t0, b0) in enumerate(((6.619, 7.66), (6.823, 7.72))):
        shot = peaked(muffle(highpass(cut(video, t0, t0 + 0.14, fade_in=0.002, fade_out=0.04), 40), 2400))
        roll = peaked(muffle(highpass(cut(video, b0, b0 + 1.64, fade_in=0.02, fade_out=0.5), 40), 2000))
        # Only the shot goes down: the roll pitched with it read as a rising whip (earshot sfx check) and less real.
        write(f"skyguard/fire_tail_{i}.ogg", finish(stack(1.7, (pitch(shot, down), 0, 0), (roll, 0.035, -8)), 0.4) * 10 ** (-5.0 / 20))


def thunderhead_sfx():
    """Thunderhead Obelisk (0.6.1, Mk3 of the Tesla Coil, spec 2026-12-13). Strike: the Tesla take's sharpest crack (its
    first 0.12 s at the Tesla's own gain, 3 semitones down: a bigger bolt) for the snap; under it a close thunder clap from
    earshot's catalogue (thunder/crack, learned from public-domain recordings, seeds 1 and 2 in sfx/earshot/) from just
    before its peak, high-passed at 60 Hz, 2.4 s of its roll; and the bank's sub punch for the blow. Five strikes come
    0.2 s apart, so the rolls overlap into one long peal. Far: the catalogue's distant thunder, muffled. Charge (2 s =
    charge_ticks 40): the catalogue's tension rise up to its peak, the Tesla charge's buzz stretched over it (texture),
    swelling, and the Tesla's crackle at the end as the signal leaves."""
    tesla = scaled(load("tesla_coil_generated.wav"), 3.31, 3.61, -14.0)
    snap = peaked(pitch(cut(tesla, 3.302, 3.422, fade_in=0.001, fade_out=0.03), 2 ** (-3 / 12)))
    sub = peaked(load("earshot/sub_punch.wav"))
    for i, name in enumerate(("thunder_crack_1.wav", "thunder_crack_2.wav")):
        clap = load("earshot/" + name)
        pk = int(np.argmax(np.abs(clap))) / RATE
        # High-passed before the cut: the filter works on the whole clip at once and rang at a cut's hard ends (a click).
        body = peaked(cut(highpass(clap, 60), max(0.0, pk - 0.08), pk + 2.4, fade_in=0.004, fade_out=0.9))
        out = stack(2.6, (snap, 0, -5), (body, 0.02, 0), (sub, 0.0, -7))
        # -19: a cycle's five strikes overlap 0.2 s apart; summed they stay under 0 dBFS (061_thunderhead_schedule.wav).
        write(f"thunderhead/strike_{i}.ogg", finish(level(out, -19.0), 0.9) * 10 ** (-4.0 / 20))
    far = load("earshot/thunder_distant_1.wav")
    pk = int(np.argmax(np.abs(far))) / RATE
    write("thunderhead/strike_tail.ogg", finish(level(cut(muffle(highpass(far, 40), 2000), max(0.0, pk - 0.9), pk + 2.6, fade_in=0.2, fade_out=1.0), -22.0), 1.0))
    rise = load("earshot/charge_riser.wav")
    pk = int(np.argmax(np.abs(rise))) / RATE
    riser = peaked(cut(rise, max(0.0, pk - 1.9), pk + 0.1, fade_in=0.15, fade_out=0.05))
    buzz = texture(tesla, ((7.62, 8.15),), 2.0, grain=0.12, seed=21)
    buzz = peaked(buzz) * np.linspace(0.15, 1.0, len(buzz)) ** 2
    crackle = peaked(cut(tesla, 2.783, 3.083, fade_in=0.002, fade_out=0.1))
    write("thunderhead/charge.ogg", finish(level(stack(2.15, (riser, 0, -3), (buzz, 0, -6), (crackle, 1.8, -9)), -19.0), 0.1))


def cluster_sfx():
    """Devastator Cluster Battery (0.6.2, Mk3 of the Salvo Pod, spec 2026-12-22). Launch: the Rocket Launcher take's one
    clean launch four times over, 5 to 7 semitones down and a few hundredths apart (four big motors, not one), on the
    Mortar's hollow thoomp for the tubes and the bank's sub kick; then the missiles' flight roar (texture) 6 semitones
    down dying away as they climb, and reflections off open ground. Split: a small explosion of earshot's catalogue (its
    pops, sfx/earshot/) a little down, with the launch's hiss thrown out of it. Bomblets: both explosions
    of the Missile Launcher's take, 2 to 4 semitones up, high-passed at 90 Hz (with their full
    low end they read as a kick drum) and rung down short, a pop's crack on top. Far: launch, thoomp and roar darkened, with a longer roll."""
    rocket = scaled(load("rocket_launcher_generated.wav"), 0.555, 0.95, -14.0)
    missile = load("missile_launcher_generated.wav")
    motor = cut(rocket, 0.555, 0.95, fade_in=0.002, fade_out=0.12)
    thoomp = peaked(pitch(cut(load("mortar_generated.wav"), 0.487, 1.05, fade_in=0.002, fade_out=0.25), 2 ** (-4 / 12)))
    kick = peaked(load("earshot/sub_kick.wav"))
    pops = [peaked(cut(load(f"earshot/pop_{i}.wav"), 0.0, 0.35, fade_in=0.001, fade_out=0.12)) for i in range(3)]
    down = 2 ** (-6 / 12)
    for v in range(2):
        rng = np.random.default_rng(80 + v)
        four = [(peaked(pitch(motor, 2 ** (-(5 + rng.uniform(0, 2)) / 12))), at, -3 - 1.5 * i) for i, at in enumerate((0.0, 0.03, 0.055, 0.09))]
        roar = pitch(texture(missile, ((0.70, 1.35), (3.95, 4.70), (7.12, 7.95)), 1.5, seed=30 + v), down)
        roar = peaked(cut(roar, 0, 2.0, fade_in=0.12, fade_out=0.6)) * np.exp(-np.arange(int(2.0 * RATE)) / RATE / 0.75)
        crack = pitch(pops[v], 2 ** (-7 / 12))  # the gas punching out: the take's launch swells, it has no edge of its own
        dry = stack(2.3, (crack, 0, 0), *four, (thoomp, 0.0, -2), (kick, 0.0, -4), (roar, 0.12, -9))
        out = finish(stack(2.6, (dry, 0, 0), (outdoor(dry[:int(0.8 * RATE)], 1.2, 0.3, 2400, seed=40 + v), 0.02, -9)), 0.6)
        write(f"cluster/fire_{v}.ogg", level(out, -16.0, peak_cap=-1.5))
    hiss = peaked(highpass(cut(rocket, 0.62, 0.95, fade_in=0.02, fade_out=0.2), 1200))
    for v in range(2):
        pop = pitch(pops[v], 2 ** (-3 / 12))
        write(f"cluster/split_{v}.ogg", level(finish(stack(0.36, (pop, 0, 0), (hiss, 0.02, -9)), 0.15), -19.0, peak_cap=-1.5))
    for v, (take_, t0, up) in enumerate(((missile, 1.89, 3), (missile, 5.17, 2), (missile, 5.17, 4))):
        whole = cut(take_, t0, t0 + 1.3)
        top = t0 + max(0.0, int(np.argmax(np.abs(whole))) / RATE - 0.03)  # from its peak: the take swells into it for 0.2 s
        blast = peaked(highpass(pitch(cut(take_, top, top + 1.3, fade_in=0.004, fade_out=0.5), 2 ** (up / 12)), 90))
        write(f"cluster/bomblet_{v}.ogg", level(finish(stack(0.75, (blast, 0, 0), (pops[v], 0, -6)), 0.3, ring=0.27), -20.0, peak_cap=-3.0))
    far = stack(2.6, (peaked(pitch(motor, down)), 0, -2), (thoomp, 0, 0), (peaked(cut(pitch(texture(missile, ((0.70, 1.35), (3.95, 4.70)), 1.6, seed=44), down), 0, 2.2, fade_in=0.15, fade_out=1.2)), 0.1, -5))
    write("cluster/tail.ogg", level(finish(stack(3.0, (muffle(far, 900), 0, 0), (outdoor(far[:int(0.8 * RATE)], 2.0, 0.55, 700, seed=46), 0.05, -6)), 0.8), -20.5))


def hyperion_sfx():
    """Hyperion Plasma Array and Plasma Meltdown (0.6.3, spec 2026-12-23). Shot: the Repeater's own three (user's
    plasma_gun.mp3), 3 to 4 semitones down with the Plasma Cannon's bark (its take's shot, high-passed) on top, short: ten a
    second run into one stream, so each is a few dB under a Repeater shot. Vent: the Cannon's long decay turned to a steady
    breath (texture), a catalogue air charge let out over it, a clank as the fins open. Meltdown: the Tesla take's crack, a
    little up, on the Cannon's hit 4 semitones up and cut short, with a pop for its edge: wet and electric, no boom."""
    gun = load("plasma_gun.mp3")
    cannon = scaled(load("plasma_cannon_generated.wav"), 1.33, 1.63, -14.0)
    tesla = scaled(load("tesla_coil_generated.wav"), 3.31, 3.61, -14.0)
    bark = peaked(highpass(pitch(cut(cannon, 1.33, 1.60, fade_in=0.002, fade_out=0.15), 2 ** (3 / 12)), 700))
    for v, (t0, t1) in enumerate(((3.082, 3.322), (3.322, 3.572), (3.572, 3.822))):
        shot = peaked(pitch(cut(gun, t0, t1, fade_in=0.001, fade_out=0.08), 2 ** (-(3 + 0.5 * v) / 12)))
        write(f"hyperion/fire_{v}.ogg", level(finish(highpass(stack(0.30, (shot, 0, 0), (bark, 0.004, -7)), 70), 0.12, ring=0.075), -18.5, peak_cap=-2.0))
    breath = peaked(texture(cannon, ((2.9, 4.4), (6.2, 7.1)), 2.4, seed=91))
    breath = highpass(breath, 900) * np.exp(-np.arange(len(breath)) / RATE / 1.0)  # steam, not a rumble: it read as an explosion with its low end
    air = peaked(load("earshot/charge_air.wav"))[::-1]  # let out, not drawn in
    clank = peaked(load("earshot/clank.wav"))
    write("hyperion/vent.ogg", level(finish(stack(2.4, (peaked(breath), 0, 0), (highpass(air[:int(1.6 * RATE)], 600), 0.02, -4), (highpass(clank, 200), 0.0, -15)), 0.8), -22.0, peak_cap=-2.0))
    for v, (zap, hit, up) in enumerate(((3.302, 0, 4), (8.185, 1, 3), (3.302, 1, 5))):
        crack = peaked(pitch(cut(tesla, zap, zap + 0.22, fade_in=0.001, fade_out=0.12), 2 ** (1.5 / 12)))
        t0 = (2.36, 5.62)[hit]
        splash = peaked(highpass(pitch(cut(cannon, t0, t0 + 0.8, fade_in=0.002, fade_out=0.4), 2 ** (up / 12)), 110))
        pop = peaked(cut(load(f"earshot/pop_{v}.wav"), 0.0, 0.3, fade_in=0.001, fade_out=0.12))
        write(f"hyperion/meltdown_{v}.ogg", level(finish(stack(0.6, (splash, 0, -3), (crack, 0, 0), (pop, 0, -9)), 0.25, ring=0.22), -21.5, peak_cap=-3.0))


def supernova_sfx():
    """Plasma Cannon implosion and Supernova Cannon (0.6.3, spec 2026-12-24). Implode (0.42 s: Mk1's pull is 8 ticks, Mk2's
    6): the Cannon's own hit played backwards, a semitone or two up, inside a catalogue breath drawn in; it swells and stops
    dead where the hit (cannon_hit) comes in. Charge (2 s = charge_ticks 40): the Cannon's charge an octave down and twice as
    long over a reversed deep whoosh. Fire: the Cannon's shot 5 semitones down, a kick and a deep whoosh as the sun leaves.
    Hold (1.5 s = pull_ticks 30): the Cannon's decay turned to a groan 7 semitones down that beats faster and faster, the
    Tesla's buzz in it, a huge explosion backwards into the end. Burst: that explosion (two catalogue renders, learned from
    public-domain recordings), the Cannon's hit 5 semitones down and the Tesla's crack on its edge, its echo off open ground."""
    cannon = scaled(load("plasma_cannon_generated.wav"), 1.33, 1.63, -14.0)
    tesla = scaled(load("tesla_coil_generated.wav"), 3.31, 3.61, -14.0)
    huge = [highpass(load(f"earshot/explosion_huge_{n}.wav"), 28) for n in (3, 7)]
    breath, reverse = load("earshot/rise_breath_6.wav"), load("earshot/rise_reverse_4.wav")
    for v, (t0, up, air) in enumerate(((2.36, 1.5, breath), (5.62, 2.5, reverse))):
        back = peaked(pitch(cut(cannon, t0, t0 + 0.5, fade_in=0.001, fade_out=0.1), 2 ** (up / 12))[::-1])
        back = back[-int(0.42 * RATE):]
        end = int(np.argmax(np.abs(air))) + int(0.01 * RATE)
        drawn = peaked(air[max(0, end - int(0.42 * RATE)):end])
        swell = np.linspace(0.12, 1, int(0.42 * RATE)) ** 1.6
        x = stack(0.42, (back, 0.42 - len(back) / RATE, 0), (highpass(drawn, 300), 0.42 - len(drawn) / RATE, -4)) * swell
        write(f"plasma/cannon_implode_{v}.ogg", level(finish(x, 0.035), -18.5, peak_cap=-3.0))
    charge = pitch(cut(cannon, 0.325, 1.33, fade_in=0.002, fade_out=0.003), 0.5)
    air = load("earshot/whoosh_deep_5.wav")[::-1]
    write("supernova/charge.ogg", level(finish(stack(2.0, (peaked(charge), 0, 0), (peaked(air), 2.0 - len(air) / RATE, -7)), 0.03), -17.0, peak_cap=-2.0))
    shot = peaked(pitch(cut(cannon, 1.33, 2.30, fade_in=0.002, fade_out=0.35), 2 ** (-5 / 12)))
    kick, whoosh = peaked(load("earshot/sub_kick.wav")), peaked(load("earshot/whoosh_deep_5.wav"))
    write("supernova/fire.ogg", level(finish(stack(2.1, (shot, 0, 0), (kick, 0, -5), (peaked(load("earshot/boom_deep_2.wav")), 0, -8), (whoosh, 0.06, -9)), 0.6), -16.5, peak_cap=-1.5))
    n = int(1.5 * RATE)
    t = np.arange(n) / RATE
    groan = peaked(pitch(texture(cannon, ((2.9, 4.4), (6.2, 7.1)), 1.1, seed=33), 2 ** (-7 / 12)))[:n]
    groan = np.pad(groan, (0, n - len(groan))) * (0.62 + 0.38 * np.sin(2 * np.pi * (6 * t + 5.5 * t ** 2)))  # 6 to 22 beats a second
    buzz = peaked(texture(tesla, ((7.62, 8.15),), 1.5, grain=0.12, seed=22))
    k = int(np.argmax(np.abs(huge[0])))
    into = peaked(huge[0][k:k + int(0.9 * RATE)])[::-1]
    x = stack(1.5, (groan * (0.35 + 0.65 * t / 1.5), 0, 0), (buzz * (t / 1.5) ** 2, 0, -8), (into * np.linspace(0, 1, len(into)) ** 2, 0.6, -3))
    write("supernova/hold.ogg", level(finish(x, 0.02), -16.5, peak_cap=-2.0))
    for v, boom in enumerate(huge):
        k = max(0, int(np.argmax(np.abs(boom))) - int(0.01 * RATE))
        boom = peaked(cut(boom[k:], 0, 3.6, fade_in=0.002, fade_out=1.4))
        hit = peaked(pitch(cut(cannon, (2.36, 5.62)[v], (2.36, 5.62)[v] + 1.6, fade_in=0.001, fade_out=0.9), 2 ** (-5 / 12)))
        crack = peaked(pitch(cut(tesla, 3.302, 3.50, fade_in=0.001, fade_out=0.1), 2 ** (-4 / 12)))
        dry = stack(4.4, (boom, 0, 0), (hit, 0, -2), (crack, 0, -6), (peaked(load("earshot/sub_punch.wav")), 0, -5))
        write(f"supernova/burst_{v}.ogg", level(finish(stack(4.4, (dry, 0, 0), (outdoor(dry[:int(1.2 * RATE)], 2.6, 0.8, 1400, 61 + v), 0.05, -7)), 1.4), -15.5, peak_cap=-2.0))


def deflector_sfx():
    """The Repulsors' deflector (0.6.4, spec 2026-12-24): a field that rings when it is struck. A desk bell lowered a few
    semitones and beaten at 70 a second (electric, not a bell any more), a sword's clang and a struck shield on its edge
    (catalogue renders), the Ion take's zap for the discharge, and the Repulsor's own whoosh a fifth up: the projectile
    thrown back. The first mix, without the bell, read as a snare hit. Far: that, muffled."""
    ion, push = load("ion_generated.wav"), load("repulsor_generated.wav")
    bell, clang = load("earshot/bell_desk_1.wav"), load("earshot/hit_metal_1.wav")
    for v, (t0, up, w0) in enumerate(((2.227, 0, 0.90), (7.672, 1.5, 3.66), (2.227, -2, 0.90))):
        step = 2 ** (up / 12)
        ring = pitch(cut(bell, 0, 1.6, fade_out=0.6), 0.8 * step)
        ring = peaked(ring * (0.4 + 0.6 * np.sin(2 * np.pi * 70 * step * np.arange(len(ring)) / RATE)))
        blow = peaked(highpass(pitch(load(f"earshot/shield_block_{v + 1}.wav"), 1.5 * step), 700))
        edge = peaked(highpass(pitch(clang, 1.2 * step), 600))
        zap = peaked(highpass(pitch(cut(ion, t0, t0 + 0.4, fade_in=0.002, fade_out=0.25), 1.25 * step), 500))
        air = peaked(highpass(pitch(cut(push, w0, w0 + 0.9, fade_in=0.01, fade_out=0.4), 1.5 * step), 200))
        x = stack(0.9, (ring, 0, 0), (edge, 0, -9), (blow, 0, -12), (zap, 0.004, -5), (air, 0.05, -10))
        write(f"repulsor/deflect_{v}.ogg", level(finish(x, 0.35, ring=0.34), -21.0, peak_cap=-3.0))
        if v == 0: write("repulsor/deflect_tail.ogg", level(finish(muffle(x, 1100), 0.35), -23.0, peak_cap=-4.0))


def reaper_sfx():
    """The Reaper Marksman (0.6.5, spec 2026-12-24). Shot: two shots of the Sniper take four semitones down, so a longer
    barrel, with a heavy gunshot's crack on the front (catalogue), a sub punch and the field round it. Far: that, muffled.
    Turn: a flyby squeezed round its passing point and pitched up, a blade's swish on its edge, a cymbal's ping drawn out
    under it: the round bending in the air (the client raises it with every turn). Mark: a shutter's snap and a latch, then
    two tiny bell notes, the second a fourth up: something locked on."""
    take, crack, punch = load("sniper_generated.wav"), load("earshot/shot_heavy_1.wav"), load("earshot/sub_punch.wav")
    for v, t0 in enumerate((4.785, 7.770)):
        shot = peaked(pitch(cut(take, t0, t0 + 1.7, fade_in=0.002, fade_out=0.5), 2 ** (-4 / 12)))
        edge = peaked(highpass(pitch(cut(crack, 0, 0.7, fade_out=0.4), 1.12 - 0.08 * v), 1400))
        low = peaked(pitch(punch, 0.9))
        x = stack(2.1, (shot, 0, 0), (edge, 0.001, -3), (low, 0.004, -7), (peaked(outdoor(shot, 1.6, 0.5, 2600, 5 + v)), 0.03, -15))
        write(f"reaper/fire_{v}.ogg", level(finish(x, 0.5), -16.5, peak_cap=-0.8))
        if v == 0: write("reaper/fire_tail.ogg", level(finish(muffle(x, 800), 0.5), -18.0, peak_cap=-2.0))
    flyby, blade, ping = load("earshot/whoosh_pass_1.wav"), load("earshot/swish_blade_1.wav"), load("earshot/ride_ping_1.wav")
    mid = int(np.argmax(np.abs(muffle(np.abs(flyby), 12)))) / RATE  # where it passes
    for v, up in enumerate((0, 2, -2)):
        step = 2 ** (up / 12)
        air = peaked(highpass(pitch(cut(flyby, max(0, mid - 0.32), mid + 0.42, fade_in=0.08, fade_out=0.3), 1.7 * step), 300))
        edge = peaked(highpass(pitch(blade, 1.15 * step), 900))
        sing = peaked(highpass(pitch(cut(ping, 0, 0.9, fade_in=0.03, fade_out=0.5), 0.75 * step), 700))
        x = stack(0.55, (air, 0, 0), (edge, 0.07, -5), (sing, 0.05, -13))
        write(f"reaper/turn_{v}.ogg", level(finish(x, 0.22), -22.5, peak_cap=-5.0))
    snap, latch, bell = load("earshot/shutter_snap_1.wav"), load("earshot/latch_1.wav"), load("earshot/bell_desk_1.wav")
    note = lambda up: peaked(highpass(pitch(cut(bell, 0, 0.5, fade_out=0.3), 1.5 * 2 ** (up / 12)), 900))
    x = stack(0.34, (peaked(highpass(pitch(snap, 1.1), 500)), 0, 0), (peaked(highpass(pitch(latch, 1.35), 700)), 0.012, -4), (note(0), 0.045, -11), (note(5), 0.115, -9))
    write("reaper/mark.ogg", level(finish(x, 0.16, ring=0.12), -21.0, peak_cap=-4.0))


def firestorm_sfx():
    """Cataclysm Firestorm (0.6.6, Mk3 of the Hellfire Mortar, spec 2026-12-24). Charge (1 s = charge_ticks 20): the smokestacks'
    flaps clank open, then the furnace draws breath: the Flamethrower take's stream swelling, five semitones down, and a
    sheet of flame catching (catalogue). Fire: the Mortar take's thoomp six semitones down with a huge explosion's front (catalogue) and a kick:
    the same gun, four times the bore; far: that, muffled. Burst: another huge explosion, and out of it a sheet of flame
    whooshing up (catalogue) into the Flamethrower's roar: what is born there keeps burning. Roar (a 4 s loop): a large fire
    (catalogue) as it is and again five semitones down, a gale, a rumble, a little of the Flamethrower, all of it swelling three times a loop: something
    huge going round. Throw: a gust and a flag's flap squeezed together: a body snatched off the ground."""
    flame = scaled(load("flamethrower_generated.wav"), 1.2, 3.6, -16.0)
    thoomp = cut(load("mortar_generated.wav"), 0.487, 1.85, fade_in=0.002, fade_out=0.5)
    huge = [highpass(load(f"earshot/explosion_huge_{n}.wav"), 28) for n in (3, 7)]
    huge = [x[max(0, int(np.argmax(np.abs(x))) - int(0.012 * RATE)):] for x in huge]
    whoosh = [load(f"earshot/fire_whoosh_{n}.wav") for n in (1, 4)]
    down = lambda x, st: pitch(x, 2 ** (-st / 12))
    n = RATE
    t = np.arange(n) / RATE
    stream = peaked(down(texture(flame, ((1.3, 3.5),), 1.0, seed=51), 5))[:n]
    stream = np.pad(stream, (0, n - len(stream)))
    breath = down(whoosh[0], 4)  # a sheet of flame catching, up to its peak
    end = int(np.argmax(np.abs(muffle(np.abs(breath), 12))))
    breath = peaked(cut(breath[max(0, end - n):end], 0, fade_in=0.15, fade_out=0.004))
    clank = peaked(down(load("earshot/clank.wav"), 4))
    x = stack(1.0, (stream * (0.12 + 0.88 * t ** 1.8), 0, 0), (breath, 1.0 - len(breath) / RATE, -1), (cut(clank, 0, 0.5, fade_out=0.3), 0.01, -9), (cut(clank, 0, 0.4, fade_out=0.3), 0.09, -13))
    write("firestorm/charge.ogg", level(finish(x, 0.03), -19.0, peak_cap=-3.0))
    for v in range(2):
        body, front = peaked(down(thoomp, 6 + v)), peaked(cut(highpass(huge[v], 45), 0, 1.4, fade_in=0.001, fade_out=0.9))
        dry = stack(2.2, (body, 0, 0), (front, 0, -3), (peaked(load("earshot/sub_kick.wav")), 0, -4), (peaked(load("earshot/boom_deep_2.wav")), 0, -7), (peaked(load("earshot/gust_big_2.wav")[int(0.45 * RATE):]), 0.03, -11))
        shot = stack(3.0, (dry, 0, 0), (outdoor(dry[:int(0.9 * RATE)], 2.0, 0.55, 1800, 71 + v), 0.04, -9))
        write(f"firestorm/fire_{v}.ogg", level(finish(shot, 1.0), -16.0, peak_cap=-1.2))
        if v == 0: write("firestorm/fire_tail.ogg", level(finish(muffle(shot, 700), 1.0), -18.5, peak_cap=-2.0))
    for v in range(2):
        boom = peaked(cut(huge[1 - v], 0, 3.4, fade_in=0.002, fade_out=1.4))
        sheet_ = peaked(down(whoosh[v], 3))
        burn = peaked(down(texture(flame, ((1.3, 3.5),), 3.0, seed=54 + v), 6))[:int(3.4 * RATE)]
        k = np.arange(len(burn)) / RATE
        burn = burn * np.clip(k / 0.9, 0, 1) * np.clip((len(burn) / RATE - k) / 1.6, 0, 1)
        dry = stack(4.0, (boom, 0, 0), (sheet_, 0.05, -3), (burn, 0.35, -9), (peaked(load("earshot/sub_punch.wav")), 0, -5))
        write(f"firestorm/burst_{v}.ogg", level(finish(stack(4.0, (dry, 0, 0), (outdoor(dry[:int(1.0 * RATE)], 2.4, 0.7, 1500, 75 + v), 0.05, -9)), 1.5), -15.5, peak_cap=-1.5))
    seconds, fade = 4.0, 0.5
    m = int((seconds + fade) * RATE)
    fire, gale, rng = load("earshot/fire_large_2.wav"), load("earshot/wind_gale_3.wav"), np.random.default_rng(58)
    jet = down(texture(flame, ((1.3, 3.5),), 4.0, grain=0.6, seed=58), 4)
    rumble, hiss = muffle(highpass(rng.standard_normal(m), 45), 220), muffle(highpass(rng.standard_normal(m), 300), 1800)
    lay = stack(seconds + fade, (peaked(highpass(fire, 45))[:m], 0, 0), (peaked(highpass(down(fire, 5), 45))[:m], 0, -4), (peaked(highpass(gale, 60))[int(6 * RATE):int(6 * RATE) + m], 0, -8),
                (peaked(jet)[:m], 0, -10), (peaked(rumble), 0, -6), (peaked(hiss), 0, -13))
    body = loop(lay, fade)
    k = np.arange(len(body)) / len(body)
    whirl = 0.88 + 0.12 * np.sin(2 * np.pi * 3 * k) * (0.8 + 0.2 * np.sin(2 * np.pi * 2 * k + 1))  # whole turns a loop: no seam
    write("firestorm/roar.ogg", level(body * whirl, -19.0, peak_cap=-3.0))
    gust, flap, long_ = load("earshot/gust_big_2.wav"), load("earshot/cloth_3.wav"), load("earshot/whoosh_long_2.wav")
    mid = int(np.argmax(np.abs(muffle(np.abs(long_), 10)))) / RATE
    for v, up in enumerate((0, 2, -2)):
        step = 2 ** (up / 12)
        air = peaked(highpass(pitch(cut(gust, 0.20, 1.35, fade_in=0.2, fade_out=0.6), 1.25 * step), 80))
        lift = peaked(highpass(pitch(cut(long_, max(0, mid - 0.7), mid + 0.6, fade_in=0.25, fade_out=0.4), 1.6 * step), 200))
        x = stack(0.95, (air, 0, 0), (lift, 0.02, -2), (peaked(muffle(pitch(flap, 0.8 * step), 2500)), 0.12, -14))
        write(f"firestorm/throw_{v}.ogg", level(finish(x, 0.3), -21.0, peak_cap=-4.0))


def railhydra_sfx():
    """Oblivion Rail-Cannon, Fractured and Harbinger (0.6.7, spec 2026-12-24 railgun-hydra). Charge (6 s = charge_ticks 120): the Railgun take's hum
    wound up like an electromagnetic top: played ever faster, beating ever quicker, air drawn in over it and a riser at the end; it
    breaks off on the shot. Fire: the Railgun's discharge six semitones down under a thunder crack and a huge explosion's front
    (catalogue), then plasma hissing out. Impact: the Railgun's slug landing five semitones down, a clank and a boom. Crack: a block of ice
    (catalogue) and struck metal, short: armoured glass giving way. Open: twelve lids, latches and shutters rippling over a servo. Launch: the Missile Launcher take's
    launches, twenty-four of them at different pitches over 1.2 s: a volley, not one shot; far: that, muffled."""
    rng = np.random.default_rng(67)
    down = lambda x, st: pitch(x, 2 ** (-st / 12))
    rail, slug, missile = load("railgun_generated.wav"), load("railgun_impact_generated.wav"), load("missile_launcher_generated.wav")
    ear = lambda n: load(f"earshot/{n}.wav")
    front = lambda x, lead=0.004: x[max(0, int(np.argmax(np.abs(x))) - int(lead * RATE)):]
    seconds = 6.0
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    hum = texture(rail, ((0.9, 3.2),), 13.0, grain=0.7, seed=61)
    speed = 0.5 * 2 ** (1.75 * (t / seconds) ** 1.6)
    pos = np.cumsum(speed)
    spun = np.interp(pos % (len(hum) - 2), np.arange(len(hum)), hum)
    low = np.interp((0.5 * pos) % (len(hum) - 2), np.arange(len(hum)), hum)
    beat = 1 - 0.3 * (0.5 + 0.5 * np.cos(2 * np.pi * np.cumsum(4 * 2 ** (3.2 * (t / seconds) ** 1.3)) / RATE))
    rise = 0.10 + 0.90 * (t / seconds) ** 1.7
    gale = peaked(highpass(ear("wind_gale_3"), 250))[int(4 * RATE):int(4 * RATE) + n]
    riser = peaked(ear("charge_riser"))
    riser = riser[max(0, int(np.argmax(np.abs(muffle(np.abs(riser), 12)))) - int(3.3 * RATE)):][:int(3.3 * RATE)]
    turn = np.cumsum(70 * 2 ** (3.1 * (t / seconds) ** 1.25)) / RATE  # the top itself: a tone of a few harmonics climbing three octaves, a second one a little off
    top = sum(np.sin(2 * np.pi * turn * h * d) / h ** 1.2 for h in (1, 2, 3, 5) for d in (1, 1.006))
    x = stack(seconds, (peaked(top) * beat * rise ** 1.15, 0, -5), (peaked(spun) * beat * rise, 0, 0), (peaked(muffle(low, 500)) * beat * rise, 0, -2), (gale * rise ** 1.4, 0, -9), (riser, seconds - len(riser) / RATE, -7),
              (peaked(down(ear("clank"), 5)), 0.01, -10), (peaked(down(ear("latch_1"), 3)), 0.12, -14))
    write("oblivion/charge.ogg", level(finish(x, 0.05), -18.5, peak_cap=-2.5))
    hiss = highpass(rng.standard_normal(int(2.2 * RATE)), 2600)
    k = np.arange(len(hiss)) / RATE
    hiss = hiss * np.exp(-k / 0.55) * (0.55 + 0.45 * np.abs(muffle(rng.standard_normal(len(hiss)), 22) / 0.03).clip(0, 1))
    for v, (t0, t1) in enumerate(((3.405, 5.25), (8.143, 10.0))):
        shot = peaked(down(cut(rail, t0, t1, fade_in=0.001, fade_out=0.4), 6 + v))
        crack = peaked(cut(front(ear(f"thunder_crack_{v + 1}")), 0, 2.4, fade_in=0.001, fade_out=1.4))
        huge = peaked(cut(front(highpass(ear(f"explosion_huge_{(3, 7)[v]}"), 30)), 0, 1.8, fade_in=0.001, fade_out=1.1))
        dry = stack(2.8, (shot, 0, 0), (crack, 0, -3), (huge, 0.004, -4), (peaked(ear("sub_kick")), 0, -3), (peaked(ear("boom_deep_2")), 0, -5), (peaked(front(ear("shot_heavy_1"))), 0, -7), (peaked(hiss), 0.12, -15))
        full = stack(3.6, (dry, 0, 0), (outdoor(dry[:int(0.9 * RATE)], 2.6, 0.75, 2200, 81 + v), 0.05, -8))
        write(f"oblivion/fire_{v}.ogg", level(finish(full, 1.2, ring=0.95), -16.5, peak_cap=-2.0))
        if v == 0: write("oblivion/fire_tail.ogg", level(finish(muffle(full, 750), 1.2, ring=1.0), -18.0, peak_cap=-2.0))
    for v, t0 in enumerate((0.515, 5.303)):
        hit = peaked(down(cut(slug, t0, t0 + 1.6, fade_in=0.001, fade_out=0.5), 5 - v))
        x = stack(2.0, (hit, 0, 0), (peaked(down(ear("clank"), 7 - 2 * v)), 0, -8), (peaked(cut(front(highpass(ear("explosion_huge_7"), 35)), 0, 1.4, fade_in=0.001, fade_out=0.9)), 0, -5), (peaked(ear("sub_punch")), 0, -4))
        write(f"oblivion/impact_{v}.ogg", level(finish(x, 0.8, ring=0.42), -17.0, peak_cap=-1.5))
    for v in range(3):
        ice = peaked(cut(front(highpass(ear(f"ice_crack_{v + 1}"), 220), 0.002), 0, 0.62, fade_in=0.001, fade_out=0.35))
        metal = peaked(cut(highpass(pitch(ear("hit_metal_1"), 1.35 + 0.1 * v), 900), 0, 0.35, fade_in=0.001, fade_out=0.25))
        glass = peaked(cut(highpass(pitch(ear(f"shield_block_{v + 1}"), 1.9), 1500), 0, 0.3, fade_in=0.001, fade_out=0.2))
        x = stack(0.68, (ice, 0, 0), (metal, 0, -2), (glass, 0.002, -3), (peaked(pitch(ice, 1.5))[:int(0.3 * RATE)], 0.03, -5))
        write(f"fracture/crack_{v}.ogg", level(finish(x, 0.25, ring=0.2), -19.0, peak_cap=-2.5))
    snap, latch, servo = ear("shutter_snap_1"), ear("latch_1"), ear("charge_air")
    lids = [(peaked(cut(servo, 0, 0.6, fade_in=0.05, fade_out=0.25)), 0, -9)]
    for i in range(12):
        lids += [(peaked(down(snap, 5 + rng.uniform(-1.5, 1.5))), 0.03 + 0.043 * i + rng.uniform(0, 0.012), -2 - 0.25 * i), (peaked(down(latch, 6 + rng.uniform(-2, 2))), 0.035 + 0.043 * i, -7)]
    write("harbinger/open.ogg", level(finish(stack(0.95, *lids), 0.2), -20.0, peak_cap=-3.0))
    launches = [peaked(cut(missile, t0, t0 + 0.75, fade_in=0.002, fade_out=0.4)) for t0 in (0.49, 3.79)]
    for v in range(2):
        lay = [(peaked(ear("sub_kick")), 0, -5), (peaked(down(launches[v], 4)), 0, -1)]
        for i in range(24):
            lay.append((pitch(launches[i % 2], 2 ** (rng.uniform(-1, 7) / 12)), 0.02 + 0.049 * i + rng.uniform(0, 0.02), -4 - 3 * rng.random()))
        dry = stack(2.6, *lay)
        full = stack(3.2, (dry, 0, 0), (outdoor(dry[:int(1.4 * RATE)], 1.8, 0.5, 2000, 91 + v), 0.05, -12))
        write(f"harbinger/launch_{v}.ogg", level(finish(full, 1.0), -17.0, peak_cap=-1.5))
        if v == 0: write("harbinger/launch_tail.ogg", level(finish(muffle(full, 800), 1.0), -19.5, peak_cap=-2.5))



def pod_sfx():
    """A Brood capsule hatching (user 12-25: it shatters now): the user's own take (a hiss as it opens) under a shell giving way, cracking ice
    from the catalogue (learned from public-domain recordings) lowered to something thick, in three quick breaks, the last the hardest, with
    a pop of pressure and a soft thump. No metal in it: nothing here may ring."""
    ear, hiss = lambda n: load(f"earshot/{n}.wav"), peaked(cut(load("brood_capsule_open.wav"), 0.035, 1.0, fade_out=0.3))
    for v, (a, b, c) in enumerate(((1, 3, 2), (2, 1, 3))):
        crack = lambda n, st: peaked(muffle(pitch(cut(peaked(ear(f"ice_crack_{n}")), 0, 0.5, fade_in=0.001, fade_out=0.25), 2 ** (-st / 12)), 5200))
        x = stack(1.0, (crack(a, 5), 0, -7), (crack(b, 7), 0.07, -5), (crack(c, 9), 0.15, 0), (peaked(ear(f"pop_{v + 1}")), 0.15, -9),
                  (peaked(ear("sub_punch")), 0.14, -10), (muffle(hiss, 6500), 0.1, -11))
        write(f"brood/capsule_open_{v}.ogg", level(finish(x, 0.3, ring=0.4), -23.0, peak_cap=-2.0))


def ion_sfx():
    """Phased Ion Resonator and the Ion Projector Mk2's jump (0.6.8, spec 2026-12-25). Only the charge has metal in it: singing bowls
    (catalogue) played backwards into the shot (1 s = charge_ticks 20), gliding up a fifth, their beating closing up from 6 to 26 a
    second. Nothing that lands with a hit may ring (user 12-25: "kaya dering ding ding"). Fire: the Ion take's discharge and the Tesla's
    bolt lowered, in the Repulsor Dome's gust, a laser beam and a kick. Web: the Ion take's sizzle held (texture), trembling, over an
    engine room's hum. Burst and jump: the Tesla's bolt and crackle in the Dome's gust, softened."""
    down = lambda x, st: pitch(x, 2 ** (-st / 12))
    ion, ear = load("ion_generated.wav"), lambda n: load(f"earshot/{n}.wav")
    bowls = [peaked(ear("singing_bowl_1")), peaked(ear("singing_bowl_2"))]
    zaps = [cut(ion, t0, t0 + 0.42, fade_in=0.002, fade_out=0.2) for t0 in (0.62, 2.23, 4.08, 5.83, 7.72)]
    def struck(st, detune, seconds, soft=0.001):  # two bowls beating against each other
        a, b = pitch(bowls[0], 2 ** (st / 12)), pitch(bowls[1], 2 ** ((st + detune) / 12))
        n = min(len(a), len(b), int(seconds * RATE))
        return peaked(cut(a[:n] + 0.8 * b[:n], 0, fade_in=soft, fade_out=min(0.5, seconds / 3)))

    seconds = 1.0
    n = int(seconds * RATE)
    t = np.arange(n) / n
    tone = struck(0, 0.12, 2.6)
    run = np.cumsum(2 ** (7 * t ** 1.4 / 12))  # gliding up a fifth
    glide = np.interp(run[-1] - run, np.arange(len(tone)), tone)  # backwards: it swells into the shot
    beat = 1 - 0.45 * (0.5 + 0.5 * np.cos(2 * np.pi * np.cumsum(6 + 20 * t ** 1.5) / RATE))
    buzz = texture(ion, ((0.62, 0.9), (2.23, 2.52), (4.08, 4.36), (7.72, 8.02)), seconds + 0.3, grain=0.12, seed=68)[:n]
    riser = peaked(ear("charge_riser"))
    riser = riser[max(0, int(np.argmax(np.abs(muffle(np.abs(riser), 12)))) - n):][:n]
    x = stack(seconds, (peaked(glide) * beat * (0.1 + 0.9 * t ** 1.6), 0, 0), (peaked(muffle(buzz, 5000)) * beat * t ** 1.8, 0, -6), (riser * t, 0, -9))
    write("ion_resonator/charge.ogg", level(finish(x, 0.03), -20.0, peak_cap=-3.0))
    # Shot and web (user 12-25: "masih ada ding saat peluru mengenai musuh"): both land with the hit, so neither has a bowl in it.
    tesla = scaled(load("tesla_coil_generated.wav"), 3.31, 3.61, -14.0)
    dome = load("repulsor_dome_generated.wav")
    crackle = peaked(highpass(muffle(cut(tesla, 2.783, 3.083, fade_in=0.01, fade_out=0.15), 6000), 900))
    for v in range(2):
        shot = peaked(muffle(down(zaps[v], 5 - v), 4000))
        bolt = peaked(muffle(down(cut(tesla, (3.302, 8.185)[v], (3.302, 8.185)[v] + 0.7, fade_in=0.002, fade_out=0.5), 3 - v), 7000))
        gust = peaked(muffle(cut(dome, (5.37, 0.85)[v], (5.37, 0.85)[v] + 1.6, fade_in=0.004, fade_out=0.8), 1500))
        gust = peaked(gust * np.exp(-np.arange(len(gust)) / RATE / 0.4))
        ray = peaked(cut(down(ear("laser_beam_1"), 4 - 2 * v), 0.05, 0.6, fade_in=0.004, fade_out=0.4))
        dry = stack(2.2, (ray, 0, -9), (shot, 0, -4), (bolt, 0, 1), (gust, 0, -4), (peaked(ear("sub_kick")), 0, -11), (crackle, 0.2, -5), (crackle, 0.45, -10))
        full = stack(2.4, (dry, 0, 0), (outdoor(dry[:int(0.7 * RATE)], 1.6, 0.45, 2600, 101 + v), 0.04, -12))
        write(f"ion_resonator/fire_{v}.ogg", level(finish(full, 0.9, ring=0.6), -21.5, peak_cap=-1.5))
        if v == 1: write("ion_resonator/fire_tail.ogg", level(finish(muffle(full, 900), 0.9, ring=0.9), -22.0, peak_cap=-2.5))
    hum = peaked(highpass(down(ear("ship_hum_1"), -5), 60))[int(1.0 * RATE):int(3.0 * RATE)]
    k = np.arange(len(hum)) / RATE
    for v in range(2):
        taut = peaked(muffle(texture(ion, ((0.62, 0.9), (2.23, 2.52), (4.08, 4.36), (7.72, 8.02)), 2.0, grain=0.26, seed=70 + v), 4200))
        taut = taut * np.minimum(1, k / 0.08) * np.exp(-k / 0.55) * (0.88 + 0.12 * np.sin(2 * np.pi * np.cumsum(50 - 10 * k) / RATE))  # threads pulled tight, a fine tremble
        body = stack(2.0, (taut, 0, 0), (hum * np.exp(-k / 0.7), 0, -8), (crackle, 0.12, -9), (crackle, 0.45, -13), (crackle, 0.9, -18))
        write(f"ion_resonator/web_{v}.ogg", level(finish(body, 0.8), -25.0, peak_cap=-6.0))
    # Burst (user 12-25: the ringing first one went "ding ding", he wants a lightning zap in the Repulsor Dome's blast, softer): no
    # bowls. Four variants within two semitones of each other, never a scale: eight in a row must not play a tune.
    for v, (gust, bolt, st) in enumerate(((0.85, 3.302, 3), (5.37, 8.185, 2), (0.85, 8.185, 1.5), (5.37, 3.302, 3.5))):
        whump = peaked(muffle(pitch(cut(dome, gust, gust + 1.2, fade_in=0.004, fade_out=0.5), 2 ** (st / 12)), 2200))
        whump = peaked(whump * np.exp(-np.arange(len(whump)) / RATE / 0.26))
        snap = peaked(muffle(pitch(cut(tesla, bolt, bolt + 0.45, fade_in=0.002, fade_out=0.3), 2 ** (st / 12)), 7000))
        clap = peaked(muffle(cut(ear(f"thunder_crack_{v % 2 + 1}"), 0, 0.7, fade_in=0.003, fade_out=0.4), 1500))
        x = stack(1.0, (whump, 0, 0), (snap, 0, 1), (clap, 0, -14), (crackle, 0.1, -3), (crackle, 0.32, -8), (peaked(ear("sub_punch")), 0, -14))
        write(f"ion_resonator/burst_{v}.ogg", level(finish(x, 0.4, ring=0.27), -22.0, peak_cap=-4.0))
    # Jump: the same family, small: the zap drawn across backwards, a soft snap and puff of the Dome where it lands.
    for v, (gust, bolt) in enumerate(((0.85, 8.185), (5.37, 3.302))):
        drawn = peaked(highpass(muffle(zaps[v * 2 + 1], 4500), 300))[:int(0.22 * RATE)][::-1] * np.linspace(0, 1, int(0.22 * RATE)) ** 2
        snap = peaked(muffle(cut(tesla, bolt, bolt + 0.2, fade_in=0.002, fade_out=0.14), 5000))
        puff = peaked(muffle(pitch(cut(dome, gust, gust + 0.6, fade_in=0.004, fade_out=0.3), 2 ** (6 / 12)), 2600))
        land = len(drawn) / RATE - 0.01
        x = stack(0.65, (drawn, 0, -9), (snap, land, -2), (puff * np.exp(-np.arange(len(puff)) / RATE / 0.12), land, 0))
        write(f"ion/jump_{v}.ogg", level(finish(x, 0.25), -23.0, peak_cap=-4.0))


def outdoor(x, seconds, decay, hz, seed):
    """x's reflections off open ground and far slopes: x through seconds of noise dying away with time constant decay,
    rolled off above hz, with x's own energy (the caller sets how far under x it sits): a tail for a take that is dry."""
    t = np.arange(int(seconds * RATE)) / RATE
    ir = muffle(np.random.default_rng(seed).standard_normal(len(t)) * np.exp(-t / decay), hz)
    n = len(x) + len(ir)
    y = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ir, n), n)
    return y * np.sqrt(np.sum(x ** 2) / max(np.sum(y ** 2), 1e-12))


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "thunderhead":
    thunderhead_sfx()
    sys.exit()


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "hyperion":
    hyperion_sfx()
    sys.exit()


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "deflector":
    deflector_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "railhydra":
    railhydra_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "ion":
    ion_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "firestorm":
    firestorm_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "pod":
    pod_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "reaper":
    reaper_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "supernova":
    supernova_sfx()
    sys.exit()

if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "cluster":
    cluster_sfx()
    sys.exit()


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--only" and sys.argv[2] == "hybrid":
    hybrid_060()
    sys.exit()


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "--sheet":
    sheet(sys.argv[2], [float(m) for m in sys.argv[3:]])
    sys.exit()

if __name__ == "__main__":
    # Loudness targets: the placeholder's RMS (committed placeholders, measured 2026-10-10) + 2 dB.
    # Turret base
    write("turret/deploy.ogg", level(cut(load("turret_deploy.wav"), 0, 0.45, fade_out=0.08), -16.1))
    write("turret/idle_hum.ogg", level(loop(load("turret_idle_hum.wav"), 0.25), -14.9, peak_cap=-3.0))  # a loop: as loud as before
    write("turret/servo_loop.ogg", level(loop(load("turret_servo.wav"), 0.2), -16.0, peak_cap=-3.0))  # registered, not played yet
    write("turret/repair.ogg", level(cut(load("turret_repair.wav"), 0, fade_out=0.08), -18.3))
    # The explosion itself, from its first frame (the take's lead-in would lag the destruction effect).
    write("turret/destroyed.ogg", level(cut(load("turret_destroyed_small_turret.wav"), 1.54, fade_out=0.15), -17.5))
    write("turret/destroyed_large.ogg", level(cut(load("turret_destroyed_large_turret.wav"), 0.645, fade_out=0.15), -16.0))

    # Gun Turret (its distant tail also serves the Machine Gun)
    variants("gun/fire_{}.ogg", cut(load("gun_fire.wav"), 0, fade_out=0.06), -17.9, (1, 0.97, 1.03))
    variants("gun/fire_tail_{}.ogg", cut(load("rifle_gun_tail.wav"), 0, fade_out=0.1), -18.5, (1, 0.95))
    write("gun/lock.ogg", level(cut(load("gun_lock.wav"), 0, fade_out=0.05), -15.5))

    # Machine Gun (user 10-11): the barrels' whir from one take (spin-up 0-1.3 s, steady 1.3-7.2 s, spin-down 7.2-8.6 s),
    # its steady part ~10 dB under the barrage. The barrage from a separate take of one burst: a solid roar 0.715-0.865 s,
    # then its decay to ~1.05 s. Each turret shot (50-100 ms apart at full spin) plays the roar from a point inside it
    # through its decay: the next shot's roar arrives before the last one's ends, so they chain into one barrage, and the
    # last shot's decay is the burst's own. The far version: two or three of the "trail" take's distant shots per turret shot.
    spin = scaled(load("minigun spin up - spinning - spin down.mp3"), 2.0, 4.2, -24.0)
    write("machine_gun/spin_up.ogg", cut(spin, 0.0, 1.3, fade_out=0.15))
    write("machine_gun/spin_loop.ogg", loop(spin[int(2.0 * RATE):int(4.2 * RATE)], 0.2))
    write("machine_gun/spin_down.ogg", cut(spin, 7.15, 8.6, fade_in=0.03, fade_out=0.3))
    fire = scaled(load("machine_gun_fire.wav"), 0.715, 0.865, -15.0)
    for i, t0 in enumerate((0.715, 0.735, 0.755)):
        write(f"machine_gun/fire_{i}.ogg", cut(fire, t0, 1.05, fade_in=0.002, fade_out=0.06))
    trail = load("machine_gun_fire_trail.wav")
    for i, (t0, t1) in enumerate(((0.365, 0.442), (0.442, 0.528))):
        write(f"machine_gun/fire_tail_{i}.ogg", level(cut(trail, t0, t1, fade_in=0.002, fade_out=0.015), -20.0))

    # Shotgun: the bang from its first frame; the pump's two strokes closer together, without the take's opening rattle;
    # each shell variant one bounce (the take bounced four times).
    variants("shotgun/fire_{}.ogg", cut(load("shotgun_fire.wav"), 0.315, fade_out=0.1), -18.2, (1, 0.97, 1.03))
    variants("shotgun/fire_tail_{}.ogg", cut(load("shotgun_fire_tail.wav"), 0.325, fade_out=0.1), -18.5, (1, 0.95))
    pump = load("shotgun_pump (edit to make the pumping sound closer and remove artifact in the beginning).wav")
    write("shotgun/pump.ogg", level(join(cut(pump, 0.29, 0.53), cut(pump, 0.835, 1.05, fade_out=0.04), gap=0.08), -23.1))
    shell = load("shotgun _shell (edit if the bounce only one).wav")
    write("shotgun/shell_0.ogg", level(cut(shell, 0.335, 0.56, fade_out=0.05), -25.2))
    write("shotgun/shell_1.ogg", level(cut(shell, 0.67, 0.80, fade_out=0.04), -25.2))

    # Sniper (user 10-16: redone from Omni's soundtrack for VideoShowcase video_sniper, three charge-and-fire cycles).
    # Shots at 1.80 / 4.79 / 7.775 s: a crack and boom whose ring-out dies by ~2.1 s; shots 2 and 3 start from silence,
    # one variant each. One gain for the take: shot 2's first 0.3 s as loud as the old take's (and the Laser's, the
    # Gun's). Far: shot 2 muffled. Omni scored no charge in that take (the laser sight is faint from behind the turret),
    # so the charge comes from a second take filmed from the side (sniper_charge_generated.wav): each charge is a hiss as
    # the sight appears and a buzz that grows brighter into the shot (3 kHz +16 dB); only the 3rd does that, the others
    # stay flat or fade. Its last 1.5 s before the shot (7.778 s), the game's charge_ticks 30. Same gain rule (that
    # take's shot 2, 4.815 s), +6 dB: Omni put it ~11 dB under the shot, and the game plays it at 0.8 (ClientTurret),
    # so in game it sits where the Laser's charge does.
    sniper = scaled(load("sniper_generated.wav"), 4.775, 5.075, -14.5)
    for i, t0 in enumerate((4.787, 7.772)):
        write(f"sniper/fire_{i}.ogg", cut(sniper, t0, t0 + 2.1, fade_in=0.002, fade_out=0.4))
    write("sniper/fire_tail.ogg", level(muffle(cut(sniper, 4.787, 6.887, fade_out=0.4), 900), -23.7))
    sniper_charge = scaled(load("sniper_charge_generated.wav"), 4.815, 5.115, -14.5)
    write("sniper/charge.ogg", cut(sniper_charge, 7.778 - 1.5, 7.778, fade_in=0.05, fade_out=0.003) * 10 ** (6 / 20))

    # Rocket Launcher (user 10-14): Gemini Omni's soundtrack for a silent clip of the turret firing (VideoShowcase,
    # build/omni): five shots, each a launch then the explosion 0.4 s later, whose rumble runs into the next launch. Only
    # the first launch starts from silence (the others carry the last rumble, 4-7 dB under them), so its second variant
    # is the same take a little lower. Explosions: shots 1 and 4 (the sharpest onsets), each up to the next launch.
    rocket = load("rocket_launcher_generated.wav")
    variants("rocket/launch_{}.ogg", cut(rocket, 0.555, 0.95, fade_in=0.002, fade_out=0.08), -17.0, (1, 0.94))
    for i, (t0, t1) in enumerate(((0.95, 2.37), (6.305, 7.69))):
        write(f"rocket/explode_{i}.ogg", level(cut(rocket, t0, t1, fade_in=0.002, fade_out=0.4), -16.0))

    # Missile Launcher (user 10-14): Omni's soundtrack for single-mode shots, one at a time (VideoShowcase video_missile):
    # three launches from silence (0.49 / 3.79 / 6.96 s), a steady motor roar for ~1 s that thins as the missile gets far,
    # explosions at 1.89 / 5.17 / 8.55 s that die out before the next launch. Launches fade into the flight loop, which
    # plays from the same moment. The flight loop is rocket.fly (rockets and missiles share it): 8 s rebuilt from
    # random quarter-second pieces of the steady flight of all three shots (a 1.3 s loop of two of them repeated
    # audibly on a long flight, user 10-14), looped; no flight lasts 8 s. The far launch (also shared): shot 1's
    # launch and flight, muffled.
    missile = load("missile_launcher_generated.wav")
    for i, t0 in enumerate((0.49, 3.79)):
        write(f"missile/launch_{i}.ogg", level(cut(missile, t0, t0 + 0.46, fade_in=0.002, fade_out=0.25), -18.5))
    for i, (t0, t1) in enumerate(((1.89, 3.75), (5.17, 6.95))):
        write(f"missile/explode_{i}.ogg", level(cut(missile, t0, t1, fade_in=0.002, fade_out=0.2), -17.0))
    flight = texture(missile, ((0.70, 1.35), (3.95, 4.70), (7.12, 7.95)), 8.25)
    write("rocket/fly.ogg", level(loop(flight, 0.25), -16.1, peak_cap=-3.0))
    write("rocket/launch_tail.ogg", level(muffle(cut(missile, 0.49, 1.85, fade_out=0.6), 900), -20.5))

    # Reloads (user 10-14, a plain SFX generator): both takes came out looped, the sound wrapping round the file's end.
    # Rocket: its start sits at 1.09 s, the rest at 0-0.40 s. Missile: the slide and clunk 0.50-0.72 s, without the
    # steady hiss that follows (user: "delete the artifact after the main sound effect").
    rr = load("rocket_reload.wav")
    write("rocket/reload.ogg", level(cut(np.concatenate([rr[int(1.09 * RATE):], rr[:int(0.40 * RATE)]]), 0, fade_in=0.005, fade_out=0.1), -24.0))
    mr = load("missile_reload (delete the artifact after the main sound effect).wav")
    write("missile/reload.ogg", level(cut(mr, 0.50, 0.76, fade_in=0.005, fade_out=0.06), -24.0))

    # Laser Rifle (user 10-15): Omni's soundtrack for VideoShowcase video_laser, two charge-and-fire cycles. The charge
    # is a rising electric hum; the first came in late (1.06 s), the second runs 5.355-7.945 s, 0.09 s longer than the
    # game's 2.5 s (charge_ticks 50): its last 2.5 s, so it ends on the shot. Shots at 3.033 / 7.945 s: a heavy pulsing
    # discharge whose ring-out dies by ~4.9 / ~10 s, one variant each. One gain for the take; the charge 4 dB up (Omni
    # put it 12 dB under the shot, and in game it plays on its own as the warning). Far: shot 1 muffled.
    laser = scaled(load("laser_rifle_generated.wav"), 3.05, 3.95, -14.5)
    write("laser/charge.ogg", cut(laser, 7.94 - 2.5, 7.94, fade_in=0.05, fade_out=0.02) * 10 ** (4 / 20))
    for i, (t0, t1) in enumerate(((3.025, 4.95), (7.937, 10.0))):
        write(f"laser/fire_{i}.ogg", cut(laser, t0, t1, fade_in=0.002, fade_out=0.4))
    write("laser/fire_tail.ogg", level(muffle(cut(laser, 3.025, 4.95, fade_out=0.4), 900), -20.5))

    # Flamethrower (user 10-15): Omni's soundtrack for VideoShowcase video_flame, two bursts (0.30-3.7 s, 6.10-8.75 s),
    # each a fast swell into a steady roar, a 0.3 s collapse when it shuts off, then the burning crackle. Burst 1 runs
    # 4 dB darker until 1.1 s, so the loop only takes the steady roar after that. Ignite: each burst's swell and first
    # roar, as loud as the roar (Omni gave no distinct "whoomph"; over the loop's start it makes a short flare, and it
    # also plays alone for the Mortar's fire patch). Loop: 6 s of random quarter-second pieces of both steady
    # roars (a short loop of turbulent noise repeats audibly, see rocket.fly). One gain for the take. Burning: a stretch
    # of the crackle after burst 1. Ignite and burning levelled on their own (in game they play over the loop or alone).
    flame = scaled(load("flamethrower_generated.wav"), 1.2, 3.6, -16.0)
    for i, t0 in enumerate((0.29, 6.09)):
        write(f"flamethrower/ignite_{i}.ogg", level(cut(flame, t0, t0 + 0.6, fade_in=0.002, fade_out=0.3), -18.0))
    roar = texture(flame, ((1.2, 3.6), (6.4, 8.65)), 6.25)
    write("flamethrower/loop.ogg", level(loop(roar, 0.25), -16.0, peak_cap=-3.0))
    write("flamethrower/burning.ogg", level(cut(flame, 4.2, 5.1, fade_in=0.05, fade_out=0.25), -29.5))

    # Tesla Coil (user 10-15): Omni's soundtrack for VideoShowcase video_tesla, four discharges on their own. Each charge
    # is a crackling 120 Hz buzz that starts late and short (0.495 / 2.785 / 5.075 / 7.58 s), each discharge a crack and
    # sizzle that dies within ~1.4 s (0.91 / 3.305 / 5.645 / 8.19 s). Charge: the 4th, the only one as long as the
    # game's (12 ticks), 3 dB up (Omni put it 9 dB under the strike). Zap: strikes 2 and 4 (the sharpest), to the end of
    # their sizzle. Crackle (idle sparks, Railgun charge, Workstation; it plays alone): the first 0.3 s of charges 2 and
    # 3, a spark and buzz from silence. Far: strike 2 muffled.
    tesla = scaled(load("tesla_coil_generated.wav"), 3.31, 3.61, -14.0)
    write("tesla/charge.ogg", cut(tesla, 7.58, 8.18, fade_in=0.01, fade_out=0.01) * 10 ** (3 / 20))
    for i, t0 in enumerate((3.302, 8.185)):
        write(f"tesla/zap_{i}.ogg", cut(tesla, t0, t0 + 1.3, fade_in=0.002, fade_out=0.4))
    for i, t0 in enumerate((2.783, 5.073)):
        write(f"tesla/crackle_{i}.ogg", level(cut(tesla, t0, t0 + 0.3, fade_in=0.002, fade_out=0.1), -24.0))
    write("tesla/zap_tail.ogg", level(muffle(cut(tesla, 3.302, 4.6, fade_out=0.4), 900), -24.0))

    # Railgun (user 10-16): two Omni takes, since a slug lands the tick it is fired. railgun_generated.wav
    # (VideoShowcase video_railgun): charges from 0.315 / 5.322 s, a crackling attack then a steady hum that brightens
    # ~10 dB into the shot; shots at 3.408 / 8.146 s, a crack and an electric sizzle that dies by ~1.85 s. Charge: the
    # first 3 s of charge 1 (charge_ticks 60; charge 2 came in short); Omni put it ~7 dB under the shot, left there.
    # The arcs' crackle is not in it (Omni scored none): in game RailgunEffects plays tesla.crackle over the charge once
    # the arcs appear. One gain: shot 1's first 0.3 s 1.5 dB over the Sniper and Laser (the heaviest gun). Far: shot 1
    # muffled. railgun_impact_generated.wav (video_railgun_impact, slugs landing on the floor): impacts at 0.515 /
    # 2.885 / 5.305 / 7.598 s, a crack and boom that dies by ~1.8 s; 3 and 4 start from silence. Its own gain: as loud
    # as a missile blast.
    rail = scaled(load("railgun_generated.wav"), 3.405, 3.705, -13.0)
    write("railgun/charge.ogg", cut(rail, 0.312, 3.312, fade_in=0.002, fade_out=0.003))
    for i, (t0, t1) in enumerate(((3.405, 5.25), (8.143, 10.0))):
        write(f"railgun/fire_{i}.ogg", cut(rail, t0, t1, fade_in=0.002, fade_out=0.4))
    write("railgun/fire_tail.ogg", level(muffle(cut(rail, 3.405, 5.25, fade_out=0.4), 900), -19.5))
    hit = scaled(load("railgun_impact_generated.wav"), 5.303, 5.603, -14.0)
    for i, t0 in enumerate((5.303, 7.597)):
        write(f"railgun/impact_{i}.ogg", cut(hit, t0, t0 + 1.8, fade_in=0.002, fade_out=0.4))

    # Plasma Cannon (user 10-16): Omni's soundtrack for VideoShowcase video_plasma_cannon (balls ~1 s to magma cubes 20
    # blocks out; husks there made Omni drop the audio). One charge only (0.33 s, rising energy noise, 1 s to the shot,
    # the game's charge_ticks 20); shots at 1.33 / 4.63 / 8.05 s, a thoom and sizzle gone in ~1 s; blasts at 2.37 /
    # 5.63 / 9.01 s, a boom, crackle and rush (the first dies out by ~4.55 s, the second meets a stray burst at 7.20 s).
    # Shots 1 and 2, blasts 1 and 2; shot 3 runs into blast 3. One gain: shot 1's first 0.3 s between the Railgun and
    # the Sniper. Charge and blasts as Omni balanced them.
    plasma_cannon = scaled(load("plasma_cannon_generated.wav"), 1.33, 1.63, -14.0)
    write("plasma/cannon_charge.ogg", cut(plasma_cannon, 0.325, 1.33, fade_in=0.002, fade_out=0.003))
    for i, (t0, t1) in enumerate(((1.33, 2.33), (4.62, 5.60))):
        write(f"plasma/cannon_fire_{i}.ogg", cut(plasma_cannon, t0, t1, fade_in=0.002, fade_out=0.3))
    for i, (t0, t1) in enumerate(((2.36, 4.56), (5.62, 7.18))):
        write(f"plasma/cannon_hit_{i}.ogg", cut(plasma_cannon, t0, t1, fade_in=0.002, fade_out=0.4))

    # Repulsor (user 10-16): Omni's soundtrack for VideoShowcase video_repulsor, three waves from silence (0.90 / 3.66 /
    # 6.11 s), each a whoosh that swells for ~0.5 s and dies out in ~1.5 s. Omni scored no charge, so the charge is a
    # wave's tail played backwards (1.81-2.41 s reversed): a suck-in that rises into the push. Push: waves 1 and 3.
    # One gain: wave 1's loudest 0.3 s at the guns' level. Far: wave 1 muffled.
    repulsor = scaled(load("repulsor_generated.wav"), 1.35, 1.65, -14.5)
    # 0.6 s: the last 0.1 s (fading) runs under the push, which itself swells from silence: no hole at the seam.
    write("repulsor/charge.ogg", cut(repulsor, 1.81, 2.41, fade_in=0.1, fade_out=0.003)[::-1].copy())
    for i, (t0, t1) in enumerate(((0.895, 2.85), (6.105, 7.70))):
        write(f"repulsor/push_{i}.ogg", cut(repulsor, t0, t1, fade_in=0.002, fade_out=0.3))
    write("repulsor/push_tail.ogg", level(muffle(cut(repulsor, 0.895, 2.85, fade_out=0.3), 900), -20.5))

    # Repulsor Dome (user 10-16): Omni's soundtrack for VideoShowcase video_repulsor_dome, second take (the first, kept as
    # repulsor_dome_take1_generated.wav, came out a crack and boom, "like a sniper shot"; the new prompt asked for wind
    # and a pressure wave). Two gusts from silence (0.79 / 5.32 s), a roar of wind held ~1 s that dies out by ~3 s; one
    # variant each. No charge again: the same trick as the Repulsor, gust 1's tail reversed. One gain: gust 1's loudest
    # 0.3 s a little under the push (it is held far longer). Far: gust 1 muffled.
    dome = scaled(load("repulsor_dome_generated.wav"), 1.25, 1.55, -15.0)
    write("repulsor/dome_charge.ogg", cut(dome, 1.75, 2.35, fade_in=0.1, fade_out=0.003)[::-1].copy())
    # From ~70 ms into each gust: its first rise from silence left a hole under the charge's fading end.
    for i, (t0, t1) in enumerate(((0.85, 3.80), (5.37, 8.40))):
        write(f"repulsor/dome_burst_{i}.ogg", cut(dome, t0, t1, fade_in=0.002, fade_out=0.5))
    write("repulsor/dome_burst_tail.ogg", level(muffle(cut(dome, 0.85, 3.80, fade_out=0.5), 900), -20.5))

    # Ion Rifle (user 10-16): Omni's soundtrack for VideoShowcase video_ion, five shots from silence (0.600 / 2.230 /
    # 4.070 / 5.820 / 7.675 s), each an electric zap-crack and sizzle gone in ~0.9 s. Shots 2 and 5, the least alike
    # (spectra). One gain: shot 2's first 0.3 s a little under the Gun and Laser (it fires every 0.8 s). ion.fire is also
    # the far sound, so no tail.
    ion = scaled(load("ion_generated.wav"), 2.23, 2.53, -15.5)
    for i, (t0, t1) in enumerate(((2.227, 3.15), (7.672, 8.75))):
        write(f"ion/fire_{i}.ogg", cut(ion, t0, t1, fade_in=0.002, fade_out=0.25))

    # Mortar (user 10-16): Omni's soundtrack for VideoShowcase video_mortar: launches at 0.49 / 4.85 s (a hollow thoomp
    # gone in ~1.3 s), blasts at 3.595 / 7.835 s with a quiet fire crackle after (the user asked for it; in game the patch
    # already crackles with flamethrower.burning), and no whistle at all. Launch 2 sits on blast 1's crackle, so both
    # variants come from launch 1 (the second a little lower, as the Rocket's). Far: launch 1 muffled.
    mortar = load("mortar_generated.wav")
    variants("mortar/fire_{}.ogg", cut(mortar, 0.487, 1.85, fade_in=0.002, fade_out=0.4), -20.0, (1, 0.94))  # first 0.3 s ~ -14
    write("mortar/fire_tail.ogg", level(muffle(cut(mortar, 0.487, 1.85, fade_out=0.4), 900), -20.5))

    # Plasma Repeater: from 1.8 s the take is a stream of shots every 250 ms, the Repeater's own rate (fire_interval 5);
    # three of them from 3-4 s (user), each up to the next shot's onset (spectral flux onsets 3.085 / 3.325 / 3.575 / 3.825).
    plasma = load("plasma_gun.mp3")
    for i, (t0, t1) in enumerate(((3.082, 3.322), (3.322, 3.572), (3.572, 3.822))):
        write(f"plasma/repeater_fire_{i}.ogg", level(cut(plasma, t0, t1, fade_out=0.06), -14.5))

    # Early game (user 10-27): Omni's soundtracks for VideoShowcase video_snowball / video_potato / video_arrow, all
    # from silence. Quieter than the guns: rustic wood, springs, air. Cobblestone: an SFX generator take (Omni's, from
    # video_cobblestone, sounded like a gate being rammed): a clack at 0.03 s, a louder burst at 0.29 s, gone by ~0.8 s;
    # 0.79 s and the same a little higher (0.74 s), both inside the 0.75 s between shots. Snowball: a ratchet click then the 'fwump' ~50 ms later, gone in ~0.15 s; three
    # lone shots (4.68 / 7.405 / 9.155 s), 0.2 s each like the game's fire_interval 4. Potato: five near-identical pops
    # with a ringing pipe (0.41 / 2.315 / 4.305 / 6.355 / 8.265 s); 2 and 4. Arrow: four volleys, a twang and a knock
    # ~0.2 s apart; only 3 (5.81 s) and 4 (8.585 s): the user heard 1 and 2 as too close to vanilla. One gain per take;
    # the Cobblestone's, Snowball's and Arrow's first few ms would clip at it, so limit() bends just those peaks.
    cobble = cut(load("cobblestone_fire.wav"), 0.01, 0.8, fade_in=0.002, fade_out=0.25)
    for i, f in enumerate((1, 1.06)):
        write(f"cobblestone/fire_{i}.ogg", limit(level(pitch(cobble, f), -19.0, peak_cap=3.0)))
    snow = scaled(load("snowball_generated.wav"), 4.68, 4.88, -18.0)
    for i, t0 in enumerate((4.68, 7.405, 9.155)):
        write(f"snowball/fire_{i}.ogg", limit(cut(snow, t0, t0 + 0.2, fade_in=0.002, fade_out=0.05)))
    potato = scaled(load("potato_generated.wav"), 2.315, 2.615, -15.5)
    for i, t0 in enumerate((2.313, 6.353)):
        write(f"potato/fire_{i}.ogg", cut(potato, t0, t0 + 0.75, fade_in=0.002, fade_out=0.2))
    arrow = scaled(load("arrow_generated.wav"), 5.81, 6.11, -16.0)
    for i, (t0, t1) in enumerate(((5.808, 6.85), (8.583, 9.65))):
        write(f"arrow_launcher/fire_{i}.ogg", limit(cut(arrow, t0, t1, fade_in=0.002, fade_out=0.3)))

    # Makeshift Turret Base (user 10-27): from an SFX generator (Omni kept scoring vanilla wood), both from their first
    # sample. Place (also a weapon mounted on it): two knocks 0.13 s apart and a creak, gone by ~0.45 s; first 0.3 s as
    # loud as turret.deploy. Destroyed: a crunch, a second one at 0.3 s, clatter to ~1.3 s; 1 dB under turret.destroyed
    # (wood, not a hull blowing up), its first few ms limited.
    write("makeshift_base/place.ogg", cut(scaled(load("makeshift_base_place.wav"), 0, 0.3, -21.5), 0, 0.6, fade_out=0.15))
    wreck = scaled(load("makeshift_base_destroyed.wav"), 0, 0.3, -15.0)
    write("makeshift_base/destroyed.ogg", limit(cut(wreck, 0, 1.55, fade_out=0.3)))

    # The 3x3 turrets (user 10-27): SFX generator takes, one per sound (two for most two-variant events, *_2). Each take is
    # levelled on its own: by its first 0.3 s (take()) for blasts, shots and launches, whole for the rest. Javelin: the
    # biggest launch and blast in the mod (over the Rocket and Missile); the roar a 3.65 s loop (it rides a ~2 s climb);
    # the dive's rise and plateau (0.05-1.25 s); the doors, 1.8 s each from the start (their loud part over the 0.4 s swing).
    for i, name in enumerate(("javeline_launch.wav", "javelin_launch_2.wav")):
        write(f"javelin/launch_{i}.ogg", take(name, 0, 2.2, -13.5, fade_out=0.4))
    write("javelin/fly.ogg", level(loop(cut(load("javelin_fly.wav"), 0.05, 4.0), 0.3), -15.0))
    write("javelin/dive.ogg", level(cut(load("javeline_dive.wav"), 0.05, 1.25, fade_out=0.1), -16.0))
    for i, (name, t1) in enumerate((("javelin_explode_1.wav", 3.4), ("javeline_explode_2.wav", 3.2))):
        write(f"javelin/explode_{i}.ogg", take(name, 0, t1, -12.5, fade_out=0.6))
    write("javelin/doors_open.ogg", limit(level(cut(load("javelin_door_open.wav"), 0.03, 1.8, fade_out=0.5), -19.0, peak_cap=3.0)))
    write("javelin/doors_close.ogg", limit(level(cut(load("javeline_door_close.wav"), 0, 1.8, fade_out=0.5), -18.0, peak_cap=3.0)))

    # Brood Cannon: the fire a little under the Mortar's; the spiders' sounds small. Steps: four 0.18 s pieces of the 3 s
    # skitter (17 ticks a second), each from a louder tick (0.255 / 0.855 / 1.209 / 1.786 s); played quietly, one per step.
    for i, (name, t1) in enumerate((("brood_fire_1.wav", 1.25), ("brood_fire_2.wav", 1.3))):
        write(f"brood/fire_{i}.ogg", take(name, 0.015, t1, -14.5))
    write("brood/capsule_land.ogg", take("brood_capsule_land.wav", 0.025, 0.85, -16.0, fade_out=0.2))
    pod_sfx()
    for i, name in enumerate(("brood_spider_bite_1.wav", "brood_spider_bite_2.wav")):
        write(f"brood/spider_bite_{i}.ogg", limit(level(cut(load(name), 0, 0.3, fade_out=0.05), -19.0, peak_cap=3.0)))
    for i, name in enumerate(("brood_spider_burst.wav", "brood_spider_burst_2.wav")):
        write(f"brood/spider_burst_{i}.ogg", take(name, 0, 1.08, -15.0))
    write("brood/spider_leap.ogg", level(cut(load("brood_spider_leap.wav"), 0, 0.5, fade_out=0.15), -21.0))
    step = load("brood_spider_step.wav")
    for i, t0 in enumerate((0.245, 0.845, 1.199, 1.776)):
        write(f"brood/spider_step_{i}.ogg", level(cut(step, t0, t0 + 0.18, fade_out=0.04), -24.0))

    # Hive Carrier. Shots: the take is a machine gun at 11.7 a second (shots 85 ms apart), the drones fire 10 (shot_interval
    # 2, user 10-27); two shots from mid-stream (0.205 / 0.465 s), each up to the next one's onset. Hum: a 3.65 s loop,
    # about as loud as the Machine Gun's spin under its shots.
    write("hive/launch.ogg", level(cut(load("hive_launch.wav"), 0.11, 1.92, fade_out=0.4), -19.0))
    write("hive/drone_hum.ogg", level(loop(cut(load("hive_drone_hum.wav"), 0.05, 4.0), 0.3), -25.0))
    shots = scaled(load("hive_drone_shot.wav"), 0.205, 0.29, -17.0)
    for i, t0 in enumerate((0.202, 0.462)):
        write(f"hive/drone_shot_{i}.ogg", limit(cut(shots, t0, t0 + 0.085, fade_in=0.002, fade_out=0.015)))
    for i, (name, t0) in enumerate((("hive_drone_kamikaze_1.wav", 0.01), ("hive_drone_kamikaze_2.wav", 0.03))):
        write(f"hive/drone_kamikaze_{i}.ogg", take(name, t0, 1.85, -14.5, fade_out=0.5))

    hybrid_060()
    thunderhead_sfx()
    cluster_sfx()
    hyperion_sfx()
    supernova_sfx()
    deflector_sfx()
    reaper_sfx()
    firestorm_sfx()
    railhydra_sfx()
    ion_sfx()
