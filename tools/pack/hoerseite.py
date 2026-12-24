"""Baut die Hörseite: eine statische Webseite mit dem ganzen Soundtrack und der Dialogbox zum Ausprobieren.

    python -m tools.pack.hoerseite            # schreibt dist/hoerseite/

Voraussetzung: Klänge (python -m tools.music.build) und Pakete (python -m tools.pack.build) sind gebaut.
Die Seite braucht keinen Server-Code. Öffnen geht über einen beliebigen statischen Webserver, z. B.

    python -m http.server -d dist/hoerseite 8000

Inhalt:
    index.html            Seite (Vorlage: tools/pack/hoerseite.html, Daten werden eingesetzt)
    musik/ jingle/ ambiente/   MP3 (96 kbit/s)
    stimme/<stimme>.wav   alle 16 Silben einer Brabbelstimme hintereinander (Sprite)
    bilder/               Figuren, Icons und die Dialogbox-Grafik aus dem Ressourcenpaket
"""
from __future__ import annotations

import json
import re
import shutil
import subprocess
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
import soundfile as sf
import yaml
from PIL import Image

from tools.music.soundtrack import TRACKS

from . import hud, icons
from .setzer import Composer, kraeftig, namensfarbe
from .vorschau import LAYOUT

ROOT = Path(__file__).resolve().parents[2]
SOUNDS = ROOT / "resourcepack" / "assets" / "pfotenhain" / "sounds"
RES = ROOT / "plugin" / "src" / "main" / "resources"
TEMPLATE = Path(__file__).resolve().parent / "hoerseite.html"
OUT = ROOT / "dist" / "hoerseite"
BITRATE = "96k"
SPIELER = "Nova"  # Beispielname in den Dialogen der Seite

TON = {"C": "C", "C#": "Cis", "Db": "Des", "D": "D", "D#": "Dis", "Eb": "Es", "E": "E", "F": "F",
       "F#": "Fis", "Gb": "Ges", "G": "G", "G#": "Gis", "Ab": "As", "A": "A", "A#": "Ais", "Bb": "B", "B": "H"}
MODUS = {"lydian": "lydisch", "dorian": "dorisch", "mixolydian": "mixolydisch", "phrygian": "phrygisch"}
INSTRUMENT = {
    "music_box": "Spieluhr", "celesta": "Celesta", "tine_ep": "E-Piano", "vibraphone": "Vibraphon",
    "kalimba": "Kalimba", "flute": "Flöte", "mellow_grand": "sanftes Klavier", "grand": "Klavier",
    "bright_grand": "Klavier", "clarinet": "Klarinette", "harmonica": "Mundharmonika",
    "jazz_guitar": "Jazzgitarre", "marimba": "Marimba", "nylon_guitar": "Konzertgitarre", "oboe": "Oboe",
    "pan_flute": "Panflöte", "recorder": "Blockflöte", "steel_drums": "Steel Drums", "whistle": "Pfeifen",
    "bassoon": "Fagott", "cello": "Cello", "french_horn": "Horn", "glockenspiel": "Glockenspiel",
    "mandolin": "Mandoline", "strings_slow": "Streicher", "strings": "Streicher",
    "trumpet_mute": "gedämpfte Trompete", "xylophone": "Xylophon", "harp": "Harfe", "pizzicato": "Pizzicato",
    "steel_guitar": "Gitarre", "ukulele": "Ukulele", "alto_sax": "Altsaxofon", "clean_guitar": "E-Gitarre",
    "synth_strings": "Synthie-Streicher", "fm_ep": "E-Piano",
}

