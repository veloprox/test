"""Skins der Nachbarn aus bewohner.yml (64×64, Spieler-Format, alles eigene Pixelkunst).

40 Tierarten, die es unter den festen Figuren noch nicht gibt. Die Kleidung verrät den Charakter:
gemütlich trägt Strick, sportlich Trikot, Stirnband oder Kletterzeug, grummelig Weste, Mütze oder
Strickjacke, schick Kleid, Fliege oder Schmuck, fröhlich bunte Farben, fürsorglich Strickjacke und
Halstuch, verträumt weiche Pastelltöne mit Wolken, Tropfen und Sternen, neugierig etwas zum Entdecken
(Fernglas, Brille, Zollstock). Die Funktionsnamen sind die IDs aus bewohner.yml. Aufruf über tools.pack.build oder direkt:
    python -m tools.pack.bewohner_skins   -> Skins, Vorschau (dist/vorschau/bewohner.png) und
                                             Übersicht für die Doku (docs/bilder/nachbarn.png)
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image

from .skins import DOC_IMAGES, OUT, ROOT, P, Skin, apron, arms, hat_ring, head, legs, preview, strap, tail, torso, view

PREVIEW = ROOT / "dist" / "vorschau" / "bewohner.png"
UEBERSICHT = DOC_IMAGES / "nachbarn.png"
RES = ROOT / "plugin" / "src" / "main" / "resources"

SEITEN = ("front", "back", "left", "right")


def _ringsum(sk: Skin, part: str, color: str, rows):
    for face in SEITEN:
        sk.fill(part, face, color, rows=list(rows))


def _streifen(sk: Skin, part: str, color: str, rows):
    """Waagerechte Streifen rund um ein Körperteil."""
    _ringsum(sk, part, color, rows)


def _stacheln(sk: Skin, part: str, face: str, rows=None, cols=None,
              farben=("#5e4430", "#7a5a40", "#d8c09a")):
    """Igelstacheln: kurze schräge Striche in drei Tönen (Grund, Mitte, Spitze)."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            k = (x + 2 * y) % 4
            sk.px(part, face, x, y, farben[2] if k == 0 else farben[1] if k == 2 else farben[0])


