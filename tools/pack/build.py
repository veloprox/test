"""Baut alle Pakete von Pfotenhain aus einer Quelle.

    python -m tools.pack.build                 # Java- und Bedrock-Pack, Datapack, Dialog-HUD
    python -m tools.pack.build --vanilla-hud   # Herzen/Hunger/Rüstung nicht ausblenden
    python -m tools.pack.build --vanilla-menues  # Truhen- und Inventarmenü von Minecraft behalten
    python -m tools.pack.build --vanilla-schrift  # Menüs, Chat und Schilder in der Schrift von Minecraft

Voraussetzung: die Klänge wurden mit `python -m tools.music.build` erzeugt
(resourcepack/klang-manifest.json). Python-Pakete: siehe docs/ENTWICKLUNG.md.

Ausgabe:
    resourcepack/                      Java-Pack (Quelle, eingecheckt)
    dist/Pfotenhain-Java.zip           Java-Pack zum Ausliefern (+ .sha1)
    dist/Pfotenhain-Bedrock.mcpack     Bedrock-Pack für Geyser (packs/-Ordner)
    dist/geyser/pfotenhain_items.json  Geyser-Zuordnung der Gegenstände, Möbel und Accessoires (custom_mappings/-Ordner)
    dist/geyser/pfotenhain_moebel.json Geyser-Zuordnung der Möbelblöcke für Bedrock (custom_mappings/-Ordner)
    dist/geyser/pfotenhain_tapeten.json Geyser-Zuordnung der Tapeten und Böden (custom_mappings/-Ordner)
    plugin/src/main/resources/moebel-modelle.json  Zellen, Sitze, Licht und Bedrock-Träger der Möbel
    plugin/src/main/resources/zug-modelle.json     Teile, Achsen und Fahrt des Dampfzugs (tools/pack/zug.py)
    plugin/src/main/resources/kreatur-modelle.json Maße, Blickrichtung und Fassungen der 3D-Tiere (tools/pack/kreaturen.py)
    plugin/src/main/resources/datapack Datapack (wird vom Plugin beim Start registriert)
    plugin/src/main/resources/hud-layout.json
    plugin/src/main/resources/portraets/  Porträts der Nachbarn für Sashas Atelier (Kartenbilder)
"""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import subprocess
import uuid
import zipfile
from pathlib import Path

from PIL import Image

from . import (accessoires, bewohner_skins, discokugel, gesichter, hud, items, laterne, menues, moebel, packbild, portraets,
               skins, tapeten, zug)

ROOT = Path(__file__).resolve().parents[2]
RP = ROOT / "resourcepack"
ASSETS = RP / "assets"
MANIFEST = RP / "klang-manifest.json"
PLUGIN_RES = ROOT / "plugin" / "src" / "main" / "resources"
DATAPACK = PLUGIN_RES / "datapack"
DIST = ROOT / "dist"
VANILLA_MUSIC = Path(__file__).resolve().parent / "vendor" / "vanilla-music-events-26.3.json"

NS = "pfotenhain"


def plugin_version() -> tuple[int, int, int]:
    """pluginVersion aus gradle.properties, z. B. "0.6.0-SNAPSHOT" → (0, 6, 0)."""
    for zeile in (ROOT / "gradle.properties").read_text("utf-8").splitlines():
        if zeile.strip().startswith("pluginVersion="):
            zahlen = zeile.split("=", 1)[1].strip().split("-")[0].split(".")
            if len(zahlen) == 3 and all(z.isdigit() for z in zahlen):
                return int(zahlen[0]), int(zahlen[1]), int(zahlen[2])
    return 0, 2, 0


# Die Version des Bedrock-Pakets steigt mit jeder Plugin-Version, damit Bedrock-Clients ein
# geändertes Paket nicht aus ihrem Zwischenspeicher nehmen (die UUIDs bleiben gleich).
VERSION = plugin_version()
# Paper 26.3 = Ressourcenformat 97.1 / Datenformat 121; 26.4 (RC) = 104 / 129
RESOURCE_FORMAT = {"min_format": [97, 1], "max_format": 104}
DATA_FORMAT = {"min_format": [121, 0], "max_format": 129}

