"""Fische und Insekten in 3D: Modelle und Bewegungsbilder aus den 16×16-Bildern von items.py.

    python -m tools.pack.kreaturen          # nur Prüfung und Vorschau (docs/bilder/kreaturen.png)

Normalerweise ruft `python -m tools.pack.build` das hier über items.build mit auf. Erzeugt werden:
    resourcepack/assets/pfotenhain/models/item/kreatur/<id>.json             Weltmodell, alle Stellungen
    resourcepack/assets/pfotenhain/models/item/kreatur/<id>_<fassung>.json   dasselbe mit eigener Textur
    resourcepack/assets/pfotenhain/textures/item/kreatur/<id>_<fassung>.png  Bewegungsbilder (+ .mcmeta)
    resourcepack/assets/pfotenhain/items/kreatur/<id>_<fassung>.json         Item-Definition für Anzeigen
    resourcepack/assets/pfotenhain/models/item/kreatur/<id>_hand.json        festes Modell für die Hand
    resourcepack/assets/pfotenhain/textures/item/kreatur/<id>_hand.png
    resourcepack/assets/pfotenhain/items/<id>.json                           im Inventar das Bild, sonst 3D
    plugin/src/main/resources/kreatur-modelle.json                           Maße und Fassungen fürs Plugin
    docs/bilder/kreaturen.png                                                Übersicht

Aufblasen: Jedes deckende Pixel wird ein Quader, in der Mitte dicker als am Rand (es zählt der Abstand
zum Rand), zeilenweise zusammengefasst. Durchscheinende Pixel (Flügelhaut, Flossensaum) bleiben flache
Flächen. Aus der Zeichenrichtung gesehen zeigt jedes Modell genau das Bild aus items.py; das prüft
selbstpruefung().

Bewegung ohne Server: Flügel, Schwanzflossen und Manta-Flossen gibt es im Weltmodell in mehreren
Stellungen, jede mit eigenem Feld in der Textur. Die animierte Textur zeigt je Bild nur das Feld einer
Stellung, die übrigen sind durchsichtig. Die Fassungen eines Tiers (flug, rast, schwimmt, …) teilen sich
Modell und Bilder und unterscheiden sich nur in Abfolge und Takt (.mcmeta). Elemente drehen nur um
-45, -22,5, 0, 22,5 oder 45 Grad, das versteht jede Java-Fassung; hochgeklappte Flügel (90 Grad) sind
eigene senkrechte Flächen.

Koordinaten der Weltmodelle in Pixeln, der Ankerpunkt (8, 8, 8) ist die Position der Anzeige:
  * Insekten stehen mit Bauch oder Füßen auf y = 8. Von oben gezeichnete liegen flach (Kopf nach -z),
    von der Seite gezeichnete stehen aufrecht (Kopf nach -x).
  * Fische sind um (8, 8, 8) zentriert.
  * "vorne" in kreatur-modelle.json: so viele Grad um die Hochachse drehen (rechtshändig wie JOML),
    damit der Kopf nach +z zeigt. Item-Displays drehen das Modell zusätzlich um 180 Grad, das gleicht
    im Plugin ItemFactory.wieGezeichnet() aus.
"""
from __future__ import annotations

import json
import math
import shutil
from collections import deque
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from . import items

ROOT = items.ROOT
RES = items.RES
NS = items.NS
FELD = 16                                   # Pixel je Feld
FELDER = 4                                  # Felder je Zeile eines Bewegungsbildes
BILD = FELD * FELDER                        # Breite und Höhe eines Bewegungsbildes
WINKEL = (-45.0, -22.5, 0.0, 22.5, 45.0)    # Drehwinkel, die jedes Java-Modell versteht
FLUEGEL_FALTER = (-22.5, 0.0, 22.5, 45.0, 67.5, 90.0)
DREI = (-22.5, 0.0, 22.5)                   # Flügelschlag der Libellen, Flossen und Schwanzflossen
GLIMMSTUFEN = 4


def r4(v: float) -> float:
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


# ---- Steckbriefe ------------------------------------------------------------------------------
@dataclass(frozen=True)
class Steckbrief:
    """Wie ein Tier gebaut ist und sich bewegt.

    ansicht   "seite": Bild von der Seite, steht aufrecht; "oben": von oben, liegt flach;
              "vorn": von vorn, steht aufrecht und schaut nach +z.
    bewegung  Verhalten im Plugin: flattern, schwirren, schweben, glimmen, krabbeln, klettern, huepfen,
              schleichen, flitzen, lauern, schwimmen, treiben.
    groesse   größte Ausdehnung in Blöcken (Insekten); bei Fischen 0, dort zählen die Zentimeter.
    kopf      wohin der Kopf im Bild zeigt: "links", "oben" oder "vorn" (leer: wie die Ansicht).
    fluegel   bewegliche Flügel: "falter" (Körper in Spalte 7 und 8), "libelle" (Körperband in der
              Mitte), "haut" (alle durchscheinenden Pixel) oder "flossen" (Manta: die äußeren Spalten).
    motte     ruht mit flach ausgebreiteten Flügeln statt hochgeklappt.
    schwanz   erste Spalte der Schwanzflosse; -1 sucht die schmalste Stelle, None: wedelt nicht.
    dicke     größte (halbe) Dicke in Pixeln; stufe: so viel dicker je Pixel weiter innen.
    ohne      Farben, die im Weltmodell wegfallen (der Schnee unter dem Schneefloh).
    deckend   ab dieser Deckkraft wird ein Pixel aufgeblasen, darunter bleibt es eine flache Haut.
    glimmt    Pixel dieser Farben pulsieren (Glühwürmchen).
    """
    ansicht: str
    bewegung: str
    groesse: float = 0.0
    kopf: str = ""
    fluegel: str = ""
    motte: bool = False
    schwanz: int | None = None
    dicke: float = 2.0
    stufe: float = 0.75
    ohne: tuple[str, ...] = ()
    deckend: int = 250
    glimmt: tuple[str, ...] = ()

    @property
    def kopfrichtung(self) -> str:
        return self.kopf or {"seite": "links", "oben": "oben", "vorn": "vorn"}[self.ansicht]

    @property
    def fisch(self) -> bool:
        return self.groesse == 0


