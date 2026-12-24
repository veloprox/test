"""Porträts der Nachbarn für Sashas Atelier: ein gemaltes Brustbild pro Nachbar, 128 × 128 Pixel groß
(so groß wie ein Kartenbild), mit Holzrahmen, Namensschild und Sashas Signatur.

    python -m tools.pack.portraets   -> plugin/src/main/resources/portraets/<id>.png
                                        und docs/bilder/portraets.png (Übersicht)

Die Bilder entstehen aus den Skins der Nachbarn (tools/pack/bewohner_skins.py): Kopf und Oberkörper von
vorn, davor ein Hintergrund in der Farbe des Nachbarn mit Pinselstrichen. Das Plugin malt sie auf eine
Karte (Atelier, Version 0.9), die man in einen Rahmen an die Wand hängt.
"""
from __future__ import annotations

import colorsys
import zlib
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageDraw, ImageFont

from . import bewohner_skins
from .skins import view

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "plugin" / "src" / "main" / "resources"
OUT = RES / "portraets"
UEBERSICHT = ROOT / "docs" / "bilder" / "portraets.png"

N = 128                  # Kartenbild
RAHMEN = 7               # Breite des Holzrahmens
MASSSTAB = 6             # ein Skin-Pixel = 6 × 6 Bildpixel
ZEILEN = 16              # Kopf (8) und Oberkörper (8 von 12 Zeilen)


def _rng(nid: str, was: str) -> np.random.Generator:
    return np.random.default_rng(zlib.crc32(f"{nid}:{was}".encode()))


def _hex(farbe: str) -> tuple[int, int, int]:
    h = farbe.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


def _ton(rgb, hell: float, satt: float) -> tuple[float, float, float]:
    """Gleicher Farbton, eigene Helligkeit und Sättigung (für einen ruhigen Hintergrund)."""
    h, l, s = colorsys.rgb_to_hls(*(v / 255 for v in rgb))
    r, g, b = colorsys.hls_to_rgb(h, hell, min(1.0, s * satt))
    return r * 255, g * 255, b * 255


def hintergrund(nid: str, farbe: str) -> np.ndarray:
    """Weicher Verlauf in der Farbe des Nachbarn, darauf kurze Pinselstriche und ein heller Schein."""
    basis = _hex(farbe)
    oben, unten = np.array(_ton(basis, 0.80, 0.55)), np.array(_ton(basis, 0.62, 0.65))
    y, x = np.mgrid[0:N, 0:N].astype(float)
    t = (y / (N - 1))[..., None]
    bild = oben * (1 - t) + unten * t
    # heller Schein hinter dem Kopf
    schein = np.exp(-(((x - 64) / 38) ** 2 + ((y - 50) / 34) ** 2))[..., None]
    bild = bild + (np.array([255, 250, 236]) - bild) * schein * 0.35
    rng = _rng(nid, "pinsel")
    for _ in range(70):
        cx, cy = rng.uniform(0, N), rng.uniform(0, N)
        laenge, winkel = rng.uniform(5, 13), rng.uniform(0.55, 0.95)        # schräg wie mit breitem Pinsel
        dicke = rng.choice([2, 2, 3])
        hell = rng.uniform(-0.07, 0.07)
        for k in range(int(laenge)):
            px, py = int(cx + k * np.cos(winkel)), int(cy - k * np.sin(winkel))
            for d in range(dicke):
                xx, yy = px + d, py + d
                if 0 <= xx < N and 0 <= yy < N:
                    bild[yy, xx] = np.clip(bild[yy, xx] * (1 + hell), 0, 255)
    return bild


def brustbild(nid: str) -> Image.Image:
    """Kopf und Oberkörper von vorn, vergrößert (ohne Glätten: es bleibt Pixelkunst)."""
    sk = bewohner_skins.BEWOHNER[nid]()
    v = view(sk, "front").crop((0, 0, 8 + 2 * sk.arm, ZEILEN))
    return v.resize((v.width * MASSSTAB, v.height * MASSSTAB), Image.Resampling.NEAREST)


def rahmen(img: Image.Image):
    """Holzrahmen mit Licht von oben links: außen und innen eine dunkle Kante."""
    d = ImageDraw.Draw(img)
    holz = [(122, 78, 44), (150, 98, 56), (176, 120, 70), (160, 108, 62), (138, 90, 52)]
    for i in range(RAHMEN):
        if i == 0 or i == RAHMEN - 1:
            farbe = (74, 46, 30)
        else:
            farbe = holz[(i - 1) % len(holz)]
        a, b = i, N - 1 - i
        hell = tuple(min(255, int(c * 1.12)) for c in farbe)
        dunkel = tuple(int(c * 0.82) for c in farbe)
        d.line([(a, a), (b, a)], fill=hell if 0 < i < RAHMEN - 1 else farbe)        # oben
        d.line([(a, a), (a, b)], fill=hell if 0 < i < RAHMEN - 1 else farbe)        # links
        d.line([(a, b), (b, b)], fill=dunkel if 0 < i < RAHMEN - 1 else farbe)      # unten
        d.line([(b, a), (b, b)], fill=dunkel if 0 < i < RAHMEN - 1 else farbe)      # rechts
    for ex, ey in ((2, 2), (N - 5, 2), (2, N - 5), (N - 5, N - 5)):                  # kleine Messingecken
        d.rectangle((ex, ey, ex + 2, ey + 2), fill=(214, 172, 92))
        d.point((ex, ey), fill=(240, 206, 130))


