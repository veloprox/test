"""Skins der Nachbarn aus bewohner.yml (64×64, Spieler-Format, alles eigene Pixelkunst).

Zwölf Tierarten, die es unter den festen Figuren noch nicht gibt. Die Kleidung verrät den Charakter:
gemütlich trägt Strick, sportlich Trikot und Stirnband, grummelig Weste oder Strickjacke, schick Kleid
und Schmuck, fröhlich bunte Farben, fürsorglich Strickjacke und Halstuch. Die Funktionsnamen sind die
IDs aus bewohner.yml. Aufruf über tools.pack.build oder direkt:
    python -m tools.pack.bewohner_skins   -> Skins + Vorschau (dist/vorschau/bewohner.png)
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image

from .skins import DOC_IMAGES, OUT, ROOT, P, Skin, arms, hat_ring, head, legs, preview, tail, torso, view

PREVIEW = ROOT / "dist" / "vorschau" / "bewohner.png"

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
    """Pudeldame: Lockenfell, Haarknoten mit Schleife, rosa Kleid mit Punkten, Puschel an den Knöcheln."""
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


BEWOHNER = {f.__name__: f for f in (broesel, bommel, flitz, kora, knorz, hedda, viola, odette, funkel, wuschel,
                                     mathilda, linus)}


def build(out: Path = OUT) -> list[Path]:
    paths, skins = [], []
    DOC_IMAGES.mkdir(parents=True, exist_ok=True)
    for name, fn in BEWOHNER.items():
        sk = fn()
        p = out / f"{name}.png"
        sk.save(p)
        paths.append(p)
        skins.append(sk)
        v = view(sk, "front")
        v.resize((v.width * 3, v.height * 3), Image.NEAREST).save(DOC_IMAGES / f"{name}.png", optimize=True)
    preview(skins, PREVIEW)
    return paths


if __name__ == "__main__":
    for p in build():
        print(p.relative_to(ROOT))
    print("Vorschau:", PREVIEW.relative_to(ROOT))
