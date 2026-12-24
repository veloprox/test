"""Gesichter der Nachbarn für die Menüs (Rathaus, Post, Sashas Atelier).

    python -m tools.pack.gesichter    -> docs/bilder/gesichter.png (Übersicht)

Ein Gesicht ist der Kopf aus dem Skin von vorn, mit runden Ecken und einem Streifen in der Farbe des Nachbarn
darunter, wie bei den Knöpfen der Menüs. Neue Nachbarn aus tools/pack/bewohner_skins.py bekommen ihres von selbst.

Erzeugt werden:
    Java:    items/gesicht/<id>.json, models/item/gesicht/<id>.json, textures/item/gesicht/<id>.png
    Bedrock: textures/items/pfotenhain/gesicht_<id>.png (über items.write_bedrock)
    Geyser:  Einträge für pfotenhain_items.json
"""
from __future__ import annotations

import json
import math
import shutil
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageDraw

from . import bewohner_skins
from .formen import Blatt
from .portraets import bewohner
from .skins import view

NS = "pfotenhain"
ROOT = Path(__file__).resolve().parents[2]
UEBERSICHT = ROOT / "docs" / "bilder" / "gesichter.png"

GROSS, RUNDUNG, STREIFEN = 14, 3.6, 1.0        # GUI-Pixel im 16 × 16 großen Feld


def gesicht(nid: str, farbe: str) -> Image.Image:
    sk = bewohner_skins.BEWOHNER[nid]()
    kopf = view(sk, "front").crop((sk.arm, 0, sk.arm + 8, 8))
    b = Blatt(0, 0, 16, 16)
    x, y = (16 - GROSS) / 2, (16 - GROSS - STREIFEN) / 2
    dunkel = tuple(int(farbe[i:i + 2], 16) * 72 // 100 for i in (1, 3, 5))
    b.farbe(b.rund(x, y + STREIFEN, GROSS, GROSS, RUNDUNG), dunkel)
    blatt = Image.new("RGBA", b.bild.size)
    blatt.paste(kopf.resize((GROSS * b.d, GROSS * b.d), Image.Resampling.NEAREST), (round(x * b.d), round(y * b.d)))
    rund = b.rund(x, y, GROSS, GROSS, RUNDUNG).resize(b.bild.size, Image.Resampling.LANCZOS)
    blatt.putalpha(Image.composite(rund, Image.new("L", rund.size), blatt.getchannel("A")))
    b.bild.alpha_composite(blatt)
    return b.bild


def bilder() -> dict[str, Image.Image]:
    return {nid: gesicht(nid, info["farbe"]) for nid, info in bewohner().items() if nid in bewohner_skins.BEWOHNER}


@dataclass
class Ergebnis:
    symbole: dict[str, Image.Image]     # für Bedrock
    geyser_items: list[dict]


def build(assets: Path) -> Ergebnis:
    """Wird von tools.pack.build aufgerufen."""
    alle, daten = bilder(), bewohner()
    ziel = assets / NS
    ordner = [ziel / "items" / "gesicht", ziel / "models" / "item" / "gesicht", ziel / "textures" / "item" / "gesicht"]
    for o in ordner:
        shutil.rmtree(o, ignore_errors=True)
        o.mkdir(parents=True)
    for nid, img in alle.items():
        (ordner[0] / f"{nid}.json").write_text(json.dumps(
            {"model": {"type": "minecraft:model", "model": f"{NS}:item/gesicht/{nid}"}}, indent=2) + "\n", "utf-8")
        (ordner[1] / f"{nid}.json").write_text(json.dumps(
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/gesicht/{nid}"}}, indent=2) + "\n", "utf-8")
        img.save(ordner[2] / f"{nid}.png", optimize=True)
    uebersicht(alle, daten)
    return Ergebnis({f"gesicht_{nid}": img for nid, img in alle.items()}, [
        {"type": "definition", "model": f"{NS}:gesicht/{nid}", "bedrock_identifier": f"{NS}:gesicht_{nid}",
         "display_name": daten[nid]["name"],
         "bedrock_options": {"icon": f"{NS}.gesicht_{nid}", "allow_offhand": True, "display_handheld": False}}
        for nid in sorted(alle)])


def uebersicht(alle: dict[str, Image.Image], daten: dict, out: Path = UEBERSICHT, spalten=10):
    """Alle Gesichter mit Namen, doppelt so groß wie bei GUI-Größe 4."""
    from PIL import ImageFont
    from .schrift import FONT_FILE
    font = ImageFont.truetype(str(FONT_FILE), 26)
    zelle, hoch = 168, 188
    img = Image.new("RGB", (spalten * zelle + 24, math.ceil(len(alle) / spalten) * hoch + 24), (255, 253, 245))
    d = ImageDraw.Draw(img)
    for i, (nid, b) in enumerate(alle.items()):
        x, y = 12 + i % spalten * zelle, 12 + i // spalten * hoch
        d.rounded_rectangle((x + 12, y + 8, x + zelle - 12, y + 152), radius=30, fill=(240, 226, 198))
        gross = b.resize((128, 128), Image.Resampling.NEAREST)
        img.paste(gross, (x + 20, y + 16), gross)
        d.text((x + zelle / 2, y + 156), daten[nid]["name"], font=font, fill=(94, 70, 52), anchor="ma")
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, optimize=True)


def main():
    alle = bilder()
    uebersicht(alle, bewohner())
    print(f"{len(alle)} Gesichter: {UEBERSICHT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
