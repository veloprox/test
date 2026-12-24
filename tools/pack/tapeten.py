"""Eigene Tapeten und Böden für die Häuser (seit 1.1). Alle Muster werden hier gezeichnet.

Jedes Muster liegt auf einem gewachsten Kupferblock, den das Ressourcenpaket umfärbt (Blockzustand →
eigenes Modell, auf Bedrock eine Geyser-Zuordnung). Gewachstes Kupfer oxidiert nicht und kommt in
Städten und Häusern von Pfotenhain sonst nicht vor. Eine Ausnahme: Das Kupferdach von Rathaus und
Lindengasse besteht aus waxed_oxidized_cut_copper (tools/rathaus.py, tools/lindengasse.py), dieser
Block bleibt deshalb frei. Im Haus verhindert das Plugin, dass eine Axt das Wachs abschabt oder ein
Kürbis auf dem Boden einen Kupfergolem baut (haus/HausService).

Welches Muster auf welchem Block liegt, steht in items.yml (Abschnitt tapeten, Feld block). Dort
stehen auch Name und Preis; die Bilder der Gegenstände (Tapetenrolle, Fliese) kommen von hier.
Jedes Muster ist 16 × 16 Pixel groß und geht nahtlos in den Nachbarblock über.

    python -m tools.pack.tapeten       # nur Vorschau (docs/bilder/tapeten.png)

Über `python -m tools.pack.build` entstehen:
    resourcepack/assets/minecraft/blockstates/<block>.json           Block → Muster
    resourcepack/assets/pfotenhain/models/block/tapete/<id>.json
    resourcepack/assets/pfotenhain/textures/block/tapete/<id>.png
    <bedrock>/textures/blocks/pfotenhain/tapete/<id>.png             (+ Eintrag in terrain_texture.json)
    dist/geyser/pfotenhain_tapeten.json                              Geyser: Blöcke (Format 1)
    plugin/src/main/resources/geyser/pfotenhain_tapeten.json         (das Plugin legt sie bei Geyser ab)
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path

import yaml
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "plugin" / "src" / "main" / "resources"
NS = "pfotenhain"
T = 16

# Blöcke, die ein Muster tragen dürfen (wie ItemCatalog.TAPETEN_TRAEGER im Plugin)
TRAEGER = ["waxed_copper_block", "waxed_exposed_copper", "waxed_weathered_copper", "waxed_oxidized_copper",
           "waxed_cut_copper", "waxed_exposed_cut_copper", "waxed_weathered_cut_copper",
           "waxed_chiseled_copper", "waxed_exposed_chiseled_copper", "waxed_weathered_chiseled_copper",
           "waxed_oxidized_chiseled_copper"]
# Gehört zum Kupferdach von Rathaus und Lindengasse und bleibt, wie Minecraft ihn zeichnet
DACH = "waxed_oxidized_cut_copper"

Farbe = tuple[int, int, int]


def f(h: str) -> Farbe:
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


def mischen(a: Farbe, b: Farbe, t: float) -> Farbe:
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def heller(c: Farbe, t=0.2) -> Farbe:
    return mischen(c, (255, 250, 236), t)


def dunkler(c: Farbe, t=0.2) -> Farbe:
    return mischen(c, (60, 40, 48), t)


class Kachel:
    """16 × 16 Pixel, die sich rundum wiederholen: Koordinaten laufen über den Rand hinaus weiter."""

    def __init__(self, grund: str | Farbe, seed: str, rauschen: int = 2):
        self.rng = random.Random(seed)
        g = f(grund) if isinstance(grund, str) else grund
        self.px = [[self.streu(g, rauschen) for _ in range(T)] for _ in range(T)]

    def streu(self, c: Farbe, staerke: int) -> Farbe:
        n = self.rng.randint(-staerke, staerke) if staerke else 0
        return tuple(max(0, min(255, v + n)) for v in c)

    def set(self, x: int, y: int, c: str | Farbe, rauschen: int = 0):
        col = f(c) if isinstance(c, str) else c
        self.px[y % T][x % T] = self.streu(col, rauschen)

    def get(self, x: int, y: int) -> Farbe:
        return self.px[y % T][x % T]

    def bild(self) -> Image.Image:
        img = Image.new("RGBA", (T, T))
        for y in range(T):
            for x in range(T):
                img.putpixel((x, y), self.px[y][x] + (255,))
        return img


# ---- Tapeten --------------------------------------------------------------------------------------
def _bluete(k: Kachel, cx: int, cy: int, farbe: str, mitte: str = "#f2c65c"):
    """Kleine Blüte aus vier Blättern: oben und links etwas heller, unten und rechts etwas dunkler."""
    c = f(farbe)
    k.set(cx, cy - 1, heller(c, 0.18))
    k.set(cx - 1, cy, heller(c, 0.1))
    k.set(cx + 1, cy, c)
    k.set(cx, cy + 1, dunkler(c, 0.1))
    k.set(cx, cy, mitte)


def wiesenblumen() -> Kachel:
    k = Kachel("#f4ecd9", "wiesenblumen", 2)
    blatt, blatt_d = f("#a3c08a"), f("#86a573")
    # zwei Blüten, versetzt wie bei einer gedruckten Tapete
    _bluete(k, 4, 4, "#eaa2ad")
    k.set(5, 6, blatt)
    k.set(6, 6, blatt_d)
    k.set(3, 6, blatt_d)
    _bluete(k, 12, 12, "#9fbbe0")
    k.set(13, 14, blatt)
    k.set(14, 14, blatt_d)
    k.set(11, 14, blatt_d)
    # Knospen dazwischen
    k.set(12, 4, "#f0cf78")
    k.set(11, 5, blatt)
    k.set(4, 12, "#efb7bf")
    k.set(5, 13, blatt)
    return k


def salbeistreifen() -> Kachel:
    k = Kachel("#f3eddc", "salbeistreifen", 1)
    salbei = f("#b3c6a2")
    for y in range(T):
        for x in range(0, 5):
            k.set(x, y, salbei, 2)
        k.set(5, y, heller(salbei, 0.45))
        k.set(15, y, heller(salbei, 0.45))
        # feiner Zierstreifen mit Pünktchen in der Mitte des hellen Felds
        k.set(10, y, heller(salbei, 0.25) if y % 4 else dunkler(salbei, 0.05))
    # ganz leichte Webstruktur im Salbeistreifen
    for y in range(0, T, 2):
        k.set(2, y, dunkler(salbei, 0.06))
    return k


def tupfen() -> Kachel:
    k = Kachel("#f0c3a1", "tupfen", 2)
    for cx, cy in ((4, 4), (12, 12)):
        for dx, dy in ((0, -1), (-1, 0), (0, 0), (1, 0), (0, 1)):
            k.set(cx + dx, cy + dy, "#fbefdf")
        k.set(cx - 1, cy - 1, "#f6dcc4")
        k.set(cx, cy - 1, "#fffaf1")
        k.set(cx + 1, cy + 1, "#e7c7a9")
    return k


def wolken() -> Kachel:
    k = Kachel("#bdd7ea", "wolken", 1)
    weiss, schatten = f("#f7fafc"), f("#dae7f1")
    # große Wolke
    for x in range(3, 6):
        k.set(x, 3, weiss)
    for x in list(range(2, 7)) + [8, 9]:
        k.set(x, 4, weiss)
    for x in range(1, 11):
        k.set(x, 5, weiss)
    for x in range(1, 11):
        k.set(x, 6, schatten)
    k.set(8, 3, heller(f("#bdd7ea"), 0.3))
    # kleines Wölkchen
    for x in range(11, 13):
        k.set(x, 11, weiss)
    for x in range(10, 15):
        k.set(x, 12, weiss)
    for x in range(10, 15):
        k.set(x, 13, schatten)
    # zwei Funkelpunkte
    k.set(13, 6, "#e9f2f8")
    k.set(5, 12, "#e9f2f8")
    return k


def rauten() -> Kachel:
    k = Kachel("#f4e5da", "rauten", 1)
    rose = f("#e6bcb5")
    for y in range(T):
        for x in range(T):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d < 7:
                k.set(x, y, rose, 2)
            elif d < 8:
                k.set(x, y, dunkler(rose, 0.07))
    # Goldpunkt in jeder Raute
    k.set(7, 7, "#e5c16f")
    k.set(8, 8, "#d8ae5e")
    k.set(15, 15, "#e5c16f")
    k.set(0, 0, "#d8ae5e")
    return k


def sternennacht() -> Kachel:
    k = Kachel("#323d63", "sternennacht", 2)
    gold, gold_h, gold_d = f("#e9c86a"), f("#fff0b8"), f("#8c8273")
    # großer Stern: helle Mitte, goldene Arme, gedämpfte Spitzen
    k.set(4, 4, gold_h)
    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
        k.set(4 + dx, 4 + dy, gold)
    for dx, dy in ((0, -2), (-2, 0), (2, 0), (0, 2)):
        k.set(4 + dx, 4 + dy, gold_d)
    # kleiner Stern
    k.set(11, 12, gold_h)
    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
        k.set(11 + dx, 12 + dy, gold_d)
    # einzelne Pünktchen
    k.set(9, 2, "#c8b77e")
    k.set(7, 9, "#8f97bb")
    k.set(1, 13, "#8f97bb")
    k.set(15, 15, "#c8b77e")
    # Mondsichel
    mond, mond_d = f("#f4e4a8"), f("#cdbb82")
    for x, y in ((13, 4), (14, 4), (12, 5), (12, 6), (13, 7), (14, 7)):
        k.set(x, y, mond)
    k.set(13, 5, mond_d)
    k.set(13, 6, mond_d)
    return k


def ranken() -> Kachel:
    k = Kachel("#e9edd8", "ranken", 1)
    ranke, blatt, blatt_h, blatt_d = f("#86a36c"), f("#a3bf88"), f("#bcd3a3"), f("#7a9763")

    def bahn(x: int) -> int:
        return 15 - x + round(1.1 * math.sin(2 * math.pi * x / T))

    # diagonale Ranke, die sich leicht wiegt und an den Rändern weiterläuft
    for x in range(T):
        k.set(x, bahn(x), ranke)
    # Blätter (2 × 2 mit Licht oben) abwechselnd unterhalb und oberhalb der Ranke
    for x, seite in ((2, 1), (10, -1)):
        y = bahn(x)
        ox, oy = (x + 1, y + 1) if seite > 0 else (x - 2, y - 2)
        k.set(ox, oy, blatt_h)
        k.set(ox + 1, oy, blatt)
        k.set(ox, oy + 1, blatt)
        k.set(ox + 1, oy + 1, blatt_d)
    for x, seite in ((6, -1), (14, 1)):
        y = bahn(x)
        k.set(x + seite, y + seite, blatt)
    # Blütchen an kurzen Stielen
    for bx, by in ((8, 3), (0, 11)):
        k.set(bx, by, "#e7a3a3")
        k.set(bx + 1, by, "#d68c8c")
        k.set(bx, by + 1, "#d68c8c")
    return k


def pilze() -> Kachel:
    k = Kachel("#f4ead7", "pilze", 2)
    rot, rot_d, punkt = f("#cc5b4d"), f("#a8463d"), f("#fff6ea")
    stiel, stiel_d = f("#efe2c6"), f("#d3bf9b")
    # Fliegenpilzchen
    for x in range(4, 7):
        k.set(x, 3, rot)
    for x in range(3, 8):
        k.set(x, 4, rot)
        k.set(x, 5, rot_d if x in (3, 7) else rot)
    k.set(4, 4, punkt)
    k.set(6, 5, punkt)
    for y in (6, 7):
        k.set(4, y, stiel)
        k.set(5, y, stiel)
        k.set(6, y, stiel_d)
    # Grasbüschel und Kleeblatt
    gras = f("#9cbb84")
    for x, y in ((11, 13), (12, 12), (13, 13), (12, 13)):
        k.set(x, y, gras)
    k.set(13, 12, dunkler(gras, 0.1))
    k.set(12, 6, "#b2cc98")
    k.set(13, 7, "#b2cc98")
    k.set(11, 7, "#b2cc98")
    k.set(12, 7, "#94b27e")
    return k


# ---- Böden ----------------------------------------------------------------------------------------
def fischgraet() -> Kachel:
    """Fischgrätparkett: Brettchen 8 × 2 Pixel, waagerecht und senkrecht im Wechsel (Raster 2 Pixel).

    In Rasterzellen (u, v), Periode 8: waagerecht, wenn (u - v) mod 8 in 0..3, sonst senkrecht.
    Das waagerechte Brett der Reihe v beginnt bei u = v, das senkrechte der Spalte u bei v = u + 1.
    So bilden die Bretter zwei ineinandergreifende Treppen, die schräg über den Boden laufen."""
    k = Kachel("#c99a63", "fischgraet", 0)
    hell = [f("#d6a96f"), f("#cfa067"), f("#dbb17a")]
    dunkel = [f("#bb8a55"), f("#b3824e"), f("#c09059")]
    rng = random.Random("fischgraet")
    for v in range(8):
        for u in range(8):
            d = (u - v) % 8
            waagerecht = d < 4
            nummer = v if waagerecht else u
            # Nachbarbretter einer Treppe abwechselnd hell und dunkel, dazu etwas Abwechslung
            ton = (hell if nummer % 2 == (0 if waagerecht else 1) else dunkel)[(nummer // 2) % 3]
            ende = d == 3 if waagerecht else (v - u) % 8 == 4
            for py in range(2):
                for px in range(2):
                    c = ton
                    if ende and ((waagerecht and px == 1) or (not waagerecht and py == 1)):
                        c = dunkler(ton, 0.25)
                    k.set(2 * u + px, 2 * v + py, tuple(max(0, min(255, x + rng.randint(-3, 3))) for x in c))
    return k


def terrakotta() -> Kachel:
    k = Kachel("#dccbb2", "terrakotta", 1)
    toene = [f("#c8764f"), f("#cf8058"), f("#c16d47"), f("#cb7a52")]
    for ty in range(2):
        for tx in range(2):
            ton = toene[ty * 2 + tx]
            for y in range(1, 8):
                for x in range(1, 8):
                    c = ton
                    if y == 1 or x == 1:
                        c = heller(ton, 0.14)
                    if y == 7 or x == 7:
                        c = dunkler(ton, 0.14)
                    k.set(8 * tx + x, 8 * ty + y, c, 2)
    return k


def schachbrett() -> Kachel:
    k = Kachel("#efe7d4", "schachbrett", 1)
    hell, gruen = f("#efe7d4"), f("#a5b792")
    for ty in range(2):
        for tx in range(2):
            ton = gruen if (tx + ty) % 2 else hell
            for y in range(8):
                for x in range(8):
                    c = ton
                    if y == 0 or x == 0:
                        c = heller(ton, 0.16)
                    elif y == 7 or x == 7:
                        c = dunkler(ton, 0.1)
                    k.set(8 * tx + x, 8 * ty + y, c, 1)
    return k


MUSTER = {
    "tapete_wiesenblumen": wiesenblumen,
    "tapete_salbeistreifen": salbeistreifen,
    "tapete_tupfen": tupfen,
    "tapete_wolken": wolken,
    "tapete_rauten": rauten,
    "tapete_sternennacht": sternennacht,
    "tapete_ranken": ranken,
    "tapete_pilze": pilze,
    "boden_fischgraet": fischgraet,
    "boden_terrakotta": terrakotta,
    "boden_schachbrett": schachbrett,
}


# ---- Katalog --------------------------------------------------------------------------------------
def katalog() -> dict[str, dict]:
    """Die Tapeten aus items.yml: id → {name, block}. Prüft, dass Katalog und Muster zusammenpassen."""
    items = yaml.safe_load((RES / "items.yml").read_text("utf-8"))
    kat = items.get("tapeten") or {}
    fehler = []
    if set(kat) != set(MUSTER):
        fehler.append(f"items.yml (tapeten) und Muster passen nicht: {sorted(set(kat) ^ set(MUSTER))}")
    bloecke = [v.get("block") for v in kat.values()]
    for tid, v in kat.items():
        if v.get("block") not in TRAEGER:
            fehler.append(f"{tid}: block muss einer von {', '.join(TRAEGER)} sein")
    if len(set(bloecke)) != len(bloecke):
        fehler.append("zwei Tapeten auf demselben Block")
    if fehler:
        raise SystemExit("Tapeten fehlerhaft:\n  " + "\n  ".join(fehler))
    return {tid: {"name": v["name"], "block": v["block"]} for tid, v in kat.items()}


def texturen() -> dict[str, Image.Image]:
    return {tid: fn().bild() for tid, fn in MUSTER.items()}


# ---- Bilder der Gegenstände -----------------------------------------------------------------------
UMRISS = (42, 28, 34, 255)


def _umriss(img: Image.Image) -> Image.Image:
    out = img.copy()
    for y in range(T):
        for x in range(T):
            if img.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < T and 0 <= ny < T and img.getpixel((nx, ny))[3]:
                    out.putpixel((x, y), UMRISS)
                    break
    return out


def _grund(muster: Image.Image) -> Farbe:
    """Die häufigste Farbe (ohne Rauschen gerechnet) ist der Untergrund des Musters."""
    zaehler: dict[Farbe, int] = {}
    for y in range(T):
        for x in range(T):
            c = tuple(v // 8 * 8 for v in muster.getpixel((x, y))[:3])
            zaehler[c] = zaehler.get(c, 0) + 1
    grob = max(zaehler, key=zaehler.get)
    nah = [muster.getpixel((x, y))[:3] for y in range(T) for x in range(T)
           if tuple(v // 8 * 8 for v in muster.getpixel((x, y))[:3]) == grob]
    return tuple(sum(c[i] for c in nah) // len(nah) for i in range(3))


def _ausschnitt(muster: Image.Image, b: int, h: int):
    """Der Ausschnitt b × h (über den Rand hinweg), in dem am meisten vom Motiv zu sehen ist."""
    grund = _grund(muster)

    def motiv(x, y):
        c = muster.getpixel((x % T, y % T))[:3]
        return sum(abs(c[i] - grund[i]) for i in range(3)) > 40

    def gewicht(x, y):  # Motive in der Mitte zählen mehr als angeschnittene am Rand
        return min(x, b - 1 - x, y, h - 1 - y, 2) + 1

    bester = max(((ox, oy) for oy in range(T) for ox in range(T)),
                 key=lambda o: sum(gewicht(x, y) for y in range(h) for x in range(b) if motiv(o[0] + x, o[1] + y)))
    return lambda x, y: muster.getpixel(((bester[0] + x) % T, (bester[1] + y) % T))[:3]


def rolle(muster: Image.Image) -> Image.Image:
    """Tapetenrolle: links die stehende Rolle, rechts ein abgerolltes Stück Bahn mit dem Muster."""
    img = Image.new("RGBA", (T, T), (0, 0, 0, 0))
    grund = _grund(muster)
    bahn = _ausschnitt(muster, 8, 12)
    for y in range(12):
        for x in range(8):
            c = bahn(x, y)
            if x == 0:
                c = dunkler(c, 0.18)              # Schatten an der Rolle
            img.putpixel((6 + x, 3 + y), c + (255,))
    rueckseite = heller(grund, 0.55)
    img.putpixel((13, 14), (0, 0, 0, 0))        # eingerollte Ecke unten rechts
    img.putpixel((12, 14), rueckseite + (255,))
    img.putpixel((13, 13), rueckseite + (255,))
    # Rolle mit Licht von links
    licht = [heller(grund, 0.3), heller(grund, 0.1), grund, dunkler(grund, 0.22)]
    streifen = _ausschnitt(muster, 1, 13)
    for y in range(13):
        motiv = streifen(0, y)
        for i, x in enumerate(range(2, 6)):
            c = mischen(licht[i], mischen(motiv, licht[i], 0.5), 0.6 if i in (1, 2) else 0.0)
            img.putpixel((x, 2 + y), c + (255,))
    # oben: Rand der aufgerollten Bahn und das Loch in der Mitte
    img.putpixel((3, 1), rueckseite + (255,))
    img.putpixel((4, 1), rueckseite + (255,))
    img.putpixel((2, 2), rueckseite + (255,))
    img.putpixel((5, 2), heller(grund, 0.35) + (255,))
    img.putpixel((3, 2), dunkler(grund, 0.55) + (255,))
    img.putpixel((4, 2), dunkler(grund, 0.4) + (255,))
    return _umriss(img)


def fliese(muster: Image.Image) -> Image.Image:
    """Zwei Bodenplatten übereinander: oben das ganze Muster eines Blocks (verkleinert)."""
    img = Image.new("RGBA", (T, T), (0, 0, 0, 0))
    mittel = tuple(sum(muster.getpixel((x, y))[i] for y in range(T) for x in range(T)) // (T * T)
                   for i in range(3))
    unten = dunkler(mittel, 0.35)
    for y in range(4, 15):
        for x in range(4, 15):
            img.putpixel((x, y), (unten if (x + y) % 5 else dunkler(unten, 0.1)) + (255,))
    for y in range(11):
        for x in range(11):
            c = muster.getpixel((x * T // 11, y * T // 11))[:3]
            if x == 0 or y == 0:
                c = heller(c, 0.15)
            elif x == 10 or y == 10:
                c = dunkler(c, 0.15)
            img.putpixel((2 + x, 2 + y), c + (255,))
    return _umriss(img)


def symbole() -> dict[str, Image.Image]:
    """Bilder der Gegenstände (für tools/pack/items.py): Rollen für Tapeten, Fliesen für Böden."""
    out = {}
    for tid, bild in texturen().items():
        out[tid] = fliese(bild) if tid.startswith("boden_") else rolle(bild)
    return out


# ---- Ausgabe --------------------------------------------------------------------------------------
def _json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", "utf-8")


def _leeren(d: Path):
    if d.exists():
        for p in d.iterdir():
            if p.is_file():
                p.unlink()


def geyser(kat: dict[str, dict]) -> dict:
    """Geyser-Zuordnung (Format 1): Jeder Trägerblock wird auf Bedrock ein eigener, voller Block."""
    bloecke = {}
    for tid in sorted(kat):
        bloecke[f"minecraft:{kat[tid]['block']}"] = {
            "name": f"{NS}_{tid}",
            "display_name": kat[tid]["name"],
            "included_in_creative_inventory": False,
            "only_override_states": False,
            "material_instances": {"*": {"texture": f"{NS}_{tid}", "render_method": "opaque"}},
        }
    return {"format_version": 1, "blocks": bloecke}


def build(assets: Path, dist: Path) -> dict[str, Image.Image]:
    """Java: Blockzustände, Modelle, Texturen. Dazu die Geyser-Zuordnung für Bedrock."""
    kat = katalog()
    bilder = texturen()
    states = assets / "minecraft" / "blockstates"
    for block in TRAEGER + [DACH]:
        (states / f"{block}.json").unlink(missing_ok=True)
    models = assets / NS / "models" / "block" / "tapete"
    tex = assets / NS / "textures" / "block" / "tapete"
    _leeren(models)
    _leeren(tex)
    tex.mkdir(parents=True, exist_ok=True)
    for tid, v in sorted(kat.items()):
        bilder[tid].save(tex / f"{tid}.png")
        _json(models / f"{tid}.json", {"parent": "minecraft:block/cube_all",
                                        "textures": {"all": f"{NS}:block/tapete/{tid}"}})
        _json(states / f"{v['block']}.json", {"variants": {"": {"model": f"{NS}:block/tapete/{tid}"}}})
    zuordnung = geyser(kat)
    for ziel in (dist / "geyser" / "pfotenhain_tapeten.json", RES / "geyser" / "pfotenhain_tapeten.json"):
        _json(ziel, zuordnung)
    vorschau(bilder, kat, ROOT / "docs" / "bilder" / "tapeten.png")
    return bilder


def write_bedrock(out: Path) -> dict[str, dict]:
    """Bedrock: Texturen der Muster. Liefert die Einträge für terrain_texture.json (schreibt moebel.py)."""
    tex = out / "textures" / "blocks" / NS / "tapete"
    tex.mkdir(parents=True, exist_ok=True)
    _leeren(tex)
    terrain = {}
    for tid, bild in sorted(texturen().items()):
        bild.save(tex / f"{tid}.png")
        terrain[f"{NS}_{tid}"] = {"textures": f"textures/blocks/{NS}/tapete/{tid}"}
    return terrain


# ---- Vorschau -------------------------------------------------------------------------------------
def zimmer(wand: Image.Image, boden: Image.Image, s=6) -> Image.Image:
    """Eine kleine Zimmerecke: Rückwand 5 × 3 Blöcke, davor 5 × 2 Blöcke Boden in Schrägsicht."""
    bw, bh = 5, 3
    w = wand.resize((T * s, T * s), Image.Resampling.NEAREST)
    img = Image.new("RGB", (bw * T * s, bh * T * s + 2 * T * s), (40, 32, 30))
    for by in range(bh):
        for bx in range(bw):
            img.paste(w, (bx * T * s, by * T * s))
    # Boden: jede Reihe etwas flacher (einfache Perspektive)
    y = bh * T * s
    reihe = boden.resize((T * s, T * s), Image.Resampling.NEAREST)
    for i in range(2):
        hoehe = int(T * s * (0.55 + 0.45 * i))
        streifen = Image.new("RGB", (bw * T * s, T * s))
        for bx in range(bw):
            streifen.paste(reihe, (bx * T * s, 0))
        img.paste(streifen.resize((bw * T * s, hoehe), Image.Resampling.NEAREST), (0, y))
        y += hoehe
    # Schatten an der Kante zwischen Wand und Boden
    d = ImageDraw.Draw(img, "RGBA")
    d.rectangle((0, bh * T * s, bw * T * s, bh * T * s + 3), fill=(0, 0, 0, 50))
    return img.crop((0, 0, bw * T * s, y))


def vorschau(bilder: dict[str, Image.Image], kat: dict[str, dict], out: Path):
    from PIL import ImageFont
    from .schrift import FONT_FILE
    font = ImageFont.truetype(str(FONT_FILE), 16)
    head = ImageFont.truetype(str(FONT_FILE), 22)
    klein = ImageFont.truetype(str(FONT_FILE), 12)
    tapeten = [t for t in kat if t.startswith("tapete_")]
    boeden = [t for t in kat if t.startswith("boden_")]
    s, cols = 4, 4
    zelle_w, zelle_h = 3 * T * s + 60, 3 * T * s + 58
    zimmer_bilder = [zimmer(bilder[t], bilder[boeden[i % len(boeden)]], 3) for i, t in enumerate(tapeten)]
    zw, zh = zimmer_bilder[0].size
    rows_muster = math.ceil(len(kat) / cols)
    rows_zimmer = math.ceil(len(tapeten) / cols)
    breite = cols * max(zelle_w, zw + 24) + 20
    hoehe = 50 + rows_muster * zelle_h + 50 + rows_zimmer * (zh + 24) + 10
    img = Image.new("RGB", (breite, hoehe), (253, 248, 236))
    d = ImageDraw.Draw(img)
    d.text((16, 12), "Tapeten und Böden von Bruno (je 3 × 3 Blöcke)", font=head, fill=(122, 82, 54))
    spalte = max(zelle_w, zw + 24)
    for i, tid in enumerate(list(tapeten) + list(boeden)):
        x = 14 + (i % cols) * spalte
        y = 50 + (i // cols) * zelle_h
        gross = bilder[tid].resize((T * s, T * s), Image.Resampling.NEAREST)
        for by in range(3):
            for bx in range(3):
                img.paste(gross, (x + bx * T * s, y + by * T * s))
        d.text((x, y + 3 * T * s + 4), kat[tid]["name"], font=font, fill=(90, 62, 40))
        d.text((x, y + 3 * T * s + 24), kat[tid]["block"], font=klein, fill=(150, 120, 96))
    y0 = 50 + rows_muster * zelle_h + 10
    d.text((16, y0), "Im Zimmer (Tapete mit Boden)", font=head, fill=(122, 82, 54))
    for i, zb in enumerate(zimmer_bilder):
        x = 14 + (i % cols) * spalte
        y = y0 + 40 + (i // cols) * (zh + 24)
        img.paste(zb, (x, y))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)


def main():
    kat = katalog()
    vorschau(texturen(), kat, ROOT / "docs" / "bilder" / "tapeten.png")
    print(f"{len(kat)} Tapeten und Böden, Vorschau: docs/bilder/tapeten.png")


if __name__ == "__main__":
    main()
