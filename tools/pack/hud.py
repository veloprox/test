"""Dialogbox für Java: Sprechblase, Namensschild, Antworten, Schriften und das Layout fürs Plugin.

Die Box wird als Actionbar-Text angezeigt. Bitmap-Glyphen mit eigenem "ascent" verschieben Teile nach
oben und unten, Leerzeichen-Glyphen mit negativer Breite schieben den Stift zurück.

Regeln von Minecraft, die das Layout bestimmen:
  * Actionbar: Zeilen-Oberkante liegt 72 GUI-Pixel über dem unteren Bildschirmrand.
  * Bitmap-Glyphe: Oberkante = Zeile + 7 - ascent, und ascent <= height.
  * Vorschub einer Bitmap-Glyphe = (int)(0.5 + breite_texel * skala) + 1,
    breite_texel = rechteste nicht-transparente Spalte + 1.
  * Eine Glyphenzelle passt nur in ein Schriftblatt von 256 x 256 Texeln. Bei 4 Texeln je Pixel sind
    das 64 Pixel. Große Bilder bestehen deshalb aus mehreren Stücken.
  * Texel mit weniger als 10 % Deckkraft zeichnet das Spiel gar nicht.
Alle Zahlen landen in hud-layout.json, damit das Plugin exakt dieselben Breiten benutzt.

Aussehen: eine weiche, helle Sprechblase ohne Rahmen. Unter ihr schaut ein Streifen in der Farbe der
Figur hervor, dieselbe Farbe haben Namensschild und Weiter-Pfeil. Diese Teile sind im Bild weiß und
werden erst im Spiel eingefärbt.
"""
from __future__ import annotations

import hashlib
import json
import math
import shutil
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image

from . import icons, schrift
from .formen import Blatt, D, dreieck
from .schrift import BASE, CELL, TEIL, VERSAL, mc_advance

NS = "pfotenhain"
STAND = "hud-stand.txt"
ACTIONBAR_TOP = -72  # Oberkante der Actionbar-Zeile relativ zum unteren Rand


def ascent_for(cell_top: int) -> int:
    """ascent, damit die Oberkante der Glyphenzelle bei cell_top (relativ zum unteren Rand) liegt."""
    return ACTIONBAR_TOP + 7 - cell_top


# ---- Layout der Box (GUI-Pixel; x ab linkem Rand der Blase, y ab unterem Bildschirmrand) ---------
BLASE_W, BLASE_TOP, BLASE_H = 246, -87, 57
LIPPE = 2.4                           # so weit schaut die Farbe der Figur unten hervor
LINE_CAPS = (-72, -60, -48)           # Oberkante der Großbuchstaben pro Zeile
TEXT_X, TEXT_W = 18, 210
SCHILD_X, SCHILD_TOP, SCHILD_H, SCHILD_PAD = 12, -94.5, 14, 9
SCHILD_RAND = 1.5
PFEIL_X, PFEIL_Y, PFEIL_HUB = 225, -37.5, (0.0, 1.0)
ANTWORT_CAPS, ANTWORT_ZEILE, ANTWORT_MAX = -91, 11, 4   # unterste Zeile, Zeilenabstand, höchstens so viele
ANTWORT_OBEN, ANTWORT_UNTEN = 5, 6    # Luft über den Großbuchstaben und unter der Grundlinie
ANTWORT_RECHTS, ANTWORT_MIN = BLASE_W - 6, 56
ANTWORT_PAD_L, ANTWORT_PAD_R = 21, 11
BAND_RAND, BAND_H = 5, 11             # Markierung hinter der gewählten Antwort
ZEIGER_X, ZEIGER_HUB = 9, 1
STRIPS = (1, 2, 4, 8, 16, 32)

