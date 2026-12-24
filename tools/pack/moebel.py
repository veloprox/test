"""Möbel für Pfotenhain: 3D-Modelle aus Quadern, Pixel-Stoffe, Java-Modelle, Bedrock-Blockgeometrien,
Geyser-Zuordnung, Symbole und Vorschau. Alles wird hier prozedural gebaut, es gibt keine fremden Grafiken.

    python -m tools.pack.moebel            # nur Vorschau (docs/bilder/moebel.png)

Normalerweise ruft `python -m tools.pack.build` das hier mit auf. Erzeugt werden:
    resourcepack/assets/pfotenhain/textures/item/moebel/<stoff>.png    Java: gemeinsame Stoff-Kacheln
    resourcepack/assets/pfotenhain/models/moebel/<id>.json             Java: Modell am Ankerblock (Welt)
    resourcepack/assets/pfotenhain/models/moebel/<id>_inv.json         Java: mittiges Modell fürs Inventar
    resourcepack/assets/pfotenhain/items/moebel/<id>.json              Java: Item-Definition
    <bedrock>/models/blocks/pfotenhain/moebel/<id>.geo.json            Bedrock: Geometrie je Zelle und Drehung
    <bedrock>/textures/blocks/pfotenhain/moebel/<id>.png               Bedrock: Textur je Möbel
    <bedrock>/textures/terrain_texture.json
    dist/geyser/pfotenhain_moebel.json                                 Geyser: Blöcke (Format 1)
    plugin/src/main/resources/geyser/pfotenhain_moebel.json            (das Plugin legt sie bei Geyser ab)
    plugin/src/main/resources/moebel-modelle.json                      Zellen, Sitze, Licht, Bedrock-Träger
    docs/bilder/moebel.png                                             Übersicht

So kommen die Möbel ins Spiel (Plugin, Paket dev.pfotenhain.moebel):
  * Java: ein Item-Display mit dem 3D-Modell am Ankerblock, je Zelle ein Interaction-Wesen zum
    Anklicken, Barrieren in festen Zellen und ein Lichtblock in der Lampenzelle.
  * Bedrock kennt keine Display-Wesen. Bedrock-Spieler bekommen deshalb je Zelle einen Schein-Block
    (sendBlockChange) mit einem seltenen Notenblock-Zustand. Geyser zeichnet diesen Zustand über
    pfotenhain_moebel.json als eigenen Block mit der Geometrie dieser Zelle (Drehung eingebacken).

Koordinaten: Pixel (16 je Block) ab der unteren Nordwest-Ecke des Ankerblocks. Die Vorderseite zeigt
bei Drehung 0 nach Süden (+z). Drehung d dreht im Uhrzeigersinn (von oben): 0 Süd, 1 West, 2 Nord,
3 Ost, wie ProjektService.drehung im Plugin. Ein Schritt bildet (x, z) auf (16 - z, x) ab.
"""
from __future__ import annotations

import json
import math
import shutil
import zlib
from dataclasses import dataclass, field
from functools import cached_property
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "plugin" / "src" / "main" / "resources"
NS = "pfotenhain"

Color = tuple


# ---- Farben ----------------------------------------------------------------------------------
def c(hexstr: str, a: int = 255) -> Color:
    h = hexstr.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(a: Color, b: Color, t: float) -> Color:
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3)) + (a[3],)


def dunkel(col: Color, t: float = 0.3) -> Color:
    """Dunkler, mit leichtem Stich ins Violette (wirkt lebendiger als reines Schwarz)."""
    return mix(col, (38, 24, 48, 255), t)


def hell(col: Color, t: float = 0.25) -> Color:
    """Heller, mit warmem Stich."""
    return mix(col, (255, 250, 222, 255), t)


def rauschen(seed: str, w: int, h: int | None = None) -> np.ndarray:
    """Gleichmäßiges Rauschen in [0, 1), immer gleich für denselben Namen."""
    rng = np.random.default_rng(zlib.crc32(seed.encode("utf-8")))
    return rng.random((h or w, w))


# ---- Stoffe: Kacheln von 16 (oder 32) Pixeln --------------------------------------------------
@dataclass
class Stoff:
    name: str
    bild: np.ndarray            # Höhe × Breite × 4 (uint8), quadratisch
    leuchtet: bool = False      # glüht im eingeschalteten Zustand (Lampen)
    aus: str | None = None      # Stoff im ausgeschalteten Zustand

    @property
    def T(self) -> int:
        return self.bild.shape[0]

    @cached_property
    def durchsichtig(self) -> bool:
        return bool((self.bild[:, :, 3] < 255).any())


STOFFE: dict[str, Stoff] = {}


def stoff(name: str, leuchtet=False, aus: str | None = None):
    """Dekorator: registriert eine Zeichenfunktion, die ein Bild liefert."""
    def reg(fn):
        bild = np.asarray(fn(), dtype=np.uint8)
        assert bild.shape[0] == bild.shape[1] and bild.shape[0] in (16, 32), name
        STOFFE[name] = Stoff(name, bild, leuchtet, aus)
        return fn
    return reg


def leer(T=16) -> np.ndarray:
    return np.zeros((T, T, 4), dtype=np.uint8)


def palette(werte: np.ndarray, farben: list[Color]) -> np.ndarray:
    """Werte in [0, 1] auf wenige Farbstufen abbilden: so bleibt es Pixel-Art."""
    idx = np.clip((werte * len(farben)).astype(int), 0, len(farben) - 1)
    return np.array(farben, dtype=np.uint8)[idx]


def holz(basis: str, seed: str, maser=3.6, ast=True) -> np.ndarray:
    """Holz mit ruhiger, welliger Maserung längs (waagerecht in der Kachel), wenige Farbstufen."""
    b = c(basis)
    farben = [dunkel(b, 0.30), dunkel(b, 0.13), b, hell(b, 0.11)]
    y, x = np.mgrid[0:16, 0:16].astype(float)
    phase = zlib.crc32(seed.encode()) % 7
    welle = y + 0.75 * np.sin(x * 0.42 + phase) + 0.3 * np.sin(x * 1.25 + 1.3 + phase)
    t = (welle % maser) / maser
    stufe = np.where(t < 0.17, 0, np.where(t < 0.34, 1, np.where(t < 0.84, 2, 3)))
    n = rauschen(seed, 16)
    stufe = np.where(n < 0.05, np.maximum(stufe - 1, 0), np.where(n > 0.95, np.minimum(stufe + 1, 3), stufe))
    img = np.array(farben, dtype=np.uint8)[stufe]
    if ast:  # ein kleiner Ast
        ax, ay = 3 + zlib.crc32((seed + "a").encode()) % 10, 2 + zlib.crc32((seed + "b").encode()) % 11
        for dx, dy, f in ((0, 0, farben[0]), (1, 0, farben[1]), (-1, 0, farben[1])):
            img[(ay + dy) % 16, (ax + dx) % 16] = f
    return img


def gewebe(basis: str, seed: str, staerke=0.10, stufen=3) -> np.ndarray:
    """Weicher Stoff mit feiner Webstruktur."""
    b = c(basis)
    farben = [dunkel(b, 0.14), b, hell(b, 0.14)][:stufen] if stufen == 3 else [dunkel(b, 0.2), dunkel(b, 0.08), b, hell(b, 0.12)]
    y, x = np.mgrid[0:16, 0:16]
    n = rauschen(seed, 16)
    v = 0.5 + staerke * (((x + y) % 2) * 2 - 1) + 0.35 * (n - 0.5)
    return palette(np.clip(v, 0, 0.999), farben)


def flaeche(basis: str, seed: str, streu=0.5) -> np.ndarray:
    """Fast einfarbig mit leichtem Rauschen (Lack, Emaille, Keramik)."""
    b = c(basis)
    farben = [dunkel(b, 0.08), b, hell(b, 0.10)]
    n = rauschen(seed, 16)
    return palette(np.clip(0.5 + streu * (n - 0.5), 0, 0.999), farben)


def metall(basis: str, seed: str) -> np.ndarray:
    """Gebürstetes Metall mit Glanzstreifen."""
    b = c(basis)
    farben = [dunkel(b, 0.3), dunkel(b, 0.12), b, hell(b, 0.25), hell(b, 0.5)]
    y, x = np.mgrid[0:16, 0:16].astype(float)
    n = rauschen(seed, 16)
    glanz = np.exp(-((x - 5.0) ** 2) / 4.0) * 0.45 + np.exp(-((x - 12.0) ** 2) / 1.5) * 0.25
    v = 0.42 + glanz + 0.16 * (n - 0.5) - 0.06 * (y % 4 == 0)
    return palette(np.clip(v, 0, 0.999), farben)


def mit_kante(img: np.ndarray, farbe: Color, breite=1) -> np.ndarray:
    out = img.copy()
    out[:breite, :] = farbe
    out[-breite:, :] = farbe
    out[:, :breite] = farbe
    out[:, -breite:] = farbe
    return out


def male(T: int, fn) -> np.ndarray:
    """Bild Pixel für Pixel: fn(x, y) liefert eine Farbe oder None (durchsichtig)."""
    img = leer(T)
    for yy in range(T):
        for xx in range(T):
            col = fn(xx + 0.5, yy + 0.5)
            if col is not None:
                img[yy, xx] = col
    return img


# Hölzer
@stoff("kirschholz")
def _():
    return holz("#a9563f", "kirsch")


@stoff("kirschholz_hell")
def _():
    return holz("#c4714f", "kirsch_hell", ast=False)


@stoff("kirschholz_dunkel")
def _():
    return holz("#7b3a2c", "kirsch_dunkel", ast=False)


@stoff("fichte")
def _():
    return holz("#76502f", "fichte", maser=2.6)


@stoff("fichte_dunkel")
def _():
    return holz("#553821", "fichte_dunkel", maser=2.6, ast=False)


@stoff("birke")
def _():
    return holz("#e4d2a1", "birke", maser=3.8)


@stoff("eiche")
def _():
    return holz("#a67b48", "eiche")


@stoff("eiche_dunkel")
def _():
    return holz("#7a5532", "eiche_dunkel", ast=False)


@stoff("nussbaum")
def _():
    return holz("#694330", "nussbaum", maser=2.8)


@stoff("arbeitsplatte")
def _():
    # Leimholz: schmale Lamellen in leicht verschiedenen Tönen
    b = c("#c8935a")
    img = holz("#c8935a", "platte", maser=4.0, ast=False)
    for yy in range(0, 16, 4):
        img[yy, :] = dunkel(b, 0.25)
    return img


@stoff("rinde")
def _():
    b = c("#6c4d33")
    farben = [dunkel(b, 0.45), dunkel(b, 0.2), b, hell(b, 0.12)]
    y, x = np.mgrid[0:16, 0:16].astype(float)
    n = rauschen("rinde", 16)
    v = 0.5 + 0.35 * np.sin(x * 1.9 + 3 * n[0][x.astype(int)]) * (n * 0.6 + 0.7) - 0.2 * (n < 0.12)
    return palette(np.clip(v * 0.9 + 0.05, 0, 0.999), farben)


@stoff("jahresringe")
def _():
    holz_c, rinde_c = c("#d9b27c"), c("#6c4d33")
    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        if r > 6.2:
            return rinde_c
        if r > 5.4:
            return dunkel(holz_c, 0.35)
        ring = (r + 0.25 * math.sin(math.atan2(y - 8, x - 8) * 3)) % 1.8
        return dunkel(holz_c, 0.22) if ring < 0.55 else (hell(holz_c, 0.08) if r < 1.2 else holz_c)
    return male(16, f)


# Polster und Stoffe
@stoff("rosa_polster")
def _():
    img = gewebe("#f0a3b9", "rosa", staerke=0.08)
    # kleine Knöpfe (wie bei gesteppten Polstern)
    for x, y in ((3, 3), (11, 3), (7, 11), (15, 11)):
        img[y, x % 16] = dunkel(c("#f0a3b9"), 0.3)
    return img


@stoff("creme")
def _():
    return gewebe("#f3e7cf", "creme", staerke=0.06)


@stoff("weiss_stoff")
def _():
    return gewebe("#faf6ee", "weiss", staerke=0.05)


@stoff("flicken")
def _():
    farben = [c("#f0a3b9"), c("#a9dcc3"), c("#f5d47a"), c("#a8c7ec"), c("#f3e7cf"), c("#e8b48f")]
    img = leer()
    n = rauschen("flicken", 16)
    for by in range(2):
        for bx in range(2):
            f = farben[(bx * 3 + by * 2 + 1) % len(farben)]
            for yy in range(by * 8, by * 8 + 8):
                for xx in range(bx * 8, bx * 8 + 8):
                    img[yy, xx] = dunkel(f, 0.08) if n[yy, xx] < 0.25 else f
    # Nähte als helle Strichel
    for i in range(0, 16, 2):
        img[7, i] = img[i, 7] = c("#fffaf0")
    # kleines Herz im rosa Flicken
    for x, y in ((2, 3), (4, 3), (1, 4), (2, 4), (3, 4), (4, 4), (5, 4), (2, 5), (3, 5), (4, 5), (3, 6)):
        img[y, x] = c("#d9506e")
    return img


@stoff("karo")
def _():
    rot, gruen, creme = c("#b4473b"), c("#2f5b3d"), c("#ead6ae")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            sx, sy = xx % 8 in (2, 3, 4), yy % 8 in (2, 3, 4)
            f = rot
            if sx and sy:
                f = dunkel(gruen, 0.25)
            elif sx or sy:
                f = mix(rot, gruen, 0.55)
            if xx % 8 == 6 or yy % 8 == 6:
                f = mix(f, creme, 0.6)
            if (xx + yy) % 2 == 0:
                f = dunkel(f, 0.06)
            img[yy, xx] = f
    return img


