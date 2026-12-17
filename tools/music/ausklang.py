"""Taktraster und Ausklang jedes Stücks, damit die Musik im Spiel weich wechselt.

Betritt jemand einen Ort mit eigener Musik, wechselt der Musik-Director auf der nächsten
Taktgrenze: Er stoppt das Stück und spielt dessen Ausklang, den gehaltenen Schlussakkord aus dem
letzten Takt, der von selbst verklingt. Dafür stehen im Klang-Manifest die Taktanfänge jedes
Stücks in Millisekunden (`takte_ms`) und je Stück ein Klang `ausklang.<id>`. Dessen `weiter_ms`
sagt, wann der Akkord so weit verklungen ist, dass das nächste Stück beginnen kann.

Die Taktzeiten rechnet der Komponist aus derselben TrackSpec wie beim Rendern (er ist
deterministisch); der Ausklang wird aus dem fertigen OGG geschnitten. Neu gerendert wird nichts.

    python -m tools.music.ausklang                 # alle Stücke
    python -m tools.music.ausklang --only laden    # nur einzelne
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

from . import composer
from .render import SR, encode
from .soundtrack import TRACKS, TRACKS_BY_ID

ROOT = Path(__file__).resolve().parents[2]
SOUNDS = ROOT / "resourcepack" / "assets" / "pfotenhain" / "sounds"
MANIFEST = ROOT / "resourcepack" / "klang-manifest.json"
PLUGIN_MANIFEST = ROOT / "plugin" / "src" / "main" / "resources" / "klang-manifest.json"

VORLAUF = 0.025      # so früh vor dem Schlusstakt beginnt der Schnitt (Anschläge kommen leicht früher)
EINBLENDEN = 0.02    # sanfter Einstieg gegen Knacken
LEISE_DB = 20.0      # so weit unter seinem Höchstwert darf das nächste Stück den Akkord überdecken


def sekunde(song: composer.Song, beat: float) -> float:
    """Zeit eines Schlags in Sekunden, mit der Tempokarte (Ritardando am Schluss)."""
    t, b0, bpm = 0.0, 0.0, song.tempo_map[0][1]
    for b, neu in song.tempo_map[1:]:
        if b >= beat:
            break
        t += (b - b0) * 60.0 / bpm
        b0, bpm = b, neu
    return t + (beat - b0) * 60.0 / bpm


def taktzeiten_ms(song: composer.Song) -> list[int]:
    """Anfang jedes Takts in Millisekunden ab dem Start des Stücks."""
    return [int(round(sekunde(song, bar.start) * 1000)) for bar in song.bars]


def komponieren(track_id: str) -> composer.Song:
    spec = TRACKS_BY_ID[track_id]
    if spec.theme_from and spec.theme_from not in composer.THEMES:
        composer.compose(TRACKS_BY_ID[spec.theme_from])
    return composer.compose(spec)


def ausklang(audio: np.ndarray, takte_ms: list[int]) -> np.ndarray:
    """Der letzte Takt bis zum Ende: der Schlussakkord, der mit Hall verklingt."""
    start = max(0, int((takte_ms[-1] / 1000.0 - VORLAUF) * SR))
    x = audio[start:].copy()
    n = min(len(x), int(EINBLENDEN * SR))
    x[:n] *= (np.sin(np.linspace(0, np.pi / 2, n)) ** 2)[:, None]
    return x


def weiter_ms(x: np.ndarray) -> int:
    """Ab wann der Schlussakkord leise genug ist, dass das nächste Stück beginnen kann (in ms)."""
    fen = int(0.05 * SR)
    n = len(x) // fen
    if n < 2:
        return int(round(len(x) / SR * 1000))
    mono = x[: n * fen].mean(axis=1).reshape(n, fen)
    db = 20 * np.log10(np.sqrt((mono ** 2).mean(axis=1)) + 1e-9)
    db -= db.max()
    spitze = int(np.argmax(db))
    for k in range(spitze, n):
        if (db[k:k + 4] < -LEISE_DB).all():
            return max(1200, k * 50)
    return int(round(len(x) / SR * 1000))


def erzeugen(ids, sounds: dict) -> None:
    """Schreibt ausklang/<id>.ogg und ergänzt das Manifest (takte_ms, ausklang.<id>)."""
    for tid in ids:
        eintrag = sounds.get(f"musik.{tid}")
        datei = SOUNDS / "musik" / f"{tid}.ogg"
        if eintrag is None or not datei.exists():
            continue
        song = komponieren(tid)
        takte = taktzeiten_ms(song)
        audio, sr = sf.read(str(datei), dtype="float64", always_2d=True)
        if sr != SR:
            raise ValueError(f"{datei}: {sr} Hz statt {SR} Hz")
        if takte[-1] >= len(audio) / sr * 1000:
            raise ValueError(f"{tid}: Taktraster passt nicht zum OGG (neu rendern?)")
        eintrag["takte_ms"] = takte
        x = ausklang(audio, takte)
        encode(x, str(SOUNDS / "ausklang" / f"{tid}.ogg"), quality=1.0)
        sounds[f"ausklang.{tid}"] = {"file": f"ausklang/{tid}", "category": "music", "stream": False,
                                     "duration_ms": int(round(len(x) / SR * 1000)),
                                     "weiter_ms": weiter_ms(x),
                                     "title": f"Ausklang: {eintrag.get('title', tid)}"}
        print(f"  ausklang.{tid:<14} {len(x) / SR:5.2f}s  weiter nach {sounds[f'ausklang.{tid}']['weiter_ms'] / 1000:4.2f}s"
              f"  {len(takte)} Takte", flush=True)


def speichern(manifest: dict) -> None:
    manifest["sounds"] = dict(sorted(manifest["sounds"].items()))
    text = json.dumps(manifest, ensure_ascii=False, indent=2) + "\n"
    MANIFEST.write_text(text, "utf-8")
    PLUGIN_MANIFEST.write_text(text, "utf-8")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="", help="Komma-getrennte Stück-IDs")
    a = ap.parse_args(argv)
    only = {x.strip() for x in a.only.split(",") if x.strip()}
    manifest = json.loads(MANIFEST.read_text("utf-8"))
    erzeugen([t.id for t in TRACKS if not only or t.id in only], manifest["sounds"])
    speichern(manifest)


if __name__ == "__main__":
    sys.exit(main())