def _fisch(**k) -> Steckbrief:
    return Steckbrief(**({"ansicht": "seite", "bewegung": "schwimmen", "schwanz": -1} | k))


def _falter(groesse: float, motte=False) -> Steckbrief:
    return Steckbrief("oben", "flattern", groesse, fluegel="falter", motte=motte, dicke=1.5)


SCHNEE = ("#7b7276", "#ffffff", "#787072", "#49434c", "#f6f8f5", "#7b8290", "#f4f8fc", "#665d64", "#c7c7cf")

STECKBRIEFE: dict[str, Steckbrief] = {
    # Fische: von der Seite, Kopf links; die Größe kommt im Plugin aus den Zentimetern
    "bitterling": _fisch(dicke=1.5),
    "stichling": _fisch(dicke=1.5),
    "doebel": _fisch(),
    "rotfeder": _fisch(dicke=1.75),
    "bachforelle": _fisch(),
    "flussbarsch": _fisch(dicke=1.75),
    "hecht": _fisch(),
    "wels": _fisch(dicke=2.5),
    "aal": _fisch(schwanz=10, dicke=1.5),
    "lachs": _fisch(),
    "goldfisch": _fisch(),
    "karpfen": _fisch(dicke=2.5),
    "koi": _fisch(dicke=2.5),
    "kaulquappe": _fisch(dicke=2.5),
    "frosch": _fisch(ansicht="vorn", schwanz=None, dicke=3.0),
    "schleie": _fisch(),
    "hering": _fisch(dicke=1.5),
    "makrele": _fisch(dicke=1.75),
    "scholle": _fisch(ansicht="oben", kopf="links", dicke=1.25, stufe=0.5),
    "seepferdchen": _fisch(bewegung="treiben", schwanz=None, dicke=1.5),
    "kugelfisch": _fisch(dicke=3.5, stufe=1.0),
    "tintenfisch": _fisch(ansicht="vorn", bewegung="treiben", schwanz=None, dicke=3.0),
    "seebarsch": _fisch(),
    "thunfisch": _fisch(dicke=2.5),
    "qualle": _fisch(ansicht="vorn", bewegung="treiben", schwanz=None, dicke=3.0, deckend=200),
    "anemonenfisch": _fisch(dicke=1.75),
    "doktorfisch": _fisch(dicke=1.25),
    "falterfisch": _fisch(dicke=1.0),
    "kofferfisch": _fisch(dicke=2.5, stufe=1.25),
    "papageifisch": _fisch(),
    "feuerfisch": _fisch(),
    "mantarochen": _fisch(ansicht="oben", schwanz=None, fluegel="flossen", dicke=2.0),
    "neonsalmler": _fisch(dicke=1.25),
    "skalar": _fisch(dicke=1.0),
    "arowana": _fisch(dicke=1.75),
    # Falter
    "kohlweissling": _falter(0.28),
    "zitronenfalter": _falter(0.30),
    "tagpfauenauge": _falter(0.32),
    "admiral": _falter(0.32),
    "schwalbenschwanz": _falter(0.38),
    "nachtpfauenauge": _falter(0.36, motte=True),
    "frostspanner": _falter(0.26, motte=True),
    "morphofalter": _falter(0.45),
    "glasfluegelfalter": _falter(0.30),
    "vogelfalter": _falter(0.55),
    "atlasspinner": _falter(0.55, motte=True),
    # Käfer und andere Krabbler, von oben
    "marienkaefer": Steckbrief("oben", "krabbeln", 0.10, dicke=2.5),
    "rosenkaefer": Steckbrief("oben", "krabbeln", 0.14, dicke=2.5),
    "herkuleskaefer": Steckbrief("oben", "krabbeln", 0.38, dicke=3.0),
    "ameise": Steckbrief("oben", "krabbeln", 0.12, dicke=1.5),
    "maikaefer": Steckbrief("oben", "klettern", 0.16, dicke=2.5),
    "hirschkaefer": Steckbrief("oben", "klettern", 0.26, dicke=2.5),
    "nashornkaefer": Steckbrief("oben", "klettern", 0.22, dicke=3.0),
    "goliathkaefer": Steckbrief("oben", "klettern", 0.30, dicke=3.0),
    "kreuzspinne": Steckbrief("oben", "klettern", 0.16, dicke=2.5),
    "zikade": Steckbrief("oben", "klettern", 0.18, dicke=2.0),
    "wandelndes_blatt": Steckbrief("oben", "klettern", 0.30, dicke=1.0, stufe=0.25),
    "wasserlaeufer": Steckbrief("oben", "flitzen", 0.18, dicke=1.25),
    # Flieger mit Flügelhaut
    "hummel": Steckbrief("oben", "schwirren", 0.16, fluegel="haut", dicke=3.0),
    "wintermuecke": Steckbrief("oben", "schwirren", 0.13, fluegel="haut", dicke=1.5),
    "gluehwuermchen": Steckbrief("oben", "glimmen", 0.12, dicke=2.0, glimmt=("#e8f06a", "#f6f08a")),
    "libelle": Steckbrief("oben", "schweben", 0.36, fluegel="libelle", dicke=1.5),
    "prachtlibelle": Steckbrief("oben", "schweben", 0.34, fluegel="libelle", dicke=1.5),
    "helikopterlibelle": Steckbrief("oben", "schweben", 0.50, fluegel="libelle", dicke=1.5),
    # von der Seite
    "grashuepfer": Steckbrief("seite", "huepfen", 0.20, dicke=1.5),
    "grille": Steckbrief("seite", "huepfen", 0.18, dicke=1.5),
    "schneefloh": Steckbrief("seite", "huepfen", 0.10, dicke=1.5, ohne=SCHNEE),
    "weinbergschnecke": Steckbrief("seite", "schleichen", 0.20, dicke=2.5),
    "gottesanbeterin": Steckbrief("seite", "lauern", 0.28, dicke=1.0),
    "orchideenmantis": Steckbrief("seite", "lauern", 0.26, dicke=1.25),
    "laternentraeger": Steckbrief("seite", "klettern", 0.26, dicke=1.5),
}

