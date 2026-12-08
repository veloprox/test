"""Eigene Pixel-Icons für die Pfotenhain-Schrift (prozedural gezeichnet, keine fremden Assets).

Jedes Icon wird in hoher Auflösung gezeichnet und auf die Zielgröße herunterskaliert,
damit die Kanten weich, aber in der Schrift noch klar sind.
"""
from __future__ import annotations

import math

from PIL import Image, ImageDraw

SS = 8  # Supersampling-Faktor


class Canvas:
    """Zeichenfläche in "Icon-Pixeln" (0..size), intern supersampled."""

    def __init__(self, size_px: float, texel: int):
        self.k = texel * SS            # Supersampling-Pixel pro Icon-Pixel
        self.n = int(round(size_px * self.k))
        self.img = Image.new("RGBA", (self.n, self.n), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)

    def _p(self, pts):
        return [(x * self.k, y * self.k) for x, y in pts]

    def ellipse(self, x0, y0, x1, y1, fill, outline=None, width=0.0):
        if outline is not None and width:
            w = width
            self.d.ellipse(self._box(x0 - w, y0 - w, x1 + w, y1 + w), fill=outline)
        self.d.ellipse(self._box(x0, y0, x1, y1), fill=fill)

    def rect(self, x0, y0, x1, y1, fill, radius=0.0, outline=None, width=0.0):
        if outline is not None and width:
            w = width
            self.d.rounded_rectangle(self._box(x0 - w, y0 - w, x1 + w, y1 + w),
                                     radius=(radius + w) * self.k, fill=outline)
        self.d.rounded_rectangle(self._box(x0, y0, x1, y1), radius=radius * self.k, fill=fill)

    def poly(self, pts, fill, outline=None, width=0.0):
        if outline is not None and width:
            # Umriss als dicke Linie + Füllung
            self.d.polygon(self._p(pts), fill=outline)
            self.d.line(self._p(pts + pts[:1]), fill=outline, width=int(2 * width * self.k), joint="curve")
        self.d.polygon(self._p(pts), fill=fill)

    def line(self, pts, fill, width):
        self.d.line(self._p(pts), fill=fill, width=max(1, int(width * self.k)), joint="curve")
        r = width * self.k / 2
        for x, y in self._p([pts[0], pts[-1]]):
            self.d.ellipse((x - r, y - r, x + r, y + r), fill=fill)

    def _box(self, x0, y0, x1, y1):
        return (x0 * self.k, y0 * self.k, x1 * self.k, y1 * self.k)

    def result(self, texel: int) -> Image.Image:
        size = self.n // SS
        out = self.img.resize((size, size), Image.Resampling.BOX)
        # sehr schwache Kantenpixel entfernen, damit die Breitenmessung von Minecraft stimmt
        px = out.load()
        for y in range(size):
            for x in range(size):
                r, g, b, a = px[x, y]
                if a < 40:
                    px[x, y] = (0, 0, 0, 0)
                elif a < 255:
                    px[x, y] = (r, g, b, min(255, int(a * 1.25)))
        return out


def star_points(cx, cy, r_out, r_in, n=5, rot=-90):
    pts = []
    for i in range(2 * n):
        r = r_out if i % 2 == 0 else r_in
        a = math.radians(rot + i * 180 / n)
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def heart_points(cx, cy, s, steps=48):
    pts = []
    for i in range(steps):
        t = 2 * math.pi * i / steps
        x = 16 * math.sin(t) ** 3
        y = -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))
        pts.append((cx + x * s / 34, cy + y * s / 34))
    return pts


# --- Farben ---------------------------------------------------------------
BRAUN_D = (92, 58, 33, 255)
BRAUN = (150, 95, 52, 255)
BRAUN_H = (205, 145, 80, 255)
NUSS = (214, 150, 78, 255)
ROT = (222, 82, 88, 255)
ROT_D = (150, 40, 52, 255)
GELB = (250, 204, 64, 255)
GELB_D = (196, 140, 30, 255)
GRUEN = (98, 172, 80, 255)
GRUEN_D = (48, 104, 50, 255)
BLAU = (96, 160, 224, 255)
BLAU_D = (44, 88, 150, 255)
WEISS = (255, 255, 255, 255)
CREME = (253, 248, 236, 255)
GRAU_D = (120, 110, 104, 255)
ROSA = (244, 146, 182, 255)
ROSA_D = (180, 80, 120, 255)
PFIRSICH = (248, 190, 150, 255)
PFIRSICH_D = (190, 112, 82, 255)
SCHWARZ = (40, 32, 30, 255)


