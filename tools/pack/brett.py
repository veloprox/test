"""HUD-Brettchen für Java: ein kleines helles Schild oben in der Mitte mit Uhrzeit, Datum und Eicheln.

Das Brettchen ist der Titel einer Bossbar. Weiße Bossbars sind im Paket durchsichtig (Hintergrund und
Füllung leer, siehe build.py), deshalb ist von der Leiste selbst nichts zu sehen. Wie die Dialogbox
besteht das Bild aus Bitmap-Glyphen mit eigenem "ascent"; Leerzeichen-Glyphen mit negativer Breite
schieben den Stift zurück.

Regeln von Minecraft (Bossbar-Anzeige):
  * Der Titel der ersten Bossbar steht 3 GUI-Pixel unter dem oberen Rand, ihre Leiste bei 12.
    Jede weitere Bossbar sitzt 19 Pixel tiefer.
  * Bitmap-Glyphe: Oberkante = Zeile + 7 - ascent (wie in der Actionbar), ascent <= height.
  * Der Titel wird über seine ganze Breite mittig gesetzt.
Das Brettchen ragt in den Platz der zweiten Bossbar hinein. Das Plugin zeigt dort eine leere,
durchsichtige zweite Bossbar, damit andere Leisten (Café, Wolkeninsel) erst darunter beginnen.

Aufbau: ein helles Schild mit Wetterbild, großer Uhrzeit und Tag, unten schaut wie bei der Sprechblase
ein farbiger Streifen hervor. Er zeigt den Himmel: morgens Apricot, am Tag Blau, abends Koralle, nachts
Indigo. Am unteren Rand hängt ein gelbes Schildchen mit den Eicheln.
"""
from __future__ import annotations

import json
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from . import hud, icons, schrift
from .formen import Blatt, D, stern
from .schrift import BASE, TEIL, VERSAL
from .setzer import Stift

NS = "pfotenhain"
TITEL_Y = 3          # Oberkante der Titelzeile der ersten Bossbar


def ascent_oben(top: int) -> int:
    """ascent, damit die Oberkante einer Glyphe bei top (GUI-Pixel ab oberem Rand) liegt."""
    return TITEL_Y + 7 - top


# ---- Maße (GUI-Pixel ab oberem Rand) -----------------------------------------------------------
BRETT_TOP, BRETT_H = 4.5, 21
LIPPE = 2.2                                 # Streifen in der Farbe des Himmels
STRIPS = (1, 2, 4, 8, 16, 32)
GRUNDLINIE = 20                             # Uhrzeit, AM/PM und Tag stehen auf einer Linie
GROSS_HOEHE = 10                            # Höhe der großen Ziffern
ICON, ICON_TOP = 14, 8                      # Wetterbild
BEUTEL_TOP, BEUTEL_H, BEUTEL_RAND = 24, 13, 1.5
BEUTEL_CAPS = 27

PAD_L, ICON_GAP, AMPM_GAP, TAG_GAP, PAD_R = 9, 5, 3, 8, 11
BEUTEL_PAD = 8
RASTER = 4           # Breite auf ein Vielfaches davon runden (weniger Zappeln)
MIN_BREITE = 96

HIMMEL = {"morgen": "#f2a765", "tag": "#5fb0de", "abend": "#e97f62", "nacht": "#6468b4"}
FARBEN = {
    "zeit": "#5e4634",
    "blass": "#d6c2a4",      # der Doppelpunkt blinkt
    "tag": "#97795f",
    "eicheln": "#6b4a2b",
}

GROSS_ZEICHEN = "0123456789:"
WETTER = ("sonne", "mond", "regen", "schnee", "wolke")


# ---- Bilder --------------------------------------------------------------------------------------
def schild_bilder(w=72) -> tuple[Image.Image, Image.Image]:
    """Schild: Streifen in der Farbe des Himmels (weiß, wird eingefärbt) mit Schatten, davor die helle Fläche."""
    def form(b: Blatt, dy=0.0, schmaler=0.0):
        return b.kissen(schmaler, BRETT_TOP + dy, w - 2 * schmaler, BRETT_H, ex=17, ey=BRETT_H / 2, n=2.7)
    hinten, vorn = Blatt(0, 4, w, 28), Blatt(0, 4, w, 28)
    hinten.schatten(form(hinten, LIPPE, 3), dy=1.4, weich=1.0, alpha=.38)
    hinten.farbe(form(hinten, LIPPE), (255, 255, 255))
    vorn.verlauf(form(vorn), hud.CREME_OBEN, hud.CREME_UNTEN, BRETT_TOP, BRETT_TOP + BRETT_H)
    return hinten.bild, vorn.bild


def beutel_bild(w=48) -> Image.Image:
    """Gelbes Schildchen mit hellem Rand für die Eicheln."""
    r = BEUTEL_RAND
    b = Blatt(-4, math.floor(BEUTEL_TOP - r), w + 8, BEUTEL_H + 8)
    b.schatten(b.rund(0, BEUTEL_TOP - r, w, BEUTEL_H + 2 * r, 99), dy=1.1, weich=.8, alpha=.36)
    b.farbe(b.rund(-r, BEUTEL_TOP - r, w + 2 * r, BEUTEL_H + 2 * r, 99), hud.CREME_OBEN)
    b.farbe(b.rund(0, BEUTEL_TOP, w, BEUTEL_H, 99), hud.MARKER)
    return b.bild


