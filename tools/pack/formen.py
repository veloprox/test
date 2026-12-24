"""Weiche, flache Formen für die Oberfläche: Sprechblasen, Schilder, Pfeile und kleine Bilder.

Gezeichnet wird mit Masken in achtfacher Auflösung, die am Ende verkleinert werden. So sind alle
Kanten glatt, ganz ohne Maserung, Rauschen oder dunkle Umrisse. Alle Maße sind GUI-Pixel, ein
GUI-Pixel hat D Texel. In GUI-Größe 4 (Full HD) ist damit jedes Texel genau ein Bildpunkt.
"""
from __future__ import annotations

import math

from PIL import Image, ImageChops, ImageDraw, ImageFilter

D = 4             # Texel pro GUI-Pixel (Dialogbox, Brettchen, Menüs)
SS = 8            # Überabtastung der Masken


class Blatt:
    """Eine Zeichenfläche: Bereich ab (x0, y0) mit Breite b und Höhe h, alles in GUI-Pixeln."""

    def __init__(self, x0: float, y0: float, b: float, h: float, d: int = D, ss: int = SS):
        self.x0, self.y0, self.b, self.h, self.d, self.ss = x0, y0, b, h, d, ss
        self.k = d * ss
        self.bild = Image.new("RGBA", (round(b * d), round(h * d)), (0, 0, 0, 0))

    # ---- Masken -----------------------------------------------------------------------------
    def leer(self) -> Image.Image:
        return Image.new("L", (self.bild.width * self.ss, self.bild.height * self.ss), 0)

    def _p(self, punkte):
        return [((x - self.x0) * self.k, (y - self.y0) * self.k) for x, y in punkte]

    def flaeche(self, punkte) -> Image.Image:
        m = self.leer()
        ImageDraw.Draw(m).polygon(self._p(punkte), fill=255)
        return m

    def kissen(self, x, y, b, h, ex=None, ey=None, n=3.0) -> Image.Image:
        """Rechteck mit weich auslaufenden Ecken (Superellipse); ex/ey: so weit reicht die Rundung."""
        return self.flaeche(kissen_punkte(x, y, b, h, ex, ey, n))

    def rund(self, x, y, b, h, r) -> Image.Image:
        m = self.leer()
        (x0, y0), (x1, y1) = self._p([(x, y), (x + b, y + h)])
        ImageDraw.Draw(m).rounded_rectangle((x0, y0, x1 - 1, y1 - 1), radius=min(r, b / 2, h / 2) * self.k, fill=255)
        return m

    def ellipse(self, cx, cy, rx, ry, winkel=0.0) -> Image.Image:
        return self.flaeche(ellipse_punkte(cx, cy, rx, ry, winkel))

    def vieleck(self, punkte, r=0.0) -> Image.Image:
        """Vieleck, dessen Ecken und Kanten um r nach außen gerundet sind."""
        m = self.leer()
        d = ImageDraw.Draw(m)
        p = self._p(punkte)
        d.polygon(p, fill=255)
        if r > 0:
            rk = r * self.k
            for (xa, ya), (xb, yb) in zip(p, p[1:] + p[:1]):
                laenge = math.hypot(xb - xa, yb - ya) or 1
                nx, ny = (yb - ya) / laenge * rk, -(xb - xa) / laenge * rk
                d.polygon([(xa + nx, ya + ny), (xb + nx, yb + ny), (xb - nx, yb - ny), (xa - nx, ya - ny)], fill=255)
                d.ellipse((xa - rk, ya - rk, xa + rk, ya + rk), fill=255)
        return m

    def linie(self, punkte, breite) -> Image.Image:
        """Linienzug mit runden Enden und Gelenken."""
        m = self.leer()
        d = ImageDraw.Draw(m)
        p, rk = self._p(punkte), breite / 2 * self.k
        for (xa, ya), (xb, yb) in zip(p, p[1:]):
            laenge = math.hypot(xb - xa, yb - ya) or 1
            nx, ny = (yb - ya) / laenge * rk, -(xb - xa) / laenge * rk
            d.polygon([(xa + nx, ya + ny), (xb + nx, yb + ny), (xb - nx, yb - ny), (xa - nx, ya - ny)], fill=255)
        for x, y in p:
            d.ellipse((x - rk, y - rk, x + rk, y + rk), fill=255)
        return m

    # ---- Farbe auftragen --------------------------------------------------------------------
    def klein(self, maske: Image.Image) -> Image.Image:
        return maske if maske.size == self.bild.size else maske.resize(self.bild.size, Image.Resampling.BOX)

    def farbe(self, maske: Image.Image, farbe, alpha=1.0):
        m = self.klein(maske)
        if alpha < 1:
            m = m.point(lambda v: round(v * alpha))
        lage = Image.new("RGBA", self.bild.size, tuple(farbe[:3]) + (0,))
        lage.putalpha(m)
        self.bild.alpha_composite(lage)

    def verlauf(self, maske: Image.Image, oben, unten, y0: float, y1: float):
        """Farbe mit sanftem Verlauf von y0 (oben) nach y1 (unten)."""
        lage = Image.new("RGBA", self.bild.size)
        dr = ImageDraw.Draw(lage)
        for y in range(self.bild.height):
            t = min(1.0, max(0.0, ((y + .5) / self.d + self.y0 - y0) / (y1 - y0)))
            dr.line([(0, y), (self.bild.width, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(oben, unten)) + (255,))
        lage.putalpha(self.klein(maske))
        self.bild.alpha_composite(lage)

    def schatten(self, maske: Image.Image, dy=1.5, weich=1.2, alpha=0.3, farbe=(70, 45, 25)):
        """Weicher Schatten unter einer Form."""
        m = Image.new("L", self.bild.size, 0)
        m.paste(self.klein(maske), (0, round(dy * self.d)))
        self.farbe(m.filter(ImageFilter.GaussianBlur(weich * self.d)), farbe, alpha)

    def ausschnitt(self, x, y, b, h) -> Image.Image:
        x0, y0 = round((x - self.x0) * self.d), round((y - self.y0) * self.d)
        return self.bild.crop((x0, y0, x0 + round(b * self.d), y0 + round(h * self.d)))


def und(a: Image.Image, b: Image.Image) -> Image.Image:
    return ImageChops.multiply(a, b)


def ohne(a: Image.Image, b: Image.Image) -> Image.Image:
    return ImageChops.subtract(a, b)


def oder(a: Image.Image, b: Image.Image) -> Image.Image:
    return ImageChops.lighter(a, b)


def kissen_punkte(x, y, b, h, ex=None, ey=None, n=3.0, schritte=90):
    ex = min(b / 2, ex if ex is not None else b / 2)
    ey = min(h / 2, ey if ey is not None else h / 2)
    ecke = []
    for i in range(schritte + 1):
        w = math.pi / 2 * i / schritte
        ecke.append((1 - max(0.0, math.cos(w)) ** (2 / n), 1 - max(0.0, math.sin(w)) ** (2 / n)))
    lo = [(x + ex * u, y + ey * v) for u, v in ecke]                         # links oben: von links nach oben
    ro = [(x + b - ex * u, y + ey * v) for u, v in reversed(ecke)]
    ru = [(x + b - ex * u, y + h - ey * v) for u, v in ecke]
    lu = [(x + ex * u, y + h - ey * v) for u, v in reversed(ecke)]
    return lo + ro + ru + lu


def ellipse_punkte(cx, cy, rx, ry, winkel=0.0, schritte=120):
    ca, sa = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))
    out = []
    for i in range(schritte):
        a = 2 * math.pi * i / schritte
        px, py = rx * math.cos(a), ry * math.sin(a)
        out.append((cx + px * ca - py * sa, cy + px * sa + py * ca))
    return out