# Die Beschreibung folgt der Sprache des Clients (lang/ im Paket), sonst ist sie englisch
DESCRIPTION = [{"text": "Pfotenhain", "color": "#e07b39", "bold": True},
               {"translate": f"{NS}.paket", "fallback": " – cozy town life", "color": "#7a5236"}]

# Java-Kategorien aus dem Manifest → Bedrock-Kategorien
BEDROCK_CATEGORY = {"music": "music", "record": "record", "master": "ui", "ambient": "ambient",
                    "neutral": "neutral", "voice": "neutral", "weather": "weather", "block": "block",
                    "player": "player"}

# Texte im Paket: Untertitel der Klänge und die Beschreibung in der Paketliste
SPRACHEN = {
    "de_de": {"stimme": "Jemand plappert", "jingle": "Melodie erklingt", "paket": " – gemütliches Stadtleben"},
    "en_us": {"stimme": "Someone babbles", "jingle": "Jingle plays", "paket": " – cozy town life"},
}


# ---- Hilfen -----------------------------------------------------------------------------------
def dump(path: Path, obj, ascii_only=False):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=ascii_only, indent=2) + "\n", "utf-8")


def load_manifest() -> dict:
    if not MANIFEST.exists():
        raise SystemExit("klang-manifest.json fehlt – zuerst `python -m tools.music.build` ausführen.")
    return json.loads(MANIFEST.read_text("utf-8"))["sounds"]


def make_silence(path: Path):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        return
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=mono",
                    "-t", "0.1", "-c:a", "libvorbis", "-q:a", "0", str(path)], check=True)


# ---- Java: Sounds ----------------------------------------------------------------------------
def java_sounds(manifest: dict):
    events = {}
    voices: dict[str, list[str]] = {}
    for key, info in manifest.items():
        entry = {"sounds": [{"name": f"{NS}:{info['file']}", "stream": bool(info.get("stream"))}]}
        if info.get("attenuation"):  # Mono-Klang zum Orten: so weit (Blöcke) ist er zu hören
            entry["sounds"][0]["attenuation_distance"] = int(info["attenuation"])
        if key.startswith("stimme."):
            entry["subtitle"] = f"subtitles.{NS}.stimme"
            voices.setdefault(key.split(".")[1], []).append(f"{NS}:{info['file']}")
        events[key] = entry
    for voice, files in sorted(voices.items()):
        events[f"stimme.{voice}"] = {"subtitle": f"subtitles.{NS}.stimme",
                                     "sounds": [{"name": f, "stream": False} for f in files]}
    events["stille"] = {"sounds": [{"name": f"{NS}:stille", "stream": False}]}
    dump(ASSETS / NS / "sounds.json", dict(sorted(events.items())))
    make_silence(ASSETS / NS / "sounds" / "stille.ogg")
    return events


# Eigene, leise Unterwasser-Klänge statt der lauten aus dem Spiel (nur Java; Dateien aus tools/music/sfx.py)
UNTERWASSER = {
    "ambient.underwater.enter": ["unterwasser/ein"],
    "ambient.underwater.exit": ["unterwasser/aus"],
    "ambient.underwater.loop": ["unterwasser/schleife"],
    "ambient.underwater.loop.additions": [f"unterwasser/blubb_{i}" for i in range(4)],
    "ambient.underwater.loop.additions.rare": ["stille"],
    "ambient.underwater.loop.additions.ultra_rare": ["stille"],
}


def silence_vanilla_music() -> list[str]:
    """Ersetzt die Vanilla-Hintergrundmusik durch Stille (Menü- und Abspannmusik bleiben) und die
    Unterwasser-Geräusche durch eigene, leise."""
    vanilla = json.loads(VANILLA_MUSIC.read_text("utf-8"))  # Liste der music.*-Events aus 26.3
    keep = {"music.menu", "music.credits"}
    silenced = sorted(k for k in vanilla if k not in keep)
    events = {k: {"replace": True, "sounds": [{"name": f"{NS}:stille", "stream": False}]} for k in silenced}
    for k, dateien in UNTERWASSER.items():
        for d in dateien:
            if not (ASSETS / NS / "sounds" / f"{d}.ogg").exists():
                raise SystemExit(f"{d}.ogg fehlt – zuerst `python -m tools.music.build --only ambiente`.")
        events[k] = {"replace": True, "sounds": [{"name": f"{NS}:{d}", "stream": d == "unterwasser/schleife"}
                                                  for d in dateien]}
    dump(ASSETS / "minecraft" / "sounds.json", dict(sorted(events.items())))
    return silenced