def _font(groesse: int) -> ImageFont.FreeTypeFont:
    from .schrift import FONT_FILE
    return ImageFont.truetype(str(FONT_FILE), groesse)


def schild(img: Image.Image, name: str):
    """Messingschild mit dem Namen unten auf dem Rahmen."""
    d = ImageDraw.Draw(img)
    d.fontmode = "1"
    f = _font(10)
    w = int(d.textlength(name, font=f))
    x1, x2 = (N - w) // 2 - 5, (N + w) // 2 + 5
    y1, y2 = N - 15, N - 2
    d.rectangle((x1, y1, x2, y2), fill=(92, 62, 34))
    d.rectangle((x1 + 1, y1 + 1, x2 - 1, y2 - 1), fill=(222, 182, 96))
    d.line([(x1 + 1, y1 + 1), (x2 - 1, y1 + 1)], fill=(246, 216, 140))
    d.line([(x1 + 1, y2 - 1), (x2 - 1, y2 - 1)], fill=(182, 140, 70))
    d.text(((N - w) // 2, y1 + 1), name, font=f, fill=(70, 44, 26))


def signatur(img: Image.Image, farbe: str):
    """„Sasha“ klein oben rechts in die Farbe gemalt (unten verdeckt die Figur alles)."""
    d = ImageDraw.Draw(img)
    d.fontmode = "1"
    tinte = tuple(int(v) for v in _ton(_hex(farbe), 0.30, 0.8))
    f = _font(8)
    text = "Sasha"
    w = int(d.textlength(text, font=f))
    d.text((N - RAHMEN - 3 - w, RAHMEN + 2), text, font=f, fill=tinte)


def portraet(nid: str, info: dict) -> Image.Image:
    bild = hintergrund(nid, info["farbe"])
    img = Image.fromarray(bild.astype(np.uint8), "RGB").convert("RGBA")
    figur = brustbild(nid)
    x = (N - figur.width) // 2
    y = N - RAHMEN - figur.height + 2
    # weicher Schatten hinter der Figur (nach rechts unten versetzt)
    alpha = np.asarray(figur)[:, :, 3]
    schatten = np.zeros((figur.height, figur.width, 4), dtype=np.uint8)
    schatten[:, :, :3] = np.array(_ton(_hex(info["farbe"]), 0.35, 0.6), dtype=np.uint8)
    schatten[:, :, 3] = (alpha > 0) * 70
    img.alpha_composite(Image.fromarray(schatten, "RGBA"), (x + 4, y + 3))
    img.alpha_composite(figur, (x, y))
    signatur(img, info["farbe"])
    rahmen(img)
    schild(img, info["name"])
    return img.convert("RGB")


def bewohner() -> dict:
    return yaml.safe_load((RES / "bewohner.yml").read_text("utf-8"))["bewohner"]


def uebersicht(bilder: dict[str, Image.Image], out: Path = UEBERSICHT, spalten=8):
    from PIL import ImageDraw as D
    zelle = N + 16
    reihen = (len(bilder) + spalten - 1) // spalten
    img = Image.new("RGB", (spalten * zelle + 16, 52 + reihen * zelle), (253, 248, 236))
    d = D.Draw(img)
    d.text((16, 14), "Sashas Porträts: alle Nachbarn", font=_font(19), fill=(122, 82, 54))
    for i, (nid, b) in enumerate(bilder.items()):
        img.paste(b, (16 + (i % spalten) * zelle, 48 + (i // spalten) * zelle))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, optimize=True)


def build() -> dict[str, Image.Image]:
    """Wird von tools.pack.build aufgerufen (nach den Skins)."""
    OUT.mkdir(parents=True, exist_ok=True)
    daten = bewohner()
    fehlt = sorted(set(daten) - set(bewohner_skins.BEWOHNER))
    if fehlt:
        raise SystemExit(f"Porträts: kein Skin für {', '.join(fehlt)}")
    for alt in OUT.glob("*.png"):
        if alt.stem not in daten:
            alt.unlink()
    bilder = {}
    for nid, info in daten.items():
        b = portraet(nid, info)
        b.save(OUT / f"{nid}.png", optimize=True)
        bilder[nid] = b
    uebersicht(bilder)
    return bilder


if __name__ == "__main__":
    n = len(build())
    print(f"{n} Porträts: plugin/src/main/resources/portraets/, Übersicht: docs/bilder/portraets.png")
