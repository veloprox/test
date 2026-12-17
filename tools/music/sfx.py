"""Synthetisierte Klänge: Brabbelstimmen, Naturgeräusche (Loops) und Raschel-Geräusche.

Alles wird aus Rauschen, Sinus- und Pulswellen berechnet – keine fremden Samples.
"""
from __future__ import annotations

import os

import numpy as np
from scipy import signal

from . import fx
from .render import encode

SR = fx.SR


# ---------------------------------------------------------------------------
# Hilfen
# ---------------------------------------------------------------------------

def _t(seconds):
    return np.arange(int(seconds * SR)) / SR


def _env(n, attack=0.005, release=0.03, shape=1.0):
    a = max(1, int(attack * SR))
    r = max(1, int(release * SR))
    e = np.ones(n)
    e[:a] = np.linspace(0, 1, a) ** shape
    e[-r:] *= np.linspace(1, 0, r) ** shape
    return e


def _resonator(x, freq, bw):
    """Zweipol-Resonator (Formant)."""
    r = np.exp(-np.pi * bw / SR)
    theta = 2 * np.pi * freq / SR
    a = [1, -2 * r * np.cos(theta), r * r]
    b = [1 - r]
    return signal.lfilter(b, a, x)


def _pan(mono, pan):
    """pan -1..1 -> Stereo (gleiche Leistung)."""
    ang = (pan + 1) * np.pi / 4
    return np.stack([mono * np.cos(ang), mono * np.sin(ang)], axis=1)


def _place(buf, clip, start):
    start = int(start)
    if start >= buf.shape[0]:
        return
    end = min(buf.shape[0], start + clip.shape[0])
    buf[start:end] += clip[: end - start]


def _loopify(y, loop_len, xfade):
    """Nahtloser Loop: Ende wird in den Anfang überblendet."""
    n, x = int(loop_len * SR), int(xfade * SR)
    out = y[:n].copy()
    tail = y[n:n + x]
    w = np.sin(np.linspace(0, np.pi / 2, x)) ** 2
    out[:x] = out[:x] * w[:, None] + tail * (1 - w)[:, None]
    return out


def _normalize_peak(x, db=-3.0):
    return x * (10 ** (db / 20) / (np.max(np.abs(x)) + 1e-12))


# ---------------------------------------------------------------------------
# Brabbelstimmen (eigene Formant-Synthese)
# ---------------------------------------------------------------------------

VOWELS = {
    "a": (850, 1400, 2800), "e": (500, 2000, 2800), "i": (320, 2500, 3200),
    "o": (550, 950, 2600), "u": (350, 800, 2400),
}
SYLLABLES = ["ba", "be", "bi", "bo", "mu", "na", "ne", "po", "ta", "ki", "so", "la", "wu", "hi", "da", "mi"]

VOICES = {
    # Grundton (Hz), Formant-Skalierung (kleiner Vokaltrakt = höher), Atem, Rauheit
    "piepsig": (520, 1.35, 0.05, 0.0),
    "hell": (360, 1.22, 0.06, 0.0),
    "mittel": (255, 1.12, 0.07, 0.0),
    "tief": (165, 1.0, 0.08, 0.02),
    "rau": (195, 1.05, 0.16, 0.08),
}


def _glottal(f0, n, rng, rough):
    t = np.arange(n) / SR
    contour = f0 * (1.0 + 0.03 * np.sin(2 * np.pi * 5.5 * t) - 0.06 * (t / max(t[-1], 1e-3)))
    if rough:
        contour *= 1 + rough * rng.standard_normal(n).cumsum() / np.sqrt(np.arange(1, n + 1)) * 0.3
    phase = 2 * np.pi * np.cumsum(contour) / SR
    out = np.zeros(n)
    k = 1
    while k * f0 < 7000:
        out += np.sin(k * phase) / (k ** 1.25)
        k += 1
    if rough:
        out *= 1 + rough * 4 * rng.standard_normal(n)
    return out