def _wetter(name: str) -> Image.Image:
    def zeichne(b: Blatt):
        if name == "sonne":
            icons._sonne(b, m=7, r=3.9, strahl=(5.35, 6.25), breit=1.35)
        elif name == "mond":
            b.farbe(icons.mond_maske(b, 6.4, 7.2, 5.5), icons.GOLD)
            for cx, cy, r in ((12.0, 9.7, 1.2), (9.9, 4.9, .8)):
                b.farbe(b.vieleck(stern(cx, cy, r, r * .5), r * .25), icons.GOLD_H)
        else:
            dy = 1.6 if name == "wolke" else 0.0
            m = icons.wolke_maske(b, .6, .8 + dy, 1.28)
            b.farbe(m, icons.HIMMEL)
            b.farbe(b.ellipse(6.1, 3.2 + dy, 1.9, 1.2, -25), icons.HIMMEL_H)
            if name == "regen":
                for x in (3.9, 7.1, 10.3):
                    b.farbe(b.linie([(x, 11.0), (x - .75, 13.0)], 1.15), icons.BLAU)
            elif name == "schnee":
                for x, y in ((3.6, 11.7), (7.1, 12.7), (10.6, 11.7)):
                    b.farbe(b.ellipse(x, y, 1.0, 1.0), icons.EIS)
    return icons.zeichne(zeichne, ICON, D, raster=ICON)


