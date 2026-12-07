"""Audio-Effekte: Filter, Hall, Chorus, Band-Leiern, Knistern, Limiter, Lautheit."""
from __future__ import annotations

import numpy as np
from scipy import signal

SR = 44100


def _sos(kind, freq, sr=SR, order=2):
    freq = min(freq, sr / 2 * 0.95)
    return signal.butter(order, freq, btype=kind, fs=sr, output="sos")


def highpass(x, freq, sr=SR, order=2):
    return signal.sosfilt(_sos("highpass", freq, sr, order), x, axis=0)


def lowpass(x, freq, sr=SR, order=2):
    return signal.sosfilt(_sos("lowpass", freq, sr, order), x, axis=0)


def bandpass(x, lo, hi, sr=SR, order=2):
    sos = signal.butter(order, [lo, min(hi, sr / 2 * 0.95)], btype="bandpass", fs=sr, output="sos")
    return signal.sosfilt(sos, x, axis=0)


def peaking(x, freq, gain_db, q=0.8, sr=SR):
    """RBJ-Peaking-EQ."""
    a = 10 ** (gain_db / 40)
    w0 = 2 * np.pi * freq / sr
    alpha = np.sin(w0) / (2 * q)
    b = [1 + alpha * a, -2 * np.cos(w0), 1 - alpha * a]
    aa = [1 + alpha / a, -2 * np.cos(w0), 1 - alpha / a]
    return signal.lfilter(np.array(b) / aa[0], np.array(aa) / aa[0], x, axis=0)


def high_shelf(x, freq, gain_db, sr=SR):
    a = 10 ** (gain_db / 40)
    w0 = 2 * np.pi * freq / sr
    alpha = np.sin(w0) / 2 * np.sqrt(2)
    cosw = np.cos(w0)
    b0 = a * ((a + 1) + (a - 1) * cosw + 2 * np.sqrt(a) * alpha)
    b1 = -2 * a * ((a - 1) + (a + 1) * cosw)
    b2 = a * ((a + 1) + (a - 1) * cosw - 2 * np.sqrt(a) * alpha)
    a0 = (a + 1) - (a - 1) * cosw + 2 * np.sqrt(a) * alpha
    a1 = 2 * ((a - 1) - (a + 1) * cosw)
    a2 = (a + 1) - (a - 1) * cosw - 2 * np.sqrt(a) * alpha
    return signal.lfilter([b0 / a0, b1 / a0, b2 / a0], [1, a1 / a0, a2 / a0], x, axis=0)


def reverb_ir(rt60=2.2, predelay=0.02, damping=0.5, sr=SR, seed=7, width=1.0):
    """Synthetische Stereo-Impulsantwort: frühe Reflexionen + gedämpfte Hallfahne."""
    rng = np.random.default_rng(seed)
    n = int(sr * (predelay + rt60 * 1.1))
    t = np.arange(n) / sr
    ir = np.zeros((n, 2))
    pd = int(predelay * sr)
    tail_t = np.maximum(t - predelay, 0)
    env_lo = 10 ** (-3 * tail_t / rt60)
    env_hi = 10 ** (-3 * tail_t / max(0.25, rt60 * (1 - damping * 0.75)))
    for ch in range(2):
        noise = rng.standard_normal(n)
        lo = lowpass(noise, 2500)
        hi = noise - lo
        tail = lo * env_lo + hi * env_hi * 0.6
        tail[:pd] = 0
        # sanfter Einschwung der Fahne
        ramp = np.clip((t - predelay) / 0.04, 0, 1)
        ir[:, ch] = tail * ramp
    # frühe Reflexionen
    for k in range(8):
        d = predelay * 0.4 + rng.uniform(0.004, 0.035)
        g = 0.5 * (0.75 ** k)
        idx = int(d * sr)
        if idx < n:
            ir[idx, 0] += g * rng.uniform(0.6, 1.0)
            ir[min(n - 1, idx + int(rng.uniform(0.0005, 0.003) * sr)), 1] += g * rng.uniform(0.6, 1.0)
    # Stereobreite
    mid = (ir[:, 0] + ir[:, 1]) / 2
    side = (ir[:, 0] - ir[:, 1]) / 2 * width
    ir = np.stack([mid + side, mid - side], axis=1)
    ir /= np.sqrt(np.sum(ir ** 2) / 2) + 1e-12
    return ir


def convolve_stereo(x, ir):
    out = np.zeros((x.shape[0] + ir.shape[0] - 1, 2))
    for ch in range(2):
        out[:, ch] = signal.fftconvolve(x[:, ch], ir[:, ch])
    return out[: x.shape[0]]


def _mod_delay(x, delay_samples):
    """Zeitvariable Verzögerung (lineare Interpolation)."""
    n = x.shape[0]
    idx = np.arange(n) - delay_samples
    idx = np.clip(idx, 0, n - 1)
    i0 = np.floor(idx).astype(np.int64)
    i1 = np.minimum(i0 + 1, n - 1)
    frac = idx - i0
    if x.ndim == 1:
        return x[i0] * (1 - frac) + x[i1] * frac
    return x[i0] * (1 - frac)[:, None] + x[i1] * frac[:, None]