def _locken(sk: Skin, part: str, face: str, a: str, b: str, rows=None, cols=None):
    """Lockiges Fell oder Wolle: Schachbrett aus zwei Tönen."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            sk.px(part, face, x, y, a if (x + y) % 2 == 0 else b)


# ---- gemütlich -----------------------------------------------------------------------------------

def broesel() -> Skin:
    """Bär: dicker Senf-Strickpulli mit Zopfmuster, Cordhose, rote Hausschuhe."""
    sk = Skin("broesel", slim=False)
    fur, light, dark, inner = "#8d5f3a", "#d9b48c", "#5e3d24", "#b9835a"
    pal = P(F=fur, L=light, D=dark, I=inner, N="#24160d")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F L N N L F F",
        "F L L L L L L F",
        "F F L L L L F F",
    ], pal, fur, sides={"right": [".", ".", ".", ".", ". . . . . . . L", ". . . . . . L L"],
                        "left": [".", ".", ".", ".", "L . . . . . . .", "L L . . . . . ."]})
    # runde Ohren an den oberen Ecken
    sk.grid("hat", "front", ["D I . . . . I D", "D D . . . . D D"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", "D D . . . . D D", "D D . . . . D D"], pal)
    sk.grid("hat", "right", [". . . . . . D D", ". . . . . . D D"], pal)
    sk.grid("hat", "left", ["D D . . . . . .", "D D . . . . . ."], pal)
    pulli, zopf, hose = "#d9a441", "#b8862e", "#6b4a35"
    torso(sk, pulli, hose, waist=10, inner=light, neck="round")
    _ringsum(sk, "body", zopf, [0])
    for face in ("front", "back"):
        for y in range(1, 10):
            for x in (1, 5):
                sk.px("body", face, x + (y % 2), y, zopf)
    _ringsum(sk, "body", zopf, [9])
    arms(sk, pulli, fur, dark, sleeve_rows=10, cuff=zopf)
    legs(sk, hose, fur, "#a8473b", pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", "#f0e0c0", rows=[10], cols=[1, 2])  # Bommel an den Hausschuhen
    tail(sk, [fur, dark], start=10, length=1)
    return sk


def bommel() -> Skin:
    """Meerschweinchen: dreifarbiges Fell, gelbe Strickjacke, Möhre in der Tasche."""
    sk = Skin("bommel", slim=True)
    fur, white, patch, pink, blush = "#e3a05a", "#f8f1e4", "#6b4630", "#e89a96", "#f3b6a8"
    pal = P(F=fur, L=white, D=patch, K=pink, R=blush)
    head(sk, [
        "D D F L L F F F",
        "D D F L L F F F",
        "D F F L L F F F",
        "F W E L L W E F",
        "F E E L L E E F",
        "L R L K K L R L",
        "L L L L L L L L",
        "F L L L L L L F",
    ], pal, fur, top=[
        "D D D F F F F F", "D D F F F F F F", "D D F F L F F F", "F F F L L F F F",
        "F F F L L F F F", "F F F L L F F F", "D D F L L F F F", "D D F L L F F F",
    ], sides={"right": ["F F F F F F D D", "F F F F F F F D", "L F F F F F F F", ". . . . . . . .",
                        ". . . . . L L L", ". . . . L L L L"],
              "left": ["F F F F F F F F", "F F F F F F F F", "F F F F F F F L", ". . . . . . . .",
                       "L L L . . . . .", "L L L L . . . ."]})
    sk.fill("head", "back", patch, rows=[0, 1, 2], cols=[4, 5, 6, 7])
    # kleine Blütenblatt-Ohren an den Seiten
    sk.grid("hat", "right", [". . . . D K . .", ". . . . D D . ."], pal)
    sk.grid("hat", "left", [". . K D . . . .", ". . D D . . . ."], pal)
    jacke, knopf, hemd, hose = "#f2d27a", "#c98f3a", "#fbf3e3", "#8a6a4a"
    torso(sk, jacke, hose, waist=9, inner=hemd, neck="v", buttons=knopf)
    for x in range(8):
        sk.px("body", "front", x, 8, "#e0b85c")
    sk.px("body", "front", 6, 5, "#e8742a")  # Möhre in der Tasche
    sk.px("body", "front", 6, 4, "#5aa83c")
    sk.px("body", "front", 5, 6, "#e0b85c")
    sk.px("body", "front", 6, 6, "#e0b85c")
    arms(sk, jacke, fur, "#f2c4b8", sleeve_rows=9, cuff="#e0b85c")
    legs(sk, hose, fur, "#e8a0a8", pants_rows=9, shoe_rows=2)
    return sk


# ---- sportlich -----------------------------------------------------------------------------------

def flitz() -> Skin:
    """Hase: blaues Trikot mit der Nummer 7, Stirnband, rote Laufschuhe, Puschelschwanz."""
    sk = Skin("flitz", slim=False)
    fur, white, inner, dark, nose, ohr = "#cbb89d", "#f6f1e8", "#eea3b0", "#8a7458", "#d77a8a", "#a8916f"
    pal = P(F=fur, L=white, K=inner, D=dark, N=nose, O=ohr)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F L L N N L L F",
        "F L L W W L L F",
        "F F L L L L F F",
    ], pal, fur)
    # lange Ohren, nach hinten gelegt (vom Rennen)
    sk.grid("hat", "front", [". O K . . K O .", ". O K . . K O ."], pal)
    sk.grid("hat", "top", [". O O . . O O ."] * 7 + [". O K . . K O ."], pal)
    sk.grid("hat", "back", [". O O . . O O .", ". O O . . O O .", ". O O . . O O .", ". D D . . D D ."], pal)
    rot, trikot, hose = "#d2463c", "#4d86c6", "#2b3f63"
    _streifen(sk, "hat", rot, [2])  # Stirnband
    torso(sk, trikot, hose, waist=8, inner=white, neck="v")
    for face in ("left", "right"):
        for y in range(0, 8):
            sk.px("body", face, 1, y, white)
            sk.px("body", face, 2, y, white)
    sk.grid("body", "back", [".", ".", ". . W W W W . .", ". . . . . W . .", ". . . . W . . .",
                             ". . . W . . . .", ". . . W . . . ."], {"W": white})
    sk.px("body", "front", 5, 2, white)  # kleines Abzeichen
    sk.px("body", "front", 6, 2, rot)
    tail(sk, [white], start=9, length=0)
    arms(sk, trikot, fur, white, sleeve_rows=4, cuff=white)
    for part in ("rarm", "larm"):
        _ringsum(sk, part, rot, [9])  # Schweißband
    legs(sk, hose, fur, rot, pants_rows=5, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, white, [9])
        sk.fill(part, "bottom", white)
    return sk


def kora() -> Skin:
    """Känguru: orange Sporttop, Beutel am Bauch, Leggings, türkise Laufschuhe, kräftiger Schwanz."""
    sk = Skin("kora", slim=True)
    fur, light, dark, inner = "#c4865a", "#efd4b4", "#7d4f30", "#e3a988"
    pal = P(F=fur, L=light, D=dark, I=inner, N="#2a1a12")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "E W E F F E W E",
        "F E E F F E E F",
        "F F F N N F F F",
        "F F L L L L F F",
        "F L L L L L L F",
    ], pal, fur)
    # hohe, spitze Ohren
    sk.grid("hat", "front", ["D I . . . . I D", "D . . . . . . D"], pal)
    sk.grid("hat", "top", [".", ".", ".", "D . . . . . . D", "D . . . . . . D", "D I . . . . I D",
                           "D I . . . . I D", "D D . . . . D D"], pal)
    tuerkis, top, leggings = "#3fb0a6", "#ee8a3c", "#2f2f3a"
    _streifen(sk, "hat", tuerkis, [2])  # Stirnband
    torso(sk, top, leggings, waist=7, inner=light, neck="round")
    _ringsum(sk, "body", "#f7f1e6", [6])
    for x in range(2, 6):  # Beutel
        sk.px("body", "front", x, 7, "#d9b48f")
        sk.px("body", "front", x, 8, light)
        sk.px("body", "front", x, 9, light)
    arms(sk, top, fur, dark, sleeve_rows=3)
    for part in ("rarm", "larm"):
        _ringsum(sk, part, tuerkis, [9])
    legs(sk, leggings, fur, tuerkis, pants_rows=9, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.fill(part, "bottom", "#f7f1e6")
    tail(sk, [fur, fur, fur, fur, dark], start=8, length=12)
    return sk


# ---- grummelig -----------------------------------------------------------------------------------

def knorz() -> Skin:
    """Nashorn: schwere Brauen, Horn, Schiebermütze, karierte Strickweste über weißem Hemd."""
    sk = Skin("knorz", slim=False)
    grey, light, dark, horn, horn_d = "#8b8f95", "#a9adb3", "#62666c", "#e6dcc4", "#c9bc9f"
    pal = P(F=grey, L=light, D=dark, H=horn, J=horn_d, E="#17171a")
    head(sk, [
        "F F F F F F F F",
        "F L F F F F L F",
        "F D D F F D D F",
        "F F F D D F F F",
        "F E E F F E E F",
        "F F F F F F F F",
        "F D F F F F D F",
        "F F D D D D F F",
    ], pal, grey, top=["F F L F F F L F", "F F F F F F F F"] * 4,
        sides={"right": [".", ".", ".", ". . . . . D F F", ". . . . D F F F", ". . . . . D F F"],
               "left": [".", ".", ".", "F F D . . . . .", "F F F D . . . .", "F F D . . . . ."]})
    # Horn auf der Schnauze (zweite Ebene, steht etwas vor)
    sk.grid("hat", "front", [".", ".", ".", ".", ".", ". . . H . . . .", ". . . H J . . .", ". . . . . . . ."], pal)
    # Schiebermütze, Ohren schauen seitlich heraus
    kappe, kappe_d = "#6d6152", "#564b3f"
    hat_ring(sk, kappe, rows=(0,))
    sk.fill("hat", "front", kappe_d, rows=[1], cols=range(1, 7))
    sk.grid("hat", "right", [". . . . D D . ."], pal)
    sk.grid("hat", "left", [". . D D . . . ."], pal)
    hemd, weste, raute, hose = "#e9e4d8", "#6b5a48", "#8a745c", "#3f4148"
    torso(sk, weste, hose, waist=9, inner=hemd, neck="v", buttons="#cdbb8e")
    for face in ("front", "back"):
        for y in range(1, 9):
            for x in range(8):
                if (x + y) % 4 == 0 and not (face == "front" and x == 4):
                    sk.px("body", face, x, y, raute)
    for x, y in ((5, 4), (6, 5), (6, 6)):
        sk.px("body", "front", x, y, "#d4b14a")  # Uhrkette
    for face in ("left", "right"):
        sk.fill("body", face, hemd, rows=[0])
    arms(sk, hemd, grey, dark, sleeve_rows=10)
    legs(sk, hose, grey, "#2a2522", pants_rows=10, shoe_rows=2)
    tail(sk, [grey, dark], start=10, length=2)
    return sk


def hedda() -> Skin:
    """Igel: Stacheln auf Kopf und Rücken, müder Blick, grüne Strickjacke, Rock."""
    sk = Skin("hedda", slim=True)
    face, face_d, spine = "#dcc3a0", "#bfa27c", "#5e4430"
    pal = P(F=face, D=face_d, S=spine, N="#2a1c14", K="#e8a8a0")
    head(sk, [
        ".",
        ".",
        "S S F F F F S S",
        "S D D F F D D S",
        "F E E F F E E F",
        "F K F F F F K F",
        "F F F N N F F F",
        "D F F F F F F D",
    ], pal, face)
    _stacheln(sk, "head", "front", rows=[0, 1])
    for f in ("top", "back"):
        _stacheln(sk, "head", f)
    _stacheln(sk, "head", "right", cols=range(0, 6))
    _stacheln(sk, "head", "left", cols=range(2, 8))
    # Stacheln stehen ab (zweite Ebene)
    for f in ("top", "back"):
        _stacheln(sk, "hat", f)
    _stacheln(sk, "hat", "right", rows=range(0, 6), cols=range(0, 4))
    _stacheln(sk, "hat", "left", rows=range(0, 6), cols=range(4, 8))
    _stacheln(sk, "hat", "front", rows=[0])
    sk.grid("hat", "right", [".", ". . . . D . . ."], pal)  # kleine Ohren
    sk.grid("hat", "left", [".", ". . . D . . . ."], pal)
    jacke, jacke_d, bluse, rock = "#5d7b4a", "#4a6339", "#efe6d2", "#6b4a35"
    torso(sk, jacke, rock, waist=9, inner=bluse, neck="v")
    for y in range(2, 9):
        sk.px("body", "front", 3, y, jacke_d)
    sk.px("body", "front", 2, 2, "#c05a6a")  # Brosche
    _ringsum(sk, "body", jacke_d, [8])
    _stacheln(sk, "jacket", "back", rows=range(0, 7), cols=range(1, 7))  # Stacheln auf dem Rücken
    arms(sk, jacke, face, face_d, sleeve_rows=10, cuff=jacke_d)
    legs(sk, rock, face, "#4a3a2a", pants_rows=5, shoe_rows=2)
    return sk


# ---- schick --------------------------------------------------------------------------------------

def viola() -> Skin:
    """Katze: bernsteinfarbene Augen, Wimpern, violettes Kleid, Perlenkette, Armreif."""
    sk = Skin("viola", slim=True)
    fur, light, dark, eye = "#9d9aa6", "#ebe8f0", "#77737f", "#e0a83a"
    pal = P(F=fur, L=light, D=dark, I=eye, K="#e79bb0", N="#e79bb0")
    head(sk, [
        "F F D F F D F F",
        "F F F D D F F F",
        "F F F F F F F F",
        "E I E F F E I E",
        "F I I F F I I F",
        "L L L N N L L L",
        "D L L L L L L D",
        "F F L L L L F F",
    ], pal, fur, top=["F F F D D F F F", "F F D F F D F F"] * 4,
        sides={"right": [". . . . D . . .", ". . . D . . . .", ". . . . D . . ."],
               "left": [". . . D . . . .", ". . . . D . . .", ". . . D . . . ."]})
    # spitze Katzenohren
    sk.grid("hat", "front", ["F K . . . . K F"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", "F . . . . . . F", "F F . . . . F F"], pal)
    kleid, kleid_h, perle, gold = "#8e5cc2", "#c9a6e8", "#f7f2fa", "#e3c25a"
    torso(sk, kleid, kleid, waist=12, inner=light, neck="round")
    for x in (1, 2, 3, 4, 5, 6):
        sk.px("body", "front", x, 1 if x in (1, 6) else 2, perle)
    _ringsum(sk, "body", kleid_h, [7])
    sk.px("body", "front", 5, 7, "#6a3d99")  # Schleife
    sk.px("body", "front", 6, 7, "#6a3d99")
    arms(sk, kleid, fur, light, sleeve_rows=2)
    for part in ("rarm", "larm"):
        _ringsum(sk, part, gold, [9])
    legs(sk, kleid, fur, "#4b2a6e", pants_rows=4, shoe_rows=2)
    tail(sk, [fur, fur, fur, dark, dark], start=8, length=10)
    return sk


def odette() -> Skin:
    """Pudel: Lockenfell, Haarknoten mit Schleife, rosa Kleid mit Punkten, Puschel an den Knöcheln."""
    sk = Skin("odette", slim=True)
    fur, curl, nose, bow = "#f6e8ee", "#e2c6d3", "#2a1a20", "#d6508a"
    pal = P(F=fur, C=curl, N=nose, B=bow, K="#f3a8c4")
    head(sk, [
        "C F C F F C F C",
        "F C F F F F C F",
        "C F F F F F F C",
        "C W E F F W E C",
        "C E E F F E E C",
        "C K F N N F K C",
        "C C F F F F C C",
        "F C C F F C C F",
    ], pal, fur)
    for f in ("top", "back", "left", "right"):
        _locken(sk, "head", f, fur, curl)
    # Haarknoten und lange Lockenohren (zweite Ebene)
    _locken(sk, "hat", "top", fur, curl, rows=range(2, 6), cols=range(2, 6))
    sk.grid("hat", "front", [". . C B B C . ."], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", ". . . B B . . .", ". . . B B . . ."], pal)
    _locken(sk, "hat", "right", curl, fur, rows=range(2, 8), cols=range(3, 8))
    _locken(sk, "hat", "left", curl, fur, rows=range(2, 8), cols=range(0, 5))
    kleid, punkt, guertel = "#e78fb5", "#fbeaf2", "#c9587f"
    torso(sk, kleid, kleid, waist=12, inner=fur, neck="round")
    for face in ("front", "back"):
        for x, y in ((1, 2), (5, 3), (3, 5), (6, 7), (1, 9), (4, 10), (2, 11)):
            sk.px("body", face, x, y, punkt)
    _ringsum(sk, "body", guertel, [6])
    sk.px("body", "front", 3, 6, bow)
    sk.px("body", "front", 4, 6, bow)
    arms(sk, kleid, fur, fur, sleeve_rows=3)
    for part in ("rarm", "larm"):
        for face in SEITEN:
            _locken(sk, part, face, fur, curl, rows=[9, 10])
    legs(sk, kleid, fur, "#b84a78", pants_rows=4, shoe_rows=1)
    for part in ("rleg", "lleg"):
        for face in SEITEN:
            _locken(sk, part, face, fur, curl, rows=[8, 9, 10])
    for y in (9, 10):  # Puschelschwanz
        for x in range(2, 6):
            sk.px("jacket", "back", x, y, fur if (x + y) % 2 == 0 else curl)
    return sk


# ---- fröhlich ------------------------------------------------------------------------------------

def funkel() -> Skin:
    """Eichhörnchen: Pinselohren, rote Bäckchen, gelbes Shirt mit Latzhose, riesiger Buschschwanz."""
    sk = Skin("funkel", slim=True)
    fur, light, dark, blush = "#d9692c", "#f8e6cc", "#9a4418", "#f08a7a"
    pal = P(F=fur, L=light, D=dark, R=blush, N="#3a1c10")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "R L L N N L L R",
        "F L L L L L L F",
        "F F L L L L F F",
    ], pal, fur)
    # Pinselohren
    sk.grid("hat", "front", ["D F . . . . F D", "F . . . . . . F"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", "D . . . . . . D", "D D . . . . D D", "F D . . . . D F",
                           "F F . . . . F F"], pal)
    shirt, latz, knopf = "#f4cf3a", "#4f9a5a", "#e8d36a"
    torso(sk, shirt, latz, waist=6)
    for y in range(0, 6):
        sk.px("body", "front", 1, y, latz)
        sk.px("body", "front", 6, y, latz)
        sk.px("body", "back", 1, y, latz)
        sk.px("body", "back", 6, y, latz)
    for y in range(3, 6):
        for x in range(1, 7):
            sk.px("body", "front", x, y, latz)
    sk.px("body", "front", 1, 3, knopf)
    sk.px("body", "front", 6, 3, knopf)
    sk.px("body", "front", 3, 4, "#8a5a2b")  # Eichel auf dem Latz
    sk.px("body", "front", 4, 4, "#6b4320")
    sk.px("body", "front", 3, 5, "#c98a4a")
    sk.px("body", "front", 4, 5, "#c98a4a")
    arms(sk, shirt, fur, dark, sleeve_rows=3)
    legs(sk, latz, fur, "#c0453a", pants_rows=9, shoe_rows=2)
    # Buschschwanz den ganzen Rücken hinauf (zweite Ebene, steht ab)
    schwanz = [light, fur, "#e8803e", fur, "#e8803e", fur, fur, "#e8803e", fur, fur, dark, dark]
    for y in range(12):
        breite = range(1, 7) if 1 <= y <= 10 else range(2, 6)
        for x in breite:
            sk.px("jacket", "back", x, y, schwanz[y])
    for y in range(0, 6):
        c = dark if y < 3 else fur
        sk.px("lpants", "back", 2, y, c)
        sk.px("lpants", "back", 3, y, c)
        sk.px("rpants", "back", 0, y, c)
        sk.px("rpants", "back", 1, y, c)
    return sk


def wuschel() -> Skin:
    """Alpaka: Wuschelpony, Bananenohren, Regenbogen-Poncho mit Fransen, hellblaue Hose."""
    sk = Skin("wuschel", slim=False)
    wool, shade, face, muzzle = "#f1e4c8", "#dccaa5", "#e6d3ae", "#c9b089"
    pal = P(F=face, U=wool, S=shade, M=muzzle, N="#4a3426")
    head(sk, [
        "U S U S U S U S",
        "S U S U S U S U",
        "F F F F F F F F",
        "E W E F F E W E",
        "F E E F F E E F",
        "F F M M M M F F",
        "F F M N N M F F",
        "F F F M M F F F",
    ], pal, face)
    for f in ("top", "back"):
        _locken(sk, "head", f, wool, shade)
    for f in ("left", "right"):
        _locken(sk, "head", f, wool, shade, rows=range(0, 3))
    # Wuschelpony und Bananenohren (zweite Ebene)
    _locken(sk, "hat", "top", wool, shade, rows=range(1, 8), cols=range(1, 7))
    sk.grid("hat", "front", ["S U S U S U S U", ". S U S U S U .", ". . S . . U . ."], pal)
    sk.grid("hat", "top", ["U . . . . . . U", "U . . . . . . U", "S . . . . . . S", "S . . . . . . S"], pal)
    sk.grid("hat", "right", ["S U . . . . . .", "U S . . . . . ."], pal)
    sk.grid("hat", "left", [". . . . . . U S", ". . . . . . S U"], pal)
    farben = ["#d9534f", "#f0ad4e", "#f7d154", "#5cb85c", "#5bc0de", "#9b6bcc"]
    torso(sk, farben[0], "#7aa7cf", waist=10, inner=wool, neck="round")
    for i, y in enumerate(range(0, 10)):
        _ringsum(sk, "body", farben[(i // 2) % len(farben)] if i else wool, [y])
    for face in ("front", "back"):  # Fransen
        for x in range(8):
            sk.px("body", face, x, 10, farben[x % len(farben)] if x % 2 == 0 else "#7aa7cf")
    arms(sk, farben[1], wool, shade, sleeve_rows=0)
    for part in ("rarm", "larm"):
        for i, y in enumerate(range(0, 4)):
            _ringsum(sk, part, farben[i % len(farben)], [y])
        sk.fill(part, "top", farben[0])
    legs(sk, "#7aa7cf", wool, "#7a5233", pants_rows=10, shoe_rows=2)
    tail(sk, [wool, shade], start=10, length=1)
    return sk


# ---- fürsorglich ---------------------------------------------------------------------------------

def mathilda() -> Skin:
    """Schaf: dunkles Gesicht, Wollkopf, Strickjacke in Petrol, Wollknäuel in der Tasche."""
    sk = Skin("mathilda", slim=True)
    face, wool, shade, ear = "#6e5d50", "#f4f1ea", "#dcd6cb", "#5a4a3f"
    pal = P(F=face, U=wool, S=shade, D=ear, N="#2e241e", W="#fdfbf5", K="#b98a7e")
    head(sk, [
        "U S U S U S U S",
        "S U F F F F U S",
        "U F F F F F F U",
        "F W E F F W E F",
        "F E E F F E E F",
        "F K F F F F K F",
        "F F F N N F F F",
        "F F F F F F F F",
    ], pal, face)
    for f in ("top", "back"):
        _locken(sk, "head", f, wool, shade)
    _locken(sk, "head", "right", wool, shade, cols=range(0, 6))
    _locken(sk, "head", "left", wool, shade, cols=range(2, 8))
    # Wollhaube und Schlappohren (zweite Ebene)
    for f in ("top", "back"):
        _locken(sk, "hat", f, shade, wool)
    _locken(sk, "hat", "right", shade, wool, rows=range(0, 6), cols=range(0, 5))
    _locken(sk, "hat", "left", shade, wool, rows=range(0, 6), cols=range(3, 8))
    sk.grid("hat", "front", ["S U S U S U S U", "U . . . . . . S"], pal)
    sk.grid("hat", "right", [".", ".", ". . . . . D D .", ". . . . . D . ."], pal)
    sk.grid("hat", "left", [".", ".", ". D D . . . . .", ". . D . . . . ."], pal)
    jacke, jacke_d, bluse, rock = "#4fa3a8", "#3d8a8f", "#fbf6ec", "#7a6a8a"
    torso(sk, jacke, rock, waist=9, inner=bluse, neck="v", buttons="#f0d58a")
    for face_name in ("front", "back"):
        for y in range(1, 9, 2):
            for x in range(0, 8, 2):
                if not (face_name == "front" and 2 <= x <= 5 and y < 2):
                    sk.px("body", face_name, x + (y // 2) % 2, y, jacke_d)
    sk.px("body", "front", 6, 6, "#e889a8")  # Wollknäuel
    sk.px("body", "front", 6, 7, "#d06a8c")
    sk.px("body", "front", 7, 5, "#c9b07a")  # Stricknadel
    arms(sk, jacke, face, ear, sleeve_rows=10, cuff=jacke_d)
    legs(sk, rock, face, "#5a3e2a", pants_rows=4, shoe_rows=2)
    tail(sk, [wool, shade], start=10, length=1)
    return sk


def linus() -> Skin:
    """Otter: Schnurrhaare, rotes Halstuch, gestreifter Pulli, gelbe Gummistiefel."""
    sk = Skin("linus", slim=False)
    fur, light, dark = "#7a5a3e", "#dcc5a6", "#4e3726"
    pal = P(F=fur, L=light, D=dark, N="#2a1a12", B="#f6efe4")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "B L L N N L L B",
        "F L L L L L L F",
        "F F L L L L F F",
    ], pal, fur, sides={"right": [".", ".", ".", ".", ". . . . . . L L", ". . . . . L L L"],
                        "left": [".", ".", ".", ".", "L L . . . . . .", "L L L . . . . ."]})
    sk.grid("hat", "right", [".", ". . . . D D . .", ". . . . D . . ."], pal)  # kleine runde Ohren
    sk.grid("hat", "left", [".", ". . D D . . . .", ". . . D . . . ."], pal)
    weiss, blau, hose, tuch = "#f1efe8", "#2f4a6e", "#3d5a7a", "#c94a3a"
    torso(sk, weiss, hose, waist=9, inner=weiss, neck="round")
    _streifen(sk, "body", blau, [2, 4, 6, 8])
    sk.grid("body", "front", [". T T T T T T .", ". . T T T T . .", ". . . T T . . ."], {"T": tuch})
    sk.fill("body", "back", tuch, rows=[0])
    arms(sk, weiss, fur, dark, sleeve_rows=9)
    for part in ("rarm", "larm"):
        _streifen(sk, part, blau, [2, 4, 6, 8])
    legs(sk, hose, fur, "#e8c13a", pants_rows=8, shoe_rows=4)
    tail(sk, [fur, fur, dark, dark], start=8, length=8)
    return sk


# ---- gemütlich (0.8) -----------------------------------------------------------------------------

def tuempel() -> Skin:
    """Wasserschwein: stumpfe Schnauze, Mandarine auf dem Kopf, hellblauer Pulli mit Wellen, Badelatschen."""
    sk = Skin("tuempel", slim=False)
    fur, light, dark, snout, nose = "#a8794f", "#c99a6c", "#6e4a2e", "#8c6240", "#2a1a10"
    pal = P(F=fur, L=light, D=dark, S=snout, N=nose)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "S S S S S S S S",
        "S S N S S N S S",
        "F S S D D S S F",
    ], pal, fur, sides={"right": [".", ".", ".", ".", ".", ". . . . . S S S", ". . . . S S S S", ". . . . . S S S"],
                        "left": [".", ".", ".", ".", ".", "S S S . . . . .", "S S S S . . . .", "S S S . . . . ."]})
    # kleine runde Ohren oben an den Seiten
    sk.grid("hat", "front", ["D . . . . . . D"], pal)
    sk.grid("hat", "right", [". . . . . D D .", ". . . . . D . ."], pal)
    sk.grid("hat", "left", [". D D . . . . .", ". . D . . . . ."], pal)
    # eine Mandarine auf dem Kopf, ganz ruhig balanciert
    orange, orange_d, blatt = "#f28c28", "#cf6a18", "#5aa83c"
    mpal = {"O": orange, "P": orange_d, "B": blatt}
    sk.grid("hat", "top", [".", ".", ". . . . B . . .", ". . . O O B . .", ". . O O O P . .", ". . P O O P . .",
                           ". . . P P . . .", "."], mpal)
    sk.grid("hat", "front", [". . . O P . . ."], mpal)
    pulli, welle, rand, hose, latsche = "#86b7d9", "#f2f8fc", "#6a9fc4", "#6b5a48", "#e0823a"
    torso(sk, pulli, hose, waist=9, inner=rand, neck="round")
    _ringsum(sk, "body", rand, [8])
    for face in SEITEN:  # Wellenmuster
        w, _ = sk.size("body", face)
        for x in range(w):
            sk.px("body", face, x, 4 + (x % 2), welle)
    arms(sk, pulli, fur, dark, sleeve_rows=10, cuff=rand)
    for part in ("rarm", "larm"):
        for face in SEITEN:
            w, _ = sk.size(part, face)
            for x in range(w):
                sk.px(part, face, x, 4 + (x % 2), welle)
    legs(sk, hose, fur, latsche, pants_rows=5, shoe_rows=1)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", latsche, rows=[10], cols=[1, 2])  # Riemen der Badelatschen
    return sk


# ---- sportlich (0.8) -----------------------------------------------------------------------------

def kraxl() -> Skin:
    """Steinbock: geriffelte Hörner, Kinnbart, Stirnband, Kletterseil über der Schulter, Gurt mit Karabiner."""
    sk = Skin("kraxl", slim=False)
    fur, light, dark, horn, horn_d = "#9c8a6e", "#c9b99a", "#5e5040", "#ead9b6", "#a8936e"
    pal = P(F=fur, L=light, D=dark, H=horn, J=horn_d, N="#2a2018")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F F L L F F F",
        "F F L N N L F F",
        "F F F D D F F F",
    ], pal, fur, top=["F F F D D F F F"] * 8)
    rot, seil, seil_d, gurt, silber = "#c8463a", "#f2c84a", "#c99a2e", "#33363d", "#cfd3d8"
    _streifen(sk, "hat", "#3f8f5a", [2])  # Stirnband
    # Hörner: setzen vorne oben an und biegen sich über den Kopf nach hinten
    sk.grid("hat", "front", [". H H . . H H .", ". J H . . H J ."], pal)
    sk.grid("hat", "top", [". J H . . H J .", ". H J . . J H .", ". J H . . H J .", ". H J . . J H .",
                           ". J H . . H J .", ". H J . . J H .", ". J H . . H J .", ". H J . . J H ."], pal)
    sk.grid("hat", "back", [". H J . . J H .", ". J H . . H J .", ". . J . . J . ."], pal)
    sk.grid("hat", "right", [".", ".", ".", ". . . . . D D .", ". . . . . . D ."], pal)  # Ohren
    sk.grid("hat", "left", [".", ".", ".", ". D D . . . . .", ". D . . . . . ."], pal)
    torso(sk, rot, "#5f6b45", waist=9, inner=light, neck="round")
    for x in (3, 4):  # Kinnbart
        sk.px("jacket", "front", x, 0, dark)
    for y in range(0, 9):  # Seil über der Schulter
        x = round(y * 6 / 8)
        for dx in (0, 1):
            c = seil if (y + dx) % 2 == 0 else seil_d
            sk.px("body", "front", x + dx, y, c)
            sk.px("body", "back", 6 - x + dx, y, c)
    for face in SEITEN:
        sk.fill("body", face, gurt, rows=[9])
    for x, y in ((6, 9), (6, 10), (5, 10)):  # Karabiner
        sk.px("body", "front", x, y, silber)
    for x in range(2, 6):  # Kreidebeutel hinten
        sk.px("body", "back", x, 10, "#f4f1ea")
        sk.px("body", "back", x, 11, "#e2ddd2")
    arms(sk, rot, fur, dark, sleeve_rows=4, cuff="#a83a30")
    legs(sk, "#5f6b45", fur, "#7a4e2d", pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", rot, rows=[10], cols=[1, 2])  # Schnürung der Kletterschuhe
    tail(sk, [fur, dark], start=10, length=1)
    return sk


# ---- grummelig (0.8) -----------------------------------------------------------------------------

def scholle() -> Skin:
    """Walross: Borstenschnauze, lange Stoßzähne, Schiffermütze mit Abzeichen, dunkelblauer Troyer, Gummistiefel."""
    sk = Skin("scholle", slim=False)
    skin, dark, snout, borste, tusk = "#a07862", "#6e4f40", "#d2ad94", "#8a6656", "#f4efe2"
    pal = P(F=skin, D=dark, S=snout, B=borste, T=tusk, E="#1a1210")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F D D F F D D F",
        "F E E F F E E F",
        "F F F F F F F F",
        "S S B S S B S S",
        "S B S S S S B S",
        "F S T S S T S F",
    ], pal, skin, sides={"right": [".", ".", ".", ".", ".", ". . . . . S S S", ". . . . . . S S"],
                         "left": [".", ".", ".", ".", ".", "S S S . . . . .", "S S . . . . . ."]})
    navy, rand, gold = "#2b3a55", "#151a24", "#d4b14a"
    hat_ring(sk, navy, rows=(0,))
    sk.fill("hat", "front", rand, rows=[1], cols=range(0, 8))
    sk.px("hat", "front", 3, 0, gold)
    sk.px("hat", "front", 4, 0, gold)
    troyer, troyer_d, hose, stiefel = "#34465e", "#283850", "#6b5240", "#24262b"
    torso(sk, troyer, hose, waist=9)
    _ringsum(sk, "body", troyer_d, [0, 1, 8])
    for y in range(0, 3):  # Reißverschluss am Kragen
        sk.px("body", "front", 4, y, "#c9c9c9")
    for face in SEITEN:  # Rippenmuster
        w, _ = sk.size("body", face)
        for x in range(0, w, 2):
            for y in range(2, 8):
                sk.px("body", face, x, y, troyer_d)
    for x in (2, 5):  # Stoßzähne reichen bis auf die Brust
        for y in range(0, 2):
            sk.px("jacket", "front", x, y, tusk)
    arms(sk, troyer, skin, dark, sleeve_rows=10, cuff=troyer_d)
    legs(sk, hose, skin, stiefel, pants_rows=8, shoe_rows=4)
    return sk


# ---- schick (0.8) --------------------------------------------------------------------------------

def fabrice() -> Skin:
    """Pinguin: der Frack ist angewachsen. Dazu eine Baskenmütze, rote Fliege und goldene Knöpfe."""
    sk = Skin("fabrice", slim=False)
    black, black_h, white, beak, beak_d = "#22262e", "#3a404c", "#f4f4f0", "#f0a03a", "#c97a22"
    pal = P(F=black, H=black_h, L=white, O=beak, P=beak_d, E="#101216")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F L L F F L L F",
        "L W E L L W E L",
        "L E E L L E E L",
        "L L L O O L L L",
        "F L L P P L L F",
        "F F L L L L F F",
    ], pal, black, sides={"right": [".", ".", ". . . . . . L L", ". . . . . L L L", ". . . . . L L L", ". . . . . . L L"],
                          "left": [".", ".", "L L . . . . . .", "L L L . . . . .", "L L L . . . . .", "L L . . . . . ."]})
    beret, beret_d = "#3a64b8", "#2c4f94"
    hat_ring(sk, beret, rows=(0,))
    sk.fill("hat", "right", beret, rows=[1], cols=range(1, 8))  # schräg aufgesetzt
    sk.fill("hat", "front", beret, rows=[1], cols=range(0, 3))
    sk.px("hat", "top", 3, 3, beret_d)
    sk.px("hat", "top", 4, 3, beret_d)
    rot, rot_d, gold = "#c8323c", "#9a2430", "#e3c25a"
    torso(sk, black, black, waist=12)
    for y in range(0, 12):  # weißer Bauch
        xs = range(2, 6) if y in (0, 11) else range(1, 7)
        for x in xs:
            sk.px("body", "front", x, y, white)
    sk.grid("body", "front", [". R R K K R R .", ". . R . . R . ."], {"R": rot, "K": rot_d})  # Fliege
    for y in (3, 5, 7):
        sk.px("body", "front", 4, y, gold)
    arms(sk, black, black, black_h, sleeve_rows=0)
    for part in ("rarm", "larm"):
        sk.fill_all(part, black_h, rows=[11])
    legs(sk, black, black, beak, pants_rows=10, shoe_rows=2)
    tail(sk, [black, black_h], start=10, length=1)
    return sk


# ---- fröhlich (0.8) ------------------------------------------------------------------------------

def quirl() -> Skin:
    """Quokka: rundes Lachgesicht, kleine Ohren, Blüte am Ohr, pinkes Shirt mit gelben Blüten, Mint-Shorts."""
    sk = Skin("quirl", slim=True)
    fur, light, dark, blush, mouth = "#b98a5e", "#ead2b2", "#7d5a3c", "#f0907a", "#5a3020"
    pal = P(F=fur, L=light, D=dark, R=blush, M=mouth, N="#2a1a12")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "R L L N N L L R",
        "F M L L L L M F",
        "F L M M M M L F",
    ], pal, fur)
    sk.grid("hat", "front", ["D F . . . . F D", "D . . . . . . D"], pal)  # runde Ohren
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", "D D . . . . D D", "D F . . . . F D"], pal)
    bluete, mitte = "#ff6fa8", "#f7d154"
    sk.grid("hat", "left", [". K K . . . . .", "K Y K . . . . .", ". K . . . . . ."], {"K": bluete, "Y": mitte})
    sk.px("hat", "front", 7, 1, bluete)
    shirt, punkt, shorts, schuh = "#e8559a", "#f7d154", "#5fd0b5", "#f2c84a"
    torso(sk, shirt, shorts, waist=8, inner=light, neck="round")
    for face in ("front", "back"):  # gelbe Blüten
        for x, y in ((1, 2), (5, 1), (3, 4), (6, 5), (1, 6), (4, 7)):
            sk.px("body", face, x, y, punkt)
    for face in ("left", "right"):
        sk.px("body", face, 1, 3, punkt)
        sk.px("body", face, 2, 6, punkt)
    arms(sk, shirt, fur, dark, sleeve_rows=3)
    for part, face in (("rarm", "front"), ("rarm", "right")):  # Freundschaftsband
        for x in range(3):
            sk.px(part, face, x, 9, ("#5fd0b5", "#f7d154", "#ff6fa8")[x % 3])
    legs(sk, shorts, fur, schuh, pants_rows=4, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", "#ffffff", rows=[10], cols=[1, 2])
    tail(sk, [fur, dark], start=10, length=2)
    return sk


# ---- fürsorglich (0.8) ---------------------------------------------------------------------------

def salbei() -> Skin:
    """Koala: große Flauschohren, dicke Nase, salbeigrüne Strickjacke mit Kräuterzweig, lila Halstuch."""
    sk = Skin("salbei", slim=True)
    fur, light, dark, nose, fluff = "#9aa3aa", "#dde1e4", "#6f787f", "#2c2c33", "#f4f5f6"
    pal = P(F=fur, L=light, D=dark, N=nose, U=fluff)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E N N E E F",
        "F L N N N N L F",
        "F L L N N L L F",
        "F F L L L L F F",
    ], pal, fur)
    sk.grid("hat", "front", ["U U . . . . U U", "U D . . . . D U", "U U . . . . U U"], pal)  # Flauschohren
    sk.grid("hat", "right", [". . . . U U U U", ". . . . U D D U", ". . . . U D D U", ". . . . . U U ."], pal)
    sk.grid("hat", "left", ["U U U U . . . .", "U D D U . . . .", "U D D U . . . .", ". U U . . . . ."], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", "U U . . . . U U", "U D . . . . D U", "U U . . . . U U"], pal)
    jacke, jacke_d, bluse, tuch, tuch_d = "#9cb58a", "#7f9a6e", "#f6f0e2", "#b9a6d6", "#9a86bb"
    torso(sk, jacke, "#7a5a45", waist=9, inner=bluse, neck="v", buttons="#e9dcb8")
    for y in range(1, 9):  # Zopfmuster
        for x in (1, 6):
            sk.px("body", "front", x + (y % 2) * (1 if x == 1 else -1), y, jacke_d)
    sk.grid("body", "front", [". T T T T T T .", ". . T K K T . .", ". . . T T . . ."], {"T": tuch, "K": tuch_d})
    sk.fill("body", "back", tuch, rows=[0])
    sk.px("body", "front", 6, 4, "#5a8a4a")  # Kräuterzweig in der Brusttasche
    sk.px("body", "front", 6, 3, "#7ab060")
    sk.px("body", "front", 7, 3, "#b48ad6")
    _ringsum(sk, "body", jacke_d, [8])
    arms(sk, jacke, fur, dark, sleeve_rows=10, cuff=jacke_d)
    legs(sk, "#7a5a45", fur, "#5a3e2a", pants_rows=10, shoe_rows=2)
    return sk


# ---- verträumt -----------------------------------------------------------------------------------

def wolke() -> Skin:
    """Okapi: Samtohren, Fellhörnchen, Streifen an den Beinen, himmelblauer Wolkenpulli, langer Schal."""
    sk = Skin("wolke", slim=True)
    fur, light, dark, muzzle, ear = "#6a4038", "#e8dece", "#3a2420", "#9a7064", "#8a5a50"
    pal = P(F=fur, L=light, D=dark, M=muzzle, O=ear, K="#d9a59a", N="#1a100e")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "L F F F F F F L",
        "L D D L L D D L",
        "L W E L L W E L",
        "L L L L L L L L",
        "L L M N N M L L",
        "L L M M M M L L",
    ], pal, fur, sides={"right": [".", ".", ". . . . . . L L", ". . . . . L L L", ". . . . . L L L",
                                  ". . . . . L L L", ". . . . . . M M", ". . . . . . M M"],
                        "left": [".", ".", "L L . . . . . .", "L L L . . . . .", "L L L . . . . .",
                                 "L L L . . . . .", "M M . . . . . .", "M M . . . . . ."]})
    # Fellhörnchen und große Samtohren
    sk.grid("hat", "front", ["O K . O O . K O", "O K . . . . K O", "O . . . . . . O"], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", "O . . . . . . O", "O O . D D . O O", "O K . O O . K O", "O K . . . . K O"],
            pal)
    sk.grid("hat", "right", ["O O O O . . . .", "O K K O O . . .", ". O O O . . . ."], pal)
    sk.grid("hat", "left", [". . . . O O O O", ". . . O O K K O", ". . . . O O O ."], pal)
    himmel, himmel_d, wolke_c, schal, schal_d = "#a9d4ef", "#8cc0e2", "#fbfdff", "#c3a6e0", "#a688c8"
    torso(sk, himmel, "#9a8fc0", waist=10, inner=himmel_d, neck="round")
    wolken = [". W W . . . . .", "W W W W . . . .", ".", ". . . . . W W .", ". . . . W W W W", ".",
              ". . W W . . . .", ". W W W W . . ."]
    for face in ("front", "back"):
        sk.grid("body", face, ["."] * 2 + wolken, {"W": wolke_c})
    _ringsum(sk, "body", himmel_d, [9])
    for face in SEITEN:  # Schal um den Hals
        sk.fill("body", face, schal, rows=[0])
    for y in range(1, 9):  # ein Ende hängt vorne herunter
        sk.px("body", "front", 5, y, schal if y % 3 else schal_d)
        sk.px("body", "front", 6, y, schal)
    sk.px("body", "front", 5, 9, schal_d)
    sk.px("body", "front", 6, 9, schal_d)
    arms(sk, himmel, light, dark, sleeve_rows=10, cuff=himmel_d)
    legs(sk, "#9a8fc0", light, dark, pants_rows=4, shoe_rows=2)
    for part in ("rleg", "lleg"):  # Okapi-Streifen
        _ringsum(sk, part, fur, [5, 7])
    tail(sk, [fur, fur, dark], start=9, length=5)
    return sk


def tau() -> Skin:
    """Axolotl: rosa Haut, gefiederte Kiemen, breites Lächeln, mintgrüner Pulli mit Tautropfen, Bubikragen."""
    sk = Skin("tau", slim=True)
    skin, light, dark, gill, gill_d = "#f2a7c3", "#fbd6e4", "#c96f92", "#e8668f", "#c44a72"
    pal = P(F=skin, L=light, D=dark, G=gill, H=gill_d, E="#2a1420", R="#f58aa8")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "W E F F F F W E",
        "E E F F F F E E",
        "F R F F F F R F",
        "D F F F F F F D",
        "F D D D D D D F",
    ], pal, skin, top=["F F F F F F F F", "F L F F F F L F"] * 4)
    # drei gefiederte Kiemen auf jeder Seite
    kiemen = [". G G G . . . .", ". . H . H . . .", ". G G G G . . .", ". . H . H . . .", ". G G G . . . .",
              ". . H . H . . ."]
    sk.grid("hat", "right", kiemen, pal)
    sk.grid("hat", "left", [r[::-1] for r in kiemen], pal)
    sk.grid("hat", "front", ["H . . . . . . H", ".", "H . . . . . . H", ".", "H . . . . . . H"], pal)
    sk.grid("hat", "back", ["G G . . . . G G", ".", "G G . . . . G G", ".", "G G . . . . G G"], pal)
    mint, mint_d, tropfen, kragen = "#a8e0cf", "#86c9b4", "#6fb8e0", "#fbf8f2"
    torso(sk, mint, "#b9a6d6", waist=9, inner=kragen, neck="round")
    sk.grid("body", "front", ["K K K . . K K K", ". K K . . K K ."], {"K": kragen})  # Bubikragen
    for face in ("front", "back"):  # Tautropfen
        for x, y in ((2, 4), (5, 3), (6, 7), (1, 7), (4, 6)):
            sk.px("body", face, x, y, "#c8ecfa")
            sk.px("body", face, x, y + 1, tropfen)
    _ringsum(sk, "body", mint_d, [8])
    arms(sk, mint, skin, dark, sleeve_rows=9, cuff=kragen)
    legs(sk, "#b9a6d6", skin, dark, pants_rows=9, shoe_rows=2)
    tail(sk, [skin, skin, light, skin, light, dark], start=8, length=10)
    return sk


def schnuppe() -> Skin:
    """Fledermaus: große Spitzohren, Glanzaugen, kleine Eckzähne, Nachthimmel-Pulli mit Mond, Flügel auf dem Rücken."""
    sk = Skin("schnuppe", slim=True)
    fur, light, dark, inner, nose = "#5e4c72", "#b4a3c8", "#3a2e4a", "#e2a8c0", "#2a2030"
    pal = P(F=fur, L=light, D=dark, K=inner, N=nose, T="#f6f2f6", M="#3a2a3a")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F L L L L F F",
        "F W E L L W E F",
        "L E E L L E E L",
        "L L L N N L L L",
        "F L M M M M L F",
        "F F T L L T F F",
    ], pal, fur)
    # große Spitzohren
    sk.grid("hat", "front", ["D K . . . . K D", "D K . . . . K D", "D . . . . . . D"], pal)
    sk.grid("hat", "top", [".", ".", "D . . . . . . D", "D D . . . . D D", "D K . . . . K D", "D K . . . . K D",
                           "D K . . . . K D", "D D . . . . D D"], pal)
    nacht, nacht_d, stern, mond = "#2c3566", "#232a52", "#f7e27a", "#f4e9b0"
    torso(sk, nacht, "#7d6c9c", waist=9, inner=nacht_d, neck="round")
    for face in ("front", "back"):
        for x, y in ((1, 1), (6, 2), (2, 5), (6, 6), (4, 8)):
            sk.px("body", face, x, y, stern)
    sk.grid("body", "front", [".", ".", ".", ". . . M M . . .", ". . M . . . . .", ". . M . . . . .",
                              ". . . M M . . ."], {"M": mond})  # Mondsichel
    # zusammengefaltete Flügel auf dem Rücken (zweite Ebene)
    haut, knochen = "#4a3a5e", "#2e2440"
    sk.grid("jacket", "back", [
        "B H H H H H H B",
        "H B H H H H B H",
        "H H B H H B H H",
        "H H B H H B H H",
        "H H B H H B H H",
        "H H B H H B H H",
        "H . B H H B . H",
        ". . H . . H . .",
    ], {"B": knochen, "H": haut})
    arms(sk, nacht, fur, dark, sleeve_rows=10, cuff=nacht_d)
    legs(sk, "#7d6c9c", fur, dark, pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):  # kleine Sterne auf der Hose
        sk.px(part, "front", 1, 3, stern)
        sk.px(part, "front", 2, 7, stern)
    return sk


# ---- neugierig -----------------------------------------------------------------------------------

def linse() -> Skin:
    """Erdmännchen: dunkle Augenringe, kleine Ohren, Forscherweste mit Taschen, Fernglas um den Hals."""
    sk = Skin("linse", slim=True)
    fur, light, dark, mask, nose = "#c9a46a", "#ecdab6", "#7a5a38", "#4a3420", "#241608"
    pal = P(F=fur, L=light, D=dark, M=mask, N=nose)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F M M F F M M F",
        "M W E M M W E M",
        "M E E F F E E M",
        "F M L L L L M F",
        "F L L N N L L F",
        "F F L L L L F F",
    ], pal, fur, top=["F F F D D F F F"] * 8)
    sk.grid("hat", "right", [".", ".", ".", ". . . . . M M .", ". . . . . . M ."], pal)  # kleine Ohren
    sk.grid("hat", "left", [".", ".", ".", ". M M . . . . .", ". M . . . . . ."], pal)
    weste, weste_d, hemd, riemen = "#7a8450", "#5f6a3c", "#efe6d0", "#6b4223"
    torso(sk, weste, "#6b5238", waist=9, inner=hemd, neck="v")
    for face in ("left", "right"):
        sk.fill("body", face, hemd, rows=[0])
    for x, y in ((1, 5), (2, 5), (5, 5), (6, 5), (1, 7), (2, 7), (5, 7), (6, 7)):  # Taschen
        sk.px("body", "front", x, y, weste_d)
    for y in range(0, 3):  # Riemen und Fernglas
        sk.px("body", "front", 2, y, riemen)
        sk.px("body", "front", 5, y, riemen)
    sk.grid("body", "front", [".", ".", ".", ". . G G G G . .", ". . L G G L . ."], {"G": "#2e2e33", "L": "#7a9ac0"})
    sk.px("body", "front", 7, 8, "#c9c9c9")  # Lupe am Gürtel
    sk.px("body", "front", 7, 9, "#9ad0e8")
    sk.px("body", "front", 7, 10, riemen)
    arms(sk, hemd, fur, dark, sleeve_rows=5, cuff="#ddd2b8")
    legs(sk, "#6b5238", fur, "#5a3e2a", pants_rows=5, shoe_rows=3)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", "#c0453a", rows=[9], cols=[1, 2])  # Schnürsenkel
    tail(sk, [fur, fur, fur, dark], start=9, length=9)
    return sk


def fibel() -> Skin:
    """Schnabeltier: flacher Schnabel, runde Brille, Bleistift hinterm Ohr, Strickjacke, Tasche voller Notizen."""
    sk = Skin("fibel", slim=False)
    fur, light, dark, bill, bill_d, rim = "#8c6b52", "#b89a80", "#5e4634", "#4a4d57", "#33353d", "#e0b54e"
    pal = P(F=fur, L=light, D=dark, B=bill, C=bill_d, G=rim)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "B B B B B B B B",
        "B B C B B C B B",
        "F B B B B B B F",
    ], pal, fur)
    # der Schnabel steht vor (zweite Ebene), dazu eine runde Brille
    sk.grid("hat", "front", [".", ".", ". G G . . G G .", "G . . G G . . G", "G . . . . . . G",
                             "B B B B B B B B", "B B C B B C B B", ". B B B B B B ."], pal)
    sk.grid("hat", "right", [".", ".", ".", ". . . . . G G G", ".", ". . . . . . B B", ". . . . . . . B"], pal)
    sk.grid("hat", "left", [".", ".", ".", "G G G . . . . .", ".", "B B . . . . . .", "B . . . . . . ."], pal)
    sk.grid("hat", "right", [".", ". . Y Y Y K . ."], {"Y": "#f2c84a", "K": "#e88a9a"})  # Bleistift hinterm Ohr
    jacke, jacke_d, hemd, tasche = "#3b8a8c", "#2f7072", "#f2e6c8", "#a0683a"
    torso(sk, jacke, "#4a4d55", waist=9, inner=hemd, neck="v", buttons="#e3c25a")
    strap(sk, "#7a4e2d", bag=tasche)
    sk.px("body", "front", 6, 8, "#fbf8f0")  # Zettel schauen heraus
    sk.px("body", "front", 7, 8, "#fbf8f0")
    _ringsum(sk, "body", jacke_d, [8])
    arms(sk, jacke, fur, dark, sleeve_rows=10, cuff=jacke_d)
    legs(sk, "#4a4d55", fur, bill, pants_rows=10, shoe_rows=2)
    tail(sk, [fur, fur, dark], start=9, length=6)
    return sk


def knobel() -> Skin:
    """Biber: orange Nagezähne, kleine Ohren, roter Pulli mit Fragezeichen, Zollstock, breiter Kellenschwanz."""
    sk = Skin("knobel", slim=False)
    fur, light, dark, tooth, nose = "#8a5a34", "#c49a6c", "#5a3820", "#f0a63a", "#2a1a10"
    pal = P(F=fur, L=light, D=dark, Z=tooth, N=nose)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F L L N N L L F",
        "F L L L L L L F",
        "F F L Z Z L F F",
    ], pal, fur)
    sk.grid("hat", "right", [".", ". . . . D D . .", ". . . . D . . ."], pal)  # kleine runde Ohren
    sk.grid("hat", "left", [".", ". . D D . . . .", ". . . D . . . ."], pal)
    pulli, pulli_d, weiss, jeans, zoll = "#c0453a", "#9a3328", "#f6f1e6", "#4a6a8a", "#f2c84a"
    torso(sk, pulli, jeans, waist=9, inner=pulli_d, neck="round")
    sk.grid("body", "front", [".", ". . W W W . . .", ". W . . . W . .", ". . . . W . . .", ". . . W . . . .",
                              ".", ". . . W . . . ."], {"W": weiss})  # Fragezeichen
    _ringsum(sk, "body", pulli_d, [8])
    for y in range(9, 12):  # Zollstock in der Hosentasche
        sk.px("body", "front", 6, y, zoll if y % 2 else "#2a2a2a")
    arms(sk, pulli, fur, dark, sleeve_rows=8, cuff=pulli_d)
    legs(sk, jeans, fur, "#3a2a1e", pants_rows=10, shoe_rows=2)
    # breiter, geschuppter Kellenschwanz (zweite Ebene)
    kelle, kelle_d = "#4a3a30", "#5e4a3c"
    for y in range(8, 12):
        for x in range(1, 7):
            sk.px("jacket", "back", x, y, kelle if (x + y) % 2 else kelle_d)
    for part, xs in (("lpants", (1, 2, 3)), ("rpants", (0, 1, 2))):
        for y in range(0, 7):
            for x in xs:
                sk.px(part, "back", x, y, kelle if (x + y) % 2 else kelle_d)
    return sk


# ---- Version 1.0: zwei neue Nachbarn je Charakter --------------------------------------------------

def _sprenkel(sk: Skin, part: str, face: str, color: str, rows=None, cols=None, every: int = 5, versatz: int = 0):
    """Gesprenkeltes Fell oder Gefieder: einzelne Punkte in einem gleichmäßigen, schrägen Muster."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            if (2 * x + 3 * y + versatz) % every == 0:
                sk.px(part, face, x, y, color)


