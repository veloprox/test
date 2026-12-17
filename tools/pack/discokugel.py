"""Die Discokugel im Sternenkeller (seit 1.1): eine Kugel aus vielen kleinen Spiegeln, in 3D.

Das Plugin hängt sie zu den Öffnungszeiten als ItemDisplay unter die Kette über der Tanzfläche und
dreht sie langsam (dev.pfotenhain.club.ClubService, Modell pfotenhain:club/discokugel). Die Kugel ist aus
gestuften Schichten gebaut, jede Schicht mit runder Grundfläche (ein Quadrat in der Mitte und vier
Stege). Die Spiegel sind 2 × 2 Pixel groß, meist silbern, einige schimmern lila, rosa oder hellblau.
Oben sitzt eine kleine Kappe mit Öse. Nur Java: Bedrock zeigt ItemDisplays nicht.

    python -m tools.pack.discokugel       # nur Vorschau (dist/vorschau/discokugel.png)

Erzeugt (in Unterordnern: tools/pack/items.py räumt die Dateien direkt in items/ und item/ jedes Mal ab):
    resourcepack/assets/pfotenhain/models/item/club/discokugel.json     3D-Modell
    resourcepack/assets/pfotenhain/textures/item/club/discokugel.png    32 × 32
    resourcepack/assets/pfotenhain/items/club/discokugel.json
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
NS = "pfotenhain"
VORSCHAU = ROOT / "dist" / "vorschau" / "discokugel.png"

FUGE = "#3b3848"
SILBER = ["#c9cbd6", "#b4b7c6", "#dfe1ea", "#a3a7b8", "#d3d5df"]
SCHIMMER = ["#c7b4ec", "#a9d8f0", "#f0b8de"]
METALL = "#4a4652"
METALL_HELL = "#7a7484"
# Die Kappe nimmt sich eine Ecke der Textur (in Pixeln des Modells): Dort liegt kein Spiegel.
UV_METALL = (14, 14, 16, 16)


def _f(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def _heller(c, t):
    return tuple(int(round(c[i] + (255 - c[i]) * t)) for i in range(3)) + (255,)


def _zahl(*werte) -> int:
    return int.from_bytes(hashlib.blake2b(":".join(map(str, werte)).encode(), digest_size=4).digest(), "big")


# ---- Textur ------------------------------------------------------------------------------------
def textur() -> Image.Image:
    """32 × 32 (zwei Texel pro Pixel des Modells): Spiegel aus 3 × 3 Texeln, dazwischen eine dunkle Fuge."""
    img = Image.new("RGBA", (32, 32), _f(FUGE))
    px = img.load()
    for ty in range(8):
        for tx in range(8):
            h = _zahl("spiegel", tx, ty)
            if h % 11 == 0:
                farbe = _f(SCHIMMER[(h >> 4) % len(SCHIMMER)])
            else:
                farbe = _f(SILBER[(h >> 4) % len(SILBER)])
            for y in range(3):
                for x in range(3):
                    c = farbe
                    if (x, y) == (0, 0):
                        c = _heller(farbe, 0.45)      # Glanzpunkt oben links
                    elif x == 2 or y == 2:
                        c = tuple(int(v * 0.9) for v in farbe[:3]) + (255,)
                    px[tx * 4 + x, ty * 4 + y] = c
            if h % 7 == 0:
                px[tx * 4, ty * 4] = (255, 255, 255, 255)  # ein Spiegel blitzt
    u1, v1, u2, v2 = (2 * k for k in UV_METALL)
    for y in range(v1, v2):
        for x in range(u1, u2):
            px[x, y] = _f(METALL_HELL) if (x + y) % 3 == 0 else _f(METALL)
    return img


# ---- Modell ------------------------------------------------------------------------------------
# Schichten von unten nach oben: (y unten, y oben, Radius, halbe Kantenlänge des Quadrats in der Mitte,
# halbe Breite der Stege). Die Kugel hat 12 Pixel Durchmesser, ihre Mitte liegt bei (8, 8, 8).
SCHICHTEN = [
    (2, 3, 2.5, 2.5, 0),
    (3, 4, 4, 3, 2),
    (4, 5, 5, 4, 2.5),
    (5, 7, 5.5, 4.5, 3),
    (7, 9, 6, 5, 3),
    (9, 11, 5.5, 4.5, 3),
    (11, 12, 5, 4, 2.5),
    (12, 13, 4, 3, 2),
    (13, 14, 2.5, 2.5, 0),
]
SEITEN = ("north", "south", "east", "west", "up", "down")


def teile() -> list[dict]:
    """Die Quader in Pixeln: je Schicht ein Quadrat und vier Stege (überlappen nicht), dazu die Kappe."""
    out = []
    m = 8.0
    for y1, y2, r, b, a in SCHICHTEN:
        out.append({"a": (m - b, y1, m - b), "b": (m + b, y2, m + b), "stoff": "spiegel"})
        if r > b and a > 0:
            out.append({"a": (m + b, y1, m - a), "b": (m + r, y2, m + a), "stoff": "spiegel"})
            out.append({"a": (m - r, y1, m - a), "b": (m - b, y2, m + a), "stoff": "spiegel"})
            out.append({"a": (m - a, y1, m + b), "b": (m + a, y2, m + r), "stoff": "spiegel"})
            out.append({"a": (m - a, y1, m - r), "b": (m + a, y2, m - b), "stoff": "spiegel"})
    out.append({"a": (7, 14, 7), "b": (9, 15, 9), "stoff": "metall"})
    out.append({"a": (7.5, 15, 7.75), "b": (8.5, 16, 8.25), "stoff": "metall"})
    return out


def _groesse(t: dict, seite: str) -> tuple[float, float]:
    (x1, y1, z1), (x2, y2, z2) = t["a"], t["b"]
    if seite in ("north", "south"):
        return x2 - x1, y2 - y1
    if seite in ("east", "west"):
        return z2 - z1, y2 - y1
    return x2 - x1, z2 - z1


def _uv(t: dict, seite: str, i: int) -> tuple[float, float, float, float]:
    if t["stoff"] == "metall":
        return UV_METALL
    w, h = _groesse(t, seite)
    # jede Seite ein anderer Ausschnitt der Spiegel, auf ganze Spiegel (2 Pixel) ausgerichtet
    n = _zahl("uv", i, seite)
    u = min(2 * (n % 2), 14 - w)
    v = min(2 * ((n >> 3) % 2), 14 - h)
    return u, v, u + w, v + h


ANZEIGE = {
    "gui": {"rotation": [20, 45, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1], "scale": [0.4, 0.4, 0.4]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
}


def modell() -> dict:
    tex = f"{NS}:item/club/discokugel"
    elemente = []
    for i, t in enumerate(teile()):
        faces = {s: {"uv": [round(k, 3) for k in _uv(t, s, i)], "texture": "#0"} for s in SEITEN}
        elemente.append({"from": list(t["a"]), "to": list(t["b"]), "faces": faces})
    return {"textures": {"0": tex, "particle": tex}, "elements": elemente, "display": ANZEIGE}


# ---- Vorschau ----------------------------------------------------------------------------------
def vorschau(out: Path = VORSCHAU, groesse=256):
    from . import moebel
    bild = np.asarray(textur())
    flaechen = []
    for i, t in enumerate(teile()):
        for seite in SEITEN:
            u1, v1, u2, v2 = _uv(t, seite, i)
            # moebel.zeichne_flaechen rechnet in Texeln einer 16er-Textur: hier sind es 32
            flaechen.append((seite, moebel._ecken(t["a"], t["b"], seite), bild, (2 * u1, 2 * v1, 2 * u2, 2 * v2),
                             False))
    lo, hi = (2, 2, 2), (14, 16, 14)
    ansichten = [moebel.zeichne_flaechen(flaechen, lo, hi, groesse, winkel_y=w, winkel_x=x)
                 for w, x in ((-45.0, 20.0), (20.0, 0.0), (-45.0, -30.0))]
    img = Image.new("RGBA", (len(ansichten) * (groesse + 16) + 16, groesse + 16), (30, 26, 46, 255))
    for i, a in enumerate(ansichten):
        img.alpha_composite(a, (16 + i * (groesse + 16), 8))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


# ---- Ausgabe -----------------------------------------------------------------------------------
def _json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", "utf-8")


def build(assets: Path) -> int:
    """Textur, Modell und Item-Definition; gibt die Zahl der Quader zurück."""
    tex = assets / NS / "textures" / "item" / "club" / "discokugel.png"
    tex.parent.mkdir(parents=True, exist_ok=True)
    textur().save(tex)
    m = modell()
    _json(assets / NS / "models" / "item" / "club" / "discokugel.json", m)
    _json(assets / NS / "items" / "club" / "discokugel.json",
          {"model": {"type": "minecraft:model", "model": f"{NS}:item/club/discokugel"}})
    vorschau()
    return len(m["elements"])


def main():
    vorschau()
    print(f"Vorschau: {VORSCHAU.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