def java_lang():
    for lang, t in SPRACHEN.items():
        dump(ASSETS / NS / "lang" / f"{lang}.json", {
            f"subtitles.{NS}.stimme": t["stimme"],
            f"subtitles.{NS}.jingle": t["jingle"],
            f"{NS}.paket": t["paket"],
        })


# ---- Java: gemütliches HUD -------------------------------------------------------------------
HEART_KINDS = ["container", "full", "half", "hardcore_full", "hardcore_half", "poisoned_full", "poisoned_half",
               "poisoned_hardcore_full", "poisoned_hardcore_half", "withered_full", "withered_half",
               "withered_hardcore_full", "withered_hardcore_half", "absorbing_full", "absorbing_half",
               "absorbing_hardcore_full", "absorbing_hardcore_half", "frozen_full", "frozen_half",
               "frozen_hardcore_full", "frozen_hardcore_half", "container_hardcore"]
HUD_SPRITES = ([f"hud/heart/{k}" for k in HEART_KINDS] + [f"hud/heart/{k}_blinking" for k in HEART_KINDS]
               + ["hud/food_empty", "hud/food_half", "hud/food_full", "hud/food_empty_hunger",
                  "hud/food_half_hunger", "hud/food_full_hunger", "hud/armor_empty", "hud/armor_half",
                  "hud/armor_full"])


def cozy_hud(enabled: bool):
    base = ASSETS / "minecraft" / "textures" / "gui" / "sprites"
    if not enabled:
        if (base / "hud").exists():
            shutil.rmtree(base / "hud")
        return 0
    blank = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    for sprite in HUD_SPRITES:
        p = base / f"{sprite}.png"
        p.parent.mkdir(parents=True, exist_ok=True)
        blank.save(p)
    return len(HUD_SPRITES)


# Laub für fallende Bäume (Plugin: natur/FaellService). Block-Anzeigen zeigen Laub, dessen Farbe vom
# Biom kommt, immer im Standard-Grün. Als Gegenstand mit Farbe (dyed_color) zeichnet das Paket denselben
# Laubblock in der Farbe der Jahreszeit; Birke, Fichte, Kirsche und Azalee brauchen das nicht.
GEFAERBTES_LAUB = ["oak", "jungle", "acacia", "dark_oak", "mangrove"]


def laub_modelle() -> int:
    for typ in GEFAERBTES_LAUB:
        dump(ASSETS / "pfotenhain" / "items" / "laub" / f"{typ}.json", {
            "model": {"type": "minecraft:model", "model": f"minecraft:block/{typ}_leaves",
                      # 0xFF48B518: das Standard-Grün, falls die Farbe fehlt
                      "tints": [{"type": "minecraft:dye", "default": -12012264}]}})
    return len(GEFAERBTES_LAUB)


def unsichtbare_grenze():
    """Die Weltgrenze um jede Stadt bleibt fest, aber unsichtbar: keine blaue Wand am Stadtrand."""
    p = ASSETS / "minecraft" / "textures" / "misc" / "forcefield.png"
    p.parent.mkdir(parents=True, exist_ok=True)
    Image.new("RGBA", (16, 16), (0, 0, 0, 0)).save(p)


def durchsichtige_bossbar():
    """Weiße Bossbars ohne Leiste: Das HUD-Brettchen (der Titel einer weißen Bossbar) steht für sich."""
    base = ASSETS / "minecraft" / "textures" / "gui" / "sprites" / "boss_bar"
    base.mkdir(parents=True, exist_ok=True)
    leer = Image.new("RGBA", (182, 5), (0, 0, 0, 0))
    for name in ("white_background", "white_progress"):
        leer.save(base / f"{name}.png")