def _netz(sk: Skin, part: str, face: str, color: str, rows=None, cols=None):
    """Netzmuster wie bei einer Giraffe: Flecken aus 2 × 2 Pixeln, dazwischen schmale helle Linien."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            if y % 3 != 2 and (x + (y // 3) % 2) % 3 != 2:
                sk.px(part, face, x, y, color)


def _hinten_beine(sk: Skin, rows: list[str], pal: dict, start: int = 0, ebene: bool = True):
    """Ein Muster über beide Beine von hinten, 8 Spalten breit: links das linke Bein, rechts das rechte.
    ebene=True malt auf die zweite Ebene (steht etwas ab), sonst auf die Beine selbst."""
    links, rechts = ("lpants", "rpants") if ebene else ("lleg", "rleg")
    for i, line in enumerate(rows):
        for c, ch in enumerate(line.replace(" ", "")):
            if ch != ".":
                part, x = (links, c) if c < 4 else (rechts, c - 4)
                sk.px(part, "back", x, start + i, pal[ch])


def _spiegeln(rows: list[str]) -> list[str]:
    """Dieselben Zeilen für die andere Kopfseite (links und rechts getauscht)."""
    return [" ".join(r.replace(" ", "")[::-1]) for r in rows]


def _duenner_schwanz(sk: Skin, farbe: str, quaste: str, start: int = 9, laenge: int = 7):
    """Dünner Schwanz mit Quaste (zweite Ebene): ab Zeile `start` am Rücken, dann `laenge` Zeilen die Beine hinab."""
    for y in range(start, 12):
        for x in (3, 4):
            sk.px("jacket", "back", x, y, farbe)
    _hinten_beine(sk, [". . . F F . . ."] * (laenge - 2) + [". . . Q Q . . .", ". . Q Q Q Q . ."],
                  {"F": farbe, "Q": quaste})


def _federn(sk: Skin, part: str, face: str, color: str, rows=None, cols=None):
    """Federkleid: kurze Striche in jeder zweiten Zeile, versetzt wie Dachziegel."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            if y % 2 == 1 and (x + 2 * ((y // 2) % 2)) % 4 < 2:
                sk.px(part, face, x, y, color)


