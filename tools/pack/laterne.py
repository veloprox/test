"""Laternen fürs Laternenfest (seit 1.1): eine runde Papierlaterne auf einem Stab, in 3D und leuchtend.

Figuren und Nachbarn tragen sie am Laternenfest in der Hand, jede Figur immer in derselben Farbe.
Gründer:innen bekommen den Laternenstab von Mira mit der Post oder kaufen ihn bei Kiko. Das Papier
leuchtet (light_emission, auch nachts hell), und um die Laterne herum macht das Plugin es hell
(fest/Laternenschein). Auf den vier Seiten sind Sonne, Mond und Sterne ausgeschnitten. Die Laterne
steht genau über dem Stab: So sieht sie in jeder Hand und aus jeder Richtung gleich aus.

    python -m tools.pack.laterne       # nur Vorschau (docs/bilder/laternen.png)

Erzeugt (über tools.pack.items):
    resourcepack/assets/pfotenhain/models/item/laterne/<farbe>.json      3D-Modell
    resourcepack/assets/pfotenhain/textures/item/laterne/<farbe>.png
    resourcepack/assets/pfotenhain/items/laterne/<farbe>.json            für die Hand der Figuren
    resourcepack/assets/pfotenhain/items/laternenstab.json               im Inventar flach, sonst 3D
Bedrock zeigt Gegenstände in der Hand flach: Dafür gibt es Bilder und Einträge in der Geyser-Zuordnung.
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
NS = "pfotenhain"

# Farben: Papier, Falten, Motiv (ausgeschnitten, das Licht scheint durch). Dieselben Namen stehen in
# dev.pfotenhain.fest.Laternen.FARBEN.
FARBEN = {
    "orange": ("#f7a646", "#d9822f", "#fff1b8"),
    "rot": ("#ea6a50", "#c24a3a", "#ffe2b0"),
    "gelb": ("#f6d653", "#d6ae36", "#fffbe0"),
    "blau": ("#74a9e2", "#5285c0", "#f2f9ff"),
    "gruen": ("#8fc76e", "#6ea553", "#f6ffe4"),
}
# Der Laternenstab der Gründer:innen (items.yml) ist orange
STAB_FARBE = "orange"
RAND = "#6e3a2c"
HOLZ = "#9a6a3c"
DRAHT = "#4a4048"
GLUT = "#fff4c2"


def _f(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def _dunkler(c, t=0.25):
    return tuple(int(round(c[i] * (1 - t))) for i in range(3)) + (255,)


def _heller(c, t=0.25):
    return tuple(int(round(c[i] + (255 - c[i]) * t)) for i in range(3)) + (255,)


# ---- Textur ------------------------------------------------------------------------------------
# Eine 16 × 16-Textur je Farbe, Bereiche (u1, v1, u2, v2):
UV = {
    "mond": (0, 0, 8, 5),          # Seiten des Bauchs mit den Motiven
    "sonne": (8, 0, 16, 5),
    "sterne": (0, 5, 8, 10),
    "ring7": (8, 5, 15, 6),        # Seiten der Ringe über und unter dem Bauch (7 und 6 breit)
    "ring6": (8, 6, 14, 7),
    "rand": (8, 7, 12, 8),         # Seite der Pappränder (4 breit)
    "deckel8": (8, 8, 16, 16),     # Ober- und Unterseiten von Bauch und Ringen
    "deckel7": (8, 8, 15, 15),
    "deckel6": (9, 9, 15, 15),
    "rand_oben": (0, 10, 4, 14),   # oben offen: Dort scheint das Licht heraus
    "rand_unten": (4, 10, 8, 14),
    "holz": (0, 14, 1, 16),
    "draht": (2, 14, 3, 16),
}

# Motive auf den 8 × 5 Pixel großen Seiten (x, y): "m" Motiv, "s" heller Kern, "r" schwacher Strahl
MOTIVE = {
    # Mondsichel mit einem Stern in der Öffnung
    "mond": {(3, 0): "m", (4, 0): "m", (2, 1): "m", (3, 1): "m", (2, 2): "m", (3, 2): "s", (2, 3): "m",
             (3, 3): "m", (3, 4): "m", (4, 4): "m", (5, 2): "s"},
    # Sonne mit Strahlen
    "sonne": {(3, 1): "m", (4, 1): "m", (2, 2): "m", (3, 2): "s", (4, 2): "s", (5, 2): "m", (3, 3): "m",
              (4, 3): "m", (2, 0): "r", (5, 0): "r", (1, 2): "r", (6, 2): "r", (2, 4): "r", (5, 4): "r"},
    # Sterne wie mit der Nadel gestochen: ein funkelnder und drei kleine
    "sterne": {(4, 1): "m", (3, 2): "m", (4, 2): "s", (5, 2): "m", (4, 3): "m", (1, 1): "m", (6, 0): "r",
               (2, 4): "m", (6, 4): "r"},
}


def _seite(px, ox: int, oy: int, papier, falte, motiv, muster: dict):
    """Eine Bauchseite: zu den Kanten dunkler (so wirkt sie rund), in der Mitte heller."""
    quer = {0: None, 1: -0.08, 2: 0.0, 3: 0.1, 4: 0.1, 5: 0.0, 6: -0.08, 7: None}
    for y in range(5):
        for x in range(8):
            t = quer[x]
            if t is None:
                c = falte
            elif t < 0:
                c = _dunkler(papier, -t)
            else:
                c = _heller(papier, t)
            if y in (0, 4):
                c = _dunkler(c, 0.06)
            px[ox + x, oy + y] = c
    for (x, y), art in muster.items():
        px[ox + x, oy + y] = {"m": motiv, "s": _heller(motiv, 0.6), "r": _dunkler(motiv, 0.06)}[art]


def textur(farbe: str) -> Image.Image:
    papier, falte, motiv = (_f(h) for h in FARBEN[farbe])
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for name, (u1, v1, _, _) in (("mond", UV["mond"]), ("sonne", UV["sonne"]), ("sterne", UV["sterne"])):
        _seite(px, u1, v1, papier, falte, motiv, MOTIVE[name])
    # Ringe: dasselbe Papier, schon etwas vom Licht abgewandt, an den Kanten gefaltet
    for (u1, v1, u2, _), t in ((UV["ring7"], 0.08), (UV["ring6"], 0.14)):
        for x in range(u1, u2):
            px[x, v1] = falte if x in (u1, u2 - 1) else _dunkler(papier, t)
    # Ober- und Unterseiten: sichtbar ist davon nur der äußere Streifen (die Schulter der Laterne)
    u1, v1, u2, v2 = UV["deckel8"]
    for y in range(v1, v2):
        for x in range(u1, u2):
            px[x, y] = _dunkler(papier, 0.12) if (x + y) % 3 else _dunkler(papier, 0.16)
    # Pappränder: dunkel, oben mit der Öffnung, aus der das Licht kommt
    rand = _f(RAND)
    for x in range(8, 12):
        px[x, 7] = rand
    for y in range(10, 14):
        for x in range(0, 8):
            px[x, y] = rand if x < 4 or (x + y) % 2 else _dunkler(rand, 0.12)
    for x, y in ((1, 11), (2, 11), (1, 12), (2, 12)):
        px[x, y] = _f(GLUT)
    for y in range(14, 16):
        px[0, y] = _f(HOLZ)
        px[2, y] = _f(DRAHT)
    return img


# ---- Modell ------------------------------------------------------------------------------------
PAPIER = ("north", "south", "east", "west", "up", "down")
SEITLICH = ("north", "south", "east", "west")


def _quader(a, b, stoff: str, leuchtet=False, seiten=PAPIER) -> dict:
    return {"a": a, "b": b, "stoff": stoff, "leuchtet": leuchtet, "seiten": seiten}


def teile() -> list[dict]:
    """Die Quader der Laterne in Pixeln, Stab bei x = z = 8. Der Griff liegt bei y = -6.

    Von unten nach oben: Stab, Papprand, zwei Ringe, Bauch, zwei Ringe, Papprand, Drahtbügel. Die
    gestuften Ringe machen die Laterne rund."""
    return [
        _quader((7.5, -6, 7.5), (8.5, 8, 8.5), "holz", seiten=SEITLICH + ("down",)),
        _quader((6, 8, 6), (10, 9, 10), "rand", True, SEITLICH + ("down",)),
        _quader((5, 9, 5), (11, 10, 11), "ring6", True),
        _quader((4.5, 10, 4.5), (11.5, 11, 11.5), "ring7", True),
        _quader((4, 11, 4), (12, 16, 12), "bauch", True),
        _quader((4.5, 16, 4.5), (11.5, 17, 11.5), "ring7", True),
        _quader((5, 17, 5), (11, 18, 11), "ring6", True),
        _quader((6, 18, 6), (10, 19, 10), "rand", True, SEITLICH + ("up",)),
        # Bügel aus Draht über der Laterne
        _quader((7.75, 19, 6.25), (8.25, 21, 6.75), "draht", seiten=SEITLICH),
        _quader((7.75, 19, 9.25), (8.25, 21, 9.75), "draht", seiten=SEITLICH),
        _quader((7.75, 21, 6.25), (8.25, 21.5, 9.75), "draht"),
    ]


def _uv(stoff: str, seite: str) -> tuple[float, float, float, float]:
    if stoff == "bauch":
        return UV[{"north": "mond", "south": "sonne", "east": "sterne", "west": "sterne"}.get(seite, "deckel8")]
    if stoff in ("ring7", "ring6") and seite in ("up", "down"):
        return UV["deckel" + stoff[-1]]
    if stoff == "rand" and seite == "up":
        return UV["rand_oben"]
    if stoff == "rand" and seite == "down":
        return UV["rand_unten"]
    return UV[stoff]


ANZEIGE = {
    # Figuren halten den Stab wie einen Gegenstand: oben die Laterne, unten der Griff in der Hand
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1.5, 0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 1.5, 0], "scale": [0.45, 0.45, 0.45]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 1.5, 0], "scale": [0.35, 0.35, 0.35]},
    "gui": {"rotation": [20, 45, 0], "translation": [0, 0.25, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0.25, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 6, 0], "scale": [0.6, 0.6, 0.6]},
}


def modell(farbe: str) -> dict:
    tex = f"{NS}:item/laterne/{farbe}"
    elemente = []
    for t in teile():
        faces = {}
        for seite in t["seiten"]:
            u1, v1, u2, v2 = _uv(t["stoff"], seite)
            faces[seite] = {"uv": [u1, v1, u2, v2], "texture": "#0"}
        el = {"from": list(t["a"]), "to": list(t["b"]), "faces": faces}
        if t["leuchtet"]:
            el["light_emission"] = 15
        elemente.append(el)
    return {"textures": {"0": tex, "particle": tex}, "elements": elemente, "display": ANZEIGE}


# ---- Bilder: flaches Symbol und Vorschau --------------------------------------------------------
SYMBOL = [
    "................",
    ".........ww.....",
    "........w..w....",
    ".......oRRRRo...",
    "......oPPPPPPo..",
    ".....oPPmmPPPfo.",
    ".....oPmmPPsPfo.",
    ".....oPmmPPPPfo.",
    ".....oPPmmPPPfo.",
    "......oPPPPPfo..",
    ".......oRRRRo...",
    ".........hd.....",
    "........hd......",
    ".......hd.......",
    "......hd........",
    ".....hd.........",
]


def symbol(farbe: str = STAB_FARBE) -> Image.Image:
    """16 × 16: runde Laterne mit Mondsichel und Stern, darunter schräg der Stab."""
    papier, falte, motiv = (_f(h) for h in FARBEN[farbe])
    farben = {"o": (46, 30, 34, 255), "R": _f(RAND), "P": papier, "f": falte,
              "m": motiv, "s": _heller(motiv, 0.6), "w": _f(DRAHT), "h": _f(HOLZ), "d": _dunkler(_f(HOLZ), 0.25)}
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, zeile in enumerate(SYMBOL):
        for x, z in enumerate(zeile):
            if z != ".":
                img.putpixel((x, y), farben[z])
    return img


def symbole() -> dict[str, Image.Image]:
    """Flache Bilder der Figuren-Laternen für Bedrock (pfotenhain.laterne_<farbe>)."""
    return {f"laterne_{farbe}": symbol(farbe) for farbe in FARBEN}


def geyser_items() -> list[dict]:
    """Einträge für pfotenhain_items.json: die Laternen in der Hand der Figuren."""
    return [{"type": "definition", "model": f"{NS}:laterne/{farbe}", "bedrock_identifier": f"{NS}:laterne_{farbe}",
             "display_name": "Laterne",
             "bedrock_options": {"icon": f"{NS}.laterne_{farbe}", "allow_offhand": True, "display_handheld": False},
             "components": {"minecraft:max_stack_size": 1}} for farbe in FARBEN]


def vorschau(out: Path, groesse=192):
    """Jede Farbe von zwei Seiten (Mond und Sterne, Sonne und Sterne), darunter das flache Symbol."""
    from . import moebel
    bilder = []
    for farbe in FARBEN:
        bild = np.asarray(textur(farbe))
        flaechen = []
        lo, hi = [1e9] * 3, [-1e9] * 3
        for t in teile():
            for i in range(3):
                lo[i] = min(lo[i], t["a"][i])
                hi[i] = max(hi[i], t["b"][i])
            for seite in t["seiten"]:
                flaechen.append((seite, moebel._ecken(t["a"], t["b"], seite), bild, _uv(t["stoff"], seite),
                                 t["leuchtet"]))
        bilder.append([moebel.zeichne_flaechen(flaechen, lo, hi, groesse, winkel_y=w) for w in (-45.0, 135.0)])
    zelle = groesse + 16
    img = Image.new("RGBA", (len(bilder) * zelle + 16, groesse * 2 + 120), (38, 34, 58, 255))
    for i, (vorn, hinten) in enumerate(bilder):
        x = 16 + i * zelle
        img.alpha_composite(vorn, (x, 8))
        img.alpha_composite(hinten, (x, groesse))
        s = symbol(list(FARBEN)[i]).resize((96, 96), Image.Resampling.NEAREST)
        img.alpha_composite(s, (x + (groesse - 96) // 2, groesse * 2 + 8))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


# ---- Ausgabe ---------------------------------------------------------------------------------------
def _json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", "utf-8")


def build(assets: Path):
    """Nach items.write_java: 3D-Modelle, Texturen, Item-Definitionen (auch für den Laternenstab)."""
    tex = assets / NS / "textures" / "item" / "laterne"
    models = assets / NS / "models" / "item" / "laterne"
    defs = assets / NS / "items" / "laterne"
    for d in (tex, models, defs):
        if d.exists():
            for p in d.iterdir():
                p.unlink()
        d.mkdir(parents=True, exist_ok=True)
    for farbe in FARBEN:
        textur(farbe).save(tex / f"{farbe}.png")
        _json(models / f"{farbe}.json", modell(farbe))
        _json(defs / f"{farbe}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/laterne/{farbe}"}})
    # Der Laternenstab: im Inventar und im Rahmen das flache Bild, in der Hand und auf dem Boden in 3D
    _json(assets / NS / "items" / "laternenstab.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["gui", "fixed"], "model": {"type": "minecraft:model", "model": f"{NS}:item/laternenstab"}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/laterne/{STAB_FARBE}"}}})
    vorschau(ROOT / "docs" / "bilder" / "laternen.png")


def main():
    vorschau(ROOT / "docs" / "bilder" / "laternen.png")
    print("Vorschau: docs/bilder/laternen.png")


if __name__ == "__main__":
    main()