# Bei den Faltern gehören neben Spalte 7 und 8 die Fühler mit ihrem Rand zum Körper
FUEHLER = {(5, 0), (4, 1), (5, 1), (6, 1), (6, 2), (10, 0), (9, 1), (10, 1), (11, 1), (9, 2)}


# ---- Bausteine --------------------------------------------------------------------------------
@dataclass
class El:
    """Ein Quader oder eine flache Fläche. UVs in Pixeln des Feldes (0..16), Felder nur im Weltmodell."""
    a: tuple[float, float, float]
    b: tuple[float, float, float]
    seiten: dict[str, tuple[float, float, float, float]]
    feld: int = 0
    drehung: tuple[str, float, tuple[float, float, float]] | None = None


@dataclass
class Bau:
    kid: str
    sb: Steckbrief
    welt: list[El]
    bilder: list[np.ndarray]                    # je Stellung ein Bewegungsbild (BILD × BILD × 4)
    hand: list[El]
    hand_bild: np.ndarray                       # 16 × 16 × 4
    fassungen: dict[str, list[tuple[int, int]]]  # Name → [(Bild, Ticks)]; ein Eintrag = steht still
    weich: bool                                  # Bilder ineinander überblenden (Glühen)
    ruhe: int                                    # Stellung, in der das Tier aussieht wie sein Bild
    verschiebung: tuple[float, float, float]     # vom Bildraster zum Ankerpunkt (8, 8, 8)
    laenge: float
    ausdehnung: float
    hoehe: float
    vorne: int


def rgba(hexwert: str) -> tuple[int, int, int]:
    col = items.c(hexwert)
    return col[0], col[1], col[2]


def abstand(maske: np.ndarray) -> np.ndarray:
    """Wie weit jedes Pixel vom Rand entfernt ist (4er-Nachbarschaft): 1 am Rand, 0 außerhalb."""
    h, w = maske.shape
    d = np.zeros((h, w), dtype=int)
    q = deque()
    nachbarn = ((1, 0), (-1, 0), (0, 1), (0, -1))
    for y in range(h):
        for x in range(w):
            if maske[y, x] and any(not (0 <= x + dx < w and 0 <= y + dy < h) or not maske[y + dy, x + dx]
                                   for dx, dy in nachbarn):
                d[y, x] = 1
                q.append((x, y))
    while q:
        x, y = q.popleft()
        for dx, dy in nachbarn:
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and maske[ny, nx] and d[ny, nx] == 0:
                d[ny, nx] = d[y, x] + 1
                q.append((nx, ny))
    return d


def viertel(v: float) -> float:
    return round(v * 4) / 4


def elemente(hf: np.ndarray, ansicht: str, feld: int, y_flach: float, drehung=None) -> list[El]:
    """Zeilenweise Quader aus einem Dickenfeld: -1 leer, 0 flache Haut, sonst (halbe) Dicke.

    "seite"/"vorn": Bild in der xy-Ebene (Zeile r liegt zwischen y = 15 - r und 16 - r), die Dicke
    reicht nach beiden Seiten um z = 8. "oben": Bild in der xz-Ebene (Zeile r zwischen z = r und r + 1),
    die Dicke reicht von y = 0 nach oben; flache Haut liegt auf y = y_flach. Seiten, die ein gleich dicker
    oder dickerer Nachbar desselben Teils verdeckt, fallen weg."""
    def h_an(r, c):
        return float(hf[r, c]) if 0 <= r < 16 and 0 <= c < 16 and hf[r, c] > 0 else 0.0

    out = []
    for r in range(16):
        c = 0
        while c < 16:
            h = float(hf[r, c])
            if h < 0:
                c += 1
                continue
            c0 = c
            while c < 16 and float(hf[r, c]) == h:
                c += 1
            c1 = c
            vorn = (c0, r, c1, r + 1)
            hinten = (c1, r, c0, r + 1)
            if ansicht in ("seite", "vorn"):
                y0, y1 = 15 - r, 16 - r
                if h == 0:
                    out.append(El((c0, y0, 8), (c1, y1, 8), {"south": vorn, "north": hinten}, feld, drehung))
                    continue
                seiten = {"south": vorn, "north": hinten}
                if any(h_an(r - 1, k) < h for k in range(c0, c1)):
                    seiten["up"] = vorn
                if any(h_an(r + 1, k) < h for k in range(c0, c1)):
                    seiten["down"] = vorn
                if h_an(r, c1) < h:
                    seiten["east"] = (c1 - 1, r, c1, r + 1)
                if h_an(r, c0 - 1) < h:
                    seiten["west"] = (c0, r, c0 + 1, r + 1)
                out.append(El((c0, y0, 8 - h), (c1, y1, 8 + h), seiten, feld, drehung))
            else:
                if h == 0:
                    out.append(El((c0, y_flach, r), (c1, y_flach, r + 1),
                                  {"up": vorn, "down": (c0, r + 1, c1, r)}, feld, drehung))
                    continue
                seiten = {"up": vorn, "down": (c0, r + 1, c1, r)}
                if any(h_an(r - 1, k) < h for k in range(c0, c1)):
                    seiten["north"] = hinten
                if any(h_an(r + 1, k) < h for k in range(c0, c1)):
                    seiten["south"] = vorn
                if h_an(r, c1) < h:
                    seiten["east"] = (c1 - 1, r, c1, r + 1)
                if h_an(r, c0 - 1) < h:
                    seiten["west"] = (c0, r, c0 + 1, r + 1)
                out.append(El((c0, 0, r), (c1, h, r + 1), seiten, feld, drehung))
    return out


def fluegelmasken(px: np.ndarray, sb: Steckbrief) -> tuple[np.ndarray, np.ndarray] | None:
    """Linker und rechter Flügel (oder Manta-Flosse) als Masken; None ohne bewegliche Flügel."""
    alpha = px[:, :, 3].astype(int)
    da = alpha > 0
    zeilen, spalten = np.mgrid[0:16, 0:16]
    if sb.fluegel == "falter":
        koerper = (spalten == 7) | (spalten == 8)
        for x, y in FUEHLER:
            koerper[y, x] = True
        fl = da & ~koerper
    elif sb.fluegel == "libelle":
        band = ((zeilen <= 3) & (spalten >= 5) & (spalten <= 10)) | ((zeilen >= 4) & (spalten >= 6) & (spalten <= 9))
        fl = da & ~(band & (alpha == 255))
    elif sb.fluegel == "haut":
        fl = da & (alpha < 255)
    elif sb.fluegel == "flossen":
        fl = da & ((spalten <= 3) | (spalten >= 12)) & (zeilen >= 5) & (zeilen <= 11)
    else:
        return None
    return fl & (spalten < 8), fl & (spalten >= 8)