# ---- Menütitel: dasselbe Namensschild auf dem oberen Rand eines Menüs ----------------------------
# Minecraft schreibt den Titel ab (8, 6), gemessen von der linken oberen Ecke des Menüs, und ohne Schatten.
# Zeilen-Oberkante und Schild liegen hier anders als in der Dialogbox, deshalb gibt es eigene Schriften mit
# anderem ascent; die Bilder sind dieselben.
MENUE_ZEILE = (8, 6)
MENUE_SCHILD_X, MENUE_SCHILD_TOP = 10, -7.5     # linke und obere Kante des Schilds im Menü
MENUE_SCHILD_MAX, MENUE_PAD_ENG = 156, 6        # so breit wird es höchstens; Rand links und rechts bei langen Titeln
MENUE_FARBE = "#b98556"                         # Menüs, die zu keiner Figur gehören
# Der Titel zeichnet auch die Felder: Er deckt die Reihen mit der Farbe der Tafel zu und setzt Felder und Kacheln
# nur dorthin, wo etwas liegt. Minecraft zeichnet den Titel über den Hintergrund, die Gegenstände darüber.
MENUE_FELD = (7, 17)                            # linke obere Ecke des ersten Felds
MENUE_REIHEN = 6
MENUE_KACHEL_HELL = {"rand": 40, "flaeche": 70}  # so viel Prozent Creme kommen zur Farbe der Figur
assert (MENUE_SCHILD_TOP - SCHILD_TOP) % 1 == 0  # sonst passen die Bilder der Dialogbox nicht


def menue_ascent(cell_top: int) -> int:
    """ascent im Menütitel für eine Zelle, die in der Dialogbox bei cell_top beginnt."""
    return MENUE_ZEILE[1] + 7 - (cell_top + int(MENUE_SCHILD_TOP - SCHILD_TOP))


# ---- Farben --------------------------------------------------------------------------------------
CREME_OBEN, CREME_UNTEN = (255, 253, 245), (255, 247, 228)
MARKER, ZEIGER = (255, 224, 134), (226, 106, 62)
WEISS = (255, 255, 255)
COLORS = {
    "text": "#5e4634",
    "choice": "#5e4634",
    "choice_selected": "#5e4634",
    "name": "#ffffff",
    "ohne": "#d9b78c",                # Streifen und Pfeil, wenn niemand spricht
}


def choice_caps_top(k_from_bottom: int) -> int:
    return ANTWORT_CAPS - ANTWORT_ZEILE * k_from_bottom


def antwort_top(n: int) -> int:
    return choice_caps_top(n - 1) - ANTWORT_OBEN


ANTWORT_BOTTOM = ANTWORT_CAPS + VERSAL + ANTWORT_UNTEN


# ---- Glyphen-Register ----------------------------------------------------------------------------
@dataclass
class HudSheet:
    name: str
    height: int        # px (inkl. transparentem Rand unten)
    ascent: int
    cell_w: int        # Texel
    cells: list = field(default_factory=list)  # (char, Image)