def syllable(voice: str, syl: str, seed: int = 0) -> np.ndarray:
    f0, scale, breath, rough = VOICES[voice]
    rng = np.random.default_rng(seed)
    cons, vowel = syl[:-1], syl[-1]
    length = 0.085 + 0.02 * rng.random()
    n = int(length * SR)
    src = _glottal(f0 * (1 + 0.04 * rng.standard_normal()), n, rng, rough)
    src += breath * rng.standard_normal(n)
    f1, f2, f3 = (f * scale for f in VOWELS[vowel])
    y = _resonator(src, f1, 90) * 1.0 + _resonator(src, f2, 120) * 0.55 + _resonator(src, f3, 180) * 0.25
    env = _env(n, attack=0.008, release=0.035)
    pre = np.zeros(0)
    if cons in ("m", "n"):
        hum = _resonator(_glottal(f0, int(0.03 * SR), rng, rough), 280 * scale, 60)
        pre = hum * _env(len(hum), 0.004, 0.01) * 0.6
    elif cons in ("b", "d"):
        pre = _resonator(_glottal(f0, int(0.012 * SR), rng, rough), 400, 200) * 0.3
    elif cons in ("p", "t", "k"):
        burst = rng.standard_normal(int(0.012 * SR))
        center = {"p": 1200, "t": 4200, "k": 2500}[cons]
        pre = fx.bandpass(burst, center * 0.6, center * 1.6) * _env(len(burst), 0.001, 0.008) * 0.5
    elif cons in ("s", "h"):
        noise = rng.standard_normal(int(0.035 * SR))
        lo, hi = (4500, 9000) if cons == "s" else (1200, 4000)
        pre = fx.bandpass(noise, lo, hi) * _env(len(noise), 0.006, 0.012) * (0.35 if cons == "s" else 0.2)
    elif cons in ("l", "w"):
        glide_v = "u" if cons == "w" else "i"
        g = _glottal(f0, int(0.03 * SR), rng, rough)
        gf = VOWELS[glide_v]
        pre = (_resonator(g, gf[0] * scale, 90) + 0.5 * _resonator(g, gf[1] * scale, 120)) * _env(len(g), 0.006, 0.004) * 0.6
    y = y * env
    out = np.concatenate([pre, y]) if len(pre) else y
    out = fx.highpass(out, 120)
    return _normalize_peak(out, -4.0)


# ---------------------------------------------------------------------------
# Natur-Bausteine
# ---------------------------------------------------------------------------

