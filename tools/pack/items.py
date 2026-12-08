"""Pixel-Bilder (16×16) für alle Gegenstände von Pfotenhain: Fische, Insekten, Fossilien, Kram,
Werkzeug und Menü-Symbole. Alles wird hier prozedural gezeichnet, es gibt keine fremden Grafiken.

    python -m tools.pack.items            # nur Bilder + Vorschau (docs/bilder/gegenstaende.png)

Normalerweise ruft `python -m tools.pack.build` das hier mit auf. Erzeugt werden:
    resourcepack/assets/pfotenhain/textures/item/<id>.png
    resourcepack/assets/pfotenhain/models/item/<id>.json
    resourcepack/assets/pfotenhain/items/<id>.json          (Item-Definition, seit 1.21.4)
    <bedrock>/textures/items/pfotenhain/<id>.png + textures/item_texture.json
    dist/geyser/pfotenhain_items.json                       (Geyser: Custom Items, Format 2)
    plugin/src/main/resources/geyser/pfotenhain_items.json  (das Plugin legt sie bei Geyser ab)
"""
from __future__ import annotations

import json
import math
from pathlib import Path

import yaml
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "plugin" / "src" / "main" / "resources"
NS = "pfotenhain"
BASE_ITEM = "minecraft:flint"  # Grundgegenstand aller Pfotenhain-Items (siehe ItemFactory.java)

N = 16
Color = tuple


# ---- Farben ----------------------------------------------------------------------------------
def c(hexstr: str, a: int = 255) -> Color:
    h = hexstr.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(a: Color, b: Color, t: float) -> Color:
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3)) + (a[3],)


def dark(col: Color, t: float = 0.3) -> Color:
    """Dunkler, mit leichtem Farbstich ins Bläulich-Violette (wirkt lebendiger als nur Schwarz)."""
    return mix(col, (38, 24, 48, 255), t)


def light(col: Color, t: float = 0.25) -> Color:
    """Heller, mit leicht warmem Stich."""
    return mix(col, (255, 250, 222, 255), t)


OUTLINE = c("#2a1c22")


