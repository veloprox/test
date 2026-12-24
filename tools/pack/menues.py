"""Menüs, Schnellleiste, Truhen und Fässer im Stil von Pfotenhain (eigene Bilder, keine fremden Assets).

* Menüs: Truhe und Fass (gui/container/generic_54.png), das eigene Inventar (inventory.png) und das Feld der
  Werkbank (crafting_table.png). Sie sehen aus wie die Sprechblase: eine helle, weiche Tafel, unter der ein
  Streifen in Honiggelb hervorschaut, und weiche Mulden für die Gegenstände. Die Bilder haben vier Texel je
  GUI-Pixel (1024 × 1024 statt 256 × 256), Minecraft rechnet nur mit Anteilen des Bildes.
  Alle Felder liegen genau dort, wo Minecraft die Gegenstände zeichnet (Koordinaten aus
  ChestMenu/InventoryMenu/CraftingMenu):
  Truhe: Felder bei (8 + 18·Spalte, 18 + 18·Reihe), das Inventar darunter. Der Bildschirm zeichnet
  die oberen Reihen·18 + 17 Pixel ab v = 0 und den Inventarteil (96 Pixel) ab v = 126.
  Inventar: Rüstung bei (8, 8 + 18·i), Zweithand (77, 62), Werkbank 2×2 bei (98 + 18·j, 18 + 18·i),
  Ergebnis (154, 28), Inventar (8 + 18·j, 84 + 18·i), Schnellleiste (8 + 18·j, 142), die Figur im
  Fenster (26, 8)–(75, 78).
  Werkbank: Raster bei (30 + 18·j, 17 + 18·i), Ergebnis (124, 35), Inventar wie oben. Links vom Raster, bei
  (5, 34), sitzt der Knopf fürs Rezeptbuch.
* Schnellleiste, Zweithand und Auswahl (gui/sprites/hud/hotbar*.png), der Schein auf dem Feld unter der
  Maus (container/slot_highlight_*.png) und die Tafel hinter den Gegenstandstexten (tooltip/*.png).
* Fass (block/barrel_*.png) und Truhe (entity/chest/*.png): warmes Holz mit Messing. Die Truhe ist an
  allen Seiten gleich gestaltet (Rand rundum), damit es egal ist, wie Minecraft die Flächen dreht.

Bedrock bekommt die Fass-Texturen (textures/blocks/barrel_*.png); Menüs zeichnet Bedrock selbst.
"""
from __future__ import annotations

import json
import random
from pathlib import Path

from PIL import Image

from . import hud
from .formen import Blatt, D, dreieck, kurve, oder, ohne, und

# ---- Farben der Oberfläche -------------------------------------------------------------------
HONIG = (230, 174, 100)                     # Streifen unter der Tafel
FELD, FELD_D = (234, 215, 182), (215, 191, 152)          # Mulden der Truhe
FELD2, FELD2_D = (240, 225, 197), (223, 202, 166)        # Mulden im eigenen Inventar
FELD_ZIEL, FELD_ZIEL_D = (255, 224, 134), (240, 196, 92)  # Ergebnis der Werkbank
PFEIL = (222, 196, 156)
LEISTE, LEISTE_ALPHA = (255, 250, 236), .90
WAHL = (240, 150, 74)
HINWEIS, HINWEIS_RAND = (74, 52, 42), (150, 110, 82)     # Tafel hinter den Gegenstandstexten

# ---- Farben von Fass und Truhe (Pixelbilder in der Welt) ---------------------------------------
MESSING = (226, 184, 92)
MESSING_D = (150, 108, 44)
MESSING_H = (250, 226, 150)

GUI = 256                                   # nominelle Kantenlänge der Menübilder in GUI-Pixeln


def _px(img, x, y, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(col) + (255,) if len(col) == 3 else tuple(col))


