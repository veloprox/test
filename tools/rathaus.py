"""Das Rathaus jeder Stadt als Bauplan: schreibt plugin/src/main/resources/stadt/rathaus.yml.

    python3 tools/rathaus.py

Jede Stadt bekommt ein kleines Rathaus am Rand des Dorfplatzes, die Vorderseite zum Platz. Drinnen
steht Mira hinter der Theke; bei ihr regelt die Gründer:in die Stadt (Name, Tor, Freunde, Nachbarn).
Die Bausteine (Wände, Dach, Türen) kommen aus tools/lindengasse.py, das Format ist dasselbe: Zeichen
und Schichten, vorne ist Süden (die letzte Reihe), y = Schicht (0 = Bodenhöhe).

Anders als lindengasse.yml liegt diese Datei nur im Plugin (nicht im Datenordner): Das Plugin dreht
das Rathaus zum Platz, schreibt die Schilder 1 bis 3 selbst und stellt Mira auf das Zeichen "@".
Eine Vorschau zeichnet der Test RathausTest (plugin/build/stadt/rathaus.png).
"""
from __future__ import annotations

import sys
from pathlib import Path

import yaml

sys.path.insert(0, str(Path(__file__).resolve().parent))
import lindengasse as lg  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
ZIEL = ROOT / "plugin" / "src" / "main" / "resources" / "stadt" / "rathaus.yml"

BREITE, TIEFE = 11, 10


def rathaus() -> lg.Plan:
    """Weiße Fachwerkwände auf einem Sockel aus Steinziegeln, Schieferdach und ein Glockentürmchen mit
    grünem Kupferhut. Drinnen: Theke mit Tischglocke, dahinter Mira, Akten und Bücher; vorn zwei
    Wartebänke. Über der Tür das Schild mit dem Stadtnamen, innen zwei Aushänge."""
    p = lg.Plan("rathaus", "Rathaus", BREITE, TIEFE, figur="mira", name_en="Town Hall")
    log_y, log_x, log_z = "dark_oak_log[axis=y]", "dark_oak_log[axis=x]", "dark_oak_log[axis=z]"
    wand, sockel = "white_terracotta", "stone_bricks"
    # Wände x 0..10, z 1..8; drinnen x 1..9, z 2..7. Sockel 1, Wand 2..5, Balken 6, Decke 6
    p.f(0, 0, 1, 10, 0, 8, sockel)
    p.f(1, 0, 2, 9, 0, 7, "spruce_planks")
    p.ring(0, 1, 10, 8, 1, 1, sockel)
    p.ring(0, 1, 10, 8, 2, 5, wand)
    for x in range(0, 11):
        p.s(x, 6, 1, log_x)
        p.s(x, 6, 8, log_x)
    for z in range(1, 9):
        p.s(0, 6, z, log_z)
        p.s(10, 6, z, log_z)
    for x in (0, 10):
        for z in (1, 8):
            p.f(x, 1, z, x, 6, z, log_y)
    # Fachwerk: Pfosten neben der Tür und an den Seiten
    for x in (4, 6):
        p.f(x, 2, 8, x, 5, 8, log_y)
        p.f(x, 2, 1, x, 5, 1, log_y)
    for z in (3, 6):
        p.f(0, 2, z, 0, 5, z, log_y)
        p.f(10, 2, z, 10, 5, z, log_y)
    p.f(1, 1, 2, 9, 5, 7, ".")
    p.f(1, 6, 2, 9, 6, 7, "spruce_planks")
    # Dach mit Giebeln aus derselben Wand, darunter Luft
    lg.dach_x(p, 0, 10, 0, 9, 6, "deepslate_tile", giebel=wand, gx=(0, 10))
    for y in range(7, 10):
        p.f(1, y, 2 + (y - 7), 9, y, 7 - (y - 7), ".")
    p.s(0, 8, 4, "glass_pane")
    p.s(0, 8, 5, "glass_pane")
    p.s(10, 8, 4, "glass_pane")
    p.s(10, 8, 5, "glass_pane")
    # vorn: Tür in der Mitte, zwei Fenster mit Blumenkästen, darüber das Schild mit dem Stadtnamen
    lg.tuer(p, 5, 1, 8, "dark_oak", "north")
    p.s(5, 3, 8, wand)
    for x in (2, 3, 7, 8):
        p.f(x, 2, 8, x, 4, 8, "glass_pane")
        lg.kasten(p, x, 1, 9, "dark_oak", "potted_red_tulip" if x in (2, 8) else "potted_white_tulip")
    p.schild(5, 3, 9, "dark_oak_wall_sign[facing=south]", ["Rathaus", "", "", ""], ch="1",
             en=["Town Hall", "", "", ""])
    for x in (4, 6):
        p.s(x, 4, 9, "blue_wall_banner[facing=south]")
    p.f(4, 0, 9, 6, 0, 9, "stone_bricks")
    lg.laterne(p, 2, 5, 9)
    lg.laterne(p, 8, 5, 9)
    # Fenster hinten und an den Seiten
    for x in (2, 8):
        p.f(x, 2, 1, x, 4, 1, "glass_pane")
    for z in (4, 5):
        p.f(0, 2, z, 0, 4, z, "glass_pane")
        p.f(10, 2, z, 10, 4, z, "glass_pane")
    # Glockentürmchen auf dem First: Sockel, offene Glockenstube, grüner Kupferhut
    p.f(4, 9, 3, 6, 11, 6, wand)
    for x in (4, 6):
        for z in (3, 6):
            p.f(x, 9, z, x, 11, z, log_y)
    p.f(4, 12, 3, 6, 13, 6, ".")
    for x in (4, 6):
        for z in (3, 6):
            p.f(x, 12, z, x, 13, z, "dark_oak_fence")
    kupfer = "waxed_oxidized_cut_copper"
    p.f(4, 14, 3, 6, 14, 6, kupfer)
    for x in range(4, 7):
        p.s(x, 14, 3, f"{kupfer}_stairs[facing=south,half=bottom]")
        p.s(x, 14, 6, f"{kupfer}_stairs[facing=north,half=bottom]")
    p.f(5, 15, 4, 5, 15, 5, f"{kupfer}_slab[type=bottom]")
    p.s(5, 16, 4, "lightning_rod[facing=up]")
    p.s(5, 13, 4, "bell[attachment=ceiling,facing=south]")
    p.s(5, 13, 5, "bell[attachment=ceiling,facing=south]")
    # drinnen: Mira hinter der Theke, auf der Theke eine Tischglocke
    p.f(2, 1, 4, 8, 1, 4, "stripped_dark_oak_wood[axis=x]")
    p.s(5, 1, 4, "dark_oak_trapdoor[facing=south,half=bottom,open=true]")
    p.s(3, 2, 4, "potted_lily_of_the_valley")
    p.s(7, 2, 4, "bell[attachment=floor,facing=east]")
    p.figur(5, 1, 3, "mira")
    # hinter Mira: Bücher, Akten, Landkarten und die Fahne der Stadt; zwei Aushänge (Schilder 2 und 3)
    p.f(1, 1, 2, 1, 3, 2, "bookshelf")
    p.f(9, 1, 2, 9, 3, 2, "bookshelf")
    p.s(2, 1, 2, "barrel[facing=up]")
    p.s(2, 2, 2, "potted_fern")
    p.s(3, 1, 2, "cartography_table")
    p.s(7, 1, 2, "lectern[facing=south]")
    p.s(8, 1, 2, "barrel[facing=up]")
    p.s(8, 2, 2, "barrel[facing=up]")
    p.s(5, 4, 2, "blue_wall_banner[facing=south]")
    p.schild(3, 3, 2, "spruce_wall_sign[facing=south]", ["Aushang", "", "", ""], ch="2", en=["Notice", "", "", ""])
    p.schild(7, 3, 2, "spruce_wall_sign[facing=south]", ["Aushang", "", "", ""], ch="3", en=["Notice", "", "", ""])
    # vorn im Raum: roter Teppich zur Theke, Wartebänke, Pflanzen, Laternen unter der Decke
    p.f(5, 1, 5, 5, 1, 7, "red_carpet")
    for z in (5, 6):
        p.s(1, 1, z, "spruce_stairs[facing=west,half=bottom]")
        p.s(9, 1, z, "spruce_stairs[facing=east,half=bottom]")
    p.s(1, 1, 7, "potted_azalea_bush")
    p.s(9, 1, 7, "potted_azalea_bush")
    for x, z in ((3, 6), (7, 6), (5, 3)):
        lg.laterne(p, x, 5, z)
    p.verbinden()
    return p


