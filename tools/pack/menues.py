"""Menüs, Truhen und Fässer im Stil von Pfotenhain (eigene Pixelbilder, keine fremden Assets).

* Truhen- und Fassmenü (gui/container/generic_54.png), das eigene Inventar (gui/container/inventory.png) und
  das Handwerksfeld der Werkbank (gui/container/crafting_table.png):
  Holzrahmen mit Messingecken, Papierfläche, Felder als leicht vertiefte Mulden. Alle Felder liegen
  genau dort, wo Minecraft die Gegenstände zeichnet (Koordinaten aus ChestMenu/InventoryMenu):
  Truhe: Felder bei (8 + 18·Spalte, 18 + 18·Reihe), das Inventar darunter. Der Bildschirm zeichnet
  die oberen Reihen·18 + 17 Pixel ab v = 0 und den Inventarteil (96 Pixel) ab v = 126.
  Inventar: Rüstung bei (8, 8 + 18·i), Zweithand (77, 62), Werkbank 2×2 bei (98 + 18·j, 18 + 18·i),
  Ergebnis (154, 28), Inventar (8 + 18·j, 84 + 18·i), Schnellleiste (8 + 18·j, 142), die Figur im
  Fenster (26, 8)–(75, 78).
  Werkbank (CraftingMenu): Raster bei (30 + 18·j, 17 + 18·i), Ergebnis (124, 35), Inventar wie oben. Links
  vom Raster, bei (5, 34), sitzt der Knopf fürs Rezeptbuch.
* Fass (block/barrel_*.png) und Truhe (entity/chest/*.png): warmes Holz mit Messing. Die Truhe ist an
  allen Seiten gleich gestaltet (Rand rundum), damit es egal ist, wie Minecraft die Flächen dreht.

Bedrock bekommt die Fass-Texturen (textures/blocks/barrel_*.png); Menüs zeichnet Bedrock selbst.
"""
from __future__ import annotations

import random
from pathlib import Path

from PIL import Image

# ---- Farben ----------------------------------------------------------------------------------
UMRISS = (74, 46, 26)
HOLZ_D = (118, 80, 48)
HOLZ = (150, 104, 66)
HOLZ_H = (186, 136, 88)
LINIE = (104, 70, 42)
PAPIER = (247, 238, 216)
PAPIER_RAND = (236, 222, 192)
MULDE = (222, 202, 168)
MULDE_D = (170, 136, 98)
MULDE_H = (255, 250, 238)
MESSING = (226, 184, 92)
MESSING_D = (150, 108, 44)
MESSING_H = (250, 226, 150)

GUI = 256


def _px(img, x, y, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), tuple(col) + (255,) if len(col) == 3 else tuple(col))


def _rauschen(col, rng, staerke=4):
    n = rng.randint(-staerke, staerke)
    return tuple(max(0, min(255, c + n)) for c in col)


