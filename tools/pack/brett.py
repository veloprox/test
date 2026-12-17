"""HUD-Brettchen für Java: ein kleines Holzschild oben in der Mitte mit Uhrzeit, Datum und Eicheln.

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

Aufbau (GUI-Pixel ab oberem Rand): zwei kurze Schnüre, darunter das Brett mit dem Wetterbild,
der großen Uhrzeit, einem gepunkteten Trenner und rechts zwei kleinen Zeilen (Tag, Eicheln).
Unter dem Brett baumeln zwei Sternchen, die abwechselnd funkeln (nachts leuchten sie).
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from . import hud, icons

NS = "pfotenhain"
TS = hud.TS          # Texel pro GUI-Pixel (Text)
GS = hud.GS          # Texel pro GUI-Pixel (Grafik)

TITEL_Y = 3          # Oberkante der Titelzeile der ersten Bossbar


def ascent_oben(top: int) -> int:
    """ascent, damit die Oberkante einer Glyphe bei top (GUI-Pixel ab oberem Rand) liegt."""
    return TITEL_Y + 7 - top


# ---- Maße (GUI-Pixel) -------------------------------------------------------------------------
BRETT_TOP = 4        # Oberkante des Holzes
BRETT_H = 28         # Holz mit Rahmen, ohne Schatten
SCHATTEN = 2
RAHMEN = 3
RADIUS = 5
CAP = 12             # Breite der Endstücke (mit Schnur)
SCHNUR_X = 7         # Schnur ab Außenkante (2 px breit)
STRIPS = (1, 2, 4, 8, 16, 32, 64)

GROSS_CAPS = 12      # Oberkante der großen Ziffern
GROSS_HOEHE = 12     # Versalhöhe der großen Ziffern
ICON = 14            # Wetterbild
ICON_TOP = 11
Z1_CAPS = 9          # Oberkante der Großbuchstaben, kleine Zeile 1 (Tag)
Z2_CAPS = 19         # kleine Zeile 2 (Eicheln)
AMPM_CAPS = GROSS_CAPS + GROSS_HOEHE - 7   # AM/PM unten bündig mit den großen Ziffern
TRENNER_TOP, TRENNER_H = 9, 17

PAD_L, ICON_GAP, TEIL_GAP, AMPM_GAP, PAD_R = 7, 3, 5, 2, 8
RASTER = 4           # Breite auf ein Vielfaches davon runden (weniger Zappeln)
MIN_BREITE = 96

STERN = 9            # Sternchen (mit Glanz) in px
STERN_TOP = BRETT_TOP + BRETT_H - 1        # Faden beginnt an der Unterkante des Bretts
STERN_FADEN = 4
STERN_X = (PAD_L + 2, -(PAD_R + STERN + 2))  # links ab Brettanfang, rechts ab Brettende

FARBEN = {
    "zeit": "#4b3621",
    "tag": "#8a6446",
    "eicheln": "#7a4a1e",
    "ampm": "#8a6446",
}

GROSS_ZEICHEN = "0123456789:"
WETTER = ("sonne", "mond", "regen", "schnee", "wolke")


# ---- Holzbrett --------------------------------------------------------------------------------
def brett_bild(w_px: int) -> Image.Image:
    """Das ganze Brett mit Schnüren (für die Endstücke und den Mittelstreifen)."""
    H = (BRETT_TOP + BRETT_H + SCHATTEN) * GS
    img = Image.new("RGBA", (w_px * GS, H), (0, 0, 0, 0))
    panel = hud.wooden_panel(w_px, BRETT_H + SCHATTEN, seed=23, radius=RADIUS, frame=RAHMEN,
                             grain_x=False, shadow=True)
    # Schnüre hinter dem Brett: von ganz oben bis in den Rahmen
    d = ImageDraw.Draw(img)
    for x in (SCHNUR_X, w_px - SCHNUR_X - 2):
        x0 = x * GS
        d.rectangle((x0, 0, x0 + 2 * GS - 1, (BRETT_TOP + 2) * GS), fill=(120, 86, 52, 255))
        d.rectangle((x0, 0, x0 + GS - 1, (BRETT_TOP + 2) * GS), fill=(160, 120, 78, 255))
    img.alpha_composite(panel, (0, BRETT_TOP * GS))
    # kleine Messingnägel, an denen die Schnüre hängen
    for x in (SCHNUR_X, w_px - SCHNUR_X - 2):
        cx, cy = (x + 1) * GS, (BRETT_TOP + 1.5) * GS
        d.ellipse((cx - 2.6, cy - 2.6, cx + 2.4, cy + 2.4), fill=(124, 88, 40, 255))
        d.ellipse((cx - 1.8, cy - 1.8, cx + 1.4, cy + 1.4), fill=(232, 190, 96, 255))
        d.point((cx - 1, cy - 1), fill=(255, 238, 180, 255))
    return img


def _streifen(full: Image.Image) -> list[tuple[str, Image.Image]]:
    W, H = full.size
    cap = CAP * GS
    teile = [("brett.l", full.crop((0, 0, cap, H))), ("brett.r", full.crop((W - cap, 0, W, H)))]
    spalte = full.crop((W // 2, 0, W // 2 + GS, H))
    for s in STRIPS:
        st = Image.new("RGBA", (s * GS, H), (0, 0, 0, 0))
        for i in range(s):
            st.alpha_composite(spalte, (i * GS, 0))
        teile.append((f"brett.m{s}", st))
    return teile


def blatt_zweig() -> Image.Image:
    """Ein kleiner Zweig mit zwei Blättern für die rechte obere Ecke."""
    k = GS * 8
    img = Image.new("RGBA", (11 * k, 8 * k), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.line([(0.6 * k, 6.6 * k), (4.4 * k, 4.4 * k), (8.6 * k, 3.6 * k)], fill=(96, 66, 40, 255), width=int(0.9 * k))
    for (cx, cy, ang, sc) in ((4.6, 2.4, -30, 0.95), (8.8, 2.3, 15, 1.0), (6.8, 6.0, 35, 0.75)):
        pts = []
        for t in range(32):
            a = 2 * math.pi * t / 32
            px_, py_ = 2.5 * math.cos(a) * sc, 1.15 * math.sin(a) * sc * (1 - 0.35 * math.cos(a))
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            pts.append(((cx + px_ * ca - py_ * sa) * k, (cy + px_ * sa + py_ * ca) * k))
        d.polygon(pts, fill=(52, 104, 48, 255))
        inner = [(cx * k + (x - cx * k) * 0.72, cy * k + (y - cy * k) * 0.6) for x, y in pts]
        d.polygon(inner, fill=(110, 176, 84, 255))
    img = img.resize((img.width // 8, img.height // 8), Image.Resampling.LANCZOS)
    return hud._clean_alpha(img, cut=70, boost=1.4)


def trenner_bild() -> Image.Image:
    """Gepunktete senkrechte Linie zwischen Uhrzeit und den kleinen Zeilen."""
    img = Image.new("RGBA", (2 * GS, TRENNER_H * GS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for y in range(0, TRENNER_H, 3):
        d.ellipse((0, y * GS, 2 * GS - 1, y * GS + 2 * GS - 1), fill=(196, 160, 118, 255))
    return img


# ---- Sternchen --------------------------------------------------------------------------------
def stern_bild(phase: int, nacht: bool) -> Image.Image:
    """Ein Sternchen am Faden. Phase 0/1 wechseln sich ab (leicht gedreht, Glanz an/aus)."""
    k = GS * 8
    W, H = STERN * k, (STERN_FADEN + STERN) * k
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, cy = W / 2, (STERN_FADEN + STERN / 2) * k
    if nacht:
        glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for r, a in ((4.4, 40), (3.6, 70)):
            gd.ellipse((cx - r * k, cy - r * k, cx + r * k, cy + r * k), fill=(255, 226, 120, a))
        img.alpha_composite(glow)
    d.line([(cx, 0), (cx, cy - 2.6 * k)], fill=(150, 120, 90, 255), width=int(0.5 * k))
    rot = -90 + (8 if phase else -6)
    aussen, innen = (3.4, 1.45) if phase else (3.6, 1.5)
    pts = [(cx + x * k - 4.5 * k, cy + y * k - 4.5 * k)
           for x, y in icons.star_points(4.5, 4.5, aussen + 0.6, innen + 0.4, rot=rot)]
    d.polygon(pts, fill=(196, 140, 30, 255))
    pts = [(cx + x * k - 4.5 * k, cy + y * k - 4.5 * k)
           for x, y in icons.star_points(4.5, 4.5, aussen, innen, rot=rot)]
    d.polygon(pts, fill=(255, 222, 92, 255) if nacht else (250, 204, 64, 255))
    if phase:
        d.ellipse((cx - 1.4 * k, cy - 1.6 * k, cx - 0.2 * k, cy - 0.4 * k), fill=(255, 248, 210, 255))
        # kleiner Funkel rechts oben
        fx, fy = cx + 3.1 * k, cy - 3.2 * k
        d.line([(fx - 0.9 * k, fy), (fx + 0.9 * k, fy)], fill=(255, 250, 220, 255), width=int(0.45 * k))
        d.line([(fx, fy - 0.9 * k), (fx, fy + 0.9 * k)], fill=(255, 250, 220, 255), width=int(0.45 * k))
    else:
        d.ellipse((cx - 1.2 * k, cy - 1.4 * k, cx - 0.2 * k, cy - 0.4 * k), fill=(255, 238, 170, 255))
    img = img.resize((W // 8, H // 8), Image.Resampling.LANCZOS)
    return hud._clean_alpha(img, cut=60, boost=1.3)


# ---- Wetterbilder (14 px) ---------------------------------------------------------------------
def _wetter(name: str) -> Image.Image:
    c = icons.Canvas(ICON, GS)
    c.k *= ICON / 14.0
    o = (150, 160, 176, 255)
    if name == "sonne":
        for i in range(8):
            a = math.radians(i * 45 + 22.5)
            c.line([(7 + 4.6 * math.cos(a), 7 + 4.6 * math.sin(a)),
                    (7 + 6.2 * math.cos(a), 7 + 6.2 * math.sin(a))], icons.GELB_D, 1.1)
        c.ellipse(3.0, 3.0, 11.0, 11.0, icons.GELB, icons.GELB_D, 0.7)
        c.ellipse(4.8, 4.4, 6.6, 6.2, (255, 240, 170, 255))
    elif name == "mond":
        c.ellipse(1.6, 1.4, 12.0, 11.8, (255, 226, 120, 255), icons.GELB_D, 0.7)
        c.ellipse(5.2, -0.8, 14.6, 8.6, (0, 0, 0, 0))
        c.poly(icons.star_points(11.2, 10.6, 2.2, 0.9), (255, 236, 160, 255))
    else:
        c.ellipse(0.8, 4.6, 6.4, 10.2, icons.WEISS, o, 0.7)
        c.ellipse(3.6, 1.4, 10.0, 8.4, icons.WEISS, o, 0.7)
        c.ellipse(7.2, 3.8, 13.2, 9.8, icons.WEISS, o, 0.7)
        c.rect(3.6, 6.0, 10.0, 9.6, icons.WEISS)
        if name == "regen":
            for x in (4.0, 7.2, 10.4):
                c.line([(x, 11.2), (x - 0.7, 13.2)], icons.BLAU_D, 0.9)
        elif name == "schnee":
            for x, y in ((4.2, 12.2), (7.4, 12.8), (10.6, 12.2)):
                c.ellipse(x - 0.9, y - 0.9, x + 0.9, y + 0.9, (176, 214, 246, 255), (90, 130, 180, 255), 0.35)
    return c.result(GS)


# ---- Große Ziffern ----------------------------------------------------------------------------
GROSS_SIZE = 51      # Varela Round in Texeln → Versalhöhe ≈ 36 Texel = 12 px
GROSS_CELL = 14      # Zellhöhe in px (1 px Luft oben, 12 px Ziffer, 1 px unten)
GROSS_BASE = 13      # Grundlinie ab Zelloberkante in px


def gross_glyphen() -> tuple[list[tuple[str, Image.Image]], dict[str, int]]:
    """Ziffern mit gleicher Breite (die Uhr zappelt nicht) und ein schmaler Doppelpunkt."""
    font = ImageFont.truetype(str(hud.FONT_FILE), GROSS_SIZE)
    H = GROSS_CELL * TS
    tinte = {}
    for ch in GROSS_ZEICHEN:
        canvas = Image.new("L", (GROSS_SIZE * 3, H), 0)
        ImageDraw.Draw(canvas).text((GROSS_SIZE, GROSS_BASE * TS), ch, font=font, fill=255, anchor="ls")
        bbox = canvas.getbbox()
        mask = canvas.crop((bbox[0], 0, bbox[2], H))
        ink = Image.new("RGBA", mask.size, (255, 255, 255, 0))
        ink.putalpha(mask)
        tinte[ch] = hud._clean_alpha(ink, cut=48, boost=1.35)
    ziffer_w = max(tinte[c].width for c in "0123456789")
    # Vorschub = Breite der breitesten Ziffer + gut 1 px Luft (Minecraft zählt 1 px dazu)
    adv_ziffer = math.ceil((ziffer_w + 1) / TS) + 1
    glyphen, adv = [], {}
    for ch in GROSS_ZEICHEN:
        ink = tinte[ch]
        a = adv_ziffer if ch.isdigit() else math.ceil((ink.width + 2 * TS) / TS) + 1
        zelle = Image.new("RGBA", (a * TS, H), (0, 0, 0, 0))
        frei = TS * (a - 1) - ink.width        # Platz links und rechts vom Strich (in Texeln)
        lsb = max(0, frei // 2)
        zelle.alpha_composite(ink, (lsb, 0))
        if lsb + ink.width < TS * a - 3:
            # unsichtbares Pixel ganz rechts: Minecraft misst die Breite an der rechtesten Spalte
            zelle.putpixel((TS * a - 4, GROSS_BASE * TS - 1), (255, 255, 255, 1))
        assert hud.mc_advance(zelle, 1.0 / TS) == a, (ch, hud.mc_advance(zelle, 1.0 / TS), a)
        glyphen.append((ch, zelle))
        adv[ch] = a
    return glyphen, adv


# ---- Register --------------------------------------------------------------------------------
class Glyphen:
    """Vergibt Zeichen ab U+E400 und sammelt die Bitmap-Provider der Schrift pfotenhain:hud/brett."""

    def __init__(self):
        self.next = 0xE400
        self.provider: list[dict] = []
        self.glyphs: dict[str, dict] = {}

    def blatt(self, name: str, top: int, teile: list[tuple[str, Image.Image]], tex: Path, scale=GS):
        cell_w = max(img.width for _, img in teile)
        # Unten durchsichtig auffüllen, falls die Glyphe sonst kleiner als ihr ascent wäre
        cell_h = max(max(img.height for _, img in teile), ascent_oben(top) * scale)
        sheet = Image.new("RGBA", (cell_w * len(teile), cell_h), (0, 0, 0, 0))
        chars = ""
        for i, (key, img) in enumerate(teile):
            ch = chr(self.next)
            self.next += 1
            cell = Image.new("RGBA", (cell_w, cell_h), (0, 0, 0, 0))
            cell.alpha_composite(img, (0, 0))
            sheet.alpha_composite(cell, (i * cell_w, 0))
            self.glyphs[key] = {"char": ch, "adv": hud.mc_advance(cell, 1.0 / scale), "width": img.width // scale}
            chars += ch
        tex.mkdir(parents=True, exist_ok=True)
        sheet.save(tex / f"{name}.png", optimize=True)
        height = cell_h // scale
        a = ascent_oben(top)
        assert a <= height, (name, a, height)
        self.provider.append({"type": "bitmap", "file": f"{NS}:font/brett/{name}.png",
                              "height": height, "ascent": a, "chars": [chars]})


def build(assets: Path, grid: list[str], space_hud: dict, space_text: dict, advances: dict) -> dict:
    """Erzeugt Texturen und Schriften des Brettchens; gibt den Abschnitt "brett" für hud-layout.json zurück."""
    tex = assets / NS / "textures" / "font" / "brett"
    fonts = assets / NS / "font" / "hud"
    fonts.mkdir(parents=True, exist_ok=True)

    g = Glyphen()
    voll = brett_bild(4 * CAP)
    g.blatt("brett", 0, _streifen(voll), tex)
    g.blatt("zweig", BRETT_TOP - 3, [("zweig", blatt_zweig())], tex)
    g.blatt("trenner", TRENNER_TOP, [("trenner", trenner_bild())], tex)
    g.blatt("stern", STERN_TOP, [(f"stern.{'n' if n else ''}{p}", stern_bild(p, n))
                                 for n in (False, True) for p in (0, 1)], tex)
    g.blatt("wetter", ICON_TOP, [(f"wetter.{w}", _wetter(w)) for w in WETTER], tex)

    # große Ziffern: eigene Bitmap-Schrift, Zelle GROSS_CELL px hoch
    gross, gross_adv = gross_glyphen()
    cw = max(img.width for _, img in gross)
    sheet = Image.new("RGBA", (cw * len(gross), GROSS_CELL * TS), (0, 0, 0, 0))
    for i, (_, img) in enumerate(gross):
        sheet.alpha_composite(img, (i * cw, 0))
    sheet.save(tex / "ziffern.png", optimize=True)
    a_gross = ascent_oben(GROSS_CAPS - (GROSS_BASE - GROSS_HOEHE))
    assert a_gross <= GROSS_CELL
    _dump(fonts / "brett_gross.json", {"providers": [
        {"type": "bitmap", "file": f"{NS}:font/brett/ziffern.png", "height": GROSS_CELL, "ascent": a_gross,
         "chars": ["".join(ch for ch, _ in gross)]}]})

    _dump(fonts / "brett.json", {"providers": [space_hud] + g.provider})

    def text_font(name: str, caps_top: int) -> str:
        a = ascent_oben(caps_top - (hud.BASE - 7))
        assert a <= hud.CELL, (name, a)
        _dump(fonts / f"{name}.json", {"providers": [space_text, {
            "type": "bitmap", "file": f"{NS}:font/text.png", "height": hud.CELL, "ascent": a, "chars": grid}]})
        return f"{NS}:hud/{name}"

    return {
        "fonts": {"brett": f"{NS}:hud/brett", "gross": f"{NS}:hud/brett_gross",
                  "z1": text_font("brett_z1", Z1_CAPS), "z2": text_font("brett_z2", Z2_CAPS),
                  "ampm": text_font("brett_ampm", AMPM_CAPS)},
        "glyphs": g.glyphs,
        "gross": dict(sorted(gross_adv.items())),
        "strips": list(STRIPS),
        "cap": CAP,
        "abstand": {"links": PAD_L, "icon": ICON_GAP, "teil": TEIL_GAP, "ampm": AMPM_GAP, "rechts": PAD_R},
        "icon": ICON,
        "raster": RASTER,
        "min": MIN_BREITE,
        "stern": {"x": list(STERN_X), "breite": STERN},
        "zweig": -(CAP + 2),
        "farben": FARBEN,
    }


def _dump(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=True, indent=1) + "\n", "utf-8")


# ---- Aufbau (gleicher Algorithmus wie im Plugin: dev.pfotenhain.hud.BrettComposer) -----------
class Setzer:
    """Baut das Brettchen als Liste von (Schrift, Text, Farbe) wie der Bossbar-Titel im Plugin."""

    def __init__(self, layout: dict):
        self.L = layout
        self.B = layout["brett"]
        self.adv = layout["advances"]
        self.colored = set(layout["colored"])
        self.spaces = {int(k): v for k, v in layout["spaces"].items()}
        self.segs: list[tuple[str, str, str]] = []
        self.pen = 0

    def breite(self, s: str) -> int:
        return sum(self.adv.get(ch, self.adv["?"]) for ch in s)

    def _emit(self, font, text, color, adv):
        self.segs.append((font, text, color))
        self.pen += adv

    def _move(self, x: int):
        d = x - self.pen
        if d == 0:
            return
        out, rest = "", d
        for v in sorted((k for k in self.spaces if (k < 0) == (d < 0)), key=abs, reverse=True):
            while abs(rest) >= abs(v) and (rest < 0) == (v < 0):
                out += self.spaces[v]
                rest -= v
        assert rest == 0
        self._emit(self.B["fonts"]["brett"], out, "#ffffff", d)

    def _glyph(self, key):
        g = self.B["glyphs"][key]
        self._emit(self.B["fonts"]["brett"], g["char"], "#ffffff", g["adv"])

    def _text(self, font, s, color):
        cur, cur_col = "", None
        for ch in s:
            col = "#ffffff" if ch in self.colored else color
            if col != cur_col and cur:
                self._emit(font, cur, cur_col, self.breite(cur))
                cur = ""
            cur_col = col
            cur += ch
        if cur:
            self._emit(font, cur, cur_col, self.breite(cur))

    def _gross(self, s, color):
        self._emit(self.B["fonts"]["gross"], s, color, sum(self.B["gross"][c] for c in s))

    def _brett(self, w):
        cap = self.B["cap"]
        self._move(0)
        self._glyph("brett.l")
        self._move(cap)
        rest = w - 2 * cap
        for s in sorted(self.B["strips"], reverse=True):
            while rest >= s:
                self._glyph(f"brett.m{s}")
                rest -= s
                self._move(w - cap - rest)
        self._move(w - cap)
        self._glyph("brett.r")

    def breite_brett(self, zeit, ampm, tag, eicheln) -> tuple[int, int]:
        B, A = self.B, self.B["abstand"]
        zeit_w = sum(B["gross"][c] for c in zeit)
        ampm_w = A["ampm"] + self.breite(ampm) if ampm else 0
        inhalt = (A["links"] + B["icon"] + A["icon"] + zeit_w + ampm_w + A["teil"]
                  + B["glyphs"]["trenner"]["width"] + A["teil"]
                  + max(self.breite(tag), self.breite(eicheln)) + A["rechts"])
        r = B["raster"]
        w = max(B["min"], -(-inhalt // r) * r)
        return w, (w - inhalt) // 2

    def compose(self, wetter, zeit, ampm, tag, eicheln, phase, nacht):
        B, A, F = self.B, self.B["abstand"], self.B["farben"]
        self.segs, self.pen = [], 0
        w, off = self.breite_brett(zeit, ampm, tag, eicheln)
        self._brett(w)
        x = off + A["links"]
        self._move(x)
        self._glyph(f"wetter.{wetter}")
        x += B["icon"] + A["icon"]
        self._move(x)
        self._gross(zeit, F["zeit"])
        x += sum(B["gross"][c] for c in zeit)
        if ampm:
            x += A["ampm"]
            self._move(x)
            self._text(B["fonts"]["ampm"], ampm, F["ampm"])
            x += self.breite(ampm)
        x += A["teil"]
        self._move(x)
        self._glyph("trenner")
        x += B["glyphs"]["trenner"]["width"] + A["teil"]
        self._move(x)
        self._text(B["fonts"]["z1"], tag, F["tag"])
        self._move(x)
        self._text(B["fonts"]["z2"], eicheln, F["eicheln"])
        for i, sx in enumerate(B["stern"]["x"]):
            self._move(sx if sx >= 0 else w + sx)
            p = phase if i == 0 else 1 - phase
            self._glyph(f"stern.{'n' if nacht else ''}{p}")
        self._move(w)
        return self.segs


BEISPIELE = {
    "brett_tag": dict(wetter="sonne", zeit="14:30", ampm="", tag="Mi. 17. Dez.", eicheln="{eichel} 1.234",
                      phase=0, nacht=False),
    "brett_nacht": dict(wetter="mond", zeit="23:05", ampm="", tag="Sa. 3. Mai", eicheln="{eichel} 52.480",
                        phase=1, nacht=True),
    "brett_regen_en": dict(wetter="regen", zeit="9:41", ampm="AM", tag="Wed, Dec 17", eicheln="{eichel} 870",
                           phase=0, nacht=False),
    "brett_schnee": dict(wetter="schnee", zeit="07:00", ampm="", tag="Fr. 26. Dez.", eicheln="{eichel} 0",
                         phase=1, nacht=False),
}


def vorschau(root: Path, assets: Path, layout_file: Path, golden_file: Path):
    """Bilder dist/vorschau/brett_*.png und die Golden-Datei für den Test im Plugin."""
    from . import vorschau as v
    layout = json.loads(layout_file.read_text("utf-8"))
    fonts = v.FontSet(assets)
    out = root / "dist" / "vorschau"
    out.mkdir(parents=True, exist_ok=True)
    s = Setzer(layout)
    golden = []
    for key, ex in BEISPIELE.items():
        ex = dict(ex, eicheln=ex["eicheln"].replace("{eichel}", layout["icons"]["eichel"]))
        segs = s.compose(**ex)
        golden.append({"id": key, **ex, "segments": [list(sg) for sg in segs]})
        for sc in (2, 3):
            v.render(segs, fonts, scale=sc, line_top=TITEL_Y, gui_h=120).convert("RGB").save(out / f"{key}_gui{sc}.png")
    golden_file.parent.mkdir(parents=True, exist_ok=True)
    golden_file.write_text(json.dumps({"bretter": golden}, ensure_ascii=True, indent=1) + "\n", "utf-8")
