"""Der kleine Dampfzug, der an den Bahnhöfen einfährt: Lok, offener Wagen und Radachsen als 3D-Modelle.

Gebaut wie die Möbel (tools/pack/moebel.py): Quader in Pixeln mit eigenen Stoffen, alles prozedural.

    python -m tools.pack.zug        # nur Vorschau (docs/bilder/zug.png)

Koordinaten (Pixel, 16 je Block) im Zug: x quer (0 bis 16, Mitte 8 über der Schiene, +x links in
Fahrtrichtung), y nach oben ab der Schienenoberkante, z in Fahrtrichtung, 0 am Sitzplatz im Wagen.
Ein Java-Modell darf nur von -16 bis 32 Pixel reichen; deshalb ist die Lok zweigeteilt, und jedes Teil
wird für sein Modell verschoben. Das Plugin (dev.pfotenhain.reise.Zugfahrt) setzt je Teil ein
Item-Display als Mitfahrer auf ein unsichtbares Display am Sitzplatz. Die Datei zug-modelle.json sagt
ihm, wo jedes Teil sitzt, wo die Achsen drehen, wo der Rauch aufsteigt und wie der Zug einfährt.

Erzeugt werden:
    resourcepack/assets/pfotenhain/textures/item/zug/<stoff>.png
    resourcepack/assets/pfotenhain/models/zug/<teil>.json
    resourcepack/assets/pfotenhain/items/zug/<teil>.json
    plugin/src/main/resources/zug-modelle.json
    docs/bilder/zug.png
Bedrock (Geyser) zeigt keine Display-Wesen: Dort gibt es keinen Zug, man steht gleich am Bahnsteig.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, replace
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from . import moebel as mb
from .moebel import (Moebel, Quader, Stueck, c, dunkel, flaeche, hell, kreis, leer, male, metall, mix, NS, r4,
                     rad, rauschen, ROOT, RES, scheibe, schreibe_json, leeren, stoff)

# ---- Fahrt -----------------------------------------------------------------------------------------
# Wie der Zug einfährt (das Plugin rechnet damit, dev.pfotenhain.reise.Fahrplan): Der Sitzplatz rollt
# STRECKE Blöcke weit, erst GLEICHMAESSIG Ticks lang mit TEMPO Blöcken je Tick, dann bremst er sanft aus
# (der Weg folgt 1 - (1 - u)^AUSLAUF, ohne Ruck beim Übergang). Am Bahnsteig steht er HALT Ticks und
# fährt dann wieder an (Weg wie u^ANFAHREN), bis das Gleis zu Ende ist. 64 Blöcke: So taucht er für
# alle am Bahnsteig erst am Rand der Sichtweite von Displays auf.
FAHRT = {"strecke": 64.0, "tempo": 0.8, "gleichmaessig": 30, "auslauf": 2.2, "halt": 50, "anfahren": 1.9}

SITZ_Y = 17.0          # Sitzfläche über der Schienenoberkante
S = (8.0, SITZ_Y, 0.0)  # Sitzplatz im Zug


def wagen_z(z: float) -> float:
    """Wagen von hinten (0) nach vorn (44); der Sitzplatz liegt bei 27."""
    return z - 27.0


def lok_z(z: float) -> float:
    """Lok von hinten (-36) nach vorn (36), direkt vor dem Wagen."""
    return z + 55.0


# ---- Stoffe ----------------------------------------------------------------------------------------
GRUEN, ROT, CREME, MESSING = "#2f6d4c", "#b4443a", "#eee0bf", "#c89a3c"


@stoff("zug_gruen")
def _():
    img = flaeche(GRUEN, "zug_gruen", streu=0.35)
    img[0, :] = hell(c(GRUEN), 0.12)        # feiner Glanz an der Kante
    return img


@stoff("zug_rot")
def _():
    return flaeche(ROT, "zug_rot", streu=0.35)


@stoff("zug_bretter")
def _():
    """Rot gestrichene Bretter der Wagenwände, mit dunklen Fugen."""
    b = c(ROT)
    img = flaeche(ROT, "zug_bretter", streu=0.3)
    for yy in range(16):
        if yy % 4 == 3:
            img[yy, :] = dunkel(b, 0.3)
        elif yy % 4 == 0:
            img[yy, :] = hell(b, 0.08)
    return img


@stoff("zug_creme")
def _():
    return flaeche(CREME, "zug_creme", streu=0.3)


@stoff("zug_schwarz")
def _():
    return flaeche("#2a2b30", "zug_schwarz", streu=0.4)


@stoff("zug_russ")
def _():
    return flaeche("#141417", "zug_russ", streu=0.5)


@stoff("zug_eisen")
def _():
    return metall("#3c3f46", "zug_eisen")


@stoff("zug_messing")
def _():
    return metall(MESSING, "zug_messing")


@stoff("zug_dach")
def _():
    return flaeche("#3a3431", "zug_dach", streu=0.4)


@stoff("zug_kohle")
def _():
    farben = [c("#121214"), c("#1f2024"), c("#2e3036"), c("#4b4f58")]
    n = rauschen("zug_kohle", 16)
    grob = rauschen("zug_kohle_grob", 4)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            v = 0.55 * grob[yy // 4, xx // 4] + 0.45 * n[yy, xx]
            img[yy, xx] = farben[min(3, int(v * 4))]
    return img


@stoff("zug_lampe", leuchtet=True)
def _():
    rand, glas, mitte, kern = c(MESSING), c("#f2b84b"), c("#ffe48a"), c("#fffbe0")

    def f(x, y):
        r = math.hypot(x - 8, y - 8)
        return kern if r < 3 else mitte if r < 5.5 else glas if r < 7.2 else rand
    return male(16, f)


@stoff("zug_fenster")
def _():
    glas, glanz = c("#34495a"), c("#9fb8c8")

    def f(x, y):
        return glanz if abs((x - y) - 3) < 1.2 or abs((x - y) + 5) < 0.7 else glas
    return male(16, f)


def _rad_bild(radius: float, speichen: int, farbe: str, lauf: str, gegengewicht: bool) -> np.ndarray:
    """Radscheibe für eine Achse mit Mitte (8, 8): Lauffläche, Felge, Speichen, Nabe."""
    rot, tief, eisen, glanz, nabe = c(farbe), dunkel(c(farbe), 0.62), c(lauf), hell(c(lauf), 0.35), c(MESSING)
    felge = radius - 1.1

    def f(x, y):
        dx, dy = x - 8, y - 8
        r = math.hypot(dx, dy)
        if r >= felge + 0.6:
            return glanz if r < felge + 1.1 else eisen
        if r >= felge - 0.6:
            return rot
        if r < 1.4:
            return nabe
        if r < 2.1:
            return dunkel(rot, 0.15)
        w = math.atan2(dy, dx)
        if gegengewicht and r < felge - 0.6 and abs(math.atan2(math.sin(w - math.pi / 2), math.cos(w - math.pi / 2))) < 0.8:
            return dunkel(rot, 0.08)
        abstand = min(abs(r * math.sin(w - 2 * math.pi * k / speichen)) for k in range(speichen)
                      if math.cos(w - 2 * math.pi * k / speichen) > 0)
        return rot if abstand < 0.5 else tief
    return male(16, f)


@stoff("zug_rad")
def _():
    return _rad_bild(6.0, 8, "#c0392b", "#33353b", True)


@stoff("zug_rad_klein")
def _():
    return _rad_bild(4.5, 6, "#3a3d45", "#1e1f23", False)


STREIFEN = [3, 3, 4, 3, 3]   # Markise: rot, creme, rot, creme, rot (quer gesehen)


def _streifenfarbe(spalte: int) -> str:
    grenze = 0
    for i, breite in enumerate(STREIFEN):
        grenze += breite
        if spalte < grenze:
            return ROT if i % 2 == 0 else CREME
    return ROT


@stoff("zug_markise")
def _():
    n = rauschen("zug_markise", 16)
    img = leer()
    for yy in range(16):
        for xx in range(16):
            col = c(_streifenfarbe(xx))
            img[yy, xx] = dunkel(col, 0.08) if (xx + yy) % 2 == 0 and n[yy, xx] < 0.5 else col
    return img


@stoff("zug_volant")
def _():
    """Gezackte Kante des Sonnendachs: oben zwei Reihen voll, darunter je Bogen die Mitte."""
    img = leer()
    for xx in range(16):
        col = c(ROT if (xx // 4) % 2 == 0 else CREME)
        img[0, xx] = img[1, xx] = col
        if xx % 4 in (1, 2):
            img[2, xx] = col
    return img


# ---- Formen ----------------------------------------------------------------------------------------
def wagen() -> Moebel:
    m = Moebel("wagen", "boden")
    W = wagen_z
    # Fahrwerk, Pufferbohlen, Puffer und Boden
    m.q(3, 6, W(2), 13, 10, W(42), "zug_eisen")
    for z1, z2 in ((0, 2), (42, 44)):
        m.q(0, 6.5, W(z1), 16, 10, W(z2), "zug_rot")
    for x in (2, 12):
        m.q(x, 7.5, W(-2), x + 2, 9.5, W(0), "zug_schwarz", north="zug_messing")
        m.q(x, 7.5, W(44), x + 2, 9.5, W(46), "zug_schwarz", south="zug_messing")
    m.q(0, 10, W(0), 16, 11, W(44), "fichte_dunkel")
    # Wände aus roten Brettern mit cremefarbener Kappe
    m.q(0, 11, W(0), 1, 18, W(44), "zug_bretter")
    m.q(15, 11, W(0), 16, 18, W(44), "zug_bretter")
    m.q(1, 11, W(0), 15, 18, W(1), "zug_bretter")
    m.q(1, 11, W(43), 15, 18, W(44), "zug_bretter")
    m.q(0, 18, W(0), 1, 19, W(44), "zug_creme")
    m.q(15, 18, W(0), 16, 19, W(44), "zug_creme")
    m.q(1, 18, W(0), 15, 19, W(1), "zug_creme")
    m.q(1, 18, W(43), 15, 19, W(44), "zug_creme")
    # zwei Holzbänke mit Polster, beide in Fahrtrichtung; vorn sitzt, wer mitfährt
    for lehne in (1, 22):
        m.q(1.5, 17, W(lehne), 14.5, 28, W(lehne + 2), "eiche")
        m.q(1.5, 27, W(lehne - 0.5), 14.5, 28, W(lehne), "eiche")
        m.q(1.5, 11, W(lehne + 2), 14.5, 15, W(lehne + 3), "eiche_dunkel")
        m.q(1.5, 15, W(lehne + 2), 14.5, 16.5, W(lehne + 11), "eiche")
        m.q(2, 16.5, W(lehne + 2), 14, 17, W(lehne + 10.5), "karo")
        for x in (2.5, 12.5):
            m.q(x, 11, W(lehne + 9.5), x + 1, 15, W(lehne + 10.5), "eiche_dunkel")
    # Pfosten und Sonnendach mit gezackter Kante
    for x in (0, 15):
        for z in (0, 43):
            m.q(x, 19, W(z), x + 1, 40, W(z + 1), "zug_creme")
    m.q(0, 40, W(-1), 16, 41.5, W(45), "zug_rot", up="zug_markise", down="zug_creme")
    volant = dict(uv=(0, 40 - 16, 0))
    for x in (-0.25, 16.25):
        m.q(x, 37, W(-1.25), x, 40, W(45.25), "zug_volant", **volant)
    for z in (-1.25, 45.25):
        m.q(-0.25, 37, W(z), 16.25, 40, W(z), "zug_volant", **volant)
    return m


def lok() -> Moebel:
    m = Moebel("lok", "boden")
    L = lok_z
    # Rahmen, Umlauf (mit roter Kante), Pufferbohlen und Puffer
    m.q(3, 7, L(-32), 13, 12, L(32), "zug_eisen")
    m.q(0, 12, L(-32), 16, 13, L(32), "zug_schwarz", east="zug_rot", west="zug_rot")
    for z1, z2 in ((-34, -32), (32, 34)):
        m.q(0, 7, L(z1), 16, 12, L(z2), "zug_rot")
    for x in (2, 12):
        m.q(x, 8.5, L(-36), x + 2, 10.5, L(-34), "zug_schwarz", north="zug_messing")
        m.q(x, 8.5, L(34), x + 2, 10.5, L(36), "zug_schwarz", south="zug_messing")
    # Zylinder vor den Rädern
    for x1, x2 in ((-1, 2.5), (13.5, 17)):
        m.q(x1, 8, L(20), x2, 12, L(28), "zug_gruen", north="zug_messing", south="zug_messing")
    # Kessel mit Messingbändern, Rauchkammer mit Tür, Sattel
    for z1, z2, s in ((-4, 4, "zug_gruen"), (4, 5, "zug_messing"), (5, 14, "zug_gruen"), (14, 15, "zug_messing"),
                      (15, 26, "zug_gruen")):
        scheibe(m, 8, 19.5, 6.5, L(z1), L(z2), s)
    m.q(4, 12, L(26), 12, 14, L(32), "zug_schwarz")
    scheibe(m, 8, 19.5, 7.0, L(26), L(32), "zug_schwarz")
    scheibe(m, 8, 19.5, 5.5, L(32), L(32.5), "zug_schwarz")
    m.q(7.5, 17, L(32.5), 8.5, 22, L(33), "zug_messing")
    # Schornstein, Dome, Pfeife und Lampe
    kreis(m, 8, L(28), 2.0, 25.5, 33, "zug_schwarz")
    kreis(m, 8, L(28), 2.5, 33, 35.5, "zug_schwarz", up="zug_russ")
    kreis(m, 8, L(12), 2.5, 26, 29, "zug_messing")
    kreis(m, 8, L(12), 1.5, 29, 30, "zug_messing")
    kreis(m, 8, L(2), 2.0, 25.5, 28, "zug_gruen")
    kreis(m, 8, L(2), 1.5, 28, 28.5, "zug_messing")
    kreis(m, 8, L(-2.5), 0.75, 25.5, 29.5, "zug_messing")
    m.q(6.5, 26, L(30.5), 9.5, 29, L(33), "zug_messing", uv=(0, 19.5, 0), south="zug_lampe")
    m.q(6, 29, L(30), 10, 29.5, L(33.5), "zug_schwarz")
    # Führerhaus: Seitenwände mit Öffnung, Stirnwand mit zwei Fenstern, Rückwand mit Fenster, Dach
    for x1, x2 in ((0, 1), (15, 16)):
        m.q(x1, 13, L(-22), x2, 19, L(-4), "zug_gruen")
        m.q(x1, 29, L(-22), x2, 34, L(-4), "zug_gruen")
        m.q(x1, 19, L(-22), x2, 29, L(-18), "zug_gruen")
        m.q(x1, 19, L(-10), x2, 29, L(-4), "zug_gruen")
    m.q(1, 13, L(-5), 15, 27, L(-4), "zug_gruen")
    m.q(1, 31, L(-5), 15, 34, L(-4), "zug_gruen")
    for x1, x2 in ((1, 2.5), (5.5, 10.5), (13.5, 15)):
        m.q(x1, 27, L(-5), x2, 31, L(-4), "zug_gruen")
    for x1 in (2.5, 10.5):
        m.q(x1, 27, L(-4.75), x1 + 3, 31, L(-4.25), "zug_fenster")
    m.q(1, 13, L(-22), 15, 25, L(-21), "zug_gruen")
    m.q(1, 31, L(-22), 15, 34, L(-21), "zug_gruen")
    m.q(1, 25, L(-22), 5, 31, L(-21), "zug_gruen")
    m.q(11, 25, L(-22), 15, 31, L(-21), "zug_gruen")
    m.q(5, 25, L(-21.75), 11, 31, L(-21.25), "zug_fenster")
    m.q(3, 13, L(-7), 13, 25, L(-5), "zug_schwarz", south=None)
    for x in (5, 10):
        m.q(x, 21, L(-7.5), x + 1, 23, L(-7), "zug_messing")
    m.q(0, 34, L(-23), 16, 35.5, L(-3), "zug_dach")
    m.q(3, 35.5, L(-23), 13, 36.5, L(-3), "zug_dach")
    m.q(6, 36.5, L(-23), 10, 37, L(-3), "zug_dach")
    # Kohlenkasten hinter dem Führerhaus
    m.q(1, 13, L(-32), 15, 24, L(-22), "zug_gruen")
    m.q(2, 24, L(-31), 14, 25.5, L(-23), "zug_kohle")
    return m


def achse(teil: str, radius: float, stoff_name: str) -> Moebel:
    """Eine Radachse mit der Mitte bei (8, 8, 8): So dreht das Display sie um ihre Mitte."""
    m = Moebel(teil, "boden")
    lauf = dict(up="zug_eisen", down="zug_eisen", north="zug_eisen", south="zug_eisen")
    rad(m, 8, 8, radius, 0.5, 2.5, stoff_name, **lauf)
    rad(m, 8, 8, radius, 13.5, 15.5, stoff_name, **lauf)
    m.q(2.5, 7.25, 7.25, 13.5, 8.75, 8.75, "zug_schwarz")
    m.q(0, 7.25, 7.25, 0.5, 8.75, 8.75, "zug_messing")
    m.q(15.5, 7.25, 7.25, 16, 8.75, 8.75, "zug_messing")
    return m


# ---- Teile, Lage im Zug ----------------------------------------------------------------------------
@dataclass
class Teil:
    id: str
    modell: Moebel
    stuecke: list[Stueck]
    o: tuple[float, float, float]   # Verschiebung Zug → Modell (Modell = Zug - o)


@dataclass
class Achse:
    id: str
    mitte: tuple[float, float, float]   # Achsmitte im Zug
    radius: float


ACHSEN = ([Achse("achse_lok", (8.0, 6.0, lok_z(z)), 6.0) for z in (14, 2, -10)]
          + [Achse("achse_wagen", (8.0, 4.5, wagen_z(z)), 4.5) for z in (9, 35)])
TEILUNG = lok_z(-4)   # hier ist die Lok in zwei Modelle geteilt (Stirnwand des Führerhauses)


def _teilen(m: Moebel, bei: float) -> tuple[Moebel, Moebel]:
    """Teilt ein Modell in z: hinten (< bei) und vorn (>= bei); die Schnittflächen bleiben unsichtbar."""
    hinten, vorn = Moebel(m.id + "_hinten", m.typ), Moebel(m.id + "_vorn", m.typ)
    for q in m.quader:
        if q.b[2] <= bei:
            hinten.quader.append(q)
        elif q.a[2] >= bei:
            vorn.quader.append(q)
        else:
            hinten.quader.append(replace(q, b=(q.b[0], q.b[1], bei), stoffe={**q.stoffe, "south": None}))
            vorn.quader.append(replace(q, a=(q.a[0], q.a[1], bei), stoffe={**q.stoffe, "north": None}))
    return hinten, vorn


def _versatz(teile: list[Stueck]) -> tuple[float, float, float]:
    lo, hi = mb.grenzen(teile)
    return tuple(float(round((lo[i] + hi[i]) / 2 - 8)) for i in range(3))


def teile() -> list[Teil]:
    lok_hinten, lok_vorn = _teilen(lok(), TEILUNG)
    out = []
    for tid, m in (("wagen", wagen()), ("lok_hinten", lok_hinten), ("lok_vorn", lok_vorn)):
        st = mb.stuecke(m)
        out.append(Teil(tid, m, st, _versatz(st)))
    for tid, r, s in (("achse_lok", 6.0, "zug_rad"), ("achse_wagen", 4.5, "zug_rad_klein")):
        m = achse(tid, r, s)
        out.append(Teil(tid, m, mb.stuecke(m), (0.0, 0.0, 0.0)))
    return out


def pruefen(liste: list[Teil]) -> list[str]:
    fehler = []
    for t in liste:
        fehler += [f"{t.id}: {f}" for f in mb.flackern(t.stuecke)]
        lo, hi = mb.grenzen(t.stuecke)
        for i in range(3):
            if lo[i] - t.o[i] < -16 or hi[i] - t.o[i] > 32:
                fehler.append(f"{t.id}: reicht über -16..32 Pixel hinaus ({'xyz'[i]})")
    return fehler


def _bloecke(p: tuple[float, float, float]) -> list[float]:
    """Pixel im Zug → Blöcke ab dem Sitzplatz."""
    return [r4((p[i] - S[i]) / 16) for i in range(3)]


def daten(liste: list[Teil]) -> dict:
    """zug-modelle.json: Lage der Teile ab dem Sitzplatz (Blöcke; x links, y oben, z vorn)."""
    alle = [st for t in liste if not t.id.startswith("achse") for st in t.stuecke]
    lo, hi = mb.grenzen(alle)
    return {
        "sitz_ueber_schiene": r4(SITZ_Y / 16),
        "vorn": r4((hi[2] - S[2]) / 16),
        "hinten": r4((lo[2] - S[2]) / 16),
        "teile": [{"modell": f"{NS}:zug/{t.id}", "versatz": _bloecke(tuple(t.o[i] + 8 for i in range(3)))}
                  for t in liste if not t.id.startswith("achse")],
        "achsen": [{"modell": f"{NS}:zug/{a.id}", "versatz": _bloecke(a.mitte), "radius": r4(a.radius / 16)}
                   for a in ACHSEN],
        "schornstein": _bloecke((8.0, 35.5, lok_z(28))),
        "zylinder": [_bloecke((0.75, 10.0, lok_z(24))), _bloecke((15.25, 10.0, lok_z(24)))],
        "fahrt": FAHRT,
    }


# ---- Java ------------------------------------------------------------------------------------------
def _umziehen(modell: dict) -> dict:
    """Die Stoffe des Zugs liegen in textures/item/zug/ statt bei den Möbeln."""
    modell["textures"] = {k: v.replace(f"{NS}:item/moebel/", f"{NS}:item/zug/") for k, v in modell["textures"].items()}
    return modell


def write_java(assets: Path, liste: list[Teil]):
    tex_dir = assets / NS / "textures" / "item" / "zug"
    mod_dir = assets / NS / "models" / "zug"
    def_dir = assets / NS / "items" / "zug"
    for d in (tex_dir, mod_dir, def_dir):
        leeren(d)
    benutzt = set()
    for t in liste:
        modell = _umziehen(mb.java_modell(t.modell, t.stuecke, True, tuple(-v for v in t.o)))
        schreibe_json(mod_dir / f"{t.id}.json", modell, kompakt=True)
        benutzt |= {v.rsplit("/", 1)[1] for v in modell["textures"].values()}
        schreibe_json(def_dir / f"{t.id}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:zug/{t.id}"}})
    for s in sorted(benutzt):
        Image.fromarray(mb.STOFFE[s].bild, "RGBA").save(tex_dir / f"{s}.png")


# ---- Vorschau --------------------------------------------------------------------------------------
def _verschoben(teile_: list[Stueck], d: tuple[float, float, float]) -> list[Stueck]:
    return [replace(st, a=tuple(st.a[i] + d[i] for i in range(3)), b=tuple(st.b[i] + d[i] for i in range(3)))
            for st in teile_]


def ganzer_zug(liste: list[Teil]) -> list[Stueck]:
    """Alle Teile an ihrem Platz im Zug, die Achsen an jeder Radstelle."""
    nach_id = {t.id: t for t in liste}
    out = []
    for t in liste:
        if not t.id.startswith("achse"):
            out += t.stuecke
    for a in ACHSEN:
        out += _verschoben(nach_id[a.id].stuecke, tuple(a.mitte[i] - 8 for i in range(3)))
    return out


def _zugeschnitten(bild: Image.Image) -> Image.Image:
    box = bild.getbbox()
    return bild.crop(box) if box else bild


def vorschau(liste: list[Teil], out: Path):
    from PIL import ImageFont
    from .schrift import FONT_FILE
    kopf = ImageFont.truetype(str(FONT_FILE), 19)
    font = ImageFont.truetype(str(FONT_FILE), 14)
    alle = ganzer_zug(liste)
    nach_id = {t.id: t for t in liste}
    gross = _zugeschnitten(mb.zeichne(alle, 980, winkel_y=-62.0, winkel_x=18.0, fein=3, rand=0.02))
    hinten = _zugeschnitten(mb.zeichne(alle, 560, winkel_y=118.0, winkel_x=22.0, fein=3, rand=0.02))
    seite = _zugeschnitten(mb.zeichne(alle, 560, winkel_y=-90.0, winkel_x=0.0, fein=3, rand=0.02))
    raeder = [_zugeschnitten(mb.zeichne(nach_id[t].stuecke, 120, winkel_y=-90.0, winkel_x=0.0, fein=4))
              for t in ("achse_lok", "achse_wagen")]
    breite = 20 + gross.width + 30 + max(hinten.width, seite.width) + 20
    hoehe = max(56 + gross.height, 56 + hinten.height + 30 + seite.height + 30 + 140) + 20
    img = Image.new("RGBA", (breite, hoehe), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    d.text((16, 14), "Der kleine Dampfzug, der an den Bahnhöfen einfährt", font=kopf, fill=(122, 82, 54, 255))
    img.alpha_composite(gross, (20, 56))
    x2 = 20 + gross.width + 30
    img.alpha_composite(hinten, (x2, 56))
    y = 56 + hinten.height + 30
    img.alpha_composite(seite, (x2, y))
    y += seite.height + 30
    for n, (bild, name) in enumerate(zip(raeder, ("Lok-Rad", "Wagenrad"))):
        x = x2 + n * 150
        img.alpha_composite(bild, (x + (120 - bild.width) // 2, y))
        w = d.textlength(name, font=font)
        d.text((x + (120 - w) / 2, y + 120), name, font=font, fill=(90, 62, 40, 255))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


# ---- Ablauf ----------------------------------------------------------------------------------------
def build(assets: Path) -> list[Teil]:
    """Wird von tools.pack.build aufgerufen (nach den Möbeln, deren Hölzer der Wagen mitbenutzt)."""
    liste = teile()
    fehler = pruefen(liste)
    if fehler:
        raise SystemExit("Zug fehlerhaft:\n  " + "\n  ".join(fehler))
    write_java(assets, liste)
    schreibe_json(RES / "zug-modelle.json", daten(liste))
    vorschau(liste, ROOT / "docs" / "bilder" / "zug.png")
    return liste


def main():
    liste = teile()
    fehler = pruefen(liste)
    for f in fehler:
        print("  " + f)
    vorschau(liste, ROOT / "docs" / "bilder" / "zug.png")
    n = sum(len(t.stuecke) for t in liste)
    print(f"{len(liste)} Teile, {n} Quader, Vorschau: docs/bilder/zug.png")


if __name__ == "__main__":
    main()
