#!/usr/bin/env python3
"""Makes the small sound effects used by the car and bike games, from nothing but maths.

    python3 scripts/sounds/make_sounds.py

Needs numpy and ffmpeg. Writes app/src/main/assets/sounds/{beep,vroom,bell,ding,boing,splash,siren,whoop,honk,toot,clank}.m4a.
The sounds are generated here, so they have no licence to credit. Everything is kept gentle:
soft attacks, no sharp or loud sounds, because the listener is two.
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "sounds")


def t(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def env(n, attack=0.01, release=0.08):
    """Fade in and out so nothing clicks."""
    e = np.ones(n)
    a, r = int(RATE * attack), int(RATE * release)
    e[:a] = np.linspace(0, 1, a)
    e[-r:] = np.linspace(1, 0, r)
    return e


def lowpass(x, cutoff):
    """One-pole low-pass filter, enough to take the edge off."""
    k = 1 - np.exp(-2 * np.pi * cutoff / RATE)
    y = np.zeros_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc += k * (v - acc)
        y[i] = acc
    return y


def horn():
    """Two friendly 'beep beep' honks: a pair of close notes, like a toy car."""
    out = []
    for _ in range(2):
        x = t(0.17)
        s = 0.6 * np.sin(2 * np.pi * 440 * x) + 0.5 * np.sin(2 * np.pi * 554 * x) \
            + 0.15 * np.sin(2 * np.pi * 880 * x)
        out.append(s * env(len(x), 0.012, 0.03))
        out.append(np.zeros(int(RATE * 0.09)))
    return np.concatenate(out[:-1])


def vroom():
    """A soft engine that revs up and settles: a sawtooth sliding in pitch, smoothed."""
    x = t(1.0)
    freq = 55 + 85 * np.sin(np.pi * np.minimum(x / 0.55, 1) / 2) - 18 * np.clip((x - 0.55) / 0.45, 0, 1)
    phase = 2 * np.pi * np.cumsum(freq) / RATE
    s = (2 * ((phase / (2 * np.pi)) % 1) - 1) * 0.7 + 0.3 * np.sin(phase * 2)
    s = lowpass(s, 520)
    wobble = 1 + 0.08 * np.sin(2 * np.pi * 24 * x)
    return s * wobble * env(len(x), 0.05, 0.25)


def bell():
    """A bicycle bell: bright metal partials that ring and fade, struck twice."""
    out = []
    for _ in range(2):
        x = t(0.42)
        s = (np.sin(2 * np.pi * 2093 * x) + 0.6 * np.sin(2 * np.pi * 3136 * x)
             + 0.35 * np.sin(2 * np.pi * 4186 * x)) * np.exp(-x * 9)
        out.append(s * env(len(x), 0.002, 0.02))
        out.append(np.zeros(int(RATE * 0.04)))
    return np.concatenate(out)


def ding():
    """A pleasant two-note chime for picking something up."""
    out = []
    for f in (784, 1175):
        x = t(0.22)
        out.append((np.sin(2 * np.pi * f * x) + 0.3 * np.sin(2 * np.pi * 2 * f * x)) * np.exp(-x * 7)
                   * env(len(x), 0.004, 0.03))
    return np.concatenate(out)


def boing():
    """A springy wobble that falls in pitch: funny rather than scary."""
    x = t(0.5)
    freq = 420 - 230 * (x / 0.5) + 40 * np.sin(2 * np.pi * 14 * x)
    s = np.sin(2 * np.pi * np.cumsum(freq) / RATE) * np.exp(-x * 3.2)
    return s * env(len(x), 0.006, 0.08)


def splash():
    """Water: filtered noise that swells and drains away."""
    rng = np.random.default_rng(7)
    x = t(0.55)
    n = lowpass(rng.standard_normal(len(x)), 2400) * (np.sin(np.pi * np.minimum(x / 0.55, 1)) ** 1.5)
    n += 0.5 * lowpass(rng.standard_normal(len(x)), 900) * np.exp(-x * 4)
    return n * env(len(x), 0.02, 0.2)

def siren():
    """An ambulance 'wee-woo': two gentle alternating tones, never shrill."""
    out = []
    for f in (660, 495, 660, 495):
        x = t(0.34)
        s = np.sin(2 * np.pi * f * x) + 0.25 * np.sin(2 * np.pi * 2 * f * x)
        out.append(s * env(len(x), 0.03, 0.06))
    return np.concatenate(out)


def whoop():
    """A fire engine: a soft rising and falling sweep."""
    x = t(1.4)
    freq = 420 + 260 * (0.5 - 0.5 * np.cos(2 * np.pi * x / 0.7))
    s = np.sin(2 * np.pi * np.cumsum(freq) / RATE) + 0.3 * np.sin(4 * np.pi * np.cumsum(freq) / RATE)
    return s * env(len(x), 0.05, 0.15)


def honk():
    """A big vehicle's low horn: two warm notes, like a toy lorry."""
    x = t(0.55)
    s = 0.6 * np.sin(2 * np.pi * 196 * x) + 0.5 * np.sin(2 * np.pi * 247 * x) \
        + 0.2 * np.sin(2 * np.pi * 392 * x)
    return lowpass(s, 900) * env(len(x), 0.04, 0.12)


def toot():
    """A little tractor 'pa-pop pa-pop': a soft chugging puff."""
    out = []
    for _ in range(3):
        x = t(0.16)
        s = np.sin(2 * np.pi * (140 - 60 * x / 0.16) * x * 2) * np.exp(-x * 14)
        out.append(s * env(len(x), 0.004, 0.03))
        out.append(np.zeros(int(RATE * 0.09)))
    return np.concatenate(out)


def clank():
    """A digger's bucket: a muffled metal knock with a short ring."""
    x = t(0.45)
    s = (np.sin(2 * np.pi * 330 * x) + 0.5 * np.sin(2 * np.pi * 523 * x)) * np.exp(-x * 11)
    rng = np.random.default_rng(3)
    s += 0.3 * lowpass(rng.standard_normal(len(x)), 1200) * np.exp(-x * 25)
    return s * env(len(x), 0.003, 0.05)


SOUNDS = {"beep": horn, "vroom": vroom, "bell": bell, "ding": ding, "boing": boing, "splash": splash,
          "siren": siren, "whoop": whoop, "honk": honk, "toot": toot, "clank": clank}


def save(name, samples):
    peak = np.max(np.abs(samples)) or 1
    pcm = (samples / peak * 0.55 * 32767).astype(np.int16)  # about -5 dB: kind to small ears
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + ".wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        dest = os.path.join(OUT, name + ".m4a")
        subprocess.run(["ffmpeg", "-nostdin", "-y", "-loglevel", "error", "-i", wav,
                        "-c:a", "aac", "-b:a", "64k", dest], check=True)
        print(f"{name}.m4a  {os.path.getsize(dest)} bytes")


if __name__ == "__main__":
    for name, fn in SOUNDS.items():
        save(name, fn())
    sys.exit(0)