def schwanzwurzel(da: np.ndarray) -> int:
    """Erste Spalte der Schwanzflosse: gleich hinter der schmalsten Stelle im hinteren Drittel."""
    spalten = [x for x in range(16) if da[:, x].any()]
    x0, x1 = spalten[0], spalten[-1]
    hoehe = {x: int(da[:, x].sum()) for x in spalten}
    kandidaten = [x for x in spalten if x0 + 0.6 * (x1 - x0) <= x <= x1 - 2]
    schmal = min(kandidaten, key=lambda x: (hoehe[x], -x))
    return schmal + 1


def deckend_machen(px: np.ndarray, schwelle: int) -> np.ndarray:
    out = px.copy()
    dick = out[:, :, 3] >= schwelle
    out[dick, 3] = 255
    return out


def glimmfarbe(col: np.ndarray, stufe: int) -> np.ndarray:
    """Glühen von matt (0) bis hell (GLIMMSTUFEN - 1)."""
    t = stufe / (GLIMMSTUFEN - 1)
    matt = np.array([118, 122, 64], dtype=float)
    hell = np.array([255, 252, 196], dtype=float)
    basis = col[:3].astype(float)
    ziel = matt * (1 - t) + hell * t
    return np.clip(basis * 0.25 + ziel * 0.75, 0, 255).astype(np.uint8)