def _chirp(f_start, f_end, dur, rng, harm=0.15):
    t = _t(dur)
    f = np.geomspace(f_start, f_end, len(t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    y = np.sin(ph) + harm * np.sin(2 * ph)
    return y * np.sin(np.pi * np.linspace(0, 1, len(t))) ** 1.5


def _bird_song(kind, rng):
    if kind == "warbler":
        parts, t = [], 0.0
        notes = rng.integers(4, 9)
        base = rng.uniform(3200, 4200)
        for _ in range(notes):
            d = rng.uniform(0.03, 0.06)
            c = _chirp(base * rng.uniform(0.9, 1.1), base * rng.uniform(1.25, 1.6), d, rng)
            parts.append((t, c))
            t += d + rng.uniform(0.015, 0.04)
        out = np.zeros(int((t + 0.1) * SR))
        for s, c in parts:
            _place(out, c, s * SR)
        return out
    if kind == "whistler":
        a = rng.uniform(1900, 2600)
        c1 = _chirp(a, a * rng.uniform(1.1, 1.3), rng.uniform(0.12, 0.2), rng, harm=0.05)
        c2 = _chirp(a * 1.2, a * rng.uniform(0.8, 0.95), rng.uniform(0.2, 0.35), rng, harm=0.05)
        gap = np.zeros(int(rng.uniform(0.05, 0.12) * SR))
        return np.concatenate([c1, gap, c2])
    if kind == "trill":
        d = rng.uniform(0.3, 0.7)
        t = _t(d)
        f = rng.uniform(3800, 4800)
        y = np.sin(2 * np.pi * f * t) * (0.5 + 0.5 * np.sin(2 * np.pi * rng.uniform(18, 28) * t)) ** 2
        return y * np.sin(np.pi * np.linspace(0, 1, len(t)))
    # "cuckoo-artig" zwei tiefe Töne (Taube)
    d = 0.35
    t = _t(d)
    f = rng.uniform(420, 520)
    y = np.sin(2 * np.pi * f * t) * np.sin(np.pi * np.linspace(0, 1, len(t))) ** 2
    y2 = np.sin(2 * np.pi * f * 0.8 * _t(0.5)) * np.sin(np.pi * np.linspace(0, 1, int(0.5 * SR))) ** 2
    return np.concatenate([y, np.zeros(int(0.08 * SR)), y2])


def _wind(n, rng, level=0.05, lo=80, hi=900, speed=0.08):
    noise = rng.standard_normal(n)
    w = fx.bandpass(noise, lo, hi)
    m = fx.lowpass(rng.standard_normal(n), speed * 3) if n > SR else np.ones(n)
    m = 0.6 + 0.4 * (m / (np.max(np.abs(m)) + 1e-9))
    return w * m * level


def _cricket(n, rng, freq, rate, level):
    out = np.zeros(n)
    t = 0.0
    pulse_t = _t(0.014)
    pulse = np.sin(2 * np.pi * freq * pulse_t) * np.sin(np.pi * np.linspace(0, 1, len(pulse_t)))
    pulse += 0.2 * np.sin(2 * np.pi * freq * 2 * pulse_t) * np.sin(np.pi * np.linspace(0, 1, len(pulse_t)))
    while t < n / SR:
        pulses = rng.integers(3, 6)
        for k in range(pulses):
            _place(out, pulse * rng.uniform(0.8, 1.0), (t + k * 0.03) * SR)
        t += rate * rng.uniform(0.85, 1.15)
    return out * level


def _frog(rng):
    d = rng.uniform(0.12, 0.2)
    t = _t(d)
    f0 = rng.uniform(85, 120)
    src = signal.sawtooth(2 * np.pi * f0 * t)
    y = _resonator(src, rng.uniform(500, 750), 120) + 0.5 * _resonator(src, 1400, 200)
    return fx.highpass(y * np.sin(np.pi * np.linspace(0, 1, len(t))) ** 0.7, 80)


def _space(x, rt60=0.9, mix=0.25, seed=3):
    ir = fx.reverb_ir(rt60=rt60, predelay=0.01, damping=0.6, seed=seed)
    return x * (1 - mix) + fx.convolve_stereo(x, ir) * mix


# ---------------------------------------------------------------------------
# Ambiente-Loops
# ---------------------------------------------------------------------------

def amb_birds(seed, length=26, density=1.0, kinds=("warbler", "whistler", "trill", "dove"), crickets=0.0):
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    out = np.zeros((n, 2))
    birds = []
    for kind in kinds:
        birds.append((kind, rng.uniform(-0.8, 0.8), rng.uniform(0.25, 1.0)))
    t = 0.0
    while t < total:
        kind, pan, dist = birds[rng.integers(0, len(birds))]
        song = _bird_song(kind, rng) * dist * (0.35 if kind == "dove" else 0.25)
        if dist < 0.5:
            song = fx.lowpass(song, 3500)
        _place(out, _pan(song, pan + rng.uniform(-0.1, 0.1)), t * SR)
        t += rng.uniform(0.6, 2.8) / density
    out = _space(out, rt60=1.1, mix=0.3, seed=seed)
    out[:, 0] += _wind(n, rng, 0.035)
    out[:, 1] += _wind(n, rng, 0.035)
    if crickets > 0:
        for _ in range(3):
            c = _cricket(n, rng, rng.uniform(4200, 5200), rng.uniform(0.5, 0.9), crickets * 0.03)
            out += _pan(fx.lowpass(c, 6000), rng.uniform(-0.7, 0.7))
    return _loopify(out, length, 2.5)


def amb_crickets(seed, length=22):
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    out = np.zeros((n, 2))
    for i in range(6):
        near = i < 2
        c = _cricket(n, rng, rng.uniform(4000, 5300), rng.uniform(0.35, 0.8), 0.05 if near else 0.025)
        if not near:
            c = fx.lowpass(c, 4500)
        out += _pan(c, rng.uniform(-0.9, 0.9))
    t = rng.uniform(1, 4)
    while t < total - 1:
        f = _frog(rng) * 0.12
        _place(out, _pan(f, rng.uniform(-0.6, 0.6)), t * SR)
        if rng.random() < 0.4:
            _place(out, _pan(_frog(rng) * 0.1, rng.uniform(-0.6, 0.6)), (t + 0.3) * SR)
        t += rng.uniform(3, 7)
    out = _space(out, rt60=1.4, mix=0.3, seed=seed)
    out[:, 0] += _wind(n, rng, 0.02, 60, 500)
    out[:, 1] += _wind(n, rng, 0.02, 60, 500)
    return _loopify(out, length, 2.5)


def amb_rain(seed, length=20):
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    base = np.stack([fx.bandpass(rng.standard_normal(n), 400, 9000) for _ in range(2)], axis=1) * 0.08
    mod = fx.lowpass(rng.standard_normal(n), 0.5)
    base *= (0.8 + 0.2 * mod / (np.max(np.abs(mod)) + 1e-9))[:, None]
    drops = np.zeros((n, 2))
    for _ in range(int(total * 90)):
        d = int(rng.uniform(0.002, 0.008) * SR)
        click = rng.standard_normal(d) * np.exp(-np.arange(d) / (d / 4)) * rng.exponential(0.08)
        _place(drops, _pan(click, rng.uniform(-1, 1)), rng.integers(0, n - d))
    drops = fx.highpass(drops, 1500)
    thumps = np.zeros((n, 2))
    for _ in range(int(total * 6)):
        d = int(0.04 * SR)
        th = fx.bandpass(rng.standard_normal(d), 250, 900) * np.exp(-np.arange(d) / (d / 5)) * 0.15
        _place(thumps, _pan(th, rng.uniform(-1, 1)), rng.integers(0, n - d))
    out = _space(base + drops + thumps, rt60=0.8, mix=0.2, seed=seed)
    return _loopify(out, length, 3.0)


def amb_wind(seed, length=20):
    """Wind: mehrere Frequenzbänder, deren Anteile sich langsam verschieben."""
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    out = np.zeros((n, 2))
    centers = [280, 420, 620, 900]
    for ch in range(2):
        noise = rng.standard_normal(n)
        y = np.zeros(n)
        for k, c in enumerate(centers):
            band = fx.bandpass(noise, c * 0.75, c * 1.3, order=2)
            w = fx.lowpass(rng.standard_normal(n), 0.12)
            w = np.clip(0.5 + 0.5 * w / (np.max(np.abs(w)) + 1e-9), 0, 1) ** 2
            y += band * w
        gust = fx.lowpass(rng.standard_normal(n), 0.3)
        gust = 0.5 + 0.5 * gust / (np.max(np.abs(gust)) + 1e-9)
        out[:, ch] = fx.lowpass(y, 1800) * gust * 0.12
    out = _space(out, rt60=1.5, mix=0.25, seed=seed)
    return _loopify(out, length, 3.0)


def amb_sea(seed, length=24):
    rng = np.random.default_rng(seed)
    total = length + 4
    n = int(total * SR)
    out = np.zeros((n, 2))
    t = 0.0
    while t < total:
        period = rng.uniform(5.5, 8.0)
        d = int(period * SR)
        tt = np.linspace(0, 1, d)
        env = np.where(tt < 0.35, (tt / 0.35) ** 2, np.exp(-(tt - 0.35) * 4))
        wave = np.zeros((d, 2))
        for ch in range(2):
            noise = rng.standard_normal(d)
            low = fx.lowpass(noise, 600) * env
            foam = fx.highpass(noise, 2500) * np.clip(env - 0.3, 0, 1) ** 1.5 * 0.5
            wave[:, ch] = low * 0.25 + foam * 0.12
        _place(out, wave * rng.uniform(0.7, 1.0), t * SR)
        t += period * rng.uniform(0.55, 0.8)
    out = _space(out, rt60=1.2, mix=0.2, seed=seed)
    return _loopify(out, length, 3.0)


def amb_river(seed, length=20):
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    base = np.stack([fx.bandpass(rng.standard_normal(n), 250, 3000) for _ in range(2)], axis=1) * 0.06
    bubbles = np.zeros((n, 2))
    for _ in range(int(total * 25)):
        d = rng.uniform(0.01, 0.03)
        f0 = rng.uniform(350, 1100)
        tt = _t(d)
        b = np.sin(2 * np.pi * np.cumsum(np.linspace(f0, f0 * 1.6, len(tt))) / SR) * np.sin(np.pi * np.linspace(0, 1, len(tt)))
        _place(bubbles, _pan(b * rng.exponential(0.05), rng.uniform(-0.8, 0.8)), rng.integers(0, n - len(tt)))
    out = _space(base + bubbles, rt60=0.7, mix=0.2, seed=seed)
    return _loopify(out, length, 2.5)


def amb_fire(seed, length=20):
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    rumble = np.stack([fx.lowpass(rng.standard_normal(n), 180) for _ in range(2)], axis=1) * 0.25
    mod = fx.lowpass(rng.standard_normal(n), 1.5)
    rumble *= (0.7 + 0.3 * mod / (np.max(np.abs(mod)) + 1e-9))[:, None]
    crack = np.zeros((n, 2))
    for _ in range(int(total * 14)):
        d = int(rng.uniform(0.002, 0.012) * SR)
        c = rng.standard_normal(d) * np.exp(-np.arange(d) / (d / 3)) * rng.exponential(0.25)
        _place(crack, _pan(c, rng.uniform(-0.5, 0.5)), rng.integers(0, n - d))
    crack = fx.highpass(crack, 900)
    hiss = np.stack([fx.bandpass(rng.standard_normal(n), 2000, 7000) for _ in range(2)], axis=1) * 0.01
    out = _space(rumble + crack + hiss, rt60=0.5, mix=0.15, seed=seed)
    return _loopify(out, length, 2.0)


def paper_rustle(seed):
    rng = np.random.default_rng(seed)
    n = int(0.28 * SR)
    noise = rng.standard_normal(n)
    y = fx.bandpass(noise, 1800, 7000)
    am = np.abs(fx.lowpass(rng.standard_normal(n), 60))
    am /= np.max(am) + 1e-9
    y = y * am * _env(n, 0.01, 0.12)
    return _pan(y, 0.0)


# ---------------------------------------------------------------------------
# Der kleine Dampfzug (tools/pack/zug.py): kurze Klänge, die das Plugin im Takt der Fahrt abspielt
# ---------------------------------------------------------------------------

def zug_pfiff(seed=31):
    """Freundlicher Dampfpfiff: kurz, Pause, lang. Drei Töne im Dur-Dreiklang, mit Hauch und Zischer."""
    rng = np.random.default_rng(seed)
    out = np.zeros(int(1.9 * SR))
    for start, dauer in ((0.0, 0.26), (0.4, 1.05)):
        n = int(dauer * SR)
        t = np.arange(n) / SR
        gleiten = 1 - 0.06 * np.exp(-t / 0.05)
        vibrato = 1 + 0.004 * np.sin(2 * np.pi * 5.2 * t)
        ton = np.zeros(n)
        for f, a in ((523.25, 1.0), (659.25, 0.8), (783.99, 0.65)):
            phase = 2 * np.pi * np.cumsum(f * gleiten * vibrato) / SR
            ton += a * (np.sin(phase) + 0.22 * np.sin(2 * phase) + 0.07 * np.sin(3 * phase))
        hauch = fx.bandpass(rng.standard_normal(n), 700, 2600) * 0.1
        zischer = fx.bandpass(rng.standard_normal(n), 1500, 5000) * np.exp(-t / 0.025) * 0.2
        _place(out, (ton / 2.4 + hauch) * _env(n, 0.04, 0.22) + zischer, start * SR)
    return _space(_pan(out, 0.0), rt60=1.4, mix=0.3, seed=seed)


def zug_dampf(seed=32):
    """Ein Dampfstoß aus dem Schornstein: weiches Rauschen mit dumpfem Puff."""
    rng = np.random.default_rng(seed)
    n = int(0.42 * SR)
    t = np.arange(n) / SR
    roh = rng.standard_normal(n)
    koerper = fx.lowpass(fx.bandpass(roh, 180, 1600), 1400) * np.exp(-t / 0.09)
    zisch = fx.bandpass(roh, 1600, 4500) * np.exp(-t / 0.04) * 0.12
    puff = np.sin(2 * np.pi * 90 * t) * np.exp(-t / 0.035) * 0.6
    y = (koerper + zisch + puff) * np.minimum(1.0, t / 0.006) * _env(n, 0.001, 0.05)
    return _space(_pan(y, 0.0), rt60=0.6, mix=0.18, seed=seed)


def zug_schiene(seed=33):
    """Schienenstoß: ta-dam, zwei Achsen rollen über eine Fuge."""
    rng = np.random.default_rng(seed)
    out = np.zeros(int(0.36 * SR))
    for start, laut in ((0.0, 1.0), (0.11, 0.8)):
        m = int(0.12 * SR)
        t = np.arange(m) / SR
        klick = rng.standard_normal(m) * np.exp(-t / 0.004)
        ring = sum(_resonator(klick, f, 70) * a for f, a in ((1650, 1.0), (2900, 0.55), (4300, 0.3)))
        ring = ring / (np.max(np.abs(ring)) + 1e-9)
        dumpf = np.sin(2 * np.pi * 120 * t) * np.exp(-t / 0.02) * 0.7
        _place(out, (ring * 0.35 + dumpf + klick * 0.1) * laut * _env(m, 0.001, 0.03), start * SR)
    return _space(_pan(out, 0.0), rt60=0.5, mix=0.15, seed=seed)


def zug_bremse(seed=34):
    """Leises Quietschen der Bremse, das anschwillt und kurz vor dem Halt verklingt."""
    rng = np.random.default_rng(seed)
    n = int(2.2 * SR)
    t = np.arange(n) / SR
    wackeln = fx.lowpass(rng.standard_normal(n), 4.0)
    wackeln /= np.max(np.abs(wackeln)) + 1e-9
    f = 1480 + 55 * np.sin(2 * np.pi * 0.8 * t) + 30 * wackeln
    phase = 2 * np.pi * np.cumsum(f) / SR
    quietschen = (np.sin(phase) + 0.15 * np.sin(2 * phase)) * (0.65 + 0.35 * np.sin(2 * np.pi * 6.5 * t) ** 2)
    reiben = fx.bandpass(rng.standard_normal(n), 600, 3500) * 0.5
    huelle = np.sin(np.pi * np.clip(t / 2.15, 0, 1)) ** 1.5
    y = (quietschen * 0.35 + reiben * 0.65) * huelle
    return _space(_pan(y, 0.0), rt60=0.8, mix=0.2, seed=seed)


def zug_zischen(seed=35):
    """Pschhh: Die Lok lässt am Bahnsteig Dampf ab."""
    rng = np.random.default_rng(seed)
    n = int(2.4 * SR)
    t = np.arange(n) / SR
    huelle = np.minimum(1.0, t / 0.03) * np.where(t < 0.5, 1.0, np.exp(-(t - 0.5) / 0.55))
    zisch = fx.bandpass(rng.standard_normal(n), 1200, 6000) * huelle
    tief = fx.lowpass(rng.standard_normal(n), 300) * huelle * 0.4
    y = (zisch + tief) * _env(n, 0.002, 0.2)
    return _space(_pan(y, 0.0), rt60=0.9, mix=0.2, seed=seed)


# Spitzenpegel je Klang (dB): Der Pfiff darf auffallen, die Bremse bleibt leise
ZUG = {"pfiff": (zug_pfiff, -4.0), "dampf": (zug_dampf, -5.0), "schiene": (zug_schiene, -7.0),
       "bremse": (zug_bremse, -13.0), "zischen": (zug_zischen, -8.0)}


def build_zug(sounds_dir, preview_dir=None) -> dict:
    """Mono, damit Minecraft sie am Zug ortet (Stereo-Klänge spielt es überall gleich laut)."""
    info = {}
    for name, (make, pegel) in ZUG.items():
        y = _normalize_peak(make(), pegel)
        path = os.path.join(str(sounds_dir), "zug", f"{name}.ogg")
        mp3 = os.path.join(str(preview_dir), "zug", f"{name}.mp3") if preview_dir else None
        encode(y, path, quality=3.0, mono=True, mp3_path=mp3)
        info[f"zug.{name}"] = {"file": f"zug/{name}", "category": "neutral", "stream": False,
                               "duration_ms": int(y.shape[0] / SR * 1000), "title": f"Zug: {name}"}
    return info


AMBIENCE = {
    "voegel_morgen": lambda: amb_birds(11, density=1.4),
    "voegel_tag": lambda: amb_birds(12, density=0.6, kinds=("whistler", "warbler", "dove")),
    "abend": lambda: amb_birds(13, density=0.35, kinds=("whistler", "dove"), crickets=0.6),
    "grillen": lambda: amb_crickets(14),
    "regen": lambda: amb_rain(15),
    "wind": lambda: amb_wind(16),
    "meer": lambda: amb_sea(17),
    "fluss": lambda: amb_river(18),
    "kamin": lambda: amb_fire(19),
}


def build_all(sounds_dir, preview_dir=None) -> dict:
    sounds_dir = str(sounds_dir)
    info = {}
    # Stimmen (mono, positional am NPC)
    for voice in VOICES:
        for i, syl in enumerate(SYLLABLES):
            y = syllable(voice, syl, seed=hash_seed(voice, syl))
            stereo = np.stack([y, y], axis=1)
            path = os.path.join(sounds_dir, "stimme", f"{voice}_{i}.ogg")
            encode(stereo, path, quality=3.0, mono=True)
            info[f"stimme.{voice}.{i}"] = {"file": f"stimme/{voice}_{i}", "category": "neutral",
                                           "stream": False, "duration_ms": int(len(y) / SR * 1000),
                                           "title": f"{voice} '{syl}'"}
    # Ambiente-Loops (stereo)
    for name, make in AMBIENCE.items():
        y = make()
        y = fx.normalize_loudness(y, -27.0)
        y = fx.fast_limiter(y, ceiling_db=-3.0)
        path = os.path.join(sounds_dir, "ambiente", f"{name}.ogg")
        mp3 = os.path.join(str(preview_dir), "ambiente", f"{name}.mp3") if preview_dir else None
        encode(y, path, quality=1.0, mp3_path=mp3)
        info[f"ambiente.{name}"] = {"file": f"ambiente/{name}", "category": "ambient", "stream": True,
                                    "duration_ms": int(y.shape[0] / SR * 1000), "title": name}
    # Papier-Rascheln
    y = _normalize_peak(paper_rustle(20), -6)
    encode(y, os.path.join(sounds_dir, "ui", "seite.ogg"), quality=3.0)
    info["ui.seite"] = {"file": "ui/seite", "category": "master", "stream": False,
                        "duration_ms": int(y.shape[0] / SR * 1000), "title": "Papier"}
    return info


# ---------------------------------------------------------------------------
# Weiche Übergänge, Wasser aus einer Richtung, sanftes Unterwasser
# ---------------------------------------------------------------------------

EIN_S = 3.5        # Einblenden: die letzten Sekunden der Schleife, danach geht sie nahtlos weiter
EIN_BLENDE = 3.0
AUS_S = 3.0        # Ausblenden: der Anfang der Schleife, wenn die Schicht endet
# So weit (Blöcke) hört man Meer und Fluss auf Java; der Klang kommt aus Richtung des Wassers
WASSER_REICHWEITE = {"meer": 40, "fluss": 24}


def _blende(n, ein=True):
    w = np.sin(np.linspace(0, np.pi / 2, n)) ** 2
    return w if ein else w[::-1]


def ambiente_ein(loop: np.ndarray) -> np.ndarray:
    """Die letzten Sekunden der Schleife, eingeblendet: An ihr Ende passt der Anfang der Schleife."""
    x = loop[-int(EIN_S * SR):].copy()
    b = int(EIN_BLENDE * SR)
    x[:b] *= _blende(b)[:, None]
    return x


def ambiente_aus(loop: np.ndarray) -> np.ndarray:
    """Der Anfang der Schleife, ausgeblendet: ersetzt die gestoppte Schleife, bis es still ist."""
    x = loop[:int(AUS_S * SR)].copy()
    x *= _blende(len(x), ein=False)[:, None]
    return x


def _blase(rng, f0=None):
    d = rng.uniform(0.015, 0.035)
    f0 = f0 or rng.uniform(300, 900)
    tt = _t(d)
    f = np.linspace(f0, f0 * rng.uniform(1.4, 2.0), len(tt))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.sin(np.pi * np.linspace(0, 1, len(tt))) ** 2


def unterwasser_schleife(seed=41, length=12):
    """Gedämpftes, langsam atmendes Rauschen mit seltenen fernen Bläschen."""
    rng = np.random.default_rng(seed)
    total = length + 3
    n = int(total * SR)
    t = np.arange(n) / SR
    out = np.zeros((n, 2))
    for ch in range(2):
        tief = fx.lowpass(fx.lowpass(rng.standard_normal(n), 260), 180)
        atem = 0.75 + 0.25 * np.sin(2 * np.pi * 0.07 * t + rng.uniform(0, 2 * np.pi))
        out[:, ch] = tief * atem * 0.5
    for _ in range(int(total * 1.2)):
        b = _blase(rng, rng.uniform(250, 600)) * rng.uniform(0.01, 0.025)
        _place(out, _pan(fx.lowpass(b, 1200), rng.uniform(-0.7, 0.7)), rng.integers(0, n - SR))
    out = _space(out, rt60=1.8, mix=0.35, seed=seed)
    return _loopify(out, length, 3.0)


def unterwasser_ein(seed=42):
    """Sanftes Eintauchen: ein weiches, tiefes Wusch und aufsteigende Bläschen."""
    rng = np.random.default_rng(seed)
    n = int(1.3 * SR)
    tt = np.linspace(0, 1, n)
    env = np.minimum(tt / 0.06, 1) * np.exp(-tt * 4.5)
    out = np.stack([fx.lowpass(rng.standard_normal(n), 380) * env * 0.5 for _ in range(2)], axis=1)
    for _ in range(7):
        _place(out, _pan(_blase(rng) * rng.uniform(0.04, 0.09), rng.uniform(-0.6, 0.6)),
               rng.uniform(0.05, 0.7) * SR)
    out = _space(out, rt60=1.0, mix=0.3, seed=seed)
    return out * _env(n, 0.005, 0.25)[:, None]


def unterwasser_aus(seed=43):
    """Auftauchen: ein leises Plätschern und ein paar Tropfen."""
    rng = np.random.default_rng(seed)
    n = int(1.0 * SR)
    tt = np.arange(n) / SR
    env = np.exp(-tt / 0.07) * np.minimum(tt / 0.01, 1)
    out = np.stack([fx.bandpass(rng.standard_normal(n), 700, 3500) * env * 0.35 for _ in range(2)], axis=1)
    for _ in range(3):
        d = int(0.06 * SR)
        f = rng.uniform(1100, 1900)
        tropfen = np.sin(2 * np.pi * np.cumsum(np.linspace(f, f * 1.3, d)) / SR) * np.exp(-np.arange(d) / (d / 5))
        _place(out, _pan(tropfen * rng.uniform(0.08, 0.15), rng.uniform(-0.5, 0.5)), rng.uniform(0.15, 0.7) * SR)
    out = _space(out, rt60=0.6, mix=0.2, seed=seed)
    return out * _env(n, 0.003, 0.2)[:, None]


def unterwasser_blubb(seed):
    """Ein paar Bläschen (ersetzt die zufälligen Unterwasser-Geräusche)."""
    rng = np.random.default_rng(seed)
    n = int(0.6 * SR)
    out = np.zeros((n, 2))
    for _ in range(rng.integers(3, 7)):
        _place(out, _pan(_blase(rng), rng.uniform(-0.5, 0.5)), rng.uniform(0.0, 0.45) * SR)
    out = _space(fx.lowpass(out, 2500), rt60=0.8, mix=0.3, seed=seed)
    return out * _env(n, 0.003, 0.1)[:, None]


UNTERWASSER_BLUBB = 4


def build_ambiente_extras(sounds_dir, preview_dir=None) -> dict:
    """Aus den fertigen Ambiente-Schleifen: Ein- und Ausblenden je Schicht, Meer und Fluss als zwei
    Mono-Kanäle zum Orten (Java), dazu eigene, leise Unterwasser-Klänge."""
    import soundfile as sf
    sounds_dir = str(sounds_dir)
    info = {}

    def schreiben(key, y, datei, stream, mono=False, laut=None, extra=None):
        path = os.path.join(sounds_dir, f"{datei}.ogg")
        mp3 = os.path.join(str(preview_dir), f"{datei}.mp3") if preview_dir else None
        encode(y, path, quality=1.0, mono=mono, mp3_path=mp3)
        info[key] = {"file": datei, "category": "ambient", "stream": stream,
                     "duration_ms": int(round(y.shape[0] / SR * 1000)), "title": laut or key, **(extra or {})}

    for name in AMBIENCE:
        loop, sr = sf.read(os.path.join(sounds_dir, "ambiente", f"{name}.ogg"), dtype="float64", always_2d=True)
        if sr != SR:
            raise ValueError(f"ambiente/{name}.ogg: {sr} Hz statt {SR} Hz")
        schreiben(f"ambiente.{name}_ein", ambiente_ein(loop), f"ambiente/{name}_ein", True, laut=f"{name} (ein)")
        schreiben(f"ambiente.{name}_aus", ambiente_aus(loop), f"ambiente/{name}_aus", True, laut=f"{name} (aus)")
        if name in WASSER_REICHWEITE:
            for i, seite in enumerate(("l", "r")):
                kanal = np.repeat(loop[:, i:i + 1], 2, axis=1)
                schreiben(f"ambiente.{name}_{seite}", kanal, f"ambiente/{name}_{seite}", True, mono=True,
                          laut=f"{name} ({seite})", extra={"attenuation": WASSER_REICHWEITE[name]})

    y = fx.fast_limiter(fx.normalize_loudness(unterwasser_schleife(), -34.0), ceiling_db=-12.0)
    schreiben("unterwasser.schleife", y, "unterwasser/schleife", True, laut="unterwasser")
    schreiben("unterwasser.ein", _normalize_peak(unterwasser_ein(), -18.0), "unterwasser/ein", False,
              laut="unterwasser (ein)")
    schreiben("unterwasser.aus", _normalize_peak(unterwasser_aus(), -20.0), "unterwasser/aus", False,
              laut="unterwasser (aus)")
    for i in range(UNTERWASSER_BLUBB):
        schreiben(f"unterwasser.blubb_{i}", _normalize_peak(unterwasser_blubb(44 + i), -22.0),
                  f"unterwasser/blubb_{i}", False, laut="unterwasser (blubb)")
    return info


def hash_seed(*parts) -> int:
    import zlib
    return zlib.crc32("|".join(parts).encode())