def _eichel(c: Canvas):
    c.line([(4.5, 0.2), (4.9, 1.4)], BRAUN_D, 0.9)
    c.ellipse(1.6, 2.6, 7.4, 8.8, NUSS, BRAUN_D, 0.6)
    c.ellipse(3.0, 3.6, 4.4, 6.4, (240, 190, 120, 255))
    c.ellipse(0.9, 0.9, 8.1, 4.6, BRAUN, BRAUN_D, 0.6)
    for x in (2.6, 4.4, 6.2):
        c.line([(x, 1.7), (x + 0.5, 3.8)], BRAUN_D, 0.35)


def _pfote(c: Canvas, col=BRAUN, dark=BRAUN_D):
    # Silhouette ohne Umriss: bleibt auch bei 9 px gut lesbar
    c.ellipse(1.9, 4.3, 7.1, 8.7, dark)
    c.ellipse(2.5, 4.8, 6.5, 8.2, col)
    for (x, y) in ((1.1, 3.0), (3.3, 1.3), (5.7, 1.3), (7.9, 3.0)):
        c.ellipse(x - 0.95, y - 1.15, x + 0.95, y + 1.15, dark)
        c.ellipse(x - 0.55, y - 0.75, x + 0.55, y + 0.75, col)


def _herz(c: Canvas):
    c.poly(heart_points(4.5, 4.4, 9.0), ROT, ROT_D, 0.5)
    c.ellipse(2.2, 2.3, 3.6, 3.7, (255, 190, 190, 255))


def _stern(c: Canvas):
    c.poly(star_points(4.5, 4.9, 4.6, 2.0), GELB, GELB_D, 0.5)
    c.ellipse(3.6, 3.3, 4.8, 4.5, (255, 240, 170, 255))


def _note(c: Canvas):
    c.line([(6.2, 0.6), (6.2, 6.6)], (70, 52, 92, 255), 0.9)
    c.line([(6.2, 0.6), (8.4, 2.4)], (70, 52, 92, 255), 0.9)
    c.ellipse(2.2, 5.2, 6.6, 8.6, (110, 84, 150, 255), (70, 52, 92, 255), 0.5)


def _sonne(c: Canvas):
    for i in range(8):
        a = math.radians(i * 45)
        c.line([(4.5 + 3.0 * math.cos(a), 4.5 + 3.0 * math.sin(a)),
                (4.5 + 4.2 * math.cos(a), 4.5 + 4.2 * math.sin(a))], GELB_D, 0.8)
    c.ellipse(2.0, 2.0, 7.0, 7.0, GELB, GELB_D, 0.5)


def _wolke(c: Canvas):
    o = (150, 160, 176, 255)
    c.ellipse(0.6, 4.0, 4.4, 7.8, WEISS, o, 0.55)
    c.ellipse(2.4, 1.8, 6.8, 6.6, WEISS, o, 0.55)
    c.ellipse(4.8, 3.6, 8.4, 7.8, WEISS, o, 0.55)
    c.rect(2.4, 5.2, 6.8, 7.8, WEISS)


def _regen(c: Canvas):
    c.poly([(4.5, 0.4), (7.2, 5.0), (4.5, 8.6), (1.8, 5.0)], BLAU, BLAU_D, 0.4)
    c.ellipse(1.8, 3.4, 7.2, 8.6, BLAU)
    c.ellipse(3.0, 4.6, 4.2, 6.2, (200, 228, 255, 255))


def _schnee(c: Canvas):
    col = (120, 180, 230, 255)
    for i in range(3):
        a = math.radians(90 + i * 60)
        dx, dy = 4.0 * math.cos(a), 4.0 * math.sin(a)
        c.line([(4.5 - dx, 4.5 - dy), (4.5 + dx, 4.5 + dy)], col, 0.9)
    c.ellipse(3.6, 3.6, 5.4, 5.4, (220, 240, 255, 255))


def _blatt(c: Canvas):
    c.poly([(1.0, 8.0), (1.6, 3.6), (4.6, 1.0), (8.4, 0.6), (7.8, 4.6), (5.0, 7.6)], GRUEN, GRUEN_D, 0.5)
    c.line([(1.4, 7.6), (6.8, 2.2)], GRUEN_D, 0.5)