# ---- ein Tier bauen ---------------------------------------------------------------------------
def bauen(kid: str, sprite: Image.Image, sb: Steckbrief) -> Bau:
    px = np.asarray(sprite.convert("RGBA"), dtype=np.uint8).copy()
    welt_px = px.copy()
    for hexwert in sb.ohne:
        r, g, b = rgba(hexwert)
        weg = (welt_px[:, :, 0] == r) & (welt_px[:, :, 1] == g) & (welt_px[:, :, 2] == b)
        welt_px[weg] = 0
    da = welt_px[:, :, 3] > 0
    dick = welt_px[:, :, 3] >= sb.deckend
    oben = sb.ansicht == "oben"

    # bewegliche Teile
    fluegel = fluegelmasken(welt_px, sb)
    schwanz = np.zeros((16, 16), dtype=bool)
    wurzel = None
    if sb.schwanz is not None:
        wurzel = schwanzwurzel(da) if sb.schwanz < 0 else sb.schwanz
        schwanz[:, wurzel:] = da[:, wurzel:]
    beweglich = schwanz.copy()
    if fluegel:
        beweglich |= fluegel[0] | fluegel[1]

    # Dicke: Abstand zum Rand über die ganze Gestalt, damit der Körper zwischen Flügeln dick wird
    d = abstand(da)
    hf = np.full((16, 16), -1.0)
    for y in range(16):
        for x in range(16):
            if not da[y, x]:
                continue
            hf[y, x] = viertel(min(sb.dicke, 0.5 + (d[y, x] - 1) * sb.stufe)) if dick[y, x] else 0.0
    koerper_hf = np.where(beweglich, -1.0, hf)
    hoechste = float(koerper_hf.max()) if (koerper_hf > 0).any() else 1.0
    y_flach = viertel(max(0.5, hoechste * 0.6))

    statisch = deckend_machen(welt_px, sb.deckend)
    statisch[beweglich] = 0

    welt: list[El] = elemente(koerper_hf, sb.ansicht, 0, y_flach)
    stellungen: list[np.ndarray] = []           # Inhalt der Felder je Stellung (16 × 16 × 4)
    stellung_els: list[list[El]] = []
    ruhe = 0

    if fluegel:
        links, rechts = fluegel
        winkel = FLUEGEL_FALTER if sb.fluegel == "falter" else DREI
        ruhe = winkel.index(0.0)
        zl = [y for y in range(16) if (links | rechts)[y].any()]
        za, zb = zl[0], zl[-1] + 1
        nz = zb - za
        xs_l = [x for x in range(16) if links[:, x].any()]
        xs_r = [x for x in range(16) if rechts[:, x].any()]
        gl, gr = xs_l[-1] + 1, xs_r[0]                 # Gelenke
        xa, xb = xs_l[0], xs_r[-1] + 1
        nx_l, nx_r = gl - xa, xb - gr
        if nz > 16 or max(nx_l, nx_r) > 8:
            raise SystemExit(f"{kid}: Flügel passen nicht ins Feld")
        hautfarben = deckend_machen(welt_px, 256)      # Flügel behalten ihre Deckkraft
        y_w = viertel(max(0.5, hoechste * 0.6))
        zm = (za + zb) / 2
        for i, w in enumerate(winkel):
            f = 1 + i
            inhalt = np.zeros((16, 16, 4), dtype=np.uint8)
            els = []
            if w < 60:
                inhalt[links] = hautfarben[links]
                inhalt[rechts] = hautfarben[rechts]
                for (x0, x1, gelenk, vz) in ((xa, gl, gl, -1), (gr, xb, gr, 1)):
                    flach = {"up": (x0, za, x1, zb), "down": (x0, zb, x1, za)}
                    dreh = (("z", vz * w, (gelenk, y_w, zm)) if w else None)
                    els.append(El((x0, y_w, za), (x1, y_w, zb), flach, f, dreh))
            else:
                # hochgeklappt: senkrechte Fläche am Gelenk, das Feld hält den Flügel quer
                for pu in range(nz):
                    for pv in range(nx_l):
                        inhalt[pv, pu] = hautfarben[za + pu, xa + pv] if links[za + pu, xa + pv] else 0
                    for pv in range(nx_r):
                        inhalt[8 + pv, pu] = hautfarben[za + pu, xb - 1 - pv] if rechts[za + pu, xb - 1 - pv] else 0
                kipp = 90.0 - w                       # 0 oder 22,5: wieder nach außen geneigt
                for (gelenk, nx, v0, vz) in ((gl, nx_l, 0, 1), (gr, nx_r, 8, -1)):
                    seiten = {"west": (0, v0, nz, v0 + nx), "east": (nz, v0, 0, v0 + nx)}
                    dreh = (("z", vz * kipp, (gelenk, y_w, zm)) if kipp else None)
                    els.append(El((gelenk, y_w, za), (gelenk, y_w + nx, zb), seiten, f, dreh))
            stellungen.append(inhalt)
            stellung_els.append(els)
    elif wurzel is not None:
        ruhe = DREI.index(0.0)
        schwanz_hf = np.where(schwanz, np.where(hf > 0, 0.5, hf), -1.0)
        dicht = deckend_machen(welt_px, sb.deckend)
        y_mitte = 0.25 if oben else 0.0
        for i, w in enumerate(DREI):
            inhalt = np.zeros((16, 16, 4), dtype=np.uint8)
            inhalt[schwanz] = dicht[schwanz]
            if oben:
                dreh = ("z", w, (wurzel, y_mitte, 8)) if w else None
            else:
                dreh = ("y", w, (wurzel, 8, 8)) if w else None
            stellungen.append(inhalt)
            stellung_els.append(elemente(schwanz_hf, sb.ansicht, 1 + i, y_flach, dreh))

    for els in stellung_els:
        welt.extend(els)

    # Bewegungsbilder
    glimm = np.zeros((16, 16), dtype=bool)
    for hexwert in sb.glimmt:
        r, g, b = rgba(hexwert)
        glimm |= (statisch[:, :, 0] == r) & (statisch[:, :, 1] == g) & (statisch[:, :, 2] == b)
    bilder = []
    anzahl = len(stellungen) or (GLIMMSTUFEN if glimm.any() else 1)
    for i in range(anzahl):
        b = np.zeros((BILD, BILD, 4), dtype=np.uint8)
        feld0 = statisch.copy()
        if glimm.any():
            for y, x in zip(*np.nonzero(glimm)):
                feld0[y, x, :3] = glimmfarbe(feld0[y, x], i)
        b[0:16, 0:16] = feld0
        if stellungen:
            f = 1 + i
            fx, fy = (f % FELDER) * FELD, (f // FELDER) * FELD
            b[fy:fy + 16, fx:fx + 16] = stellungen[i]
        bilder.append(b)

    # Fassungen: Abfolge (Bild, Ticks)
    if fluegel and sb.fluegel == "falter":
        fassungen = {"flug": [(5, 1), (3, 1), (1, 1), (0, 1), (2, 1), (4, 1)],
                     "rast": [(1, 1)] if sb.motte else [(5, 60), (4, 2), (3, 2), (2, 40), (3, 2), (4, 2)]}
    elif fluegel and sb.fluegel == "flossen":
        fassungen = {"schwimmt": [(1, 5), (2, 8), (1, 5), (0, 8)],
                     "ruhe": [(1, 12), (2, 12), (1, 12), (0, 12)],
                     "zappelt": [(0, 2), (2, 2)]}
    elif fluegel:
        fassungen = {"flug": [(0, 1), (2, 1)], "rast": [(1, 1)]}
    elif wurzel is not None:
        fassungen = {"schwimmt": [(1, 3), (0, 4), (1, 3), (2, 4)],
                     "ruhe": [(1, 8), (0, 8), (1, 8), (2, 8)],
                     "zappelt": [(0, 1), (2, 1)]}
    elif glimm.any():
        fassungen = {"glimmt": [(0, 24), (1, 6), (2, 6), (3, 16), (2, 6), (1, 6)]}
    else:
        fassungen = {"ruhe": [(0, 1)]}

    # Ankerpunkt aus der Ruhestellung
    ruhe_els = [e for e in welt if e.feld == 0] + (stellung_els[ruhe] if stellung_els else [])
    lo = np.array([min(min(e.a[k], e.b[k]) for e in ruhe_els) for k in range(3)], dtype=float)
    hi = np.array([max(max(e.a[k], e.b[k]) for e in ruhe_els) for k in range(3)], dtype=float)
    mitte = (lo + hi) / 2
    if sb.fisch:
        verschiebung = 8 - mitte
    elif oben:
        verschiebung = np.array([8 - mitte[0], 8 - lo[1], 8 - mitte[2]])
    else:
        verschiebung = np.array([8 - mitte[0], 8 - lo[1], 0.0])
    ausmass = hi - lo
    richtung = sb.kopfrichtung
    laenge = {"links": ausmass[0], "oben": ausmass[2], "vorn": max(ausmass[0], ausmass[1])}[richtung]
    vorne = {"links": 90, "oben": 180, "vorn": 0}[richtung]
    hoehe = float(hi[1] + verschiebung[1] - 8)

    # festes Modell für die Hand: aufrecht wie das Bild, Flügel und Schwanz dünn
    hand_px = deckend_machen(px, sb.deckend)
    voll = px[:, :, 3] > 0
    dv = abstand(voll)
    hand_hf = np.full((16, 16), -1.0)
    duenn = np.zeros((16, 16), dtype=bool)
    hand_fl = fluegelmasken(px, sb)
    if hand_fl:
        duenn |= hand_fl[0] | hand_fl[1]
    if wurzel is not None:
        duenn[:, wurzel:] |= voll[:, wurzel:]
    for y in range(16):
        for x in range(16):
            if not voll[y, x]:
                continue
            if px[y, x, 3] < sb.deckend:
                hand_hf[y, x] = 0.0
            elif duenn[y, x]:
                hand_hf[y, x] = 0.25
            else:
                hand_hf[y, x] = viertel(min(min(sb.dicke, 1.5), 0.5 + (dv[y, x] - 1) * 0.5))
    hand = elemente(hand_hf, "seite", 0, 0.0)

    return Bau(kid, sb, welt, bilder, hand, hand_px, fassungen, bool(glimm.any()) and not stellungen, ruhe,
               tuple(float(v) for v in verschiebung), float(laenge), float(ausmass.max()), hoehe, vorne)


# ---- Java-Modelle -----------------------------------------------------------------------------
def element_json(el: El, felder: bool, verschiebung=(0.0, 0.0, 0.0)) -> dict:
    k = 16 / BILD if felder else 1.0
    fx, fy = ((el.feld % FELDER) * FELD, (el.feld // FELDER) * FELD) if felder else (0, 0)
    sx, sy, sz = verschiebung
    out = {"from": [r4(el.a[0] + sx), r4(el.a[1] + sy), r4(el.a[2] + sz)],
           "to": [r4(el.b[0] + sx), r4(el.b[1] + sy), r4(el.b[2] + sz)]}
    for v in out["from"] + out["to"]:
        if not -16 <= v <= 32:
            raise SystemExit(f"Koordinate {v} liegt außerhalb von -16..32")
    if el.drehung:
        achse, winkel, (ox, oy, oz) = el.drehung
        if winkel not in WINKEL:
            raise SystemExit(f"Winkel {winkel} versteht nicht jede Java-Fassung")
        out["rotation"] = {"origin": [r4(ox + sx), r4(oy + sy), r4(oz + sz)], "axis": achse, "angle": winkel}
    out["faces"] = {s: {"uv": [r4((u1 + fx) * k), r4((v1 + fy) * k), r4((u2 + fx) * k), r4((v2 + fy) * k)],
                        "texture": "#0"}
                    for s, (u1, v1, u2, v2) in el.seiten.items()}
    return out


# Anzeige des festen Modells wie bei minecraft:item/generated (das Bild liegt genauso im Raum)
HAND_ANZEIGE = {
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13],
                              "scale": [0.68, 0.68, 0.68]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
}


def schreibe_json(pfad: Path, obj, kompakt=False):
    pfad.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(obj, ensure_ascii=False, separators=(",", ":")) if kompakt else \
        json.dumps(obj, ensure_ascii=False, indent=2)
    pfad.write_text(text + "\n", "utf-8")


def leeren(d: Path):
    if d.exists():
        shutil.rmtree(d)
    d.mkdir(parents=True)


def write_java(assets: Path, bauten: dict[str, Bau]):
    tex = assets / NS / "textures" / "item" / "kreatur"
    mod = assets / NS / "models" / "item" / "kreatur"
    defs = assets / NS / "items" / "kreatur"
    for d in (tex, mod, defs):
        leeren(d)
    for kid, bau in sorted(bauten.items()):
        teilchen = f"{NS}:item/{kid}"
        erste = next(iter(bau.fassungen))
        schreibe_json(mod / f"{kid}.json", {
            "textures": {"0": f"{NS}:item/kreatur/{kid}_{erste}", "particle": teilchen},
            "elements": [element_json(e, True, bau.verschiebung) for e in bau.welt]}, kompakt=True)
        for name, abfolge in bau.fassungen.items():
            if len(abfolge) == 1:
                Image.fromarray(bau.bilder[abfolge[0][0]], "RGBA").save(tex / f"{kid}_{name}.png")
            else:
                Image.fromarray(np.concatenate(bau.bilder, axis=0), "RGBA").save(tex / f"{kid}_{name}.png")
                schreibe_json(tex / f"{kid}_{name}.png.mcmeta", {"animation": {
                    "interpolate": bau.weich, "frametime": 1,
                    "frames": [{"index": i, "time": t} for i, t in abfolge]}})
            schreibe_json(mod / f"{kid}_{name}.json", {
                "parent": f"{NS}:item/kreatur/{kid}",
                "textures": {"0": f"{NS}:item/kreatur/{kid}_{name}", "particle": teilchen}})
            schreibe_json(defs / f"{kid}_{name}.json", {"model": {
                "type": "minecraft:model", "model": f"{NS}:item/kreatur/{kid}_{name}"}})
        Image.fromarray(bau.hand_bild, "RGBA").save(tex / f"{kid}_hand.png")
        schreibe_json(mod / f"{kid}_hand.json", {
            "textures": {"0": f"{NS}:item/kreatur/{kid}_hand", "particle": teilchen},
            "elements": [element_json(e, False) for e in bau.hand],
            "display": HAND_ANZEIGE}, kompakt=True)
        # das Tier selbst: im Inventar das flache Bild, in der Hand, am Boden und im Rahmen in 3D
        schreibe_json(assets / NS / "items" / f"{kid}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"{NS}:item/{kid}"}}],
            "fallback": {"type": "minecraft:model", "model": f"{NS}:item/kreatur/{kid}_hand"}}})