class Hud:
    """Vergibt Zeichen für Bildstücke und schreibt sie als Bitmap-Provider."""

    def __init__(self, ordner: str, erstes: int = 0xE000, ascent=ascent_for):
        self.ordner = ordner
        self.next_char = erstes
        self.ascent = ascent
        self.sheets: list[HudSheet] = []
        self.glyphs: dict[str, dict] = {}

    def sheet(self, name: str, top: int, pieces: list[tuple[str, Image.Image]]):
        """Bildstücke, deren Oberkante bei top liegt. Unten wird aufgefüllt, bis ascent <= height gilt."""
        a = self.ascent(top)
        cell_w = max(img.width for _, img in pieces)
        height = max(a, math.ceil(max(img.height for _, img in pieces) / D))
        assert cell_w <= 256 and height * D <= 256, (name, cell_w, height * D)
        sheet = HudSheet(name, height, a, cell_w)
        for key, img in pieces:
            ch = chr(self.next_char)
            self.next_char += 1
            cell = Image.new("RGBA", (cell_w, height * D), (0, 0, 0, 0))
            cell.alpha_composite(img, (0, 0))
            sheet.cells.append((ch, cell))
            self.glyphs[key] = {"char": ch, "adv": mc_advance(cell, 1 / D), "width": img.width // D}
        self.sheets.append(sheet)

    def write(self, tex: Path) -> list[dict]:
        """Speichert die Bilder und gibt ihre Provider zurück."""
        (tex / self.ordner).mkdir(parents=True, exist_ok=True)
        for s in self.sheets:
            img = Image.new("RGBA", (s.cell_w * len(s.cells), s.height * D), (0, 0, 0, 0))
            for i, (_, cell) in enumerate(s.cells):
                img.alpha_composite(cell, (i * s.cell_w, 0))
            img.save(tex / self.ordner / f"{s.name}.png", optimize=True)
        return [self.provider(s, s.ascent) for s in self.sheets]

    def provider(self, s: HudSheet, ascent: int) -> dict:
        assert ascent <= s.height, (s.name, ascent)
        return {"type": "bitmap", "file": f"{NS}:font/{self.ordner}/{s.name}.png",
                "height": s.height, "ascent": ascent, "chars": ["".join(ch for ch, _ in s.cells)]}


class Streifen:
    """Ein Element mit fester Höhe und beliebiger Breite: linkes und rechtes Ende, dazwischen Streifen.

    kappe: Breite der Enden, rand: so weit ragt das Bild (Schatten, Rand) auf beiden Seiten heraus."""

    def __init__(self, hud: Hud, strips=STRIPS):
        self.hud, self.strips = hud, strips
        self.maße: dict[str, dict] = {}

    def dazu(self, name: str, top: int, bild: Image.Image, kappe: int, rand: int):
        W, H = bild.size
        k = kappe * D
        teile = [(f"{name}.l", bild.crop((0, 0, k, H))), (f"{name}.r", bild.crop((W - k, 0, W, H)))]
        spalte = bild.crop((W // 2, 0, W // 2 + 1, H))
        for s in self.strips:
            st = Image.new("RGBA", (s * D, H), (0, 0, 0, 0))
            for x in range(s * D):
                st.paste(spalte, (x, 0))
            teile.append((f"{name}.m{s}", st))
        self.hud.sheet(name, top, teile)
        self.maße[name] = {"cap": kappe, "rand": rand}


def stuecke(hud: Hud, name: str, blatt: Blatt, breite: int) -> list[list]:
    """Zerlegt ein Bild in Stücke zu je breite Pixeln; gibt [Glyphe, x] für jedes Stück zurück."""
    out, teile = [], []
    for i in range(math.ceil(blatt.b / breite)):
        b = min(breite, blatt.b - i * breite)
        teile.append((f"{name}.{i}", blatt.ausschnitt(blatt.x0 + i * breite, blatt.y0, b, blatt.h)))
        out.append([f"{name}.{i}", int(blatt.x0) + i * breite])
    hud.sheet(name, int(blatt.y0), teile)
    return out


# ---- Formen --------------------------------------------------------------------------------------
def blase_punkte(dy=0.0, schmaler=0.0):
    """Umriss der Sprechblase: ein weiches Kissen, dessen Kanten ganz leicht schwingen."""
    a, c = BLASE_W / 2, BLASE_H / 2
    out = []
    for i in range(1440):
        w = 2 * math.pi * i / 1440
        co, si = math.cos(w), math.sin(w)
        n = 7 + .9 * math.sin(2 * w + .6)
        x = math.copysign(abs(co) ** (2 / n), co) * a
        y = math.copysign(abs(si) ** (2 / n), si) * c
        u = x / a
        y += (.55 * math.sin(2.6 * u + .4) + .35 * math.sin(5.1 * u + 1.7)) * (1 if si < 0 else -.8)
        out.append((a + x * (1 - schmaler / a), BLASE_TOP + c + y + dy))
    return out


def blase_hinten() -> Blatt:
    """Streifen in der Farbe der Figur (weiß, wird eingefärbt) mit weichem Schatten."""
    b = Blatt(-1, -66, 248, 44)
    b.schatten(b.flaeche(blase_punkte(LIPPE, schmaler=3)), dy=1.7, weich=1.2, alpha=.42)
    b.farbe(b.flaeche(blase_punkte(LIPPE)), WEISS)
    return b


def blase_vorn() -> Blatt:
    b = Blatt(-1, -89, 248, 60)
    b.verlauf(b.flaeche(blase_punkte()), CREME_OBEN, CREME_UNTEN, BLASE_TOP, BLASE_TOP + BLASE_H)
    return b


def menue_felder(tex: Path) -> tuple[list[dict], dict[str, dict]]:
    """Leere Reihe, Feld und Kachel für jede Reihe eines Menüs; gibt Provider und Glyphen zurück."""
    from . import menues  # erst hier: menues.py benutzt Teile dieses Moduls
    rand, innen = menues.kachel()
    luft = (menues.KACHEL - 18) // 2
    bilder = {"leer": (menues.leere_reihe(), 18, 0), "feld": (menues.feld(), 18, 0),
              "kachel_rand": (rand, menues.KACHEL, luft), "kachel": (innen, menues.KACHEL, luft)}
    provider, glyphen, cp = [], {}, 0xE500
    (tex / "menue").mkdir(parents=True, exist_ok=True)
    for name, (bild, hoch, hinaus) in bilder.items():
        bild.save(tex / "menue" / f"{name}.png", optimize=True)
        for r in range(MENUE_REIHEN):
            oben = MENUE_FELD[1] + 18 * r - hinaus
            provider.append({"type": "bitmap", "file": f"{NS}:font/menue/{name}.png", "height": hoch,
                             "ascent": MENUE_ZEILE[1] + 7 - oben, "chars": [chr(cp)]})
            glyphen[f"{name}{r}"] = {"char": chr(cp), "adv": mc_advance(bild, hoch / bild.height),
                                     "width": round(bild.width * hoch / bild.height)}
            cp += 1
    return provider, glyphen


def _antwort_form(b: Blatt, w: float, n: int, dy=0.0, schmaler=0.0):
    top = antwort_top(n)
    return b.kissen(schmaler, top + dy, w - 2 * schmaler, ANTWORT_BOTTOM - top, ex=15, ey=11, n=2.7)


def antwort_bilder(n: int, w=60) -> tuple[Image.Image, Image.Image]:
    """Antwortblase für n Zeilen: Streifen mit Schatten, davor die helle Fläche."""
    top = antwort_top(n)
    h = ANTWORT_BOTTOM - top + 7
    hinten = Blatt(0, top, w, h)
    hinten.schatten(_antwort_form(hinten, w, n, 1.9, schmaler=2.5), dy=1.5, weich=1.0, alpha=.40)
    hinten.farbe(_antwort_form(hinten, w, n, 1.9), WEISS)
    vorn = Blatt(0, top, w, h)
    vorn.farbe(_antwort_form(vorn, w, n), CREME_OBEN)
    return hinten.bild, vorn.bild


def schild_bilder(w=48) -> tuple[Image.Image, Image.Image]:
    """Namensschild: heller Rand mit Schatten, darin die eingefärbte Fläche."""
    top = math.floor(SCHILD_TOP - SCHILD_RAND)
    rand = Blatt(-4, top, w + 8, SCHILD_H + 8)
    r = rand.rund(-SCHILD_RAND, SCHILD_TOP - SCHILD_RAND, w + 2 * SCHILD_RAND, SCHILD_H + 2 * SCHILD_RAND, 99)
    rand.schatten(rand.rund(0, SCHILD_TOP - SCHILD_RAND, w, SCHILD_H + 2 * SCHILD_RAND, 99), dy=1.1, weich=.8, alpha=.34)
    rand.farbe(r, CREME_OBEN)
    innen = Blatt(0, top, w, SCHILD_H + 8)
    innen.farbe(innen.rund(0, SCHILD_TOP, w, SCHILD_H, 99), WEISS)
    return rand.bild, innen.bild


def band_bild(w=24) -> Image.Image:
    b = Blatt(0, 0, w, BAND_H)
    b.farbe(b.rund(0, 0, w, BAND_H, 99), MARKER)
    return b.bild


def zeiger_bild() -> Image.Image:
    b = Blatt(0, 0, 8, BAND_H)
    b.farbe(b.vieleck(dreieck(3.6, BAND_H / 2, 2.1, 0), .95), ZEIGER)
    return b.bild


def pfeil_bild(hub: float) -> Blatt:
    b = Blatt(PFEIL_X - 6, math.floor(PFEIL_Y) - 6, 12, 13)
    b.farbe(b.vieleck(dreieck(PFEIL_X, PFEIL_Y + hub, 2.6, 90), 1.25), WEISS)
    return b


def build(assets: Path, plugin_resources: Path, spielschrift=True) -> dict:
    """Erzeugt Texturen + Font-JSONs unter assets/pfotenhain und hud-layout.json fürs Plugin.

    spielschrift=False lässt Menüs, Chat und Schildern die Schrift von Minecraft."""
    tex = assets / NS / "textures" / "font"
    fonts = assets / NS / "font" / "dialog"
    for alt in (tex, fonts, fonts.parent / "hud", fonts.parent / "menue"):   # nichts Altes übrig lassen
        shutil.rmtree(alt, ignore_errors=True)
    fonts.mkdir(parents=True)

    # Text: ein Satz Glyphen, je Zeile eine Schrift mit eigenem ascent
    glyphen = schrift.glyphen()
    space_text = schrift.abstand_provider(True)

    def text_font(datei: Path, blaetter: list[dict], ascent: int) -> str:
        assert all(ascent <= b["height"] for b in blaetter), (datei, ascent)
        _dump(datei, {"providers": [space_text] + [
            {**b, "file": f"{NS}:font/text/{b['file']}", "ascent": ascent} for b in blaetter]})
        return f"{NS}:{datei.parent.name}/{datei.stem}"

    flach = schrift.blaetter(glyphen, CELL, tex / "text", "zeile")
    line_fonts = [text_font(fonts / f"z{i}.json", flach, ascent_for(caps - (BASE - VERSAL)))
                  for i, caps in enumerate(LINE_CAPS, 1)]
    choice_fonts = []
    for k in range(ANTWORT_MAX):
        oben = choice_caps_top(k) - (BASE - VERSAL)
        a = ascent_for(oben)
        blaetter = schrift.blaetter(glyphen, a, tex / "text", f"antwort{k + 1}")
        choice_fonts.append(text_font(fonts / f"a{k + 1}.json", blaetter, a))
        if k == 0:       # der Name im Schild steht so hoch wie die unterste Antwort
            menue_text = text_font(assets / NS / "font" / "menue" / "titel.json", blaetter, menue_ascent(oben))

    # Dieselben Buchstaben als Standardschrift des Spiels
    spiel = assets / "minecraft" / "font" / "default.json"
    if spielschrift:
        _dump(spiel, schrift.spielschrift(tex / "text", f"{NS}:font/text/")[0])
    else:
        spiel.unlink(missing_ok=True)

    # Bilder
    hud = Hud("dialog")
    streifen = Streifen(hud)
    hinten = stuecke(hud, "blase_hinten", blase_hinten(), 62)
    vorn = stuecke(hud, "blase_vorn", blase_vorn(), 62)
    top = math.floor(SCHILD_TOP - SCHILD_RAND)
    rand, innen = schild_bilder()
    streifen.dazu("schild_rand", top, rand, kappe=14, rand=4)
    streifen.dazu("schild", top, innen, kappe=10, rand=0)
    for n in range(1, ANTWORT_MAX + 1):
        h, v = antwort_bilder(n)
        streifen.dazu(f"antwort{n}_hinten", antwort_top(n), h, kappe=18, rand=0)
        streifen.dazu(f"antwort{n}_vorn", antwort_top(n), v, kappe=16, rand=0)
    for k in range(ANTWORT_MAX):
        oben = choice_caps_top(k) - (BAND_H - VERSAL) // 2
        streifen.dazu(f"band{k + 1}", oben, band_bild(), kappe=6, rand=0)
        hud.sheet(f"zeiger{k + 1}", oben, [(f"zeiger{k + 1}", zeiger_bild())])
    pfeile = [pfeil_bild(h) for h in PFEIL_HUB]
    hud.sheet("pfeil", int(pfeile[0].y0), [(f"pfeil.{i}", p.bild) for i, p in enumerate(pfeile)])

    abstand = schrift.abstand_provider(False)
    _dump(fonts / "hud.json", {"providers": [abstand] + hud.write(tex)})
    felder, feld_glyphen = menue_felder(tex)
    _dump(assets / NS / "font" / "menue" / "schild.json", {"providers": [abstand] + felder + [
        hud.provider(s, menue_ascent(ascent_for(0) - s.ascent)) for s in hud.sheets if s.name in ("schild_rand", "schild")]})

    layout = {
        "version": 2,
        "teil": TEIL,
        "fonts": {"hud": f"{NS}:dialog/hud", "lines": line_fonts, "name": choice_fonts[0], "choices": choice_fonts},
        "spaces": {str(v): c for v, c in sorted(schrift.abstaende().items())},
        "advances": schrift_breiten(glyphen),
        "kern": schrift.kern_kurz(schrift.unterschneidung([g.ch for g in glyphen])),
        "vorlauf": schrift.VORLAUF,
        "colored": sorted(g.ch for g in glyphen if g.farbig),
        "icons": {name: ch for name, (ch, _f, _c) in icons.ICONS.items() if name.isascii()},
        "glyphs": hud.glyphs,
        "strips": list(STRIPS),
        "strip": streifen.maße,
        "panel": {"width": BLASE_W, "back": hinten, "front": vorn},
        "text": {"x": TEXT_X, "width": TEXT_W, "lines": len(LINE_CAPS)},
        "plate": {"x": SCHILD_X, "pad": SCHILD_PAD},
        "arrow": {"x": int(pfeile[0].x0), "frames": [f"pfeil.{i}" for i in range(len(pfeile))]},
        "choices": {"right": ANTWORT_RECHTS, "max": ANTWORT_MAX, "min": ANTWORT_MIN, "pad_left": ANTWORT_PAD_L,
                    "pad_right": ANTWORT_PAD_R, "band": BAND_RAND, "pointer": ZEIGER_X, "step": ZEIGER_HUB},
        "colors": COLORS,
        "menue": {"fonts": {"schild": f"{NS}:menue/schild", "text": menue_text}, "x": MENUE_SCHILD_X - MENUE_ZEILE[0],
                  "max": MENUE_SCHILD_MAX, "pad": SCHILD_PAD, "pad_eng": MENUE_PAD_ENG, "farbe": MENUE_FARBE,
                  "glyphs": feld_glyphen, "feld_x": MENUE_FELD[0] - MENUE_ZEILE[0],
                  "kachel": feld_glyphen["kachel0"]["width"], "creme": "#%02x%02x%02x" % CREME_OBEN,
                  "hell": MENUE_KACHEL_HELL},
    }
    from . import brett  # erst hier: brett.py benutzt Teile dieses Moduls
    layout["brett"] = brett.build(assets, flach, glyphen)
    plugin_resources.mkdir(parents=True, exist_ok=True)
    datei = plugin_resources / "hud-layout.json"
    _dump(datei, layout)
    # Daran erkennt das Plugin beim Start, ob das Paket zu seinem Layout gehört
    (assets / NS / STAND).write_text(hashlib.sha1(datei.read_bytes()).hexdigest() + "\n", "utf-8")
    return layout


def schrift_breiten(glyphen) -> dict[str, list[int]]:
    """Zeichen → [Breite, was nach der Glyphe noch nachzurücken ist], beides in Viertelpixeln."""
    out = {g.ch: [g.breite, g.breite - TEIL * g.vorschub] for g in glyphen}
    out[" "] = out["\u00a0"] = [schrift.leerzeichen(), 0]
    return dict(sorted(out.items()))


def _dump(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=True, indent=1) + "\n", "utf-8")