# ---- Icons -----------------------------------------------------------------------------------
def pack_icon(size: int) -> Image.Image:
    """Das Packbild: Haus und Baum auf dem Hügel in Pixel-Art (tools/pack/packbild.py)."""
    return packbild.bild(size)


# ---- Bedrock ---------------------------------------------------------------------------------
BEDROCK_MUSIC_KEYS = ["game", "creative", "nether", "end", "endboss", "credits", "water",
                      "basalt_deltas", "crimson_forest", "nether_wastes", "soulsand_valley", "warped_forest",
                      "bamboo_jungle", "cherry_grove", "deep_dark", "desert", "dripstone_caves", "flower_forest",
                      "forest", "frozen_peaks", "grove", "jagged_peaks", "jungle", "lush_caves", "meadow",
                      "old_growth_taiga", "snowy_slopes", "sparse_jungle", "stony_peaks", "swamp",
                      "mangrove_swamp", "badlands", "pale_garden", "sulfur_caves"]


def nur_java(key: str, info: dict) -> bool:
    """Klänge, die Bedrock nie hört: Wasser zum Orten (Klanganker gibt es nur auf Java) und der
    Ersatz für die Unterwasser-Geräusche."""
    return bool(info.get("attenuation")) or key.startswith("unterwasser.")


def bedrock_pack(manifest: dict, silenced_java: list[str]) -> Path:
    out = DIST / "bedrock"
    if out.exists():
        shutil.rmtree(out)
    (out / "sounds" / NS).mkdir(parents=True)
    defs = {}
    for key, info in manifest.items():
        if nur_java(key, info):
            continue
        src = ASSETS / NS / "sounds" / f"{info['file']}.ogg"
        dst = out / "sounds" / NS / f"{info['file']}.ogg"
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)
        cat = BEDROCK_CATEGORY.get(info.get("category", "master"), "ui")
        entry = {"category": cat, "sounds": [{"name": f"sounds/{NS}/{info['file']}",
                                              "stream": bool(info.get("stream")),
                                              "load_on_low_memory": True}]}
        if key.startswith("stimme."):
            entry["max_distance"] = 24.0
        elif info.get("attenuation"):
            entry["max_distance"] = float(info["attenuation"])
        else:
            entry["min_distance"] = 512.0
            entry["max_distance"] = 1024.0
        # Geyser reicht eigene Sounds je nach Version mit oder ohne Namespace weiter
        defs[f"{NS}:{key}"] = entry
        defs[key] = entry
    shutil.copy2(ASSETS / NS / "sounds" / "stille.ogg", out / "sounds" / NS / "stille.ogg")
    silent = {"category": "music", "sounds": [{"name": f"sounds/{NS}/stille", "stream": False}]}
    defs[f"{NS}.stille"] = silent
    bedrock_events = set()
    for k in silenced_java:
        bedrock_events.add(k)
        if k.startswith("music.nether."):
            bedrock_events.add("music.game." + k.split(".")[-1])
    bedrock_events |= {"music.game", "music.game.creative", "music.game.nether", "music.game.end",
                       "music.game.endboss", "music.game.water", "music.game.crimson_forest",
                       "music.game.soulsand_valley", "music.game.basalt_deltas", "music.game.warped_forest",
                       "music.game.nether_wastes"}
    for ev in sorted(bedrock_events):
        defs.setdefault(ev, silent)
    dump(out / "sounds" / "sound_definitions.json", {"format_version": "1.14.0", "sound_definitions": defs})
    dump(out / "sounds" / "music_definitions.json",
         {k: {"event_name": f"{NS}.stille", "min_delay": 99999, "max_delay": 99999} for k in BEDROCK_MUSIC_KEYS})
    ns_uuid = uuid.uuid5(uuid.NAMESPACE_URL, "https://pfotenhain.invalid/bedrock")
    dump(out / "manifest.json", {
        "format_version": 2,
        "header": {"name": "Pfotenhain", "description": "Cozy town life / Gemütliches Stadtleben",
                   "uuid": str(uuid.uuid5(ns_uuid, "header")), "version": list(VERSION),
                   "min_engine_version": [1, 21, 0]},
        "modules": [{"type": "resources", "uuid": str(uuid.uuid5(ns_uuid, "resources")),
                     "version": list(VERSION)}],
    })
    pack_icon(256).save(out / "pack_icon.png")
    return out