def _zotteln(sk: Skin, part: str, face: str, a: str, b: str, rows=None, cols=None):
    """Zotteliges Fell: kurze senkrechte Strähnen aus zwei Tönen, schräg versetzt."""
    w, h = sk.size(part, face)
    for y in rows if rows is not None else range(h):
        for x in cols if cols is not None else range(w):
            sk.px(part, face, x, y, b if (x + 2 * (y // 2)) % 3 == 0 else a)


# ---- gemütlich (1.0) -----------------------------------------------------------------------------

def muemmel() -> Skin:
    """Murmeltier: verschlafener Blick, Zipfelmütze mit Bommel, offene Strickjacke über dem Ringel-Schlafanzug, dicke Wollsocken."""
    sk = Skin("muemmel", slim=False)
    fur, light, dark, tooth, nose = "#a07850", "#dcc4a0", "#6a4a30", "#f3e2b0", "#2a1a10"
    pal = P(F=fur, L=light, D=dark, Z=tooth, N=nose)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F F F F F F",
        "F D D F F D D F",
        "F E E F F E E F",
        "F L L N N L L F",
        "F L L L L L L F",
        "F F L Z Z L F F",
    ], pal, fur, sides={"right": [".", ".", ".", ".", ".", ". . . . . . L L", ". . . . . L L L"],
                        "left": [".", ".", ".", ".", ".", "L L . . . . . .", "L L L . . . . ."]})
    sk.grid("hat", "right", [".", ".", ". . . . D D . .", ". . . . D . . ."], pal)  # kleine runde Ohren
    sk.grid("hat", "left", [".", ".", ". . D D . . . .", ". . . D . . . ."], pal)
    # Zipfelmütze mit Umschlag; der Zipfel hängt hinten herunter, ganz unten der Bommel
    rot, creme, bommel = "#b8483e", "#f4ead8", "#fbf6ec"
    mpal = {"R": rot, "C": creme, "B": bommel}
    hat_ring(sk, rot, rows=(0,))
    for face in SEITEN:
        sk.fill("hat", face, creme, rows=[1])
    sk.grid("hat", "top", ["R R R R R R R R", "C C C C C C C C"] * 4, mpal)
    sk.grid("hat", "back", [
        "R R R R R R R R",
        "C C C C C C C C",
        ". R R R R R R .",
        ". . C C C C . .",
        ". . . R R R . .",
        ". . . . C C . .",
        ". . . . B B . .",
        ". . . . B B . .",
    ], mpal)
    jacke, jacke_d, knopf, blau, weiss = "#7a9a5a", "#5f7d44", "#e8d8b0", "#8fb0d8", "#f2f6fb"
    torso(sk, jacke, blau, waist=9)
    for y in range(0, 9):  # die Jacke ist offen, darunter der geringelte Schlafanzug
        for x in (3, 4):
            sk.px("body", "front", x, y, blau if y % 2 else weiss)
    for face in ("front", "back"):  # Zopfmuster
        for y in range(1, 8):
            for x in (1, 5):
                sk.px("body", face, x + (y % 2), y, jacke_d)
    for y in (2, 4, 6):  # Holzknöpfe
        sk.px("body", "front", 2, y, knopf)
    _ringsum(sk, "body", jacke_d, [8])
    arms(sk, jacke, fur, dark, sleeve_rows=10, cuff=jacke_d)
    legs(sk, blau, fur, creme, pants_rows=9, shoe_rows=3)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, weiss, [1, 3, 5, 7])
        _ringsum(sk, part, rot, [9])  # Rand der Wollsocken
        sk.fill(part, "front", rot, rows=[11])
    tail(sk, [fur, dark, dark], start=10, length=3)
    return sk