def plugin_daten(bauten: dict[str, Bau]) -> dict:
    """kreatur-modelle.json: alles, was das Plugin über die Weltmodelle wissen muss."""
    return {kid: {
        "ansicht": b.sb.ansicht,
        "bewegung": b.sb.bewegung,
        "groesse": b.sb.groesse,
        "vorne": b.vorne,
        "laenge": r4(b.laenge),
        "ausdehnung": r4(b.ausdehnung),
        "hoehe": r4(b.hoehe),
        "fassungen": list(b.fassungen),
    } for kid, b in sorted(bauten.items())}


# ---- Zeichnen: Vorschau und Selbstprüfung ------------------------------------------------------
NORMALE = {"east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0), "south": (0, 0, 1),
           "north": (0, 0, -1)}


def _ecken(a, b, seite):
    """Java-Konvention: Ursprungsecke der Seite und die Punkte am Ende von U und V."""
    x1, y1, z1 = a
    x2, y2, z2 = b
    return {
        "north": ((x2, y2, z1), (x1, y2, z1), (x2, y1, z1)),
        "south": ((x1, y2, z2), (x2, y2, z2), (x1, y1, z2)),
        "east": ((x2, y2, z2), (x2, y2, z1), (x2, y1, z2)),
        "west": ((x1, y2, z1), (x1, y2, z2), (x1, y1, z1)),
        "up": ((x1, y2, z1), (x2, y2, z1), (x1, y2, z2)),
        "down": ((x1, y1, z2), (x2, y1, z2), (x1, y1, z1)),
    }[seite]


def drehmatrix(achse: str, winkel: float) -> np.ndarray:
    """Rechtshändige Drehung, wie Minecraft Elemente dreht (+z dreht +x nach +y)."""
    t = math.radians(winkel)
    co, si = math.cos(t), math.sin(t)
    return {"x": np.array([[1, 0, 0], [0, co, -si], [0, si, co]]),
            "y": np.array([[co, 0, si], [0, 1, 0], [-si, 0, co]]),
            "z": np.array([[co, -si, 0], [si, co, 0], [0, 0, 1]])}[achse]


