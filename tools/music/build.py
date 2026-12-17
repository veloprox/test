"""Baut alle Klänge von Pfotenhain.

    python -m tools.music.build              # alles
    python -m tools.music.build --only stunde_08,titel --preview
    python -m tools.music.build --skip-music  # nur Jingles/UI/Stimmen/Ambiente/Zug
    python -m tools.music.build --only zug    # nur die Klänge des Dampfzugs
    python -m tools.music.build --only ausklang  # nur Taktraster und Ausklänge (ohne neu zu rendern)
    python -m tools.music.build --only ambiente  # Ein-/Ausblenden, Wasser zum Orten, Unterwasser

Ausgabe:
    resourcepack/assets/pfotenhain/sounds/**.ogg
    resourcepack/klang-manifest.json  (Quelle für Pack-Builder und Plugin)
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from . import ausklang, composer, sfx
from .composer import Inst, Note, Part, Song, TrackSpec
from .render import render_song
from .soundtrack import JINGLES, TRACKS, TRACKS_BY_ID, UI_SOUNDS

ROOT = Path(__file__).resolve().parents[2]
SOUNDS = ROOT / "resourcepack" / "assets" / "pfotenhain" / "sounds"
MANIFEST = ROOT / "resourcepack" / "klang-manifest.json"
PLUGIN_MANIFEST = ROOT / "plugin" / "src" / "main" / "resources" / "klang-manifest.json"
PREVIEW = ROOT / "dist" / "vorschau"


def _ensure_theme(spec: TrackSpec):
    if spec.theme_from and spec.theme_from not in composer.THEMES:
        composer.compose(TRACKS_BY_ID[spec.theme_from])


def _render_track(args):
    track_id, preview = args
    spec = TRACKS_BY_ID[track_id]
    _ensure_theme(spec)
    t0 = time.time()
    song = composer.compose(spec)
    stats = composer.melody_stats(song)
    ogg = SOUNDS / "musik" / f"{spec.id}.ogg"
    mp3 = str(PREVIEW / "musik" / f"{spec.id}.mp3") if preview else None
    info = render_song(song, str(ogg), quality=1.0, mp3_path=mp3)
    info.update({"title": spec.title, "bpm": spec.bpm, "key": f"{spec.key} {spec.mode}",
                 "mood": spec.mood, "meter": spec.meter, "melody": stats,
                 "seconds_to_render": round(time.time() - t0, 1)})
    return spec.id, info


def _song_from_notes(sid, bpm, loudness, lofi, reverb, parts_def):
    spec = TrackSpec(id=sid, title=sid, key="C", bpm=bpm, lofi=lofi, reverb=reverb, loudness=loudness)
    parts, end = {}, 0.0
    for i, (preset, notes) in enumerate(parts_def.items()):
        if not notes:
            continue
        inst = Inst(preset, vel=70, pan=[64, 52, 78, 40, 88][i % 5])
        ns = [Note(s, d, p, v) for s, d, p, v in notes]
        end = max(end, max(x.start + x.dur for x in ns))
        role = "lead" if i == 0 else f"lead{i}"
        parts[role] = Part(role, inst, ns)
    return Song(spec, [], parts, [(0.0, bpm)], end)


def _render_jingle(args):
    jid, preview = args
    title, bpm, loud, lofi, reverb, parts_def = JINGLES[jid]
    song = _song_from_notes(jid, bpm, loud, lofi, reverb, parts_def)
    ogg = SOUNDS / "jingle" / f"{jid}.ogg"
    mp3 = str(PREVIEW / "jingle" / f"{jid}.mp3") if preview else None
    info = render_song(song, str(ogg), quality=2.0, mp3_path=mp3, is_short=True)
    info["title"] = title
    return jid, info


def _render_ui(args):
    uid, preview = args
    bpm, parts_def = UI_SOUNDS[uid]
    song = _song_from_notes(uid, bpm, -18, 0.0, 0.15, parts_def)
    ogg = SOUNDS / "ui" / f"{uid}.ogg"
    info = render_song(song, str(ogg), quality=2.0, is_short=True)
    return uid, info


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="", help="Komma-getrennte IDs (Musik/Jingles/UI, sfx, ambiente, zug, ausklang)")
    ap.add_argument("--jobs", type=int, default=max(1, (os.cpu_count() or 2) // 2))
    ap.add_argument("--preview", action="store_true", help="zusätzlich MP3-Vorschau in dist/vorschau")
    ap.add_argument("--skip-music", action="store_true")
    ap.add_argument("--skip-sfx", action="store_true")
    a = ap.parse_args(argv)
    only = {x.strip() for x in a.only.split(",") if x.strip()}

    manifest = json.loads(MANIFEST.read_text("utf-8")) if MANIFEST.exists() else {"version": 1, "sounds": {}}
    sounds = manifest.setdefault("sounds", {})

    music_ids = [t.id for t in TRACKS if (not only or t.id in only)] if not a.skip_music else []
    jingle_ids = [j for j in JINGLES if (not only or j in only)] if not a.skip_sfx else []
    ui_ids = [u for u in UI_SOUNDS if (not only or u in only)] if not a.skip_sfx else []

    t0 = time.time()
    with ProcessPoolExecutor(max_workers=a.jobs) as ex:
        for tid, info in ex.map(_render_track, [(i, a.preview) for i in music_ids]):
            sounds[f"musik.{tid}"] = {"file": f"musik/{tid}", "category": "music", "stream": True, **info}
            m = info.get("melody", {})
            print(f"  musik.{tid:<14} {info['duration_ms']/1000:6.1f}s  {info['lufs']} LUFS  "
                  f"Spitze {info['peak_db']} dB  Melodie {m.get('ratio')}  ({info['seconds_to_render']}s)", flush=True)
        for jid, info in ex.map(_render_jingle, [(i, a.preview) for i in jingle_ids]):
            sounds[f"jingle.{jid}"] = {"file": f"jingle/{jid}", "category": "record", "stream": False, **info}
            print(f"  jingle.{jid:<13} {info['duration_ms']/1000:6.1f}s", flush=True)
        for uid, info in ex.map(_render_ui, [(i, a.preview) for i in ui_ids]):
            sounds[f"ui.{uid}"] = {"file": f"ui/{uid}", "category": "master", "stream": False, **info}
            print(f"  ui.{uid:<17} {info['duration_ms']/1000:6.2f}s", flush=True)

    # Taktraster und Ausklang für die weichen Wechsel im Spiel (aus den eben geschriebenen OGGs)
    if music_ids or "ausklang" in only:
        ausklang.erzeugen(music_ids or [t.id for t in TRACKS], sounds)

    if not a.skip_sfx and (not only or "sfx" in only):
        for key, info in sfx.build_all(SOUNDS, PREVIEW if a.preview else None).items():
            sounds[key] = info
            print(f"  {key:<24} {info['duration_ms']/1000:6.2f}s", flush=True)

    # Ein-/Ausblenden, Wasser zum Orten und Unterwasser (aus den fertigen Ambiente-Schleifen)
    if not a.skip_sfx and (not only or "sfx" in only or "ambiente" in only):
        for key, info in sfx.build_ambiente_extras(SOUNDS, PREVIEW if a.preview else None).items():
            sounds[key] = info
            print(f"  {key:<24} {info['duration_ms']/1000:6.2f}s", flush=True)

    if not a.skip_sfx and (not only or "zug" in only):
        for key, info in sfx.build_zug(SOUNDS, PREVIEW if a.preview else None).items():
            sounds[key] = info
            print(f"  {key:<24} {info['duration_ms']/1000:6.2f}s", flush=True)

    manifest["sounds"] = dict(sorted(sounds.items()))
    text = json.dumps(manifest, ensure_ascii=False, indent=2)
    MANIFEST.write_text(text + "\n", "utf-8")
    PLUGIN_MANIFEST.parent.mkdir(parents=True, exist_ok=True)
    PLUGIN_MANIFEST.write_text(text + "\n", "utf-8")
    print(f"Fertig in {time.time() - t0:.0f}s – {len(sounds)} Klänge im Manifest.")


if __name__ == "__main__":
    sys.exit(main())