# ---- Zeichenfläche ---------------------------------------------------------------------------
class Sprite:
    def __init__(self):
        self.px: list[list[Color | None]] = [[None] * N for _ in range(N)]
        self.lock: set[tuple[int, int]] = set()   # Pixel, die beim Schattieren unverändert bleiben

    def set(self, x: int, y: int, col: Color | None, keep=False):
        if 0 <= x < N and 0 <= y < N:
            self.px[y][x] = col
            if keep:
                self.lock.add((x, y))

    def get(self, x: int, y: int) -> Color | None:
        return self.px[y][x] if 0 <= x < N and 0 <= y < N else None

    def fill(self, inside, col):
        """Füllt alle Pixel, deren Mittelpunkt inside(x, y) erfüllt. col darf eine Funktion sein."""
        for y in range(N):
            for x in range(N):
                fx, fy = x + 0.5, y + 0.5
                if inside(fx, fy):
                    v = col(fx, fy) if callable(col) else col
                    if v is not None:
                        self.px[y][x] = v

    def ellipse(self, cx, cy, rx, ry, col):
        self.fill(lambda x, y: ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0, col)

    def rect(self, x0, y0, x1, y1, col):
        """Pixel x0..x1, y0..y1 (einschließlich)."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, col)

    def poly(self, pts, col):
        def inside(x, y):
            hit = False
            j = len(pts) - 1
            for i in range(len(pts)):
                xi, yi = pts[i]
                xj, yj = pts[j]
                if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-9) + xi:
                    hit = not hit
                j = i
            return hit
        self.fill(inside, col)

    def line(self, x0, y0, x1, y1, col, keep=False):
        x0, y0, x1, y1 = int(round(x0)), int(round(y0)), int(round(x1)), int(round(y1))
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            self.set(x0, y0, col, keep)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def dots(self, pts, col, keep=True):
        for x, y in pts:
            self.set(x, y, col, keep)

    def mirror_x(self):
        """Spiegelt die linke Hälfte nach rechts (für Falter und Käfer von oben)."""
        for y in range(N):
            for x in range(N // 2):
                self.px[y][N - 1 - x] = self.px[y][x]
        self.lock |= {(N - 1 - x, y) for x, y in self.lock if x < N // 2}

    # -- Nachbearbeitung --
    def shade(self, top=0.22, bottom=0.22):
        """Weiches Licht von oben: obere Kante heller, untere dunkler."""
        src = [row[:] for row in self.px]
        for y in range(N):
            for x in range(N):
                col = src[y][x]
                if col is None or (x, y) in self.lock or col[3] < 255:
                    continue
                above = src[y - 1][x] if y > 0 else None
                below = src[y + 1][x] if y < N - 1 else None
                if above is None:
                    self.px[y][x] = light(col, top)
                elif below is None:
                    self.px[y][x] = dark(col, bottom)

    def outline(self, strength=0.62):
        """Farbige Umrandung: jedes leere Nachbarpixel bekommt eine dunkle Version der Nachbarfarbe."""
        src = [row[:] for row in self.px]
        for y in range(N):
            for x in range(N):
                if src[y][x] is not None:
                    continue
                around = [src[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                          if 0 <= x + dx < N and 0 <= y + dy < N and src[y + dy][x + dx] is not None]
                if not around:
                    continue
                base = max(around, key=lambda k: k[3])
                col = mix(base, OUTLINE, strength)
                self.px[y][x] = (col[0], col[1], col[2], 255 if base[3] >= 200 else 220)

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        for y in range(N):
            for x in range(N):
                if self.px[y][x] is not None:
                    img.putpixel((x, y), self.px[y][x])
        return img


def finish(s: Sprite, shade=True, outline=True) -> Image.Image:
    if shade:
        s.shade()
    if outline:
        s.outline()
    return s.image()


def hash01(*k) -> float:
    """Deterministische Pseudo-Zufallszahl 0..1 (für Flecken und Muster)."""
    h = 2166136261
    for v in k:
        for ch in str(v):
            h = (h ^ ord(ch)) * 16777619 & 0xFFFFFFFF
    return (h % 10007) / 10007.0


def pixmap(rows: list[str], palette: dict[str, Color], keep: str = "") -> Sprite:
    """Sprite aus einer Pixelkarte: ein Zeichen pro Pixel, '.' = leer."""
    s = Sprite()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "." and ch in palette:
                s.set(x, y, palette[ch], keep=ch in keep)
    return s


# ---- Fische (Seitenansicht, Kopf links) ------------------------------------------------------
def fish(back, side, belly, fin, length=11.0, height=6.0, tail="gabel", tail_len=3.2, cy=8.0, x0=1.6,
         pattern=None, eye=None, fin_top=True, peduncle=0.2, belly_split=0.3, head=0.36, extra=None):
    """Grundform aller "normalen" Fische. pattern(s, t, v) darf Pixel umfärben (t: 0 Kopf..1 Schwanz,
    v: -1 Rücken..1 Bauch)."""
    s = Sprite()
    x1 = x0 + length  # Schwanzwurzel

    def half(t):
        if t < 0 or t > 1:
            return 0.0
        k = (t - head) / (head if t < head else 1 - head)
        h = math.sqrt(max(0.0, 1 - k * k))
        if t > 0.75:
            h = max(h, peduncle + (1 - t) * 0.4)
        return h * height / 2

    def body(x, y):
        t = (x - x0) / length
        h = half(t)
        return h > 0 and abs(y - cy) <= h

    def colour(x, y):
        t = (x - x0) / length
        h = max(half(t), 0.01)
        v = (y - cy) / h
        col = back if v < -belly_split else (belly if v > belly_split + 0.1 else side)
        if pattern:
            col = pattern(t, v, x, y, col) or col
        return col

    # Flossen zuerst (liegen hinter dem Körper)
    tl = tail_len
    ph = peduncle * height / 2 + 0.4
    th = height * 0.55

    def tail_fin(x, y):
        u = (x - x1 + 0.6) / tl
        if u < 0 or u > 1:
            return False
        w = ph + (th - ph) * u
        d = abs(y - cy)
        if d > w:
            return False
        if tail == "gabel" and u > 0.45 and d < (u - 0.45) * th * 1.3:
            return False
        if tail == "rund":
            return d <= ph + (th - ph) * math.sin(u * math.pi * 0.85)
        if tail == "spitz":
            return d <= ph * (1 - u) + 0.6
        return True

    s.fill(tail_fin, fin)
    if fin_top:
        s.poly([(x0 + length * 0.32, cy - half(0.32) + 0.5), (x0 + length * 0.42, cy - half(0.4) - 1.6),
                (x0 + length * 0.66, cy - half(0.62) + 0.3)], fin)
        s.poly([(x0 + length * 0.55, cy + half(0.55) - 0.4), (x0 + length * 0.62, cy + half(0.6) + 1.2),
                (x0 + length * 0.74, cy + half(0.72) - 0.2)], fin)
    s.fill(body, colour)
    # Kiemenbogen und Auge
    gx = x0 + length * 0.22
    for y in range(N):
        if body(gx, y + 0.5) and abs(y + 0.5 - cy) < half(0.22) * 0.7:
            col = s.get(int(gx), y)
            if col:
                s.set(int(gx), y, dark(col, 0.18))
    ex, ey = eye if eye else (x0 + length * 0.11 + 0.4, cy - half(0.12) * 0.25)
    s.set(int(ex), int(ey), c("#1d1420"), keep=True)
    if extra:
        extra(s, x0, x1, cy, half)
    return s


def stripes(col, positions, width=0.06, top_only=True, vmax=0.55):
    def p(t, v, x, y, base):
        if top_only and v > vmax:
            return None
        if any(abs(t - q) < width for q in positions):
            return col
        return None
    return p


def spots(col, density=0.18, seed="", vmin=-0.9, vmax=0.4, col2=None):
    def p(t, v, x, y, base):
        if vmin < v < vmax and 0.18 < t < 0.92:
            r = hash01(seed, int(x), int(y))
            if r < density:
                return col2 if col2 and r < density / 3 else col
        return None
    return p


def combine(*ps):
    def p(t, v, x, y, base):
        out = None
        for q in ps:
            out = q(t, v, x, y, out or base) or out
        return out
    return p


def lateral(col):
    def p(t, v, x, y, base):
        if 0.15 < t < 0.95 and -0.12 < v < 0.18:
            return col
        return None
    return p


def draw_fish():
    out = {}
    silver, silver_d, white = c("#c9d3dc"), c("#8c9aab"), c("#eef2f4")

    out["bitterling"] = fish(c("#7f95a6"), c("#c8cdd8"), white, c("#e7a3b4"), length=9.5, height=5.2,
                             x0=2.5, pattern=lateral(c("#9ec4d8")))
    out["stichling"] = fish(c("#6f7a4a"), c("#a9ad7a"), c("#e8d9b0"), c("#8a8f5e"), length=9.0, height=4.6,
                            x0=3.0, fin_top=False,
                            extra=lambda s, x0, x1, cy, h: s.dots(
                                [(int(x0 + 3), int(cy - 3)), (int(x0 + 5), int(cy - 3)), (int(x0 + 4), int(cy - 4)),
                                 (int(x0 + 6), int(cy - 4))], c("#d9d2b0")))
    out["doebel"] = fish(c("#5b6b7c"), silver, white, c("#9aa3ab"), length=11.5, height=6.0,
                         pattern=spots(silver_d, 0.22, "doebel", -0.6, 0.3))
    out["rotfeder"] = fish(c("#7c7a3c"), c("#d9c07a"), c("#f3e7c0"), c("#d8483a"), length=11.0, height=6.4)
    out["bachforelle"] = fish(c("#6d6438"), c("#c6a96a"), c("#f0e3c4"), c("#9b8a58"), length=12.0, height=5.8,
                              pattern=spots(c("#3a2a1c"), 0.24, "forelle", -0.9, 0.35, col2=c("#d0402e")))
    out["flussbarsch"] = fish(c("#4f6b37"), c("#a7b86a"), c("#efe8c4"), c("#e0663a"), length=11.0, height=6.6,
                              pattern=stripes(c("#3b4a26"), [0.3, 0.45, 0.6, 0.75], 0.05))
    out["hecht"] = fish(c("#4b5e32"), c("#8fa25c"), c("#e9e4c0"), c("#7d8a4a"), length=13.5, height=4.4,
                        x0=0.8, head=0.5, pattern=spots(c("#c9cf8e"), 0.25, "hecht", -0.7, 0.4))
    out["wels"] = fish(c("#4c4a54"), c("#7e7a86"), c("#d2cabe"), c("#5c5866"), length=12.5, height=5.6,
                       x0=2.6, tail="rund", fin_top=False, head=0.25)
    out["lachs"] = fish(c("#5d6f86"), c("#d9a6a0"), c("#f4e0da"), c("#8a7f86"), length=12.5, height=6.0,
                        pattern=spots(c("#3b3f55"), 0.1, "lachs", -0.95, -0.2))
    out["goldfisch"] = fish(c("#e2571f"), c("#f6923a"), c("#ffd27a"), c("#f8a24c"), length=8.5, height=6.2,
                            x0=2.4, tail="rund", tail_len=4.6)
    out["karpfen"] = fish(c("#6b5528"), c("#b9934a"), c("#e9d7a0"), c("#8c6d38"), length=12.0, height=7.0,
                          pattern=spots(c("#8f723c"), 0.3, "karpfen", -0.8, 0.45))

    def koi_pattern(t, v, x, y, base):
        r = hash01("koi", int(x / 2.2), int(y / 2.0))
        if v < 0.4 and r < 0.45:
            return c("#e2412c") if r < 0.33 else c("#22201f")
        return None
    out["koi"] = fish(c("#f6f1ea"), c("#f6f1ea"), c("#fbf8f3"), c("#f3ece2"), length=12.0, height=6.4,
                      pattern=koi_pattern, tail="rund")
    out["schleie"] = fish(c("#3c5a2a"), c("#7f9a42"), c("#d8d08a"), c("#4c6a30"), length=11.5, height=6.4,
                          tail="rund")
    out["hering"] = fish(c("#3a6b8c"), c("#b9c8d4"), white, c("#9fb0bd"), length=11.0, height=5.0,
                         pattern=lateral(c("#dfe8ef")))
    out["makrele"] = fish(c("#2d6a6a"), c("#a8c4c8"), white, c("#6f8f96"), length=11.5, height=5.0,
                          pattern=stripes(c("#163d44"), [0.25, 0.37, 0.49, 0.61, 0.73], 0.04, vmax=-0.2))
    out["seebarsch"] = fish(c("#4a5a6e"), c("#9eabba"), c("#e6ebef"), c("#6b7b8d"), length=12.0, height=6.6,
                            pattern=lateral(c("#3b4656")))
    out["thunfisch"] = fish(c("#1f3557"), c("#7d97b8"), c("#e5ecf2"), c("#f2c64a"), length=13.0, height=7.6,
                            x0=1.0, pattern=lateral(c("#a9bcd2")))
    out.update(special_fish())
    imgs = {k: finish(v) for k, v in out.items()}
    # Barteln des Welses erst nach der Umrandung, damit sie fein bleiben
    for x, y in ((2, 9), (1, 10), (0, 11), (3, 10), (2, 11), (2, 12)):
        imgs["wels"].putpixel((x, y), c("#3a3842"))
    return imgs


def special_fish():
    out = {}
    # Aal: lange Welle
    s = Sprite()
    body = c("#4e5a3a")
    for i in range(0, 120):
        t = i / 119
        x = 1.5 + t * 13
        y = 8 + math.sin(t * math.pi * 2.2) * 2.6
        w = 1.25 if t < 0.85 else 1.25 * (1 - (t - 0.85) / 0.2)
        s.ellipse(x, y, max(0.6, w), max(0.6, w), lambda px, py, t=t: c("#6d7a4c") if py > 8 + math.sin(
            t * math.pi * 2.2) * 2.6 + 0.3 else body)
    s.set(2, int(8 + math.sin(0.03 * math.pi * 2.2) * 2.6) - 1, c("#1d1420"), keep=True)
    out["aal"] = s

    # Kaulquappe
    out["kaulquappe"] = pixmap([
        "................",
        "................",
        "................",
        "................",
        "................",
        "...ooo..........",
        "..ooooo.........",
        ".oweoooo........",
        ".ooooooootttt...",
        ".oooooooottttttt",
        ".ooooooooottttt.",
        "..ooooooo.ttt...",
        "...oooo.........",
    ], {"o": c("#4f4a38"), "t": c("#8a8466", 220), "e": c("#1d1420"), "w": c("#e8e0c0")}, keep="ew")

    # Frosch (sitzend, von schräg vorn)
    s = Sprite()
    green, light_g, belly = c("#5f9e3c"), c("#8cc45a"), c("#e8e2a8")
    s.ellipse(8, 10.5, 5.5, 3.6, green)
    s.ellipse(8, 7.2, 4.6, 3.0, green)
    s.ellipse(8, 11.4, 3.2, 2.2, belly)
    for ex in (5, 11):
        s.ellipse(ex, 5.0, 1.8, 1.8, light_g)
        s.set(ex, 5, c("#1d1420"), keep=True)
    s.line(5, 9, 9, 9, dark(green, 0.4), keep=True)
    s.rect(2, 13, 4, 13, green)
    s.rect(12, 13, 14, 13, green)
    out["frosch"] = s

    # Seepferdchen
    out["seepferdchen"] = pixmap([
        "................",
        "........kk......",
        ".......oooo.....",
        "..ooooooeoo.....",
        ".ooooooooooo....",
        ".........ooo....",
        "........ooooo...",
        ".......lloooof..",
        "......llloooff..",
        "......llloooff..",
        ".......llooof...",
        "........looo....",
        ".........ooo....",
        "......o...oo....",
        "......oo.oo.....",
        ".......ooo......",
    ], {"o": c("#e39a34"), "l": c("#f6cf7a"), "k": c("#c97a22"), "f": c("#f8dfa0", 230),
        "e": c("#1d1420")}, keep="e")

    # Kugelfisch
    s = Sprite()
    col, bel = c("#d9b45a"), c("#f4e8c0")
    s.ellipse(7.5, 8.5, 5.5, 5.0, lambda x, y: bel if y > 10 else col)
    for a in range(0, 360, 40):
        r = math.radians(a)
        s.set(int(7.5 + math.cos(r) * 6.4), int(8.5 + math.sin(r) * 5.9), c("#8a6d2e"), keep=True)
    s.poly([(12.5, 8.5), (15.2, 6.2), (15.2, 10.8)], c("#c79a3e"))
    s.set(4, 7, c("#1d1420"), keep=True)
    s.set(3, 7, c("#ffffff"), keep=True)
    s.dots([(6, 6), (9, 5), (8, 8), (10, 7)], c("#7e6326"))
    out["kugelfisch"] = s

    # Scholle (von oben, flach)
    s = Sprite()
    col = c("#9d8256")
    s.ellipse(7.5, 8.0, 5.8, 4.8, col)
    s.poly([(12.5, 8), (15.3, 5.8), (15.3, 10.2)], dark(col, 0.1))
    s.fill(lambda x, y: ((x - 7.5) / 6.6) ** 2 + ((y - 8) / 5.6) ** 2 <= 1 and
                        ((x - 7.5) / 5.4) ** 2 + ((y - 8) / 4.3) ** 2 > 1, light(col, 0.2))
    s.dots([(5, 7), (8, 9), (10, 6), (7, 11), (11, 9)], c("#d86a2e"))
    s.set(3, 6, c("#1d1420"), keep=True)
    s.set(4, 5, c("#1d1420"), keep=True)
    out["scholle"] = s

    # Tintenfisch
    s = Sprite()
    col = c("#c7708a")
    s.ellipse(8, 5.0, 4.2, 4.0, col)
    s.poly([(4.2, 5.5), (11.8, 5.5), (11, 9), (5, 9)], col)
    for i, x in enumerate((4.5, 6.2, 8.0, 9.8, 11.5)):
        wiggle = 1 if i % 2 else -1
        s.line(x, 9, x + wiggle, 12, col)
        s.line(x + wiggle, 12, x, 14, col)
    s.set(6, 6, c("#1d1420"), keep=True)
    s.set(10, 6, c("#1d1420"), keep=True)
    s.dots([(7, 3), (9, 2), (8, 4)], light(col, 0.3))
    out["tintenfisch"] = s

    # Qualle (durchscheinend)
    s = Sprite()
    bell = c("#9fd3ec", 220)
    s.fill(lambda x, y: ((x - 8) / 6.0) ** 2 + ((y - 7.0) / 5.2) ** 2 <= 1 and y < 7.5, bell)
    for x in range(3, 14):
        if x % 2:
            s.set(x, 7, bell)
    s.ellipse(8, 4.8, 2.2, 1.4, c("#e4a6d6", 235))
    s.lock |= {(x, y) for x in range(5, 11) for y in range(3, 7)}
    for i, x0 in enumerate((4, 7, 9, 12)):
        for y in range(8, 15 - (i % 2)):
            dx = int(round(math.sin(y * 0.9 + i * 1.7) * 0.9))
            s.set(x0 + dx, y, c("#c4e6f6", 210), keep=True)
    out["qualle"] = s
    return out


# ---- Insekten (meist von oben) ---------------------------------------------------------------
def butterfly(upper, lower, body=c("#2e2622"), pattern=None, moth=False, tails=False, antenna=True):
    """Falter von oben. pattern(u, v, wing) → Farbe oder None; u: 0 Körper..1 Flügelspitze, v: 0 oben..1 unten."""
    s = Sprite()
    # linke Hälfte zeichnen, dann spiegeln
    def up(x, y):
        return ((x - 4.0) / 3.9) ** 2 + ((y - 5.6) / 3.6) ** 2 <= 1 and x < 7.5 and y > 1.6
    def lo(x, y):
        return ((x - 5.0) / 2.9) ** 2 + ((y - 10.2) / 3.0) ** 2 <= 1 and x < 7.5
    if moth:
        def up(x, y):  # noqa: F811  breitere, rundere Flügel
            return ((x - 4.2) / 4.0) ** 2 + ((y - 6.4) / 3.6) ** 2 <= 1 and x < 7.5
        def lo(x, y):  # noqa: F811
            return ((x - 5.0) / 3.2) ** 2 + ((y - 10.6) / 2.8) ** 2 <= 1 and x < 7.5

    def wcol(x, y, base, wing):
        u = (7.5 - x) / 7.0
        v = (y - 2) / 12
        if pattern:
            p = pattern(u, v, wing, x, y)
            if p is not None:
                return p
        return base

    s.fill(lo, lambda x, y: wcol(x, y, lower, "lo"))
    s.fill(up, lambda x, y: wcol(x, y, upper, "up"))
    if tails:
        s.line(4, 12, 3, 14, lower)
    s.mirror_x()
    # Körper
    s.rect(7, 4, 8, 12, body)
    s.rect(7, 3, 8, 3, light(body, 0.15))
    for x in (7, 8):
        s.lock.add((x, 3))
    if antenna:
        s.set(6, 2, body, keep=True)
        s.set(5, 1, body, keep=True)
        s.set(9, 2, body, keep=True)
        s.set(10, 1, body, keep=True)
    return s


def beetle(shell, head=c("#2a2224"), pronotum=None, legs=None, split=True, pattern=None, rx=4.4, ry=4.8,
           cy=9.0, antenna="kurz"):
    s = Sprite()
    legs = legs or dark(head, 0.1)
    # Beine
    for y0, y1 in ((7, 6), (9, 9), (11, 13)):
        s.line(3, y1, 5, y0, legs)
        s.line(12, y1, 10, y0, legs)
    s.ellipse(7.5, cy, rx, ry, lambda x, y: (pattern(x, y) if pattern else None) or shell)
    pro = pronotum or head
    s.ellipse(7.5, cy - ry + 0.8, rx * 0.68, 1.9, pro)
    s.ellipse(7.5, cy - ry - 0.8, 1.9, 1.5, head)
    if split:
        for y in range(int(cy - ry + 2.3), int(cy + ry)):
            if s.get(7, y) is not None:
                s.set(7, y, dark(shell, 0.35), keep=True)
    if antenna == "kurz":
        s.dots([(6, 2), (5, 1), (9, 2), (10, 1)], head)
    elif antenna == "faecher":
        s.dots([(6, 2), (5, 1), (4, 1), (4, 2), (9, 2), (10, 1), (11, 1), (11, 2)], c("#6b4a2e"))
    return s


def draw_bugs():
    out = {}
    blk = c("#2b2426")

    # Kohlweißling
    def kohl(u, v, wing, x, y):
        if wing == "up" and u > 0.62 and v < 0.38:
            return c("#4a4448")
        if wing == "up" and abs(u - 0.5) < 0.09 and abs(v - 0.36) < 0.05:
            return c("#4a4448")
        return None
    out["kohlweissling"] = butterfly(c("#f5f2e8"), c("#ece6cf"), pattern=kohl)

    def zitrone(u, v, wing, x, y):
        if abs(u - 0.5) < 0.08 and abs(v - (0.38 if wing == "up" else 0.78)) < 0.05:
            return c("#e8892c")
        return None
    out["zitronenfalter"] = butterfly(c("#f4e15a"), c("#efe06e"), pattern=zitrone)

    def pfauenauge(u, v, wing, x, y):
        if wing == "up":
            d = math.hypot((u - 0.7) * 7, (v - 0.27) * 12)
            if d < 1.0:
                return c("#3d6fb6")
            if d < 1.7:
                return c("#22202a")
            if d < 2.4:
                return c("#f0d070")
        else:
            d = math.hypot((u - 0.55) * 7, (v - 0.78) * 12)
            if d < 1.1:
                return c("#5a6aa8")
            if d < 1.9:
                return c("#2a2630")
        return None
    out["tagpfauenauge"] = butterfly(c("#b8342c"), c("#7c2a26"), pattern=pfauenauge)

    def admiral(u, v, wing, x, y):
        if wing == "up" and abs((u - 0.45) - (v - 0.3) * 0.8) < 0.1 and u > 0.2:
            return c("#e2482e")
        if wing == "up" and u > 0.75 and v < 0.32 and hash01("ad", x, y) < 0.5:
            return c("#f4f0e8")
        if wing == "lo" and v > 0.88:
            return c("#e2482e")
        return None
    out["admiral"] = butterfly(c("#25222a"), c("#2e2a30"), pattern=admiral)

    def schwalbe(u, v, wing, x, y):
        if wing == "up" and (int(x) + int(y)) % 3 == 0 and u > 0.25:
            return c("#2a2522")
        if wing == "up" and u > 0.82:
            return c("#2a2522")
        if wing == "lo" and v > 0.82:
            return c("#4166b0") if int(x) % 2 else c("#d0402e")
        return None
    out["schwalbenschwanz"] = butterfly(c("#f1d65a"), c("#efcf52"), pattern=schwalbe, tails=True)

    def nachtauge(u, v, wing, x, y):
        cx, cv = (0.5, 0.42) if wing == "up" else (0.45, 0.8)
        d = math.hypot((u - cx) * 7, (v - cv) * 12)
        if d < 0.8:
            return c("#2a2228")
        if d < 1.6:
            return c("#d8c8b0")
        if d < 2.1:
            return c("#7a4a5a")
        return None
    out["nachtpfauenauge"] = butterfly(c("#a8948a"), c("#9a8678"), body=c("#6a5c58"), pattern=nachtauge,
                                       moth=True)

    def frost(u, v, wing, x, y):
        if wing == "up" and abs(u - 0.4 - (v - 0.4) * 0.6) < 0.05:
            return c("#8a7e6a")
        return None
    out["frostspanner"] = butterfly(c("#d6ccb6"), c("#cfc6b4"), body=c("#8a7e70"), pattern=frost, moth=True)

    # Käfer
    def marien(x, y):
        if (int(x), int(y)) in {(5, 7), (9, 7), (4, 10), (10, 10), (6, 12), (8, 12), (7, 9)}:
            return blk
        return None
    s = beetle(c("#e0332c"), pattern=marien)
    s.dots([(6, 3), (9, 3)], c("#f4f0e8"))
    out["marienkaefer"] = s

    def mai(x, y):
        if x < 4.2 or x > 10.8:
            if int(y) % 2 == 0 and 7 < y < 13:
                return c("#f2eee6")
        return None
    out["maikaefer"] = beetle(c("#9c6a3a"), head=c("#2e2622"), pronotum=c("#3a302c"), pattern=mai,
                              antenna="faecher")

    s = beetle(c("#5a3826"), head=c("#3a2a22"), rx=3.8, ry=4.4, cy=10.0, antenna=None)
    jaw = c("#8a4a2e")
    s.poly([(6.8, 4.5), (4.0, 1.2), (3.0, 2.5), (5.4, 5.2)], jaw)
    s.poly([(8.2, 4.5), (11.0, 1.2), (12.0, 2.5), (9.6, 5.2)], jaw)
    s.dots([(4, 3), (11, 3)], dark(jaw, 0.3))
    out["hirschkaefer"] = s

    s = beetle(c("#6e3f22"), head=c("#4a2a1a"), pronotum=c("#5a321c"), antenna=None)
    s.line(7, 4, 7, 1, c("#4a2a1a"))
    s.set(8, 1, c("#4a2a1a"))
    out["nashornkaefer"] = s

    def rose(x, y):
        if hash01("rose", int(x), int(y)) < 0.12 and y > 7:
            return c("#f4f0e0")
        return None
    out["rosenkaefer"] = beetle(c("#3fae6a"), head=c("#2e7a4a"), pronotum=c("#36985c"), pattern=rose)

    # Hummel
    s = Sprite()
    s.ellipse(4.5, 6.0, 3.2, 2.2, c("#dfe8f0", 170))
    s.ellipse(10.5, 6.0, 3.2, 2.2, c("#dfe8f0", 170))
    s.ellipse(7.5, 9.0, 4.6, 4.8, lambda x, y: c("#2b2426") if y < 6.6 else (
        c("#f2c43c") if y < 9 else (c("#2b2426") if y < 11.3 else c("#f4f0e4"))))
    s.ellipse(7.5, 4.2, 2.2, 1.6, c("#2b2426"))
    s.dots([(6, 2), (9, 2)], c("#2b2426"))
    out["hummel"] = s

    # Grashüpfer (Seitenansicht)
    s = Sprite()
    g = c("#6fb041")
    s.ellipse(8.0, 9.0, 5.8, 1.9, g)
    s.ellipse(3.2, 8.6, 2.0, 2.0, g)
    s.line(9, 9, 12, 5, dark(g, 0.15))
    s.line(12, 5, 14, 11, dark(g, 0.15))
    s.line(5, 10, 4, 12, dark(g, 0.2))
    s.line(7, 10, 7, 12, dark(g, 0.2))
    s.line(3, 7, 1, 3, dark(g, 0.3), keep=True)
    s.set(2, 8, c("#1d1420"), keep=True)
    out["grashuepfer"] = s

    s = Sprite()
    g = c("#3a2c24")
    s.ellipse(8.5, 9.5, 5.4, 2.1, g)
    s.ellipse(3.4, 9.0, 2.1, 2.0, g)
    s.line(10, 9, 12, 6, dark(g, 0.1))
    s.line(12, 6, 14, 11, dark(g, 0.1))
    s.line(5, 11, 4, 13, g)
    s.line(8, 11, 8, 13, g)
    s.line(2, 8, 1, 4, c("#7a6650"), keep=True)
    s.line(1, 4, 4, 1, c("#7a6650"), keep=True)
    s.set(2, 9, c("#e8d8a8"), keep=True)
    out["grille"] = s

    # Zikade (von oben, Flügel als Zeltdach)
    s = Sprite()
    s.poly([(7.5, 4.5), (2.5, 12.5), (5.5, 15.0), (7.5, 13.5)], c("#d8eadc", 190))
    s.poly([(7.5, 4.5), (12.5, 12.5), (9.5, 15.0), (7.5, 13.5)], c("#d8eadc", 190))
    s.rect(6, 5, 9, 11, c("#5a6a3a"))
    s.ellipse(7.5, 4.0, 3.6, 1.8, c("#4a5a32"))
    s.dots([(4, 4), (11, 4)], c("#b84a3a"))
    for p in ((4, 9), (5, 11), (10, 9), (11, 11)):
        s.set(*p, c("#7a9a72"), keep=True)
    out["zikade"] = s

    # Glühwürmchen
    s = Sprite()
    glow = c("#f6f08a", 120)
    s.ellipse(7.5, 11.0, 4.8, 4.0, glow)
    s.ellipse(7.5, 7.0, 2.4, 4.0, c("#3a3230"))
    s.ellipse(7.5, 11.2, 2.4, 2.4, c("#e8f06a"))
    s.ellipse(7.5, 3.6, 1.6, 1.3, c("#d86a3a"))
    s.dots([(6, 2), (9, 2)], c("#3a3230"))
    s.lock |= {(x, y) for y in range(N) for x in range(N)}
    out["gluehwuermchen"] = s

    # Libelle und Prachtlibelle (von oben)
    def dragonfly(body, wing, eyes):
        s = Sprite()
        s.ellipse(4.0, 6.0, 3.8, 1.3, wing)
        s.ellipse(11.0, 6.0, 3.8, 1.3, wing)
        s.ellipse(4.3, 8.4, 3.5, 1.2, wing)
        s.ellipse(10.7, 8.4, 3.5, 1.2, wing)
        s.rect(7, 4, 8, 14, body)
        s.rect(7, 5, 8, 8, dark(body, 0.15))
        s.dots([(6, 3), (9, 3)], eyes)
        s.rect(7, 3, 8, 3, body)
        return s
    out["libelle"] = dragonfly(c("#3a9ad8"), c("#e0f0f8", 170), c("#2e6a4a"))
    out["prachtlibelle"] = dragonfly(c("#2a6ad0"), c("#2c3a8a", 200), c("#1a2a5a"))

    # Wasserläufer
    s = Sprite()
    lc = c("#4a3e36")
    s.rect(7, 4, 8, 12, c("#5a4a3e"))
    s.line(7, 7, 1, 3, lc)
    s.line(8, 7, 14, 3, lc)
    s.line(7, 9, 1, 14, lc)
    s.line(8, 9, 14, 14, lc)
    s.dots([(6, 4), (9, 4)], lc)
    s.dots([(2, 6), (3, 6), (12, 6), (13, 6)], c("#a8d8ee", 200))
    out["wasserlaeufer"] = s

    # Weinbergschnecke (Seitenansicht)
    s = Sprite()
    s.poly([(1.5, 13.5), (14.5, 13.5), (14.5, 11.5), (5, 11), (3, 9.5), (1.5, 10.5)], c("#d8c49a"))
    s.line(3, 9, 2, 6, c("#c8b48a"))
    s.line(4, 9, 4, 6, c("#c8b48a"))
    s.dots([(2, 5), (4, 5)], c("#5a4a3a"))
    s.ellipse(9.5, 8.0, 4.6, 4.4, c("#b8864e"))
    for a in range(0, 540, 30):
        r = 0.6 + a / 540 * 3.6
        rad = math.radians(a)
        s.set(int(9.5 + math.cos(rad) * r), int(8.0 + math.sin(rad) * r), c("#7a5230"), keep=True)
    out["weinbergschnecke"] = s

    # Kreuzspinne
    s = Sprite()
    lc = c("#4a3426")
    for (x0, y0, x1, y1, x2, y2) in ((6, 6, 3, 3, 1, 5), (6, 7, 2, 6, 1, 9), (6, 8, 3, 10, 2, 13),
                                     (6, 6, 4, 2, 4, 0)):
        s.line(x0, y0, x1, y1, lc)
        s.line(x1, y1, x2, y2, lc)
        s.line(15 - x0, y0, 15 - x1, y1, lc)
        s.line(15 - x1, y1, 15 - x2, y2, lc)
    s.ellipse(7.5, 6.2, 2.0, 1.8, c("#6a4a32"))
    s.ellipse(7.5, 10.4, 3.6, 3.8, c("#a8703e"))
    s.dots([(7, 9), (8, 9), (7, 10), (8, 10), (6, 10), (9, 10), (7, 11), (8, 11), (7, 12), (8, 12)],
           c("#f2ead8"))
    out["kreuzspinne"] = s

    # Ameise
    s = Sprite()
    a = c("#5a2a22")
    for (x0, y0, x1, y1) in ((6, 7, 2, 5), (6, 8, 2, 9), (6, 9, 3, 13)):
        s.line(x0, y0, x1, y1, a)
        s.line(15 - x0, y0, 15 - x1, y1, a)
    s.ellipse(7.5, 3.8, 1.9, 1.7, a)
    s.ellipse(7.5, 7.8, 1.3, 2.0, a)
    s.ellipse(7.5, 12.0, 2.6, 2.8, a)
    s.dots([(6, 2), (5, 1), (9, 2), (10, 1)], a)
    out["ameise"] = s

    # Gottesanbeterin (Seitenansicht)
    s = Sprite()
    g = c("#7cbf4a")
    s.line(4, 6, 14, 12, g)
    s.line(5, 6, 14, 11, g)
    s.ellipse(11.5, 11.0, 3.4, 1.6, g)
    s.poly([(2.5, 3.0), (5.5, 2.5), (4.5, 5.5)], g)
    s.line(5, 6, 3, 9, dark(g, 0.15))
    s.line(3, 9, 4, 7, dark(g, 0.15))
    s.line(9, 10, 8, 14, dark(g, 0.2))
    s.line(12, 12, 13, 15, dark(g, 0.2))
    s.set(3, 3, c("#1d1420"), keep=True)
    out["gottesanbeterin"] = s

    # Schneefloh (auf Schnee)
    s = Sprite()
    s.ellipse(8, 13.4, 7, 2.2, c("#f4f8fc"))
    s.ellipse(7.5, 9.0, 3.6, 1.8, c("#3a4258"))
    s.ellipse(4.2, 8.4, 1.6, 1.5, c("#3a4258"))
    s.line(3, 7, 1, 4, c("#3a4258"), keep=True)
    s.line(9, 10, 12, 11, c("#56607a"))
    s.line(6, 10, 5, 11, c("#56607a"))
    s.dots([(12, 3), (14, 6), (10, 2)], c("#ffffff"))
    out["schneefloh"] = s

    # Wintermücke
    s = Sprite()
    s.ellipse(4.5, 6.0, 3.4, 1.4, c("#e6eef4", 170))
    s.ellipse(10.5, 6.0, 3.4, 1.4, c("#e6eef4", 170))
    s.rect(7, 4, 8, 12, c("#6a6058"))
    lc = c("#5a5048")
    for (x0, y0, x1, y1) in ((7, 7, 2, 11), (7, 8, 3, 14), (7, 6, 2, 4)):
        s.line(x0, y0, x1, y1, lc)
        s.line(15 - x0, y0, 15 - x1, y1, lc)
    s.dots([(7, 3), (8, 3)], c("#3a3430"))
    out["wintermuecke"] = s
    return {k: finish(v) for k, v in out.items()}


# ---- Fossilien -------------------------------------------------------------------------------
STEIN, STEIN_D, BEIGE = c("#b9b2a6"), c("#8c8478"), c("#d9c49a")


def slab(col=STEIN):
    s = Sprite()
    s.poly([(2, 4.5), (6, 2.2), (13.5, 3.2), (14.5, 10.5), (11, 14), (3, 13.5), (1.5, 9)], col)
    return s


def draw_fossils():
    out = {}
    s = Sprite()
    s.ellipse(8, 8, 6.4, 6.2, BEIGE)
    for a in range(0, 900, 6):
        r = 6.0 * math.exp(-a / 900 * 2.6)
        rad = math.radians(a)
        s.set(int(8 + math.cos(rad) * r), int(8 + math.sin(rad) * r), c("#8a6a42"), keep=True)
    for a in range(0, 360, 36):
        rad = math.radians(a)
        s.set(int(8 + math.cos(rad) * 5.0), int(8 + math.sin(rad) * 5.0), c("#ecdcb8"), keep=True)
    out["ammonit"] = s

    s = Sprite()
    s.ellipse(8, 8.5, 4.6, 6.4, c("#8f8270"))
    s.ellipse(8, 4.0, 4.8, 2.6, c("#a29480"))
    s.dots([(5, 4), (10, 4)], c("#3a3028"))
    for y in range(6, 14):
        s.set(6, y, c("#6f6454"), keep=True)
        s.set(9, y, c("#6f6454"), keep=True)
        if y % 2 == 0:
            for x in range(4, 12):
                if s.get(x, y) and x not in (6, 9):
                    s.set(x, y, c("#7c705e"), keep=True)
    out["trilobit"] = s

    s = Sprite()
    s.poly([(4, 3), (11, 2.5), (14, 7), (12, 13.5), (5, 14), (2, 9)],
           lambda x, y: mix(c("#f6b23a"), c("#c8641e"), min(1, max(0, (x + y - 6) / 18))))
    s.dots([(5, 4), (6, 4), (5, 5)], c("#ffe6a0"))
    s.dots([(8, 8), (9, 9), (7, 9), (10, 8), (8, 10), (9, 7)], c("#4a2a1a"))
    out["bernstein"] = s

    s = Sprite()
    s.poly([(3, 12), (8, 1.5), (13, 12), (8, 10.5)], c("#efe8dc"))
    s.poly([(3, 12), (8, 10.5), (13, 12), (12, 14.5), (4, 14.5)], c("#8a6a52"))
    s.dots([(5, 9), (11, 9), (6, 7), (10, 7)], c("#cfc6b6"))
    out["haizahn"] = s

    s = slab()
    imp = c("#6a6258")
    s.ellipse(8, 10.6, 2.6, 2.3, imp)
    for x, y in ((3.6, 6.0), (8.0, 3.6), (12.4, 6.0)):
        s.line(8, 9.5, x, y, imp, keep=True)
        s.line(8 + (1 if x < 8 else -1 if x > 8 else 1), 9.5, x + (1 if x < 8 else -1 if x > 8 else 1), y, imp,
               keep=True)
    s.lock |= {(x, y) for x in range(5, 11) for y in range(8, 14)}
    out["saurierspur"] = s

    s = slab(c("#c8c2b8"))
    f = c("#6a7a5a")
    s.line(4, 13, 11, 3, f, keep=True)
    for i in range(1, 8):
        x, y = 4 + i, 13 - i * 1.4
        s.line(x, y, x - 2.4, y - 1, f, keep=True)
        s.line(x, y, x + 1.6, y + 1.6, f, keep=True)
    out["farnabdruck"] = s

    s = Sprite()
    s.ellipse(8, 9, 6.0, 5.2, c("#d6c8a6"))
    for a in range(-90, 270, 72):
        rad = math.radians(a)
        for r in (1.5, 2.6, 3.7, 4.6):
            s.set(int(8 + math.cos(rad) * r), int(9 + math.sin(rad) * r * 0.86), c("#9a8a68"), keep=True)
    out["seeigel"] = s

    out["saebelzahn"] = pixmap([
        "................",
        ".......oooo.....",
        ".....oooooooo...",
        "....oooooooooo..",
        "...ooooooooooo..",
        "..ooddoooooooo..",
        "..odddooooooooo.",
        ".ooodooooooooo..",
        ".oooooooooooo...",
        ".ooooojjjjoo....",
        ".wo.w.jjjj......",
        ".w..w...........",
        ".w..............",
        ".w..............",
        "................",
        "................",
    ], {"o": c("#ece2cc"), "d": c("#4a3a30"), "j": c("#d4c8ae"), "w": c("#fbf6ea")}, keep="d")

    s = Sprite()
    s.poly([(2.5, 6), (13.5, 5), (13, 11), (3, 11.5)], c("#d8c49e"))
    for x in range(3, 14, 2):
        s.line(x, 5.5, x, 11, c("#a88c62"), keep=True)
    s.poly([(4, 11.5), (6.5, 11.5), (5.5, 14.5)], c("#a88c62"))
    s.poly([(10, 11), (12.5, 11), (11.5, 14.5)], c("#a88c62"))
    out["mammutzahn"] = s

    s = slab(c("#cdc6b4"))
    f = c("#5a5a64")
    s.line(4, 13, 12, 3, f, keep=True)
    for i in range(1, 8):
        x, y = 4 + i, 13 - i * 1.3
        s.line(x, y, x - 2, y - 2, c("#7a7a84"), keep=True)
        s.line(x, y, x + 2, y + 1, c("#7a7a84"), keep=True)
    out["urvogelfeder"] = s
    return {k: finish(v) for k, v in out.items()}


# ---- Kram, Werkzeug ---------------------------------------------------------------------------
def draw_misc():
    out = {}
    out["fossil_unbestimmt"] = sack_free_lump()

    s = Sprite()
    leather = c("#7a4a2a")
    s.poly([(5, 2), (10, 2), (10, 10), (14.5, 11), (14.5, 14), (3.5, 14), (4.5, 10)], leather)
    s.rect(3, 14, 14, 14, c("#3a2a22"))
    s.line(6, 4, 9, 4, c("#d8c8a8"), keep=True)
    s.line(6, 6, 9, 6, c("#d8c8a8"), keep=True)
    s.line(6, 8, 9, 8, c("#d8c8a8"), keep=True)
    out["stiefel"] = s

    s = Sprite()
    s.rect(4, 3, 11, 13, c("#b8bec6"))
    s.rect(4, 6, 11, 10, c("#d0483a"))
    s.line(5, 8, 10, 8, c("#f4e6c8"), keep=True)
    s.ellipse(7.5, 3.2, 3.6, 1.0, c("#e2e6ea"))
    out["dose"] = s

    s = Sprite()
    for i, (x, col) in enumerate(((4, c("#3a8a4a")), (8, c("#4fa65a")), (12, c("#2f7a40")))):
        for y in range(2 + i, 15):
            s.set(int(x + math.sin(y * 0.8 + i) * 1.3), y, col)
            s.set(int(x + 1 + math.sin(y * 0.8 + i) * 1.3), y, col)
    out["seetang"] = s

    s = Sprite()
    wood = c("#a8743e")
    s.line(1, 15, 9, 7, wood)
    s.line(2, 15, 10, 7, dark(wood, 0.1))
    for a in range(0, 360, 8):
        rad = math.radians(a)
        s.set(int(11 + math.cos(rad) * 3.6), int(5 + math.sin(rad) * 3.6), c("#9aa2ac"), keep=True)
    s.fill(lambda x, y: (x - 11) ** 2 + (y - 5) ** 2 < 9.5 and (int(x) + int(y)) % 2 == 0,
           c("#f6f6f0", 200))
    out["netz"] = s

    # Bauschild: Holzpfahl mit Schild, darauf ein Hammer
    s = Sprite()
    pfahl, brett, rand = c("#8a5a32"), c("#e8c890"), c("#b0844e")
    s.rect(7, 9, 8, 15, pfahl)
    s.rect(2, 2, 13, 9, rand)
    s.rect(3, 3, 12, 8, brett)
    s.line(5, 7, 9, 4, c("#6a4226"), keep=True)
    s.rect(8, 3, 11, 4, c("#8a94a6"))
    s.set(10, 5, c("#8a94a6"), keep=True)
    out["bauschild"] = s
    return {k: finish(v, shade=k != "netz") for k, v in out.items()}


def sack_free_lump():
    s = Sprite()
    s.poly([(2, 10), (4, 5), (9, 3), (14, 6), (14.5, 11), (11, 14), (4, 14)], c("#9a8a76"))
    s.dots([(5, 7), (11, 11), (7, 12), (12, 7)], c("#7a6c5c"))
    bone = c("#efe6d0")
    s.line(6, 10, 11, 6, bone, keep=True)
    s.line(6, 11, 11, 7, bone, keep=True)
    s.dots([(5, 10), (6, 12), (11, 5), (12, 6)], bone)
    return s


# ---- Menü-Symbole ----------------------------------------------------------------------------
GLYPHS = {
    "?": ["0110", "1001", "0001", "0010", "0100", "0000", "0100"],
    "<": ["0001", "0011", "0111", "1111", "0111", "0011", "0001"],
    ">": ["1000", "1100", "1110", "1111", "1110", "1100", "1000"],
}


def button(col, symbol=None, glyph=None):
    s = Sprite()
    s.ellipse(8, 8, 6.6, 6.6, col)
    s.ellipse(8, 6.2, 4.6, 3.0, light(col, 0.18))
    white = c("#ffffff")
    if symbol == "ok":
        s.line(4, 8, 7, 11, white, keep=True)
        s.line(7, 11, 12, 5, white, keep=True)
        s.line(4, 9, 7, 12, white, keep=True)
        s.line(7, 12, 12, 6, white, keep=True)
    elif symbol == "nein":
        for d in (0, 1):
            s.line(4 + d, 4, 11 + d, 11, white, keep=True)
            s.line(11 + d, 4, 4 + d, 11, white, keep=True)
    if glyph:
        rows = GLYPHS[glyph]
        ox, oy = 6, 5 if glyph == "?" else 4
        for y, row in enumerate(rows):
            for x, bit in enumerate(row):
                if bit == "1":
                    s.set(ox + x, oy + y, white, keep=True)
    return s


def draw_gui():
    out = {}
    s = Sprite()
    s.ellipse(8, 10.5, 6.0, 4.6, c("#d2a868"))
    s.poly([(5, 6.5), (11, 6.5), (12.5, 2.5), (3.5, 2.5)], c("#d2a868"))
    s.line(5, 6, 11, 6, c("#7a4a26"), keep=True)
    # kleine Eichel
    s.ellipse(8, 11.4, 2.0, 2.1, c("#c8803a"))
    s.ellipse(8, 9.4, 2.4, 1.2, c("#6a4226"))
    s.set(8, 8, c("#4a2a16"), keep=True)
    out["eichelbeutel"] = s
    out["knopf_ok"] = button(c("#4fb04a"), "ok")
    out["knopf_nein"] = button(c("#d8483e"), "nein")
    out["unbekannt"] = button(c("#8a94a6"), glyph="?")
    out["pfeil_links"] = button(c("#b07a44"), glyph="<")
    out["pfeil_rechts"] = button(c("#b07a44"), glyph=">")

    s = Sprite()
    s.rect(3, 8, 12, 14, c("#f2e6cc"))
    s.poly([(1.5, 8.5), (8, 2), (14.5, 8.5)], c("#d0483a"))
    s.rect(7, 10, 8, 14, c("#8a5a32"))
    s.rect(4, 10, 5, 11, c("#8ec8e8"))
    s.rect(10, 10, 11, 11, c("#8ec8e8"))
    s.rect(11, 3, 12, 6, c("#8a8078"))
    out["haus"] = s

    s = Sprite()
    s.rect(2, 7, 13, 14, c("#efe2c4"))
    s.poly([(1, 7.5), (7.5, 3), (14, 7.5)], c("#5a7bb5"))
    s.rect(7, 1, 7, 4, c("#6a5a4a"))
    s.rect(8, 1, 10, 2, c("#e07b39"))
    s.ellipse(7.5, 9.5, 1.6, 1.6, c("#fbf6ea"))
    s.set(7, 9, c("#3a3030"), keep=True)
    s.rect(6, 12, 9, 14, c("#8a5a32"))
    s.rect(3, 9, 4, 10, c("#8ec8e8"))
    s.rect(11, 9, 12, 10, c("#8ec8e8"))
    out["dorf"] = s

    s = Sprite()
    s.rect(1, 4, 14, 11, c("#f6ecd2"))
    s.rect(1, 4, 14, 5, c("#d0483a"))
    s.line(3, 8, 9, 8, c("#a89a7e"), keep=True)
    s.line(3, 10, 7, 10, c("#a89a7e"), keep=True)
    s.ellipse(12, 9, 1.2, 1.2, None)
    s.set(12, 9, None)
    s.set(11, 9, c("#c8b896"), keep=True)
    out["fahrkarte"] = s

    def umschlag():
        s = Sprite()
        papier, falz = c("#f6ecd2"), c("#c8b28a")
        s.rect(1, 4, 14, 12, papier)
        s.poly([(1, 4.5), (7.5, 9.2), (14, 4.5)], c("#ebdcb8"))
        s.line(1, 4, 7, 8, falz, keep=True)
        s.line(8, 8, 14, 4, falz, keep=True)
        s.line(1, 12, 5, 9, falz, keep=True)
        s.line(14, 12, 10, 9, falz, keep=True)
        s.ellipse(7.5, 8.6, 1.5, 1.5, c("#d0483a"))
        s.set(7, 8, c("#f08a7a"), keep=True)
        return s

    out["brief"] = umschlag()
    s = umschlag()
    s.rect(9, 9, 15, 15, c("#5a9ad8"))
    s.rect(11, 9, 12, 15, c("#ffd84a"))
    s.rect(9, 11, 15, 12, c("#ffd84a"))
    s.ellipse(10.5, 8.2, 1.2, 0.9, c("#ffd84a"))
    s.ellipse(13, 8.2, 1.2, 0.9, c("#ffd84a"))
    out["brief_geschenk"] = s

    s = Sprite()
    soil, crack = c("#7a5a3a", 150), c("#3e2a18")
    s.ellipse(8, 8, 4.2, 3.6, soil)
    for i, a in enumerate((-90, -18, 54, 126, 198)):
        rad = math.radians(a)
        length = 6.6 if i % 2 == 0 else 5.6
        x1, y1 = 8 + math.cos(rad) * length, 8 + math.sin(rad) * length
        s.line(8, 8, x1, y1, crack, keep=True)
        side = rad + math.pi / 2
        s.line(8 + math.cos(side) * 0.8, 8 + math.sin(side) * 0.8, 8 + math.cos(rad) * length * 0.55,
               8 + math.sin(rad) * length * 0.55, crack, keep=True)
    s.rect(7, 7, 8, 8, c("#24160c"))
    out["grabstelle"] = s

    # Bauprojekte: eingerollter Bauplan mit Grundriss
    s = Sprite()
    blau, linie = c("#4a78b8"), c("#d8e8f8")
    s.rect(2, 3, 13, 12, blau)
    s.ellipse(2.5, 7.5, 1.6, 4.8, dark(blau, 0.15))
    s.ellipse(13.5, 7.5, 1.6, 4.8, dark(blau, 0.15))
    s.line(5, 5, 10, 5, linie, keep=True)
    s.line(5, 5, 5, 10, linie, keep=True)
    s.line(10, 5, 10, 10, linie, keep=True)
    s.line(5, 10, 10, 10, linie, keep=True)
    s.line(7, 7, 8, 7, linie, keep=True)
    out["bauplan"] = s

    # Stadt-Charta: Pergament mit rotem Siegel
    s = Sprite()
    perg = c("#f2e2b8")
    s.rect(3, 2, 12, 13, perg)
    s.rect(2, 1, 13, 2, dark(perg, 0.12))
    s.rect(2, 13, 13, 14, dark(perg, 0.12))
    for y in (4, 6, 8):
        s.line(5, y, 10, y, c("#a89a7e"), keep=True)
    s.ellipse(10, 11, 2.2, 2.2, c("#c83a3a"))
    s.set(10, 11, c("#f07a6a"), keep=True)
    out["charta"] = s

    # Stadtbericht: Klemmbrett mit Pfotenabdruck
    s = Sprite()
    s.rect(3, 2, 12, 14, c("#a8743e"))
    s.rect(4, 4, 11, 13, c("#fbf6ea"))
    s.rect(6, 1, 9, 3, c("#8a94a6"))
    pfote = c("#e07b39")
    s.rect(7, 5, 8, 5, pfote)
    s.rect(5, 6, 6, 7, pfote)
    s.rect(9, 6, 10, 7, pfote)
    s.rect(6, 9, 9, 12, pfote)
    s.rect(5, 10, 10, 11, pfote)
    out["stadtbericht"] = s

    # Bauwerke: kleiner Springbrunnen
    s = Sprite()
    stein, wasser = c("#a8a8b0"), c("#5aa8e8")
    s.rect(2, 11, 13, 14, stein)
    s.rect(3, 11, 12, 12, wasser)
    s.rect(7, 5, 8, 11, stein)
    s.ellipse(7.5, 4, 3.4, 1.4, wasser)
    s.dots([(3, 6), (12, 6), (4, 8), (11, 8)], light(wasser, 0.2))
    out["bauwerke"] = s

    # Möbelkatalog: Momos Heft mit einem kleinen Sofa auf dem Umschlag
    s = Sprite()
    deckel, seiten = c("#d9744a"), c("#f6ecd2")
    s.rect(3, 2, 13, 13, deckel)
    s.rect(4, 13, 13, 14, seiten)
    s.rect(2, 2, 3, 14, dark(deckel, 0.25))
    polster, kissen = c("#fbf6ea"), c("#f4b6c2")
    s.rect(6, 5, 10, 7, polster)
    s.rect(5, 7, 5, 10, polster)
    s.rect(11, 7, 11, 10, polster)
    s.rect(6, 8, 10, 9, kissen)
    s.rect(6, 10, 10, 10, dark(polster, 0.15))
    s.set(5, 11, c("#6a4226"))
    s.set(11, 11, c("#6a4226"))
    out["katalog"] = s
    return {k: finish(v, shade=k not in ("grabstelle",), outline=k != "grabstelle") for k, v in out.items()}


# ---- Inhalte lesen ----------------------------------------------------------------------------
def catalog() -> dict[str, dict]:
    """Alle Gegenstände aus kreaturen.yml und items.yml: id → {name, gruppe}."""
    kre = yaml.safe_load((RES / "kreaturen.yml").read_text("utf-8"))
    items = yaml.safe_load((RES / "items.yml").read_text("utf-8"))
    out = {}
    for group in ("fische", "insekten"):
        for k, v in kre[group].items():
            out[k] = {"name": v["name"], "gruppe": group}
    for group in ("fossilien", "kram", "werkzeug", "gui"):
        for k, v in (items.get(group) or {}).items():
            out[k] = {"name": v["name"], "gruppe": group}
    return out


def draw_all() -> dict[str, Image.Image]:
    imgs = {}
    for fn in (draw_fish, draw_bugs, draw_fossils, draw_misc, draw_gui):
        imgs.update(fn())
    return imgs


# ---- Ausgabe -----------------------------------------------------------------------------------
def write_java(assets: Path, imgs: dict[str, Image.Image], cat: dict[str, dict]):
    tex = assets / NS / "textures" / "item"
    models = assets / NS / "models" / "item"
    defs = assets / NS / "items"
    for d in (tex, models, defs):
        if d.exists():
            for f in d.iterdir():
                if f.is_file():                # Unterordner (moebel/) schreibt tools/pack/moebel.py
                    f.unlink()
        d.mkdir(parents=True, exist_ok=True)
    for key, img in sorted(imgs.items()):
        img.save(tex / f"{key}.png")
        parent = "minecraft:item/handheld" if cat[key]["gruppe"] == "werkzeug" else "minecraft:item/generated"
        (models / f"{key}.json").write_text(json.dumps(
            {"parent": parent, "textures": {"layer0": f"{NS}:item/{key}"}}, indent=2) + "\n", "utf-8")
        (defs / f"{key}.json").write_text(json.dumps(
            {"model": {"type": "minecraft:model", "model": f"{NS}:item/{key}"}}, indent=2) + "\n", "utf-8")


def write_bedrock(out: Path, imgs: dict[str, Image.Image]):
    tex = out / "textures" / "items" / NS
    tex.mkdir(parents=True, exist_ok=True)
    data = {}
    for key, img in sorted(imgs.items()):
        img.save(tex / f"{key}.png")
        data[f"{NS}.{key}"] = {"textures": f"textures/items/{NS}/{key}"}
    (out / "textures" / "item_texture.json").write_text(json.dumps(
        {"resource_pack_name": NS, "texture_name": "atlas.items", "texture_data": data}, indent=2) + "\n", "utf-8")


def geyser_mapping(cat: dict[str, dict], extra: list[dict] = ()) -> dict:
    """Geyser Custom Items, Mapping-Format 2: ein Eintrag pro Item-Modell auf dem Grundgegenstand.

    extra: weitere fertige Einträge, z. B. die Möbel aus tools/pack/moebel.py."""
    defs = []
    for key in sorted(cat):
        entry = {
            "type": "definition",
            "model": f"{NS}:{key}",
            "bedrock_identifier": f"{NS}:{key}",
            "display_name": cat[key]["name"],
            "bedrock_options": {"icon": f"{NS}.{key}", "allow_offhand": True,
                                "display_handheld": cat[key]["gruppe"] == "werkzeug"},
        }
        defs.append(entry)
    return {"format_version": 2, "items": {BASE_ITEM: defs + list(extra)}}


def write_geyser(dist: Path, cat: dict[str, dict], extra: list[dict] = ()) -> Path:
    mapping = json.dumps(geyser_mapping(cat, extra), ensure_ascii=False, indent=2) + "\n"
    out = dist / "geyser" / "pfotenhain_items.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(mapping, "utf-8")
    res = RES / "geyser" / "pfotenhain_items.json"
    res.parent.mkdir(parents=True, exist_ok=True)
    res.write_text(mapping, "utf-8")
    return out


def preview(imgs: dict[str, Image.Image], cat: dict[str, dict], out: Path, scale=5):
    """Übersichtsbild aller Gegenstände, nach Gruppen sortiert."""
    from PIL import ImageFont
    from .hud import FONT_FILE  # Varela Round aus dem Projekt
    font = ImageFont.truetype(str(FONT_FILE), 13)
    head = ImageFont.truetype(str(FONT_FILE), 18)
    groups = ["fische", "insekten", "fossilien", "kram", "werkzeug", "gui"]
    titles = {"fische": "Fische", "insekten": "Insekten", "fossilien": "Fossilien", "kram": "Kram",
              "werkzeug": "Werkzeug", "gui": "Menü-Symbole"}
    cols, cell_w, cell_h = 9, 112, 112
    rows = []
    for g in groups:
        keys = [k for k in cat if cat[k]["gruppe"] == g]
        if not keys:
            continue
        rows.append(("title", g))
        for i in range(0, len(keys), cols):
            rows.append(("items", keys[i:i + cols]))
    height = sum(34 if r[0] == "title" else cell_h for r in rows) + 20
    img = Image.new("RGBA", (cols * cell_w + 20, height), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    y = 10
    for kind, val in rows:
        if kind == "title":
            d.text((14, y + 6), titles[val], font=head, fill=(122, 82, 54, 255))
            y += 34
            continue
        for i, key in enumerate(val):
            x = 10 + i * cell_w
            d.rounded_rectangle((x + 6, y + 2, x + cell_w - 6, y + cell_h - 6), radius=12,
                                fill=(244, 234, 212, 255))
            icon = imgs[key].resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
            img.alpha_composite(icon, (x + (cell_w - 16 * scale) // 2, y + 4))
            name = cat[key]["name"]
            w = d.textlength(name, font=font)
            if w > cell_w - 10:
                name = name[:12] + "…"
                w = d.textlength(name, font=font)
            d.text((x + (cell_w - w) / 2, y + 16 * scale + 6), name, font=font, fill=(90, 62, 40, 255))
        y += cell_h
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


def build(assets: Path, bedrock_out: Path | None, dist: Path, extra_geyser: list[dict] = ()) -> dict[str, Image.Image]:
    """Wird von tools.pack.build aufgerufen. extra_geyser: Möbel-Einträge für die Geyser-Zuordnung."""
    cat = catalog()
    imgs = draw_all()
    missing = sorted(set(cat) - set(imgs))
    extra = sorted(set(imgs) - set(cat))
    if missing:
        raise SystemExit(f"Kein Bild für: {', '.join(missing)}")
    if extra:
        raise SystemExit(f"Bild ohne Eintrag in kreaturen.yml/items.yml: {', '.join(extra)}")
    write_java(assets, imgs, cat)
    if bedrock_out is not None:
        write_bedrock(bedrock_out, imgs)
    write_geyser(dist, cat, extra_geyser)
    preview(imgs, cat, ROOT / "docs" / "bilder" / "gegenstaende.png")
    return imgs


def main():
    cat = catalog()
    imgs = draw_all()
    preview(imgs, cat, ROOT / "docs" / "bilder" / "gegenstaende.png")
    print(f"{len(imgs)} Bilder, Vorschau: docs/bilder/gegenstaende.png")


if __name__ == "__main__":
    main()