def wonne() -> Skin:
    """Seekuh: runde Borstenschnauze, kleine Knopfaugen, Handtuchturban, flauschiger Bademantel mit Gürtel, Plüschpantoffeln, Paddelschwanz."""
    sk = Skin("wonne", slim=True)
    fur, light, dark, snout, dots, nose = "#8a9aa8", "#aab8c4", "#5e6c78", "#a8b4be", "#6a7884", "#3a4450"
    pal = P(F=fur, L=light, D=dark, S=snout, B=dots, N=nose, K="#d8a8b0")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F L F F F F L F",
        "F W E F F W E F",
        "F K F F F F K F",
        "F S N S S N S F",
        "S B S B B S B S",
        "S S B S S B S S",
    ], pal, fur, sides={"right": [".", ".", ".", ".", ".", ". . . . . . S S", ". . . . . S S S", ". . . . . . S S"],
                        "left": [".", ".", ".", ".", ".", "S S . . . . . .", "S S S . . . . .", "S S . . . . . ."]})
    # die runde Schnauze steht etwas vor
    sk.grid("hat", "front", [".", ".", ".", ".", ".", ". S N S S N S .", "S B S B B S B S", ". S B S S B S ."], pal)
    # Handtuchturban mit Falten, vorne eingesteckt
    mint, mint_d, mint_h = "#a8dcc8", "#86c2ac", "#d2f0e4"
    tpal = {"M": mint, "D": mint_d, "H": mint_h}
    hat_ring(sk, mint, rows=(0, 1))
    _locken(sk, "hat", "top", mint, mint_h)
    for face in ("left", "right", "back"):
        sk.grid("hat", face, ["M M D M M D M M", "M D M M D M M D"], tpal)
    sk.grid("hat", "front", ["M D M H H M D M", "D M M D D M M D"], tpal)
    robe, robe_d, kragen, guertel = "#f4d2c4", "#eac4b6", "#e8a898", "#cf8270"
    torso(sk, robe, robe, waist=12)
    for face in SEITEN:  # Frottee
        w, _ = sk.size("body", face)
        for y in range(12):
            for x in range(w):
                if (x + 2 * y) % 7 == 0:
                    sk.px("body", face, x, y, robe_d)
    sk.grid("body", "front", [". K F F F F K .", ". . K F F K . .", ". . . K K . . .", ". . . . K . . ."],
            {"K": kragen, "F": light})  # Schalkragen
    _ringsum(sk, "body", guertel, [7])
    sk.grid("body", "front", [".", ".", ".", ".", ".", ".", ".", ". . . . . K . .", ". . . . G . G .",
                              ". . . . G . . G"], {"G": guertel, "K": "#b06858"})  # Schleife, die Enden hängen
    arms(sk, robe, fur, dark, sleeve_rows=9, cuff=kragen)
    legs(sk, robe, fur, "#fbf4ec", pants_rows=4, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, kragen, [3])  # Saum
        sk.fill(part, "front", "#f2c4d0", rows=[10], cols=[1, 2])  # Plüschbommel auf den Pantoffeln
    for y in range(9, 12):  # breiter Paddelschwanz (zweite Ebene)
        for x in range(2, 6):
            sk.px("jacket", "back", x, y, fur)
    _hinten_beine(sk, [". F F F F F F .", "F F F F F F F F", "F F F F F F F F", ". F F F F F F .", ". . D D D D . ."], pal)
    return sk


# ---- sportlich (1.0) -----------------------------------------------------------------------------

def spurt() -> Skin:
    """Gepard: Tränenstreifen, Tupfen, Sonnenbrille auf der Stirn, Laufshirt mit Startnummer 1, Stoppuhr, Laufschuhe mit Spikes."""
    sk = Skin("spurt", slim=True)
    fur, light, spot, nose, ohr = "#e0a83c", "#f6e6c4", "#3a2a1a", "#3a2018", "#5a4020"
    pal = P(F=fur, L=light, S=spot, T=spot, N=nose, O=ohr)
    head(sk, [
        "F F S F F S F F",
        "S F F F F F F S",
        "F F F S F F F F",
        "F W E F F W E F",
        "F E E L L E E F",
        "F L T N N T L F",
        "F L T L L T L F",
        "F F L L L L F F",
    ], pal, fur)
    for f in ("top", "back", "left", "right"):
        _sprenkel(sk, "head", f, spot, every=6)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", "O O . . . . O O", "O L . . . . L O"], pal)  # kleine runde Ohren
    sk.grid("hat", "front", ["O . . . . . . O"], pal)
    gpal = {"G": "#4ab0e0", "R": "#2a2a2e", "H": "#bfe6f7"}
    sk.grid("hat", "front", [".", "R H G R R H G R"], gpal)  # Sonnenbrille, hochgeschoben
    sk.grid("hat", "right", [".", ". . . . R R R R"], gpal)
    sk.grid("hat", "left", [".", "R R R R . . . ."], gpal)
    shirt, shirt_d, weiss, shorts, dunkel = "#9bd04a", "#7cb036", "#f8f6f0", "#2a2a33", "#2a2a33"
    torso(sk, shirt, shorts, waist=8, inner=light, neck="round")
    for face in ("left", "right"):  # Seitenstreifen
        sk.fill("body", face, shirt_d, rows=range(0, 8), cols=[1, 2])
    sk.grid("body", "back", [".", ".", ". . W W W W . .", ". . W W K W . .", ". . W K K W . .", ". . W W K W . .",
                             ". . W W K W . .", ". . W W W W . ."], {"W": weiss, "K": dunkel})  # Startnummer 1
    sk.grid("body", "front", [". . K . . K . .", ". . . K K . . .", ". . . U U . . .", ". . . U Z . . ."],
            {"K": dunkel, "U": "#c8ccd2", "Z": "#ffffff"})  # Stoppuhr an der Kordel
    arms(sk, shirt, fur, light, sleeve_rows=1)
    for part in ("rarm", "larm"):
        for face in SEITEN:
            _sprenkel(sk, part, face, spot, rows=range(1, 11), every=6)
    _ringsum(sk, "rarm", dunkel, [9])  # Laufuhr
    sk.px("rarm", "front", 1, 9, "#4ae0a0")
    legs(sk, shorts, fur, "#ff7a3a", pants_rows=4, shoe_rows=2)
    sk.fill("rleg", "right", shirt, rows=range(0, 4), cols=[1, 2])
    sk.fill("lleg", "left", shirt, rows=range(0, 4), cols=[1, 2])
    for part in ("rleg", "lleg"):
        for face in SEITEN:
            _sprenkel(sk, part, face, spot, rows=range(4, 9), every=6)
        _ringsum(sk, part, weiss, [9])  # Socken
        sk.fill(part, "bottom", weiss)
        for x, y in ((0, 0), (3, 0), (1, 2), (2, 3), (0, 3), (3, 2)):
            sk.px(part, "bottom", x, y, dunkel)  # Spikes
    tail(sk, [fur, fur, spot, fur, spot, fur, spot, light], start=8, length=12)
    return sk


def stelze() -> Skin:
    """Flamingo: gebogener Schnabel mit schwarzer Spitze, glitzernder Turnanzug, Goldmedaille, Stulpen, Flügel mit schwarzen Spitzen."""
    sk = Skin("stelze", slim=True)
    fur, light, dark, beak, tip, iris = "#f08aa8", "#f8b8cc", "#d0607e", "#f2e6da", "#2a2a2e", "#f0d040"
    pal = P(F=fur, L=light, D=dark, B=beak, K=tip, Y=iris)
    head(sk, [
        "F F F F F F F F",
        "F L F F F F L F",
        "F F F F F F F F",
        "F Y Y F F Y Y F",
        "F Y E F F E Y F",
        "F F F B B F F F",
        "F F B B B B F F",
        "F F F K K F F F",
    ], pal, fur, top=["F F F F F F F F", "F L F F F F L F"] * 4)
    sk.grid("hat", "front", [".", ".", ".", ".", ".", ". . . B B . . .", ". . B B B B . .", ". . . K K . . ."], pal)
    anzug, glitzer, gold, band = "#3cc0c0", "#c8f4f0", "#f2c84a", "#d04848"
    torso(sk, anzug, anzug, waist=12, inner=fur, neck="round")
    for face in ("front", "back"):
        for x, y in ((1, 2), (6, 4), (2, 7), (5, 9), (3, 5), (6, 10), (1, 10)):
            sk.px("body", face, x, y, glitzer)
    sk.grid("body", "front", [". R . . . . R .", ". . R . . R . .", ". . . R R . . .", ". . . G H . . .",
                              ". . . H H . . ."], {"R": band, "G": "#fbe9a0", "H": gold})  # Goldmedaille
    sk.grid("body", "back", [". R . . . . R ."], {"R": band})
    arms(sk, fur, fur, tip, sleeve_rows=0)
    for part in ("rarm", "larm"):
        _ringsum(sk, part, dark, [9, 10])  # die Flügel werden zur Spitze hin dunkel
    sk.grid("jacket", "back", [
        ".",
        ".",
        "F F F . . F F F",
        "F L F . . F L F",
        "F F L . . L F F",
        "F F F . . F F F",
        "D F F . . F F D",
        "D D F . . F D D",
        "K D D . . D D K",
        "K K D . . D K K",
        ". K K . . K K .",
        ". . K . . K . .",
    ], pal)  # zusammengefaltete Flügel mit schwarzen Spitzen
    legs(sk, fur, fur, dark, pants_rows=0, shoe_rows=1)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, dark, [4])  # Gelenk
        for y in (6, 7, 8, 9):
            _ringsum(sk, part, "#f6e0ea" if y % 2 else "#e8c4d4", [y])  # Stulpen
    return sk