def ansicht(winkel_y: float, winkel_x: float = 30.0) -> np.ndarray:
    """Erst um die Hochachse, dann um x drehen (positiv: von oben); man schaut danach entlang -z."""
    return drehmatrix("x", winkel_x) @ drehmatrix("y", winkel_y)


def flaechen(els: list[El], bild: np.ndarray, felder: bool, verschiebung=(0.0, 0.0, 0.0)) -> list:
    """Sichtbare Seiten: (Ecken, Normale, UV in Texturpixeln)."""
    out = []
    v = np.array(verschiebung, dtype=float)
    for el in els:
        fx, fy = ((el.feld % FELDER) * FELD, (el.feld // FELDER) * FELD) if felder else (0, 0)
        if el.drehung:
            achse, winkel, o = el.drehung
            m, o = drehmatrix(achse, winkel), np.array(o, dtype=float)
        else:
            m, o = np.eye(3), np.zeros(3)
        for seite, (u1, v1, u2, v2) in el.seiten.items():
            ecken = [m @ (np.array(p, dtype=float) - o) + o + v for p in _ecken(el.a, el.b, seite)]
            out.append((ecken, m @ np.array(NORMALE[seite], dtype=float), (u1 + fx, v1 + fy, u2 + fx, v2 + fy)))
    return out


def zeichne(fl: list, bild: np.ndarray, groesse: int, winkel_y=-35.0, winkel_x=30.0, fein=4, rand=0.08,
            fest=None, licht=True) -> Image.Image:
    """Orthografisch mit z-Puffer. fest = (k, ox, oy): feste Abbildung statt einpassen."""
    R = ansicht(winkel_y, winkel_x)
    W = groesse * fein
    if fest:
        k, ox, oy = fest[0] * fein, fest[1] * fein, fest[2] * fein
    else:
        pts = np.array([R @ p for f in fl for p in f[0]])
        sx, sy = pts[:, 0], -pts[:, 1]
        k = W * (1 - 2 * rand) / max(sx.max() - sx.min(), sy.max() - sy.min(), 1e-6)
        ox = W / 2 - k * (sx.max() + sx.min()) / 2
        oy = W / 2 - k * (sy.max() + sy.min()) / 2
    bh, bw = bild.shape[0], bild.shape[1]
    farbe = np.zeros((W, W, 3), dtype=float)
    alpha = np.zeros((W, W), dtype=bool)
    tiefe = np.full((W, W), -1e9)
    lichtrichtung = np.array([0.35, 1.0, 0.6]) / np.linalg.norm([0.35, 1.0, 0.6])
    for (o, pu, pv), n, (u1, v1, u2, v2) in fl:
        nr = R @ n
        if nr[2] <= 1e-6:
            continue
        q0, q1, q2 = R @ o, R @ pu, R @ pv
        s0 = np.array([ox + k * q0[0], oy - k * q0[1]])
        e1 = np.array([k * (q1[0] - q0[0]), -k * (q1[1] - q0[1])])
        e2 = np.array([k * (q2[0] - q0[0]), -k * (q2[1] - q0[1])])
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        ecken = np.array([s0, s0 + e1, s0 + e2, s0 + e1 + e2])
        x0, x1 = max(int(math.floor(ecken[:, 0].min())), 0), min(int(math.ceil(ecken[:, 0].max())), W)
        y0, y1 = max(int(math.floor(ecken[:, 1].min())), 0), min(int(math.ceil(ecken[:, 1].max())), W)
        if x0 >= x1 or y0 >= y1:
            continue
        yy, xx = np.mgrid[y0:y1, x0:x1].astype(float)
        dx, dy = xx + 0.5 - s0[0], yy + 0.5 - s0[1]
        s = (dx * e2[1] - dy * e2[0]) / det
        t = (e1[0] * dy - e1[1] * dx) / det
        drin = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
        if not drin.any():
            continue
        d = q0[2] + s * (q1[2] - q0[2]) + t * (q2[2] - q0[2])
        uu, vv = u1 + s * (u2 - u1), v1 + t * (v2 - v1)
        u = np.clip(np.floor(uu - 1e-7 * np.sign(u2 - u1)), 0, bw - 1).astype(int)
        v = np.clip(np.floor(vv - 1e-7 * np.sign(v2 - v1)), 0, bh - 1).astype(int)
        texel = bild[v, u]
        drin &= texel[:, :, 3] >= 100
        ausschnitt = tiefe[y0:y1, x0:x1]
        vorne = drin & (d > ausschnitt + 1e-6)
        ausschnitt[vorne] = d[vorne]
        hell = (0.62 + 0.38 * max(0.0, float(n @ lichtrichtung))) if licht else 1.0
        farbe[y0:y1, x0:x1][vorne] = texel[:, :, :3][vorne] * hell
        alpha[y0:y1, x0:x1] |= vorne
    rgba_bild = np.zeros((W, W, 4), dtype=np.uint8)
    rgba_bild[:, :, :3] = np.clip(farbe, 0, 255).astype(np.uint8)
    rgba_bild[:, :, 3] = alpha * 255
    img = Image.fromarray(rgba_bild, "RGBA")
    return img.resize((groesse, groesse), Image.Resampling.LANCZOS) if fein > 1 else img


def stellung_els(bau: Bau, stellung: int) -> list[El]:
    """Die Elemente, die in dieser Stellung zu sehen sind (Körper und das Feld der Stellung)."""
    return [e for e in bau.welt if e.feld in (0, 1 + stellung)]


def selbstpruefung(bauten: dict[str, Bau], imgs: dict[str, Image.Image]) -> list[str]:
    """Von vorn (Hand) und aus der Zeichenrichtung (Welt, Ruhestellung) muss genau das Bild erscheinen."""
    probleme = []
    for kid, bau in bauten.items():
        ref = np.asarray(imgs[kid].convert("RGBA")).astype(int)
        hand = np.asarray(zeichne(flaechen(bau.hand, bau.hand_bild, False), bau.hand_bild, 16, 0, 0, fein=1,
                                  fest=(1, 0, 16), licht=False)).astype(int)
        sichtbar = ref[:, :, 3] >= 100
        if (hand[:, :, 3] > 0).tolist() != sichtbar.tolist() or \
                np.abs(hand[:, :, :3] - ref[:, :, :3])[sichtbar].max(initial=0) > 1:
            probleme.append(f"{kid}: das Handmodell zeigt von vorn nicht das Bild")
        bild = bau.bilder[bau.ruhe]
        fl = flaechen(stellung_els(bau, bau.ruhe), bild, True)
        if bau.sb.ansicht == "oben":
            welt = zeichne(fl, bild, 16, 0, 90, fein=1, fest=(1, 0, 0), licht=False)
        else:
            welt = zeichne(fl, bild, 16, 0, 0, fein=1, fest=(1, 0, 16), licht=False)
        welt = np.asarray(welt).astype(int)
        erwartet = bild[0:16, 0:16].astype(int).copy()
        if any(e.feld == 1 + bau.ruhe for e in bau.welt):
            f = 1 + bau.ruhe
            fx, fy = (f % FELDER) * FELD, (f // FELDER) * FELD
            teil = bild[fy:fy + 16, fx:fx + 16].astype(int)
            erwartet[teil[:, :, 3] > 0] = teil[teil[:, :, 3] > 0]
        sicht = erwartet[:, :, 3] >= 100
        if (welt[:, :, 3] > 0).tolist() != sicht.tolist() or \
                np.abs(welt[:, :, :3] - erwartet[:, :, :3])[sicht].max(initial=0) > 1:
            probleme.append(f"{kid}: das Weltmodell zeigt aus der Zeichenrichtung nicht das Bild")
    return probleme


def vorschau(bauten: dict[str, Bau], cat: dict[str, dict], out: Path, zelle=150):
    """Übersicht aller Tiere als 3D-Modell (docs/bilder/kreaturen.png)."""
    from PIL import ImageFont
    from .schrift import FONT_FILE
    font = ImageFont.truetype(str(FONT_FILE), 13)
    head = ImageFont.truetype(str(FONT_FILE), 18)
    gruppen = [("fische", "Fische in 3D, Schwanzflosse in Bewegung"),
               ("insekten", "Insekten in 3D, Flügel im Schlag")]
    spalten = 9
    zeilen = []
    for g, titel in gruppen:
        keys = [k for k in cat if cat[k]["gruppe"] == g and k in bauten]
        zeilen.append(("titel", titel))
        for i in range(0, len(keys), spalten):
            zeilen.append(("tiere", keys[i:i + spalten]))
    hoehe = sum(34 if z[0] == "titel" else zelle for z in zeilen) + 20
    img = Image.new("RGBA", (spalten * zelle + 20, hoehe), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    y = 10
    for art, wert in zeilen:
        if art == "titel":
            d.text((14, y + 6), wert, font=head, fill=(122, 82, 54, 255))
            y += 34
            continue
        for i, kid in enumerate(wert):
            bau = bauten[kid]
            x = 10 + i * zelle
            d.rounded_rectangle((x + 5, y + 2, x + zelle - 5, y + zelle - 6), radius=12, fill=(244, 234, 212, 255))
            stellung = bau.ruhe
            if bau.sb.fluegel == "falter":
                stellung = FLUEGEL_FALTER.index(22.5)
            elif bau.sb.schwanz is not None and len(bau.bilder) == 3:
                stellung = 0
            bild = bau.bilder[min(stellung, len(bau.bilder) - 1)] if not bau.sb.glimmt else bau.bilder[-1]
            fl = flaechen(stellung_els(bau, stellung), bild, True)
            if bau.sb.ansicht == "oben":
                bild_3d = zeichne(fl, bild, zelle - 30, winkel_y=-30, winkel_x=48)
            else:
                bild_3d = zeichne(fl, bild, zelle - 30, winkel_y=-28, winkel_x=18)
            img.alpha_composite(bild_3d, (x + 15, y + 4))
            name = cat[kid]["name"]
            w = d.textlength(name, font=font)
            if w > zelle - 12:
                name = name[:14] + "…"
                w = d.textlength(name, font=font)
            d.text((x + (zelle - w) / 2, y + zelle - 26), name, font=font, fill=(90, 62, 40, 255))
        y += zelle
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


# ---- Ablauf -----------------------------------------------------------------------------------
def alle(imgs: dict[str, Image.Image], cat: dict[str, dict]) -> dict[str, Bau]:
    tiere = [k for k in cat if cat[k]["gruppe"] in ("fische", "insekten")]
    fehlt = sorted(set(tiere) - set(STECKBRIEFE))
    zuviel = sorted(set(STECKBRIEFE) - set(tiere))
    if fehlt or zuviel:
        raise SystemExit(f"Steckbriefe passen nicht zu kreaturen.yml: fehlt {fehlt}, zu viel {zuviel}")
    return {k: bauen(k, imgs[k], STECKBRIEFE[k]) for k in tiere}


def build(assets: Path, imgs: dict[str, Image.Image], cat: dict[str, dict]) -> dict[str, Bau]:
    """Wird von items.build aufgerufen, nachdem die flachen Bilder geschrieben sind."""
    bauten = alle(imgs, cat)
    probleme = selbstpruefung(bauten, imgs)
    if probleme:
        raise SystemExit("Tiermodelle:\n  " + "\n  ".join(probleme))
    write_java(assets, bauten)
    schreibe_json(RES / "kreatur-modelle.json", plugin_daten(bauten))
    vorschau(bauten, cat, ROOT / "docs" / "bilder" / "kreaturen.png")
    return bauten


def main():
    cat = items.catalog()
    imgs = {}
    for fn in (items.draw_fish, items.draw_bugs, items.draw_inseltiere):
        imgs.update(fn())
    bauten = alle(imgs, cat)
    probleme = selbstpruefung(bauten, imgs)
    for p in probleme:
        print(p)
    vorschau(bauten, cat, ROOT / "docs" / "bilder" / "kreaturen.png")
    teile = sum(len(b.welt) for b in bauten.values())
    print(f"{len(bauten)} Tiere, {teile} Elemente in den Weltmodellen, Vorschau: docs/bilder/kreaturen.png")


if __name__ == "__main__":
    main()