# ---- Datapack --------------------------------------------------------------------------------
EMPTY_SPAWNS = {"argument": {"spawn_costs": {}, "spawns_by_category": {
    c: [] for c in ("ambient", "axolotls", "creature", "misc", "monster", "underground_water_creature",
                    "water_ambient", "water_creature")}}, "modifier": "overlay"}

# Name: (Temperatur, Niederschlag, Himmel, Wasser, Wassernebel, Gras, Laub, trockenes Laub)
# Das Gras bleibt in jeder Jahreszeit sattgrün (seit 1.1): im Herbst goldgrün, im Winter kühl, nie graubraun.
SEASON_BIOMES = {
    "stadt_fruehling": (0.7, 0.7, "#8fc2ff", "#4fb4e6", "#3c9ad0", "#79d455", "#62c444", "#b8a072"),
    "stadt_kirschbluete": (0.7, 0.6, "#9cc8ff", "#5db7ef", "#4aa6d8", "#8ad85e", "#f2a7c6", "#c9a37e"),
    "stadt_sommer": (0.85, 0.5, "#78a7ff", "#3f9fe4", "#2f86c4", "#62c943", "#4db534", "#a8955f"),
    "stadt_herbst": (0.6, 0.6, "#a2b9e2", "#4a86b8", "#3a6c96", "#a7c04f", "#e08a35", "#b0702c"),
    "stadt_winter": (-0.3, 0.6, "#b7cbe8", "#5d8fc2", "#4a77a6", "#84bf86", "#7aab8a", "#a09a8a"),
}
# Biome ohne Jahreszeiten und ohne Regen: die Wolkeninsel mit türkisem Wasser und sattem Grün
SUNNY_BIOMES = {
    "wolkeninsel": (0.95, 0.0, "#86c8ff", "#3fd8cf", "#27b3ad", "#78d24e", "#4cc23a", "#b9a46a"),
}


def datapack():
    if DATAPACK.exists():
        shutil.rmtree(DATAPACK)
    dump(DATAPACK / "pack.mcmeta", {"pack": {"description": "Pfotenhain: Jahreszeiten-Biome und Wolkeninsel ohne Vanilla-Musik",
                                             **DATA_FORMAT}})
    for name, (temp, down, sky, water, wfog, grass, foliage, dry) in (SEASON_BIOMES | SUNNY_BIOMES).items():
        dump(DATAPACK / "data" / NS / "worldgen" / "biome" / f"{name}.json", {
            "attributes": {
                "minecraft:audio/background_music": {},
                "minecraft:gameplay/natural_mob_spawns": EMPTY_SPAWNS,
                "minecraft:visual/sky_color": sky,
                "minecraft:visual/water_fog_color": wfog,
            },
            "carvers": [],
            "downfall": down,
            "effects": {"dry_foliage_color": dry, "foliage_color": foliage, "grass_color": grass,
                        "water_color": water},
            "features": [[] for _ in range(11)],
            "has_precipitation": name not in SUNNY_BIOMES,
            "temperature": temp,
        })
    return list(SEASON_BIOMES) + list(SUNNY_BIOMES)