# Stücke außerhalb der Stundenuhr: (id, wann es im Spiel läuft, Icon)
EXTRA = [
    ("titel", "Hauptthema, Rowans kleines Lied", "stern"),
    ("ankunft", "die ersten Minuten nach dem allerersten Besuch", "herz"),
    ("regen_tag", "bei Regen von 6 bis 19 Uhr", "regen"),
    ("regen_nacht", "bei Regen von 19 bis 6 Uhr", "mond"),
    ("schnee", "wenn es schneit", "schnee"),
    ("rathaus", "drinnen bei Mira, zwischen Akten und Teetassen", "stempel"),
    ("laden", "beim Stöbern zwischen den Regalen", "eichel"),
    ("museum", "bei Dr. Tamsin, zwischen den Vitrinen", "muschel"),
    ("lindengasse", "draußen vor den Läden, unter den Linden", "blatt"),
    ("lagerfeuer", "am Lagerfeuer, samstagabends bei Rowans Konzert", "note"),
    ("wolkeninsel", "auf den Inselwelten, nach Gretas Ballonfahrt", "wolke"),
    ("club_glitzerkugel", "Disco für den Club, im Wechsel mit den anderen beiden", "stern"),
    ("club_mondscheintanz", "Disco für den Club, im Wechsel mit den anderen beiden", "mond"),
    ("club_sternenfunk", "Disco für den Club, im Wechsel mit den anderen beiden", "note"),
]
JINGLES = [
    ("stunde", "Stundenglocke", "uhr"), ("neuer_tag", "Ein neuer Tag", "sonne"),
    ("willkommen", "Willkommen daheim", "blume"), ("fang", "Gefangen!", "fisch"),
    ("gegenstand", "Etwas gefunden", "stern"), ("museum", "Spende ans Museum", "muschel"),
    ("brief", "Post ist da", "brief"), ("erfolg", "Geschafft!", "stempel"),
    ("schade", "Entwischt …", "kaefer"), ("geburtstag", "Alles Gute!", "geschenk"),
    ("ausbau", "Das Haus wächst!", "haus"),
]
AMBIENTE = [
    ("voegel_morgen", "Vögel am Morgen", "sonne"), ("voegel_tag", "Vögel am Tag", "blatt"),
    ("abend", "Abend", "blume"), ("grillen", "Grillen", "mond"), ("regen", "Regen", "regen"),
    ("wind", "Wind", "wolke"), ("meer", "Meer", "muschel"), ("fluss", "Fluss", "fisch"), ("kamin", "Kamin", "haus"),
]
ROLLE = {
    "mira": "Rathaus und Begrüßung, verliert ständig Akten",
    "kiko": "führt den Laden mit seiner Schwester",
    "momo": "sortiert die Regale nach Farben",
    "otto": "Post, sammelt alles, was glänzt",
    "rowan": "Barde am Lagerfeuer",
    "juniper": "Gärtnerei, spricht sehr langsam",
    "bruno": "Handwerker, baut fast alles",
    "tamsin": "Museum, hat Angst vor Käfern",
    "sasha": "Mode und Muster",
    "penny": "Bank, hortet Sonnenblumenkerne",
    "wilma": "Honighandel am Sonntag",
    "greta": "Heißluftballon zur Wolkeninsel",
    "zara": "reisende Händlerin für fast echte Schätze",
    "elio": "Café Gemächlich, hat nie Eile",
    "lux": "legt im Sternenkeller auf, freitags und samstags",
}
def ton(spec) -> str:
    key = TON.get(spec.key, spec.key)
    if spec.mode in ("minor", "aeolian"):
        return f"{key.lower()}-Moll"
    if spec.mode in MODUS:
        return f"{key} {MODUS[spec.mode]}"
    return f"{key}-Dur"


def besetzung(spec) -> str:
    names: list[str] = []
    for slot in ("melody", "melody_alt", "counter", "comp"):
        inst = getattr(spec, slot, None)
        if inst is None:
            continue
        name = INSTRUMENT.get(inst.preset)
        if name and name not in names:
            names.append(name)
    names = names[:3]
    if spec.drums is not None and spec.drums.preset == "kit_brush":
        names.append("Besen")
    return names[0] if len(names) == 1 else ", ".join(names[:-1]) + " und " + names[-1]


