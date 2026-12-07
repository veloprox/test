"""Rendert Songs: MIDI-Stems -> FluidSynth -> Mischung -> Mastering -> OGG."""
from __future__ import annotations

import os
import shutil
import subprocess
import tempfile
from concurrent.futures import ThreadPoolExecutor

import numpy as np
import soundfile as sf

from . import fx
from .composer import PIANO_LIKE, Song
from .midi_writer import write_part

SR = fx.SR

SOUNDFONT_CANDIDATES = [
    os.environ.get("PFOTENHAIN_SOUNDFONT", ""),
    "/usr/share/sounds/sf3/MuseScore_General_Full.sf3",
    "/usr/share/sounds/sf3/MuseScore_General.sf3",
    "/usr/share/sounds/sf2/FluidR3_GM.sf2",
]

ROLE_GAIN_DB = {"melody": 0.0, "melody_alt": 0.0, "counter": -3.0, "comp": -3.5, "comp2": -6.0,
                "pad": -10.0, "bass": -2.5, "drums": -7.5, "lead": 0.0}
ROLE_PAN = {"counter": 86, "comp": 48, "comp2": 82}
ROLE_SEND = {"melody": 0.26, "melody_alt": 0.26, "counter": 0.32, "comp": 0.22, "comp2": 0.25,
             "pad": 0.42, "bass": 0.04, "drums": 0.10, "lead": 0.26}

# Klangfärbung pro Instrument
PRESET_FX = {
    "mellow_grand": {"lowpass": 5200},
    "grand": {"lowpass": 11000},
    "bright_grand": {"lowpass": 12000},
    "tine_ep": {"chorus": 0.28},
    "detuned_ep": {"chorus": 0.2},
    "music_box": {"send": 0.42, "lowpass": 9000},
    "celesta": {"send": 0.38},
    "glockenspiel": {"send": 0.34, "lowpass": 9500, "gain": -3.0},
    "harp": {"send": 0.36},
    "kalimba": {"send": 0.30},
    "strings_slow": {"send": 0.45, "lowpass": 9000},
    "strings": {"send": 0.40, "lowpass": 9500},
    "warm_pad": {"lowpass": 7000},
    "halo_pad": {"lowpass": 8000},
    "atmosphere": {"lowpass": 8000},
    "whistle": {"lowpass": 8500, "gain": -1.5},
    "flute": {"lowpass": 10000},
    "xylophone": {"lowpass": 9000, "gain": -2.0},
    "steel_drums": {"lowpass": 9000},
    "harmonica": {"lowpass": 7000, "gain": -1.0},
    "accordion": {"lowpass": 8000, "gain": -2.0},
    "jazz_guitar": {"lowpass": 7000},
    "kit_brush": {"gain": 5.0},
    "kit_jazz": {"gain": 3.0},
}


def find_soundfont() -> str:
    for c in SOUNDFONT_CANDIDATES:
        if c and os.path.exists(c):
            return c
    raise FileNotFoundError("Kein SoundFont gefunden (siehe tools/README.md)")


def _fluidsynth(midi_path: str, wav_path: str, soundfont: str):
    cmd = ["fluidsynth", "-ni", "-q", "-R", "0", "-C", "0", "-g", "0.5", "-r", str(SR),
           "-o", "synth.polyphony=512", "-O", "float", "-T", "wav", "-F", wav_path, soundfont, midi_path]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def render_stems(song: Song, workdir: str, soundfont: str, threads: int = 2) -> dict:
    jobs = {}
    for name, part in song.parts.items():
        if not part.notes:
            continue
        inst = part.inst
        if inst.pan == 64 and name in ROLE_PAN:
            inst.pan = ROLE_PAN[name]
        mid = os.path.join(workdir, f"{name}.mid")
        wav = os.path.join(workdir, f"{name}.wav")
        write_part(song, part, mid, channel=0)
        jobs[name] = (mid, wav)
    with ThreadPoolExecutor(max_workers=threads) as ex:
        list(ex.map(lambda kv: _fluidsynth(kv[1][0], kv[1][1], soundfont), jobs.items()))
    stems = {}
    for name, (_, wav) in jobs.items():
        data, sr = sf.read(wav, dtype="float64", always_2d=True)
        assert sr == SR
        stems[name] = data
    return stems


