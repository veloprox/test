"""Die Schrift der Oberfläche: Zen Maru Gothic Bold (SIL OFL 1.1) als Bitmap-Glyphen für Minecraft.

Buchstaben, die es dort nicht gibt (Polnisch, Tschechisch, Türkisch und andere Sprachen Europas), kommen
aus Rounded M+ 1c Bold (auch SIL OFL 1.1), etwas kleiner gesetzt, damit die Höhen zusammenpassen.

Minecraft setzt Bitmap-Glyphen nur mit ganzen GUI-Pixeln Abstand. Damit Wörter trotzdem gleichmäßig
aussehen, steht nach jedem Zeichen bei Bedarf eine unsichtbare Leerzeichen-Glyphe, die in Viertelpixeln
nachrückt ("space"-Provider dürfen krumme und negative Breiten haben). Die Unterschneidung der Schrift
(etwa zwischen T und e) steckt da gleich mit drin.

Alle Breiten in hud-layout.json sind Viertelpixel, damit Plugin und Paket mit ganzen Zahlen rechnen.

Dieselben Buchstaben ersetzen auch die Spielschrift (assets/minecraft/font/default.json): Menüs, Hinweise,
Chat, Schilder und Titel. Dort stehen keine Leerzeichen-Glyphen dazwischen, deshalb bekommt jeder Buchstabe
einen Vorschub in ganzen Pixeln und sitzt mittig darin (siehe spielschrift()). Zeichen, die hier fehlen,
nimmt Minecraft weiter aus seiner eigenen Schrift.
"""
from __future__ import annotations

import math
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

from . import icons
from .formen import D

VENDOR = Path(__file__).resolve().parent / "vendor"
FONT_FILE = VENDOR / "ZenMaruGothic-Bold.ttf"
ERGAENZUNG = VENDOR / "MPlusRounded1c-Bold-LatinExt.ttf"

TEIL = 4          # so viele Teile hat ein GUI-Pixel in den Breitenangaben (Viertelpixel)
EM = 10           # Schriftgröße in GUI-Pixeln → Versalhöhe 7
ERGAENZUNG_EM = .95   # so viel kleiner, damit deren Buchstaben genauso hoch sind
VERSAL = 7        # Höhe der Großbuchstaben in GUI-Pixeln
CELL = 13         # Zellhöhe der Textglyphen (3 Akzentraum + 7 Versal + 3 Unterlänge)
BASE = 10         # Grundlinie ab Zelloberkante
VORLAUF = 3       # Texel Platz links in jeder Zelle (das "j" ragt nach links heraus)
SCHMAL = 7        # bis zu dieser Breite (GUI-Pixel) kommen Glyphen ins schmale Blatt

assert D == TEIL   # ein Texel ist ein Viertelpixel


@dataclass
class Glyphe:
    ch: str
    zelle: Image.Image       # Höhe CELL * D, Breite nach Bedarf
    breite: int              # natürlicher Vorschub in Viertelpixeln
    vorschub: int = 0        # Vorschub, den Minecraft daraus macht (GUI-Pixel)
    farbig: bool = False


def mc_advance(img: Image.Image, scale: float) -> int:
    """Vorschub, wie Minecraft ihn für eine Bitmap-Glyphe berechnet: rechteste sichtbare Spalte + 1 Pixel."""
    box = img.getchannel("A").getbbox()
    return int(0.5 + (box[2] if box else 0) * scale) + 1


def zeichensatz() -> list[str]:
    chars = [chr(c) for c in range(0x21, 0x7F)]
    chars += [chr(c) for c in range(0xA1, 0x100) if c != 0xAD]
    chars += [chr(c) for c in range(0x100, 0x180)] + list("ȘșȚțẞ")
    chars += list("–—‘’‚“”„•…‹›€™−")
    for ch, _fn, _farbig in icons.ICONS.values():
        if ch not in chars:
            chars.append(ch)
    return chars


def leerzeichen() -> int:
    """Breite des Wortabstands in Viertelpixeln."""
    f = TTFont(FONT_FILE)
    return round(f["hmtx"][f.getBestCmap()[0x20]][0] / f["head"].unitsPerEm * EM * TEIL)


class _Quelle:
    """Eine Schriftdatei in der Größe, in der wir sie zeichnen."""

    def __init__(self, datei: Path, em: float):
        self.font = ImageFont.truetype(str(datei), round(em * D), layout_engine=ImageFont.Layout.BASIC)
        tt = TTFont(datei)
        self.cmap, self.hmtx, self.faktor = tt.getBestCmap(), tt["hmtx"], em * TEIL / tt["head"].unitsPerEm

    def vorschub(self, ch: str) -> int:
        return round(self.hmtx[self.cmap[ord(ch)]][0] * self.faktor)