# ---- grummelig (1.0) -----------------------------------------------------------------------------

def muffel() -> Skin:
    """Uhu: Federohren, große orange Augen unter strengen Brauen, weinrote Hausjacke mit Samtkragen und Kordel, Schachfigur in der Brusttasche."""
    sk = Skin("muffel", slim=False)
    fur, light, dark, disc, iris, beak = "#8a6a48", "#c8a878", "#4a3622", "#c4a274", "#f08a24", "#3a3030"
    pal = P(F=fur, H=light, D=dark, L=disc, I=iris, B=beak)
    head(sk, [
        "F F F F F F F F",
        "D F F F F F F D",
        "F D D F F D D F",
        "L I I D D I I L",
        "L I E L L E I L",
        "L L L B B L L L",
        "F L L B B L L F",
        "F F L L L L F F",
    ], pal, fur)
    for f in ("top", "back", "left", "right"):
        _federn(sk, "head", f, dark)
    sk.grid("hat", "front", ["D H . . . . H D", "D . . . . . . D", ".", ".", ".", ". . . B B . . .",
                             ". . . . B . . ."], pal)  # Federohren und Hakenschnabel
    sk.grid("hat", "top", [".", ".", ".", ".", "D . . . . . . D", "D D . . . . D D", "D H . . . . H D",
                           "D H . . . . H D"], pal)
    jacke, stepp, samt, kordel, hemd, hose = "#7a2a3a", "#5e1e2c", "#2a1a22", "#d8b04a", "#efe6d2", "#4a4a50"
    torso(sk, jacke, hose, waist=10)
    for face in ("front", "back"):  # Steppmuster
        for y in range(1, 10):
            for x in range(8):
                if (x + y) % 4 == 0 or (x - y) % 4 == 0:
                    sk.px("body", face, x, y, stepp)
    sk.grid("body", "front", [". S W W W W S .", ". . S W W S . .", ". . . S S . . ."], {"S": samt, "W": hemd})
    _ringsum(sk, "body", kordel, [7])
    sk.px("body", "front", 5, 8, kordel)  # Quaste
    sk.px("body", "front", 5, 9, "#b8903a")
    sk.grid("body", "front", [".", ".", ". . . . . . W .", ". . . . . W W .", ". . . . . T T .", ". . . . . T T ."],
            {"W": hemd, "T": stepp})  # ein Springer schaut aus der Brusttasche
    arms(sk, jacke, fur, dark, sleeve_rows=10, cuff=samt)
    legs(sk, hose, fur, "#3a2a22", pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.fill(part, "front", jacke, rows=[10], cols=[1, 2])  # Pantoffeln
    tail(sk, [fur, dark], start=10, length=2)
    return sk


def granit() -> Skin:
    """Bison: zotteliger Schopf und Bart, kurze Hörner, Buckel, kariertes Flanellhemd mit hochgekrempelten Ärmeln, Lederschürze mit Bleistift."""
    sk = Skin("granit", slim=False)
    fur, mane, mane_l, dark, snout = "#7a5a44", "#46342a", "#6e5442", "#2e221a", "#4a3a30"
    pal = P(F=fur, M=mane, U=mane_l, D=dark, S=snout, H="#2a2420", J="#8a8070", N="#141010")
    head(sk, [
        "U M U M U M U M",
        "M U M U M U M U",
        "F D D U M D D F",
        "F W E F F W E F",
        "F E E F F E E F",
        "F F S S S S F F",
        "F S N S S N S F",
        "M U M U M U M U",
    ], pal, fur)
    for f in ("top", "back"):
        _zotteln(sk, "head", f, mane, mane_l)
    for f in ("left", "right"):
        _zotteln(sk, "head", f, mane, mane_l, rows=[0, 1, 2, 7])
    # Schopf und Bart stehen ab (zweite Ebene), dazu kurze Hörner an den Seiten
    _zotteln(sk, "hat", "top", mane, mane_l, rows=range(2, 8), cols=range(1, 7))
    sk.grid("hat", "front", ["J U M U M U M J", "H M U M U M U H", "H H . . . . H H", ".", ".", ".", ".",
                             ". U M U M U M ."], pal)
    sk.grid("hat", "right", [". . . . . . J .", ". . . . . H H ."], pal)
    sk.grid("hat", "left", [". J . . . . . .", ". H H . . . . ."], pal)
    sk.grid("jacket", "front", [". . M U M U . .", ". . U M U M . .", ". . . U M . . ."], pal)  # Bart
    _zotteln(sk, "jacket", "back", mane, mane_l, rows=range(0, 3))  # Buckel
    for f in ("left", "right"):
        _zotteln(sk, "jacket", f, mane, mane_l, rows=[0, 1])
    _zotteln(sk, "jacket", "top", mane, mane_l)
    rot, rot_d, hose, leder, leder_d = "#a8342c", "#5a1e1a", "#3a4a5e", "#8a5a34", "#6e4628"
    torso(sk, rot, hose, waist=9)
    for face in SEITEN:  # Karo
        w, _ = sk.size("body", face)
        for y in range(0, 9):
            for x in range(w):
                if x % 3 == 1 or y % 3 == 1:
                    sk.px("body", face, x, y, rot_d)
    apron(sk, leder, top=2, straps=True, pocket=leder_d)
    sk.px("body", "front", 4, 4, "#3a3a3a")  # Bleistift in der Tasche
    sk.px("body", "front", 4, 5, "#f2c84a")
    arms(sk, rot, fur, dark, sleeve_rows=5, cuff="#c85a4a")
    for part in ("rarm", "larm"):
        for face in SEITEN:
            w, _ = sk.size(part, face)
            for y in range(0, 4):
                for x in range(w):
                    if x % 3 == 1 or y % 3 == 1:
                        sk.px(part, face, x, y, rot_d)
    legs(sk, hose, fur, "#3a2a1e", pants_rows=9, shoe_rows=3)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, "#5a4030", [9])  # Schaft der Arbeitsstiefel
        sk.fill(part, "front", "#c8a060", rows=[10], cols=[1, 2])  # Schnürung
    _duenner_schwanz(sk, fur, mane, start=9, laenge=7)
    return sk


# ---- schick (1.0) --------------------------------------------------------------------------------

def saphir() -> Skin:
    """Pfau: Federkrönchen, weiße Augenstreifen, smaragdgrünes Samtsakko mit goldener Fliege, Schleppe aus Pfauenfedern mit Augen."""
    sk = Skin("saphir", slim=False)
    blue, light, dark, white, beak = "#2f6fb5", "#4a90d0", "#1e4a80", "#f4f0e6", "#c8b89a"
    pal = P(F=blue, L=light, D=dark, S=white, K=beak, T="#3ac0b0", J="#8a7a5a", G="#a89878")
    head(sk, [
        "F F F F F F F F",
        "F L F F F F L F",
        "F S S F F S S F",
        "F W E F F W E F",
        "F S S F F S S F",
        "F F F K K F F F",
        "F F F K K F F F",
        "D F F F F F F D",
    ], pal, blue)
    for f in ("top", "back", "left", "right"):
        _sprenkel(sk, "head", f, light, every=5)
    sk.grid("hat", "front", [". T . T T . T .", ".", ".", ".", ".", ". . . K K . . .", ". . . G G . . ."], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ". T . T T . T .", ". J . J J . J .", ". J . J J . J ."], pal)
    sakko, revers, hemd, gold, gold_d = "#1f7a5a", "#155a42", "#fbf8f0", "#e3c25a", "#c9a43a"
    hose, schuh = "#1e2a4a", "#1a1a1e"
    torso(sk, sakko, hose, waist=10, inner=hemd, neck="v", buttons=gold)
    sk.grid("body", "front", [". . G D D G . .", ". . R . . R . .", ". . R . . R . .", ". . . . . . T ."],
            {"G": gold, "D": gold_d, "R": revers, "T": "#3ac0b0"})  # Fliege, Revers, Einstecktuch
    # Schleppe: Federn mit Augen fallen vom Rücken bis zu den Waden
    zpal = {"g": "#3a6a3a", "h": "#2c552c", "o": "#d8b040", "t": "#2ab0a0", "b": "#1e3a8a"}
    feld = [["h" if x in (0, 7) else "g" for x in range(8)] for _ in range(20)]
    for x, y in ((2, 2), (5, 4), (2, 7), (6, 8), (1, 12), (5, 13), (2, 16), (6, 18)):
        feld[y][x] = "b"
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < 8 and 0 <= y + dy < 20:
                feld[y + dy][x + dx] = "t"
        if y >= 2:
            feld[y - 2][x] = "o"
    zeilen = [" ".join(r) for r in feld]
    sk.grid("jacket", "back", [".", "."] + zeilen[:10], zpal)
    _hinten_beine(sk, zeilen[10:], zpal)
    arms(sk, sakko, blue, dark, sleeve_rows=10, cuff=hemd)
    for part in ("rarm", "larm"):
        sk.px(part, "front", 1, 9, gold)  # Manschettenknöpfe
    legs(sk, hose, blue, schuh, pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        sk.px(part, "front", 1, 10, "#5a5a6a")  # Glanz auf den Schuhen
    return sk


def samt() -> Skin:
    """Hermelin: weißes Winterfell, schwarze Schwanzspitze, Samtschleife am Ohr, Samtkleid in Pflaume mit Perlenknöpfen, lange schwarze Handschuhe."""
    sk = Skin("samt", slim=True)
    fur, shade, nose, pink = "#f4f0e8", "#e0d9cc", "#e8a0a8", "#f0c4cc"
    pflaume, pflaume_h, pflaume_d, schwarz, perle = "#6a2a5a", "#8a3a76", "#4e1e42", "#1c1820", "#f8f4f8"
    pal = P(F=fur, L=shade, N=nose, K=pink, B=pflaume, G=pflaume_h, S="#9aa4bc")
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F L F F F F L F",
        "F S E F F S E F",
        "F E E F F E E F",
        "F K F N N F K F",
        "F F L L L L F F",
        "F F F L L F F F",
    ], pal, fur)
    sk.grid("hat", "front", ["L K . . . B G B", ". . . . . . B .", "E . . . . . . E"], pal)  # Ohr, Schleife, Wimpern
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", "L L . . . B B .", "L K . . . B G B"], pal)
    sk.grid("hat", "left", ["B B . . . . . .", "B . . . . . . ."], pal)
    torso(sk, pflaume, pflaume, waist=12, inner=fur, neck="round")
    for face in SEITEN:  # Samtglanz
        w, _ = sk.size("body", face)
        for y in range(12):
            for x in range(w):
                if (x - y) % 6 == 0:
                    sk.px("body", face, x, y, pflaume_h)
    for y in (2, 4, 6):
        sk.px("body", "front", 4, y, perle)
    _ringsum(sk, "body", pflaume_d, [7])
    arms(sk, pflaume, fur, schwarz, sleeve_rows=2)
    for part in ("rarm", "larm"):
        _ringsum(sk, part, schwarz, range(5, 12))  # lange Handschuhe
    legs(sk, pflaume, fur, schwarz, pants_rows=6, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, pflaume_d, [5])  # Saum
        sk.px(part, "front", 1, 10, "#6a6070")  # Lackglanz
    tail(sk, [fur, fur, fur, fur, schwarz, schwarz], start=9, length=9)
    return sk


# ---- fröhlich (1.0) ------------------------------------------------------------------------------

def konfetti() -> Skin:
    """Kakadu: aufgestellte gelbe Federhaube, kräftiger Hakenschnabel, türkises Shirt voller Konfetti, Trommelstöcke in der Gesäßtasche, zwei verschiedene Turnschuhe."""
    sk = Skin("konfetti", slim=True)
    fur, shade, crest, crest_d, beak, beak_d = "#f6f4ee", "#e0dcd2", "#f2d24a", "#e0b030", "#4a4a54", "#2e2e34"
    pal = P(F=fur, L=shade, Y=crest, O=crest_d, K=beak, J=beak_d, H="#6e6e7a", R="#c8d8ec")
    head(sk, [
        "F F Y Y Y Y F F",
        "F F F Y Y F F F",
        "F F F F F F F F",
        "F R E F F R E F",
        "F E E F F E E F",
        "F F F H K F F F",
        "F F F K K F F F",
        "F F F F J F F F",
    ], pal, fur)
    for f in ("left", "right", "back"):
        _sprenkel(sk, "head", f, shade, every=6)
    sk.grid("hat", "front", [". Y . Y Y . Y .", ".", ".", ".", ".", ". . . H K . . .", ". . . K K . . .",
                             ". . . . J . . ."], pal)
    sk.grid("hat", "top", [
        ". Y . Y Y . Y .",
        "Y O Y O O Y O Y",
        ". Y O Y Y O Y .",
        ". Y Y O O Y Y .",
        ". . Y Y Y Y . .",
        ". . Y O O Y . .",
        ". . . Y Y . . .",
        ". . . Y Y . . .",
    ], pal)  # die Federhaube steht hoch
    sk.grid("hat", "back", ["Y . Y . . Y . Y", ". Y . . . . Y ."], pal)
    shirt, shorts, shorts_d, holz = "#3cc0c8", "#7a56c8", "#5e40a8", "#e0b878"
    torso(sk, shirt, shorts, waist=9, inner=fur, neck="round")
    bunt = ["#f06a9a", "#f2d24a", "#ffffff", "#f0a03a", "#8a6ad8"]
    for face in SEITEN:
        w, _ = sk.size("body", face)
        for y in range(1, 9):
            for x in range(w):
                if (3 * x + 5 * y) % 7 == 0:
                    sk.px("body", face, x, y, bunt[(x + y) % len(bunt)])
    sk.grid("body", "back", [".", ".", ".", ".", ".", ".", ". . . . . H . .", ". . . . . H H .", ". . . . . H H .",
                             ". . . . T T T .", ". . . . T T T ."], {"H": holz, "T": shorts_d})  # Trommelstöcke
    arms(sk, shirt, fur, shade, sleeve_rows=3)
    legs(sk, shorts, "#a8a8b0", "#f06a9a", pants_rows=5, shoe_rows=2)
    _ringsum(sk, "lleg", "#f0a03a", [10, 11])  # der linke Schuh ist orange
    for part in ("rleg", "lleg"):
        sk.fill(part, "bottom", "#ffffff")
        sk.fill(part, "front", "#ffffff", rows=[10], cols=[1, 2])  # Schnürsenkel
    _hinten_beine(sk, [". . . F F . . .", ". . . F F . . .", ". . . L L . . .", ". . . Y Y . . ."], pal)  # Schwanzfedern
    return sk