def ziffern() -> tuple[list[tuple[str, Image.Image]], dict[str, int]]:
    """Große Ziffern in gleich breiten Zellen (die Uhr zappelt nicht) und ein schmaler Doppelpunkt."""
    font = ImageFont.truetype(str(schrift.FONT_FILE), round(GROSS_HOEHE / .7 * D), layout_engine=ImageFont.Layout.BASIC)
    H = (GROSS_HOEHE + 2) * D
    tinte = {}
    for ch in GROSS_ZEICHEN:
        m = Image.new("L", (4 * H, H), 0)
        ImageDraw.Draw(m).text((H, (GROSS_HOEHE + 1) * D), ch, font=font, fill=255, anchor="ls")
        m = m.point(lambda v: 0 if v < 26 else v)
        box = m.getbbox()
        tinte[ch] = m.crop((box[0], 0, box[2], H))
    breit = math.ceil(max(tinte[c].width for c in "0123456789") / D)
    out, weite = [], {}
    for ch in GROSS_ZEICHEN:
        w = breit if ch.isdigit() else math.ceil(tinte[ch].width / D)
        zelle = Image.new("RGBA", (w * D, H), (255, 255, 255, 0))
        alpha = Image.new("L", zelle.size, 0)
        alpha.paste(tinte[ch], ((w * D - tinte[ch].width) // 2, 0))
        zelle.putalpha(alpha)
        out.append((f"ziffer.{ch}", zelle))
        weite[ch] = w + 1
    return out, weite


# ---- Schriften, Bilder und Layout ----------------------------------------------------------------
def build(assets: Path, blaetter: list[dict], glyphen) -> dict:
    """Erzeugt Texturen und Schriften des Brettchens; gibt den Abschnitt "brett" für hud-layout.json zurück."""
    tex = assets / NS / "textures" / "font"
    fonts = assets / NS / "font" / "hud"
    g = hud.Hud("brett", 0xE400, ascent_oben)
    streifen = hud.Streifen(g, STRIPS)
    hinten, vorn = schild_bilder()
    streifen.dazu("brett_hinten", 4, hinten, kappe=20, rand=0)
    streifen.dazu("brett_vorn", 4, vorn, kappe=18, rand=0)
    streifen.dazu("beutel", math.floor(BEUTEL_TOP - BEUTEL_RAND), beutel_bild(), kappe=12, rand=4)
    g.sheet("wetter", ICON_TOP, [(f"wetter.{w}", _wetter(w)) for w in WETTER])
    zf, weite = ziffern()
    g.sheet("ziffern", GRUNDLINIE - GROSS_HOEHE - 1, zf)
    abstand = schrift.abstand_provider(False)
    hud._dump(fonts / "brett.json", {"providers": [abstand] + g.write(tex)})

    def text_font(name: str, grundlinie: int) -> str:
        a = ascent_oben(grundlinie - BASE)
        hud._dump(fonts / f"{name}.json", {"providers": [schrift.abstand_provider(True)] + [
            {**b, "file": f"{NS}:font/text/{b['file']}", "ascent": a} for b in blaetter]})
        return f"{NS}:hud/{name}"

    return {
        "fonts": {"brett": f"{NS}:hud/brett", "tag": text_font("brett_tag", GRUNDLINIE),
                  "beutel": text_font("brett_beutel", BEUTEL_CAPS + VERSAL)},
        "glyphs": g.glyphs,
        "strips": list(STRIPS),
        "strip": streifen.maße,
        "ziffern": weite,
        "icon": ICON,
        "abstand": {"links": PAD_L, "icon": ICON_GAP, "ampm": AMPM_GAP, "tag": TAG_GAP, "rechts": PAD_R,
                    "beutel": BEUTEL_PAD},
        "raster": RASTER,
        "min": MIN_BREITE,
        "himmel": HIMMEL,
        "farben": FARBEN,
    }


# ---- Aufbau (gleicher Algorithmus wie im Plugin: dev.pfotenhain.dialog.hud.BrettComposer) --------
class Setzer:
    """Baut das Brettchen als Liste von (Schrift, Text, Farbe) wie der Bossbar-Titel im Plugin."""

    def __init__(self, layout: dict):
        self.B = B = layout["brett"]
        self.s = Stift(layout, B["fonts"]["brett"], B["glyphs"], B["strips"], B["strip"])

    def _zeit(self, zeit: str) -> int:
        return sum(self.B["ziffern"][c] for c in zeit) - 1

    def breite(self, zeit, ampm, tag) -> tuple[int, int]:
        """Breite des Schilds und Versatz des Inhalts, damit er mittig steht."""
        B, A, s = self.B, self.B["abstand"], self.s
        inhalt = (A["links"] + B["icon"] + A["icon"] + self._zeit(zeit) + (A["ampm"] + s.px(ampm) if ampm else 0)
                  + A["tag"] + s.px(tag) + A["rechts"])
        r = B["raster"]
        w = max(B["min"], -(-inhalt // r) * r)
        return w, (w - inhalt) // 2

    def compose(self, wetter, zeit, ampm, tag, eicheln, phase, himmel):
        """phase 1: der Doppelpunkt der Uhr ist gerade blass."""
        B, A, F, s = self.B, self.B["abstand"], self.B["farben"], self.s
        T = s.T
        s.neu()
        w, off = self.breite(zeit, ampm, tag)
        s.streifen("brett_hinten", 0, w, B["himmel"][himmel])
        s.streifen("brett_vorn", 0, w)
        x = off + A["links"]
        s.bild(f"wetter.{wetter}", x)
        x += B["icon"] + A["icon"]
        for c in zeit:
            s.bild(f"ziffer.{c}", x, F["blass"] if c == ":" and phase == 1 else F["zeit"])
            x += B["ziffern"][c]
        x -= 1
        if ampm:
            x += A["ampm"]
            s.text(B["fonts"]["tag"], ampm, x * T, F["tag"])
            x += s.px(ampm)
        x += A["tag"]
        s.text(B["fonts"]["tag"], tag, x * T, F["tag"])
        bw = s.px(eicheln) + 2 * A["beutel"]
        bw += (w - bw) % 2
        bx = (w - bw) // 2
        s.streifen("beutel", bx, bw)
        s.text(B["fonts"]["beutel"], eicheln, bx * T + (bw * T - s.breite(eicheln)) // 2, F["eicheln"])
        s.zu(w * T)
        return s.segs


BEISPIELE = {
    "brett_tag": dict(wetter="sonne", zeit="14:30", ampm="", tag="Mi. 17. Dez.", eicheln="{eichel} 1.234", phase=0, himmel="tag"),
    "brett_nacht": dict(wetter="mond", zeit="23:05", ampm="", tag="Sa. 3. Mai", eicheln="{eichel} 52.480", phase=1, himmel="nacht"),
    "brett_regen_en": dict(wetter="regen", zeit="9:41", ampm="AM", tag="Wed, Dec 17", eicheln="{eichel} 870", phase=0, himmel="morgen"),
    "brett_schnee": dict(wetter="schnee", zeit="18:00", ampm="", tag="Fr. 26. Dez.", eicheln="{eichel} 0", phase=1, himmel="abend"),
}


def vorschau(root: Path, assets: Path, layout_file: Path, golden_file: Path) -> list[Image.Image]:
    """Bilder dist/vorschau/brett_*.png und die Golden-Datei für den Test im Plugin; gibt die großen Bilder zurück."""
    from . import vorschau as v
    layout = json.loads(layout_file.read_text("utf-8"))
    fonts = v.FontSet(assets)
    out = root / "dist" / "vorschau"
    out.mkdir(parents=True, exist_ok=True)
    s = Setzer(layout)
    golden, bilder = [], []
    for key, ex in BEISPIELE.items():
        ex = dict(ex, eicheln=ex["eicheln"].replace("{eichel}", layout["icons"]["eichel"]))
        segs = s.compose(**ex)
        golden.append({"id": key, **ex, "segments": [list(sg) for sg in segs]})
        for sc in (2, 3, 4):
            bild = v.render(segs, fonts, gui_w=170, gui_h=46, scale=sc, line_top=TITEL_Y,
                            bg=v.himmel(ex["himmel"], 170 * sc, 46 * sc)).convert("RGB")
            bild.save(out / f"{key}_gui{sc}.png")
        bilder.append(bild)
    golden_file.parent.mkdir(parents=True, exist_ok=True)
    golden_file.write_text(json.dumps({"bretter": golden}, ensure_ascii=True, indent=1) + "\n", "utf-8")
    return bilder