def dauer(path: Path) -> float:
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(path)],
                         check=True, capture_output=True, text=True).stdout
    return round(float(out.strip()), 2)


def mp3(src: Path, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(src), "-codec:a", "libmp3lame", "-b:a", BITRATE,
                    "-ar", "44100", str(dst)], check=True)


def audio(out: Path) -> dict[str, float]:
    jobs = [(SOUNDS / "musik" / f"{t.id}.ogg", out / "musik" / f"{t.id}.mp3") for t in TRACKS]
    jobs += [(SOUNDS / "jingle" / f"{j}.ogg", out / "jingle" / f"{j}.mp3") for j, _, _ in JINGLES]
    jobs += [(SOUNDS / "ambiente" / f"{a}.ogg", out / "ambiente" / f"{a}.mp3") for a, _, _ in AMBIENTE]
    for src, _ in jobs:
        if not src.exists():
            raise SystemExit(f"Fehlt: {src.relative_to(ROOT)} (erst python -m tools.music.build)")
    with ThreadPoolExecutor() as pool:
        list(pool.map(lambda j: mp3(*j), jobs))
    return {f"{d.parent.name}/{d.stem}": dauer(d) for _, d in jobs}


def stimmen(out: Path) -> dict[str, list[list[float]]]:
    """Je Stimme ein WAV mit allen Silben, dazwischen 60 ms Stille. Rückgabe: Start und Länge je Silbe."""
    gap = 0.06
    sprites = {}
    (out / "stimme").mkdir(parents=True, exist_ok=True)
    for voice in ("piepsig", "hell", "mittel", "tief", "rau"):
        parts, spans, t, rate = [], [], 0.0, None
        for i in range(16):
            data, sr = sf.read(SOUNDS / "stimme" / f"{voice}_{i}.ogg", dtype="float32", always_2d=True)
            rate = rate or sr
            mono = data.mean(axis=1)
            spans.append([round(t, 4), round(len(mono) / sr, 4)])
            parts += [mono, np.zeros(int(gap * sr), dtype=np.float32)]
            t += len(mono) / sr + gap
        sf.write(out / "stimme" / f"{voice}.wav", np.concatenate(parts), rate, subtype="PCM_16")
        sprites[voice] = spans
    return sprites


def bilder(out: Path, npcs: dict, icon_names: set[str]) -> None:
    (out / "bilder" / "figur").mkdir(parents=True, exist_ok=True)
    (out / "bilder" / "icon").mkdir(parents=True, exist_ok=True)
    (out / "bilder" / "blase").mkdir(parents=True, exist_ok=True)
    for nid, n in npcs.items():
        shutil.copy(ROOT / "docs" / "bilder" / f"{nid}.png", out / "bilder" / "figur" / f"{nid}.png")
        blase(n["farbe"]).save(out / "bilder" / "blase" / f"{nid}.png", optimize=True)
    for name in sorted(icon_names):
        icons.render_icon(name, 9.0, 4).save(out / "bilder" / "icon" / f"{name}.png")


