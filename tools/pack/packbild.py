"""Das Packbild von Pfotenhain (seit 1.1): ein kleines Haus mit Baum auf dem Hügel, in Pixel-Art.

Gezeichnet auf 32 × 32 Pixeln und ohne Glätten vergrößert: Java bekommt 128 × 128 (pack.png),
Bedrock 256 × 256 (pack_icon.png). Abendstimmung: Die Fenster leuchten schon, aus dem Schornstein
steigt Rauch.

    python -m tools.pack.packbild      # nur Vorschau (docs/bilder/packbild.png)
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
N = 32


def _f(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a


FARBE = {
    "o": _f("#4a3226"),   # Umriss
    "r": _f("#d0603f"),   # Dach
    "R": _f("#a8452f"),   # Dach, Schindelreihe
    "L": _f("#ec8a5c"),   # Dach, Licht auf der Kante
    "k": _f("#f8ead0"),   # Wand
    "K": _f("#e2cca4"),   # Wand im Schatten unter dem Dach
    "t": _f("#8c5a38"),   # Tür
    "y": _f("#ffd36a"),   # Fenster, warmes Licht
    "Y": _f("#fff3c2"),   # Fenster, hellste Stelle
    "s": _f("#9c7c6a"),   # Schornstein
    "S": _f("#7d5f50"),
    "p": _f("#f1d9a8"),   # Weg
    "P": _f("#e0c08a"),
}

# Das Haus: Dach mit Schornstein, Wand mit zwei Fenstern und Tür (14 breit, 18 hoch)
HAUS = [
    "..........oo..",
    "..........sS..",
    "......oo..sS..",
    ".....oLro.sS..",
    "....oLrrRosS..",
    "...oLRRRRRo...",
    "..oLrrrrrrRo..",
    ".oLRRRRRRRRRo.",
    "oLrrrrrrrrrrRo",
    "oooooooooooooo",
    ".oKKKKKKKKKKo.",
    ".okkkkookkkko.",
    ".okyYkttkyYko.",
    ".okyykttkyyko.",
    ".okooktykooko.",
    ".okkkkttkkkko.",
    ".okkkkttkkkko.",
    ".oooooooooooo.",
]
assert all(len(z) == 14 for z in HAUS)


def _haus_pixel() -> dict[tuple[int, int], str]:
    out = {}
    for y, zeile in enumerate(HAUS):
        for x, z in enumerate(zeile):
            if z != ".":
                out[(x, y)] = z
    return out


def pixel() -> Image.Image:
    img = Image.new("RGBA", (N, N), (0, 0, 0, 255))
    px = img.load()
    # Himmel am Abend: oben Blau, zum Horizont hin Pfirsich. Glatte Stufen, an jeder Grenze eine
    # gestreute Zeile
    stufen = [_f("#86acd9"), _f("#a3bcdc"), _f("#c6c6d6"), _f("#ebcfbe"), _f("#f9d8a9"), _f("#fde4b6")]

    def stufe(y: int) -> int:
        return min(len(stufen) - 1, y * len(stufen) // 23)

    for y in range(N):
        i, weiter = stufe(y), stufe(y + 1)
        for x in range(N):
            px[x, y] = stufen[weiter if weiter != i and (x + y) % 2 == 0 else i]
    # Hügel: in der Mitte am höchsten, oben eine helle Kante
    gras, hell, dunkel = _f("#7cc35a"), _f("#a2d978"), _f("#5fa648")
    for x in range(N):
        oben = 21 + round(((x - 13) / 16) ** 2 * 5)
        for y in range(oben, N):
            c = hell if y == oben else gras
            if y > oben + 1 and (x * 7 + y * 3) % 11 == 0:
                c = dunkel
            px[x, y] = c
    # Baum rechts: runde Krone, Licht von links oben
    kx, ky, rad = 25.5, 15.5, 5.6
    krone = set()
    for y in range(N):
        for x in range(N):
            if (x + 0.5 - kx) ** 2 + ((y + 0.5 - ky) * 1.08) ** 2 <= rad ** 2:
                krone.add((x, y))
    for y in range(20, 25):
        px[24, y] = _f("#7a5034")
        px[25, y] = _f("#5e3c26")
    for x, y in krone:
        rand = any((x + dx, y + dy) not in krone for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        licht = (x + 0.5 - kx) * -0.6 + (y + 0.5 - ky) * -0.8
        if rand:
            c = _f("#2f6b33")
        elif licht > 2.2:
            c = _f("#8fd065")
        elif licht > -1.5:
            c = _f("#5fae4a")
        else:
            c = _f("#468f3d")
        px[x, y] = c
    for x, y in ((24, 12), (23, 15), (27, 14), (26, 17)):
        px[x, y] = _f("#ffb3c4")       # Blüten
    # Haus
    hx, hy = 5, 10
    for (x, y), z in _haus_pixel().items():
        px[hx + x, hy + y] = FARBE[z]
    # Rauch aus dem Schornstein (halb durchsichtig über dem Himmel)
    for x, y in ((16, 8), (17, 7), (17, 6), (18, 5)):
        r, g, b, _ = px[x, y]
        px[x, y] = (round(r + (255 - r) * 0.55), round(g + (255 - g) * 0.55), round(b + (255 - b) * 0.55), 255)
    # Weg von der Tür nach unten, immer breiter
    for y in range(hy + len(HAUS), N):
        b = 1 + (y - hy - len(HAUS)) // 2
        for x in range(hx + 6 - b + 1, hx + 8 + b - 1):
            px[x, y] = FARBE["p"] if (x + y) % 3 else FARBE["P"]
    # Blumen im Gras
    for x, y, h in ((2, 26, "#ff9fb8"), (5, 29, "#fff3a0"), (20, 28, "#ff9fb8"), (29, 27, "#fff3a0"),
                    (17, 30, "#b9a6ff"), (8, 31, "#ff9fb8")):
        px[x, y] = _f(h)
    return img


def bild(groesse: int) -> Image.Image:
    """Das Packbild in dieser Größe (ein Vielfaches von 32)."""
    return pixel().resize((groesse, groesse), Image.Resampling.NEAREST)


def main():
    out = ROOT / "docs" / "bilder" / "packbild.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    bild(256).convert("RGB").save(out)
    print(f"Vorschau: {out.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