def glyphen(em: float = EM) -> list[Glyphe]:
    quellen = [_Quelle(FONT_FILE, em), _Quelle(ERGAENZUNG, em * ERGAENZUNG_EM)]
    icon = {ch: (name, farbig) for name, (ch, _fn, farbig) in icons.ICONS.items()}
    H = CELL * D
    out = []
    for ch in zeichensatz():
        if ch in icon:
            name, farbig = icon[ch]
            bild = icons.render_icon(name, icons.GROESSE, D)
            box = bild.getbbox()
            bild = bild.crop((box[0], 0, box[2], bild.height))
            zelle = Image.new("RGBA", (VORLAUF + bild.width + 2, H), (0, 0, 0, 0))
            # Symbole sitzen mittig zur Versalhöhe
            zelle.alpha_composite(bild, (VORLAUF, round((BASE - VERSAL / 2) * D - bild.height / 2)))
            out.append(Glyphe(ch, zelle, bild.width + 3, farbig=farbig))
            continue
        q = next((q for q in quellen if ord(ch) in q.cmap), None)
        if q is None:
            raise SystemExit(f"Zeichen {ch!r} fehlt in beiden Schriften")
        vorschub = q.vorschub(ch)
        maske = Image.new("L", (VORLAUF + vorschub + 3 * D, H), 0)
        ImageDraw.Draw(maske).text((VORLAUF, BASE * D), ch, font=q.font, fill=255, anchor="ls")
        zelle = Image.new("RGBA", maske.size, (255, 255, 255, 0))
        # Minecraft verwirft Texel unter 10 % Deckkraft; ein Rest davon würde nur die Breite verfälschen
        zelle.putalpha(maske.point(lambda v: 0 if v < 26 else v))
        out.append(Glyphe(ch, zelle, vorschub))
    for g in out:
        g.zelle = g.zelle.crop((0, 0, g.zelle.getbbox()[2], H))
        g.vorschub = mc_advance(g.zelle, 1 / D)
    return out


def unterschneidung(zeichen: list[str]) -> dict[str, dict[str, int]]:
    """Paare der Schrift, die enger (oder weiter) stehen sollen, in Viertelpixeln."""
    tt = TTFont(FONT_FILE)
    upem = tt["head"].unitsPerEm
    namen = defaultdict(list)
    for c, g in tt.getBestCmap().items():
        if chr(c) in zeichen:
            namen[g].append(chr(c))
    werte: dict[tuple[str, str], int] = {}

    def merke(g, h, wert):
        for a in namen[g]:
            for b in namen[h]:
                werte.setdefault((a, b), getattr(wert, "XAdvance", 0) if wert else 0)

    for lookup in tt["GPOS"].table.LookupList.Lookup:
        if lookup.LookupType != 2:
            continue
        for st in lookup.SubTable:
            if st.Format == 1:
                for g, satz in zip(st.Coverage.glyphs, st.PairSet):
                    if g in namen:
                        for r in satz.PairValueRecord:
                            if r.SecondGlyph in namen:
                                merke(g, r.SecondGlyph, r.Value1)
            else:
                k1, k2 = st.ClassDef1.classDefs, st.ClassDef2.classDefs
                for g in st.Coverage.glyphs:
                    if g in namen:
                        for h in list(namen):
                            merke(g, h, st.Class1Record[k1.get(g, 0)].Class2Record[k2.get(h, 0)].Value1)
    out: dict[str, dict[str, int]] = defaultdict(dict)
    for (a, b), v in werte.items():
        q = round(v / upem * EM * TEIL)
        if q:
            out[a][b] = q
    return out


def kern_kurz(kern: dict[str, dict[str, int]]) -> dict[str, dict[str, str]]:
    """Platzsparend für die JSON: Zeichen → Wert → alle Folgezeichen mit diesem Wert."""
    out = {}
    for a in sorted(kern):
        nach = defaultdict(list)
        for b, v in kern[a].items():
            nach[v].append(b)
        out[a] = {str(v): "".join(sorted(bs)) for v, bs in sorted(nach.items())}
    return out


