"""Furry-Skins für die Figuren von Pfotenhain (64×64, Spieler-Format, alles eigene Pixelkunst).

Jede Figur wird aus Gesichts-Raster (8×8), Fell, Kleidung und Extras (Ohren, Geweih, Brille,
Schweif auf dem Rücken …) zusammengesetzt. Aufruf über tools.pack.build oder direkt:
    python -m tools.pack.skins   -> Skins + Vorschau (dist/vorschau/figuren.png)
"""
from __future__ import annotations

import hashlib
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "resourcepack" / "assets" / "pfotenhain" / "textures" / "entity" / "npc"
PREVIEW = ROOT / "dist" / "vorschau" / "figuren.png"
DOC_IMAGES = ROOT / "docs" / "bilder"


# ---- Skin-Geometrie ------------------------------------------------------------------------------

def _faces(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def _parts(arm: int):
    return {
        "head": _faces(0, 0, 8, 8, 8), "hat": _faces(32, 0, 8, 8, 8),
        "body": _faces(16, 16, 8, 12, 4), "jacket": _faces(16, 32, 8, 12, 4),
        "rarm": _faces(40, 16, arm, 12, 4), "rsleeve": _faces(40, 32, arm, 12, 4),
        "larm": _faces(32, 48, arm, 12, 4), "lsleeve": _faces(48, 48, arm, 12, 4),
        "rleg": _faces(0, 16, 4, 12, 4), "rpants": _faces(0, 32, 4, 12, 4),
        "lleg": _faces(16, 48, 4, 12, 4), "lpants": _faces(0, 48, 4, 12, 4),
    }


def _rgb(c: str) -> tuple[int, int, int, int]:
    c = c.lstrip("#")
    return int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255


def _shade(c: str, f: float) -> str:
    r, g, b, _ = _rgb(c)
    k = lambda x: max(0, min(255, round(x * f)))
    return f"#{k(r):02x}{k(g):02x}{k(b):02x}"


class Skin:
    FACE_LIGHT = {"top": 1.05, "bottom": 0.86, "right": 0.95, "left": 0.95, "front": 1.0, "back": 0.97}

    def __init__(self, sid: str, slim: bool):
        self.id = sid
        self.slim = slim
        self.arm = 3 if slim else 4
        self.p = _parts(self.arm)
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    def _noise(self, x, y) -> float:
        h = hashlib.blake2b(f"{self.id}:{x}:{y}".encode(), digest_size=2).digest()
        return 1.0 + ((h[0] / 255.0) - 0.5) * 0.07

    def px(self, part, face, x, y, color, light=True, noise=True):
        if color is None:
            return
        u, v, w, h = self.p[part][face]
        if not (0 <= x < w and 0 <= y < h):
            return
        f = (self.FACE_LIGHT[face] if light else 1.0) * (self._noise(u + x, v + y) if noise else 1.0)
        self.img.putpixel((u + x, v + y), _rgb(_shade(color, f)))

    def size(self, part, face):
        return self.p[part][face][2:]

    def fill(self, part, face, color, rows=None, cols=None, **kw):
        w, h = self.size(part, face)
        for y in rows if rows is not None else range(h):
            for x in cols if cols is not None else range(w):
                self.px(part, face, x, y, color, **kw)

    def fill_all(self, part, color, rows=None):
        """Alle Seiten eines Körperteils; rows gilt für die Seitenflächen (oben/unten ausgenommen)."""
        for face in ("front", "back", "left", "right"):
            self.fill(part, face, color, rows=rows)
        if rows is None or 0 in rows:
            self.fill(part, "top", color)
        h = self.size(part, "front")[1]
        if rows is None or (h - 1) in rows:
            self.fill(part, "bottom", color)

    def grid(self, part, face, rows: list[str], pal: dict[str, str], **kw):
        for y, line in enumerate(rows):
            for x, ch in enumerate(line.replace(" ", "")):
                if ch != ".":
                    self.px(part, face, x, y, pal[ch], **kw)

    def save(self, path: Path):
        path.parent.mkdir(parents=True, exist_ok=True)
        self.img.save(path, optimize=True)


# ---- Bausteine -----------------------------------------------------------------------------------

def head(sk: Skin, face: list[str], pal: dict, fur: str, top: list[str] | None = None, back: str | None = None,
         sides: dict | None = None):
    sk.fill_all("head", fur)
    sk.grid("head", "front", face, pal, light=False)
    if top:
        sk.grid("head", "top", top, pal)
    if back:
        sk.fill("head", "back", back)
    for face_name, rows in (sides or {}).items():
        sk.grid("head", face_name, rows, pal)


def torso(sk: Skin, shirt: str, pants: str, waist: int = 9, inner: str | None = None, neck: str = "v",
          buttons: str | None = None, belt: str | None = None, buckle: str | None = None):
    for y in range(12):
        c = shirt if y < waist else pants
        for face in ("front", "back", "left", "right"):
            sk.fill("body", face, c, rows=[y])
    sk.fill("body", "top", shirt)
    sk.fill("body", "bottom", pants)
    if inner and neck == "v":
        for x, y in ((2, 0), (3, 0), (4, 0), (5, 0), (3, 1), (4, 1)):
            sk.px("body", "front", x, y, inner)
    elif inner and neck == "round":
        for x in range(2, 6):
            sk.px("body", "front", x, 0, inner)
    if buttons:
        for y in range(2, waist, 2):
            sk.px("body", "front", 4, y, buttons)
    if belt:
        for face in ("front", "back", "left", "right"):
            sk.fill("body", face, belt, rows=[waist])
        if buckle:
            sk.px("body", "front", 3, waist, buckle)
            sk.px("body", "front", 4, waist, buckle)


def apron(sk: Skin, color: str, top: int = 3, straps: bool = True, pocket: str | None = None):
    for y in range(top, 12):
        for x in range(1, 7):
            sk.px("body", "front", x, y, color)
    if straps:
        for y in range(0, top):
            sk.px("body", "front", 1, y, color)
            sk.px("body", "front", 6, y, color)
            sk.px("body", "back", 1, y, color)
            sk.px("body", "back", 6, y, color)
        sk.fill("body", "back", color, rows=[top + 3], cols=range(0, 8))  # Schleife hinten
    if pocket:
        for x in range(3, 5):
            sk.px("body", "front", x, top + 4, pocket)
            sk.px("body", "front", x, top + 5, pocket)


def strap(sk: Skin, color: str, bag: str | None = None):
    """Umhängeriemen von der rechten Schulter zur linken Hüfte (vorne und hinten)."""
    for y in range(0, 10):
        x = round(y * 7 / 9)
        sk.px("body", "front", x, y, color)
        sk.px("body", "back", 7 - x, y, color)
    if bag:
        for y in range(8, 11):
            for x in range(5, 8):
                sk.px("body", "front", x, y, bag)


def arms(sk: Skin, sleeve: str, fur: str, paw: str, sleeve_rows: int = 9, cuff: str | None = None):
    for part in ("rarm", "larm"):
        sk.fill_all(part, fur)
        sk.fill_all(part, sleeve, rows=range(0, sleeve_rows))
        if cuff and sleeve_rows > 0:
            sk.fill_all(part, cuff, rows=[sleeve_rows - 1])
        sk.fill_all(part, paw, rows=[11])
        sk.fill(part, "bottom", paw)


def legs(sk: Skin, pants: str, fur: str, shoe: str, pants_rows: int = 9, shoe_rows: int = 2):
    for part in ("rleg", "lleg"):
        sk.fill_all(part, fur)
        sk.fill_all(part, pants, rows=range(0, pants_rows))
        sk.fill_all(part, shoe, rows=range(12 - shoe_rows, 12))
        sk.fill(part, "bottom", shoe)


def tail(sk: Skin, colors: list[str], start: int = 7, length: int = 12):
    """Schweif auf dem Rücken: hängt ab `start` (Körperzeile) bis `length` Zeilen die Beine hinunter.
    colors: von der Wurzel bis zur Spitze."""
    n = len(colors)
    total = 12 - start + length
    for i, y in enumerate(range(start, 12)):
        c = colors[min(n - 1, i * n // total)]
        for x in range(2, 6):
            sk.px("body", "back", x, y, c)
    for i, y in enumerate(range(0, length)):
        c = colors[min(n - 1, (12 - start + i) * n // total)]
        # von hinten gesehen: linkes Bein links, Innenseiten liegen nebeneinander
        sk.px("lleg", "back", 2, y, c)
        sk.px("lleg", "back", 3, y, c)
        sk.px("rleg", "back", 0, y, c)
        sk.px("rleg", "back", 1, y, c)


def hat_ring(sk: Skin, color: str, rows=(0, 1), front: bool = True):
    for face in ("left", "right", "back") + (("front",) if front else ()):
        sk.fill("hat", face, color, rows=list(rows))
    sk.fill("hat", "top", color)


# ---- Gemeinsame Gesichtsfarben -------------------------------------------------------------------

EYE = "#21150f"
SHINE = "#ffffff"


def P(**kw) -> dict:
    base = {"E": EYE, "W": SHINE}
    base.update(kw)
    return base


# ---- Figuren -------------------------------------------------------------------------------------

def mira() -> Skin:
    sk = Skin("mira", slim=True)
    fur, light, dark, pink = "#e9bf86", "#fbeed6", "#c48a52", "#f0a39a"
    pal = P(F=fur, L=light, D=dark, K=pink, N="#3a2418")
    head(sk, [
        "K D F F F F D K",
        "K K F F F F K K",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "F L L N N L L F",
        "F F L L L L F F",
        "F F F L L F F F",
    ], pal, fur, top=[
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "D D F F F F D D",
        "D K F F F F K D",
        "D K F F F F K D",
        "K K F F F F K K",
    ], sides={"right": ["F F F F D D K K", "F F F F F D K K"], "left": ["K K D D F F F F", "K K D F F F F F"]})
    # große Fennek-Ohren auf der Hutebene
    sk.grid("hat", "front", ["K . . . . . . K", "D . . . . . . D"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ". . . . . . . .", "D . . . . . . D", "K D . . . . D K", "K K . . . . K K"], pal)
    teal, teal_d, white, orange = "#3f8f8a", "#2f706c", "#f4f1ea", "#e07b39"
    torso(sk, teal, "#6b4a35", waist=9, inner=white, neck="v", buttons="#cfe3d9")
    sk.px("body", "front", 3, 1, orange)
    sk.px("body", "front", 4, 1, orange)
    sk.px("body", "front", 4, 2, orange)
    for y in (3, 5, 7):
        sk.px("body", "front", 1, y, teal_d)
    arms(sk, teal, fur, light, sleeve_rows=9, cuff=white)
    legs(sk, "#6b4a35", fur, light, pants_rows=3, shoe_rows=1)
    tail(sk, [fur, fur, fur, fur, light, "#3b2a1e"])
    return sk


def _rote_panda(sid: str, fur: str, ring: str, slim: bool) -> tuple[Skin, dict]:
    sk = Skin(sid, slim=slim)
    white, dark, tear = "#f6efe6", "#4a2418", "#86361f"
    pal = P(F=fur, L=white, D=dark, T=tear, N="#1d120c")
    head(sk, [
        "L D F F F F D L",
        "D F F F F F F D",
        "F L F F F F L F",
        "F W E F F W E F",
        "T E E L L E E T",
        "L T L N N L T L",
        "L L L L L L L L",
        "F L L L L L L F",
    ], pal, fur, top=[
        "F F F F F F F F", "F F F F F F F F", "F F F F F F F F", "F F F F F F F F",
        "F F F F F F F F", "L F F F F F F L", "L D F F F F D L", "L L F F F F L L",
    ], sides={"right": ["F F F F F L L L", "F F F F F F L D"], "left": ["L L L F F F F F", "D L F F F F F F"]})
    return sk, {"dark": dark, "fur": fur, "white": white, "tail": [fur, ring, fur, ring, fur, ring, fur, ring, dark]}


def kiko() -> Skin:
    sk, c = _rote_panda("kiko", "#b8502e", "#e0915c", slim=False)
    torso(sk, "#efe3c8", "#5b4636", waist=9, inner=c["white"], neck="round")
    apron(sk, "#4f7a3a", top=3, pocket="#3d6030")
    sk.px("body", "front", 2, 4, "#f2d06b")  # Namensschild
    sk.px("body", "front", 3, 4, "#f2d06b")
    arms(sk, "#efe3c8", c["dark"], "#2c140c", sleeve_rows=4)
    legs(sk, "#5b4636", c["dark"], "#2c140c", pants_rows=7, shoe_rows=1)
    tail(sk, c["tail"], start=7, length=11)
    return sk


def momo() -> Skin:
    sk, c = _rote_panda("momo", "#c9663a", "#eaa06c", slim=True)
    torso(sk, "#f5e9b8", "#f5e9b8", waist=12, inner=c["white"], neck="round")
    apron(sk, "#d98fa0", top=4, pocket="#c77186")
    sk.grid("hat", "front", [". . . . . . K Y"], {"K": "#e86a9a", "Y": "#f7d34a"})  # Blumenspange
    sk.grid("hat", "left", ["Y K . . . . . ."], {"K": "#e86a9a", "Y": "#f7d34a"})
    arms(sk, "#f5e9b8", c["dark"], "#2c140c", sleeve_rows=3)
    legs(sk, "#f5e9b8", c["dark"], "#2c140c", pants_rows=3, shoe_rows=1)
    tail(sk, c["tail"], start=8, length=10)
    return sk


def otto() -> Skin:
    sk = Skin("otto", slim=False)
    fur, hi, beak, beak_l = "#272a36", "#3e4356", "#5c5f68", "#80848d"
    pal = P(F=fur, H=hi, B=beak, C=beak_l, E="#08090c", W="#dfe5f0")
    head(sk, [
        "F F F F F F F F",
        "F H F F F F H F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F C C C C F F",
        "F F F B B F F F",
        "F H F B B F H F",
    ], pal, fur, top=["H F F H F F H F"] * 8)
    blue, gold = "#3c5a99", "#e0b84a"
    hat_ring(sk, blue)
    sk.grid("hat", "front", ["S S S S S S S S", "S S S Y Y S S S"], {"S": blue, "Y": gold})
    torso(sk, blue, "#2f3240", waist=9, inner=fur, neck="v", buttons=gold, belt="#1e2029")
    for y in range(2, 8):
        sk.px("body", "front", 3, y, "#33508a")
    strap(sk, "#7a4e2d", bag="#8c5a33")
    sk.px("body", "front", 6, 9, gold)  # Postbrief-Abzeichen auf der Tasche
    arms(sk, blue, fur, fur, sleeve_rows=10, cuff=gold)
    legs(sk, "#2f3240", fur, "#4a4d55", pants_rows=10, shoe_rows=2)
    tail(sk, [fur, hi, fur, hi], start=8, length=5)
    return sk


def rowan() -> Skin:
    sk = Skin("rowan", slim=False)
    fur, light, dark, antler, snout = "#8a5a35", "#ead8be", "#5b3a22", "#dcc6a2", "#6a4328"
    pal = P(F=fur, L=light, D=dark, A=antler, S=snout, N="#1e130c")
    head(sk, [
        "D F F F F F F D",
        "F F F F F F F F",
        "F L L F F L L F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F S N N S F F",
        "F F S S S S F F",
        "F F F S S F F F",
    ], pal, fur, sides={"right": ["F F F F F D D L", "F F F F F F D D"], "left": ["L D D F F F F F", "D D F F F F F F"]})
    # Geweih (Hutebene)
    sk.grid("hat", "front", ["A A . . . . A A", "A . . . . . . A"], pal)
    sk.grid("hat", "top", [
        ". A . . . . A .", "A A . . . . A A", ". A . . . . A .", ". A A . . A A .",
        ". . A . . A . .", ". A A . . A A .", "A A . . . . A A", "A . . . . . . A",
    ], pal)
    sk.grid("hat", "right", ["A A . . . . A A", ". A . . . . . A"], pal)
    sk.grid("hat", "left", ["A A . . . . A A", "A . . . . . A ."], pal)
    blue, gold = "#3f5f9a", "#d4a84b"
    torso(sk, blue, "#4a3426", waist=9, inner=light, neck="v", belt=dark, buckle=gold)
    for face in ("front", "back", "left", "right"):
        sk.fill("body", face, gold, rows=[8])
    strap(sk, "#6b4223")
    arms(sk, blue, fur, dark, sleeve_rows=10, cuff=gold)
    legs(sk, "#4a3426", fur, "#3a2a1e", pants_rows=8, shoe_rows=4)
    tail(sk, [fur, light, light], start=9, length=2)
    return sk


def juniper() -> Skin:
    sk = Skin("juniper", slim=True)
    skin, light, dark, mouth = "#d79f86", "#f0c9b4", "#b8806a", "#7a4a3a"
    pal = P(F=skin, L=light, D=dark, M=mouth)
    head(sk, [
        "F F F F F F F F",
        "F F D F F D F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F F F F F F F",
        "D F F F F F F D",
        "M F F F F F F M",
        "L M M M M M M L",
    ], pal, skin, top=["F D F F F F D F", "F F F D F F F F", "D F F F F F D F", "F F F F D F F F"] * 2,
        sides={"right": [".", "F F D F F F F F", ".", ". . . . D F F F"], "left": [".", "F F F F F D F F", ".", "F F F D F F F F"]})
    leaf, leaf_d, stem = "#7cc35a", "#4f9a3c", "#5d8a3a"
    sk.grid("hat", "top", [". . . . . . . .", ". . . . . . . .", ". . . . . . . .", ". . . A B . . .",
                           ". . A A S B . .", ". . . . S . . .", ". . . . . . . .", ". . . . . . . ."],
            {"A": leaf, "B": leaf_d, "S": stem})
    sk.grid("hat", "front", [". . . A S B . ."], {"A": leaf, "B": leaf_d, "S": stem})
    for face, x in (("left", 6), ("right", 1)):
        sk.px("head", face, x, 4, "#e87a9a")  # kleine Blüte hinterm Ohr

    green, green_d, shirt = "#5a8f4e", "#467238", "#efe6cf"
    torso(sk, shirt, green, waist=5, inner=light, neck="round")
    for y in range(3, 12):
        for x in range(1, 7):
            sk.px("body", "front", x, y, green)
    for y in range(0, 3):
        sk.px("body", "front", 2, y, green)
        sk.px("body", "front", 5, y, green)
    sk.px("body", "front", 2, 4, "#e3c27a")
    sk.px("body", "front", 5, 4, "#e3c27a")
    for x in range(3, 5):
        for y in (6, 7):
            sk.px("body", "front", x, y, green_d)
    arms(sk, shirt, skin, "#c9b37a", sleeve_rows=5)
    for part in ("rarm", "larm"):
        sk.fill_all(part, "#c9b37a", rows=[9, 10, 11])
    legs(sk, green, skin, "#6b4a30", pants_rows=9, shoe_rows=3)
    return sk


def bruno() -> Skin:
    sk = Skin("bruno", slim=False)
    grey, black, white = "#7d7f86", "#26262a", "#efeee8"
    pal = P(F=grey, B=black, L=white, E="#3a2a20", N="#141416")
    head(sk, [
        "L B B L L B B L",
        "L B B L L B B L",
        "L B B L L B B L",
        "L W B L L W B L",
        "L B B L L B B L",
        "L L L N N L L L",
        "L L L L L L L L",
        "F L L L L L L F",
    ], pal, grey, top=[
        "F B B L L B B F", "F B B L L B B F", "F B B L L B B F", "F B B L L B B F",
        "F B B L L B B F", "F B B L L B B F", "L B B L L B B L", "L B B L L B B L",
    ], sides={"right": ["F F F F F F L L", "F F F F F L L L"], "left": ["L L F F F F F F", "L L L F F F F F"]})
    red, red_d, denim = "#a83a32", "#7a2822", "#3b5a78"
    torso(sk, red, denim, waist=9, inner=white, neck="v")
    for y in range(12):
        for x in range(8):
            if (x + y) % 3 == 0 and y < 9:
                sk.px("body", "front", x, y, red_d)
                sk.px("body", "back", x, y, red_d)
    for y in range(3, 12):
        for x in range(1, 7):
            sk.px("body", "front", x, y, denim)
    for y in range(0, 3):
        sk.px("body", "front", 1, y, denim)
        sk.px("body", "front", 6, y, denim)
    sk.px("body", "front", 1, 3, "#c9c9c9")
    sk.px("body", "front", 6, 3, "#c9c9c9")
    for face in ("front", "back", "left", "right"):
        sk.fill("body", face, "#6b4a30", rows=[9])
    sk.px("body", "front", 6, 10, "#9aa0a8")  # Hammer am Gürtel
    sk.px("body", "front", 6, 11, "#6b4a30")
    arms(sk, red, grey, black, sleeve_rows=7, cuff=red_d)
    legs(sk, denim, grey, "#5a3e2a", pants_rows=10, shoe_rows=2)
    tail(sk, [grey, grey, white], start=9, length=3)
    return sk


def tamsin() -> Skin:
    sk = Skin("tamsin", slim=True)
    fur, plate, light = "#b49a86", "#8f7766", "#d8c3b2"
    pal = P(F=fur, D=plate, L=light, N="#3a2a22", G="#c9a35a")
    head(sk, [
        "D F D F F D F D",
        "F D F D D F D F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "F F L L L L F F",
        "F F L N N L F F",
        "F F F L L F F F",
    ], pal, fur, top=["D D D D D D D D", "F F F F F F F F"] * 4, back=plate)
    sk.grid("hat", "front", [". . . . . . . .", ". . . . . . . .", ". . . . . . . .", "G . . G G . . G",
                             "G . . G . . . G"], pal)
    coat, sweater = "#f2f2ee", "#4b8a8c"
    torso(sk, sweater, "#5a5e66", waist=9, inner=light, neck="round")
    for y in range(12):
        for x in (0, 1, 2, 5, 6, 7):
            sk.px("body", "front", x, y, coat)
        for face in ("back", "left", "right"):
            sk.fill("body", face, coat, rows=[y])
    sk.px("body", "front", 1, 4, "#4a6fb5")  # Stift in der Brusttasche
    sk.px("body", "front", 1, 5, "#d6d6d0")
    sk.px("body", "front", 2, 5, "#d6d6d0")
    for y in range(2, 8):
        sk.px("body", "front", 3, y, "#3d7577")
    arms(sk, coat, fur, plate, sleeve_rows=10)
    legs(sk, "#5a5e66", fur, "#6b4a30", pants_rows=10, shoe_rows=2)
    for part in ("rpants", "lpants"):
        for face in ("front", "left", "right", "back"):
            sk.fill(part, face, coat, rows=[0, 1, 2])
    return sk


def sasha() -> Skin:
    sk = Skin("sasha", slim=True)
    fur, spot, light, eye = "#e7e4dc", "#5d5f66", "#f7f6f2", "#8fc49c"
    pal = P(F=fur, D=spot, L=light, I=eye, N="#d48f95")
    head(sk, [
        "D F F D F F F D",
        "F F D F F D F F",
        "F F F F F F F F",
        "F I E F F E I F",
        "F I I F F I I F",
        "L L L N N L L L",
        "F L L L L L L F",
        "F F L L L L F F",
    ], pal, fur, top=["F D F F F D F F", "F F F D F F F D", "D F F F D F F F", "F F D F F F D F"] * 2,
        back=None, sides={"right": ["F D F F F F D D", "F F F D F F F D", "D F F F F D F F"],
                          "left": ["D D F F F F D F", "D F F F D F F F", "F F D F F F F D"]})
    for x, y in ((1, 1), (5, 2), (2, 5), (6, 6), (3, 3)):
        sk.px("head", "back", x, y, spot)
    top_c, scarf1, scarf2 = "#7d8da6", "#e58fa5", "#4aa3a0"
    torso(sk, top_c, "#2c2d33", waist=9, inner=top_c, neck="round")
    for x in range(8):
        sk.px("body", "front", x, 0, scarf1 if x % 2 else scarf2)
        sk.px("body", "back", x, 0, scarf2 if x % 2 else scarf1)
    for y in range(1, 6):
        sk.px("body", "front", 5, y, scarf1 if y % 2 else scarf2)
    for face in ("left", "right"):
        sk.fill("body", face, scarf1, rows=[0])
    arms(sk, top_c, fur, light, sleeve_rows=10, cuff="#6b7a93")
    legs(sk, "#2c2d33", fur, "#4a3f3a", pants_rows=10, shoe_rows=2)
    tail(sk, [fur, spot, fur, fur, spot, fur, fur, spot, "#3e4046"], start=7)
    return sk


def penny() -> Skin:
    sk = Skin("penny", slim=True)
    fur, light, pink = "#e0a85a", "#fbf1de", "#f4a6a6"
    pal = P(F=fur, L=light, K=pink)
    head(sk, [
        "K F F F F F F K",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "L E E F F E E L",
        "L L L K K L L L",
        "L L L L L L L L",
        "F L L L L L L F",
    ], pal, fur, top=["F F F F F F F F"] * 5 + ["K F F F F F F K", "K K F F F F K K", "F F F F F F F F"])
    vest, shirt, bow = "#4e7d4a", "#f4f1ea", "#c0453a"
    torso(sk, shirt, "#3a3a48", waist=9, inner=light, neck="round")
    for y in range(1, 9):
        for x in (0, 1, 2, 5, 6, 7):
            sk.px("body", "front", x, y, vest)
        for face in ("back", "left", "right"):
            sk.fill("body", face, vest, rows=[y])
    for x, y in ((3, 1), (4, 1), (2, 1), (5, 1)):
        sk.px("body", "front", x, y, bow)
    sk.px("body", "front", 2, 4, "#e3b84a")
    sk.px("body", "front", 2, 6, "#e3b84a")
    arms(sk, shirt, fur, light, sleeve_rows=9)
    legs(sk, "#3a3a48", fur, "#5a3e2a", pants_rows=10, shoe_rows=2)
    return sk


def wilma() -> Skin:
    sk = Skin("wilma", slim=True)
    black, silver, eye = "#232326", "#d9d6cc", "#6a4a32"
    pal = P(F=black, S=silver, E=eye, W="#f0f0f0", N="#3c3c40")
    head(sk, [
        "S S S S S S S S",
        "S S S S S S S S",
        "F S S S S S S F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F F N N F F F",
        "F F F F F F F F",
        "F F F F F F F F",
    ], pal, black, top=["S S S S S S S S"] * 8, back=silver,
        sides={"right": ["S S S S S S S S", "S S S S S S S F", "F S S S S S F F"],
               "left": ["S S S S S S S S", "F S S S S S S S", "F F S S S S S F"]})
    honey, honey_d = "#e2b23a", "#c48d1c"
    torso(sk, black, "#3a3328", waist=9, inner=black)
    sk.fill("body", "back", silver, rows=range(0, 8))
    for face in ("left", "right"):
        sk.fill("body", face, silver, rows=range(0, 4))
    apron(sk, honey, top=3)
    for x, y in ((2, 5), (4, 5), (3, 7), (5, 7), (2, 9), (4, 9)):
        sk.px("body", "front", x, y, honey_d)  # Wabenmuster
    arms(sk, black, black, "#3c3c40", sleeve_rows=0)
    for part in ("rarm", "larm"):
        sk.fill(part, "back", silver, rows=range(0, 3))
    legs(sk, "#3a3328", black, "#2a221a", pants_rows=8, shoe_rows=2)
    tail(sk, [silver, black, black], start=8, length=4)
    return sk


def greta() -> Skin:
    sk = Skin("greta", slim=True)
    white, grey, beak = "#f2f1ec", "#cfcdc6", "#e98a2b"
    pal = P(F=white, H=grey, B=beak, C="#f6a64a")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F F E F F E F F",
        "F F F F F F F F",
        "F F C C C C F F",
        "F F B B B B F F",
        "H F F B B F F H",
    ], pal, white)
    leather, goggle, lens = "#7a4e2d", "#c9a35a", "#9fd0e6"
    hat_ring(sk, leather)
    sk.grid("hat", "front", ["S S S S S S S S", "G L L G G L L G"], {"S": leather, "G": goggle, "L": lens})
    sk.grid("hat", "left", ["S S S S S S S S", "G S S S S S S S"], {"S": leather, "G": goggle})
    sk.grid("hat", "right", ["S S S S S S S S", "S S S S S S S G"], {"S": leather, "G": goggle})
    scarf = "#c0453a"
    torso(sk, leather, "#8a7a52", waist=9, inner="#efe3c8", neck="v", buttons="#5a381f")
    for x in range(8):
        sk.px("body", "front", x, 0, "#efe3c8")
    for x, y in ((2, 1), (3, 1), (4, 1), (5, 1), (5, 2), (5, 3), (6, 4)):
        sk.px("body", "front", x, y, scarf)
    sk.fill("body", "back", scarf, rows=[0])
    arms(sk, leather, white, "#5a381f", sleeve_rows=11)
    legs(sk, "#8a7a52", white, "#4a321e", pants_rows=8, shoe_rows=4)
    tail(sk, [white, grey], start=10, length=1)
    return sk


def zara() -> Skin:
    sk = Skin("zara", slim=True)
    fur, spot, light, muzzle = "#c9a46a", "#5a4632", "#e8d6b0", "#7a6048"
    pal = P(F=fur, D=spot, L=light, M=muzzle, N="#1d140e")
    head(sk, [
        "D F F D D F F D",
        "F F F D D F F F",
        "F D F F F F D F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F M N N M F F",
        "F F M M M M F F",
        "F F F M W F F F",
    ], pal, fur, top=["F F F D D F F F"] * 8, back=None,
        sides={"right": ["D D F F F F D D", "F F F D F F F D", "F D F F F D F F"],
               "left": ["D D F F F F D D", "D F F F D F F F", "F F D F F F D F"]})
    for y in range(8):
        sk.px("head", "back", 3, y, spot)
        sk.px("head", "back", 4, y, spot)
    sk.px("hat", "right", 5, 3, "#f2c94c")  # Ohrring
    cloak, trim, pants = "#6f4a8a", "#d4a84b", "#3f2f4f"
    torso(sk, cloak, pants, waist=9, inner=light, neck="v", belt="#7a4e2d", buckle=trim)
    for y in range(0, 12):
        sk.px("body", "front", 0, y, trim)
        sk.px("body", "front", 7, y, trim)
    sk.px("body", "front", 6, 10, "#8c5a33")
    sk.px("body", "front", 5, 10, "#8c5a33")
    for y in range(9, 12):
        for face in ("back",):
            sk.fill("body", face, cloak, rows=[y])
    arms(sk, cloak, fur, spot, sleeve_rows=9, cuff=trim)
    legs(sk, pants, fur, "#3a2a1e", pants_rows=9, shoe_rows=3)
    tail(sk, [fur, spot, fur, spot, "#2e241a"], start=9, length=7)
    return sk



def elio() -> Skin:
    """Elio, ein Faultier, führt das Café Gemächlich: Barista-Schürze, Fliege, lange helle Krallen."""
    sk = Skin("elio", slim=False)
    fur, hell, face, mask = "#8f7a5e", "#a8937a", "#e8dcc2", "#4a3826"
    pal = P(F=fur, H=hell, L=face, D=mask, N="#2a1d14", M="#6a4a36")
    head(sk, [
        "F H F F H F F H",
        "F F L L L L F F",
        "F L L L L L L F",
        "D W E L L W E D",
        "D E E L L E E D",
        "L D L N N L D L",
        "L L M L L M L L",
        "F L L M M L L F",
    ], pal, fur, top=["F H F F H F F F", "F F F H F F H F", "H F F F F F F H", "F F H F F H F F"] * 2,
        sides={"right": ["F H F F F H F F", "F F F H F F F H", "D D F F F F F F", "L D F F F F F F"],
               "left": ["F F H F F F H F", "H F F F H F F F", "F F F F F F D D", "F F F F F F D L"]})
    for x, y in ((1, 2), (5, 1), (3, 5), (6, 6)):
        sk.px("head", "back", x, y, hell)
    shirt, apron_c, tie = "#efe6d2", "#2f5d4a", "#b5542f"
    torso(sk, shirt, "#4a3a2c", waist=9, inner=fur, neck="round")
    apron(sk, apron_c, top=2, pocket="#e8dcc2")
    for x in (2, 3, 4, 5):
        sk.px("body", "front", x, 0, tie if x in (2, 5) else "#8e3f22")
    sk.px("body", "front", 3, 1, tie)
    sk.px("body", "front", 4, 1, tie)
    arms(sk, shirt, fur, "#d8cdb4", sleeve_rows=5, cuff="#ddd2bb")
    legs(sk, "#4a3a2c", fur, "#2e2219", pants_rows=9, shoe_rows=2)
    tail(sk, [fur, hell], start=9, length=1)
    return sk


def lux() -> Skin:
    """Lux, ein Luchs, legt im Sternenkeller auf: Ohrpinsel, Backenbart, Kopfhörer und eine Bomberjacke mit Stern."""
    sk = Skin("lux", slim=True)
    fur, dark, light, black = "#c3a27c", "#7a6048", "#efe4d2", "#1f1a17"
    pal = P(F=fur, D=dark, L=light, T=black, I="#d8b440", N="#a86a5a")
    head(sk, [
        "F F D F F D F F",
        "F F F F F F F F",
        "F L F F F F L F",
        "F I E F F E I F",
        "F I I L L I I F",
        "L L L N N L L L",
        "D L L L L L L D",
        "L D L L L L D L",
    ], pal, fur, top=["F D F F F F D F", "F F F D D F F F", "D F F F F F F D", "F F D F F D F F"] * 2,
        sides={"right": ["F F F F F D T T", "F F F F F F D T", ". . . . . . . .", ". . . . . . . .",
                         "F D F F F F L L", "F F F F F L T L", "F F D F L T L L", "F F F F L L L L"],
               "left": ["T T D F F F F F", "T D F F F F F F", ". . . . . . . .", ". . . . . . . .",
                        "L L F F F F D F", "L T L F F F F F", "L L T L F D F F", "L L L L F F F F"]})
    for x, y in ((1, 1), (6, 1), (3, 4), (5, 6), (1, 6)):
        sk.px("head", "back", x, y, dark)
    # Ohren mit schwarzen Pinseln
    sk.grid("hat", "front", ["T . . . . . . T", "D . . . . . . D"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ". . . . . . . .", "D . . . . . . D", "T D . . . . D T",
                           "T T . . . . T T"], pal)
    # Kopfhörer: Bügel über den Kopf, Muscheln mit lila Rand an den Seiten
    band, rand = "#2a2733", "#9b7be0"
    sk.fill("hat", "top", band, rows=[3])
    for face in ("left", "right"):
        sk.fill("hat", face, band, rows=[0, 1], cols=[3, 4])
        sk.fill("hat", face, rand, rows=[2, 3, 4, 5], cols=[2, 3, 4, 5])
        sk.fill("hat", face, band, rows=[3, 4], cols=[3, 4])
    jacket, hell, shirt, star = "#5b3f92", "#8a6cc8", "#2b2638", "#f2d36b"
    torso(sk, jacket, "#2a2633", waist=9, inner=shirt, neck="v")
    for y in range(2, 9):
        sk.px("body", "front", 4, y, hell)  # Reißverschluss
    for face in ("front", "back", "left", "right"):
        sk.fill("body", face, hell, rows=[8])  # Bund
    sk.px("body", "front", 2, 3, star)  # Sternenkeller-Anstecker
    for x, y in ((3, 2), (2, 3), (3, 3), (4, 3), (3, 4), (2, 5), (4, 5)):
        sk.px("body", "back", x + 1, y + 1, star)  # großer Stern auf dem Rücken
    arms(sk, jacket, fur, light, sleeve_rows=10, cuff=hell)
    legs(sk, "#2a2633", fur, "#ecebf2", pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.px(part, "front", 1, 10, rand)
        sk.px(part, "front", 2, 10, rand)
    tail(sk, [fur, fur, black], start=9, length=2)
    return sk


FIGUREN = {f.__name__: f for f in (mira, kiko, momo, otto, rowan, juniper, bruno, tamsin, sasha, penny, wilma, greta, zara,
                                   elio, lux)}


# ---- Vorschau ------------------------------------------------------------------------------------

def _crop(img, rect):
    u, v, w, h = rect
    return img.crop((u, v, u + w, v + h))


def view(sk: Skin, side: str = "front") -> Image.Image:
    """Einfache 2D-Ansicht von vorne oder hinten (inklusive zweiter Ebene)."""
    a = sk.arm
    canvas = Image.new("RGBA", (8 + 2 * a, 32), (0, 0, 0, 0))
    p = sk.p
    if side == "front":
        layout = [("head", "hat", (a, 0)), ("body", "jacket", (a, 8)), ("rarm", "rsleeve", (0, 8)),
                  ("larm", "lsleeve", (a + 8, 8)), ("rleg", "rpants", (a, 20)), ("lleg", "lpants", (a + 4, 20))]
    else:
        layout = [("head", "hat", (a, 0)), ("body", "jacket", (a, 8)), ("larm", "lsleeve", (0, 8)),
                  ("rarm", "rsleeve", (a + 8, 8)), ("lleg", "lpants", (a, 20)), ("rleg", "rpants", (a + 4, 20))]
    for base, over, pos in layout:
        canvas.alpha_composite(_crop(sk.img, p[base][side]), pos)
        canvas.alpha_composite(_crop(sk.img, p[over][side]), pos)
    return canvas


def preview(skins: list[Skin], path: Path, scale: int = 8):
    cell_w, cell_h = 16 * scale + 24, 32 * scale + 20
    sheet = Image.new("RGBA", (cell_w * len(skins), cell_h * 2), (238, 230, 214, 255))
    for i, sk in enumerate(skins):
        for row, side in enumerate(("front", "back")):
            v = view(sk, side)
            v = v.resize((v.width * scale, v.height * scale), Image.NEAREST)
            sheet.alpha_composite(v, (i * cell_w + (cell_w - v.width) // 2, row * cell_h + 10))
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.convert("RGB").save(path)


def build(out: Path = OUT) -> list[Path]:
    paths = []
    skins = []
    DOC_IMAGES.mkdir(parents=True, exist_ok=True)
    for name, fn in FIGUREN.items():
        sk = fn()
        p = out / f"{name}.png"
        sk.save(p)
        paths.append(p)
        skins.append(sk)
        # kleines Bild für die Doku (Vorderansicht, 3-fach)
        v = view(sk, "front")
        v.resize((v.width * 3, v.height * 3), Image.NEAREST).save(DOC_IMAGES / f"{name}.png", optimize=True)
    preview(skins, PREVIEW)
    return paths


if __name__ == "__main__":
    for p in build():
        print(p.relative_to(ROOT))
    print("Vorschau:", PREVIEW.relative_to(ROOT))