# ---- Zip -------------------------------------------------------------------------------------
def deterministic_zip(src_files: list[tuple[Path, str]], out: Path) -> str:
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for path, arc in sorted(src_files, key=lambda t: t[1]):
            info = zipfile.ZipInfo(arc, date_time=(2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            data = path.read_bytes()
            ctype = zipfile.ZIP_STORED if arc.endswith((".ogg", ".png")) else zipfile.ZIP_DEFLATED
            z.writestr(info, data, compress_type=ctype)
    sha1 = hashlib.sha1(out.read_bytes()).hexdigest()
    out.with_suffix(out.suffix + ".sha1").write_text(sha1 + "\n")
    return sha1


def files_under(base: Path, prefix: str = "") -> list[tuple[Path, str]]:
    return [(p, prefix + p.relative_to(base).as_posix()) for p in base.rglob("*") if p.is_file()]


CREDITS = """Pfotenhain - Ressourcenpaket
===========================

Musik, Jingles, Geräusche, Brabbelstimmen, Icons, Dialogbox, HUD-Brettchen, Menüs und Truhen,
Tapeten, Laternen, Discokugel, Paket-Icon und Figuren-Skins sind eigene Werke des Pfotenhain-
Projekts. Sie werden mit den Werkzeugen in tools/music und tools/pack erzeugt.

Fremdmaterial
-------------
1. Schrift der Gespräche, Menüs und des HUD-Brettchens
   Die Bitmap-Glyphen (assets/pfotenhain/textures/font/text/*.png und font/brett/ziffern.png) sind aus
   zwei Schriften gerendert:
   "Zen Maru Gothic Bold", Copyright 2021 The Zen Maru Gothic Authors
   (https://github.com/googlefonts/zen-marugothic), siehe OFL-ZenMaruGothic.txt.
   "Rounded M+ 1c Bold" für Buchstaben anderer europäischer Sprachen, Copyright 2016 The Rounded M+
   Project Authors, siehe OFL-MPlusRounded1c.txt.
   Die Bilder stehen wie die Originale unter der SIL Open Font License 1.1.

2. Instrumentenklänge
   Die Musik wurde mit dem SoundFont "MuseScore_General" gerendert:
   Copyright (c) 2018-2021 S. Christian Collins, enthält Fluid (R3) GM SoundFont
   Copyright (c) 2000-2002, 2008 Frank Wen sowie gemeinfreie bzw. CC0-Samples.
   MIT-Lizenz, siehe MIT-MuseScoreGeneral.txt.
"""

MIT_SOUNDFONT = """MuseScore_General SoundFont
Copyright (c) 2018-2021 S. Christian Collins
Fluid (R3) GM SoundFont: Copyright (c) 2000-2002, 2008 Frank Wen; Mono version Copyright (c) 2014-2017
Michael Cowgill. Some samples are in the public domain or CC0.

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction,
including without limitation the rights to use, copy, modify, merge, publish, distribute,
sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or
substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES
OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
"""


def licenses(dst: Path) -> list[Path]:
    """Lizenz- und Quellenhinweise, die in jedes Paket gehören."""
    shutil.rmtree(dst, ignore_errors=True)
    dst.mkdir(parents=True)
    for schrift in ("OFL-ZenMaruGothic.txt", "OFL-MPlusRounded1c.txt"):
        shutil.copyfile(Path(__file__).parent / "vendor" / schrift, dst / schrift)
    (dst / "LIESMICH.txt").write_text(CREDITS, "utf-8")
    (dst / "MIT-MuseScoreGeneral.txt").write_text(MIT_SOUNDFONT, "utf-8")
    return sorted(dst.iterdir())


# ---- main ------------------------------------------------------------------------------------
def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--vanilla-hud", action="store_true", help="Herzen/Hunger/Rüstung sichtbar lassen")
    ap.add_argument("--vanilla-menues", action="store_true", help="Truhen- und Inventarmenü von Minecraft behalten")
    ap.add_argument("--vanilla-schrift", action="store_true",
                    help="Menüs, Chat und Schilder in der Schrift von Minecraft lassen (Gespräche bleiben rund)")
    a = ap.parse_args(argv)

    manifest = load_manifest()
    events = java_sounds(manifest)
    silenced = silence_vanilla_music()
    java_lang()
    layout = hud.build(ASSETS, PLUGIN_RES, spielschrift=not a.vanilla_schrift)
    n_hud = cozy_hud(not a.vanilla_hud)
    unsichtbare_grenze()
    durchsichtige_bossbar()
    bilder_menues = menues.build(ASSETS, menues=not a.vanilla_menues)
    muster = tapeten.build(ASSETS, DIST)
    n_laub = laub_modelle()
    figuren = skins.build() + bewohner_skins.build()
    bilder = portraets.build()
    moebel_erg = moebel.build(ASSETS, DIST)
    acc = accessoires.build(ASSETS)
    zugteile = zug.build(ASSETS)
    n_kugel = discokugel.build(ASSETS)
    gesichter_erg = gesichter.build(ASSETS)
    gegenstaende = items.build(ASSETS, None, DIST, moebel_erg.geyser_items + acc.geyser_items + gesichter_erg.geyser_items)
    dump(RP / "pack.mcmeta", {"pack": {"description": DESCRIPTION, **RESOURCE_FORMAT}})
    pack_icon(128).save(RP / "pack.png")
    biomes = datapack()

    licenses(RP / "LIZENZEN")
    java_files = [(RP / "pack.mcmeta", "pack.mcmeta"), (RP / "pack.png", "pack.png")]
    java_files += files_under(RP / "LIZENZEN", "LIZENZEN/")
    java_files += files_under(ASSETS, "assets/")
    sha_java = deterministic_zip(java_files, DIST / "Pfotenhain-Java.zip")
    bedrock_dir = bedrock_pack(manifest, silenced)
    items.write_bedrock(bedrock_dir, {**gegenstaende, **moebel_erg.symbole, **acc.symbole, **gesichter_erg.symbole})
    n_bloecke = moebel.write_bedrock(bedrock_dir, moebel_erg.daten, tapeten.write_bedrock(bedrock_dir))
    accessoires.write_bedrock(bedrock_dir, acc.daten)
    menues.write_bedrock(bedrock_dir)
    licenses(bedrock_dir / "LIZENZEN")
    sha_bedrock = deterministic_zip(files_under(bedrock_dir), DIST / "Pfotenhain-Bedrock.mcpack")

    size = lambda p: f"{p.stat().st_size / 1e6:.1f} MB"
    print(f"Java-Pack:    dist/Pfotenhain-Java.zip ({size(DIST / 'Pfotenhain-Java.zip')}, sha1 {sha_java})")
    print(f"Bedrock-Pack: dist/Pfotenhain-Bedrock.mcpack ({size(DIST / 'Pfotenhain-Bedrock.mcpack')}, sha1 {sha_bedrock})")
    print(f"Sound-Events: {len(events)}, Vanilla-Musik stumm: {len(silenced)}, HUD-Sprites ausgeblendet: {n_hud}")
    print(f"Schrift: {len(layout['advances'])} Zeichen, Biome: {', '.join(biomes)}, Figuren-Skins: {len(figuren)}")
    print(f"Gegenstände: {len(gegenstaende)} Bilder, Geyser-Zuordnung: dist/geyser/pfotenhain_items.json")
    print(f"Möbel: {len(moebel_erg.daten)} Modelle, Bedrock: {moebel_erg.zustaende} Blockzustände, "
          f"{n_bloecke} Texturen, Zuordnung: dist/geyser/pfotenhain_moebel.json")
    print(f"Accessoires: {len(acc.daten)} Modelle (Java: auf dem Kopf und im Inventar, Bedrock: Attachables)")
    print(f"Zug: {len(zugteile)} Modelle (nur Java, Lage: plugin/src/main/resources/zug-modelle.json)")
    print("Tiere: 3D-Modelle mit Flügelschlag und Flossen (nur Java, Maße: plugin/src/main/resources/kreatur-modelle.json)")
    print(f"Laub: {n_laub} Modelle für fallende Bäume (nur Java)")
    print(f"Menüs, Fass und Truhe: {len(bilder_menues)} Bilder (Fass auch auf Bedrock), HUD-Brettchen in der Bossbar")
    print(f"Tapeten und Böden: {len(muster)} Muster auf gewachstem Kupfer, "
          f"Zuordnung: dist/geyser/pfotenhain_tapeten.json, Vorschau: docs/bilder/tapeten.png")
    print(f"Laternen: {len(laterne.FARBEN)} Farben in 3D mit leuchtendem Papier (Bedrock: flach), "
          f"Vorschau: docs/bilder/laternen.png")
    print(f"Porträts: {len(bilder)} Bilder für Sashas Atelier (plugin/src/main/resources/portraets/)")
    print(f"Gesichter: {len(gesichter_erg.symbole)} Bilder für Menüs, Vorschau: docs/bilder/gesichter.png")
    print(f"Discokugel: {n_kugel} Quader mit Spiegeln (nur Java), Vorschau: dist/vorschau/discokugel.png")


if __name__ == "__main__":
    main()