def flummi() -> Skin:
    """Waschbär: Maske, Kaugummiblase, Kappe verkehrt herum, gelber Kapuzenpulli mit Farbklecksen, kurze Jeans, geringelter Schwanz."""
    sk = Skin("flummi", slim=False)
    fur, light, mask, nose, dark = "#8a8a96", "#e6e6ec", "#2e2e36", "#1a1a20", "#5a5a66"
    pal = P(F=fur, L=light, M=mask, N=nose, D=dark, P="#f58ab4", S="#fcd2e2")
    head(sk, [
        "F F F M M F F F",
        "F F F M M F F F",
        "L L L M M L L L",
        "M W E M M W E M",
        "M E E M M E E M",
        "L L L N N L L L",
        "F L L L L L L F",
        "F F L L L L F F",
    ], pal, fur)
    sk.grid("hat", "front", [".", ".", ".", ".", ".", ". . . . . P P .", ". . . . P S P P", ". . . . . P P ."], pal)
    sk.grid("hat", "right", [".", ". . . . L D . .", ". . . . . D . ."], pal)  # Ohren mit hellem Rand
    sk.grid("hat", "left", [".", ". . D L . . . .", ". . D . . . . ."], pal)
    kappe, kappe_d, schirm = "#d04848", "#a83636", "#f2d24a"
    cpal = {"K": kappe, "D": kappe_d, "S": schirm, "F": fur}
    hat_ring(sk, kappe, rows=(0,))
    sk.grid("hat", "front", ["K K D F F D K K"], cpal)  # verkehrt herum: vorne der Verschluss
    sk.grid("hat", "back", [".", "S S S S S S S S", ". S S S S S S ."], cpal)  # der Schirm zeigt nach hinten
    sk.grid("hat", "top", ["S S S S S S S S", "K K K D K K K K"], cpal)
    pulli, pulli_d, kordel, jeans, jeans_h = "#f2b33a", "#d8952a", "#f8f4ec", "#4a6a9a", "#7a9aca"
    torso(sk, pulli, jeans, waist=9, inner=pulli_d, neck="round")
    for x, y, c in ((1, 2, "#f06a9a"), (6, 4, "#4aa0e0"), (2, 5, "#6ac04a"), (6, 1, "#8a6ad8"), (5, 7, "#f06a9a"),
                    (1, 7, "#4aa0e0")):
        sk.px("body", "front", x, y, c)
        sk.px("body", "back", 7 - x, y, c)
    sk.grid("body", "front", [".", ". . K . . K . .", ". . K . . K . .", ". . K . . K . .", ".", ".",
                              ". . T T T T . .", ". . T . . T . ."], {"K": kordel, "T": pulli_d})  # Kordeln, Bauchtasche
    _ringsum(sk, "body", pulli_d, [8])
    sk.grid("jacket", "back", ["H H H H H H H H", ". H H H H H H .", ". . H H H H . ."], {"H": pulli_d})  # Kapuze
    arms(sk, pulli, fur, dark, sleeve_rows=10, cuff=pulli_d)
    legs(sk, jeans, fur, "#d04040", pants_rows=4, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, jeans_h, [3])  # Umschlag
        sk.fill(part, "front", "#ffffff", rows=[11])
        sk.fill(part, "bottom", "#ffffff")
    tail(sk, [fur, mask, fur, mask, fur, mask, fur, mask], start=7, length=10)
    return sk


# ---- fürsorglich (1.0) ---------------------------------------------------------------------------

def lavendel() -> Skin:
    """Elefant: große Ohren, Rüssel, lavendelfarbene Strickjacke, Maßband um den Hals, Nadelkissen am Handgelenk, Lavendelzweig in der Tasche."""
    sk = Skin("lavendel", slim=False)
    haut, light, dark, inner = "#a09aa8", "#b8b2c0", "#7a7482", "#dcaabb"
    pal = P(F=haut, L=light, D=dark, I=inner, K="#e2b4c2", T="#b4aebc", R="#8a8494")
    head(sk, [
        "F F F F F F F F",
        "D F L F F L F D",
        "I D F F F F D I",
        "I I E F F E I I",
        "I I F T T F I I",
        "I D K T T K D I",
        "D F F T T F F D",
        "F F F T T F F F",
    ], pal, haut)
    # der Rüssel steht vor und hat Falten; an den Seiten die großen Ohren
    sk.grid("hat", "front", [".", ".", ".", ".", ". . . T T . . .", ". . . R R . . .", ". . . T T . . .",
                             ". . . . T R . ."], pal)
    ohr = [". F F F F F F .", ". F I I I I F .", ". F I I I I F .", ". F I I I F . .", ". . F I F . . .",
           ". . . F . . . ."]
    sk.grid("hat", "right", ohr, pal)
    sk.grid("hat", "left", _spiegeln(ohr), pal)
    jacke, jacke_d, knopf, bluse, rock = "#b8a6dc", "#9a88c4", "#f6f2fa", "#f6efe0", "#5e5478"
    torso(sk, jacke, rock, waist=9, inner=bluse, neck="v", buttons=knopf)
    for face in ("front", "back"):  # Rippen an den Kanten
        for y in range(1, 8):
            sk.px("body", face, 0, y, jacke_d)
            sk.px("body", face, 7, y, jacke_d)
    _ringsum(sk, "body", jacke_d, [8])
    gelb, strich = "#f2d24a", "#3a3a3a"
    for face in ("back", "left", "right"):
        sk.fill("body", face, gelb, rows=[0])
    for y in range(0, 7):  # Maßband um den Hals, beide Enden hängen vorn herunter
        sk.px("body", "front", 2, y, gelb if y % 2 == 0 else strich)
        sk.px("body", "front", 5, y, gelb if y % 2 == 0 else strich)
    sk.px("body", "front", 6, 3, "#8a6ac8")  # Lavendelzweig in der Tasche
    sk.px("body", "front", 6, 4, "#6a9a4a")
    sk.px("body", "front", 6, 5, jacke_d)
    sk.px("body", "front", 7, 5, jacke_d)
    arms(sk, jacke, haut, dark, sleeve_rows=10, cuff=jacke_d)
    _ringsum(sk, "rarm", "#c84a4a", [8])  # Nadelkissen
    sk.px("rarm", "front", 1, 8, "#f8f8f8")
    sk.px("rarm", "front", 2, 8, "#f2d24a")
    legs(sk, rock, haut, "#5a4a6a", pants_rows=8, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, "#4e4666", [7])  # Saum
    _duenner_schwanz(sk, haut, dark, start=10, laenge=6)
    return sk


def malve() -> Skin:
    """Kuh: braune Flecken, kleine Hörner, rosa Schnauze, langer Strickschal in Malve, Kleid in Salbeigrün mit Blümchen, Holzclogs."""
    sk = Skin("malve", slim=True)
    fur, patch, muzzle, nostril, horn = "#f4f0ea", "#8a5a3a", "#e8b0b8", "#b07080", "#efe3c8"
    pal = P(F=fur, P=patch, M=muzzle, N=nostril, H=horn, K="#f0c0c8", S="#9aa4bc")
    head(sk, [
        "F F P P F F F F",
        "F P P P F F F F",
        "P P P F F F F F",
        "P S E F F S E F",
        "F E E F F E E F",
        "M M M M M M M M",
        "M N M M M M N M",
        "F M M M M M M F",
    ], pal, fur)
    sk.fill("head", "back", patch, rows=[2, 3, 4], cols=[4, 5, 6])
    sk.grid("head", "right", [".", ". . P P . . . .", ". P P P . . . ."], pal)
    sk.grid("hat", "front", [". H . . . . H .", ".", ".", ".", ".", ". M M M M M M .", "M N M M M M N M",
                             ". M M M M M M ."], pal)
    sk.grid("hat", "top", [".", ".", ".", ".", ".", ".", ". H . . . . H .", ". H . . . . H ."], pal)
    sk.grid("hat", "right", [".", ".", ". . . . . F F F", ". . . . . . K F"], pal)  # Ohren stehen seitlich ab
    sk.grid("hat", "left", [".", ".", "P P P . . . . .", "P K . . . . . ."], pal)
    kleid, kleid_d, schal, schal_d, fransen = "#a8c49a", "#8aac7c", "#b07aa0", "#8a5a80", "#d4a8c8"
    torso(sk, kleid, kleid, waist=12, inner=fur, neck="round")
    bluemchen = ["#fae2ec", "#ffffff", "#f2d24a"]
    for face in ("front", "back"):
        for i, (x, y) in enumerate(((1, 3), (5, 5), (2, 8), (6, 9), (4, 11), (1, 11), (3, 6))):
            sk.px("body", face, x, y, bluemchen[i % 3])
    for face in SEITEN:  # Schal um den Hals
        sk.fill("body", face, schal, rows=[0])
        sk.fill("jacket", face, schal, rows=[0])
    for y in range(1, 10):  # ein Ende hängt vorn herunter
        for x in (5, 6):
            sk.px("body", "front", x, y, schal_d if y % 3 == 0 else schal)
    for x in (5, 6):
        sk.px("body", "front", x, 10, fransen)
    sk.grid("jacket", "front", [". . . . S S S .", ". . . . . S S ."], {"S": schal})  # Knoten
    arms(sk, kleid, fur, "#6a4a3a", sleeve_rows=3, cuff=kleid_d)
    sk.fill("larm", "front", patch, rows=[5, 6], cols=[0, 1])
    sk.fill("larm", "left", patch, rows=[5, 6, 7], cols=[1, 2])
    legs(sk, kleid, fur, "#c89a5a", pants_rows=4, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, kleid_d, [3])  # Saum
        sk.fill(part, "bottom", "#8a6a3a")
    sk.fill("rleg", "front", patch, rows=[6, 7], cols=[2, 3])
    _duenner_schwanz(sk, fur, patch, start=10, laenge=8)
    return sk


# ---- verträumt (1.0) -----------------------------------------------------------------------------