def _blume(c: Canvas):
    for i in range(5):
        a = math.radians(-90 + i * 72)
        x, y = 4.5 + 2.4 * math.cos(a), 4.5 + 2.4 * math.sin(a)
        c.ellipse(x - 1.7, y - 1.7, x + 1.7, y + 1.7, ROSA, ROSA_D, 0.45)
    for i in range(5):
        a = math.radians(-90 + i * 72)
        x, y = 4.5 + 2.4 * math.cos(a), 4.5 + 2.4 * math.sin(a)
        c.ellipse(x - 1.25, y - 1.25, x + 1.25, y + 1.25, ROSA)
    c.ellipse(3.2, 3.2, 5.8, 5.8, GELB, GELB_D, 0.4)


def _fisch(c: Canvas):
    c.poly([(5.6, 4.5), (8.6, 1.8), (8.6, 7.2)], BLAU, BLAU_D, 0.5)
    c.ellipse(0.4, 2.0, 7.0, 7.0, BLAU, BLAU_D, 0.5)
    c.ellipse(1.8, 3.4, 2.9, 4.5, SCHWARZ)


def _kaefer(c: Canvas):
    c.ellipse(2.8, 0.6, 6.2, 3.6, SCHWARZ)
    c.ellipse(0.9, 2.2, 8.1, 8.8, ROT, SCHWARZ, 0.5)
    c.line([(4.5, 2.6), (4.5, 8.6)], SCHWARZ, 0.45)
    for (x, y) in ((2.8, 4.4), (6.2, 4.4), (3.0, 6.8), (6.0, 6.8)):
        c.ellipse(x - 0.6, y - 0.6, x + 0.6, y + 0.6, SCHWARZ)


def _muschel(c: Canvas):
    c.poly([(4.5, 8.6), (0.6, 3.6), (2.0, 1.2), (4.5, 0.4), (7.0, 1.2), (8.4, 3.6)], PFIRSICH, PFIRSICH_D, 0.5)
    for x in (2.2, 3.4, 4.5, 5.6, 6.8):
        c.line([(4.5, 8.0), (x, 1.4 if 3 < x < 6 else 2.2)], PFIRSICH_D, 0.35)


def _geschenk(c: Canvas):
    c.rect(0.9, 3.4, 8.1, 8.6, ROT, 0.6, ROT_D, 0.5)
    c.rect(0.6, 2.4, 8.4, 4.4, (236, 110, 110, 255), 0.4, ROT_D, 0.45)
    c.rect(3.8, 2.4, 5.2, 8.6, GELB)
    c.ellipse(2.2, 0.4, 4.6, 2.8, GELB, GELB_D, 0.35)
    c.ellipse(4.4, 0.4, 6.8, 2.8, GELB, GELB_D, 0.35)


def _brief(c: Canvas):
    o = (150, 128, 110, 255)
    c.rect(0.6, 1.8, 8.4, 7.6, CREME, 0.5, o, 0.5)
    c.line([(0.9, 2.2), (4.5, 5.2), (8.1, 2.2)], o, 0.5)
    c.ellipse(3.8, 4.5, 5.2, 5.9, ROT)


def _haus(c: Canvas):
    c.rect(1.6, 4.2, 7.4, 8.6, (240, 217, 181, 255), 0.2, BRAUN_D, 0.45)
    c.poly([(0.4, 4.6), (4.5, 0.6), (8.6, 4.6)], (192, 80, 77, 255), ROT_D, 0.45)
    c.rect(3.7, 5.8, 5.3, 8.6, BRAUN)


def _mond(c: Canvas):
    c.ellipse(1.0, 0.8, 8.4, 8.2, GELB, GELB_D, 0.5)
    c.ellipse(3.4, -0.6, 9.8, 6.2, (0, 0, 0, 0))


def _stempel(c: Canvas):
    c.ellipse(0.4, 0.4, 8.6, 8.6, (232, 184, 74, 255), (160, 110, 30, 255), 0.5)
    c.ellipse(1.4, 1.4, 7.6, 7.6, (246, 208, 110, 255))
    sub = 0.62
    for (x, y, w, h) in ((2.9, 4.3, 3.2, 2.9),):
        c.ellipse(x, y, x + w, y + h, (160, 110, 30, 255))
    for (x, y) in ((2.6, 3.4), (3.8, 2.4), (5.2, 2.4), (6.4, 3.4)):
        c.ellipse(x - sub, y - sub, x + sub, y + sub, (160, 110, 30, 255))


def _uhr(c: Canvas):
    c.ellipse(0.6, 0.6, 8.4, 8.4, CREME, BRAUN_D, 0.6)
    c.line([(4.5, 4.5), (4.5, 2.0)], BRAUN_D, 0.6)
    c.line([(4.5, 4.5), (6.4, 5.4)], BRAUN_D, 0.6)