def blaetter(gs: list[Glyphe], hoehe: int, ordner: Path, name: str) -> list[dict]:
    """Schreibt die Glyphen als Bilder (schmal und breit getrennt) und gibt deren Provider ohne ascent zurück.

    hoehe: Zellhöhe in GUI-Pixeln; ist sie größer als CELL, bleibt unten Platz frei (ascent <= height)."""
    ordner.mkdir(parents=True, exist_ok=True)
    out = []
    for art, teil in (("schmal", [g for g in gs if g.zelle.width <= SCHMAL * D]),
                      ("breit", [g for g in gs if g.zelle.width > SCHMAL * D])):
        zb, zh = max(g.zelle.width for g in teil), hoehe * D
        spalten = 16
        reihen = math.ceil(len(teil) / spalten)
        bild = Image.new("RGBA", (spalten * zb, reihen * zh), (0, 0, 0, 0))
        raster = []
        for r in range(reihen):
            zeile = teil[r * spalten:(r + 1) * spalten]
            for c, g in enumerate(zeile):
                bild.alpha_composite(g.zelle, (c * zb, r * zh))
            raster.append("".join(g.ch for g in zeile) + "\u0000" * (spalten - len(zeile)))
        datei = f"{name}_{art}.png"
        bild.save(ordner / datei, optimize=True)
        out.append({"type": "bitmap", "file": datei, "height": hoehe, "chars": raster})
    return out


# ---- Spielschrift -----------------------------------------------------------------------------
EM_SPIEL = 9.5    # in dieser Größe passen die meisten Buchstaben fast genau in ganze Pixel
WORTABSTAND = 3   # GUI-Pixel


def ganzzahlig(g: Glyphe) -> Glyphe:
    """Dieselbe Glyphe mit einem Vorschub in ganzen Pixeln, die Tinte mittig darin.

    Minecraft rechnet den Vorschub aus der rechtesten Spalte mit Farbe aus: (int)(0.5 + Spalten / D) + 1.
    Rechts der Tinte müssen also mindestens drei Texel frei bleiben. Fehlt dafür ein einziges Texel, wird der
    Buchstabe um genau dieses schmaler. Ist die Tinte zu schmal, hält ein fast durchsichtiges Texel den
    Platz frei (gezeichnet wird es nicht)."""
    links, _, rechts, _ = g.zelle.getbbox()
    tinte = g.zelle.crop((links, 0, rechts, g.zelle.height))
    vor = max(2, int(g.breite / TEIL + .5))
    while tinte.width - (tinte.width > 2 * D) > vor * D - 3:
        vor += 1
    if tinte.width > vor * D - 3:
        maske = tinte.getchannel("A").resize((vor * D - 3, tinte.height), Image.Resampling.BICUBIC)
        tinte = Image.new("RGBA", maske.size, (255, 255, 255, 0))
        tinte.putalpha(maske)
    x = links - VORLAUF + round((vor * D - g.breite) / 2)
    x = max(0, min(x, vor * D - 3 - tinte.width))
    zelle = Image.new("RGBA", (vor * D, g.zelle.height), (255, 255, 255, 0))
    zelle.alpha_composite(tinte, (x, 0))
    if mc_advance(zelle, 1 / D) < vor:
        zelle.putpixel((vor * D - 5, 0), (255, 255, 255, 2))
    zelle = zelle.crop((0, 0, zelle.getbbox()[2], zelle.height))
    assert mc_advance(zelle, 1 / D) == vor, g.ch
    return Glyphe(g.ch, zelle, vor * TEIL, vor, g.farbig)


def spielschrift(ordner: Path, pfad: str) -> tuple[dict, dict[str, int]]:
    """Die Standardschrift des Spiels (minecraft:default) und ihre Vorschübe; pfad: Ort der Bilder im Paket.

    Der Filter lässt sie weg, wenn jemand in den Schrifteinstellungen Unicode erzwingt."""
    gs = [ganzzahlig(g) for g in glyphen(EM_SPIEL) if not g.farbig]
    filter_ = {"uniform": False}
    blatt = blaetter(gs, CELL, ordner, "spiel")
    breiten = {" ": WORTABSTAND, "\u00a0": WORTABSTAND}
    return ({"providers": [{"type": "space", "advances": dict(breiten), "filter": filter_}]
             + [{**b, "file": pfad + b["file"], "ascent": BASE, "filter": filter_} for b in blatt]},
            {**breiten, **{g.ch: g.vorschub for g in gs}})


# ---- Unsichtbare Abstände ---------------------------------------------------------------------
FEIN = 16                                   # bis zu dieser Weite (Viertelpixel) gibt es jede Breite einzeln
GROB = tuple(1 << i for i in range(5, 12))  # darüber Zweierpotenzen: 8 bis 512 GUI-Pixel


def abstaende() -> dict[int, str]:
    """Weite in Viertelpixeln → Zeichen."""
    out = {}
    for i, v in enumerate(list(range(1, FEIN + 1)) + list(GROB)):
        out[-v] = chr(0xF800 + i)
        out[v] = chr(0xF820 + i)
    return out


def abstand_provider(mit_leerzeichen: bool) -> dict:
    a = {ch: v / TEIL for v, ch in abstaende().items()}
    if mit_leerzeichen:
        a[" "] = a["\u00a0"] = leerzeichen() / TEIL
    return {"type": "space", "advances": a}