def flaum() -> Skin:
    """Motte: große dunkle Augen, gefiederte Fühler, flauschiger Kragen, Strickkleid in Pastellflieder mit kleinen Lichtpunkten, zarte Flügel auf dem Rücken."""
    sk = Skin("flaum", slim=True)
    fur, fluff, dark, antenna = "#e6dcc4", "#efe6d2", "#c8b898", "#a89070"
    pal = P(F=fur, U=fluff, D=dark, A=antenna, E="#2a2430", W="#e8e4f8", K="#e8b8c0")
    head(sk, [
        "F U F F F F U F",
        "U F F U F F F U",
        "F W E F F W E F",
        "F E E F F E E F",
        "F E E F F E E F",
        "F K F F F F K F",
        "F F F D D F F F",
        "U F F F F F F U",
    ], pal, fur)
    for f in ("top", "back", "left", "right"):
        _locken(sk, "head", f, fur, fluff)
    sk.grid("hat", "front", [". A . . . . A .", "A A . . . . A A"], pal)  # Fühler
    sk.grid("hat", "top", [
        "A . . . . . . A",
        ". A . . . . A .",
        "A A A . . A A A",
        ". A A . . A A .",
        "A A A . . A A A",
        ". A . . . . A .",
        ". A . . . . A .",
        ". A . . . . A .",
    ], pal)
    for face in SEITEN:  # flauschiger Kragen
        _locken(sk, "jacket", face, fluff, "#ffffff", rows=[0, 1])
    _locken(sk, "jacket", "top", fluff, "#ffffff")
    kleid, kleid_d, licht = "#c8b8e8", "#b0a0d8", "#f8e8a0"
    torso(sk, kleid, kleid, waist=12, inner=fluff, neck="round")
    for face in SEITEN:  # Strickmuster
        w, _ = sk.size("body", face)
        for y in range(2, 12, 2):
            for x in range(w):
                if (x + y // 2) % 2 == 0:
                    sk.px("body", face, x, y, kleid_d)
    for x, y in ((1, 4), (5, 6), (3, 9), (6, 3), (2, 7), (6, 10)):
        sk.px("body", "front", x, y, licht)
    sk.grid("jacket", "back", [
        ".",
        ".",
        "P P P F F P P P",
        "P C P F F P C P",
        "C P P F F P P C",
        "P P C F F C P P",
        "Q P P F F P P Q",
        "L L Q F F Q L L",
        ". L L F F L L .",
        ". L M F F M L .",
        ". . L F F L . .",
        ". . . F F . . .",
    ], {"P": "#f4c8b0", "C": "#f8f0e0", "M": "#d8a8c8", "L": "#c8b8e8", "F": fur, "Q": "#e8b49a"})  # Flügel
    arms(sk, kleid, fur, dark, sleeve_rows=3, cuff=kleid_d)
    for part in ("rarm", "larm"):
        for face in SEITEN:
            _locken(sk, part, face, fur, fluff, rows=range(3, 11))
    legs(sk, kleid, fur, "#e8b8c8", pants_rows=5, shoe_rows=1)
    for part in ("rleg", "lleg"):
        for face in SEITEN:
            _locken(sk, part, face, fur, fluff, rows=range(5, 11))
    return sk


def tupfer() -> Skin:
    """Giraffe: Hörnchen, Netzflecken, lange Wimpern, Pinsel hinterm Ohr, farbbekleckster Malerkittel, bunte Pfotenspitzen."""
    sk = Skin("tupfer", slim=True)
    fur, spot, light, dark, nose = "#e8b860", "#a0602a", "#f6e6c4", "#5a3a20", "#6a4a30"
    pal = P(F=fur, S=spot, L=light, D=dark, N=nose)
    head(sk, [
        "F S F F F F S F",
        "F F F S S F F F",
        "S F F F F F F S",
        "E W E F F E W E",
        "F E E F F E E F",
        "F F L L L L F F",
        "F L N L L N L F",
        "F F L L L L F F",
    ], pal, fur)
    for f in ("top", "back", "left", "right"):
        _netz(sk, "head", f, spot)
    sk.grid("hat", "front", [". D . . . . D ."], pal)  # Hörnchen
    sk.grid("hat", "top", [".", ".", ".", ". D . . . . D .", ". F . . . . F ."], pal)
    sk.grid("hat", "right", [".", ". . B B B T . .", ". . . . . F L .", ". . . . . . F ."],
            {**pal, "B": "#3a6ac0", "T": "#e84a6a"})  # Ohr mit Pinsel dahinter
    sk.grid("hat", "left", [".", ".", ". L F . . . . .", ". F . . . . . ."], pal)
    sk.grid("hat", "back", [".", ".", ".", ". . . D D . . .", ". . . D D . . .", ". . . D D . . .", ". . . D D . . .",
                            ". . . D D . . ."], pal)  # Mähne
    sk.grid("jacket", "back", [". . . D D . . .", ". . . D D . . .", ". . . D D . . ."], pal)
    kittel, kittel_d, hose = "#f2ecdf", "#ddd4c2", "#7a9ac0"
    torso(sk, kittel, kittel, waist=12, inner=light, neck="round")
    klecks = {"r": "#e84a4a", "b": "#4a7ad0", "y": "#f2c84a", "g": "#5ab04a", "p": "#e86aa8", "v": "#8a6ad8",
              "T": kittel_d, "R": "#c04040", "B": "#3a6ac0"}
    sk.grid("body", "front", [
        ".",
        ". . . . . . g .",
        ".",
        ". r r . . . . .",
        ". . r . . . . .",
        ". . . . . R B .",
        ". . . . . R B .",
        ". . y . . T T .",
        ". y y . . T T .",
        ".",
        ". v . . p . . .",
        ". . . . p . . .",
    ], klecks)  # Farbkleckse und eine Tasche voller Pinsel
    sk.grid("body", "back", [".", ". . b . . . . .", ".", ".", ". . . . . y . .", ".", ".", ". p . . . . . .", ".",
                             ". . . . r r . ."], klecks)
    arms(sk, kittel, fur, fur, sleeve_rows=7, cuff=kittel_d)
    for part in ("rarm", "larm"):
        for face in SEITEN:
            _netz(sk, part, face, spot, rows=range(7, 11))
    for part, farben in (("rarm", ("#e84a4a", "#4a7ad0", "#f2c84a")), ("larm", ("#5ab04a", "#e86aa8", "#8a6ad8"))):
        for x, c in enumerate(farben):
            sk.px(part, "front", x, 11, c)  # in Farbe getunkt
    legs(sk, hose, fur, "#f0e8d8", pants_rows=9, shoe_rows=2)
    for part in ("rleg", "lleg"):
        for face in SEITEN:
            _netz(sk, part, face, spot, rows=[9])
    sk.px("rleg", "front", 1, 4, "#f2c84a")  # Farbtropfen
    sk.px("lleg", "front", 2, 6, "#e84a4a")
    sk.px("lleg", "front", 1, 10, "#4a7ad0")
    _duenner_schwanz(sk, fur, dark, start=9, laenge=8)
    return sk


# ---- neugierig (1.0) -----------------------------------------------------------------------------

def schnueffel() -> Skin:
    """Ameisenbär: lange Schnauze, Kopflupe auf der Stirn, offener Laborkittel mit Stiften, gestreifte Brust, großer Buschschwanz."""
    sk = Skin("schnueffel", slim=False)
    fur, light, dark, nose = "#7a6a5a", "#d8ccb8", "#4a3e32", "#1a1410"
    pal = P(F=fur, L=light, D=dark, N=nose)
    head(sk, [
        "F F F F F F F F",
        "F F F F F F F F",
        "F F F L L F F F",
        "F E F L L F E F",
        "F F D L L D F F",
        "D F D L L D F D",
        "D D D L L D D D",
        "D D D N N D D D",
    ], pal, fur)
    sk.grid("hat", "front", [".", ".", ". . . L L . . .", ". . . L L . . .", ". . . L L . . .", ". . . L L . . .",
                             ". . . L L . . .", ". . . N N . . ."], pal)  # die lange Schnauze steht vor
    sk.grid("hat", "right", [".", ".", ". . . . D . . ."], pal)  # kleine Ohren
    sk.grid("hat", "left", [".", ".", ". . . D . . . ."], pal)
    for face in SEITEN:  # Stirnband mit hochgeklappter Lupe
        sk.fill("hat", face, "#3a3a3e", rows=[1])
    sk.grid("hat", "front", [". . . . . M G .", ". . . . . G M ."], {"M": "#c8a040", "G": "#9ad0e8"})
    kittel, kittel_d, hose = "#f4f4f0", "#d8dcd8", "#6a5a4a"
    torso(sk, kittel, kittel, waist=12)
    sk.grid("body", "front", [
        ". X X W W X X .",
        ". W X X X X W .",
        ". L W X X W L .",
        ". L L W W L L .",
        ". L L L L L L .",
        ". D L L L L D .",
        ". . D D D D . .",
        ". . . . G . . .",
        ". . . . . . . .",
        ". . . . G . . .",
    ], {"X": "#2a2420", "W": "#f0ece0", "L": light, "D": kittel_d, "G": "#b0b4b8"})  # offener Kittel, gestreifte Brust
    sk.grid("body", "front", [".", ".", ".", ".", ".", ".", ".", "B R . . . . . .", "D D . . . . D D"],
            {"B": "#3a6ac0", "R": "#d04848", "D": kittel_d})  # Stifte in der Kitteltasche
    arms(sk, kittel, fur, dark, sleeve_rows=10, cuff=kittel_d)
    for part in ("rarm", "larm"):
        sk.px(part, "front", 0, 11, "#e8e0d0")  # kräftige Krallen
        sk.px(part, "front", 2, 11, "#e8e0d0")
    legs(sk, hose, fur, "#3a2a20", pants_rows=10, shoe_rows=2)
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, kittel, range(0, 3))  # der Kittel reicht übers Knie
        _ringsum(sk, part, kittel_d, [2])
    _hinten_beine(sk, [
        ". . F D D F . .",
        ". F D F F D F .",
        "F D F D D F D F",
        "F D F D D F D F",
        "F D F D D F D F",
        "F D F D D F D F",
        "F D F D D F D F",
        ". F D F F D F .",
        ". . F . . F . .",
    ], pal, start=3)  # großer Haarschwanz
    return sk


def kringel() -> Skin:
    """Chamäleon: Kegelaugen, die in zwei Richtungen schauen, Helmkamm, bunte Farbflecken, Kamera um den Hals, Hemd mit Blattmuster, eingerollter Schwanz."""
    sk = Skin("kringel", slim=True)
    fur, light, dark, belly = "#5fbf6a", "#8fd88a", "#3f9a4a", "#c8eab0"
    pal = P(F=fur, L=light, D=dark, B=belly, Y="#f2e27a", O="#f0a040", U="#4aa0e0")
    head(sk, [
        "F F F D D F F F",
        "F O F F F F U F",
        "L L L F F L E L",
        "L Y E F F L Y L",
        "L L L F F L L L",
        "F F F F F F F F",
        "F D D D D D D F",
        "B B B B B B B B",
    ], pal, fur)
    sk.grid("hat", "front", [".", ".", "L L L . . L E L", "L Y E . . L Y L", "L L L . . L L L"], pal)  # Kegelaugen
    sk.grid("hat", "top", [". . . D D . . ."] * 8, pal)  # Helmkamm
    sk.grid("hat", "back", [". . . D D . . .", ". . . D D . . ."], pal)
    for f, punkte in (("left", ((2, 3, "O"), (5, 5, "U"), (1, 6, "Y"))), ("right", ((5, 3, "U"), (2, 5, "O"), (6, 6, "Y"))),
                      ("back", ((1, 4, "O"), (6, 5, "U"), (3, 6, "Y")))):
        for x, y, k in punkte:
            sk.px("head", f, x, y, pal[k])
    hemd, blatt, blatt_d, shorts = "#e8dcb0", "#5aa84a", "#3f8a36", "#8a6a4a"
    torso(sk, hemd, shorts, waist=9, inner=belly, neck="v")
    blaetter = {"front": ((0, 2), (6, 1), (1, 6), (6, 6), (3, 7)), "back": ((1, 2), (5, 1), (2, 5), (6, 4), (0, 7), (4, 7)),
                "left": ((0, 2), (2, 5)), "right": ((1, 1), (0, 5))}
    for face, punkte in blaetter.items():  # Blattmuster: kleine schräge Blätter
        for x, y in punkte:
            sk.px("body", face, x, y + 1, blatt)
            sk.px("body", face, x + 1, y, blatt_d)
    sk.grid("body", "front", [". K . . . . K .", ". . K . . K . .", ". . C C C W . .", ". . C G G C . .",
                              ". . C C C C . ."], {"K": "#2a2a2e", "C": "#4a4a50", "G": "#6aa0d0", "W": "#e8e8e8"})  # Kamera
    arms(sk, hemd, fur, dark, sleeve_rows=3, cuff=blatt_d)
    sk.px("rarm", "front", 1, 6, pal["O"])
    sk.px("larm", "front", 0, 7, pal["U"])
    sk.px("larm", "front", 2, 5, pal["Y"])
    legs(sk, shorts, fur, "#6a4a30", pants_rows=7, shoe_rows=3)
    sk.fill("rleg", "right", "#7a5a3a", rows=[1, 2], cols=[1, 2])  # Beintaschen
    sk.fill("lleg", "left", "#7a5a3a", rows=[1, 2], cols=[1, 2])
    for part in ("rleg", "lleg"):
        _ringsum(sk, part, "#efe6d2", [8])  # Socken
    for y in range(9, 12):  # der Schwanz kommt unter dem Hemd hervor ...
        sk.px("jacket", "back", 3, y, fur)
        sk.px("jacket", "back", 4, y, fur)
    spirale = [  # ... und rollt sich auf den Waden zum Kringel ein
        ". . . T T . . .",
        ". . . . T T . .",
        ". T T T . T T .",
        "T T . T . . T .",
        "T . . T T . T .",
        "T . . . T . T .",
        "T T . . . T T .",
        ". T T T T T . .",
    ]
    _hinten_beine(sk, [" ".join(("L" if (x + y) % 2 == 0 else "D") if c == "T" else "." for x, c in
                                enumerate(r.replace(" ", ""))) for y, r in enumerate(spirale)], pal)
    return sk


BEWOHNER = {f.__name__: f for f in (broesel, bommel, tuempel, flitz, kora, kraxl, knorz, hedda, scholle, viola, odette,
                                     fabrice, funkel, wuschel, quirl, mathilda, linus, salbei, wolke, tau, schnuppe,
                                     linse, fibel, knobel, muemmel, wonne, spurt, stelze, muffel, granit, saphir, samt,
                                     konfetti, flummi, lavendel, malve, flaum, tupfer, schnueffel, kringel)}


def uebersicht(skins: dict[str, Skin], out: Path = UEBERSICHT, scale: int = 4) -> None:
    """Alle Nachbarn von vorn und von hinten, ein Charakter pro Spalte (für docs/STADT.md)."""
    import yaml
    from PIL import ImageDraw, ImageFont

    from .schrift import FONT_FILE
    daten = yaml.safe_load((RES / "bewohner.yml").read_text("utf-8"))
    nachbarn = daten["bewohner"]
    spalten = [(c["name"], [i for i, b in nachbarn.items() if b["charakter"] == cid and i in skins])
               for cid, c in daten["charaktere"].items()]
    spalten = [(name, ids) for name, ids in spalten if ids]
    kopf = ImageFont.truetype(str(FONT_FILE), 19)
    font = ImageFont.truetype(str(FONT_FILE), 15)
    klein = ImageFont.truetype(str(FONT_FILE), 12)
    fig_w, fig_h = 16 * scale, 32 * scale
    rand, abstand, innen, luecke = 12, 8, 14, 10
    zelle_w, zelle_h = 2 * fig_w + luecke + 2 * innen, fig_h + 56
    kopf_h = 40
    zeilen = max(len(ids) for _, ids in spalten)
    breite = 2 * rand + len(spalten) * zelle_w + (len(spalten) - 1) * abstand
    hoehe = 2 * rand + kopf_h + zeilen * zelle_h + (zeilen - 1) * abstand
    img = Image.new("RGBA", (breite, hoehe), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    for s, (charakter, ids) in enumerate(spalten):
        x = rand + s * (zelle_w + abstand)
        w = d.textlength(charakter, font=kopf)
        d.text((x + (zelle_w - w) / 2, rand + 8), charakter, font=kopf, fill=(122, 82, 54, 255))
        for z, nid in enumerate(ids):
            y = rand + kopf_h + z * (zelle_h + abstand)
            d.rounded_rectangle((x, y, x + zelle_w, y + zelle_h), radius=14, fill=(244, 234, 212, 255))
            for k, seite in enumerate(("front", "back")):
                v = view(skins[nid], seite)
                v = v.resize((v.width * scale, v.height * scale), Image.NEAREST)
                img.alpha_composite(v, (x + innen + k * (fig_w + luecke) + (fig_w - v.width) // 2, y + 10))
            for text, f, farbe, dy in ((nachbarn[nid]["name"], font, (90, 62, 40, 255), 14),
                                       (nachbarn[nid]["art"], klein, (150, 120, 92, 255), 33)):
                tw = d.textlength(text, font=f)
                d.text((x + (zelle_w - tw) / 2, y + 10 + fig_h + dy - 8), text, font=f, fill=farbe)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, optimize=True)


def build(out: Path = OUT) -> list[Path]:
    paths, skins = [], {}
    DOC_IMAGES.mkdir(parents=True, exist_ok=True)
    for name, fn in BEWOHNER.items():
        sk = fn()
        p = out / f"{name}.png"
        sk.save(p)
        paths.append(p)
        skins[name] = sk
        v = view(sk, "front")
        v.resize((v.width * 3, v.height * 3), Image.NEAREST).save(DOC_IMAGES / f"{name}.png", optimize=True)
    preview(list(skins.values()), PREVIEW)
    uebersicht(skins)
    return paths


if __name__ == "__main__":
    for p in build():
        print(p.relative_to(ROOT))
    print("Vorschau:", PREVIEW.relative_to(ROOT), "und", UEBERSICHT.relative_to(ROOT))