def chorus(x, sr=SR, depth_ms=2.2, rate=0.6, mix=0.35):
    n = x.shape[0]
    t = np.arange(n) / sr
    out = np.copy(x)
    for ch, phase in ((0, 0.0), (1, np.pi / 2)):
        d = (7.0 + depth_ms * np.sin(2 * np.pi * rate * t + phase)) * sr / 1000
        out[:, ch] = x[:, ch] * (1 - mix) + _mod_delay(x[:, ch], d) * mix
    return out


def wow_flutter(x, sr=SR, wow=0.0012, wow_rate=0.55, flutter=0.00008, flutter_rate=6.2, seed=1):
    rng = np.random.default_rng(seed)
    n = x.shape[0]
    t = np.arange(n) / sr
    drift = np.cumsum(rng.standard_normal(n // 4410 + 2))
    drift = np.interp(t, np.linspace(0, t[-1] if n else 1, len(drift)), drift)
    drift = (drift - drift.mean()) / (np.abs(drift).max() + 1e-9)
    d = (0.004 + wow * np.sin(2 * np.pi * wow_rate * t) + wow * 0.4 * drift
         + flutter * np.sin(2 * np.pi * flutter_rate * t)) * sr
    return _mod_delay(x, d)


def vinyl_noise(n, sr=SR, seed=3, crackle_rate=7.0):
    """Knistern + Rauschen (Stereo), Pegel ~ -1 dBFS Spitze vor Skalierung."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    count = int(n / sr * crackle_rate)
    pos = rng.integers(0, max(1, n - 64), count)
    amps = rng.exponential(0.25, count) * rng.choice([-1, 1], count)
    for p, a in zip(pos, amps):
        length = rng.integers(3, 18)
        shape = np.exp(-np.arange(length) / (length / 3)) * a
        ch = rng.integers(0, 2)
        out[p:p + length, ch] += shape
        out[p:p + length, 1 - ch] += shape * 0.5
    out = highpass(out, 1200)
    hiss = rng.standard_normal((n, 2)) * 0.02
    hiss = bandpass(hiss, 1500, 9000)
    rumble = lowpass(rng.standard_normal((n, 2)) * 0.03, 60)
    return out + hiss + rumble


def saturate(x, drive=1.5):
    if drive <= 1.0:
        return x
    return np.tanh(x * drive) / np.tanh(drive)


def limiter(x, sr=SR, ceiling_db=-1.0, lookahead_ms=6.0):
    """Vektorisierter Lookahead-Limiter (Min-Filter + gleitender Mittelwert)."""
    from scipy.ndimage import minimum_filter1d, uniform_filter1d
    ceiling = 10 ** (ceiling_db / 20)
    peak = np.max(np.abs(x), axis=1)
    gain = np.minimum(1.0, ceiling / np.maximum(peak, 1e-9))
    la = max(1, int(lookahead_ms * sr / 1000))
    g = minimum_filter1d(gain, size=2 * la + 1)
    g = uniform_filter1d(g, size=la + 1)
    return x * np.minimum(g, gain)[:, None]


def fast_limiter(x, sr=SR, ceiling_db=-1.0):
    """Schneller Limiter: nur wenn nötig der langsame Weg."""
    ceiling = 10 ** (ceiling_db / 20)
    if np.max(np.abs(x)) <= ceiling:
        return x
    return limiter(x, sr, ceiling_db)


def loudness(x, sr=SR) -> float:
    import pyloudnorm as pyln
    meter = pyln.Meter(sr)
    return meter.integrated_loudness(x)


def normalize_loudness(x, target_lufs=-18.0, sr=SR):
    if x.shape[0] < sr * 0.5:
        peak = np.max(np.abs(x)) + 1e-12
        return x * (10 ** (-3.0 / 20) / peak)
    lufs = loudness(x, sr)
    if not np.isfinite(lufs):
        return x
    return x * (10 ** ((target_lufs - lufs) / 20))


def trim_tail(x, sr=SR, threshold_db=-62.0, keep=0.4):
    thr = 10 ** (threshold_db / 20)
    mag = np.max(np.abs(x), axis=1)
    idx = np.nonzero(mag > thr)[0]
    if len(idx) == 0:
        return x
    end = min(x.shape[0], idx[-1] + int(keep * sr))
    return x[:end]


def fade(x, sr=SR, fade_in=0.01, fade_out=1.2):
    n = x.shape[0]
    fi = min(n, int(fade_in * sr))
    fo = min(n, int(fade_out * sr))
    if fi:
        x[:fi] *= np.linspace(0, 1, fi)[:, None]
    if fo:
        x[n - fo:] *= (np.cos(np.linspace(0, np.pi / 2, fo)) ** 2)[:, None]
    return x


def stereo_width(x, width=1.2):
    mid = (x[:, 0] + x[:, 1]) / 2
    side = (x[:, 0] - x[:, 1]) / 2 * width
    return np.stack([mid + side, mid - side], axis=1)