def mix(song: Song, stems: dict) -> np.ndarray:
    spec = song.spec
    length = max(s.shape[0] for s in stems.values())
    dry = np.zeros((length, 2))
    send = np.zeros((length, 2))
    for name, x in stems.items():
        part = song.parts[name]
        inst = part.inst
        pfx = PRESET_FX.get(inst.preset, {})
        y = np.zeros((length, 2))
        y[: x.shape[0]] = x
        if name != "bass" and not part.is_drum:
            y = fx.highpass(y, 110 if name not in ("comp", "pad") else 90)
        if part.is_drum:
            y = fx.highpass(y, 45)
        if name == "bass":
            y = fx.lowpass(y, 3500)
        lp = inst.lowpass or pfx.get("lowpass")
        if lp:
            y = fx.lowpass(y, lp)
        if pfx.get("chorus"):
            y = fx.chorus(y, mix=pfx["chorus"])
        gain_db = ROLE_GAIN_DB.get(name, -3.0) + inst.gain_db + pfx.get("gain", 0.0)
        y *= 10 ** (gain_db / 20)
        dry += y
        s_amt = inst.reverb if inst.reverb is not None else pfx.get("send", ROLE_SEND.get(name, 0.2))
        send += y * s_amt
    rt60 = 1.3 + 2.2 * spec.reverb
    ir = fx.reverb_ir(rt60=rt60, predelay=0.018 + 0.02 * spec.reverb, damping=0.55,
                      seed=7 + int(spec.reverb * 10), width=1.0)
    wet = fx.convolve_stereo(send, ir)
    out = dry + wet * (0.55 + 0.6 * spec.reverb)
    return out


def master(song_spec, x: np.ndarray, seed: int = 1, is_short: bool = False) -> np.ndarray:
    lofi = getattr(song_spec, "lofi", 0.0)
    x = fx.highpass(x, 28)
    if lofi > 0:
        cutoff = 17500 * (1 - lofi) + 5200 * lofi
        x = fx.lowpass(x, cutoff, order=1)
        x = fx.high_shelf(x, 6000, -4.0 * lofi)
        x = fx.peaking(x, 220, 1.5 * lofi, q=0.7)
    x = fx.trim_tail(x)
    peak = np.max(np.abs(x)) + 1e-12
    x = x / peak * 0.5
    if lofi > 0.15 and not is_short:
        x = fx.saturate(x, 1.0 + 0.9 * lofi)
        x = fx.wow_flutter(x, wow=0.0005 + 0.0011 * lofi, seed=seed)
    x = fx.normalize_loudness(x, song_spec.loudness)
    if lofi > 0.2 and not is_short:
        x = x + fx.vinyl_noise(x.shape[0], seed=seed) * (0.05 * lofi)
    x = fx.fast_limiter(x, ceiling_db=-1.0)
    x = fx.fade(x, fade_in=0.004 if is_short else 0.015, fade_out=0.25 if is_short else 1.4)
    return x


def encode(x: np.ndarray, ogg_path: str, quality: float = 1.0, mono: bool = False, mp3_path: str | None = None):
    os.makedirs(os.path.dirname(ogg_path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        tmp_path = tmp.name
    try:
        data = x.mean(axis=1, keepdims=True) if mono else x
        sf.write(tmp_path, data.astype(np.float32), SR, subtype="FLOAT")
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp_path, "-c:a", "libvorbis",
                        "-q:a", str(quality), "-ar", str(SR), ogg_path], check=True)
        if mp3_path:
            os.makedirs(os.path.dirname(mp3_path), exist_ok=True)
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp_path, "-c:a", "libmp3lame",
                            "-b:a", "112k", mp3_path], check=True)
    finally:
        os.unlink(tmp_path)


def render_song(song: Song, ogg_path: str, soundfont: str | None = None, quality: float = 1.0,
                mp3_path: str | None = None, is_short: bool = False, keep_dir: str | None = None) -> dict:
    soundfont = soundfont or find_soundfont()
    workdir = tempfile.mkdtemp(prefix="pfote_")
    try:
        stems = render_stems(song, workdir, soundfont)
        mixed = mix(song, stems)
        final = master(song.spec, mixed, seed=len(song.spec.id), is_short=is_short)
        encode(final, ogg_path, quality=quality, mp3_path=mp3_path)
        if keep_dir:
            os.makedirs(keep_dir, exist_ok=True)
            sf.write(os.path.join(keep_dir, os.path.basename(ogg_path).replace(".ogg", ".wav")),
                     final.astype(np.float32), SR, subtype="FLOAT")
        peak_db = 20 * np.log10(np.max(np.abs(final)) + 1e-12)
        lufs = fx.loudness(final) if final.shape[0] > SR else float("nan")
        return {"duration_ms": int(round(final.shape[0] / SR * 1000)), "peak_db": round(float(peak_db), 2),
                "lufs": round(float(lufs), 2) if np.isfinite(lufs) else None}
    finally:
        shutil.rmtree(workdir, ignore_errors=True)