# --- einfarbige Symbole (werden wie Buchstaben in Textfarbe eingefärbt) ---------
def _sym_herz(c: Canvas, hollow=False):
    c.poly(heart_points(4.5, 4.6, 8.6), WEISS)
    if hollow:
        c.poly(heart_points(4.5, 4.75, 5.2), (0, 0, 0, 0))


def _sym_note(c: Canvas):
    c.line([(6.0, 0.8), (6.0, 6.6)], WEISS, 0.8)
    c.line([(6.0, 0.8), (8.0, 2.4)], WEISS, 0.8)
    c.ellipse(2.4, 5.2, 6.4, 8.4, WEISS)


def _sym_noten(c: Canvas):
    c.line([(3.4, 1.6), (3.4, 6.8)], WEISS, 0.8)
    c.line([(7.6, 0.8), (7.6, 6.0)], WEISS, 0.8)
    c.line([(3.4, 1.6), (7.6, 0.8)], WEISS, 1.0)
    c.ellipse(0.6, 5.4, 3.8, 8.2, WEISS)
    c.ellipse(4.8, 4.6, 8.0, 7.4, WEISS)


def _sym_stern(c: Canvas, hollow=False):
    c.poly(star_points(4.5, 4.9, 4.6, 2.0), WEISS)
    if hollow:
        c.poly(star_points(4.5, 4.9, 3.1, 1.25), (0, 0, 0, 0))


def _sym_pfeil(c: Canvas, direction):
    rot = {"r": 0, "d": 90, "l": 180, "u": 270}[direction]

    def rp(x, y):
        a = math.radians(rot)
        x, y = x - 4.5, y - 4.5
        return (4.5 + x * math.cos(a) - y * math.sin(a), 4.5 + x * math.sin(a) + y * math.cos(a))

    c.line([rp(1.0, 4.5), rp(7.6, 4.5)], WEISS, 1.0)
    c.line([rp(5.0, 1.8), rp(7.8, 4.5), rp(5.0, 7.2)], WEISS, 1.0)


def _sym_haken(c: Canvas):
    c.line([(1.0, 4.8), (3.6, 7.6), (8.2, 1.4)], WEISS, 1.1)


def _sym_kreuz(c: Canvas):
    c.line([(1.4, 1.4), (7.6, 7.6)], WEISS, 1.1)
    c.line([(7.6, 1.4), (1.4, 7.6)], WEISS, 1.1)


# name -> (Zeichen, Zeichenfunktion, farbig?)
ICONS = {
    "eichel": ("", _eichel, True),
    "pfote": ("", _pfote, True),
    "herz": ("", _herz, True),
    "stern": ("", _stern, True),
    "note": ("", _note, True),
    "sonne": ("", _sonne, True),
    "wolke": ("", _wolke, True),
    "regen": ("", _regen, True),
    "schnee": ("", _schnee, True),
    "blatt": ("", _blatt, True),
    "blume": ("", _blume, True),
    "fisch": ("", _fisch, True),
    "kaefer": ("", _kaefer, True),
    "muschel": ("", _muschel, True),
    "geschenk": ("", _geschenk, True),
    "brief": ("", _brief, True),
    "haus": ("", _haus, True),
    "mond": ("", _mond, True),
    "stempel": ("", _stempel, True),
    "uhr": ("", _uhr, True),
    # Unicode-Symbole, die die Schrift Varela Round nicht hat
    "♥": ("♥", _sym_herz, False),
    "♡": ("♡", lambda c: _sym_herz(c, hollow=True), False),
    "♪": ("♪", _sym_note, False),
    "♫": ("♫", _sym_noten, False),
    "★": ("★", _sym_stern, False),
    "☆": ("☆", lambda c: _sym_stern(c, hollow=True), False),
    "→": ("→", lambda c: _sym_pfeil(c, "r"), False),
    "←": ("←", lambda c: _sym_pfeil(c, "l"), False),
    "↑": ("↑", lambda c: _sym_pfeil(c, "u"), False),
    "↓": ("↓", lambda c: _sym_pfeil(c, "d"), False),
    "✓": ("✓", _sym_haken, False),
    "✗": ("✗", _sym_kreuz, False),
}


def render_icon(name: str, size_px: float = 9.0, texel: int = 3) -> Image.Image:
    _, fn, _ = ICONS[name]
    c = Canvas(size_px, texel)
    # Zeichenfunktionen arbeiten in einem 9x9-Raster
    scale = size_px / 9.0
    if scale != 1.0:
        c.k *= scale
    fn(c)
    return c.result(texel)