def _mischen(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ---- Rahmen und Papier -----------------------------------------------------------------------
def _ecke(x, y, x0, y0, x1, y1, oben, unten, r=3):
    """Abstand zum Mittelpunkt der runden Ecke, wenn (x, y) in einer Eckzone liegt, sonst None."""
    links, rechts = x < x0 + r, x > x1 - r
    hoch, tief = y < y0 + r and oben, y > y1 - r and unten
    if not ((links or rechts) and (hoch or tief)):
        return None
    cx = x0 + r if links else x1 - r
    cy = y0 + r if hoch else y1 - r
    return ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5


def rahmen(img: Image.Image, x0: int, y0: int, x1: int, y1: int, seed: int, oben=True, unten=True):
    """Holzrahmen (Umriss, 3 px Holz, innere Linie) um eine Papierfläche; x1/y1 einschließlich.

    oben/unten=False lässt die Kante weg (für die Teile des Truhenmenüs, die Minecraft getrennt zeichnet)."""
    rng = random.Random(seed)
    maser = [rng.uniform(-1, 1) for _ in range(512)]
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            dl, dr = x - x0, x1 - x
            do = y - y0 if oben else 99
            du = y1 - y if unten else 99
            d = min(dl, dr, do, du)
            # runde Ecken (Radius 3): außerhalb durchsichtig
            ecke = _ecke(x, y, x0, y0, x1, y1, oben, unten)
            if ecke is not None and ecke > 3.6:
                img.putpixel((x, y), (0, 0, 0, 0))
                continue
            if ecke is not None and ecke > 2.6:
                _px(img, x, y, UMRISS)
                continue
            if d == 0:
                _px(img, x, y, UMRISS)
            elif d <= 3:
                # Holz: Maserung längs der Kante, Licht oben/links, Schatten unten/rechts
                waag = (do <= 3 or du <= 3) and not (dl <= 3 or dr <= 3)
                m = maser[(x if waag else y) % 512] * 0.6 + maser[((y if waag else x) * 7) % 512] * 0.4
                col = HOLZ
                if (do == 1 and oben) or dl == 1:
                    col = HOLZ_H
                elif (du == 1 and unten) or dr == 1:
                    col = HOLZ_D
                k = 1.0 + 0.07 * m
                _px(img, x, y, tuple(min(255, int(c * k)) for c in col))
            elif d == 4:
                _px(img, x, y, LINIE)
            else:
                e = min(d - 5, 6) / 6.0
                _px(img, x, y, _rauschen(_mischen(PAPIER_RAND, PAPIER, e), rng, 3))
    # Messingecken
    for (cx, cy, aktiv) in ((x0, y0, oben), (x1, y0, oben), (x0, y1, unten), (x1, y1, unten)):
        if not aktiv:
            continue
        sx = 1 if cx == x0 else -1
        sy = 1 if cy == y0 else -1
        for i in range(1, 6):
            _px(img, cx + sx * i, cy + sy * 1, MESSING)
            _px(img, cx + sx * 1, cy + sy * i, MESSING)
            _px(img, cx + sx * i, cy + sy * 2, MESSING_D if i > 1 else MESSING)
            _px(img, cx + sx * 2, cy + sy * i, MESSING_D if i > 1 else MESSING)
        _px(img, cx + sx * 1, cy + sy * 1, MESSING_H)
        _px(img, cx + sx * 3, cy + sy * 3, MESSING_D)
        _px(img, cx + sx * 3, cy + sy * 2, MESSING_H)


def mulde(img: Image.Image, x: int, y: int):
    """Ein Feld für den Gegenstand bei (x, y): 18 × 18 Pixel ab (x - 1, y - 1), leicht vertieft."""
    x0, y0, x1, y1 = x - 1, y - 1, x + 16, y + 16
    for yy in range(y0, y1 + 1):
        for xx in range(x0, x1 + 1):
            ecke = (xx in (x0, x1)) and (yy in (y0, y1))
            if ecke:
                continue
            if yy == y0 or xx == x0:
                col = MULDE_D
            elif yy == y1 or xx == x1:
                col = MULDE_H
            elif yy == y0 + 1 or xx == x0 + 1:
                col = _mischen(MULDE_D, MULDE, 0.55)
            else:
                col = MULDE
            _px(img, xx, yy, col)


def generic_54(seed=5) -> Image.Image:
    """Truhe, Fass, Endertruhe und alle Menüs von Pfotenhain (1 bis 6 Reihen)."""
    img = Image.new("RGBA", (GUI, GUI), (0, 0, 0, 0))
    # oberer Teil: Titel und 6 Reihen; die Unterkante zeichnet der Inventarteil
    rahmen(img, 0, 0, 175, 124, seed, oben=True, unten=False)
    for r in range(6):
        for c in range(9):
            mulde(img, 8 + 18 * c, 18 + 18 * r)
    # Inventarteil ab v = 126 (96 Pixel): Beschriftung, drei Reihen, Schnellleiste
    rahmen(img, 0, 126, 175, 221, seed + 1, oben=False, unten=True)
    for r in range(3):
        for c in range(9):
            mulde(img, 8 + 18 * c, 140 + 18 * r)
    for c in range(9):
        mulde(img, 8 + 18 * c, 198)
    return img


def _fenster(img: Image.Image, x0: int, y0: int, x1: int, y1: int, seed: int):
    """Das Fenster, in dem die eigene Figur steht: Himmel, ein Hügel, ein paar Blumen."""
    rng = random.Random(seed)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or y in (y0, y1):
                _px(img, x, y, LINIE)
                continue
            t = (y - y0) / (y1 - y0)
            himmel = _mischen((168, 214, 242), (232, 244, 250), min(1.0, t * 1.4))
            _px(img, x, y, himmel)
    # Hügel (sanfte Kurve) und Gras
    mx = (x0 + x1) / 2
    for x in range(x0 + 1, x1):
        top = y1 - 9 + int(3.2 * ((x - mx) / ((x1 - x0) / 2)) ** 2)
        for y in range(max(y0 + 1, top), y1):
            col = (126, 186, 92) if y > top + 1 else (156, 208, 110)
            _px(img, x, y, _rauschen(col, rng, 5))
    for (fx, farbe) in ((x0 + 6, (244, 146, 182)), (x0 + 13, (250, 214, 92)), (x1 - 8, (244, 146, 182)),
                        (x1 - 15, (255, 255, 255))):
        fy = y1 - 4 + rng.randint(-1, 0)
        _px(img, fx, fy, farbe)
        _px(img, fx, fy + 1, (90, 150, 70))
    # Wölkchen
    for (wx, wy) in ((x0 + 8, y0 + 9), (x1 - 15, y0 + 17)):
        for dx, dy in ((0, 0), (1, 0), (2, 0), (3, 0), (1, -1), (2, -1), (4, 0)):
            _px(img, wx + dx, wy + dy, (255, 255, 255))


def _pfeil(img: Image.Image, x0: int, y: int, laenge: int):
    for i in range(laenge - 3):
        _px(img, x0 + i, y, MULDE_D)
        _px(img, x0 + i, y + 1, MULDE_D)
    for k in range(4):
        _px(img, x0 + laenge - 4 + k, y - 3 + k, MULDE_D)
        _px(img, x0 + laenge - 4 + k, y + 4 - k, MULDE_D)
        for j in range(-3 + k, 5 - k):
            _px(img, x0 + laenge - 4 + k, y + j - 0, MULDE_D)


def inventar(seed=9) -> Image.Image:
    """Das eigene Inventar (176 × 166)."""
    img = Image.new("RGBA", (GUI, GUI), (0, 0, 0, 0))
    rahmen(img, 0, 0, 175, 165, seed)
    for i in range(4):
        mulde(img, 8, 8 + 18 * i)
    _fenster(img, 25, 7, 76, 79, seed)
    mulde(img, 77, 62)
    for i in range(2):
        for j in range(2):
            mulde(img, 98 + 18 * j, 18 + 18 * i)
    _pfeil(img, 136, 35, 14)
    mulde(img, 154, 28)
    # Glanz um das Ergebnisfeld
    for (gx, gy) in ((152, 26), (171, 26), (152, 45), (171, 45)):
        _px(img, gx, gy, MESSING)
    for i in range(3):
        for j in range(9):
            mulde(img, 8 + 18 * j, 84 + 18 * i)
    for j in range(9):
        mulde(img, 8 + 18 * j, 142)
    return img


def _grosse_mulde(img: Image.Image, x: int, y: int):
    """Das Ergebnisfeld der Werkbank für den Gegenstand bei (x, y): 24 × 24 Pixel mit Messing in den Ecken."""
    x0, y0, x1, y1 = x - 4, y - 4, x + 19, y + 19
    for yy in range(y0, y1 + 1):
        for xx in range(x0, x1 + 1):
            if xx in (x0, x1) and yy in (y0, y1):
                continue
            if yy == y0 or xx == x0:
                col = MULDE_D
            elif yy == y1 or xx == x1:
                col = MULDE_H
            elif yy == y0 + 1 or xx == x0 + 1:
                col = _mischen(MULDE_D, MULDE, 0.55)
            else:
                col = MULDE
            _px(img, xx, yy, col)
    for (gx, gy) in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
        _px(img, gx, gy, MESSING)


def werkbank(seed=13) -> Image.Image:
    """Das Handwerksfeld der Werkbank (176 × 166)."""
    img = Image.new("RGBA", (GUI, GUI), (0, 0, 0, 0))
    rahmen(img, 0, 0, 175, 165, seed)
    for i in range(3):
        for j in range(3):
            mulde(img, 30 + 18 * j, 17 + 18 * i)
    _pfeil(img, 90, 42, 23)
    _grosse_mulde(img, 124, 35)
    for i in range(3):
        for j in range(9):
            mulde(img, 8 + 18 * j, 84 + 18 * i)
    for j in range(9):
        mulde(img, 8 + 18 * j, 142)
    return img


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


def vorschau(out: Path, reihen=3, skala=3):
    """docs/bilder/menues.png: eine Truhe (so, wie Minecraft sie aus generic_54 zusammensetzt), das
    eigene Inventar und die Werkbank nebeneinander."""
    g = generic_54()
    oben = reihen * 18 + 17
    kiste = Image.new("RGBA", (176, oben + 96), (0, 0, 0, 0))
    kiste.alpha_composite(g.crop((0, 0, 176, oben)), (0, 0))
    kiste.alpha_composite(g.crop((0, 126, 176, 222)), (0, oben))
    inv = inventar().crop((0, 0, 176, 166))
    bank = werkbank().crop((0, 0, 176, 166))
    bild = Image.new("RGBA", (176 * 3 + 32, max(kiste.height, inv.height) + 16), (46, 40, 52, 255))
    bild.alpha_composite(kiste, (8, 8))
    bild.alpha_composite(inv, (176 + 16, 8))
    bild.alpha_composite(bank, (176 * 2 + 24, 8))
    out.parent.mkdir(parents=True, exist_ok=True)
    bild.resize((bild.width * skala, bild.height * skala), Image.Resampling.NEAREST).convert("RGB").save(out)


def build(assets: Path, bedrock: Path | None = None, menues=True) -> list[str]:
    """Schreibt die Bilder ins Java-Paket (und die Fass-Texturen ins Bedrock-Paket).

    menues=False lässt die Menüs von Minecraft stehen (Fass und Truhe bekommen trotzdem neue Bilder)."""
    mc = assets / "minecraft" / "textures"
    out = []
    container = mc / "gui" / "container"
    if menues:
        container.mkdir(parents=True, exist_ok=True)
        generic_54().save(container / "generic_54.png")
        inventar().save(container / "inventory.png")
        werkbank().save(container / "crafting_table.png")
        out += ["generic_54", "inventory", "crafting_table"]
    else:
        for n in ("generic_54", "inventory", "crafting_table"):
            (container / f"{n}.png").unlink(missing_ok=True)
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
    vorschau(Path(__file__).resolve().parents[2] / "docs" / "bilder" / "menues.png")
    return out