def blase(farbe: str) -> Image.Image:
    """Die leere Sprechblase aus dem Paket, der Streifen in der Farbe der Figur (vier Texel je GUI-Pixel)."""
    hinten, vorn = hud.blase_hinten(), hud.blase_vorn()
    oben = min(hinten.y0, vorn.y0)
    unten = max(b.y0 + b.bild.height / b.d for b in (hinten, vorn))
    bild = Image.new("RGBA", (vorn.bild.width, round((unten - oben) * vorn.d)))
    r, g, b = (int(farbe[i:i + 2], 16) for i in (1, 3, 5))
    kanaele = hinten.bild.split()
    bunt = Image.merge("RGBA", [k.point(lambda v, f=f: v * f // 255) for k, f in zip(kanaele, (r, g, b))] + [kanaele[3]])
    bild.alpha_composite(bunt, (0, round((hinten.y0 - oben) * hinten.d)))
    bild.alpha_composite(vorn.bild, (0, round((vorn.y0 - oben) * vorn.d)))
    return bild


def dialoge(npcs: dict, layout: dict) -> dict[str, list[list[str]]]:
    """Erste Begegnung jeder Figur, umgebrochen wie im Spiel (3 Zeilen pro Bildschirm)."""
    alle: dict = {}
    for f in sorted((RES / "dialoge").glob("*.yml")):
        alle.update(yaml.safe_load(f.read_text("utf-8")))
    comp = Composer(layout)
    icon_chars = layout["icons"]
    out = {}

    for nid, n in npcs.items():
        def fill(m: re.Match) -> str:
            k = m.group(1)
            if k == "spieler":
                return SPIELER
            if k == "stadt":
                return "Pfotenhain"
            if k == "npc":
                return n["name"]
            if k in icon_chars:
                return icon_chars[k]
            raise KeyError(k)

        did = n.get("erstes-treffen") or f"{nid}.kennenlernen"
        screens = []
        for page in alle[did]["seiten"][:3]:
            text = page if isinstance(page, str) else page.get("text", "")
            try:
                text = re.sub(r"\{([a-z_]+)\}", fill, text)
            except KeyError:
                continue
            lines = comp.wrap(text)
            screens += [lines[i:i + 3] for i in range(0, len(lines), 3)]
        out[nid] = screens
    return out


def main() -> None:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    layout = json.loads(LAYOUT.read_text("utf-8"))
    npcs = yaml.safe_load((RES / "npcs.yml").read_text("utf-8"))
    print("Kodiere Musik, Jingles und Ambiente …")
    laengen = audio(OUT)
    sprites = stimmen(OUT)
    screens = dialoge(npcs, layout)

    by_id = {t.id: t for t in TRACKS}
    def track(t, **extra):
        return {"id": t.id, "titel": t.title, "dauer": laengen[f"musik/{t.id}"], "ton": ton(t), "bpm": t.bpm,
                "takt": t.meter, "mood": t.mood, "inst": besetzung(t), **extra}

    stunden = [track(by_id[f"stunde_{h:02d}"], h=h) for h in range(24)]
    extra = [track(by_id[i], wo=wo, icon=ic) for i, wo, ic in EXTRA]
    jingles = [{"id": j, "titel": t, "icon": ic, "dauer": laengen[f"jingle/{j}"]} for j, t, ic in JINGLES]
    ambiente = [{"id": a, "titel": t, "icon": ic} for a, t, ic in AMBIENTE]
    figuren = [{"id": nid, "name": n["name"], "art": n["art"], "rolle": ROLLE.get(nid, ""), "farbe": n["farbe"],
                "schrift": namensfarbe(n["farbe"]), "pfeil": kraeftig(n["farbe"]),
                "stimme": n.get("stimme", "mittel"), "pitch": n.get("tonhoehe", 1.0), "tempo": n.get("tempo", 1.0),
                "screens": screens[nid]} for nid, n in npcs.items()]
    icon_by_char = {ch: name for name, ch in layout["icons"].items()}
    used = {e["icon"] for e in extra + jingles + ambiente} | set(icon_by_char.values())
    bilder(OUT, npcs, used)

    data = {"stunden": stunden, "extra": extra, "jingles": jingles, "ambiente": ambiente, "figuren": figuren,
            "icons": icon_by_char, "stimmen": sprites, "spieler": SPIELER}
    blob = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
    html = TEMPLATE.read_text("utf-8").replace("/*DATA*/null", blob)
    (OUT / "index.html").write_text(html, "utf-8")

    total = sum(f.stat().st_size for f in OUT.rglob("*") if f.is_file())
    count = sum(1 for f in OUT.rglob("*") if f.is_file())
    print(f"Hörseite geschrieben: {OUT.relative_to(ROOT)} ({count} Dateien, {total / 1e6:.1f} MB)")


if __name__ == "__main__":
    main()