def kurve(punkte, schritte=16, zu=True):
    """Glatte Kurve durch die Punkte (Catmull-Rom), geschlossen oder offen."""
    n = len(punkte)
    out = []
    for i in range(n if zu else n - 1):
        if zu:
            p0, p1, p2, p3 = punkte[i - 1], punkte[i], punkte[(i + 1) % n], punkte[(i + 2) % n]
        else:
            p1, p2 = punkte[i], punkte[i + 1]
            p0, p3 = punkte[max(0, i - 1)], punkte[min(n - 1, i + 2)]
        for s in range(schritte):
            t = s / schritte
            out.append(tuple(.5 * (2 * p1[a] + (p2[a] - p0[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t * t
                                   + (3 * p1[a] - p0[a] - 3 * p2[a] + p3[a]) * t ** 3) for a in (0, 1)))
    if not zu:
        out.append(tuple(punkte[-1]))
    return out


def dreieck(cx, cy, r, winkel):
    """Gleichseitiges Dreieck um (cx, cy); winkel 0 zeigt nach rechts, 90 nach unten."""
    return [(cx + r * math.cos(math.radians(winkel + a)), cy + r * math.sin(math.radians(winkel + a)))
            for a in (0, 120, 240)]


def stern(cx, cy, aussen, innen, zacken=5, winkel=-90.0):
    return [(cx + (aussen if i % 2 == 0 else innen) * math.cos(math.radians(winkel + 180 * i / zacken)),
             cy + (aussen if i % 2 == 0 else innen) * math.sin(math.radians(winkel + 180 * i / zacken)))
            for i in range(2 * zacken)]