KOPF = """# ──────────────────────────────────────────────────────────────────────────────
#  Pfotenhain – Das Rathaus jeder Stadt
# ──────────────────────────────────────────────────────────────────────────────
#
# Jede Stadt bekommt dieses Rathaus am Rand des Dorfplatzes, die Vorderseite (Süden im Plan) zum
# Platz gedreht. Mira steht auf dem Zeichen "@". Die Schilder 1 bis 3 beschreibt das Plugin selbst:
# über der Tür der Stadtname, drinnen zwei Aushänge. Diese Datei liegt nur im Plugin.
#
#   zeichen   welcher Buchstabe welcher Block ist
#   schichten von unten nach oben; die erste Schicht liegt auf Bodenhöhe. Jede Schicht sind Reihen
#             von Norden nach Süden, jede Reihe Zeichen von Westen nach Osten.
#             Leerzeichen = bleibt, wie es ist; Punkt = Luft; @ = Miras Platz.
#
# Erzeugt von tools/rathaus.py.

"""


def main():
    p = rathaus()
    assert (p.W, p.D) == (BREITE, TIEFE)
    assert sum(r.count("@") for s in p.g for r in s) == 1
    z = [f"name: {lg.q(p.name)}", f"figur: {p.figuren['@']}", "schilder:"]
    for k, zeilen in p.schilder.items():
        z.append(f"  {lg.q(k)}: [{', '.join(lg.q(t) for t in zeilen)}]")
    z.append("zeichen:")
    for k in sorted(p.pal):
        z.append(f"  {lg.q(k)}: {lg.q(p.pal[k])}")
    z.append("schichten:")
    for i, schicht in enumerate(p.schichten()):
        z.append(f"  - # Schicht {i}")
        for reihe in schicht:
            z.append(f"    - {lg.q(reihe)}")
    text = KOPF + "\n".join(z) + "\n"
    daten = yaml.safe_load(text)
    assert set(daten["schilder"]) == {"1", "2", "3"}, daten["schilder"]
    ZIEL.write_text(text, encoding="utf-8")
    print(f"{ZIEL.relative_to(ROOT)}: {p.W} × {p.D} × {len(daten['schichten'])}, {len(p.pal)} Blockarten")


if __name__ == "__main__":
    main()