def _rauschen(col, rng, staerke=4):
    n = rng.randint(-staerke, staerke)
    return tuple(max(0, min(255, c + n)) for c in col)


def _mischen(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ---- Bausteine der Menüs ---------------------------------------------------------------------
TAFEL_W, TAFEL_LIPPE = 176, 2.2


def _setze(img: Image.Image, bild: Image.Image, x: float, y: float):
    img.alpha_composite(bild, (round(x * D), round(y * D)))


def tafel(h: int) -> Image.Image:
    """Die helle Tafel, h GUI-Pixel hoch, mit dem Streifen am unteren Rand."""
    b = Blatt(0, 0, TAFEL_W, h, ss=4)
    b.farbe(b.kissen(0, TAFEL_LIPPE, TAFEL_W, h - TAFEL_LIPPE, ex=13, ey=13), HONIG)
    b.verlauf(b.kissen(0, 0, TAFEL_W, h - TAFEL_LIPPE, ex=13, ey=13), hud.CREME_OBEN, hud.CREME_UNTEN, 0, h)
    return b.bild


def feld(farbe=FELD, tief=FELD_D, gross=17) -> Image.Image:
    """Weiche Mulde für einen Gegenstand; das Bild ist gross + 1 breit und hoch."""
    b = Blatt(0, 0, gross + 1, gross + 1)
    e = 6.5 * gross / 17
    m = b.kissen(.5, .5, gross, gross, ex=e, ey=e)
    b.farbe(m, tief)
    b.farbe(und(m, b.kissen(.5, 1.6, gross, gross, ex=e, ey=e)), farbe)
    return b.bild


KACHEL = 26                                 # so groß ist eine Kachel zum Anklicken (ein Feld ist 18)


def kachel() -> tuple[Image.Image, Image.Image]:
    """Eine Kachel für die Auswahl: Streifen am unteren Rand und Fläche, beide weiß (das Spiel färbt sie ein)."""
    rand, innen = Blatt(0, 0, KACHEL, KACHEL), Blatt(0, 0, KACHEL, KACHEL)
    rand.farbe(rand.kissen(.5, 1.6, KACHEL - 1, KACHEL - 2.1, ex=9.5, ey=9.5), (255, 255, 255))
    innen.farbe(innen.kissen(.5, .5, KACHEL - 1, KACHEL - 2.6, ex=9.5, ey=9.3), (255, 255, 255))
    return rand.bild, innen.bild


def leere_reihe() -> Image.Image:
    """Deckt neun Felder mit der Farbe der Tafel zu (162 × 18, ein Texel ist hier 9 Pixel groß)."""
    return Image.new("RGBA", (18, 2), hud.CREME_OBEN + (255,))


def _inventarfelder(img: Image.Image, y: int):
    """Die drei Reihen und die Schnellleiste des eigenen Inventars; y: oberste Gegenstandsreihe."""
    f = feld(FELD2, FELD2_D)
    for r in range(3):
        for c in range(9):
            _setze(img, f, 7 + 18 * c, y - 1 + 18 * r)
    for c in range(9):
        _setze(img, f, 7 + 18 * c, y + 57)


def generic_54() -> Image.Image:
    """Truhe, Fass, Endertruhe und alle Menüs von Pfotenhain (1 bis 6 Reihen)."""
    img = Image.new("RGBA", (GUI * D, GUI * D), (0, 0, 0, 0))
    # oberer Teil (Titel und 6 Reihen) und Inventarteil sind zwei Stücke derselben Tafel: Minecraft schneidet
    # den oberen je nach Reihenzahl ab, deshalb darf der Verlauf dort noch nicht begonnen haben
    b = Blatt(0, 0, TAFEL_W, 126, ss=4)
    b.farbe(b.kissen(0, 0, TAFEL_W, 200, ex=13, ey=13), hud.CREME_OBEN)
    img.alpha_composite(b.bild, (0, 0))
    unten = Blatt(0, 0, TAFEL_W, 96, ss=4)
    unten.farbe(unten.kissen(0, -60 + TAFEL_LIPPE, TAFEL_W, 156 - TAFEL_LIPPE, ex=13, ey=13), HONIG)
    unten.verlauf(unten.kissen(0, -60, TAFEL_W, 156 - TAFEL_LIPPE, ex=13, ey=13), hud.CREME_OBEN, hud.CREME_UNTEN, 0, 96)
    img.alpha_composite(unten.bild, (0, 126 * D))
    f = feld()
    for r in range(6):
        for c in range(9):
            _setze(img, f, 7 + 18 * c, 17 + 18 * r)
    _inventarfelder(img, 140)
    return img


def _fenster(b: Blatt, x: float, y: float, w: float, h: float):
    """Das Fenster, in dem die eigene Figur steht: Himmel, Wolken und ein Hügel."""
    m = b.kissen(x, y, w, h, ex=8, ey=8)
    b.verlauf(m, (160, 210, 240), (222, 240, 246), y, y + h)
    for cx, cy, k in ((x + 12, y + 14, 1.0), (x + w - 13, y + 25, .8)):
        wolke = oder(oder(b.ellipse(cx, cy, 5.4 * k, 2.3 * k), b.ellipse(cx - 1.4 * k, cy - 1.7 * k, 2.7 * k, 2.5 * k)),
                     b.ellipse(cx + 2.2 * k, cy - 1.0 * k, 2.1 * k, 2.0 * k))
        b.farbe(und(m, wolke), (255, 255, 255), .92)
    b.farbe(und(m, b.ellipse(x + w * .82, y + h + 6, w * .62, 21)), (164, 210, 122))
    b.farbe(und(m, b.ellipse(x + w * .36, y + h + 9, w * .78, 21)), (134, 192, 100))


def _pfeil(b: Blatt, x: float, y: float, laenge: float):
    """Pfeil nach rechts ab x, mittig auf y."""
    b.farbe(oder(b.linie([(x + 1.2, y), (x + laenge - 5, y)], 2.6), b.vieleck(dreieck(x + laenge - 4.4, y, 3.1, 0), 1.1)), PFEIL)


def inventar() -> Image.Image:
    """Das eigene Inventar (176 × 166)."""
    img = Image.new("RGBA", (GUI * D, GUI * D), (0, 0, 0, 0))
    img.alpha_composite(tafel(166))
    f = feld()
    for i in range(4):
        _setze(img, f, 7, 7 + 18 * i)
    _setze(img, f, 76, 61)
    for i in range(2):
        for j in range(2):
            _setze(img, f, 97 + 18 * j, 17 + 18 * i)
    _setze(img, feld(FELD_ZIEL, FELD_ZIEL_D), 153, 27)
    b = Blatt(0, 0, TAFEL_W, 84)
    _fenster(b, 26, 7.5, 49, 71)
    _pfeil(b, 135, 36, 15)
    img.alpha_composite(b.bild)
    _inventarfelder(img, 84)
    return img


def werkbank() -> Image.Image:
    """Das Handwerksfeld der Werkbank (176 × 166)."""
    img = Image.new("RGBA", (GUI * D, GUI * D), (0, 0, 0, 0))
    img.alpha_composite(tafel(166))
    f = feld()
    for i in range(3):
        for j in range(3):
            _setze(img, f, 29 + 18 * j, 16 + 18 * i)
    _setze(img, feld(FELD_ZIEL, FELD_ZIEL_D, 25), 119, 30)
    b = Blatt(0, 0, TAFEL_W, 84)
    _pfeil(b, 90, 43, 23)
    img.alpha_composite(b.bild)
    _inventarfelder(img, 84)
    return img


# ---- Schnellleiste und Hinweise ----------------------------------------------------------------
def leiste() -> Image.Image:
    """Die Schnellleiste (182 × 22, die Gegenstände liegen bei (3 + 20·i, 3))."""
    b = Blatt(0, 0, 182, 22)
    b.farbe(b.kissen(0, 0, 182, 22, ex=9, ey=9), LEISTE, LEISTE_ALPHA)
    f = feld()
    for i in range(9):
        _setze(b.bild, f, 2 + 20 * i, 2)
    return b.bild


def zweithand(links: bool) -> Image.Image:
    """Das Feld der Zweithand (29 × 24): links der Leiste liegt der Gegenstand bei (3, 4), rechts bei (10, 4)."""
    b = Blatt(0, 0, 29, 24)
    x = 0 if links else 7
    b.farbe(b.kissen(x, 1, 22, 22, ex=9, ey=9), LEISTE, LEISTE_ALPHA)
    _setze(b.bild, feld(), x + 2, 3)
    return b.bild


def wahl() -> Image.Image:
    """Der gewählte Platz (24 × 23, der Gegenstand liegt bei (4, 4)): gelbe Mulde mit kräftigem Rand."""
    b = Blatt(0, 0, 24, 23)
    b.farbe(b.kissen(1, 1, 22, 22, ex=8.5, ey=8.5), WAHL)
    b.farbe(b.kissen(2.75, 2.75, 18.5, 18.5, ex=7, ey=7), hud.MARKER)
    return b.bild


def schein(vorn: bool) -> Image.Image:
    """Das Feld unter der Maus (24 × 24, der Gegenstand liegt bei (4, 4)): hinten gelb, vorn ein Rand."""
    b = Blatt(0, 0, 24, 24)
    if vorn:
        return b.bild
    b.farbe(b.kissen(2.4, 2.4, 19.2, 19.2, ex=7.4, ey=7.4), WAHL)
    b.farbe(b.kissen(3.7, 3.7, 16.6, 16.6, ex=6.4, ey=6.4), hud.MARKER)
    return b.bild


HINWEIS_NENN, HINWEIS_ECKE = 100, 16


def hinweis(rahmen: bool) -> Image.Image:
    """Die Tafel hinter den Gegenstandstexten (100 × 100, neunteilig gedehnt). Der Text beginnt bei (12, 12)."""
    b = Blatt(0, 0, HINWEIS_NENN, HINWEIS_NENN, ss=4)
    form = b.kissen(6.5, 6.5, 87, 87, ex=8, ey=8)
    if rahmen:
        b.farbe(ohne(form, b.kissen(7.5, 7.5, 85, 85, ex=7.2, ey=7.2)), HINWEIS_RAND)
    else:
        b.farbe(form, HINWEIS, .95)
    return b.bild


# ---- Fass ------------------------------------------------------------------------------------
FASS_HOLZ = [(176, 118, 64), (190, 130, 72), (168, 112, 60), (184, 126, 70)]
FASS_FUGE = (110, 70, 38)
REIF = (120, 124, 132)
REIF_H = (176, 180, 188)
REIF_D = (78, 80, 88)


def fass_seite(seed=3) -> Image.Image:
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        daube = x // 4
        for y in range(16):
            if x % 4 == 0:
                col = FASS_FUGE
            else:
                col = _rauschen(FASS_HOLZ[daube], rng, 6)
                if x % 4 == 1:
                    col = tuple(min(255, c + 12) for c in col)
            if y in (0, 15):
                col = tuple(int(c * 0.72) for c in col)
            _px(img, x, y, col)
    # zwei Messingreifen mit Nieten
    for y0 in (3, 11):
        for x in range(16):
            _px(img, x, y0, MESSING_H if x % 5 else MESSING)
            _px(img, x, y0 + 1, MESSING_D)
        for x in (2, 9):
            _px(img, x, y0, (255, 244, 200))
    return img


def fass_deckel(offen=False, boden=False, seed=4) -> Image.Image:
    rng = random.Random(seed + (7 if offen else 0) + (13 if boden else 0))
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            rand = min(x, y, 15 - x, 15 - y)
            if rand == 0:
                col = FASS_FUGE
            elif rand == 1:
                col = MESSING_D if not boden else (140, 94, 52)
            elif offen:
                tiefe = min(rand - 2, 4) / 4
                col = _rauschen(_mischen((96, 62, 34), (52, 32, 18), tiefe), rng, 4)
            else:
                brett = (y - 2) // 4
                col = FASS_HOLZ[brett % len(FASS_HOLZ)]
                if (y - 2) % 4 == 3:
                    col = FASS_FUGE
                col = _rauschen(col, rng, 5)
            _px(img, x, y, col)
    if not offen and not boden:
        # kleiner Griff in der Mitte
        for x in range(6, 10):
            _px(img, x, 7, MESSING)
            _px(img, x, 8, MESSING_D)
        _px(img, 6, 7, MESSING_H)
    if offen:
        for x in range(4, 12):
            _px(img, x, 12, (120, 80, 44))
    return img


# ---- Truhe -----------------------------------------------------------------------------------
TRUHE_HOLZ = (196, 140, 84)
TRUHE_HELL = (214, 162, 102)
TRUHE_FUGE = (146, 98, 56)
TRUHE_RAND = (92, 58, 33)
TRUHE_INNEN = (98, 66, 40)


def _flaeche(img, u0, v0, w, h, rng, innen=False, quer=True):
    """Eine Fläche der Truhe: Rand rundum, Bretter, Messing in den Ecken (symmetrisch)."""
    for y in range(h):
        for x in range(w):
            rand = min(x, y, w - 1 - x, h - 1 - y)
            if rand == 0:
                col = TRUHE_RAND
            elif innen:
                col = _rauschen(TRUHE_INNEN, rng, 4)
            else:
                # drei Bretter, die Fugen liegen spiegelgleich (oben/unten bzw. links/rechts egal)
                k = y if quer else x
                n = h if quer else w
                a, b = (n - 1) // 3, n - 1 - (n - 1) // 3
                fuge = n >= 7 and k in (a, b)
                mitte = a < k < b
                col = TRUHE_FUGE if fuge else _rauschen(TRUHE_HELL if mitte else TRUHE_HOLZ, rng, 5)
            _px(img, u0 + x, v0 + y, col)
    if not innen and w >= 6 and h >= 4:
        for (x, y) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            _px(img, u0 + x, v0 + y, MESSING)


def _kasten(img, u, v, w, h, d, rng, innen_oben=False, innen_unten=False):
    """Fläche für Fläche wie Minecraft einen Quader auf die Textur legt (texOffs u, v)."""
    _flaeche(img, u + d, v, w, d, rng, innen=innen_oben, quer=False)          # oben
    _flaeche(img, u + d + w, v, w, d, rng, innen=innen_unten, quer=False)     # unten
    _flaeche(img, u, v + d, d, h, rng)                                       # Seite
    _flaeche(img, u + d, v + d, w, h, rng)                                   # vorne
    _flaeche(img, u + d + w, v + d, d, h, rng)                               # Seite
    _flaeche(img, u + 2 * d + w, v + d, w, h, rng)                           # hinten


def _schloss(img, w):
    """Das Schloss (texOffs 0, 0): w × 4 × 1, ganz aus Messing."""
    for y in range(0, 5):
        for x in range(0, 2 * w + 2):
            col = MESSING if (x + y) % 3 else MESSING_H
            if y == 4 or x in (0, 2 * w + 1):
                col = MESSING_D
            _px(img, x, y, col)


def truhe(art: str, seed=6) -> Image.Image:
    """art: "einzel", "links" oder "rechts" (die Hälften der großen Truhe, 15 statt 14 breit)."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    w = 14 if art == "einzel" else 15
    _kasten(img, 0, 19, w, 10, 14, rng, innen_oben=True)        # Unterteil (oben = Boden innen)
    _kasten(img, 0, 0, w, 5, 14, rng, innen_unten=True)        # Deckel (unten = Innenseite)
    _schloss(img, 2 if art == "einzel" else 1)
    return img


# ---- Ausgabe ---------------------------------------------------------------------------------
def _faesser() -> dict[str, Image.Image]:
    return {"barrel_side": fass_seite(), "barrel_top": fass_deckel(), "barrel_top_open": fass_deckel(offen=True),
            "barrel_bottom": fass_deckel(boden=True)}


def write_bedrock(bedrock: Path) -> int:
    """Die Fass-Texturen fürs Bedrock-Paket (textures/blocks/barrel_*.png)."""
    ziel = bedrock / "textures" / "blocks"
    ziel.mkdir(parents=True, exist_ok=True)
    for n, bild in _faesser().items():
        bild.save(ziel / f"{n}.png")
    return 4


SPRITES = {
    "hud/hotbar": leiste,
    "hud/hotbar_selection": wahl,
    "hud/hotbar_offhand_left": lambda: zweithand(True),
    "hud/hotbar_offhand_right": lambda: zweithand(False),
    "container/slot_highlight_back": lambda: schein(False),
    "container/slot_highlight_front": lambda: schein(True),
    "tooltip/background": lambda: hinweis(False),
    "tooltip/frame": lambda: hinweis(True),
}


def _sprites(basis: Path, an: bool) -> list[str]:
    for name, zeichne in SPRITES.items():
        p = basis / f"{name}.png"
        meta = p.with_name(p.name + ".mcmeta")
        if not an:
            p.unlink(missing_ok=True)
            meta.unlink(missing_ok=True)
            continue
        p.parent.mkdir(parents=True, exist_ok=True)
        zeichne().save(p, optimize=True)
        if name.startswith("tooltip/"):
            meta.write_text(json.dumps({"gui": {"scaling": {
                "type": "nine_slice", "width": HINWEIS_NENN, "height": HINWEIS_NENN, "border": HINWEIS_ECKE,
                "stretch_inner": True}}}, indent=2) + "\n", "utf-8")
    return list(SPRITES) if an else []


def build(assets: Path, bedrock: Path | None = None, menues=True) -> list[str]:
    """Schreibt die Bilder ins Java-Paket (und die Fass-Texturen ins Bedrock-Paket).

    menues=False lässt die Menüs von Minecraft stehen (Fass und Truhe bekommen trotzdem neue Bilder)."""
    mc = assets / "minecraft" / "textures"
    out = []
    container = mc / "gui" / "container"
    if menues:
        container.mkdir(parents=True, exist_ok=True)
        for name, zeichne in (("generic_54", generic_54), ("inventory", inventar), ("crafting_table", werkbank)):
            zeichne().save(container / f"{name}.png", optimize=True)
            out.append(name)
    else:
        for n in ("generic_54", "inventory", "crafting_table"):
            (container / f"{n}.png").unlink(missing_ok=True)
    out += _sprites(mc / "gui" / "sprites", menues)
    faesser = _faesser()
    (mc / "block").mkdir(parents=True, exist_ok=True)
    for n, bild in faesser.items():
        bild.save(mc / "block" / f"{n}.png")
        out.append(n)
    truhen = mc / "entity" / "chest"
    truhen.mkdir(parents=True, exist_ok=True)
    for name, art in (("normal", "einzel"), ("normal_left", "links"), ("normal_right", "rechts")):
        bild = truhe(art)
        bild.save(truhen / f"{name}.png")
        # an den Weihnachtstagen nimmt Minecraft eigene Bilder: auch dort dieselbe Truhe
        bild.save(truhen / f"{name.replace('normal', 'christmas')}.png")
        out.append(name)
    if bedrock is not None:
        write_bedrock(bedrock)
    return out