@stoff("streifen_blau")
def _():
    blau, weiss = c("#3a7cbf"), c("#f3f5f7")
    n = rauschen("streifen", 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            f = blau if (xx // 3) % 2 == 0 else weiss
            img[yy, xx] = dunkel(f, 0.07) if n[yy, xx] < 0.2 else f
    return img


@stoff("korb")
def _():
    b = c("#d3a363")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            cx, cy = xx // 4, yy // 4
            if (cx + cy) % 2 == 0:  # waagerechte Halme
                t = (yy % 4) / 3.0
            else:                   # senkrechte Halme
                t = (xx % 4) / 3.0
            f = hell(b, 0.18) if t < 0.34 else (b if t < 0.7 else dunkel(b, 0.28))
            img[yy, xx] = f
    return img


@stoff("korb_dunkel")
def _():
    img = STOFFE["korb"].bild.astype(int)
    return np.clip(img * np.array([0.78, 0.72, 0.68, 1.0]), 0, 255).astype(np.uint8)


@stoff("leder_gruen")
def _():
    """Schreibunterlage: Ziernaht als Rahmen in den ersten 12 × 9 Pixeln der Kachel."""
    b = c("#3e6b4d")
    img = gewebe("#3e6b4d", "leder", staerke=0.03)
    for i in range(1, 11):
        if i % 2 == 1:
            img[1, i] = img[7, i] = hell(b, 0.35)
    for i in range(1, 8):
        if i % 2 == 1:
            img[i, 1] = img[i, 10] = hell(b, 0.35)
    return img


@stoff("messing")
def _():
    return metall("#d4a548", "messing")


@stoff("eisen")
def _():
    return metall("#3c3d46", "eisen")


@stoff("eisen_hell")
def _():
    return metall("#5b5d6a", "eisen_hell")


@stoff("kabel")
def _():
    return flaeche("#2e4a33", "kabel", streu=0.3)


@stoff("seil")
def _():
    b = c("#e2d2ab")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            img[yy, xx] = dunkel(b, 0.25) if (xx + yy) % 4 == 0 else (hell(b, 0.1) if (xx + yy) % 4 == 2 else b)
    return img


# Küche
@stoff("mint_lack")
def _():
    return flaeche("#9cd7c1", "mint")


@stoff("mint_hell")
def _():
    return flaeche("#b4e4d2", "mint_hell")


@stoff("emaille")
def _():
    return flaeche("#f1e7d3", "emaille", streu=0.35)


@stoff("herdplatte")
def _():
    schwarz, ring = c("#2c2b33"), c("#b0392c")
    def f(x, y):
        for cx, cy in ((4.5, 6.5), (11.5, 10.5)):
            r = math.hypot(x - cx, y - cy)
            if 2.0 < r < 3.1:
                return ring if r > 2.5 else dunkel(ring, 0.3)
            if r <= 2.0:
                return mix(schwarz, ring, 0.15)
        return schwarz if (int(x) + int(y)) % 5 else hell(schwarz, 0.08)
    return male(16, f)


@stoff("ofenfenster")
def _():
    return flaeche("#3a3036", "ofenfenster", streu=0.3)


@stoff("keramik_blau")
def _():
    b = c("#4a7bc6")
    img = flaeche("#4a7bc6", "keramik")
    for x, y in ((2, 2), (10, 2), (6, 6), (14, 6), (2, 10), (10, 10), (6, 14), (14, 14)):
        img[y, x] = c("#f4f2ec")
        img[y, (x + 1) % 16] = hell(b, 0.55)
    return img


@stoff("brot")
def _():
    b = c("#c98a3d")
    img = flaeche("#c98a3d", "brot", streu=0.45)
    for yy in range(16):  # Einschnitte schräg
        for xx in range(16):
            if (xx + yy * 2) % 7 == 0:
                img[yy, xx] = c("#efcf8d")
            elif (xx + yy * 2) % 7 == 1:
                img[yy, xx] = dunkel(b, 0.2)
    return img


# Töpfe und Pflanzen
@stoff("terrakotta")
def _():
    img = flaeche("#c4693e", "topf")
    img[3, :] = dunkel(c("#c4693e"), 0.2)
    return img


@stoff("topf_weiss")
def _():
    img = flaeche("#f2eee6", "topf_weiss")
    img[4:6, :] = c("#6d92cf")
    return img


@stoff("erde")
def _():
    return gewebe("#4b3527", "erde", staerke=0.12)


@stoff("blatt")
def _():
    b = c("#3d8e4a")
    farben = [dunkel(b, 0.3), b, hell(b, 0.18)]
    y, x = np.mgrid[0:16, 0:16]
    n = rauschen("blatt", 16)
    v = 0.5 + 0.3 * (n - 0.5) + 0.3 * ((x - y) % 6 == 0) - 0.3 * ((x + y) % 9 == 0)
    return palette(np.clip(v, 0, 0.999), farben)


@stoff("stiel")
def _():
    return flaeche("#4f9a48", "stiel", streu=0.4)


@stoff("kaktus")
def _():
    b = c("#5a9b50")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            f = dunkel(b, 0.2) if xx % 3 == 0 else b
            if (xx % 3 == 1) and (yy % 4 == (xx // 3) % 4):
                f = c("#eef4cf")  # Stacheln
            img[yy, xx] = f
    return img


@stoff("bluete_rosa")
def _():
    return flaeche("#f7b4c8", "bluete", streu=0.6)


@stoff("bluete_kirsch")
def _():
    # Kirschblüten-Büschel: helle Mitte, rosa Blätter
    img = flaeche("#f5a9c0", "kirschbl", streu=0.5)
    for x, y in ((3, 3), (11, 5), (6, 11), (14, 13), (1, 9)):
        img[y, x] = c("#fff1f5")
    return img


@stoff("tulpe_rot")
def _():
    return flaeche("#e14b4b", "tulpe_rot")


@stoff("tulpe_gelb")
def _():
    return flaeche("#f2c84c", "tulpe_gelb")


@stoff("tulpe_rosa")
def _():
    return flaeche("#f28ab1", "tulpe_rosa")


@stoff("zweig")
def _():
    return flaeche("#5b3b2b", "zweig", streu=0.4)


@stoff("porzellan")
def _():
    return flaeche("#f5f2eb", "porzellan", streu=0.25)


@stoff("porzellan_blau")
def _():
    img = flaeche("#6a8ed0", "porzellan_blau")
    img[::3, ::3] = c("#f5f2eb")
    return img


@stoff("fensterblatt", )
def _():
    """Große Zimmerpflanze als gekreuzte Ebenen (32er Kachel, Zeilen 8–31 = Höhe 24 Pixel)."""
    T = 32
    img = leer(T)
    gruen, dunkel_g, hell_g, stiel_c = c("#3c8c48"), c("#2a6a35"), c("#5aae60"), c("#4f8f44")
    # Stiele vom Topf (unten, Mitte x=8) zu den Blättern
    blaetter = [(3.5, 10.0, 4.2, -0.5), (12.5, 8.5, 4.0, 0.5), (8.0, 14.0, 4.6, 0.0), (4.5, 20.5, 3.4, -0.6),
                (12.0, 19.0, 3.6, 0.6)]
    def stiel(x0, y0, x1, y1):
        for i in range(30):
            t = i / 29
            xx, yy = int(x0 + (x1 - x0) * t), int(y0 + (y1 - y0) * t)
            if 0 <= xx < 16 and 8 <= yy < 32:
                img[yy, xx] = stiel_c
    for bx, by, r, neig in blaetter:
        stiel(8, 31, bx, by + r * 0.4)
    for bx, by, r, neig in blaetter:
        for yy in range(8, 32):
            for xx in range(16):
                dx, dy = xx + 0.5 - bx, yy + 0.5 - by
                rr = (dx / r) ** 2 + (dy / (r * 0.8)) ** 2
                if rr > 1:
                    continue
                # Schlitze und Löcher (Fensterblatt!)
                winkel = math.atan2(dy, dx + 1e-6)
                if rr > 0.45 and abs(math.sin(winkel * 3 + neig)) < 0.22:
                    continue
                if 0.25 < rr < 0.4 and abs(math.sin(winkel * 2 + neig + 1)) < 0.25:
                    continue
                f = gruen
                if abs(dx * 0.3 - dy * neig * 0.3) < 0.45 and rr < 0.8:
                    f = hell_g  # Mittelrippe
                elif rr > 0.75:
                    f = dunkel_g
                img[yy, xx] = f
    img[:, 16:32] = img[:, 0:16][:, ::-1]  # Rückseite: gespiegelt (gleiches Pixel von beiden Seiten)
    return img


@stoff("ranken")
def _():
    """Herabhängende Ranken der Blumenampel (Ebene, durchsichtig)."""
    img = leer()
    gruen, hell_g = c("#3f8f4a"), c("#62b466")
    for strang, (x0, laenge) in enumerate(((2, 14), (6, 10), (9, 15), (13, 12))):
        for yy in range(0, laenge):
            xx = int(x0 + 0.8 * math.sin(yy * 0.6 + strang))
            img[yy, xx % 16] = gruen
            if yy % 3 == 1:
                img[yy, (xx + 1) % 16] = hell_g
                img[yy, (xx - 1) % 16] = hell_g
    return img


# Teppiche
@stoff("flickenteppich")
def _():
    """Flickenteppich 30 × 30 Pixel (32er Kachel): 5 × 5 Flicken mit Nähten und kleinen Mustern."""
    T = 32
    img = leer(T)
    img[:, :] = c("#b9786a")  # ungenutzter Rest: deckend
    farben = [c("#f0a3b9"), c("#a9dcc3"), c("#f5d47a"), c("#a8c7ec"), c("#f3e7cf"), c("#e9b38c"),
              c("#c9b3e8"), c("#f7c59f")]
    n = rauschen("flickenteppich", T)
    for by in range(5):
        for bx in range(5):
            f = farben[(bx * 7 + by * 3 + bx * by) % len(farben)]
            muster = (bx + by * 2) % 4
            for yy in range(by * 6, by * 6 + 6):
                for xx in range(bx * 6, bx * 6 + 6):
                    lx, ly = xx - bx * 6, yy - by * 6
                    g = f
                    if muster == 1 and (lx + ly) % 3 == 0:
                        g = dunkel(f, 0.15)
                    elif muster == 2 and lx in (2, 3) and ly in (2, 3):
                        g = c("#fffaf0")
                    elif muster == 3 and ly % 2 == 0:
                        g = hell(f, 0.2)
                    if n[yy, xx] < 0.12:
                        g = dunkel(g, 0.08)
                    img[yy, xx] = g
    for i in range(30):  # Nähte
        for k in range(1, 5):
            if i % 2 == 0:
                img[k * 6, i] = img[i, k * 6] = c("#fffaf0")
    img[0:30, 0] = img[0:30, 29] = img[0, 0:30] = img[29, 0:30] = c("#b9786a")
    return img


@stoff("teppichkante")
def _():
    return gewebe("#b9786a", "teppichkante")


@stoff("fell_orange")
def _():
    b = c("#f09a52")
    farben = [dunkel(b, 0.18), b, hell(b, 0.15), hell(b, 0.35)]
    n = rauschen("fell", 16)
    y, x = np.mgrid[0:16, 0:16]
    v = 0.45 + 0.45 * (n - 0.5) + 0.2 * (((x * 3 + y * 5) % 7) == 0)
    return palette(np.clip(v, 0, 0.999), farben)


@stoff("fell_rosa")
def _():
    b = c("#f3a1a6")
    farben = [dunkel(b, 0.15), b, hell(b, 0.2)]
    n = rauschen("fell_rosa", 16)
    return palette(np.clip(0.5 + 0.5 * (n - 0.5), 0, 0.999), farben)


@stoff("laeufer")
def _():
    """Läufer: Zeilen 0–9 werden benutzt (10 Pixel breit), Muster wiederholt sich alle 16 Pixel."""
    rot, creme, gold = c("#a63a3c"), c("#f1e2c2"), c("#e2b04c")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            f = rot
            if yy in (0, 9):
                f = creme
            elif yy in (1, 8):
                f = dunkel(rot, 0.25)
            else:
                d = abs(xx - 7.5) + abs(yy - 4.5)
                if 2.5 < d < 4.0:
                    f = creme
                elif d <= 1.5:
                    f = gold
                elif (xx in (0, 15)) and yy in (3, 4, 5, 6):
                    f = gold
            if (xx + yy) % 2 == 0 and f == rot:
                f = dunkel(rot, 0.08)
            img[yy, xx] = f
    return img


# Bilder und Uhren
@stoff("landschaft")
def _():
    """Gemälde: Hügel, Sonne und ein einzelner Baum. Nutzt Zeilen 21–31, Spalten 0–27 (28 × 11)."""
    T = 32
    img = leer(T)
    img[:, :] = c("#8b5a33")  # ungenutzter Rest der Kachel: deckend (Rahmenfarbe)
    himmel_o, himmel_u = c("#7fbde8"), c("#cbe7f2")
    sonne, huegel1, huegel2, huegel3 = c("#ffd86b"), c("#8fcf6a"), c("#5fae5a"), c("#3f8a4c")
    stamm, krone, krone_h = c("#6a4a2c"), c("#2f7d43"), c("#4c9f55")
    for yy in range(21, 32):
        for xx in range(28):
            ly = yy - 21
            f = mix(himmel_o, himmel_u, ly / 10)
            if math.hypot(xx - 21.5, ly - 2.8) < 2.1:
                f = sonne
            h1 = 5.5 + 1.6 * math.sin(xx * 0.28 + 0.4)
            h2 = 7.6 + 1.2 * math.sin(xx * 0.4 + 2.0)
            if ly > h1:
                f = huegel1
            if ly > h2:
                f = huegel2
            if ly > 9.5:
                f = huegel3
            img[yy, xx] = f
    # Baum auf dem Hügel
    for ly in range(4, 8):
        img[21 + ly, 7] = stamm
    for xx, ly in ((5, 2), (6, 2), (7, 1), (8, 2), (9, 2), (6, 3), (7, 3), (8, 3), (5, 3), (9, 3), (7, 2), (6, 1),
                   (8, 1), (7, 0)):
        img[21 + ly, xx] = krone if (xx + ly) % 3 else krone_h
    # Vögel
    img[22, 14] = img[22, 16] = img[21, 15] = c("#4a4a58")
    return img


@stoff("pfotenabdruck")
def _():
    papier, pfote = c("#f6eedb"), c("#ee8a3c")
    def f(x, y):
        if ((x - 8) / 3.2) ** 2 + ((y - 10) / 2.6) ** 2 <= 1:
            return pfote
        for tx, ty in ((4.6, 6.6), (6.7, 4.6), (9.3, 4.6), (11.4, 6.6)):
            if math.hypot(x - tx, y - ty) <= 1.35:
                return pfote
        return papier if (int(x) * 3 + int(y)) % 11 else dunkel(papier, 0.06)
    return male(16, f)


@stoff("ziffernblatt")
def _():
    blatt, strich = c("#f6efdc"), c("#3a3440")
    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        if r > 5.8:
            return c("#c99f52")
        winkel = math.degrees(math.atan2(y - 8, x - 8)) % 30
        if r > 4.2 and (winkel < 6 or winkel > 24):
            return strich
        return blatt
    return male(16, f)


@stoff("ziffernblatt_klein")
def _():
    blatt, strich = c("#f6efdc"), c("#3a3440")
    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        if r > 3.9:
            return c("#c99f52")
        if r > 2.6 and (abs(x - 8) < 0.6 or abs(y - 8) < 0.6):
            return strich
        return blatt
    return male(16, f)


@stoff("bilderrahmen")
def _():
    return holz("#8b5a33", "rahmen", maser=2.0, ast=False)


@stoff("gold")
def _():
    return metall("#e0b54f", "gold")


@stoff("rot_weiss")
def _():
    return flaeche("#d8453b", "ring_rot", streu=0.35)


@stoff("weiss")
def _():
    return flaeche("#f4f3ef", "ring_weiss", streu=0.25)


# Bücher
for _name, _farbe in (("buch_rot", "#b5463c"), ("buch_gruen", "#3f6d4c"), ("buch_blau", "#3f5fa2"),
                      ("buch_gelb", "#d8a640"), ("buch_lila", "#7b4b8d"), ("buch_braun", "#7a5236")):
    def _buch(farbe=_farbe):
        b = c(farbe)
        img = flaeche(farbe, farbe, streu=0.3)
        img[9, :] = img[14, :] = dunkel(b, 0.35)
        img[11:13, :] = c("#e8c76a")
        return img
    stoff(_name)(_buch)


@stoff("papier")
def _():
    b = c("#f3e9cf")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            img[yy, xx] = dunkel(b, 0.12) if yy % 2 == 0 else b
    return img


@stoff("globus")
def _():
    meer, land1, land2 = c("#3f7fc4"), c("#6db46a"), c("#d9c27b")
    n = rauschen("globus", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        v = (math.sin(x * 0.9) + math.sin(y * 0.8 + 1.5) + math.sin((x + y) * 0.5)) / 3 + 0.3 * (n[yi, xi] - 0.5)
        if v > 0.32:
            return land2 if v > 0.55 else land1
        return meer if (xi + yi) % 4 else hell(meer, 0.1)
    return male(16, f)


# Lampen und Feuer (mit Aus-Zustand)
@stoff("feuer_an", leuchtet=True, aus="feuer_aus")
def _():
    """Feuer im Ofenfenster: Zeilen 7–12, um Spalte 8."""
    russ, gelb, orange, rot = c("#3a2a2a"), c("#ffe27a"), c("#ff9a36"), c("#e2552a")
    def f(x, y):
        h = 12.6 - y + 1.0 * math.sin(x * 1.6) + 0.6 * math.cos(x * 2.9)
        if h > 4.3:
            return russ
        if h > 3.0:
            return rot
        if h > 1.6:
            return orange
        return gelb
    return male(16, f)


@stoff("feuer_aus")
def _():
    russ, glut = c("#3a3232"), c("#7a3a2a")
    n = rauschen("asche", 16)
    def f(x, y):
        if y > 11 and n[int(y), int(x)] < 0.25:
            return glut
        return russ if n[int(y), int(x)] > 0.3 else c("#4a4242")
    return male(16, f)


@stoff("laternenglas_an", leuchtet=True, aus="laternenglas_aus")
def _():
    glas, kern, kerze = c("#ffc966"), c("#fff3b8"), c("#f3ead6")
    def f(x, y):
        if 7 <= x < 9 and y >= 13:
            return kerze
        if math.hypot(x - 8, (y - 11) * 0.8) < 1.6:
            return kern
        return glas if (int(x) + int(y)) % 5 else hell(glas, 0.2)
    return male(16, f)


@stoff("laternenglas_aus")
def _():
    glas, kerze = c("#8e927c"), c("#f3ead6")
    def f(x, y):
        if 7 <= x < 9 and y >= 13:
            return kerze
        return glas if (int(x) + int(y)) % 5 else hell(glas, 0.2)
    return male(16, f)


@stoff("muschel_an", leuchtet=True, aus="muschel_aus")
def _():
    b = c("#ffd0a8")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            img[yy, xx] = c("#fff3e2") if xx % 3 == 0 else (b if xx % 3 == 1 else mix(b, c("#f29a7a"), 0.45))
    return img


@stoff("muschel_aus")
def _():
    b = c("#e6a885")
    img = leer()
    for yy in range(16):
        for xx in range(16):
            img[yy, xx] = hell(b, 0.2) if xx % 3 == 0 else (b if xx % 3 == 1 else dunkel(b, 0.2))
    return img


@stoff("sand")
def _():
    return gewebe("#e8d6a8", "sand", staerke=0.08)


@stoff("schirm_an", leuchtet=True, aus="schirm_aus")
def _():
    return gewebe("#ffe6a0", "schirm_an", staerke=0.05)


@stoff("schirm_aus")
def _():
    return gewebe("#e2cfa0", "schirm_aus", staerke=0.06)


@stoff("birne_an", leuchtet=True, aus="birne_aus")
def _():
    return flaeche("#fff6c6", "birne_an", streu=0.2)


@stoff("birne_aus")
def _():
    return flaeche("#d8d7cf", "birne_aus", streu=0.2)


@stoff("emaille_gruen")
def _():
    img = flaeche("#3f8b5d", "emaille_gruen", streu=0.3)
    img[0, :] = c("#f2ead2")  # weißer Rand
    return img


for _name, _farbe in (("lichter_rot", "#ff6b6b"), ("lichter_gelb", "#ffd56a"), ("lichter_gruen", "#76e08f"),
                      ("lichter_blau", "#6fb6ff")):
    stoff(_name, leuchtet=True, aus=_name + "_aus")(lambda farbe=_farbe: flaeche(farbe, farbe, streu=0.2))
    stoff(_name + "_aus")(lambda farbe=_farbe: flaeche(
        "#%02x%02x%02x" % mix(c(farbe), c("#7a7a80"), 0.6)[:3], farbe + "aus", streu=0.2))


# Glas: fast ganz durchsichtig, nur Glanzlichter (keine Halbtransparenz, damit es überall gleich aussieht)
@stoff("glas")
def _():
    img = leer()
    kante, glanz = c("#cdeee0"), c("#ffffff")
    for i in range(16):
        img[0, i] = img[15, i] = img[i, 0] = img[i, 15] = kante
    for i in range(3, 9):
        img[i, i - 1] = glanz
    for i in range(5, 8):
        img[i + 2, i - 1] = glanz
    return img


@stoff("glaskante")
def _():
    return flaeche("#cfeee2", "glaskante", streu=0.3)


# Schiffchen
@stoff("schiffsholz")
def _():
    return holz("#8a5a33", "schiff", maser=2.0, ast=False)


@stoff("segel")
def _():
    return flaeche("#f5f1e6", "segel", streu=0.2)


@stoff("korken")
def _():
    return gewebe("#c79c5b", "korken", staerke=0.12)


# Imkerei: bemalte Bienenkästen, Zinkdach, Waben und winzige Bienen
@stoff("beute_blau")
def _():
    return holz("#86b4c9", "beute_blau", maser=4.2, ast=False)


@stoff("beute_gelb")
def _():
    return holz("#e6bd58", "beute_gelb", maser=4.2, ast=False)


@stoff("beute_weiss")
def _():
    return holz("#efe6d0", "beute_weiss", maser=4.0, ast=False)


@stoff("zinkblech")
def _():
    img = metall("#a9b2b6", "zink")
    img[:, 7] = dunkel(c("#a9b2b6"), 0.25)   # Falz
    img[:, 15] = dunkel(c("#a9b2b6"), 0.25)
    return img


@stoff("flugloch")
def _():
    return flaeche("#2b2019", "flugloch", streu=0.3)


@stoff("biene_gelb")
def _():
    return flaeche("#f2be2e", "biene_gelb", streu=0.2)


@stoff("biene_schwarz")
def _():
    return flaeche("#2a2220", "biene_schwarz", streu=0.2)


@stoff("fluegel")
def _():
    return flaeche("#e9f3f6", "fluegel", streu=0.2)


@stoff("wasser")
def _():
    blau, hell_, tief = c("#5aa7d6"), c("#bfe6f7"), c("#3f86b8")
    n = rauschen("wasser", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        if (xi + 2 * yi) % 11 == 0 and n[yi, xi] > 0.5:
            return hell_
        return tief if n[yi, xi] < 0.18 else blau
    return male(16, f)


@stoff("kiesel")
def _():
    farben = [c("#9d968a"), c("#b9b2a5"), c("#d3cdbf"), c("#8a8378")]
    n = rauschen("kiesel", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        k = ((xi // 3) * 7 + (yi // 3) * 3 + (yi // 3) % 2) % 4
        return dunkel(farben[k], 0.12) if n[yi, xi] < 0.12 else farben[k]
    return male(16, f)


def _wabe(wand: Color, zellen: list[Color], licht: Color | None) -> np.ndarray:
    """Bienenwaben: Zellen auf einem versetzten Gitter (4 Pixel), kachelbar auf 16 Pixel."""
    mitten = [(4 * i + 2, 4 * j + 2 + 2 * (i % 2)) for i in range(-1, 6) for j in range(-1, 6)]
    def f(x, y):
        d = sorted(((x - mx) ** 2 + (y - my) ** 2, mx, my) for mx, my in mitten)
        if math.sqrt(d[1][0]) - math.sqrt(d[0][0]) < 0.55:
            return wand
        mx, my = d[0][1] % 16, d[0][2] % 16
        col = zellen[(mx * 5 + my * 3 + (mx * my) % 7) % len(zellen)]
        if licht is not None and math.sqrt(d[0][0]) < 0.9:
            return licht
        return col
    return male(16, f)


@stoff("wabe_an", leuchtet=True, aus="wabe_aus")
def _():
    return _wabe(c("#d9973a"), [c("#ffd166"), c("#ffc24a"), c("#ffe08a")], c("#fff3c4"))


@stoff("wabe_aus")
def _():
    return _wabe(c("#9a6e34"), [c("#c99b4a"), c("#b98a3c"), c("#d3ac62")], None)


@stoff("wabe_honig")
def _():
    return _wabe(c("#f0d89a"), [c("#e0a12a"), c("#d48d1c"), c("#f3d27a"), c("#e8a93a")], None)


# Fernweh: Reisekoffer mit Aufklebern, Seekiste, Weltkarte, Kompassteppich und Lampion
def _koffer(basis: str, seed: str, kleber: list[tuple[int, int, list[str], dict[str, str]]]) -> np.ndarray:
    """Leder mit feiner Narbung; Reiseaufkleber liegen fest in der Kachel (planar, also auch an den Seiten)."""
    img = gewebe(basis, seed, staerke=0.05)
    for x0, y0, zeilen_, farben in kleber:
        for dy, zeile in enumerate(zeilen_):
            for dx, ch in enumerate(zeile):
                if ch != ".":
                    img[y0 + dy, x0 + dx] = c(farben[ch])
    return img


@stoff("koffer_braun")
def _():
    # Ein runder Aufkleber mit roter Sonne (Zeilen 12–14 liegen vorn am unteren Koffer)
    return _koffer("#8a5a3a", "koffer_braun", [
        (8, 11, [".www.", "wrrrw", "wrrrw", ".www."], {"w": "#f4ead2", "r": "#d8503a"})])


@stoff("koffer_tuerkis")
def _():
    return _koffer("#3f8a86", "koffer_tuerkis", [
        (3, 7, ["yyyy", "bbbb", "yyyy"], {"y": "#f2cf5a", "b": "#3f5fa2"}),
        (10, 7, ["www", "wgw", "www"], {"w": "#f4ead2", "g": "#4f9a58"})])


@stoff("koffer_rot")
def _():
    return _koffer("#a8443a", "koffer_rot", [
        (6, 3, ["gggg", "gwwg", "gggg"], {"g": "#5aa06a", "w": "#f4ead2"})])


@stoff("riemen")
def _():
    img = flaeche("#4e3324", "riemen", streu=0.25)
    img[:, 0] = img[:, 15] = c("#3a2419")
    return img


@stoff("seekiste")
def _():
    # Bretter in verwaschenem Seeblau, Fugen alle vier Pixel
    b = c("#4f7f8c")
    img = holz("#4f7f8c", "seekiste", maser=4.2, ast=False)
    for yy in range(3, 16, 4):
        img[yy, :] = dunkel(b, 0.32)
    return img


@stoff("weltkarte")
def _():
    """Ausgedachte Welt auf Pergament: Zeilen 20–31, Spalten 0–27 (28 × 12) sind die Karte."""
    T = 32
    img = leer(T)
    papier, rand = c("#efdcae"), c("#8c6a40")
    img[:, :] = papier
    meer, welle = c("#9cc4d8"), c("#cfe5ee")
    land, wald, berg, tinte = c("#e7d39a"), c("#7aa860"), c("#a8805a"), c("#5a4128")
    route, kreuz = c("#c8322a"), c("#c8322a")
    inseln = [(5.5, 6.5, 4.6, 3.6), (14.5, 3.6, 3.4, 2.2), (21.5, 7.2, 4.2, 3.0), (12.5, 9.2, 1.6, 1.2)]
    n = rauschen("weltkarte", T)
    def landform(x, y):
        for cx, cy, rx, ry in inseln:
            wob = 0.18 * math.sin(x * 1.7 + cy) + 0.14 * math.cos(y * 2.3 + cx)
            if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1 + wob:
                return True
        return False
    for ly in range(12):
        for xx in range(28):
            x, y = xx + 0.5, ly + 0.5
            if landform(x, y):
                f = land
                if n[ly, xx] < 0.09 or (n[ly, xx] < 0.2 and (xx + ly) % 3 == 0):
                    f = wald
                elif n[ly, xx] > 0.95:
                    f = berg
            else:
                f = welle if (xx + 3 * ly) % 9 == 0 else meer
                if any(landform(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    f = mix(meer, tinte, 0.22)      # Küstenlinie
            img[20 + ly, xx] = f
    for xx, ly in ((9, 5), (11, 5), (13, 6), (15, 6), (17, 6)):    # gestrichelte Reiseroute
        img[20 + ly, xx] = route
    for dx, dy in ((0, 0), (1, 1), (2, 2), (2, 0), (0, 2)):         # das X
        img[20 + 6 + dy, 19 + dx] = kreuz
    for dx, dy in ((1, 0), (0, 1), (1, 1), (2, 1), (1, 2)):         # kleine Windrose
        img[20 + 8 + dy, 24 + dx] = tinte
    img[20, 0:28] = img[31, 0:28] = rand
    img[20:32, 0] = img[20:32, 27] = rand
    return img


@stoff("kompassteppich")
def _():
    """Runder Teppich mit Windrose: Mitte (16, 16), Norden oben (Zeile klein = Norden in der Welt)."""
    T = 32
    tief, creme, gold, hellblau, rot = c("#34507e"), c("#f1e2c2"), c("#e2b04c"), c("#8fb4dc"), c("#c8463a")
    def f(x, y):
        dx, dy = x - 16, y - 16
        r = math.hypot(dx, dy)
        if r > 13.6:
            return gold if r > 14.6 else creme                      # Ränder
        if 12.2 < r <= 12.9:
            return gold
        a = math.atan2(dy, dx)
        # vier lange Spitzen (N, O, S, W) und vier kurze dazwischen
        for k in range(8):
            w = k * math.pi / 4
            d = (a - w + math.pi) % (2 * math.pi) - math.pi
            laenge = 11.6 if k % 2 == 0 else 7.2
            breite = 2.6 if k % 2 == 0 else 1.9
            if r <= laenge and abs(d) * max(r, 0.8) <= breite * (1 - r / laenge) + 0.35:
                if k % 2 == 1:
                    return hellblau
                if k == 6 and r > 4:                               # Norden (oben) rot
                    return rot
                return creme if d > 0 else gold
        if r < 2.2:
            return gold
        return tief if (int(x) + int(y)) % 2 else dunkel(tief, 0.08)
    return male(T, f)


def _lampion(papier: str, rippe: str, stern: str) -> np.ndarray:
    """Papier mit waagerechten Rippen alle drei Pixel und ein paar aufgemalten Sternen."""
    p, r, st = c(papier), c(rippe), c(stern)
    n = rauschen("lampion" + papier, 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            f = r if yy % 3 == 1 else (hell(p, 0.08) if n[yy, xx] > 0.85 else p)
            img[yy, xx] = f
    for xx, yy in ((3, 3), (10, 6), (6, 9), (13, 12), (1, 14)):
        img[yy, xx] = st
    return img


@stoff("lampion_an", leuchtet=True, aus="lampion_aus")
def _():
    return _lampion("#ffb45a", "#e07a3a", "#fff0b8")


@stoff("lampion_aus")
def _():
    return _lampion("#d89a5a", "#a8603a", "#e8cf9a")


@stoff("quaste")
def _():
    img = flaeche("#c8463a", "quaste", streu=0.3)
    img[::3, :] = c("#e2b04c")
    return img


@stoff("linse")
def _():
    blau, glanz = c("#5a8fc0"), c("#e8f4ff")
    def f(x, y):
        if (int(x) + int(y)) % 7 == 0:
            return glanz
        return blau
    return male(16, f)


# ---- Modelle: Quader in Pixeln -----------------------------------------------------------------
# Wolkeninsel (nur als Dank von Greta)
@stoff("bambus")
def _():
    """Bambusrohr, senkrecht: Knoten alle acht Pixel, feine Längsrillen."""
    b = c("#cdbf5e")
    n = rauschen("bambus", 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            if yy % 8 == 0:
                f = dunkel(b, 0.32)
            elif yy % 8 == 1:
                f = hell(b, 0.22)
            elif xx % 4 == 0:
                f = dunkel(b, 0.12)
            else:
                f = hell(b, 0.08) if n[yy, xx] > 0.8 else b
            img[yy, xx] = f
    return img


@stoff("palmholz")
def _():
    """Palmstamm mit Ringen."""
    b = c("#9a7650")
    n = rauschen("palmholz", 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            t = (yy + (1 if xx % 8 < 4 else 0)) % 4
            f = dunkel(b, 0.25) if t == 0 else (hell(b, 0.14) if t == 1 else b)
            img[yy, xx] = dunkel(f, 0.1) if n[yy, xx] > 0.9 else f
    return img


@stoff("streifen_tuerkis")
def _():
    tuerkis, weiss, koralle = c("#3fbfb5"), c("#f6f2e8"), c("#f08a6c")
    n = rauschen("streifen_tuerkis", 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            s = xx % 8
            f = tuerkis if s < 3 else (koralle if s == 5 else weiss)
            img[yy, xx] = dunkel(f, 0.07) if n[yy, xx] < 0.18 else f
    return img


@stoff("lagune")
def _():
    return gewebe("#46c4bb", "lagune", staerke=0.08)


@stoff("kokos")
def _():
    img = flaeche("#6b4a2e", "kokos", streu=0.6)
    img[::4, ::3] = c("#8a6644")
    return img


def _koralle(basis: str, punkt: str) -> np.ndarray:
    b, pk = c(basis), c(punkt)
    n = rauschen("koralle" + basis, 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            img[yy, xx] = pk if (xx * 3 + yy * 5) % 7 == 0 else (hell(b, 0.15) if n[yy, xx] > 0.7 else b)
    return img


@stoff("koralle_an", leuchtet=True, aus="koralle_aus")
def _():
    return _koralle("#ff8a8a", "#fff0d8")


@stoff("koralle_aus")
def _():
    return _koralle("#c8646c", "#eec4b4")


@stoff("palmwedel")
def _():
    """Wedel der Topfpalme als gekreuzte Ebenen (32er Kachel; Zeile 31 = unten bei y 12, Zeile 12 = oben)."""
    T = 32
    img = leer(T)
    gruen, dunkel_g, hell_g = c("#3f9a4a"), c("#2c7438"), c("#67bf5c")
    kx, ky = 8.0, 20.5                                               # Krone: dort endet der Stamm (y 23)
    for winkel, laenge, haengt in ((-160, 7.5, 0.10), (-125, 6.5, 0.05), (-90, 5.5, 0.0), (-55, 6.5, 0.05),
                                   (-20, 7.5, 0.10), (-178, 6.0, 0.16), (2, 6.0, 0.16)):
        a = math.radians(winkel)
        for i in range(60):
            t = i / 59 * laenge
            x = kx + math.cos(a) * t
            y = ky + math.sin(a) * t + haengt * t * t                # Wedel biegen sich nach unten
            for d in (-1, 0, 1):                                     # Fiederblättchen quer zur Rippe
                if d and (i % 4 > 2 or t < 1.0):
                    continue
                spitze = 1.0 - t / laenge
                xx, yy = int(x + d * 0.9 * (0.6 + spitze)), int(y + abs(d) * 1.1)
                if 0 <= xx < 16 and 12 <= yy < 32:
                    img[yy, xx] = hell_g if d == 0 and t < laenge * 0.7 else (gruen if spitze > 0.3 else dunkel_g)
    img[:, 16:32] = img[:, 0:16][:, ::-1]
    return img


@stoff("wolkenteppich")
def _():
    """Flauschig wie eine Wolke: Weiß mit hellblauen Tälern und ein paar Glanzpunkten."""
    T = 32
    weiss, hellblau, schatten, glanz = c("#f7f9fc"), c("#dce9f7"), c("#c3d6ec"), c("#ffffff")
    def f(x, y):
        v = (math.sin(x * 0.55) + math.sin(y * 0.6 + 1.3) + math.sin((x + y) * 0.35)) / 3
        if (int(x) * 7 + int(y) * 13) % 29 == 0:
            return glanz
        return weiss if v > 0.1 else (hellblau if v > -0.45 else schatten)
    return male(T, f)


@stoff("ballon_streifen")
def _():
    farben = [c("#e0902a"), c("#f6f2e8"), c("#d0503a"), c("#f2c648")]
    img = leer()
    for yy in range(16):
        for xx in range(16):
            f = farben[(xx // 2) % 4]
            img[yy, xx] = dunkel(f, 0.1) if yy % 5 == 4 else f
    return img


# Hobbyzimmer (Momos Möbelecke, seit 1.0)
@stoff("ahorn")
def _():
    return holz("#dcb27c", "ahorn", maser=3.2)


@stoff("ahorn_dunkel")
def _():
    return holz("#a4714a", "ahorn_dunkel", maser=2.6, ast=False)


@stoff("leinwand_kante")
def _():
    return gewebe("#f1ebdc", "leinwand_kante", staerke=0.05)


@stoff("leinwand")
def _():
    """Grundierte Leinwand mit zarter Bleistiftskizze (im Modell sichtbar: Spalten 3–13, Zeilen 1–15)."""
    grund, faden, stift = c("#f7f2e5"), c("#efe8d8"), c("#958e82")
    skizze = ["................",
              "................",
              "................",
              "..........##....",
              ".........#..#...",
              ".....##..#..#...",
              "....#..#..##....",
              "....#..#........",
              ".....##.........",
              "......#.........",
              "......#.........",
              "....#######.....",
              "...#.......###..",
              "................",
              "................",
              "................"]
    n = rauschen("leinwand", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        if skizze[yi][xi] == "#":
            return stift
        return faden if (xi + yi) % 2 == 0 and n[yi, xi] > 0.5 else grund
    return male(16, f)


@stoff("farbpalette")
def _():
    """Holz mit Farbklecksen in lockerem Raster, damit jeder Ausschnitt ein paar zeigt."""
    holzfarbe = c("#dbb68c")
    farben = [c("#e2453c"), c("#f4c542"), c("#3f7fd0"), c("#f7f3ea"), c("#4fae5a"), c("#ef8fb4"),
              c("#f08a3c")]
    kleckse = [(1.5 + sp * 2.7 + (zl % 2) * 1.35, 1.5 + zl * 2.7) for zl in range(6) for sp in range(6)
               if (zl + sp) % 3 != 2]
    def f(x, y):
        for i, (kx, ky) in enumerate(kleckse):
            if math.hypot(x - kx, y - ky) < 0.95:
                return farben[i % len(farben)]
        return holzfarbe if (int(x) + 2 * int(y)) % 9 else dunkel(holzfarbe, 0.1)
    return male(16, f)


def _wolle(basis: str) -> np.ndarray:
    """Wollknäuel: Fäden in zwei Wickelrichtungen, je vier Pixel im Wechsel."""
    b = c(basis)
    stufen = [dunkel(b, 0.25), b, hell(b, 0.2), b]
    def f(x, y):
        xi, yi = int(x), int(y)
        t = (xi + yi) % 4 if (xi // 4 + yi // 4) % 2 == 0 else (xi - yi) % 4
        return stufen[t]
    return male(16, f)


for _name, _farbe in (("wolle_rosa", "#e98aa6"), ("wolle_blau", "#5b8fd6"), ("wolle_gelb", "#f0c64a")):
    stoff(_name)(lambda farbe=_farbe: _wolle(farbe))


@stoff("strickzeug")
def _():
    """Angefangener Schal: Streifen in Mint und Creme, mit Maschen."""
    mint, creme = c("#7fcfb0"), c("#f3ead6")
    def f(x, y):
        xi, yi = int(x), int(y)
        b = mint if (yi // 4) % 2 == 0 else creme
        return dunkel(b, 0.16) if (xi % 2 == 0) == (yi % 2 == 0) else b
    return male(16, f)


@stoff("naehlack")
def _():
    return flaeche("#2a2830", "naehlack", streu=0.25)


@stoff("naehlack_ranke")
def _():
    """Schwarzer Lack mit goldener Ranke um Zeile 8 (am Arm der Nähmaschine)."""
    schwarz, gold = c("#2a2830"), c("#d8b04a")
    def f(x, y):
        xi, yi = int(x), int(y)
        welle = 8 + 1.2 * math.sin(xi * math.pi / 4)
        if abs(yi + 0.5 - welle) < 0.5:
            return gold
        blatt = welle - 1.2 if (xi // 4) % 2 == 0 else welle + 1.2
        if xi % 4 == 2 and abs(yi + 0.5 - blatt) < 0.6:
            return gold
        return schwarz
    return male(16, f)


@stoff("garn_rot")
def _():
    b = c("#d8463e")
    img = leer()
    for yy in range(16):
        img[yy, :] = hell(b, 0.15) if yy % 2 == 0 else dunkel(b, 0.1)
    return img


@stoff("lochwand")
def _():
    b = c("#c8a173")
    img = flaeche("#c8a173", "lochwand", streu=0.35)
    for yy in range(1, 16, 4):
        for xx in range(1, 16, 4):
            img[yy, xx] = dunkel(b, 0.6)
            img[yy + 1, xx] = dunkel(b, 0.25)
    return img


@stoff("lack_rot")
def _():
    return flaeche("#c8372f", "lack_rot", streu=0.3)


@stoff("lack_gelb")
def _():
    return flaeche("#e8b93a", "lack_gelb", streu=0.3)


@stoff("schachbrett")
def _():
    """Acht mal acht Felder zu je zwei Pixeln."""
    hell_, dunkel_ = c("#ecd9b0"), c("#7a4e30")
    n = rauschen("schachbrett", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        b = hell_ if (xi // 2 + yi // 2) % 2 == 0 else dunkel_
        return hell(b, 0.07) if n[yi, xi] > 0.85 else b
    return male(16, f)


@stoff("figur_hell")
def _():
    return flaeche("#f2e8d2", "figur_hell", streu=0.25)


@stoff("figur_dunkel")
def _():
    return flaeche("#3b2d33", "figur_dunkel", streu=0.25)


@stoff("hantel_rosa")
def _():
    return flaeche("#ee8fb0", "hantel_rosa", streu=0.3)


@stoff("hantel_tuerkis")
def _():
    return flaeche("#3fb6ad", "hantel_tuerkis", streu=0.3)


@stoff("silber")
def _():
    return metall("#c7ccd4", "silber")


@stoff("bronze")
def _():
    return metall("#c47f43", "bronze")


@stoff("vitrinenglas")
def _():
    """Glas ohne Kanten, nur zwei schräge Glanzstreifen (die Kanten zeichnen die Rahmen)."""
    img = leer()
    for yy in range(16):
        for xx in range(16):
            if 2 <= yy <= 11 and xx + yy in (11, 12, 15):
                img[yy, xx] = c("#ffffff")
    return img


@stoff("samt_blau")
def _():
    return gewebe("#2c4574", "samt_blau", staerke=0.05)


# Flohmarkt (Momos Möbelecke, seit 1.0)
@stoff("cord_rost")
def _():
    """Cord: Rippen alle vier Pixel."""
    b = c("#b9583a")
    n = rauschen("cord_rost", 16)
    stufen = [dunkel(b, 0.11), b, hell(b, 0.07), b]
    def f(x, y):
        xi, yi = int(x), int(y)
        col = stufen[xi % 4]
        return hell(col, 0.05) if n[yi, xi] > 0.92 else col
    return male(16, f)


@stoff("samt_petrol")
def _():
    return gewebe("#2d7a78", "samt_petrol", staerke=0.05)


@stoff("rosenholz")
def _():
    return holz("#8c4a3a", "rosenholz", maser=3.0)


@stoff("rosenholz_hell")
def _():
    return holz("#b5705a", "rosenholz_hell", ast=False)


@stoff("haekeldecke")
def _():
    """Vier gehäkelte Quadrate mit cremefarbenem Rand."""
    rand = c("#f3ead6")
    ringe = [[c("#e2604a"), c("#f2c14e"), c("#5fae8b")], [c("#6a8fd0"), c("#ef8fae"), c("#f2c14e")],
             [c("#5fae8b"), c("#e2604a"), c("#6a8fd0")], [c("#f2c14e"), c("#6a8fd0"), c("#ef8fae")]]
    def f(x, y):
        xi, yi = int(x), int(y)
        q = xi // 8 + 2 * (yi // 8)
        lx, ly = xi % 8, yi % 8
        d = min(lx, ly, 7 - lx, 7 - ly)
        return rand if d == 0 else ringe[q][d - 1]
    return male(16, f)


@stoff("vinyl")
def _():
    return flaeche("#1f1d24", "vinyl", streu=0.2)


@stoff("schallplatte")
def _():
    """Schallplatte von oben, Mitte bei (8, 8): Rillen, Glanzstreifen, rotes Etikett."""
    schwarz, rille, glanz, etikett = c("#1d1b22"), c("#2f2c36"), c("#5a5663"), c("#d2553e")
    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        if r < 0.75:
            return c("#c9c2b0")
        if r < 2.2:
            return etikett
        if r > 3 and abs((x - 8) - (y - 8)) < 0.7:
            return glanz
        return rille if int(r * 2) % 2 == 0 else schwarz
    return male(16, f)


@stoff("trichter_innen")
def _():
    """Blick in den Trichter: Ringe von hell (Rand bei r 3,75) nach dunkel (Hals), Mitte bei (8, 8)."""
    ringe = [c("#2c2014"), c("#5a3f1e"), c("#8a6428"), c("#b88a36"), c("#e0b54f"), c("#f3d27a")]
    def f(x, y):
        return ringe[min(int(math.hypot(x - 8, y - 8) / 0.7), 5)]
    return male(16, f)


@stoff("spiegel")
def _():
    blau, hell_, glanz = c("#b7d3e4"), c("#d8e9f3"), c("#ffffff")
    def f(x, y):
        d = int(x) + int(y)
        if d in (9, 10, 14):
            return glanz
        return hell_ if int(x) - int(y) > 3 else blau
    return male(16, f)


@stoff("flakon_rosa")
def _():
    img = flaeche("#f0a2c0", "flakon_rosa", streu=0.25)
    img[:, 4] = c("#fbd9e6")
    return img


def _mond(basis: str, krater: str) -> np.ndarray:
    b, k = c(basis), c(krater)
    n = rauschen("mond" + basis, 16)
    def f(x, y):
        for kx, ky, r in ((4.5, 4.5, 2.2), (11.5, 6.5, 1.6), (7.5, 11.5, 2.5), (13, 13, 1.2), (2, 10.5, 1.1)):
            d = math.hypot(x - kx, y - ky)
            if d < r:
                return dunkel(k, 0.12) if d > r - 0.7 else k
        return hell(b, 0.1) if n[int(y), int(x)] > 0.85 else b
    return male(16, f)


@stoff("mond_an", leuchtet=True, aus="mond_aus")
def _():
    return _mond("#fff2c2", "#ead79a")


@stoff("mond_aus")
def _():
    return _mond("#cfc8b6", "#b3ab97")


def _aquarium(wasser: str, tief: str, pflanze: str, kies: str, blase: str) -> np.ndarray:
    """Wasser mit Pflanzen, Kies und Bläschen. Im Modell sichtbar: Zeilen 5–15, unten der Kies."""
    w, t, p, ki, bl = c(wasser), c(tief), c(pflanze), c(kies), c(blase)
    def f(x, y):
        xi, yi = int(x), int(y)
        if yi >= 14:
            return ki if (xi + yi) % 3 else dunkel(ki, 0.2)
        for px, oben in ((2.5, 7), (6, 9), (12.5, 6), (14.5, 10)):
            if yi >= oben and abs(x - (px + 0.8 * math.sin(y * 0.9 + px))) < 0.7:
                return p if yi % 3 else hell(p, 0.15)
        if (xi, yi) in ((9, 6), (10, 8), (9, 10), (10, 11), (4, 5)):
            return bl
        return w if yi < 10 else t
    return male(16, f)


@stoff("aquarium_an", leuchtet=True, aus="aquarium_aus")
def _():
    return _aquarium("#5cc6d6", "#3aa3c0", "#4fbf6a", "#e6d39a", "#eaffff")


@stoff("aquarium_aus")
def _():
    return _aquarium("#3f7f99", "#2f6683", "#3a7d4c", "#a89a73", "#a8c8d0")


@stoff("fisch")
def _():
    img = flaeche("#f28a2e", "fisch", streu=0.3)
    img[:, 6:8] = c("#fff1de")
    return img


@stoff("trommel_kessel")
def _():
    """Roter Glitzerlack."""
    img = flaeche("#c4313e", "trommel_kessel", streu=0.35)
    img[rauschen("funkeln", 16) > 0.93] = c("#ff9aa0")
    return img


@stoff("trommelfell")
def _():
    return flaeche("#f2ead8", "trommelfell", streu=0.2)


@stoff("kaugummi")
def _():
    """Bunte Kaugummikugeln hinter Glas: 3×3 Pixel je Kugel, mit Glanzpunkt und Schatten."""
    farben = [c("#e84a5f"), c("#f6c445"), c("#4a90e2"), c("#5cc98a"), c("#f7f3ea"), c("#f39ac0"),
              c("#f08a3c")]
    spalt = c("#cfe4ec")
    def f(x, y):
        xi, yi = int(x), int(y)
        lx, ly = xi % 4, yi % 4
        if lx == 3 or ly == 3:
            return spalt
        col = farben[(xi // 4 * 3 + yi // 4 * 5 + (xi // 4) * (yi // 4)) % len(farben)]
        if lx == 0 and ly == 0:
            return hell(col, 0.45)
        if lx == 2 and ly == 2:
            return dunkel(col, 0.18)
        return col
    return male(16, f)


# Garten (seit 1.1, aus Junipers Gärtnerei)
@stoff("gartenlack")
def _():
    """Weißer Lack nach ein paar Sommern draußen: hier und da schimmert graues Holz durch."""
    img = flaeche("#eeece4", "gartenlack", streu=0.3)
    img[rauschen("gartenlack_stellen", 16) > 0.94] = c("#b9b2a2")
    return img


@stoff("salbeilack")
def _():
    return flaeche("#8fb08c", "salbeilack", streu=0.35)


@stoff("laerche")
def _():
    return holz("#9a7b5a", "laerche", maser=3.0)


@stoff("steinguss")
def _():
    """Heller Kunststein mit feinen Sprenkeln."""
    b = c("#cfc8b8")
    farben = [dunkel(b, 0.18), dunkel(b, 0.07), b, hell(b, 0.12)]
    return palette(np.clip(0.55 + 0.6 * (rauschen("steinguss", 16) - 0.5), 0, 0.999), farben)


@stoff("mosaik")
def _():
    """Kleine Fliesen in Blau, Weiß und Terrakotta mit hellen Fugen."""
    farben = [c("#3f7cc0"), c("#f4f1e8"), c("#d07a4a"), c("#6fa8dc"), c("#f4f1e8")]
    fuge = c("#d8d2c4")
    def f(x, y):
        xi, yi = int(x), int(y)
        if xi % 4 == 3 or yi % 4 == 3:
            return fuge
        return farben[(xi // 4 * 2 + yi // 4 * 3 + (xi // 4) * (yi // 4)) % len(farben)]
    return male(16, f)


@stoff("buchs")
def _():
    """Dicht geschnittener Buchs: dunkelgrün mit kleinen hellen Blättchen."""
    b = c("#2f6b35")
    farben = [dunkel(b, 0.25), b, hell(b, 0.15), hell(b, 0.32)]
    y, x = np.mgrid[0:16, 0:16]
    v = 0.45 + 0.5 * (rauschen("buchs", 16) - 0.5) + 0.2 * (((x * 3 + y * 5) % 7) == 0)
    return palette(np.clip(v, 0, 0.999), farben)


@stoff("rosenranke")
def _():
    """Blätter der Kletterrose."""
    b = c("#3c7d3f")
    y, x = np.mgrid[0:16, 0:16]
    v = 0.5 + 0.45 * (rauschen("rosenranke", 16) - 0.5) + 0.25 * (((x + 2 * y) % 5) == 0)
    return palette(np.clip(v, 0, 0.999), [dunkel(b, 0.3), b, hell(b, 0.2)])


def _rose(basis: str) -> np.ndarray:
    """Rosenblüte: Blütenblätter in Ringen, die sich um die Mitte winden."""
    b = c(basis)
    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        ring = (r + 1.2 * math.sin(3 * math.atan2(y - 8, x - 8))) % 3.2
        return dunkel(b, 0.3) if ring < 0.7 else hell(b, 0.18) if ring > 2.6 else b
    return male(16, f)


@stoff("rose_rot")
def _():
    return _rose("#d23a4e")


@stoff("rose_rosa")
def _():
    return _rose("#f08cab")


@stoff("geranie")
def _():
    """Geranien: dichte Dolden aus kleinen roten Blüten."""
    b = c("#e0393c")
    n = rauschen("geranie", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        if (xi + 2 * yi) % 5 == 0:
            return hell(b, 0.3)
        return dunkel(b, 0.2) if n[yi, xi] < 0.25 else b
    return male(16, f)


@stoff("salat")
def _():
    """Salatblätter mit hellen Rippen."""
    b = c("#86c25a")
    y, x = np.mgrid[0:16, 0:16]
    v = 0.45 + 0.35 * (rauschen("salat", 16) - 0.5) + 0.35 * ((x + y) % 5 == 0) - 0.2 * ((x - y) % 7 == 0)
    return palette(np.clip(v, 0, 0.999), [dunkel(b, 0.2), b, hell(b, 0.25)])


@stoff("lavendel")
def _():
    b = c("#8d76c8")
    n = rauschen("lavendel", 16)
    def f(x, y):
        xi, yi = int(x), int(y)
        if yi % 2 == 0 and n[yi, xi] > 0.6:
            return hell(b, 0.25)
        return dunkel(b, 0.2) if (xi + yi) % 3 == 0 else b
    return male(16, f)


@stoff("moehre")
def _():
    img = flaeche("#e8792c", "moehre", streu=0.3)
    img[::4, :] = dunkel(c("#e8792c"), 0.15)
    return img


@stoff("moehrenkraut")
def _():
    """Gefiedertes Möhrenkraut (Ebene, durchsichtig): drei Stängel mit kleinen Fiedern."""
    img = leer()
    gruen, hell_g = c("#4f9a3c"), c("#7cc35a")
    for x0, neigung in ((8, 0.0), (5, -0.35), (11, 0.35)):
        for yy in range(3, 16):
            xx = int(round(x0 + neigung * (15 - yy)))
            img[yy, xx % 16] = gruen
            if yy % 2 == 1 and yy < 13:
                img[yy, (xx - 1) % 16] = hell_g
                img[yy, (xx + 1) % 16] = hell_g
    return img


@stoff("meise_blau")
def _():
    return flaeche("#3f7fc6", "meise_blau", streu=0.3)


@stoff("haut")
def _():
    return flaeche("#f1c3a0", "haut", streu=0.2)


SEITEN = ("north", "south", "east", "west", "up", "down")
TYPEN = ("boden", "teppich", "wand", "klein", "decke")


@dataclass
class Quader:
    a: tuple[float, float, float]
    b: tuple[float, float, float]
    stoffe: dict[str, str]                 # Seite → Stoff
    uv: tuple[float, float, float] = (0, 0, 0)  # Ursprung der ebenen Texturabbildung


@dataclass
class Moebel:
    id: str
    typ: str
    quader: list[Quader] = field(default_factory=list)
    sitze: list[tuple[float, float, float]] = field(default_factory=list)  # Sitzfläche (x, y, z) in Pixeln
    ablage: list[tuple[int, int, int]] = field(default_factory=list)     # Zellen mit Ablagefläche oben
    licht: tuple[tuple[int, int, int], int] | None = None                # (Zelle, Stufe 1–15)
    luftig: set[tuple[int, int, int]] = field(default_factory=set)       # Zellen ohne Barriere (boden)

    def q(self, x1, y1, z1, x2, y2, z2, stoff_name, uv=(0, 0, 0), **seiten):
        """Ein Quader. Seiten einzeln überschreiben: up="erde"; None blendet eine Seite aus."""
        assert x1 <= x2 and y1 <= y2 and z1 <= z2, (self.id, x1, y1, z1, x2, y2, z2)
        stoffe = {s: stoff_name for s in SEITEN}
        for k, v in seiten.items():
            assert k in SEITEN, k
            stoffe[k] = v
        for v in stoffe.values():
            assert v is None or v in STOFFE, (self.id, v)
        self.quader.append(Quader((x1, y1, z1), (x2, y2, z2), stoffe, uv))
        return self


MOEBEL: dict[str, Moebel] = {}


def moebel(mid: str, typ: str, sitze=(), ablage=(), licht=None, luftig=()):
    assert typ in TYPEN, typ
    def reg(fn):
        m = Moebel(mid, typ, sitze=list(sitze), ablage=[tuple(a) for a in ablage], licht=licht,
                   luftig={tuple(z) for z in luftig})
        fn(m)
        MOEBEL[mid] = m
        return fn
    return reg


# ---- Formen ----------------------------------------------------------------------------------
def beine(m: Moebel, x1, z1, x2, z2, h, d, stoff_name, y0=0.0):
    """Vier Beine der Dicke d in den Ecken des Rechtecks x1..x2 × z1..z2."""
    for x in (x1, x2 - d):
        for z in (z1, z2 - d):
            m.q(x, y0, z, x + d, h, z + d, stoff_name)


def zeilen(mitte: float, r: float, r2: float | None, schritt=1.0):
    """Zeilen einer Ellipse auf ganze (bzw. halbe) Pixel gerundet: (von, bis, halbe Breite)."""
    r2 = r if r2 is None else r2
    out = []
    t = -r2
    while t < r2 - 1e-6:
        t2 = min(t + schritt, r2)
        mid = (t + t2) / 2
        halb = r * math.sqrt(max(0.0, 1 - (mid / r2) ** 2))
        halb = round(halb * 2) / 2
        if halb > 0:
            if out and out[-1][2] == halb:
                out[-1] = (out[-1][0], mitte + t2, halb)
            else:
                out.append((mitte + t, mitte + t2, halb))
        t = t2
    return out


def kreis(m: Moebel, cx, cz, r, y1, y2, stoff_name, rz=None, uv=(0, 0, 0), **seiten):
    """Liegende Scheibe (Tischplatte, Stamm, Teppich): waagerechte Zeilen entlang z."""
    for z1, z2, halb in zeilen(cz, r, rz):
        m.q(cx - halb, y1, z1, cx + halb, y2, z2, stoff_name, uv=uv, **seiten)


def scheibe(m: Moebel, cx, cy, r, z1, z2, stoff_name, uv=(0, 0, 0), **seiten):
    """Stehende Scheibe in der xy-Ebene (Uhr, Bild): Zeilen entlang y."""
    for y1, y2, halb in zeilen(cy, r, None):
        m.q(cx - halb, y1, z1, cx + halb, y2, z2, stoff_name, uv=uv, **seiten)


def rad(m: Moebel, cy, cz, r, x1, x2, stoff_name, uv=(0, 0, 0), **seiten):
    """Stehende Scheibe in der yz-Ebene (Handrad, Kurbel): Zeilen entlang y."""
    for y1, y2, halb in zeilen(cy, r, None):
        m.q(x1, y1, cz - halb, x2, y2, cz + halb, stoff_name, uv=uv, **seiten)


def ring(m: Moebel, cx, cy, r_aussen, r_innen, z1, z2, farbe, schritt=1.0):
    """Stehender Ring in der xy-Ebene; farbe(x_mitte, y_mitte) wählt den Stoff je Stück."""
    for y1, y2, halb in zeilen(cy, r_aussen, None, schritt):
        mid = (y1 + y2) / 2 - cy
        innen = r_innen * math.sqrt(max(0.0, 1 - (mid / r_innen) ** 2)) if abs(mid) < r_innen else 0.0
        innen = round(innen * 2) / 2
        stuecke = [(cx - halb, cx + halb)] if innen <= 0 else [(cx - halb, cx - innen), (cx + innen, cx + halb)]
        for xa, xb in stuecke:
            # an der senkrechten Achse teilen, damit die Viertel verschiedene Farben haben können
            teile = [(xa, xb)] if not (xa < cx < xb) else [(xa, cx), (cx, xb)]
            for x1, x2 in teile:
                ym = (y1 + y2) / 2
                if y1 < cy < y2:
                    for ya, yb in ((y1, cy), (cy, y2)):
                        m.q(x1, ya, z1, x2, yb, z2, farbe((x1 + x2) / 2, (ya + yb) / 2))
                else:
                    m.q(x1, y1, z1, x2, y2, z2, farbe((x1 + x2) / 2, ym))


def kranz(m: Moebel, cx, cz, r_aussen, r_innen, y1, y2, stoff_name, schritt=1.0, uv=(0, 0, 0)):
    """Liegender Ring (Beckenrand, Topfrand): Zeilen entlang z, in der Mitte frei."""
    reihen: list[tuple[float, float, float, float]] = []
    t = -r_aussen
    while t < r_aussen - 1e-6:
        t2 = min(t + schritt, r_aussen)
        mid = (t + t2) / 2
        halb = round(r_aussen * math.sqrt(max(0.0, 1 - (mid / r_aussen) ** 2)) * 2) / 2
        innen = round(r_innen * math.sqrt(max(0.0, 1 - (mid / r_innen) ** 2)) * 2) / 2 if abs(mid) < r_innen else 0.0
        if halb > 0:
            if reihen and reihen[-1][2:] == (halb, innen) and abs(reihen[-1][1] - (cz + t)) < 1e-6:
                reihen[-1] = (reihen[-1][0], cz + t2, halb, innen)
            else:
                reihen.append((cz + t, cz + t2, halb, innen))
        t = t2
    for z1, z2, halb, innen in reihen:
        if innen <= 0:
            m.q(cx - halb, y1, z1, cx + halb, y2, z2, stoff_name, uv=uv)
        elif innen < halb:
            m.q(cx - halb, y1, z1, cx - innen, y2, z2, stoff_name, uv=uv)
            m.q(cx + innen, y1, z1, cx + halb, y2, z2, stoff_name, uv=uv)


def kugel(m: Moebel, cx, cy, cz, r, stoff_name, schritt=1.0):
    """Kugel aus liegenden Scheiben."""
    y = -r
    while y < r - 1e-6:
        y2 = min(y + schritt, r)
        mid = (y + y2) / 2
        rr = r * math.sqrt(max(0.0, 1 - (mid / r) ** 2))
        if rr >= 0.75:
            kreis(m, cx, cz, rr, cy + y, cy + y2, stoff_name)
        y = y2


def rahmen(m: Moebel, x1, y1, x2, y2, z1, z2, breite, stoff_name):
    """Bilderrahmen in der xy-Ebene."""
    m.q(x1, y1, z1, x2, y1 + breite, z2, stoff_name)
    m.q(x1, y2 - breite, z1, x2, y2, z2, stoff_name)
    m.q(x1, y1 + breite, z1, x1 + breite, y2 - breite, z2, stoff_name)
    m.q(x2 - breite, y1 + breite, z1, x2, y2 - breite, z2, stoff_name)


TEPPICH_RAND = dict(north="teppichkante", south="teppichkante", east="teppichkante", west="teppichkante",
                    down="teppichkante")


# ---- Kirschgarten ------------------------------------------------------------------------------
K, KH, KD, P = "kirschholz", "kirschholz_hell", "kirschholz_dunkel", "rosa_polster"


@moebel("kirsch_stuhl", "boden", sitze=[(8, 10, 9)])
def _(m):
    m.q(3, 0, 3, 5, 16, 5, K).q(11, 0, 3, 13, 16, 5, K)              # Hinterbeine bis zur Lehne
    m.q(3, 0, 11, 5, 7, 13, K).q(11, 0, 11, 13, 7, 13, K)            # Vorderbeine
    m.q(5, 3, 3.5, 11, 4, 4.5, KD).q(5, 3, 11.5, 11, 4, 12.5, KD)    # Streben
    m.q(2.5, 7, 3, 13.5, 8.5, 13.5, K)                               # Sitzbrett
    m.q(3.5, 8.5, 5, 12.5, 10, 13, P)                                # Sitzkissen
    m.q(5, 9, 3.5, 11, 10, 4.5, KH)                                  # untere Sprosse
    m.q(4.5, 14, 2.75, 11.5, 15.5, 5.25, KH)                         # Bogen oben, Pfosten ragen darüber
    m.q(5.5, 10.5, 4.5, 10.5, 13.5, 5.5, P)                          # Lehnenkissen


@moebel("kirsch_tisch", "boden", ablage=[(0, 0, 0)])
def _(m):
    m.q(0.5, 14, 0.5, 15.5, 16, 15.5, K)                             # Platte
    m.q(1.5, 12, 1.5, 14.5, 14, 14.5, KD)                            # Zarge
    beine(m, 2, 2, 14, 14, 12, 2, K)
    m.q(6.5, 12.5, 14.5, 9.5, 13.5, 15, "messing")                   # Schubladenknauf


@moebel("kirsch_sofa", "boden", sitze=[(9.5, 9, 10), (22.5, 9, 10)])
def _(m):
    for x in (1.5, 28.5):
        for z in (2.5, 11.5):
            m.q(x, 0, z, x + 2, 2, z + 2, KD)                        # Füße
    m.q(0.5, 2, 2, 31.5, 6, 14.5, K)                                 # Sockel
    m.q(3, 6, 5, 15.75, 9, 14.5, P).q(16.25, 6, 5, 29, 9, 14.5, P)   # Sitzkissen
    m.q(2.5, 6, 2.5, 29.5, 15, 5, P)                                 # Rückenpolster
    m.q(0.5, 15, 1.5, 31.5, 16, 5.5, KH)                             # Rückenleiste
    m.q(0.5, 6, 2, 3, 11, 14.5, K).q(29, 6, 2, 31.5, 11, 14.5, K)    # Armlehnen
    m.q(0.25, 11, 1.75, 3.25, 12, 14.75, P).q(28.75, 11, 1.75, 31.75, 12, 14.75, P)
    m.q(4, 9, 5.5, 8, 13, 7, "flicken").q(24, 9, 5.5, 28, 13, 7, "creme")  # Zierkissen


@moebel("kirsch_bett", "boden", sitze=[(8, 9, 6)])
def _(m):
    m.q(0.5, 2, -15, 15.5, 6, 15.5, K)                               # Rahmen
    m.q(2, 2, -16, 14, 14, -14, K)                                   # Kopfteil
    m.q(0, 0, -16, 2, 16, -14, KD).q(14, 0, -16, 16, 16, -14, KD)    # Pfosten, zugleich Beine
    m.q(2, 14, -15.75, 14, 15, -14.25, KH)                           # Leiste oben
    for x, y in ((6, 9), (7, 9), (9, 9), (10, 9), (6, 10), (7, 10), (8, 10), (9, 10), (10, 10),
                 (7, 11), (8, 11), (9, 11), (8, 12)):                # Herz im Kopfteil
        m.q(x, 22 - y, -14, x + 1, 23 - y, -13.5, P)
    m.q(2, 2, 14, 14, 9, 16, K)                                      # Fußteil
    m.q(0, 0, 14, 2, 10, 16, KD).q(14, 0, 14, 16, 10, 16, KD)
    m.q(1, 6, -14, 15, 8.5, 14, "weiss_stoff")                       # Matratze
    m.q(0.75, 5, -5, 15.25, 9, 13.75, "flicken")                     # Decke
    m.q(3, 8.5, -13.5, 13, 11, -8.5, "weiss_stoff")                  # Kopfkissen


@moebel("kirsch_kommode", "boden", ablage=[(0, 0, 0)])
def _(m):
    for x in (1.5, 12.5):
        for z in (3, 11.5):
            m.q(x, 0, z, x + 2, 2, z + 1.5, KD)
    m.q(1, 2, 2.5, 15, 15, 14, K)                                    # Korpus
    m.q(0.5, 15, 2, 15.5, 16, 14.75, KH)                             # Deckplatte
    for y1, y2 in ((3, 6.5), (7, 10.5), (11, 14.5)):
        m.q(2, y1, 14, 14, y2, 14.75, KH)                            # Schubladen
        ym = (y1 + y2) / 2
        m.q(7, ym - 0.5, 14.75, 9, ym + 0.5, 15.5, "messing")


@moebel("bluetenvase", "klein")
def _(m):
    m.q(6, 0, 6, 10, 6, 10, "porzellan")
    m.q(5.5, 1, 6.5, 10.5, 5, 9.5, "porzellan").q(6.5, 1, 5.5, 9.5, 5, 10.5, "porzellan")
    m.q(5.4, 2.5, 6.4, 10.6, 3.5, 9.6, "porzellan_blau").q(6.4, 2.5, 5.4, 9.6, 3.5, 10.6, "porzellan_blau")
    m.q(7, 6, 7, 9, 8, 9, "porzellan").q(6.5, 8, 6.5, 9.5, 8.75, 9.5, "porzellan")
    Z = "zweig"
    m.q(7.5, 8, 7.5, 8.5, 13, 8.5, Z).q(8.5, 10.5, 7.5, 10.5, 11.5, 8.5, Z).q(10.5, 11.5, 7.5, 11.5, 12.5, 8.5, Z)
    m.q(5.5, 11.5, 7.5, 7.5, 12.5, 8.5, Z).q(4.5, 12.5, 7.5, 5.5, 13.5, 8.5, Z).q(8, 12, 8.5, 9, 13, 10.5, Z)
    for x, y, z, s in ((10.25, 12.25, 7.1, 2), (3.75, 13.25, 7.1, 2), (7, 12.75, 7, 2.25), (7.9, 12.5, 9.9, 1.75),
                       (9.75, 9.75, 7.4, 1.5), (6, 10.25, 8, 1.5), (5.25, 14.75, 7.5, 1.25)):
        m.q(x, y, z, x + s, y + s, z + s, "bluete_kirsch")


# ---- Waldhütte ---------------------------------------------------------------------------------
F, FD = "fichte", "fichte_dunkel"


@moebel("ohrensessel", "boden", sitze=[(8, 9, 9.5)])
def _(m):
    KA = "karo"
    beine(m, 2, 2, 14, 14, 2.5, 2, FD)
    m.q(1, 2.5, 2, 15, 7, 15, KA)                                    # Sitzkasten
    m.q(3, 7, 4.5, 13, 9, 14.5, KA)                                  # Sitzkissen
    m.q(1, 7, 1, 15, 16, 4.5, KA)                                    # Rückenlehne
    m.q(1, 9.5, 4.5, 3.5, 16, 7.5, KA).q(12.5, 9.5, 4.5, 15, 16, 7.5, KA)  # Ohren
    m.q(0.5, 2.5, 4.5, 3, 11, 15, KA).q(13, 2.5, 4.5, 15.5, 11, 15, KA)    # Armlehnen
    m.q(0.25, 10, 13.5, 3.25, 11.5, 15.25, KA).q(12.75, 10, 13.5, 15.75, 11.5, 15.25, KA)


@moebel("stammhocker", "boden", sitze=[(8, 9, 8)])
def _(m):
    kreis(m, 8, 8, 5.5, 0, 9, "rinde", up="jahresringe", down="jahresringe")


@moebel("huettentisch", "boden", ablage=[(0, 0, 0), (1, 0, 0)])
def _(m):
    m.q(0, 14, 0.5, 32, 16, 15.5, F)                                 # Platte
    m.q(1, 12.5, 1.5, 31, 14, 14.5, FD)                              # Zarge
    for x in (1.5, 27.5):
        for z in (2, 11):
            m.q(x, 0, z, x + 3, 12.5, z + 3, F)                      # Beine
        m.q(x + 0.5, 3, 5, x + 2.5, 5, 11, FD)                       # Querstrebe
    m.q(4.5, 3, 7, 27.5, 5, 9, FD)                                   # Längsstrebe


@moebel("buecherregal", "boden", ablage=[(0, 1, 0)])
def _(m):
    m.q(0, 0, 2, 2, 30, 16, F).q(14, 0, 2, 16, 30, 16, F)            # Seiten
    m.q(2, 0, 2, 14, 30, 3, FD)                                      # Rückwand
    m.q(2, 0, 3, 14, 2, 16, F)                                       # Boden
    for y in (10, 20):
        m.q(2, y, 3, 14, y + 1, 16, F)                               # Fachböden
    m.q(0, 30, 1.5, 16, 32, 16, F)                                   # Deckel
    farben = ["buch_rot", "buch_gruen", "buch_blau", "buch_gelb", "buch_lila", "buch_braun"]
    k = 0
    for fach, y0 in enumerate((2, 11, 21)):
        x = 2.5
        breiten = [1.5, 1, 2, 1.5, 1, 1.5, 2, 1, 1.5]
        hoehen = [7, 6, 7.5, 6.5, 7, 5.5, 7.5, 6, 6.5]
        i = 0
        while True:
            w = breiten[(i + fach * 3) % len(breiten)]
            if fach == 1 and x >= 9:     # im mittleren Fach steht ein Kaktus
                break
            if x + w > 13.5:
                break
            h = hoehen[(i * 2 + fach) % len(hoehen)]
            buch = farben[k % len(farben)]
            m.q(x, y0, 4, x + w, y0 + h, 15, buch, uv=(x, y0, 4), up="papier", north="papier")
            x += w
            i += 1
            k += 1
    m.q(10, 11, 8, 13, 13.5, 11, "terrakotta", up="erde")           # Kaktus im Fach
    m.q(11, 13.5, 9, 12, 17, 10, "kaktus").q(12, 14.5, 9, 12.75, 16, 10, "kaktus")


@moebel("kaminofen", "boden", licht=((0, 1, 0), 13))
def _(m):
    E, EH = "eisen", "eisen_hell"
    m.q(1, 0, 1, 15, 1, 15, EH)                                      # Bodenplatte
    m.q(2.5, 1, 3, 13.5, 2, 13.5, E)                                 # Fuß
    m.q(2, 2, 2.5, 14, 13, 13.5, E)                                  # Korpus
    m.q(1.5, 13, 2, 14.5, 14.5, 14, EH)                              # Deckplatte
    m.q(4, 3.5, 13.5, 12, 4.5, 14.25, EH).q(4, 9.5, 13.5, 12, 10.5, 14.25, EH)
    m.q(4, 4.5, 13.5, 5, 9.5, 14.25, EH).q(11, 4.5, 13.5, 12, 9.5, 14.25, EH)
    m.q(5, 4.5, 13.5, 11, 9.5, 13.75, "feuer_an")                    # Feuer im Fenster
    m.q(12.5, 6, 13.5, 13.25, 8, 14.75, "messing")                   # Griff
    m.q(6, 14.5, 6, 10, 27, 10, E)                                   # Ofenrohr
    m.q(6, 23, 0.75, 10, 27, 6, E)                                   # Knie zur Wand
    m.q(5, 22, 0, 11, 28, 0.75, EH)                                  # Wandrosette
    for x in (4, 7.5):                                               # Holzscheite davor? nein: Zierleiste
        m.q(x, 11, 13.5, x + 4.5, 12, 14, EH)


@moebel("sturmlaterne", "klein", licht=((0, 0, 0), 12))
def _(m):
    M = "eisen"
    m.q(5, 0, 5, 11, 1, 11, M)
    m.q(5.5, 1, 5.5, 10.5, 7, 10.5, "laternenglas_an")
    for x, z in ((5, 5), (10, 5), (5, 10), (10, 10)):
        m.q(x, 1, z, x + 1, 7, z + 1, M)
    m.q(5, 7, 5, 11, 8, 11, M).q(6, 8, 6, 10, 9, 10, M).q(7, 9, 7, 9, 9.5, 9, M)
    m.q(6, 9.5, 7.5, 6.75, 11.5, 8.5, M).q(9.25, 9.5, 7.5, 10, 11.5, 8.5, M).q(6, 11.5, 7.5, 10, 12.25, 8.5, M)


# ---- Strandhaus --------------------------------------------------------------------------------
B, S = "birke", "streifen_blau"


@moebel("liegestuhl", "boden", sitze=[(8, 4, 2)])
def _(m):
    # Sitzfläche und Fußteil
    m.q(2.5, 3, -3, 13.5, 4, 9, S)
    m.q(2.5, 2.5, 9, 13.5, 3.5, 14, S)
    # schräge Lehne in Stufen
    for i in range(7):
        z2 = -3 - i * 1.75
        y1 = 4 + i * 1.6
        m.q(2.5, y1, z2 - 1.75, 13.5, y1 + 1, z2, S)
        m.q(1.25, y1 - 0.5, z2 - 1.75, 2.5, y1 + 1, z2, B).q(13.5, y1 - 0.5, z2 - 1.75, 14.75, y1 + 1, z2, B)
    m.q(1.25, 2.5, -3, 2.5, 4, 14.5, B).q(13.5, 2.5, -3, 14.75, 4, 14.5, B)  # Seitenholme
    m.q(1.25, 0, 12.5, 2.5, 2.5, 14, B).q(13.5, 0, 12.5, 14.75, 2.5, 14, B)  # Vorderbeine
    m.q(1.25, 0, -15.5, 2.5, 13.5, -14, B).q(13.5, 0, -15.5, 14.75, 13.5, -14, B)  # Hinterbeine
    m.q(2.5, 1, -15.25, 13.5, 2, -14.25, B)                          # Querholz hinten
    m.q(5, 14.5, -15.5, 11, 16, -13, "weiss_stoff")                  # Nackenkissen


@moebel("korbsessel", "boden", sitze=[(8, 9, 9)])
def _(m):
    KO = "korb"
    m.q(3, 0, 3, 13, 2, 13, "korb_dunkel")
    m.q(2, 2, 2, 14, 7, 14, KO)                                      # Sitzkorb
    m.q(1, 7, 1, 15, 14, 4, KO)                                      # Rücken
    m.q(2.5, 14, 1, 13.5, 15.5, 4, KO).q(4.5, 15.5, 1, 11.5, 16, 4, KO)
    m.q(1, 7, 4, 3, 11, 14, KO).q(13, 7, 4, 15, 11, 14, KO)          # Armlehnen
    m.q(3, 7, 4, 13, 9, 13.5, S)                                     # Sitzkissen
    m.q(4, 9, 4, 12, 13.5, 6, S)                                     # Rückenkissen


@moebel("strandtischchen", "boden", ablage=[(0, 0, 0)])
def _(m):
    kreis(m, 8, 8, 7, 14.5, 16, B)                                   # runde Platte
    m.q(7, 2, 7, 9, 14.5, 9, B)                                      # Säule
    m.q(3, 0, 7, 13, 2, 9, B).q(7, 0, 3, 9, 2, 7, B).q(7, 0, 9, 9, 2, 13, B)  # Kreuzfuß
    kreis(m, 8, 8, 2.5, 13.5, 14.5, "sand")                          # Zierscheibe unter der Platte


@moebel("muschellampe", "klein", licht=((0, 0, 0), 10))
def _(m):
    m.q(4.5, 0, 6, 11.5, 1.5, 10, "sand")                            # Sockel
    for i, h in enumerate((5.5, 5.75, 5.5, 5.25, 4.75, 4, 3, 1.75)):
        y1 = 1.5 + i * 1.25
        m.q(8 - h, y1, 7, 8 + h, y1 + 1.25, 9, "muschel_an")
    m.q(5.5, 1.5, 6.5, 10.5, 3, 9.5, "muschel_an")                   # Muschelohren


@moebel("rettungsring", "wand")
def _(m):
    def farbe(x, y):
        return "rot_weiss" if (x < 8) == (y > 9) else "weiss"
    ring(m, 8, 9, 6.5, 3.25, 0, 2.5, farbe)
    m.q(7.5, 15.5, 0, 8.5, 16, 1, "eisen")                           # Nagel
    for x, y in ((1.5, 8.5), (14, 8.5), (7.5, 2.5), (7.5, 15)):     # Seil an den Seiten
        m.q(x, y, 2.5, x + 0.5 if x > 8 else x + 0.5, y + 1, 2.75, "seil")


@moebel("buddelschiff", "klein")
def _(m):
    H = "schiffsholz"
    m.q(3.5, 0, 6.5, 12.5, 1, 9.5, H)                                # Brett
    m.q(4.5, 1, 6, 6, 2.5, 10, H).q(10, 1, 6, 11.5, 2.5, 10, H)      # Halter
    m.q(3.05, 2.05, 5.55, 12.45, 7.45, 10.45, "glas")                # Flasche, knapp innerhalb der Kanten
    G, d = "glaskante", 0.35
    for y in (2, 7.5 - d):                                           # Kanten längs
        for z in (5.5, 10.5 - d):
            m.q(3, y, z, 12.5, y + d, z + d, G)
    for x in (3, 12.5 - d):                                          # Kanten an den Enden
        m.q(x, 2 + d, 5.5, x + d, 7.5 - d, 5.5 + d, G).q(x, 2 + d, 10.5 - d, x + d, 7.5 - d, 10.5, G)
        m.q(x, 2, 5.5 + d, x + d, 2 + d, 10.5 - d, G).q(x, 7.5 - d, 5.5 + d, x + d, 7.5, 10.5 - d, G)
    m.q(12.45, 3.55, 7.05, 14.45, 5.95, 8.95, "glas")                # Hals
    m.q(12.5, 5.65, 7, 14.5, 6, 7.35, G).q(12.5, 5.65, 8.65, 14.5, 6, 9, G)
    m.q(12.5, 3.5, 7, 14.5, 3.85, 7.35, G).q(12.5, 3.5, 8.65, 14.5, 3.85, 9, G)
    m.q(14.5, 3.75, 7.25, 15.5, 5.75, 8.75, "korken")
    m.q(4.5, 2.5, 7, 10.5, 3.5, 9, H).q(5, 3.5, 7.25, 10, 4, 8.75, H)  # Rumpf
    m.q(7.25, 4, 7.75, 7.75, 7.25, 8.25, "zweig")                    # Mast
    m.q(5.5, 4.25, 7.9, 9.5, 6.5, 8.1, "segel")                      # Segel
    m.q(7.75, 6.5, 7.9, 9, 7.25, 8.1, "rot_weiss")                   # Wimpel über dem Segel


# ---- Bücherstube -------------------------------------------------------------------------------
E, ED = "eiche", "eiche_dunkel"


@moebel("schreibtisch", "boden", ablage=[(0, 0, 0), (1, 0, 0)])
def _(m):
    m.q(0, 14, 0.5, 32, 16, 3, E).q(0, 14, 12, 32, 16, 15.5, E)     # Platte hinten/vorne
    m.q(0, 14, 3, 10, 16, 12, E).q(22, 14, 3, 32, 16, 12, E)         # Platte links/rechts
    m.q(10, 14, 3, 22, 16, 12, E, uv=(10, 0, 3), up="leder_gruen")   # Schreibunterlage
    m.q(1, 0, 2, 12, 14, 14, E)                                      # Schubladenblock
    for y1, y2 in ((1, 5), (5.5, 9.5), (10, 13.5)):
        m.q(1.75, y1, 14, 11.25, y2, 14.75, ED)
        ym = (y1 + y2) / 2
        m.q(5.5, ym - 0.5, 14.75, 7.5, ym + 0.5, 15.5, "messing")
    m.q(28.5, 0, 2, 31, 14, 4.5, E).q(28.5, 0, 11.5, 31, 14, 14, E)  # Beine rechts
    m.q(12, 9, 2, 28.5, 14, 3, ED)                                   # Blende hinten
    m.q(12, 12.5, 13, 28.5, 14, 14, ED)                              # Zarge vorne


@moebel("leselampe", "boden", licht=((0, 1, 0), 14))
def _(m):
    m.q(4, 0, 4, 12, 1, 12, ED)                                      # Fuß
    m.q(5.5, 1, 5.5, 10.5, 2, 10.5, "messing")
    m.q(7.5, 2, 7.5, 8.5, 21, 8.5, "messing")                        # Stange
    m.q(3, 21, 3, 13, 23.5, 13, "schirm_an")                         # Schirm in Stufen
    m.q(3.75, 23.5, 3.75, 12.25, 26, 12.25, "schirm_an")
    m.q(4.5, 26, 4.5, 11.5, 28, 11.5, "schirm_an")
    m.q(6.5, 28, 6.5, 9.5, 28.75, 9.5, "messing")                    # Kappe
    m.q(7, 19.75, 7, 9, 21, 9, "birne_an")                           # Birne
    m.q(10.5, 17.5, 8, 10.75, 21, 8.25, "kabel")                     # Zugschalter
    m.q(10.25, 16.75, 7.75, 11, 17.5, 8.5, "messing")


@moebel("globus", "klein")
def _(m):
    m.q(5, 0, 5, 11, 1, 11, ED)                                      # Fuß
    m.q(7.5, 1, 7.5, 8.5, 3.5, 8.5, "messing")                       # Stiel
    kugel(m, 8, 8.5, 8, 5, "globus")
    def bogen(x, y):
        return "messing"
    for y1, y2, halb in zeilen(8.5, 6.25, None):                    # Meridian links und oben
        mid = (y1 + y2) / 2 - 8.5
        innen = 5.5 * math.sqrt(max(0.0, 1 - (mid / 5.5) ** 2)) if abs(mid) < 5.5 else 0
        innen = round(innen * 2) / 2
        if innen <= 0:
            m.q(8 - halb, y1, 7.5, 8, y2, 8.5, "messing")
        else:
            m.q(8 - halb, y1, 7.5, 8 - innen, y2, 8.5, "messing")


@moebel("buecherstapel", "klein")
def _(m):
    for x1, y1, z1, x2, y2, z2, b in ((3, 0, 4, 13, 2, 12, "buch_rot"), (4, 2, 3.5, 12.5, 3.5, 11, "buch_blau"),
                                       (3.5, 3.5, 5, 12, 5.5, 12.5, "buch_gruen"),
                                       (5, 5.5, 4.5, 11, 7, 10.5, "buch_gelb")):
        m.q(x1, y1, z1, x2, y2, z2, b, uv=(x1, y1 - 7, z1), north="papier", east="papier", west="papier")
    m.q(7.5, 7, 6, 8.25, 7.25, 11.25, "rot_weiss")                   # Lesezeichen


@moebel("standuhr", "boden")
def _(m):
    N = "nussbaum"
    m.q(2, 0, 3, 14, 6, 14, N)                                       # Sockel
    m.q(1.5, 6, 2.5, 14.5, 7, 14.5, N)                               # Sims
    m.q(3, 7, 4, 13, 22, 12, N)                                      # Kasten
    m.q(3, 7, 12, 5, 22, 13, N).q(11, 7, 12, 13, 22, 13, N)          # Front um das Fenster
    m.q(5, 7, 12, 11, 9, 13, N).q(5, 20, 12, 11, 22, 13, N)
    m.q(7.75, 10.5, 11, 8.25, 19.5, 11.5, "messing")                 # Pendel
    m.q(6.75, 10, 10.75, 9.25, 12.5, 11.75, "messing")
    m.q(2, 22, 3, 14, 23, 14, N)                                     # Sims
    m.q(2.5, 23, 3.5, 13.5, 30, 13.5, N)                             # Kopf
    m.q(4, 24, 13.5, 12, 29.5, 14, "ziffernblatt_klein", uv=(0, 18.75, 0))
    m.q(2, 30, 3, 14, 31, 14, N).q(4, 31, 5, 12, 32, 12, N)          # Krone


# ---- Landküche ---------------------------------------------------------------------------------
@moebel("herd", "boden", ablage=[(0, 0, 0)])
def _(m):
    beine(m, 2, 2.5, 14, 13.5, 2, 2, "eisen")
    m.q(1, 2, 1.5, 15, 15, 14, "emaille")                            # Korpus
    m.q(0.5, 15, 1, 15.5, 16, 15, "herdplatte")                      # Kochfeld
    m.q(2.5, 3, 14, 13.5, 11, 14.75, "emaille")                      # Backofentür
    m.q(4, 5, 14.75, 12, 9, 15, "ofenfenster")
    m.q(3.5, 11.5, 14.75, 12.5, 12.25, 15.75, "messing")             # Griff
    for x in (3, 6, 9, 12):
        m.q(x, 13, 14, x + 1, 14, 15, "eisen")                       # Knöpfe
    m.q(1, 15, 0.25, 15, 16, 1, "emaille")                           # Rückkante


@moebel("kuechenschrank", "boden", ablage=[(0, 0, 0)])
def _(m):
    m.q(1, 0, 2, 15, 1, 13.5, "eisen")                               # Sockel
    m.q(0, 1, 1, 16, 14, 14, "mint_lack")                            # Korpus
    m.q(0, 14, 0, 16, 16, 16, "arbeitsplatte")                       # Arbeitsplatte
    for x1, x2 in ((0.75, 7.75), (8.25, 15.25)):
        m.q(x1, 1.75, 14, x2, 13.25, 14.5, "mint_lack")              # Türen
        m.q(x1 + 1, 3, 14.5, x2 - 1, 12, 14.75, "mint_hell")         # Füllung
    m.q(6.25, 10, 14.75, 7, 12, 15.5, "messing").q(9, 10, 14.75, 9.75, 12, 15.5, "messing")


@moebel("teekanne", "klein")
def _(m):
    T, W = "keramik_blau", "porzellan"
    kugel(m, 8, 3.75, 8, 3.75, T, schritt=0.75)                     # bauchiger Körper
    m.q(5.5, 0, 5.5, 10.5, 0.5, 10.5, T)                             # Standring
    m.q(6.25, 7, 6.25, 9.75, 7.75, 9.75, W)                          # Deckel
    m.q(7.25, 7.75, 7.25, 8.75, 8.75, 8.75, W)                       # Knauf
    m.q(11, 2, 7.25, 12.5, 3.25, 8.75, T).q(12, 3, 7.25, 13.25, 4.5, 8.75, T)  # Tülle
    m.q(12.75, 4.25, 7.4, 14, 5.25, 8.6, T)
    m.q(3, 2.25, 7.4, 4.5, 3, 8.6, W).q(2.25, 3, 7.4, 3, 5.5, 8.6, W)  # Henkel
    m.q(3, 5.5, 7.4, 4.75, 6.25, 8.6, W)


@moebel("brotkorb", "klein")
def _(m):
    m.q(3, 0, 4, 13, 1, 12, "korb_dunkel")                           # Boden
    m.q(3, 1, 4, 13, 4, 5, "korb").q(3, 1, 11, 13, 4, 12, "korb")    # Wände
    m.q(3, 1, 5, 4, 4, 11, "korb").q(12, 1, 5, 13, 4, 11, "korb")
    m.q(4, 1, 5, 12, 2, 11, "karo")                                  # Tuch
    m.q(4.5, 2, 5.5, 10, 5.5, 9.5, "brot").q(5.5, 5.5, 6.5, 9, 6, 8.5, "brot")  # Laib
    m.q(6, 4, 8.5, 14.5, 6, 10.5, "brot")                            # Stangenbrot
    m.q(10, 2, 5.5, 12, 4.5, 7.5, "brot")                            # Brötchen


# ---- Grünzeug ----------------------------------------------------------------------------------
@moebel("fensterblatt", "boden", luftig=[(0, 1, 0)])
def _(m):
    T = "terrakotta"
    m.q(4.5, 0, 4.5, 11.5, 1, 11.5, T)
    m.q(4, 1, 4, 12, 7, 12, T, up="erde")                            # Topf
    m.q(3.5, 7, 3.5, 12.5, 8, 4.5, T).q(3.5, 7, 11.5, 12.5, 8, 12.5, T)  # Rand
    m.q(3.5, 7, 4.5, 4.5, 8, 11.5, T).q(11.5, 7, 4.5, 12.5, 8, 11.5, T)
    m.q(0, 7.5, 8, 16, 31.5, 8, "fensterblatt", uv=(0, 7.5, 0))     # gekreuzte Ebenen
    m.q(8, 7.5, 0, 8, 31.5, 16, "fensterblatt", uv=(0, 7.5, 0))


@moebel("kaktus", "klein")
def _(m):
    T = "terrakotta"
    m.q(5, 0, 5, 11, 4.5, 11, T, up="erde")
    m.q(4.5, 4, 4.5, 11.5, 5, 5.5, T).q(4.5, 4, 10.5, 11.5, 5, 11.5, T)  # Rand
    m.q(4.5, 4, 5.5, 5.5, 5, 10.5, T).q(10.5, 4, 5.5, 11.5, 5, 10.5, T)
    KA = "kaktus"
    m.q(6.5, 4.5, 6.5, 9.5, 13, 9.5, KA)
    m.q(9.5, 7.5, 7, 11.5, 9, 9, KA).q(10, 9, 7, 11.5, 11.5, 9, KA)  # Arm rechts
    m.q(4.5, 8.5, 7, 6.5, 10, 9, KA).q(4.5, 10, 7, 6, 12, 9, KA)     # Arm links
    m.q(7, 13, 7, 9, 14, 9, "bluete_rosa").q(7.5, 14, 7.5, 8.5, 14.5, 8.5, "tulpe_gelb")


@moebel("tulpentopf", "klein")
def _(m):
    m.q(5, 0, 5, 11, 5, 11, "topf_weiss", up="erde")
    for x, z, h, farbe in ((6.25, 7.5, 11, "tulpe_rot"), (8.5, 6.25, 13, "tulpe_gelb"),
                           (9.25, 9, 10, "tulpe_rosa")):
        m.q(x, 5, z, x + 0.75, h, z + 0.75, "stiel")
        m.q(x - 0.75, h, z - 0.75, x + 1.5, h + 2.5, z + 1.5, farbe)
        m.q(x - 0.75, h + 2.5, z - 0.75, x - 0.25, h + 3, z - 0.25, farbe)  # Blütenspitzen
        m.q(x + 1, h + 2.5, z + 1, x + 1.5, h + 3, z + 1.5, farbe)
    m.q(5.5, 5, 8, 7.5, 8.5, 8.5, "stiel").q(8.75, 5, 9.75, 10.75, 7.5, 10.25, "stiel")  # Blätter


@moebel("blumenampel", "decke")
def _(m):
    m.q(7.5, 15, 7.5, 8.5, 16, 8.5, "eisen")                         # Haken
    m.q(7, 13.5, 7, 9, 15, 9, "seil")                                # Knoten
    for sx, sz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):              # Seile schräg in Stufen
        for i in range(4):
            d = 2.6 - i * 0.6
            x, z = 8 + sx * d, 8 + sz * d
            m.q(x - 0.4, 9.5 + i, z - 0.4, x + 0.4, 10.5 + i, z + 0.4, "seil")  # überlappen: ein Strang
    m.q(5, 2, 5, 11, 7, 11, "topf_weiss", up="erde")                 # Topf
    m.q(5.5, 1.5, 5.5, 10.5, 2, 10.5, "topf_weiss")
    m.q(4, 7, 4, 12, 8.5, 12, "blatt").q(5, 8.5, 5, 11, 9.5, 11, "blatt")  # Pflanze
    m.q(4.75, 0, 4.5, 4.75, 7, 11.5, "ranken", uv=(0, -9, 0))        # Ranken
    m.q(11.25, 0, 4.5, 11.25, 7, 11.5, "ranken", uv=(0, -9, 0))
    m.q(4.5, 0, 11.25, 11.5, 7, 11.25, "ranken", uv=(0, -9, 0))


# ---- Teppiche ----------------------------------------------------------------------------------
@moebel("flickenteppich", "teppich")
def _(m):
    m.q(1, 0, -15, 31, 1, 15, "flickenteppich", uv=(1, 0, -15), **TEPPICH_RAND)


@moebel("pfotenteppich", "teppich")
def _(m):
    kreis(m, 16, 5, 10, 0, 1, "fell_orange", rz=8)                   # Ballen
    for cx, cz, r in ((5.5, -6.5, 3.6), (12.25, -11.5, 3.8), (19.75, -11.5, 3.8), (26.5, -6.5, 3.6)):
        kreis(m, cx, cz, r, 0, 1, "fell_orange", rz=r * 1.15)        # Zehen
    kreis(m, 16, 6, 5, 1, 1.25, "fell_rosa", rz=3.5)                 # weicher Fleck in der Mitte


@moebel("laeufer", "teppich")
def _(m):
    m.q(-15, 0, 3, 31, 1, 13, "laeufer", uv=(-16, 0, 3), **TEPPICH_RAND)
    m.q(-16, 0, 3.5, -15, 0.5, 12.5, "creme").q(31, 0, 3.5, 32, 0.5, 12.5, "creme")  # Fransen


# ---- Wand und Decke ----------------------------------------------------------------------------
@moebel("landschaftsbild", "wand")
def _(m):
    rahmen(m, 1, 2, 31, 15, 0, 1.5, 1, "bilderrahmen")
    m.q(2, 3, 0, 30, 14, 1, "landschaft", uv=(2, 3, 0))
    m.q(15.5, 15, 0, 16.5, 15.5, 0.5, "eisen")                       # Aufhänger


@moebel("pfotenbild", "wand")
def _(m):
    rahmen(m, 2, 2, 14, 14, 0, 1.5, 1, "bilderrahmen")
    m.q(3, 3, 0, 13, 13, 1, "pfotenabdruck")


@moebel("wanduhr", "wand")
def _(m):
    scheibe(m, 8, 8, 6.5, 0, 2, E)
    scheibe(m, 8, 8, 5.25, 2, 2.25, "ziffernblatt")
    m.q(7.5, 7.5, 2.25, 8.5, 11.5, 2.75, "eisen")                    # Stundenzeiger
    m.q(8, 7.75, 2.25, 12, 8.25, 2.75, "eisen")                      # Minutenzeiger
    m.q(7.5, 7.5, 2.75, 8.5, 8.5, 3, "messing")


@moebel("lichterkette", "wand", licht=((0, 0, 0), 9))
def _(m):
    def hoehe(x):
        return 13 - 3 * math.sin(math.pi * min(max((x - 1) / 30, 0), 1))
    for i in range(16):                                              # Kabel von Haken zu Haken
        x1, x2 = 1 + i * 30 / 16, 1 + (i + 1) * 30 / 16
        y = round(hoehe((x1 + x2) / 2) * 4) / 4
        m.q(x1, y - 0.25, 0.5, x2, y + 0.25, 1, "kabel")
    m.q(0, 12.5, 0, 1, 13.75, 1, "eisen").q(31, 12.5, 0, 32, 13.75, 1, "eisen")  # Haken
    farben = ["lichter_rot", "lichter_gelb", "lichter_gruen", "lichter_blau"]
    for k in range(8):
        x = 2.125 + k * 3.75
        y = round(hoehe(x + 0.75) * 4) / 4
        m.q(x, y - 2.5, 0.25, x + 1.5, y - 0.25, 1.75, farben[k % 4])


@moebel("haengelampe", "decke", licht=((0, 0, 0), 14))
def _(m):
    G = "emaille_gruen"
    m.q(7.75, 10.5, 7.75, 8.25, 15.5, 8.25, "kabel")                 # Kabel
    m.q(6.5, 15.5, 6.5, 9.5, 16, 9.5, G)                             # Baldachin
    m.q(7, 9.5, 7, 9, 10.5, 9, G)                                    # Fassung
    m.q(5.5, 8.5, 5.5, 10.5, 9.5, 10.5, G)
    m.q(4, 7.25, 4, 12, 8.5, 12, G, down="emaille")                  # Schirm (innen hell)
    m.q(2.75, 6, 2.75, 13.25, 7.25, 4, G).q(2.75, 6, 12, 13.25, 7.25, 13.25, G)  # Rand unten (Ring)
    m.q(2.75, 6, 4, 4, 7.25, 12, G).q(12, 6, 4, 13.25, 7.25, 12, G)
    m.q(7, 5.5, 7, 9, 7.25, 9, "birne_an")                           # Birne


# ---- Imkerei (bei Wilma in der Lindengasse) -------------------------------------------------------
def biene(m: Moebel, x, y, z, quer=False):
    """Eine winzige Biene, gut zwei Pixel lang, Kopf nach vorn (Süden) oder quer (Osten)."""
    if quer:
        m.q(x, y, z, x + 0.7, y + 0.75, z + 0.75, "biene_schwarz")
        m.q(x + 0.7, y, z, x + 1.5, y + 0.75, z + 0.75, "biene_gelb")
        m.q(x + 1.5, y, z, x + 2, y + 0.75, z + 0.75, "biene_schwarz")
        m.q(x + 0.6, y + 0.75, z - 0.5, x + 1.3, y + 0.85, z + 1.25, "fluegel")
    else:
        m.q(x, y, z, x + 0.75, y + 0.75, z + 0.7, "biene_schwarz")
        m.q(x, y, z + 0.7, x + 0.75, y + 0.75, z + 1.5, "biene_gelb")
        m.q(x, y, z + 1.5, x + 0.75, y + 0.75, z + 2, "biene_schwarz")
        m.q(x - 0.5, y + 0.75, z + 0.6, x + 1.25, y + 0.85, z + 1.3, "fluegel")


@moebel("bienenkasten", "boden")
def _(m):
    BL, GE, WE, FI, FD = "beute_blau", "beute_gelb", "beute_weiss", "fichte", "fichte_dunkel"
    beine(m, 2.5, 3, 13.5, 13, 3, 1.5, FD)                           # Bock
    m.q(2, 3, 2.5, 14, 4, 13.5, FI)                                  # Bodenbrett
    m.q(4.5, 3.25, 13.5, 11.5, 3.75, 15.5, FI)                       # Flugbrett
    m.q(2.5, 4, 3, 13.5, 8.75, 13, BL)                               # untere Zarge
    m.q(5.5, 4, 13, 10.5, 4.75, 13.25, "flugloch")                   # Flugloch
    m.q(2.25, 8.75, 2.75, 13.75, 9.25, 13.25, WE)                    # weiße Fuge
    m.q(2.5, 9.25, 3, 13.5, 13.25, 13, GE)                           # obere Zarge
    for y in (5.75, 10.5):                                           # Griffleisten
        m.q(1.75, y, 6, 2.5, y + 1, 10, FI).q(13.5, y, 6, 14.25, y + 1, 10, FI)
        m.q(6, y, 13, 10, y + 1, 13.75, FI)
    m.q(2, 13.25, 2.5, 14, 14.25, 13.5, FD)                          # Deckel
    m.q(1.5, 14.25, 2, 14.5, 15, 14, "zinkblech")                    # Zinkdach
    m.q(1.5, 13.75, 13.5, 14.5, 14.25, 14, "zinkblech")              # Dachkante vorn
    biene(m, 6, 3.75, 13.6)                                          # auf dem Flugbrett
    biene(m, 9, 3.75, 14.2, quer=True)
    biene(m, 7.75, 6.5, 13.75)                                       # im Anflug
    biene(m, 11.5, 9.75, 13.75, quer=True)


@moebel("bienentraenke", "klein")
def _(m):
    T = "terrakotta"
    m.q(4, 0, 4, 12, 1, 12, T)                                       # Fuß
    m.q(2.5, 1, 2.5, 13.5, 2, 13.5, T)                               # Boden der Schale
    m.q(2, 2, 2, 14, 3.75, 3, T).q(2, 2, 13, 14, 3.75, 14, T)        # Rand
    m.q(2, 2, 3, 3, 3.75, 13, T).q(13, 2, 3, 14, 3.75, 13, T)
    m.q(3, 2, 3, 13, 3, 13, "wasser")                                # Wasser
    for x, z, w, h in ((4, 4.5, 2.5, 1.5), (9.5, 9.5, 2.5, 1.25), (8, 4, 1.75, 1), (4.5, 10, 2, 1)):
        m.q(x, 3, z, x + w, 3 + h, z + w * 0.8, "kiesel")            # Kiesel schauen heraus
    for x, z in ((8.5, 7), (11, 5), (6, 8)):
        m.q(x, 3, z, x + 1.5, 3.5, z + 1.5, "korken")                # Korken zum Landen
    biene(m, 4.5, 4.5, 4.75)                                         # trinkt am Kiesel
    biene(m, 8.75, 3.5, 6.75, quer=True)


@moebel("wabenlampe", "decke", licht=((0, 0, 0), 13))
def _(m):
    m.q(7.75, 11, 7.75, 8.25, 15.5, 8.25, "seil")                    # Schnur
    m.q(6.5, 15.5, 6.5, 9.5, 16, 9.5, "fichte_dunkel")               # Baldachin
    m.q(5, 10, 5, 11, 11, 11, "fichte_dunkel")                       # Deckel
    W = "wabe_an"
    m.q(5.5, 4, 4, 10.5, 10, 12, W)                                  # sechseckiger Körper:
    m.q(4, 4, 5.5, 5.5, 10, 10.5, W).q(10.5, 4, 5.5, 12, 10, 10.5, W)  # Mitte und zwei Flanken
    m.q(5, 3, 5, 11, 4, 11, "fichte_dunkel")                         # Boden
    m.q(7.5, 2.25, 7.5, 8.5, 3, 8.5, "beute_gelb")                   # Tropfen unten
    biene(m, 6, 11, 6.25)                                            # eine Biene ruht sich aus


# ---- Fernweh (nur aus Zaras Schatztruhen) ---------------------------------------------------------
@moebel("kofferstapel", "boden")
def _(m):
    m.q(1, 0, 2, 15, 5, 14, "koffer_braun")                          # unten: großer Lederkoffer
    for x in (3.5, 11):                                              # zwei Riemen rundherum
        m.q(x, 0, 14, x + 1.5, 5, 14.25, "riemen").q(x, 5, 2, x + 1.5, 5.25, 14.25, "riemen")
        m.q(x, 0, 1.75, x + 1.5, 5.25, 2, "riemen")
    for x in (0.75, 14.25):                                          # Messingecken vorn
        m.q(x, 0.25, 13.25, x + 1, 1.5, 14.25, "messing").q(x, 3.5, 13.25, x + 1, 4.75, 14.25, "messing")
    m.q(6.5, 2.75, 14, 9.5, 3.25, 15, "riemen")                      # Griff vorn
    m.q(6.5, 1.75, 14.75, 7, 3.25, 15, "riemen").q(9, 1.75, 14.75, 9.5, 3.25, 15, "riemen")
    m.q(2.5, 5, 3.5, 13.5, 9.5, 13, "koffer_tuerkis")                # Mitte: türkiser Koffer
    m.q(2.25, 7, 3.25, 13.75, 7.5, 13.25, "messing")                 # Messingleiste
    m.q(7, 8, 13, 9, 9, 13.5, "messing")                             # Schloss
    m.q(4, 9.5, 4.5, 12, 13, 11.5, "koffer_rot")                     # oben: kleiner roter Koffer
    m.q(6.5, 13, 7.5, 7, 14.25, 8.5, "riemen").q(9, 13, 7.5, 9.5, 14.25, 8.5, "riemen")  # Tragegriff
    m.q(6.5, 14.25, 7.5, 9.5, 14.75, 8.5, "riemen")
    m.q(3.75, 9.5, 11.25, 12.25, 10, 11.75, "messing")               # Kantenschutz vorn unten


@moebel("fernrohr", "boden")
def _(m):
    FD = "fichte_dunkel"
    m.q(6.5, 13, 6.5, 9.5, 14.5, 9.5, FD)                            # Stativkopf
    for fx, fz in ((2.5, 13.5), (13.5, 13.5), (8, 2)):               # drei Beine in Stufen nach außen
        for i in range(10):
            t = (i + 0.5) / 10
            x, z, y = 8 + (fx - 8) * (1 - t), 8 + (fz - 8) * (1 - t), 13 * t
            m.q(x - 0.6, 0 if i == 0 else y - 0.85, z - 0.6, x + 0.6, y + 0.85, z + 0.6, FD)
    m.q(7.25, 14.5, 7.25, 8.75, 17, 8.75, "messing")                 # Gabel bis ins Rohr
    # Rohr, schräg nach oben (Norden), Okular hinten zum Schauen (Süden)
    stufen = ((0.5, 4, 18.5, 22.5, 2.25), (4, 7, 17.75, 21.25, 1.85), (7, 10, 16.75, 20, 1.6),
              (10, 12.5, 16, 18.75, 1.35), (12.5, 14.5, 15.5, 17.75, 1.1))
    for i, (z1, z2, y1, y2, halb) in enumerate(stufen):
        m.q(8 - halb, y1, z1, 8 + halb, y2, z2, "leder_gruen" if i == 2 else "messing")
    m.q(5.5, 18.25, 0.25, 10.5, 22.75, 0.75, "messing", north="linse")  # Objektiv mit Glas
    m.q(7.25, 15.75, 14.5, 8.75, 17.25, 15.75, "fichte_dunkel")      # Okular


@moebel("weltkarte", "wand")
def _(m):
    m.q(2, 2, 0.5, 30, 14, 1, "weltkarte", uv=(2, 2, 0), north="papier", east="papier", west="papier")
    for y in (1, 14):                                                # Rollstäbe oben und unten
        m.q(1, y, 0.25, 31, y + 1.25, 1.5, "nussbaum")
        m.q(0, y - 0.25, 0, 1, y + 1.5, 1.75, "messing").q(31, y - 0.25, 0, 32, y + 1.5, 1.75, "messing")
    m.q(2, 15.25, 0.75, 30, 15.5, 1, "seil")                         # Schnur zum Nagel
    m.q(15.5, 15.5, 0, 16.5, 16, 0.75, "eisen")


@moebel("seekiste", "boden")
def _(m):
    SK, FD = "seekiste", "fichte_dunkel"
    m.q(1.5, 0, 3, 14.5, 0.75, 4, FD).q(1.5, 0, 12, 14.5, 0.75, 13, FD)  # Kufen
    m.q(1, 0.75, 2.5, 15, 10, 13.5, SK)                              # Kasten
    m.q(0.75, 10, 2.25, 15.25, 12, 13.75, SK)                        # Deckel, gewölbt in Stufen
    m.q(0.75, 12, 3.5, 15.25, 13, 12.5, SK)
    m.q(0.75, 13, 5.5, 15.25, 13.5, 10.5, SK)
    for x in (3, 12):                                                # Eisenbänder über Kasten und Deckel
        m.q(x, 0.75, 13.5, x + 1, 10, 13.75, "eisen").q(x, 10, 13.75, x + 1, 12, 14, "eisen")
        m.q(x, 12, 12.5, x + 1, 13.25, 12.75, "eisen").q(x, 13, 10.5, x + 1, 13.75, 12.5, "eisen")
        m.q(x, 13.5, 5.5, x + 1, 13.75, 10.5, "eisen").q(x, 13, 3.5, x + 1, 13.75, 5.5, "eisen")
        m.q(x, 12, 3.25, x + 1, 13.25, 3.5, "eisen").q(x, 10, 2, x + 1, 12, 2.25, "eisen")
        m.q(x, 0.75, 2.25, x + 1, 10, 2.5, "eisen")
    m.q(7, 8, 13.5, 9, 11, 14.25, "messing")                         # Schloss
    m.q(7.75, 8.75, 14.25, 8.25, 9.75, 14.4, "fichte_dunkel")        # Schlüsselloch
    for x1, x2, k1, k2 in ((0.25, 1, 0, 1.25), (15, 15.75, 14.75, 16)):  # Seilgriffe an den Seiten
        m.q(x1, 6.5, 5.5, x2, 7.25, 10.5, "seil")
        m.q(x1, 7.25, 5.5, x2, 8.75, 6.25, "seil").q(x1, 7.25, 9.75, x2, 8.75, 10.5, "seil")
        m.q(k1, 8.5, 4.5, k2, 9.5, 6.75, FD).q(k1, 8.5, 9.5, k2, 9.5, 11.75, FD)  # Klampen


@moebel("kompassteppich", "teppich")
def _(m):
    kreis(m, 16, 0, 15, 0, 1, "kompassteppich", uv=(0, 0, -16), **TEPPICH_RAND)


@moebel("lampion", "decke", licht=((0, 0, 0), 12))
def _(m):
    L = "lampion_an"
    m.q(7.75, 13, 7.75, 8.25, 16, 8.25, "seil")                      # Schnur
    m.q(6, 12, 6, 10, 13, 10, "rot_weiss")                           # Kappe oben
    for y1, y2, halb in ((10.5, 12, 3.5), (5, 10.5, 5), (3.5, 5, 3.5)):  # bauchiger Körper, achteckig
        m.q(8 - halb, y1, 8 - halb * 0.45, 8 + halb, y2, 8 + halb * 0.45, L)
        m.q(8 - halb * 0.45, y1, 8 - halb, 8 + halb * 0.45, y2, 8 + halb, L)
        m.q(8 - halb * 0.8, y1, 8 - halb * 0.8, 8 + halb * 0.8, y2, 8 + halb * 0.8, L)
    m.q(6, 2.75, 6, 10, 3.5, 10, "rot_weiss")                        # Kappe unten
    m.q(7.75, 1.75, 7.75, 8.25, 2.75, 8.25, "seil")
    m.q(7.25, 0, 7.25, 8.75, 1.75, 8.75, "quaste")                   # Quaste


# ---- Wolkeninsel (nur als Dank von Greta) ------------------------------------------------------
def wolke_form(m: Moebel, innen, x0, x1, z0, z1, y1, y2, stoff_name, uv=(0, 0, 0), **seiten):
    """Liegende freie Form aus Pixelzeilen: innen(x, z) sagt, welche Pixel dazugehören."""
    zeilen_alt, start = None, z0
    def raus(za, ze, laeufe):
        for a, b in laeufe:
            m.q(a, y1, za, b, y2, ze, stoff_name, uv=uv, **seiten)
    for z in range(z0, z1 + 1):
        laeufe = []
        if z < z1:
            x = x0
            while x < x1:
                if innen(x + 0.5, z + 0.5):
                    a = x
                    while x < x1 and innen(x + 0.5, z + 0.5):
                        x += 1
                    laeufe.append((a, x))
                else:
                    x += 1
        if laeufe != zeilen_alt:
            if zeilen_alt:
                raus(start, z, zeilen_alt)
            zeilen_alt, start = laeufe, z


@moebel("haengematte", "boden", sitze=[(16, 7, 8)])
def _(m):
    PH, ST = "palmholz", "streifen_tuerkis"
    m.q(0.5, 0, 6.5, 3, 16, 9.5, PH).q(29, 0, 6.5, 31.5, 16, 9.5, PH)   # Pfosten
    m.q(0, 0, 6, 3.5, 1, 10, PH).q(28.5, 0, 6, 32, 1, 10, PH)         # Fußplatten
    for i in range(12):                                              # durchhängendes Tuch in Stufen
        x1, x2 = 4 + i * 2, 6 + i * 2
        mitte = (x1 + x2) / 2 - 16
        y = 6 + 5.5 * (mitte / 12) ** 2
        m.q(x1, y, 4.5, x2, y + 0.75, 11.5, ST)
        m.q(x1, y + 0.75, 4.25, x2, y + 2, 4.5, ST).q(x1, y + 0.75, 11.5, x2, y + 2, 11.75, ST)  # Ränder
    for x1, x2, ya in ((3, 4, 12.5), (28, 29, 12.5)):                # Seile zum Pfosten
        m.q(x1, ya - 1, 7.5, x2, ya + 1.5, 8.5, "seil")
    m.q(4.5, 11.5, 5, 7, 12.25, 11, "seil").q(25, 11.5, 5, 27.5, 12.25, 11, "seil")
    m.q(8.25, 8.625, 5.5, 9.75, 10.125, 10.5, "lagune")              # Kissen am Kopfende


@moebel("bambussessel", "boden", sitze=[(8, 8.5, 9)])
def _(m):
    BA = "bambus"
    beine(m, 2, 3, 14, 14, 7, 1.5, BA)
    m.q(1.5, 6, 2.5, 14.5, 7, 14.5, BA)                              # Sitzrahmen
    m.q(2.5, 7, 4, 13.5, 8.5, 13.5, "lagune")                        # Sitzkissen
    for x in (2, 5.5, 9, 12.5):                                      # Rückenstäbe
        m.q(x, 7, 2, x + 1.5, 16, 3.5, BA)
    m.q(1.5, 14.5, 1.75, 14.5, 16, 3.75, BA)                          # Querholm oben
    m.q(3.5, 8.5, 3.5, 12.5, 14, 4.5, "streifen_tuerkis")            # Rückenkissen
    m.q(1, 7, 3.5, 2.5, 11, 14, BA).q(13.5, 7, 3.5, 15, 11, 14, BA)  # Armlehnen
    m.q(0.75, 11, 3, 2.75, 12, 14.5, BA).q(13.25, 11, 3, 15.25, 12, 14.5, BA)


@moebel("korallenlampe", "klein", licht=((0, 0, 0), 11))
def _(m):
    K = "koralle_an"
    m.q(4, 0, 4, 12, 1.5, 12, "sand")                                # Sockel aus Sand
    m.q(5, 1.5, 5, 11, 2, 11, "sand")
    m.q(7, 2, 7, 9, 7, 9, K)                                         # Stamm
    for x1, y1, z1, x2, y2, z2 in ((5, 5, 7.25, 7, 6.5, 8.75), (4, 6.5, 7.25, 5.5, 11, 8.75),  # Äste links
                                   (9, 4, 7.25, 11, 5.5, 8.75), (10.5, 5.5, 7.25, 12, 10, 8.75),  # rechts
                                   (7.25, 7, 7.25, 8.75, 13, 8.75), (7.25, 6, 5, 8.75, 7.5, 7.25),
                                   (7.25, 7.5, 3.5, 8.75, 11, 5), (7.25, 5, 8.75, 8.75, 6.5, 11),
                                   (7.25, 6.5, 11, 8.75, 9.5, 12.5)):
        m.q(x1, y1, z1, x2, y2, z2, K)
    for x, y, z in ((4.25, 11, 7.5), (10.75, 10, 7.5), (7.5, 13, 7.5), (7.5, 11, 3.75), (7.5, 9.5, 11.25)):
        m.q(x, y, z, x + 1, y + 1, z + 1, "koralle_aus")             # dunklere Spitzen
    m.q(5.5, 1.5, 10, 7, 2.5, 11.5, "muschel_aus")                   # kleine Muschel


@moebel("topfpalme", "boden", luftig=[(0, 1, 0)])
def _(m):
    T = "terrakotta"
    m.q(4.5, 0, 4.5, 11.5, 1, 11.5, T)
    m.q(4, 1, 4, 12, 7, 12, T, up="erde")                            # Topf
    m.q(3.5, 7, 3.5, 12.5, 8, 4.5, T).q(3.5, 7, 11.5, 12.5, 8, 12.5, T)  # Rand
    m.q(3.5, 7, 4.5, 4.5, 8, 11.5, T).q(11.5, 7, 4.5, 12.5, 8, 11.5, T)
    for i, (dx, y1, y2) in enumerate(((0, 7, 11), (0.5, 11, 15), (1, 15, 19), (0.75, 19, 22.5))):  # leicht krumm
        m.q(6.75 + dx, y1, 6.75, 9.25 + dx, y2, 9.25, "palmholz")
    for x, z in ((5.9, 7.1), (9.9, 7.4), (7.9, 9.15)):               # Kokosnüsse unter der Krone, halb im Stamm
        m.q(x, 20.5, z, x + 1.7, 22.25, z + 1.7, "kokos")
    m.q(0, 12, 8, 16, 32, 8, "palmwedel", uv=(0, 12, 0))              # gekreuzte Ebenen
    m.q(8, 12, 0, 8, 32, 16, "palmwedel", uv=(0, 12, 0))


@moebel("wolkenteppich", "teppich")
def _(m):
    bausche = ((9, -5, 7.5), (17.5, -8, 7.5), (25, -3, 6.5), (11, 5, 7.5), (21, 6, 8), (16, -1, 8))
    def innen(x, z):
        return any((x - bx) ** 2 + (z - bz) ** 2 <= r * r for bx, bz, r in bausche)
    wolke_form(m, innen, 0, 32, -16, 16, 0, 1, "wolkenteppich", uv=(0, 0, -16), **TEPPICH_RAND)


@moebel("ballonmobile", "decke")
def _(m):
    m.q(7.75, 14.75, 7.75, 8.25, 16, 8.25, "seil")                   # Faden zur Decke
    kugel(m, 8, 10.25, 8, 4.5, "ballon_streifen")                    # Hülle
    m.q(7, 5.5, 7, 9, 6.25, 9, "ballon_streifen")                    # Hals
    for x, z in ((6.75, 6.75), (8.75, 6.75), (6.75, 8.75), (8.75, 8.75)):  # Leinen zum Korb
        m.q(x, 3, z, x + 0.5, 5.5, z + 0.5, "seil")
    m.q(6.5, 1, 6.5, 9.5, 3, 9.5, "korb")                            # Korb
    m.q(6.25, 2.75, 6.25, 9.75, 3.25, 9.75, "korb_dunkel")           # Korbrand


# ---- Hobbyzimmer (seit 1.0) --------------------------------------------------------------------
A, AD = "ahorn", "ahorn_dunkel"


@moebel("malstaffelei", "boden")
def _(m):
    for i in range(10):                                              # Vorderbeine, oben zusammen
        y1, d = i * 3, i * 0.45
        m.q(2 + d, y1, 9, 3.5 + d, y1 + 3, 10.5, A).q(12.5 - d, y1, 9, 14 - d, y1 + 3, 10.5, A)
    for i in range(9):                                               # Hinterbein, nach hinten gestellt
        z = 1 + i * 0.85
        m.q(7.25, i * 3, z, 8.75, i * 3 + 3, z + 1.5, A)
    m.q(6, 27.5, 8.25, 10, 30.5, 10.75, AD)                          # Kopfstück
    m.q(1.5, 11, 9.25, 14.5, 12.5, 13, AD)                           # Leiste für das Bild
    m.q(1.5, 12.5, 12.25, 14.5, 13.25, 13, AD)                       # Rand vorn
    m.q(3, 12.5, 10.5, 13, 26.5, 11.5, "leinwand_kante", uv=(0, 12, 0), south="leinwand")
    m.q(6.5, 26.5, 10.75, 9.5, 27.75, 12, AD)                        # Klemme oben
    m.q(4, 12.5, 11.6, 8, 13, 12.1, AD).q(8, 12.5, 11.65, 8.75, 13, 12.05, "silber")  # Pinsel
    m.q(8.75, 12.5, 11.6, 9.5, 13, 12.1, "lack_rot")
    m.q(10, 12.5, 11.6, 12.5, 12.9, 12.1, "lack_gelb")              # Farbtube
    m.q(1, 3.5, 10.5, 6.5, 8, 11, A, south="farbpalette")            # Palette am Bein


@moebel("naehmaschine", "klein")
def _(m):
    N = "naehlack"
    m.q(1.5, 0, 4, 14.5, 1.5, 12, AD)                                # Holzbrett
    m.q(2, 1.5, 5, 14, 3, 11, N)                                     # Bett der Maschine
    m.q(10, 3, 6, 13, 9.5, 10, N)                                    # Ständer
    m.q(4.5, 9.5, 6.25, 13, 12, 9.75, N, uv=(0, 2.75, 0), south="naehlack_ranke",
        north="naehlack_ranke")                                       # Arm
    m.q(2.5, 2, 11, 13.5, 2.25, 11.15, "gold")                       # Goldkante am Bett
    m.q(2.5, 6, 6, 5.5, 12.5, 10, N)                                 # Kopf
    m.q(1.75, 3, 5.25, 7.5, 3.25, 11.5, "flicken")                   # Stoff unter dem Fuß
    m.q(3, 3.25, 7, 4.75, 3.75, 9, "silber")                         # Nähfuß
    m.q(3.6, 3.75, 7.75, 4.1, 6, 8.25, "silber")                     # Nadel
    rad(m, 9.5, 8, 2.75, 13, 14, "silber")                           # Handrad
    rad(m, 9.5, 8, 1, 14, 14.5, "messing")
    m.q(7.25, 12, 7, 9.25, 12.25, 9, AD).q(7.25, 13.75, 7, 9.25, 14, 9, AD)  # Garnrolle
    m.q(7.5, 12.25, 7.25, 9, 13.75, 8.75, "garn_rot")


@moebel("wollkorb", "klein")
def _(m):
    kreis(m, 7.5, 7, 5.25, 0, 4.5, "korb", up="korb_dunkel")         # Korb
    kreis(m, 7.5, 7, 5.75, 4.5, 5.5, "korb_dunkel")                  # Rand
    kugel(m, 5.4, 6.75, 5.75, 2.5, "wolle_rosa", schritt=0.75)       # Knäuel
    kugel(m, 9.5, 6.5, 8.75, 2.25, "wolle_blau", schritt=0.75)
    kugel(m, 13.25, 1.75, 13.25, 1.75, "wolle_gelb", schritt=0.75)  # davongerollt
    m.q(10.75, 0, 11.25, 12, 0.25, 11.75, "wolle_gelb")              # Faden dorthin
    m.q(11.5, 0, 11.75, 12, 0.25, 12, "wolle_gelb")
    for x, z, y2 in ((4.25, 5.25, 12.5), (5.75, 6, 11.75)):         # Stricknadeln
        m.q(x, 7, z, x + 0.5, y2, z + 0.5, A)
        m.q(x - 0.25, y2, z - 0.25, x + 0.75, y2 + 0.75, z + 0.75, "messing")
    m.q(3, 5.5, 9.5, 6.5, 6, 13.25, "strickzeug")                    # Schal über dem Rand
    m.q(3, 1, 13.25, 6.5, 6, 13.75, "strickzeug")


@moebel("werkbank", "boden")
def _(m):
    beine(m, 1, 2, 15, 14.5, 12, 1.5, AD)
    m.q(1.5, 3, 2.5, 14.5, 4, 14, A)                                 # Ablage unten
    m.q(3, 9, 2.5, 13, 12, 14, A, south=AD)                          # Schublade
    m.q(7, 10, 14, 9, 11, 14.75, "messing")
    m.q(0.5, 12, 0.5, 15.5, 14, 15, "arbeitsplatte")                 # Platte
    m.q(0.5, 14, 0.5, 2, 29, 2, AD).q(14, 14, 0.5, 15.5, 29, 2, AD)  # Pfosten
    m.q(2, 14, 0.75, 14, 29, 1.5, "lochwand", uv=(0, 14, 0))
    m.q(0.5, 29, 0.5, 15.5, 30.5, 2, AD)                             # Leiste oben
    # Werkzeug an der Lochwand
    m.q(3.375, 17, 1.5, 4.125, 23, 2.25, A).q(2.25, 23, 1.5, 5.25, 24.5, 2.5, "eisen")    # Hammer
    m.q(6, 25, 1.5, 10.5, 27.5, 1.75, "silber").q(10.5, 24.5, 1.5, 12.5, 28, 2.25, "lack_rot")  # Säge
    m.q(6.5, 17, 1.5, 7, 20, 2.25, "lack_rot").q(8, 17, 1.5, 8.5, 20, 2.25, "lack_rot")   # Zange
    m.q(6.5, 20, 1.5, 8.5, 21, 2.25, "eisen").q(7, 21, 1.5, 8, 23, 2.25, "eisen")
    m.q(11.5, 16.5, 1.5, 12.5, 19, 2.5, "lack_gelb").q(11.85, 19, 1.85, 12.15, 22.5, 2.15, "silber")  # Schraubenzieher
    # auf der Platte
    m.q(1, 14, 10, 5, 15, 14, "eisen")                               # Schraubstock
    m.q(1.5, 15, 10.5, 4.5, 17.5, 11.5, "eisen_hell").q(1.5, 15, 12.5, 4.5, 17.5, 13.5, "eisen_hell")
    m.q(2.75, 15.75, 13.5, 3.25, 16.25, 15, "silber").q(1.5, 15.75, 15, 4.5, 16.25, 15.5, "silber")
    m.q(6, 14, 5, 10.5, 15, 12, A, uv=(0, 0, 3))                     # Brett zum Reparieren
    m.q(11.5, 14, 9, 13.5, 17.5, 11, "weiss").q(12, 17.5, 9.5, 13, 18.5, 10.5, "lack_rot")  # Holzleim


@moebel("mikroskop", "klein")
def _(m):
    W = "emaille"
    m.q(4.5, 0, 4, 11.5, 1.5, 11, W)                                 # Fuß
    m.q(6.5, 1.5, 4, 9.5, 11, 6.5, W)                                # Stativ
    m.q(6.5, 9.5, 6.5, 9.5, 12, 8, W)                                # Arm nach vorn
    m.q(4.5, 5, 6.5, 11.5, 6, 12, "eisen")                           # Objekttisch
    m.q(5.5, 6, 8.5, 10.5, 6.25, 10.5, "glaskante")                  # Glasplättchen
    m.q(7.5, 6.25, 9, 8.5, 6.5, 10, "blatt")                         # Probe
    m.q(5.5, 6.25, 9, 6.5, 6.5, 10, "silber").q(9.5, 6.25, 9, 10.5, 6.5, 10, "silber")  # Klemmen
    m.q(7, 8, 8, 9, 13.5, 10, W)                                     # Tubus
    m.q(6.75, 12.5, 7.75, 9.25, 13, 10.25, "messing")                # Ring
    m.q(7.25, 13.5, 8.25, 8.75, 15.5, 9.75, "eisen", up="linse")     # Okular
    m.q(7.5, 7, 8.5, 8.5, 8, 9.5, "messing")                         # Objektiv
    m.q(9.5, 8, 4.25, 10.5, 10, 6.25, "eisen").q(5.5, 8, 4.25, 6.5, 10, 6.25, "eisen")  # Triebknöpfe
    m.q(7.75, 2.25, 6.5, 8.25, 2.75, 8, "eisen")                     # Spiegel unter dem Tisch
    m.q(7, 2, 8, 9, 3, 10, "eisen", up="spiegel")


@moebel("schachtisch", "boden")
def _(m):
    m.q(3, 0, 7, 13, 1.5, 9, AD).q(7, 0, 3, 9, 1.5, 7, AD).q(7, 0, 9, 9, 1.5, 13, AD)  # Kreuzfuß
    m.q(7, 1.5, 7, 9, 8.5, 9, AD)                                    # Säule
    m.q(5.5, 8.5, 5.5, 10.5, 9.5, 10.5, AD)                          # Kragen
    m.q(0, 9.5, 0, 16, 11, 16, A, up="schachbrett")                  # Platte mit Brett
    # Die Partie läuft: Weiß spielt von Süden, Schwarz von Norden. Felder sind 2 × 2 Pixel.
    def figur(art, sp, zl, farbe):
        x, z, y = sp * 2 + 1, zl * 2 + 1, 11
        nach = -1 if farbe == "figur_hell" else 1                    # Blick zum Gegner
        def q(a, y1, b, y2, dz=0.0):
            m.q(x - a, y1, z - b + dz, x + a, y2, z + b + dz, farbe)
        if art == "bauer":
            q(0.6, y, 0.6, y + 1)
            q(0.4, y + 1, 0.4, y + 1.75)
        elif art == "turm":
            q(0.65, y, 0.65, y + 2.25)
            q(0.8, y + 2.25, 0.8, y + 2.75)
        elif art == "laeufer":
            q(0.6, y, 0.6, y + 2)
            q(0.4, y + 2, 0.4, y + 3)
            q(0.15, y + 3, 0.15, y + 3.4)
        elif art == "springer":
            q(0.65, y, 0.65, y + 1.5)
            q(0.4, y + 1.5, 0.4, y + 3)
            q(0.35, y + 2, 0.35, y + 2.75, dz=nach * 0.75)
        elif art == "dame":
            q(0.65, y, 0.65, y + 0.75)
            q(0.45, y + 0.75, 0.45, y + 3)
            q(0.6, y + 3, 0.6, y + 3.5)
            q(0.2, y + 3.5, 0.2, y + 3.9)
        elif art == "koenig":
            q(0.7, y, 0.7, y + 0.75)
            q(0.5, y + 0.75, 0.5, y + 3.25)
            q(0.15, y + 3.25, 0.15, y + 4.5)
            m.q(x - 0.5, y + 3.75, z - 0.15, x + 0.5, y + 4.1, z + 0.15, farbe)
    for art, sp, zl in (("koenig", 6, 7), ("turm", 5, 7), ("bauer", 5, 6), ("bauer", 6, 6), ("bauer", 2, 5),
                        ("springer", 3, 5), ("dame", 1, 6), ("bauer", 4, 4), ("laeufer", 6, 4)):
        figur(art, sp, zl, "figur_hell")
    for art, sp, zl in (("koenig", 4, 0), ("turm", 0, 0), ("bauer", 0, 1), ("bauer", 5, 1), ("bauer", 3, 3),
                        ("springer", 5, 2), ("laeufer", 2, 2), ("bauer", 7, 2), ("dame", 3, 1)):
        figur(art, sp, zl, "figur_dunkel")


@moebel("hantelstaender", "boden")
def _(m):
    for x in (1, 13.5):                                              # Seitenteile als Treppe
        m.q(x, 0, 10, x + 1.5, 3.75, 14.5, "silber")
        m.q(x, 0, 5.75, x + 1.5, 8.25, 10, "silber")
        m.q(x, 0, 1.5, x + 1.5, 12.25, 5.75, "silber")
    stufen = ((3, 10, 14.5, 4, "eisen"), (7.5, 5.75, 10, 3, "hantel_tuerkis"),
              (11.5, 1.5, 5.75, 2.5, "hantel_rosa"))
    for y, z1, z2, s, farbe in stufen:                               # drei Stufen, vorn die schweren
        m.q(2.5, y, z1, 13.5, y + 0.75, z2, "eisen_hell")
        yb, zm = y + 0.75, (z1 + z2) / 2
        for x1 in (3, 8.25):                                         # je ein Paar
            x2 = x1 + 4.75
            for xa in (x1, x2 - 1.25):
                m.q(xa, yb, zm - s / 2, xa + 1.25, yb + s, zm + s / 2, farbe)
            m.q(x1 + 1.25, yb + s / 2 - 0.375, zm - 0.375, x2 - 1.25, yb + s / 2 + 0.375, zm + 0.375, "silber")


@moebel("pokalvitrine", "boden")
def _(m):
    m.q(1, 0, 2, 15, 2, 14, AD)                                      # Sockel
    for x in (1.5, 13.5):                                            # Eckpfosten
        for z in (2.5, 12.5):
            m.q(x, 2, z, x + 1, 30, z + 1, A)
    m.q(2.5, 2, 2.5, 13.5, 30, 3.25, A, south="samt_blau")           # Rückwand, innen Samt
    m.q(1, 30, 2, 15, 31, 14, AD).q(2, 31, 3, 14, 32, 13, AD)        # Deckel
    for y in (10.5, 18.75):
        m.q(2.5, y, 3.25, 13.5, y + 0.75, 12.5, A)                   # Fachböden
    m.q(2.5, 2, 12.75, 13.5, 3, 13.5, A).q(2.5, 29, 12.75, 13.5, 30, 13.5, A)  # Leisten vorn
    G = "vitrinenglas"
    m.q(2.5, 3, 13.25, 13.5, 29, 13.25, G, uv=(0, 3, 0))             # Glas vorn
    m.q(2, 2, 3.5, 2, 30, 12.5, G, uv=(0, 2, 0))                     # Glas an den Seiten
    m.q(14, 2, 3.5, 14, 30, 12.5, G, uv=(0, 2, 0))
    m.q(11.25, 15, 13.35, 12, 17, 13.85, "messing")                  # Knauf vor dem Glas
    # unten: der große Goldpokal
    m.q(6, 2, 6.5, 10, 3.5, 10.5, AD)
    m.q(7.25, 3.5, 7.75, 8.75, 5.5, 9.25, "gold")
    kreis(m, 8, 8.5, 1.75, 5.5, 6.5, "gold")
    kreis(m, 8, 8.5, 2.5, 6.5, 8, "gold")
    kreis(m, 8, 8.5, 3, 8, 9.75, "gold")
    m.q(4.25, 7, 8, 5, 9.25, 9, "gold").q(11, 7, 8, 11.75, 9.25, 9, "gold")  # Henkel
    # Mitte: Silberpokal und Bronzestern
    m.q(3.5, 11.25, 6.5, 6.5, 12, 9.5, AD)
    m.q(4.6, 12, 7.6, 5.4, 13.5, 8.4, "silber")
    kreis(m, 5, 8, 1.5, 13.5, 15.75, "silber")
    m.q(9.5, 11.25, 6.5, 12.5, 12, 9.5, AD)
    m.q(10.5, 12, 7.5, 11.5, 14, 8.5, "bronze")
    m.q(10.5, 14, 7.6, 11.5, 17.5, 8.4, "bronze").q(9.25, 15.25, 7.6, 10.5, 16.25, 8.4, "bronze")
    m.q(11.5, 15.25, 7.6, 12.75, 16.25, 8.4, "bronze")
    # oben: drei Medaillen am Band und eine Urkunde
    for x, glanz in ((4, "gold"), (7.25, "silber"), (10.5, "bronze")):
        m.q(x + 0.625, 24.5, 3.25, x + 1.375, 29, 3.5, "quaste")
        scheibe(m, x + 1, 23.5, 1.25, 3.25, 3.75, glanz)
    m.q(5.5, 19.5, 4, 10.5, 22.75, 4.75, AD, south="papier", uv=(5.5, 19.5, 0))


# ---- Flohmarkt (seit 1.0) ----------------------------------------------------------------------
R, RH = "rosenholz", "rosenholz_hell"


@moebel("sitzsack", "boden", sitze=[(8, 7.5, 11)])
def _(m):
    CS = "cord_rost"
    kreis(m, 8, 8.5, 6.75, 0, 2.5, CS, rz=7)
    kreis(m, 8, 8.5, 7.25, 2.5, 5.5, CS, rz=7.25)
    kreis(m, 8, 8.75, 6.5, 5.5, 7.5, CS, rz=6.5)                     # Sitzmulde
    kreis(m, 8, 4.75, 6.25, 7.5, 10, CS, rz=3.5)                     # Rücken
    kreis(m, 8, 4.25, 5.25, 10, 12.5, CS, rz=2.75)
    kreis(m, 8, 4, 3.75, 12.5, 13.75, CS, rz=1.75)
    for cx in (3, 13):                                               # Wülste an den Seiten
        kreis(m, cx, 9, 1.5, 7.5, 9, CS, rz=3.5)


@moebel("schaukelstuhl", "boden", sitze=[(8, 9, 9.5)])
def _(m):
    SP = "samt_petrol"
    for x in (2, 12.5):                                              # Kufen, leicht gebogen
        for i in range(10):
            z1 = 0.5 + i * 1.5
            mitte = z1 + 0.75 - 8
            y = round(4 * 0.04 * (mitte * mitte - 0.5625)) / 4
            m.q(x, y, z1, x + 1.5, y + 1.25, z1 + 1.5, R)
    for x in (2.25, 12.75):
        m.q(x, 1, 11, x + 1, 7, 12.25, R).q(x, 1, 5, x + 1, 7, 6.25, R)  # Beine
    m.q(2, 7, 4.5, 14, 8.25, 13, R)                                  # Sitz
    m.q(3.25, 8.25, 5.25, 12.75, 9, 12.5, SP)                        # Kissen
    for y1, y2, z1 in ((8.25, 12, 4.5), (12, 16, 4), (16, 20, 3.5), (20, 23, 3)):  # Lehne, nach hinten geneigt
        for x in (2.25, 12.75):
            m.q(x, y1, z1, x + 1.25, y2, z1 + 1.25, R)
        for x in (5.25, 7.5, 9.75):
            m.q(x, y1, z1 + 0.25, x + 1, y2, z1 + 1, R)
    m.q(2, 23, 2.5, 14, 25, 4.25, R)                                 # Kopfteil
    m.q(5, 25, 2.75, 11, 25.75, 4, RH)
    for x in (1.75, 12.75):
        m.q(x, 13, 5.25, x + 1.5, 14, 13, R)                         # Armlehnen
        m.q(x + 0.25, 8.25, 11.5, x + 1.25, 13, 12.5, R)
    m.q(4, 9, 7.5, 12, 9.5, 13, "haekeldecke", uv=(4, 0, 7.5))       # Häkeldecke über dem Sitz
    m.q(4, 4, 13, 12, 9.5, 13.5, "haekeldecke", uv=(4, 1.5, 0))


@moebel("grammophon", "klein")
def _(m):
    m.q(2.5, 0, 3, 13.5, 0.75, 13.5, RH)                             # Fußleiste
    m.q(3, 0.75, 3.5, 13, 4.5, 13, R)                                # Kasten
    m.q(2.75, 4.5, 3.25, 13.25, 5.25, 13.25, RH)                     # Deckelkante
    m.q(6.5, 1.75, 13, 9.5, 3.5, 13.25, "messing")                   # Schild vorn
    kreis(m, 8, 8.25, 4.5, 5.25, 5.75, "eisen")                      # Plattenteller
    kreis(m, 8, 8.25, 4, 5.75, 6.25, "vinyl", up="schallplatte", uv=(0, 0, 0.25))
    m.q(13, 2.5, 7.75, 13.75, 3.25, 8.5, "silber")                   # Kurbel
    m.q(13.75, 1, 7.75, 14.25, 3.25, 8.5, "silber")
    m.q(14.25, 0.75, 7.6, 15.25, 1.75, 8.65, R)
    m.q(4.75, 6.25, 9, 6.25, 7.75, 10.5, "silber")                   # Schalldose auf der Platte
    m.q(5, 7.75, 4, 6, 8.75, 10, "messing")                          # Tonarm nach hinten
    m.q(3.5, 5.25, 3.5, 5, 9.5, 5, "messing")                        # hoch zum Trichter
    m.q(5, 9, 3.75, 8, 10, 4.75, "messing")
    for z1, z2, cy, r in ((4.75, 5.75, 10.25, 1), (5.75, 6.75, 10.75, 1.5), (6.75, 7.75, 11.25, 2),
                          (7.75, 8.75, 11.75, 2.5), (8.75, 9.5, 12, 3)):
        scheibe(m, 8, cy, r, z1, z2, "messing")                      # Trichter
    scheibe(m, 8, 12.25, 3.75, 9.5, 10.25, "messing", uv=(0, 4.25, 0), south="trichter_innen")


@moebel("frisierkommode", "boden")
def _(m):
    for x, z in ((1.5, 4.5), (13, 4.5), (1.5, 12.5), (13, 12.5)):   # Beinchen
        m.q(x, 0, z, x + 1.5, 2.5, z + 1.5, R)
    m.q(1, 2.5, 4, 15, 12, 14, R)                                    # Korpus
    m.q(0.5, 12, 3.5, 15.5, 13, 14.5, R)                             # Platte
    for x1, x2, y1, y2 in ((2, 7.75, 8, 11.25), (8.25, 14, 8, 11.25), (2, 14, 3.25, 7.5)):
        m.q(x1, y1, 14, x2, y2, 14.5, RH)                            # Schubladen
        xm, ym = (x1 + x2) / 2, (y1 + y2) / 2
        m.q(xm - 0.5, ym - 0.5, 14.5, xm + 0.5, ym + 0.5, 15.25, "messing")
    m.q(2.5, 13, 5, 4, 23, 6.5, R).q(12, 13, 5, 13.5, 23, 6.5, R)   # Spiegelstützen
    ring(m, 8, 21.5, 5.5, 4.75, 5.25, 6.25, lambda x, y: R)          # Rahmen
    scheibe(m, 8, 21.5, 4.75, 5.5, 6, "spiegel", uv=(0, 5.5, 0))     # Spiegel
    m.q(7.5, 27, 5.5, 8.5, 28, 6, "messing")
    m.q(11, 13, 9, 12.75, 15.5, 10.75, "flakon_rosa")                # Parfüm
    m.q(11.5, 15.5, 9.5, 12.25, 16, 10.25, "gold").q(11.25, 16, 9.25, 12.5, 17, 10.5, "gold")
    kreis(m, 4.5, 10.5, 1.75, 13, 14.25, "porzellan_blau")           # Puderdose
    m.q(4, 14.25, 10, 5, 14.75, 11, "porzellan")
    m.q(6.5, 13, 11, 10, 13.75, 12.5, RH)                            # Haarbürste
    m.q(6.75, 13.75, 11.25, 8.5, 14.25, 12.25, "creme")


@moebel("mondlampe", "klein", licht=((0, 0, 0), 9))
def _(m):
    kreis(m, 8, 8, 3.5, 0, 1.25, R)                                  # Fuß
    m.q(7.5, 1.25, 7.5, 8.5, 3, 8.5, "messing")                      # Halter
    kugel(m, 8, 8.5, 8, 5.5, "mond_an")                              # Vollmond


@moebel("aquarium", "klein", licht=((0, 0, 0), 6))
def _(m):
    E = "eisen"
    m.q(1, 0, 3.5, 15, 1, 12.5, R)                                   # Sockel
    m.q(2, 1, 4.5, 14, 11.5, 11, "aquarium_an", uv=(0, 1, 0))        # Wasser
    for x in (1.5, 14):                                              # Kanten
        for z1, z2 in ((4, 4.5), (11, 11.75)):
            m.q(x, 1, z1, x + 0.5, 11.5, z2, E)
    m.q(2, 1, 11, 14, 1.75, 11.75, E)                                # Leiste unten vorn
    m.q(1.5, 11.5, 4, 14.5, 12.5, 11.75, E)                          # Deckel
    m.q(9, 5, 11, 11.5, 7, 11.6, "fisch")                            # neugieriger Fisch an der Scheibe
    m.q(11.5, 5.25, 11, 12.75, 6.75, 11.4, "fisch")                  # Schwanzflosse
    m.q(9.25, 6.1, 11.6, 9.75, 6.6, 11.7, "figur_dunkel")            # Auge


@moebel("schlagzeug", "boden")
def _(m):
    K = "trommel_kessel"
    ring(m, 8, 5.5, 5.5, 5, 2.25, 2.75, lambda x, y: "silber")       # große Trommel: Reifen hinten
    scheibe(m, 8, 5.5, 5.25, 2.75, 3, "trommelfell")
    scheibe(m, 8, 5.5, 5.25, 3, 8.25, K)                             # Kessel
    scheibe(m, 8, 5.5, 5.25, 8.25, 8.5, "trommelfell", uv=(0, -2.5, 0), south="pfotenabdruck")
    ring(m, 8, 5.5, 5.5, 5, 8.5, 9, lambda x, y: "silber")           # Reifen vorn
    kreis(m, 3.5, 12.5, 3, 6.5, 9, K, up="trommelfell")              # kleine Trommel links
    m.q(3.25, 0, 12.25, 3.75, 6.5, 12.75, "silber")
    m.q(1, 0, 12.25, 6, 0.5, 12.75, "silber").q(3.25, 0, 10, 3.75, 0.5, 12.25, "silber")
    m.q(3.25, 0, 12.75, 3.75, 0.5, 15, "silber")
    kreis(m, 12.5, 12.75, 2.75, 3, 7.5, K, up="trommelfell")         # Standtrommel rechts
    for x, z in ((10.25, 11.25), (14.25, 11.25), (12.25, 15)):
        m.q(x, 0, z, x + 0.5, 3, z + 0.5, "silber")
    m.q(14.25, 0, 2.75, 14.75, 14.5, 3.25, "silber")                 # Becken hinten rechts
    m.q(13.25, 0, 2.75, 15.75, 0.5, 3.25, "silber")
    kreis(m, 12.75, 3, 2.75, 14.5, 14.75, "gold")
    kreis(m, 12.75, 3, 1, 14.75, 15.25, "gold")
    m.q(1, 9, 11.75, 6.25, 9.4, 12.15, A).q(1.5, 9, 13.25, 6.75, 9.4, 13.65, A)  # Stöcke


@moebel("kaugummiautomat", "boden")
def _(m):
    LR = "lack_rot"
    kreis(m, 8, 8, 4, 0, 1, LR)                                      # Fuß
    m.q(7, 1, 7, 9, 12, 9, "silber")                                 # Säule
    m.q(4.5, 12, 4.5, 11.5, 18.5, 11.5, LR)                          # Gehäuse
    m.q(3.75, 18.5, 3.75, 12.25, 19.5, 12.25, LR)                    # Kranz unter der Kugel
    m.q(6.5, 12.25, 11.5, 9.5, 13.25, 12.5, "silber")                # Ausgabe
    scheibe(m, 8, 15.5, 2, 11.5, 12, "silber")                       # Drehknopf
    m.q(6, 15, 12, 10, 16, 12.75, "silber")
    m.q(7.75, 16.25, 12, 8.25, 17.25, 12.15, "figur_dunkel")         # Schlitz für die Eichel
    kugel(m, 8, 24.75, 8, 5.25, "kaugummi")                          # Glaskugel voller Kaugummis
    kreis(m, 8, 8, 2.5, 30, 31, LR)                                  # Deckel
    kreis(m, 8, 8, 1, 31, 32, LR)


# ---- Garten (seit 1.1, aus Junipers Gärtnerei) ----------------------------------------------------
GL, LA = "gartenlack", "laerche"


@moebel("blumenbeet", "boden")
def _(m):
    m.q(0.5, 0, 0.5, 15.5, 4, 2, LA).q(0.5, 0, 14, 15.5, 4, 15.5, LA)    # Bretter hinten und vorn
    m.q(0.5, 0, 2, 2, 4, 14, LA).q(14, 0, 2, 15.5, 4, 14, LA)            # Bretter an den Seiten
    m.q(2, 0, 2, 14, 3.25, 14, "erde")
    for x, z, h, farbe in ((3.5, 3.75, 9, "tulpe_rot"), (7.5, 3.25, 10.5, "tulpe_gelb"),
                           (11.5, 4.25, 8.5, "tulpe_rosa"), (4.5, 11, 8, "tulpe_gelb"),
                           (8.5, 11.5, 10, "tulpe_rot"), (12, 10.5, 9.5, "tulpe_rosa")):
        m.q(x, 3.25, z, x + 0.75, h, z + 0.75, "stiel")                  # Tulpen
        m.q(x - 0.75, h, z - 0.75, x + 1.5, h + 2.25, z + 1.5, farbe)
        m.q(x - 0.75, h + 2.25, z - 0.75, x - 0.25, h + 2.75, z - 0.25, farbe)
        m.q(x + 1, h + 2.25, z + 1, x + 1.5, h + 2.75, z + 1.5, farbe)
    for x, z in ((6, 7.25), (9.25, 7.75)):                               # Lavendel
        m.q(x, 3.25, z, x + 0.5, 6, z + 0.5, "stiel")
        m.q(x - 0.25, 6, z - 0.25, x + 0.75, 9.5, z + 0.75, "lavendel")
    for x, z in ((3, 7.5), (12, 7.25), (10.5, 12.75)):                   # Gänseblümchen
        m.q(x + 0.375, 3.25, z + 0.375, x + 0.875, 5, z + 0.875, "stiel")
        m.q(x - 0.5, 5, z - 0.5, x + 1.75, 5.5, z + 1.75, "weiss")
        m.q(x + 0.25, 5.5, z + 0.25, x + 1, 5.75, z + 1, "lack_gelb")
    for x, z, dx, dz in ((5, 5.25, 2, 0.5), (9.75, 13.5, 0.5, 0.25), (13, 5.5, 0.5, 1.5), (2.5, 9.75, 0.5, 1.5)):
        m.q(x, 3.25, z, x + dx, 4.75, z + dz, "blatt")                   # Blätter


@moebel("blumenkasten", "wand")
def _(m):
    T = "terrakotta"
    m.q(2.5, 0, 0, 3.5, 3, 5, "eisen").q(12.5, 0, 0, 13.5, 3, 5, "eisen")  # Winkel an der Wand
    m.q(1, 3, 0.5, 15, 8, 6.5, T, up="erde")                             # Kasten
    m.q(0.5, 8, 0, 15.5, 8.75, 1, T).q(0.5, 8, 6, 15.5, 8.75, 7, T)      # Rand
    m.q(0.5, 8, 1, 1.5, 8.75, 6, T).q(14.5, 8, 1, 15.5, 8.75, 6, T)
    for x, z, h in ((3, 3.25, 11), (7.25, 2.5, 12.5), (11.5, 3.5, 11.5)):  # Geranien
        m.q(x + 0.75, 8, z + 0.75, x + 1.25, h - 1, z + 1.25, "stiel")
        m.q(x - 0.5, h - 1, z - 0.5, x + 2.5, h + 1.5, z + 2.5, "geranie")
    for x, z in ((1.75, 1.75), (5.25, 4), (9.5, 1.5), (13, 4.25)):      # Blätter
        m.q(x, 8, z, x + 2, 9.5, z + 2, "blatt")
    m.q(2, 0.5, 7.25, 7, 8, 7.25, "ranken", uv=(0, -8, 0))               # Efeu über den Rand
    m.q(9.5, 1.5, 7.25, 14, 8, 7.25, "ranken", uv=(0, -8, 0))


@moebel("buchskugel", "boden")
def _(m):
    Z = "zinkblech"
    m.q(3, 0, 3, 13, 0.75, 13, Z)                                        # Fuß
    m.q(2.5, 0.75, 2.5, 13.5, 6, 13.5, Z, up="erde")                     # Kübel
    m.q(2, 6, 2, 14, 6.75, 3, Z).q(2, 6, 13, 14, 6.75, 14, Z)            # Rand
    m.q(2, 6, 3, 3, 6.75, 13, Z).q(13, 6, 3, 14, 6.75, 13, Z)
    m.q(7.25, 6, 7.25, 8.75, 8, 8.75, "rinde")                           # Stämmchen
    kugel(m, 8, 11.25, 8, 4.75, "buchs")


def _bogen_oben(x: float) -> float:
    """Oberkante des Rosenbogens über x (flacher Bogen von Pfosten zu Pfosten, höchstens 31,5)."""
    dx = (x - 8) / 20.5
    return round((24 + 7.5 * math.sqrt(max(0.0, 1 - dx * dx))) * 4) / 4


@moebel("rosenbogen", "boden", luftig=[(0, 0, 0), (0, 1, 0)])
def _(m):
    m.q(2, 0, 4, 14, 0.5, 12, "kiesel")                                  # Trittstein unter dem Bogen
    for x in (-12.5, 27):                                                # Seiten: je zwei Pfosten mit Sprossen
        for z in (4, 10.5):
            m.q(x, 0, z, x + 1.5, 25, z + 1.5, GL)
        for y in (3, 8, 13, 18, 23):
            m.q(x + 0.25, y, 5.5, x + 1.25, y + 1, 10.5, GL)
    x = -12.5                                                            # der Bogen, vorn und hinten
    while x < 28.5 - 1e-6:
        x2 = min(x + 1.5, 28.5)
        oben = _bogen_oben((x + x2) / 2)
        for z in (4, 10.5):
            m.q(x, oben - 1.5, z, x2, oben, z + 1.5, GL)
        x = x2
    for xm in (-7.25, 0.25, 8, 15.75, 23.25):                            # Sprossen oben
        oben = _bogen_oben(xm)
        m.q(xm - 0.5, oben - 1.25, 5.5, xm + 0.5, oben - 0.25, 10.5, GL)
    # Kletterrosen: Blattbüschel an Pfosten und Bogen, Blüten darin. Die Flächen der Büschel liegen
    # nie auf Höhe der Sprossen und Bogenstücke (die liegen auf Vierteln), sonst flimmert es.
    RR = "rosenranke"
    for x in (-12.5, 27):
        for z in (4, 10.5):
            hoch = (z - 4) / 6.5
            for y1, y2 in ((1.25, 2.75), (5.25, 7.5), (10, 12.5), (14.5, 17), (19.5, 22.5)):
                m.q(x - 0.75, y1 + hoch, z - 0.75, x + 2.25, y2 + hoch, z + 2.25, RR)
        for z, y, farbe in ((4, 6, "rose_rosa"), (10.5, 11.1, "rose_rot"), (4, 15.6, "rose_rot"),
                            (10.5, 20.6, "rose_rosa"), (10.5, 6, "rose_rot"), (4, 20.6, "rose_rosa")):
            dz = -1.4 if z < 5 else 1.9
            m.q(x + 0.1, y, z + dz, x + 1.4, y + 1.3, z + dz + 1.0, farbe)
    for i in range(12):
        xm = -11.75 + i * 3.5
        oben = _bogen_oben(xm)
        for z in (4, 10.5):
            m.q(xm - 1.6, oben - 2.6, z - 0.6, xm + 1.6, min(oben + 0.6, 32), z + 2.1, RR)
            farbe = "rose_rot" if (i + (z > 5)) % 2 == 0 else "rose_rosa"
            zr = z - 1.2 if z < 5 else z + 1.6
            yr = oben - 2.2 + (i % 3) * 0.4
            m.q(xm - 0.85, yr, zr, xm + 1.15, yr + 1.85, zr + 1.5, farbe)
        if i % 2 == 1:
            m.q(xm - 1.6, oben - 1.9, 5.4, xm + 1.6, min(oben + 0.35, 32), 10.6, RR)
            if 2 < i < 10 and oben + 0.7 < 32:
                farbe = "rose_rosa" if i % 4 == 1 else "rose_rot"
                m.q(xm - 0.65, min(oben + 0.35, 32) - 0.9, 7.15, xm + 0.85, min(oben + 0.35, 32) + 0.35, 8.65, farbe)


@moebel("gartenbank", "boden", sitze=[(9, 8, 9), (23, 8, 9)])
def _(m):
    E = "eisen"
    for x in (1, 29.5):                                                  # Seiten aus Gusseisen
        m.q(x, 0, 12, x + 1.5, 7, 13.5, E)                               # Vorderbein
        m.q(x, 0, 2.5, x + 1.5, 19.5, 4, E)                              # Hinterbein bis zur Lehne
        m.q(x, 6, 4, x + 1.5, 7, 12, E)                                  # Zarge
        m.q(x, 7, 12.25, x + 1.5, 12, 13.25, E)                          # Stütze der Armlehne
        m.q(x - 0.25, 12, 3.5, x + 1.75, 13, 14.5, E)                    # Armlehne
        m.q(x + 0.25, 1.5, 4, x + 1.25, 2.5, 12, E)                      # Strebe unten
    m.q(15.25, 0, 7.25, 16.75, 6, 8.75, E)                               # Mittelfuß
    m.q(15.25, 5, 4, 16.75, 6, 13, E)
    for z1, z2 in ((3.75, 6), (6.5, 8.75), (9.25, 11.5), (12, 14.25)):  # Sitzlatten
        m.q(0.5, 7, z1, 31.5, 8, z2, GL)
    for y1, y2 in ((9.5, 11.5), (13, 15), (16.5, 18.5)):                 # Lehnenlatten
        m.q(2.5, y1, 2.25, 29.5, y2, 3.5, GL)
    m.q(0.5, 19.5, 2, 31.5, 21, 4, GL)                                   # oberes Lehnenbrett


@moebel("bistrotisch", "boden", ablage=[(0, 0, 0)])
def _(m):
    S = "salbeilack"
    m.q(3, 0, 7.25, 13, 1, 8.75, S)                                      # Fußkreuz
    m.q(7.25, 0, 3, 8.75, 1, 7.25, S).q(7.25, 0, 8.75, 8.75, 1, 13, S)
    m.q(6.5, 1, 6.5, 9.5, 2.5, 9.5, S)
    m.q(7.25, 2.5, 7.25, 8.75, 14, 8.75, S)                              # Säule
    kranz(m, 8, 8, 6, 5, 11, 11.75, S)                                   # Zierring
    m.q(3, 11, 7.6, 13, 11.75, 8.4, S).q(7.6, 11, 3, 8.4, 11.75, 13, S)
    m.q(5, 13, 7.25, 11, 14, 8.75, S).q(7.25, 13, 5, 8.75, 14, 11, S)    # Streben unter der Platte
    kreis(m, 8, 8, 7, 14, 15, S)                                         # Plattenrand
    kreis(m, 8, 8, 6.5, 15, 16, S, up="mosaik")                          # Mosaikplatte


@moebel("bistrostuhl", "boden", sitze=[(8, 9, 9)])
def _(m):
    S = "salbeilack"
    for x in (3, 12):
        m.q(x, 0, 12, x + 1, 9, 13, S)                                   # Vorderbeine
        m.q(x, 0, 3, x + 1, 16, 4, S)                                    # Hinterbeine bis zur Lehne
        m.q(x + 0.25, 2.5, 4, x + 0.75, 3.5, 12, S)                      # Streben
    for z1, z2 in ((4.5, 6.5), (7, 9), (9.5, 11.5), (12, 13.5)):       # Sitzlatten
        m.q(2.5, 8, z1, 13.5, 9, z2, S)
    for y1, y2 in ((10, 11), (12, 13)):                                  # Lehne
        m.q(4, y1, 3.25, 12, y2, 3.75, S)
    m.q(2.5, 14, 2.75, 13.5, 16, 4.25, S)


@moebel("vogeltraenke", "boden")
def _(m):
    St, B = "steinguss", "meise_blau"
    m.q(4, 0, 4, 12, 1.5, 12, St)                                        # Sockel
    m.q(5, 1.5, 5, 11, 2.5, 11, St)
    m.q(6.25, 2.5, 6.25, 9.75, 8, 9.75, St)                              # Säule
    m.q(5.5, 8, 5.5, 10.5, 9, 10.5, St)
    kreis(m, 8, 8, 6.5, 9, 10.5, St)                                     # Schale
    kranz(m, 8, 8, 7, 5.5, 10.5, 11.75, St)                              # Rand
    kreis(m, 8, 8, 5.25, 10.25, 11, "wasser")
    m.q(13.25, 11.75, 7.25, 15, 13.5, 9.75, "lack_gelb")                 # Meise: Bauch
    m.q(13, 13.5, 7, 15.25, 14.25, 10, B)                                # Rücken
    m.q(13.5, 14.25, 8.75, 14.75, 15.75, 10.25, B)                       # Kopf
    m.q(13.4, 14.5, 9.25, 13.5, 15.25, 10, "weiss").q(14.75, 14.5, 9.25, 14.85, 15.25, 10, "weiss")
    m.q(13.35, 14.75, 9.5, 13.4, 15, 9.75, "figur_dunkel").q(14.85, 14.75, 9.5, 14.9, 15, 9.75, "figur_dunkel")
    m.q(13.875, 14.75, 10.25, 14.375, 15.25, 10.75, "figur_dunkel")      # Schnabel
    m.q(13.75, 12.75, 5.5, 14.5, 13.5, 7, B)                             # Schwanz


@moebel("gartenlaterne", "boden", licht=((0, 1, 0), 14))
def _(m):
    E = "eisen"
    m.q(5, 0, 5, 11, 1, 11, E)                                           # Fußplatte
    m.q(6.5, 1, 6.5, 9.5, 2.5, 9.5, E)
    m.q(7.25, 2.5, 7.25, 8.75, 20, 8.75, E)                              # Mast
    m.q(6.5, 20, 6.5, 9.5, 21, 9.5, E)
    m.q(5.5, 21, 5.5, 10.5, 22, 10.5, E)                                 # Boden der Laterne
    m.q(6.25, 22, 6.25, 9.75, 27.5, 9.75, "laternenglas_an", uv=(0, 3.5, 0))
    for x in (5.75, 9.75):                                               # Eckstreben
        for z in (5.75, 9.75):
            m.q(x, 22, z, x + 0.5, 27.5, z + 0.5, E)
    m.q(5, 27.5, 5, 11, 28.5, 11, E)                                     # Dach in Stufen
    m.q(5.75, 28.5, 5.75, 10.25, 29.5, 10.25, E)
    m.q(6.75, 29.5, 6.75, 9.25, 30.5, 9.25, E)
    m.q(7.5, 30.5, 7.5, 8.5, 32, 8.5, E)                                 # Knauf


@moebel("hochbeet", "boden")
def _(m):
    for x in (0.5, 29.5):                                                # Eckpfosten
        for z in (1, 13):
            m.q(x, 0, z, x + 2, 12, z + 2, "eiche_dunkel")
    m.q(2.5, 0, 1.25, 29.5, 11, 2.75, LA).q(2.5, 0, 13.25, 29.5, 11, 14.75, LA)  # Bretter
    m.q(0.75, 0, 3, 2.25, 11, 13, LA).q(29.75, 0, 3, 31.25, 11, 13, LA)
    m.q(2.25, 1, 2.75, 29.75, 10, 13.25, "erde")
    for x1, z1 in ((3.5, 3.75), (9.25, 3.5), (6.25, 8.75)):              # Salatköpfe
        m.q(x1, 10, z1, x1 + 4, 12, z1 + 4, "salat")
        m.q(x1 + 0.75, 12, z1 + 0.75, x1 + 3.25, 13.5, z1 + 3.25, "salat")
    for i, x in enumerate((17, 20.5, 24, 27.25)):                       # Möhren in zwei Reihen
        for z in ((5, 10.25) if i % 2 == 0 else (5.75, 9.5)):
            m.q(x - 0.5, 10, z - 0.5, x + 0.5, 10.75, z + 0.5, "moehre")
            m.q(x - 1.75, 10.75, z, x + 1.75, 14.75, z, "moehrenkraut")
            m.q(x, 10.75, z - 1.75, x, 14.75, z + 1.75, "moehrenkraut")
    m.q(14.25, 10, 11.5, 14.75, 14, 12, LA)                              # Pflanzschild
    m.q(13, 13, 12, 16, 15, 12.5, "papier")


@moebel("zinkkanne", "klein")
def _(m):
    Z = "zinkblech"
    kreis(m, 8, 8, 3.5, 0, 0.75, Z)                                      # Bodenring
    kreis(m, 8, 8, 4, 0.75, 7, Z)                                        # Bauch
    kreis(m, 8, 8, 3.5, 7, 7.75, Z)                                      # Schulter
    kreis(m, 8, 8, 2, 7.75, 8.5, Z)                                      # Einfüllöffnung
    m.q(4.75, 7.75, 7.5, 5.75, 11.5, 8.5, Z)                             # Henkel: hinten hoch,
    m.q(4.75, 11.5, 7.5, 10.25, 12.5, 8.5, Z)                            # oben quer,
    m.q(9.25, 8.5, 7.5, 10.25, 11.5, 8.5, Z)                             # vorn hinunter
    for i in range(6):                                                   # Tülle schräg nach oben
        x1, y1 = 11.25 + i * 0.6, 1.25 + i * 1.1
        m.q(x1, y1, 7.5, x1 + 1, y1 + 1.6, 8.5, Z)
    m.q(14.25, 7.25, 6.75, 15.75, 9.25, 9.25, Z)                         # Brause


@moebel("gartenzwerg", "klein")
def _(m):
    m.q(4.5, 0, 4.5, 11.5, 1, 11.5, "steinguss")                         # Sockel
    m.q(5.25, 1, 6.25, 7.5, 2.25, 10.25, "figur_dunkel")                 # Stiefel
    m.q(8.5, 1, 6.25, 10.75, 2.25, 10.25, "figur_dunkel")
    m.q(5.5, 2.25, 6.5, 10.5, 4.25, 9.75, "cord_rost")                   # Hose
    m.q(5, 4.25, 5.75, 11, 9, 10.25, "samt_blau")                        # Jacke
    m.q(4.9, 6, 5.65, 11.1, 6.75, 10.35, "figur_dunkel")                 # Gürtel
    m.q(7.4, 5.85, 10.35, 8.6, 6.9, 10.55, "gold")                       # Schnalle
    m.q(3.75, 5, 7.25, 5, 8.75, 8.75, "samt_blau").q(11, 5, 7.25, 12.25, 8.75, 8.75, "samt_blau")  # Arme
    m.q(3.75, 4, 7.25, 5, 5, 8.75, "haut").q(11, 4, 7.25, 12.25, 5, 8.75, "haut")  # Hände
    m.q(5.75, 9, 6.5, 10.25, 12.5, 9.75, "haut")                         # Gesicht
    m.q(5.5, 7, 9.75, 10.5, 10.75, 10.75, "weiss_stoff")                 # Bart
    m.q(6.5, 6.25, 10, 9.5, 7, 10.75, "weiss_stoff")
    m.q(7.5, 10.25, 9.75, 8.5, 11.25, 11, "bluete_rosa")                 # Nase
    m.q(6.5, 11, 9.75, 7.25, 11.75, 9.85, "figur_dunkel").q(8.75, 11, 9.75, 9.5, 11.75, 9.85, "figur_dunkel")
    m.q(5.25, 12.5, 6, 10.75, 13.5, 10, "lack_rot")                      # Mütze in Stufen
    m.q(6, 13.5, 6.5, 10, 14.5, 9.5, "lack_rot")
    m.q(6.75, 14.5, 7, 9.25, 15.25, 9, "lack_rot")
    m.q(7.5, 15.25, 7.25, 8.75, 16, 8.5, "lack_rot")


# ---- Naturtag: Dr. Tamsins Pokale für die ersten drei (seit 1.1) ------------------------------------
def pokal(m: Moebel, metall: str, h: float, deckel: bool):
    """Ein Pokal mit zwei Henkeln auf einem Holzsockel mit Messingschildchen; h ist die Oberkante des
    Kelchs in Pixeln, mit Deckel kommt noch eine Kugel obendrauf."""
    m.q(4.5, 0, 4.5, 11.5, 1.5, 11.5, "ahorn_dunkel")                    # Sockel in zwei Stufen
    m.q(5.25, 1.5, 5.25, 10.75, 3, 10.75, "ahorn_dunkel")
    m.q(6.25, 1.75, 10.75, 9.75, 2.75, 10.9, "messing")                  # Schildchen vorn
    kreis(m, 8, 8, 2, 3, 3.75, metall)                                   # Fuß
    m.q(7.4, 3.75, 7.4, 8.6, h - 6.5, 8.6, metall)                       # Stiel
    kreis(m, 8, 8, 1.5, h - 6.5, h - 5.75, metall)                       # Knoten
    kreis(m, 8, 8, 2, h - 5.75, h - 4.5, metall)                         # Kelch, unten schmal
    kreis(m, 8, 8, 3, h - 4.5, h - 0.75, metall)
    kreis(m, 8, 8, 3.25, h - 0.75, h, metall)                            # Rand
    for x1, x2, xi1, xi2 in ((3.75, 4.5, 4.5, 5), (11.5, 12.25, 11, 11.5)):  # Henkel
        m.q(x1, h - 4, 7.5, x2, h - 1.5, 8.5, metall)
        m.q(xi1, h - 2, 7.5, xi2, h - 1.25, 8.5, metall)
        m.q(xi1, h - 4, 7.5, xi2, h - 3.25, 8.5, metall)
    if deckel:
        kreis(m, 8, 8, 2.5, h, h + 0.75, metall)
        kugel(m, 8, h + 1.75, 8, 1, metall, schritt=0.5)


@moebel("pokal_gold", "klein")
def _(m):
    pokal(m, "gold", 13.5, True)


@moebel("pokal_silber", "klein")
def _(m):
    pokal(m, "silber", 12.5, False)


@moebel("pokal_bronze", "klein")
def _(m):
    pokal(m, "bronze", 11, False)


# ---- Zerlegen, Verdecken, Texturkoordinaten ----------------------------------------------------
ACHSE = {"east": (0, 1), "west": (0, -1), "up": (1, 1), "down": (1, -1), "south": (2, 1), "north": (2, -1)}
EPS = 1e-6


@dataclass
class Stueck:
    """Ein Quader nach dem Zerlegen: liegt in genau einer Zelle und je Seite in genau einer Kachel."""
    a: tuple[float, float, float]
    b: tuple[float, float, float]
    stoffe: dict[str, str | None]
    uv: tuple[float, float, float]
    seiten: dict[str, tuple[float, float, float, float]] = field(default_factory=dict)  # Java-UV in Kachelpixeln

    @property
    def flach(self) -> int | None:
        """Achse ohne Dicke (Ebene) oder None."""
        for i in range(3):
            if abs(self.b[i] - self.a[i]) < EPS:
                return i
        return None

    @property
    def deckend(self) -> bool:
        return self.flach is None and all(s is not None and not STOFFE[s].durchsichtig for s in self.stoffe.values())

    def mitte(self, i: int) -> float:
        return (self.a[i] + self.b[i]) / 2

    def zelle(self) -> tuple[int, int, int]:
        return tuple(math.floor(self.mitte(i) / 16) for i in range(3))

    def basis(self, stoff_name: str) -> tuple[float, float, float]:
        """Ursprung der Kachel, in der dieses Stück liegt (je Achse)."""
        T = STOFFE[stoff_name].T
        return tuple(self.uv[i] + math.floor((self.mitte(i) - self.uv[i]) / T + EPS) * T for i in range(3))


def _schnitte(lo: float, hi: float, ursprung: float, Ts: set[int]) -> list[float]:
    pts = set()
    for start, T in [(0.0, 16)] + [(ursprung, t) for t in Ts]:
        k = math.floor((lo - start) / T) + 1
        while start + k * T < hi - EPS:
            p = start + k * T
            if p > lo + EPS:
                pts.add(round(p, 6))
            k += 1
    return [lo] + sorted(pts) + [hi]


def zerlegen(q: Quader) -> list[Stueck]:
    Ts = {STOFFE[s].T for s in q.stoffe.values() if s}
    achsen = []
    for i in range(3):
        lo, hi = q.a[i], q.b[i]
        if hi - lo < EPS:
            achsen.append([(lo, lo)])
        else:
            pts = _schnitte(lo, hi, q.uv[i], Ts)
            achsen.append(list(zip(pts[:-1], pts[1:])))
    out = []
    for x1, x2 in achsen[0]:
        for y1, y2 in achsen[1]:
            for z1, z2 in achsen[2]:
                out.append(Stueck((x1, y1, z1), (x2, y2, z2), dict(q.stoffe), q.uv))
    return out


def kachel_uv(st: Stueck, seite: str, p: tuple[float, float, float], stoff_name: str) -> tuple[float, float]:
    """Kachelkoordinaten (u, v) eines Punkts auf einer Seite, wie Minecraft sie für Blockmodelle setzt."""
    T = STOFFE[stoff_name].T
    b = st.basis(stoff_name)
    ax, ay, az = p[0] - b[0], p[1] - b[1], p[2] - b[2]
    return {
        "north": (T - ax, T - ay), "south": (ax, T - ay), "east": (T - az, T - ay), "west": (az, T - ay),
        "up": (ax, az), "down": (ax, T - az),
    }[seite]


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


def verdeckt(st: Stueck, seite: str, deckende: list[Stueck]) -> bool:
    """Liegt direkt vor dieser Seite ein deckender Quader, der sie ganz abdeckt?"""
    i, richtung = ACHSE[seite]
    p = st.b[i] if richtung > 0 else st.a[i]
    andere = [k for k in range(3) if k != i]
    for o in deckende:
        if o is st:
            continue
        if richtung > 0 and not (o.a[i] <= p + EPS and o.b[i] > p + EPS):
            continue
        if richtung < 0 and not (o.b[i] >= p - EPS and o.a[i] < p - EPS):
            continue
        if all(o.a[k] <= st.a[k] + EPS and o.b[k] >= st.b[k] - EPS for k in andere):
            return True
    return False


def stuecke(m: Moebel) -> list[Stueck]:
    """Alle Stücke eines Möbels mit sichtbaren Seiten und ihren Java-UVs (Kachelpixel)."""
    alle = [st for q in m.quader for st in zerlegen(q)]
    deckende = [st for st in alle if st.deckend]
    for st in alle:
        flach = st.flach
        for seite in SEITEN:
            s = st.stoffe[seite]
            if s is None:
                continue
            i, _ = ACHSE[seite]
            if flach is not None and i != flach:
                continue                       # eine Ebene hat nur Vorder- und Rückseite
            if verdeckt(st, seite, deckende):
                continue
            o, pu, pv = _ecken(st.a, st.b, seite)
            u1, v1 = kachel_uv(st, seite, o, s)
            u2, _ = kachel_uv(st, seite, pu, s)
            _, v2 = kachel_uv(st, seite, pv, s)
            st.seiten[seite] = (u1, v1, u2, v2)
    return [st for st in alle if st.seiten]


def flackern(teile: list[Stueck]) -> list[str]:
    """Deckungsgleiche Seiten verschiedener Quader mit unterschiedlichem Bild flimmern im Spiel (Z-Fighting).

    Gleicher Stoff mit gleichem Kachelraster ist harmlos: Dann liegen dieselben Texel übereinander."""
    ebenen: dict[tuple[str, float], list[Stueck]] = {}
    for st in teile:
        for seite in st.seiten:
            i, richtung = ACHSE[seite]
            ebenen.setdefault((seite, round(st.b[i] if richtung > 0 else st.a[i], 4)), []).append(st)
    out = []
    for (seite, ebene), liste in ebenen.items():
        i, _ = ACHSE[seite]
        j, k = (n for n in range(3) if n != i)
        for n, s1 in enumerate(liste):
            for s2 in liste[n + 1:]:
                lo_j, hi_j = max(s1.a[j], s2.a[j]), min(s1.b[j], s2.b[j])
                lo_k, hi_k = max(s1.a[k], s2.a[k]), min(s1.b[k], s2.b[k])
                if hi_j - lo_j < EPS or hi_k - lo_k < EPS:
                    continue
                p = [0.0, 0.0, 0.0]
                p[i], p[j], p[k] = ebene, (lo_j + hi_j) / 2, (lo_k + hi_k) / 2
                a, b = s1.stoffe[seite], s2.stoffe[seite]
                if a == b:
                    ua, ub = kachel_uv(s1, seite, p, a), kachel_uv(s2, seite, p, b)
                    if abs(ua[0] - ub[0]) < EPS and abs(ua[1] - ub[1]) < EPS:
                        continue
                ecke = [0.0, 0.0, 0.0]
                ecke[i], ecke[j], ecke[k] = ebene, lo_j, lo_k
                out.append(f"Seite {seite} bei {tuple(r4(v) for v in ecke)}: {a} und {b} liegen aufeinander")
    return out


def zellen(m: Moebel, teile: list[Stueck]) -> list[tuple[int, int, int]]:
    return sorted({st.zelle() for st in teile}, key=lambda z: (z[1], z[2], z[0]))


def grenzen(teile: list[Stueck]) -> tuple[list[float], list[float]]:
    lo = [min(st.a[i] for st in teile) for i in range(3)]
    hi = [max(st.b[i] for st in teile) for i in range(3)]
    return lo, hi


def variante(stoff_name: str | None, an: bool) -> str | None:
    if stoff_name is None or an:
        return stoff_name
    return STOFFE[stoff_name].aus or stoff_name


def ist_lampe(m: Moebel) -> bool:
    return m.licht is not None


# ---- Drehen (für Bedrock eingebacken) ----------------------------------------------------------
SEITE_DREHT = {"south": "west", "west": "north", "north": "east", "east": "south", "up": "up", "down": "down"}


def drehe_punkt(p, r: int):
    x, y, z = p
    for _ in range(r % 4):
        x, z = 16 - z, x
    return (x, y, z)


def drehe_zelle(zl, r: int):
    dx, dy, dz = zl
    for _ in range(r % 4):
        dx, dz = -dz, dx
    return (dx, dy, dz)


def drehe_seite(seite: str, r: int) -> str:
    for _ in range(r % 4):
        seite = SEITE_DREHT[seite]
    return seite


# ---- Java ---------------------------------------------------------------------------------------
def r4(v: float) -> float:
    v = round(v, 4)
    return int(v) if v == int(v) else v


def java_modell(m: Moebel, teile: list[Stueck], an=True, verschiebung=(0.0, 0.0, 0.0), display=None) -> dict:
    texturen: dict[str, int] = {}
    elemente = []
    for st in teile:
        faces = {}
        leuchtet = False
        for seite, (u1, v1, u2, v2) in st.seiten.items():
            s = variante(st.stoffe[seite], an)
            T = STOFFE[s].T
            idx = texturen.setdefault(s, len(texturen))
            faces[seite] = {"uv": [r4(u1 * 16 / T), r4(v1 * 16 / T), r4(u2 * 16 / T), r4(v2 * 16 / T)],
                            "texture": f"#{idx}"}
            leuchtet |= an and STOFFE[st.stoffe[seite]].leuchtet
        el = {"from": [r4(st.a[i] + verschiebung[i]) for i in range(3)],
              "to": [r4(st.b[i] + verschiebung[i]) for i in range(3)], "faces": faces}
        for i in range(3):
            assert -16 <= el["from"][i] <= 32 and -16 <= el["to"][i] <= 32, (m.id, el)
        if leuchtet:
            el["light_emission"] = 15
        elemente.append(el)
    tex = {str(i): f"{NS}:item/moebel/{s}" for s, i in texturen.items()}
    tex["particle"] = tex["0"]
    out = {"textures": tex, "elements": elemente}
    if display:
        out["display"] = display
    return out


def ansicht(winkel_y: float, winkel_x: float = 30.0) -> np.ndarray:
    """Drehung wie bei Minecrafts Anzeige (erst um y, dann um x), für Größe und Vorschau."""
    ty, tx = math.radians(winkel_y), math.radians(winkel_x)
    ry = np.array([[math.cos(ty), 0, math.sin(ty)], [0, 1, 0], [-math.sin(ty), 0, math.cos(ty)]])
    rx = np.array([[1, 0, 0], [0, math.cos(tx), -math.sin(tx)], [0, math.sin(tx), math.cos(tx)]])
    return rx @ ry


def anzeige(lo, hi) -> dict:
    """Anzeige im Inventar, in der Hand, am Boden und im Rahmen (Modell ist mittig gesetzt)."""
    groesse = max(hi[i] - lo[i] for i in range(3))
    ecken = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])])
    ecken = ecken - (np.array(lo) + np.array(hi)) / 2
    proj = (ansicht(45) @ ecken.T).T
    breite = max(proj[:, 0].max() - proj[:, 0].min(), proj[:, 1].max() - proj[:, 1].min())
    gui = min(1.25, 14.5 / breite)
    f = min(1.5, 16.0 / groesse)
    s = lambda k: [r4(k)] * 3
    return {
        "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": s(gui)},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": s(0.3 * f)},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": s(0.55 * f)},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": s(0.375 * f)},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": s(0.375 * f)},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": s(0.42 * f)},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": s(0.42 * f)},
        "head": {"rotation": [0, 0, 0], "translation": [0, 10, 0], "scale": s(0.6 * f)},
    }


def item_definition(welt: str, inventar: str) -> dict:
    """Im Display-Wesen (Kontext none) das Modell am Ankerblock, sonst das mittige Inventarmodell."""
    return {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                      "cases": [{"when": "none", "model": {"type": "minecraft:model", "model": welt}}],
                      "fallback": {"type": "minecraft:model", "model": inventar}}}


def leeren(d: Path):
    if d.exists():
        shutil.rmtree(d)
    d.mkdir(parents=True)


def schreibe_json(pfad: Path, obj, kompakt=False):
    pfad.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(obj, ensure_ascii=False, separators=(",", ":")) if kompakt else \
        json.dumps(obj, ensure_ascii=False, indent=2)
    pfad.write_text(text + "\n", "utf-8")


def write_java(assets: Path, daten: dict[str, list[Stueck]]):
    tex_dir = assets / NS / "textures" / "item" / "moebel"
    mod_dir = assets / NS / "models" / "moebel"
    def_dir = assets / NS / "items" / "moebel"
    for d in (tex_dir, mod_dir, def_dir):
        leeren(d)
    benutzt = set()
    for mid, teile in daten.items():
        m = MOEBEL[mid]
        lo, hi = grenzen(teile)
        mitte = [(lo[i] + hi[i]) / 2 for i in range(3)]
        versatz = tuple(8 - mitte[i] for i in range(3))
        for an in ((True, False) if ist_lampe(m) else (True,)):
            name = mid if an else f"{mid}_aus"
            welt = java_modell(m, teile, an)
            schreibe_json(mod_dir / f"{name}.json", welt, kompakt=True)
            benutzt |= {t.rsplit("/", 1)[1] for k, t in welt["textures"].items()}
            if an:
                inv = java_modell(m, teile, an, versatz, anzeige(lo, hi))
                schreibe_json(mod_dir / f"{mid}_inv.json", inv, kompakt=True)
            schreibe_json(def_dir / f"{name}.json",
                          item_definition(f"{NS}:moebel/{name}", f"{NS}:moebel/{mid}_inv"))
    for s in sorted(benutzt):
        Image.fromarray(STOFFE[s].bild, "RGBA").save(tex_dir / f"{s}.png")
    return benutzt


# ---- Bedrock ------------------------------------------------------------------------------------
@dataclass
class Atlas:
    breite: int
    hoehe: int
    platz: dict[tuple[str, bool], tuple[int, int]]   # (Stoff, gedreht) → linke obere Ecke

    def bild(self, an: bool) -> Image.Image:
        img = np.zeros((self.hoehe, self.breite, 4), dtype=np.uint8)
        for (s, gedreht), (x, y) in self.platz.items():
            kachel = STOFFE[variante(s, an)].bild
            if gedreht:
                kachel = np.transpose(kachel[::-1], (1, 0, 2))
            T = kachel.shape[0]
            img[y:y + T, x:x + T] = kachel
        return Image.fromarray(img, "RGBA")


def packe(kacheln: list[tuple[str, bool]]) -> Atlas:
    """Kacheln (16 oder 32 Pixel) in ein Bild mit Zweierpotenz-Maßen legen."""
    kacheln = sorted(set(kacheln), key=lambda k: (-STOFFE[k[0]].T, k[0], k[1]))
    flaeche = sum(STOFFE[s].T ** 2 for s, _ in kacheln)
    breite = 16
    while breite * breite < flaeche or breite < max(STOFFE[s].T for s, _ in kacheln):
        breite *= 2
    while True:
        platz, x, y, zeile = {}, 0, 0, 0
        for s, g in kacheln:
            T = STOFFE[s].T
            if x + T > breite:
                x, y, zeile = 0, y + zeile, 0
            platz[(s, g)] = (x, y)
            x += T
            zeile = max(zeile, T)
        hoehe = 16
        while hoehe < y + zeile:
            hoehe *= 2
        if hoehe <= breite * 2:
            return Atlas(breite, hoehe, platz)
        breite *= 2


def bedrock_flaechen(m: Moebel, teile: list[Stueck], r: int):
    """Alle sichtbaren Seiten in Drehung r: (Zelle, Stück-Ecken, Seite, Stoff, uv, uv_size, gedreht)."""
    out = []
    for st in teile:
        pa, pb = drehe_punkt(st.a, r), drehe_punkt(st.b, r)
        a = tuple(min(pa[i], pb[i]) for i in range(3))
        b = tuple(max(pa[i], pb[i]) for i in range(3))
        zelle = tuple(math.floor((a[i] + b[i]) / 2 / 16) for i in range(3))
        for seite in st.seiten:
            s = st.stoffe[seite]
            T = STOFFE[s].T
            neu = drehe_seite(seite, r)
            o, pu, pv = _ecken(a, b, neu)
            zurueck = lambda p: drehe_punkt(p, 4 - r)
            u0, v0 = kachel_uv(st, seite, zurueck(o), s)
            u1, v1 = kachel_uv(st, seite, zurueck(pu), s)
            u2, v2 = kachel_uv(st, seite, zurueck(pv), s)
            if abs(v1 - v0) < EPS and abs(u2 - u0) < EPS:
                uv, groesse, gedreht = [u0, v0], [u1 - u0, v2 - v0], False
            elif abs(u1 - u0) < EPS and abs(v2 - v0) < EPS:
                uv, groesse, gedreht = [T - v0, u0], [v0 - v1, u2 - u0], True
            else:
                raise AssertionError((m.id, seite, r))
            if neu in ("up", "down"):  # Bedrock dreht Ober- und Unterseiten gegenüber Java um 180°
                uv = [uv[0] + groesse[0], uv[1] + groesse[1]]
                groesse = [-groesse[0], -groesse[1]]
            out.append((zelle, a, b, neu, s, uv, groesse, gedreht))
    return out


def geo_id(mid: str, i: int, r: int) -> str:
    return f"geometry.{NS}.moebel.{mid}.z{i}.d{r}"


def bedrock_geometrie(m: Moebel, teile: list[Stueck]) -> tuple[dict, Atlas]:
    zl = zellen(m, teile)
    alle = {r: bedrock_flaechen(m, teile, r) for r in range(4)}
    atlas = packe([(f[4], f[7]) for r in range(4) for f in alle[r]])
    geos = []
    for r in range(4):
        for i, z0 in enumerate(zl):
            ziel = drehe_zelle(z0, r)
            wuerfel: dict[tuple, dict] = {}
            for zelle, a, b, seite, s, uv, groesse, gedreht in alle[r]:
                if zelle != ziel:
                    continue
                lx1, ly1, lz1 = (a[k] - 16 * zelle[k] for k in range(3))
                lx2, ly2, lz2 = (b[k] - 16 * zelle[k] for k in range(3))
                key = (a, b)
                w = wuerfel.setdefault(key, {"origin": [r4(8 - lx2), r4(ly1), r4(lz1 - 8)],
                                             "size": [r4(lx2 - lx1), r4(ly2 - ly1), r4(lz2 - lz1)], "uv": {}})
                ax, ay = atlas.platz[(s, gedreht)]
                w["uv"][seite] = {"uv": [r4(ax + uv[0]), r4(ay + uv[1])], "uv_size": [r4(groesse[0]), r4(groesse[1])]}
            geos.append({
                "description": {"identifier": geo_id(m.id, i, r), "texture_width": atlas.breite,
                                "texture_height": atlas.hoehe, "visible_bounds_width": 2,
                                "visible_bounds_height": 2, "visible_bounds_offset": [0, 0.5, 0]},
                "bones": [{"name": "moebel", "pivot": [0, 0, 0], "cubes": list(wuerfel.values())}],
            })
    return {"format_version": "1.12.0", "minecraft:geometry": geos}, atlas


# ---- Träger: seltene Notenblock- und Sensor-Zustände ----------------------------------------------
# Nur Instrumente, die im Spiel fast nie vorkommen: Mob-Köpfe auf dem Notenblock, die Trompeten auf
# Kupfer und (seit 1.0) Notenblöcke auf Smaragd-, Packeis-, Seelensand-, Knochen- und Goldblöcken.
# Die Zustände gehen nur als Ansicht an Bedrock-Spieler, in der Welt stehen sie nie. Geyser warnt bei
# mehr als 16 Werten je Eigenschaft: deshalb nur die Noten 0–15 und höchstens 16 Instrumente. Neue
# Instrumente nur hinten anhängen, dann behalten alle Möbel ihre bisherigen Zustände.
#
# Seit 1.1 reichen die 512 Notenblock-Zustände nicht mehr. Dahinter kommen Zustände des kalibrierten
# Sculk-Sensors, die es im Spiel nie gibt: Eine Stärke (power) über 0 hat ein Sensor nur, solange er
# ausgelöst ist (Phase active). Beim Abklingen (cooldown) und in Ruhe (inactive) ist sie immer 0.
# Das sind noch einmal 240 Zustände, jede Eigenschaft hat höchstens 15 Werte.
TRAEGER_BLOCK = "minecraft:note_block"
INSTRUMENTE = ["custom_head", "dragon", "piglin", "wither_skeleton", "creeper", "skeleton", "zombie",
               "trumpet_weathered", "trumpet_oxidized", "trumpet_exposed", "trumpet",
               "bit", "chime", "cow_bell", "xylophone", "bell"]
assert len(INSTRUMENTE) <= 16
SENSOR_BLOCK = "minecraft:calibrated_sculk_sensor"
# Name des Bedrock-Blocks je Träger (der Notenblock behält seinen Namen von 1.0)
TRAEGER_NAMEN = {TRAEGER_BLOCK: f"{NS}_moebel", SENSOR_BLOCK: f"{NS}_moebel_sensor"}


def traeger_vorrat() -> list[tuple[str, str]]:
    """(Block, Zustand) in fester Reihenfolge: Neues nur hinten anhängen, dann bleibt alles Alte gleich."""
    noten = [(TRAEGER_BLOCK, f"instrument={inst},note={note},powered={an}") for inst in INSTRUMENTE
             for an in ("true", "false") for note in range(16)]
    sensor = [(SENSOR_BLOCK, f"facing={f},power={st},sculk_sensor_phase={ph},waterlogged={w}")
              for ph in ("inactive", "cooldown") for w in ("false", "true")
              for f in ("north", "east", "south", "west") for st in range(1, 16)]
    return noten + sensor


def zellen_info(m: Moebel, teile: list[Stueck]) -> list[dict]:
    """Je Zelle: fest (Barriere), Lichtstufe, Umriss in Pixeln (Drehung 0), ändert sich beim Schalten."""
    out = []
    licht_zelle = m.licht[0] if m.licht else None
    for zl in zellen(m, teile):
        drin = [st for st in teile if st.zelle() == zl]
        lo = [min(st.a[i] for st in drin) - 16 * zl[i] for i in range(3)]
        hi = [max(st.b[i] for st in drin) - 16 * zl[i] for i in range(3)]
        fest = m.typ == "boden" and zl not in m.luftig and zl != licht_zelle
        leuchtet = any(STOFFE[s].leuchtet for st in drin for s in st.stoffe.values() if s)
        out.append({"pos": list(zl), "fest": fest, "box": [r4(v) for v in lo + hi],
                    "licht": m.licht[1] if zl == licht_zelle else 0,
                    "schaltet": ist_lampe(m) and (leuchtet or zl == licht_zelle)})
    return out


def katalog() -> dict:
    return yaml.safe_load((RES / "moebel.yml").read_text("utf-8"))


def pruefen(kat: dict):
    """Katalog und Modelle müssen zusammenpassen; Regeln, auf die sich das Plugin verlässt."""
    fehler = []
    ids = set(kat["moebel"])
    if ids != set(MOEBEL):
        fehler.append(f"moebel.yml und Modelle passen nicht: {sorted(ids ^ set(MOEBEL))}")
    nummern = [v["nr"] for v in kat["moebel"].values()]
    if len(set(nummern)) != len(nummern):
        fehler.append("doppelte Katalognummern")
    for mid, m in MOEBEL.items():
        teile = stuecke(m)
        zl = zellen(m, teile)
        if (0, 0, 0) not in zl:
            fehler.append(f"{mid}: der Ankerblock ist leer")
        if m.typ in ("klein", "decke") and zl != [(0, 0, 0)]:
            fehler.append(f"{mid}: {m.typ} braucht genau eine Zelle")
        if m.typ == "teppich" and any(z[1] != 0 for z in zl):
            fehler.append(f"{mid}: Teppiche liegen flach")
        if m.typ in ("boden", "teppich", "klein") and min(st.a[1] for st in teile) != 0:
            fehler.append(f"{mid}: steht nicht auf dem Boden")
        if m.typ == "decke" and max(st.b[1] for st in teile) != 16:
            fehler.append(f"{mid}: hängt nicht an der Decke")
        if m.typ == "wand" and min(st.a[2] for st in teile) != 0:
            fehler.append(f"{mid}: hängt nicht an der Wand")
        if m.licht and tuple(m.licht[0]) not in zl:
            fehler.append(f"{mid}: Lichtzelle gehört nicht zum Möbel")
        for a in m.ablage:
            if a not in zl:
                fehler.append(f"{mid}: Ablage {a} gehört nicht zum Möbel")
            elif max(st.b[1] for st in teile if st.zelle() == a) != 16 * (a[1] + 1):
                fehler.append(f"{mid}: Ablage {a} ist nicht oben bündig")
        for z in zl:
            if any(abs(z[i]) > 1 for i in range(3)):
                fehler.append(f"{mid}: Zelle {z} zu weit vom Anker")
        fehler += [f"{mid}: {f}" for f in flackern(teile)]
    if fehler:
        raise SystemExit("Möbel fehlerhaft:\n  " + "\n  ".join(fehler))


def build_daten():
    """Modelle zerlegen, Träger verteilen. Liefert (Stücke je Möbel, Plugin-Daten, Geyser-Zuordnung)."""
    kat = katalog()
    pruefen(kat)
    reihenfolge = sorted(MOEBEL, key=lambda k: kat["moebel"][k]["nr"])
    vorrat = iter(traeger_vorrat())
    daten = {mid: stuecke(MOEBEL[mid]) for mid in reihenfolge}
    plugin = {"format": 1, "traeger": list(TRAEGER_NAMEN), "moebel": {}}
    overrides: dict[str, dict] = {b: {} for b in TRAEGER_NAMEN}
    for mid in reihenfolge:
        m, teile = MOEBEL[mid], daten[mid]
        name = kat["moebel"][mid]["name"]
        info = zellen_info(m, teile)
        lampe = ist_lampe(m)
        durchsichtig = any(STOFFE[s].durchsichtig for st in teile for s in
                           (st.stoffe[k] for k in st.seiten))
        for i, z in enumerate(info):
            z["traeger"], z["traeger_aus"] = [], []
            for r in range(4):
                for an in ((True, False) if z["schaltet"] else (True,)):
                    try:
                        block, zustand = next(vorrat)
                    except StopIteration:
                        raise SystemExit("Zu wenige Träger-Zustände für alle Möbel (siehe traeger_vorrat)")
                    (z["traeger"] if an else z["traeger_aus"]).append(f"{block}[{zustand}]")
                    tex = f"{NS}_moebel_{mid}" + ("" if an or not lampe else "_aus")
                    komp = {
                        "geometry": geo_id(mid, i, r),
                        "material_instances": {"*": {"texture": tex,
                                                     "render_method": "alpha_test" if durchsichtig else "opaque"}},
                        "selection_box": {"origin": [-8, 0, -8], "size": [0, 0, 0]},
                        "collision_box": {"origin": [-8, 0, -8], "size": [16, 16, 16] if z["fest"] else [0, 0, 0]},
                        "light_dampening": 0,
                        "display_name": name,
                    }
                    if an and z["licht"]:
                        komp["light_emission"] = z["licht"]
                    overrides[block][zustand] = komp
            if not z["schaltet"]:
                z["traeger_aus"] = list(z["traeger"])
            del z["schaltet"]
        plugin["moebel"][mid] = {
            "typ": m.typ,
            "modell": f"{NS}:moebel/{mid}",
            "modell_aus": f"{NS}:moebel/{mid}_aus" if lampe else f"{NS}:moebel/{mid}",
            "zellen": info,
            "sitze": [[r4(v) for v in s] for s in m.sitze],
            "ablage": [list(a) for a in m.ablage],
            "licht": m.licht[1] if m.licht else 0,
        }
    bloecke = {}
    for block, zustaende in overrides.items():
        if not zustaende:
            continue
        erster = next(iter(zustaende.values()))
        bloecke[block] = {"name": TRAEGER_NAMEN[block], "included_in_creative_inventory": False,
                          "only_override_states": True, **erster, "state_overrides": zustaende}
    geyser = {"format_version": 1, "blocks": bloecke}
    return daten, plugin, geyser


def anzahl_zustaende(geyser: dict) -> int:
    return sum(len(b["state_overrides"]) for b in geyser["blocks"].values())


def write_bedrock(out: Path, daten: dict[str, list[Stueck]], weitere: dict[str, dict] | None = None) -> int:
    """Geometrien und Texturen der Möbel. weitere: zusätzliche Einträge für terrain_texture.json
    (die Tapeten aus tools/pack/tapeten.py), denn die Datei gibt es nur einmal."""
    geo_dir = out / "models" / "blocks" / NS / "moebel"
    tex_dir = out / "textures" / "blocks" / NS / "moebel"
    leeren(geo_dir)
    leeren(tex_dir)
    terrain = {}
    for mid, teile in daten.items():
        m = MOEBEL[mid]
        geo, atlas = bedrock_geometrie(m, teile)
        schreibe_json(geo_dir / f"{mid}.geo.json", geo, kompakt=True)
        for an in ((True, False) if ist_lampe(m) else (True,)):
            name = mid if an else f"{mid}_aus"
            atlas.bild(an).save(tex_dir / f"{name}.png")
            terrain[f"{NS}_moebel_{name}"] = {"textures": f"textures/blocks/{NS}/moebel/{name}"}
    anzahl = len(terrain)
    terrain.update(weitere or {})
    schreibe_json(out / "textures" / "terrain_texture.json", {
        "resource_pack_name": NS, "texture_name": "atlas.terrain", "padding": 8, "num_mip_levels": 4,
        "texture_data": terrain})
    return anzahl


# So viele Möbel passen auf einen Stapel (wie in PfotenhainPlugin.ladeMoebel); der Feuerstein darunter hat 64
STAPEL = 16


def geyser_items(kat: dict) -> list[dict]:
    """Einträge für pfotenhain_items.json (Format 2): die Möbel als Gegenstände."""
    out = []
    for mid in sorted(MOEBEL):
        out.append({"type": "definition", "model": f"{NS}:moebel/{mid}", "bedrock_identifier": f"{NS}:moebel_{mid}",
                    "display_name": kat["moebel"][mid]["name"],
                    "bedrock_options": {"icon": f"{NS}.moebel_{mid}", "allow_offhand": True,
                                        "display_handheld": False},
                    "components": {"minecraft:max_stack_size": STAPEL}})
    return out


# ---- Zeichnen: Vorschau und Bedrock-Symbole -----------------------------------------------------
LICHT_SEITE = {"up": 1.0, "down": 0.55, "north": 0.8, "south": 0.8, "east": 0.64, "west": 0.64}
NORMALE = {"east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0), "south": (0, 0, 1),
           "north": (0, 0, -1)}


def flaechen_java(teile: list[Stueck], an=True) -> list:
    """Sichtbare Seiten: (Seite, Ecken, Bild, (u1, v1, u2, v2), leuchtet)."""
    out = []
    for st in teile:
        for seite, uv in st.seiten.items():
            bild = STOFFE[variante(st.stoffe[seite], an)].bild
            out.append((seite, _ecken(st.a, st.b, seite), bild, uv, an and STOFFE[st.stoffe[seite]].leuchtet))
    return out


def zeichne_flaechen(flaechen: list, lo, hi, groesse: int, winkel_y=-45.0, winkel_x=30.0, fein=4,
                     rand=0.06, drehung=0) -> Image.Image:
    """Orthografisch mit z-Puffer, wie im Inventar: Vorderseite links, Oberseite sichtbar."""
    R = ansicht(winkel_y, winkel_x)
    W = groesse * fein
    ecken = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])])
    proj = (R @ ecken.T).T
    sx, sy = proj[:, 0], -proj[:, 1]
    k = W * (1 - 2 * rand) / max(sx.max() - sx.min(), sy.max() - sy.min())
    ox = W / 2 - k * (sx.max() + sx.min()) / 2
    oy = W / 2 - k * (sy.max() + sy.min()) / 2
    farbe = np.zeros((W, W, 3), dtype=float)
    alpha = np.zeros((W, W), dtype=bool)
    tiefe = np.full((W, W), -1e9)
    for seite, (o, pu, pv), bild, (u1, v1, u2, v2), leuchtet in flaechen:
        if (R @ np.array(NORMALE[seite]))[2] <= 1e-6:
            continue                                  # zeigt vom Betrachter weg
        bh, bw = bild.shape[0], bild.shape[1]
        o, pu, pv = (np.array(p, dtype=float) for p in (o, pu, pv))
        q0, q1, q2 = R @ o, R @ pu, R @ pv
        s0 = np.array([ox + k * q0[0], oy - k * q0[1]])
        e1 = np.array([k * (q1[0] - q0[0]), -k * (q1[1] - q0[1])])
        e2 = np.array([k * (q2[0] - q0[0]), -k * (q2[1] - q0[1])])
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        pts = np.array([s0, s0 + e1, s0 + e2, s0 + e1 + e2])
        x0, x1 = max(int(math.floor(pts[:, 0].min())), 0), min(int(math.ceil(pts[:, 0].max())), W)
        y0, y1 = max(int(math.floor(pts[:, 1].min())), 0), min(int(math.ceil(pts[:, 1].max())), W)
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
        # Texelmitte: bei absteigender Richtung (negative Größe) das Pixel links/oberhalb der Kante
        uu, vv = u1 + s * (u2 - u1), v1 + t * (v2 - v1)
        u = np.clip(np.floor(uu - 1e-7 * np.sign(u2 - u1)), 0, bw - 1).astype(int)
        v = np.clip(np.floor(vv - 1e-7 * np.sign(v2 - v1)), 0, bh - 1).astype(int)
        texel = bild[v, u]
        drin &= texel[:, :, 3] >= 128
        ausschnitt = tiefe[y0:y1, x0:x1]
        vorne = drin & (d > ausschnitt)
        ausschnitt[vorne] = d[vorne]
        licht = 1.08 if leuchtet else LICHT_SEITE[drehe_seite(seite, drehung)]
        farbe[y0:y1, x0:x1][vorne] = texel[:, :, :3][vorne] * licht
        alpha[y0:y1, x0:x1] |= vorne
    rgba = np.zeros((W, W, 4), dtype=np.uint8)
    rgba[:, :, :3] = np.clip(farbe, 0, 255).astype(np.uint8)
    rgba[:, :, 3] = alpha * 255
    img = Image.fromarray(rgba, "RGBA")
    return img.resize((groesse, groesse), Image.Resampling.LANCZOS) if fein > 1 else img


def zeichne(teile: list[Stueck], groesse: int, an=True, winkel_y=-45.0, winkel_x=30.0, fein=4,
            rand=0.06) -> Image.Image:
    lo, hi = grenzen(teile)
    return zeichne_flaechen(flaechen_java(teile, an), lo, hi, groesse, winkel_y, winkel_x, fein, rand)


def flaechen_bedrock(m: Moebel, teile: list[Stueck], r: int, an=True) -> tuple[list, list, list]:
    """Die Bedrock-Geometrie einer Drehung zurück in Weltkoordinaten (für die Selbstprüfung)."""
    geo, atlas = bedrock_geometrie(m, teile)
    bild = np.asarray(atlas.bild(an))
    zl = zellen(m, teile)
    out, lo, hi = [], [1e9] * 3, [-1e9] * 3
    for g in geo["minecraft:geometry"]:
        ident = g["description"]["identifier"]
        i, rr = (int(t[1:]) for t in ident.split(".")[-2:])
        if rr != r:
            continue
        zelle = drehe_zelle(zl[i], r)
        for w in g["bones"][0]["cubes"]:
            (ox, oy, oz), (sx, sy, sz) = w["origin"], w["size"]
            x2 = 8 - ox
            a = (x2 - sx + 16 * zelle[0], oy + 16 * zelle[1], oz + 8 + 16 * zelle[2])
            b = (x2 + 16 * zelle[0], oy + sy + 16 * zelle[1], oz + 8 + sz + 16 * zelle[2])
            for k in range(3):
                lo[k], hi[k] = min(lo[k], a[k]), max(hi[k], b[k])
            for seite, f in w["uv"].items():
                (u, v), (du, dv) = f["uv"], f["uv_size"]
                if seite in ("up", "down"):           # Bedrock-Drehung um 180° wieder aufheben
                    u, v, du, dv = u + du, v + dv, -du, -dv
                out.append((seite, _ecken(a, b, seite), bild, (u, v, u + du, v + dv), False))
    return out, lo, hi


def selbstpruefung(mids=None, groesse=96) -> list[str]:
    """Zeichnet die Bedrock-Geometrie jeder Drehung und vergleicht sie mit dem gedrehten Java-Modell."""
    probleme = []
    for mid in (mids or MOEBEL):
        m = MOEBEL[mid]
        teile = stuecke(m)
        for r in range(4):
            fl, lo, hi = flaechen_bedrock(m, teile, r)
            bed = np.asarray(zeichne_flaechen(fl, lo, hi, groesse, fein=1)).astype(int)
            lo_j, hi_j = grenzen(teile)
            java = [f[:4] + (False,) for f in flaechen_java(teile)]
            ref = np.asarray(zeichne_flaechen(java, lo_j, hi_j, groesse, winkel_y=-45 - 90 * r, fein=1,
                                              drehung=r)).astype(int)
            anders = (np.abs(bed - ref).max(axis=2) > 8).mean()
            if anders > 0.004:
                probleme.append(f"{mid} Drehung {r}: {anders:.1%} der Pixel weichen ab")
    return probleme


def symbol(teile: list[Stueck], groesse=64) -> Image.Image:
    """Bedrock-Symbol: gezeichnetes Möbel mit dunkler Kontur, damit es auf jedem Hintergrund lesbar ist."""
    img = zeichne(teile, groesse, rand=0.08)
    a = np.asarray(img)[:, :, 3].astype(float) / 255
    kontur = np.zeros_like(a)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        kontur = np.maximum(kontur, np.roll(np.roll(a, dx, axis=1), dy, axis=0))
    unter = np.zeros((groesse, groesse, 4), dtype=np.uint8)
    unter[:, :, :3] = (42, 28, 34)
    unter[:, :, 3] = (np.clip(kontur - a, 0, 1) * 200).astype(np.uint8)
    out = Image.fromarray(unter, "RGBA")
    out.alpha_composite(img)
    return out


def vorschau(daten: dict[str, list[Stueck]], kat: dict, out: Path, zelle=150):
    """Übersichtsbild aller Möbel, nach Sets geordnet (docs/bilder/moebel.png)."""
    from PIL import ImageFont
    from .schrift import FONT_FILE
    font = ImageFont.truetype(str(FONT_FILE), 14)
    kopf = ImageFont.truetype(str(FONT_FILE), 19)
    klein = ImageFont.truetype(str(FONT_FILE), 12)
    spalten = 6
    zeilen_liste = []
    for set_id, set_info in kat["sets"].items():
        ids = sorted((k for k, v in kat["moebel"].items() if v["set"] == set_id), key=lambda k: kat["moebel"][k]["nr"])
        if not ids:
            continue
        zeilen_liste.append(("titel", set_info))
        for i in range(0, len(ids), spalten):
            zeilen_liste.append(("moebel", ids[i:i + spalten]))
    hoehe = sum(44 if z[0] == "titel" else zelle + 30 for z in zeilen_liste) + 24
    breite = spalten * zelle + 24
    img = Image.new("RGBA", (breite, hoehe), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    y = 12
    for art, wert in zeilen_liste:
        if art == "titel":
            d.text((16, y + 10), wert["name"], font=kopf, fill=(122, 82, 54, 255))
            w = d.textlength(wert["name"], font=kopf)
            d.text((28 + w, y + 15), wert["text"], font=klein, fill=(150, 120, 92, 255))
            y += 44
            continue
        for i, mid in enumerate(wert):
            x = 12 + i * zelle
            d.rounded_rectangle((x + 5, y, x + zelle - 5, y + zelle + 24), radius=14, fill=(244, 234, 212, 255))
            bild = zeichne(daten[mid], zelle - 22, fein=3)
            img.alpha_composite(bild, (x + 11, y + 4))
            name = kat["moebel"][mid]["name"]
            w = d.textlength(name, font=font)
            d.text((x + (zelle - w) / 2, y + zelle - 8), name, font=font, fill=(90, 62, 40, 255))
        y += zelle + 30
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


# ---- Ablauf -----------------------------------------------------------------------------------
@dataclass
class Ergebnis:
    daten: dict[str, list[Stueck]]
    symbole: dict[str, Image.Image]
    geyser_items: list[dict]
    zustaende: int


def build(assets: Path, dist: Path) -> Ergebnis:
    """Wird von tools.pack.build aufgerufen (vor items.build, das die Gegenstands-Zuordnung schreibt)."""
    kat = katalog()
    daten, plugin, geyser = build_daten()
    write_java(assets, daten)
    schreibe_json(RES / "moebel-modelle.json", plugin)
    for ziel in (dist / "geyser" / "pfotenhain_moebel.json", RES / "geyser" / "pfotenhain_moebel.json"):
        schreibe_json(ziel, geyser)
    symbole = {f"moebel_{mid}": symbol(teile) for mid, teile in daten.items()}
    vorschau(daten, kat, ROOT / "docs" / "bilder" / "moebel.png")
    return Ergebnis(daten, symbole, geyser_items(kat), anzahl_zustaende(geyser))


def main():
    kat = katalog()
    daten, _, geyser = build_daten()
    vorschau(daten, kat, ROOT / "docs" / "bilder" / "moebel.png")
    print(f"{len(daten)} Möbel, {anzahl_zustaende(geyser)} Bedrock-Zustände von {len(traeger_vorrat())}, "
          f"Vorschau: docs/bilder/moebel.png")


if __name__ == "__main__":
    main()
