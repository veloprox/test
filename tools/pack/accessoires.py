"""Accessoires für den Kopf aus Sashas Atelier: Hüte, Mützen, Brillen, Ohrenreifen und ein Blumenkranz.

Gebaut wie die Möbel (tools/pack/moebel.py): Quader in Pixeln mit eigenen Stoffen, alles prozedural.

    python -m tools.pack.accessoires        # nur Vorschau (docs/bilder/accessoires.png)

Koordinaten: der Raum eines Item-Modells, wenn es auf dem Kopf sitzt (Anzeige „head“ ohne Verschiebung).
Der Kopf eines Spielers liegt dann bei 1,6 bis 14,4 Pixeln (12,8 Pixel breit, Mitte 8/8/8), die zweite
Hautebene reicht bis 0,8 und 15,2. Vorne (das Gesicht) ist Norden, also kleines z; die Augen liegen etwa
bei y = 6,4 bis 8,0. Hüte sitzen deshalb ab y ≈ 14,5, Brillen vor dem Gesicht bei z < 0,8.

Erzeugt werden:
    Java:    models/accessoire/<id>_kopf.json (auf dem Kopf), <id>_inv.json (Inventar, Hand, Rahmen),
             items/accessoire/<id>.json (wählt je nach Anzeige), textures/item/accessoire/<stoff>.png
    Bedrock: attachables/pfotenhain/accessoire_<id>.json, models/entity/pfotenhain/accessoire_<id>.geo.json,
             animations/pfotenhain/accessoire_<id>.animation.json, textures/pfotenhain/accessoire/<id>.png
             und ein Symbol fürs Inventar (über items.write_bedrock)
    Geyser:  Einträge für pfotenhain_items.json mit minecraft:equippable (Kopf), damit Bedrock-Spieler
             das Accessoire aufsetzen können. Aufbau der Attachables wie bei java2bedrock.sh
             (https://github.com/Kas-tle/java2bedrock.sh), Zuordnung nach
             https://geysermc.org/wiki/geyser/custom-items (Format 2, components).
"""
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageDraw

from . import moebel as mb
from .moebel import (Moebel, Stueck, c, dunkel, flaeche, gewebe, hell, kreis, kugel, leer, male, NS, rauschen,
                     r4, ring, ROOT, RES, scheibe, schreibe_json, leeren, stoff)

ACCESSOIRES: dict[str, Moebel] = {}
KOPF_ANZEIGE = {"head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}


def accessoire(aid: str):
    """Dekorator: registriert ein Accessoire (kein Möbel, nur dieselben Bausteine)."""
    def reg(fn):
        m = Moebel(aid, "klein")
        fn(m)
        ACCESSOIRES[aid] = m
        return fn
    return reg


# ---- Stoffe ------------------------------------------------------------------------------------
@stoff("stroh")
def _():
    """Strohgeflecht: Bänder im Wechsel, mit dunklen Fugen."""
    hell_, mittel, fuge = c("#efd48e"), c("#dcbb6c"), c("#b8924a")
    def f(x, y):
        xi, yi = int(x), int(y)
        if yi % 4 == 3:
            return fuge
        band = (xi // 2 + yi // 4) % 2
        return hell_ if band else mittel
    return male(16, f)


def _strick(basis: str) -> np.ndarray:
    """Strickmaschen: kleine V-Formen in Spalten zu zwei Pixeln."""
    b = c(basis)
    d, h = dunkel(b, 0.18), hell(b, 0.12)
    def f(x, y):
        xi, yi = int(x), int(y)
        links = xi % 2 == 0
        return h if (yi + (0 if links else 1)) % 2 == 0 else (d if yi % 4 == 3 else b)
    return male(16, f)


@stoff("strick_rot")
def _():
    return _strick("#c84a3e")


@stoff("strick_creme")
def _():
    return _strick("#f1e2c2")


@stoff("bommel")
def _():
    return gewebe("#f6f2ea", "bommel", staerke=0.14)


@stoff("filz_schwarz")
def _():
    return flaeche("#34303a", "filz_schwarz", streu=0.4)


@stoff("filz_weinrot")
def _():
    return flaeche("#8f3049", "filz_weinrot", streu=0.4)


@stoff("hutband_rosa")
def _():
    img = flaeche("#ee93b0", "hutband_rosa", streu=0.25)
    img[::5, :] = c("#f7c2d3")
    return img


@stoff("hutband_rot")
def _():
    return flaeche("#c8463a", "hutband_rot", streu=0.3)


@stoff("oelzeug_gelb")
def _():
    img = flaeche("#f4c534", "oelzeug", streu=0.3)
    img[7, :] = c("#e0a92a")
    return img


@stoff("marine")
def _():
    return gewebe("#2f3f6e", "marine", staerke=0.06)


@stoff("lack_schwarz")
def _():
    img = flaeche("#23202a", "lack_schwarz", streu=0.2)
    img[2, 3:9] = c("#5a5662")
    return img


@stoff("bluete_weiss")
def _():
    return flaeche("#f7f4ec", "bluete_weiss", streu=0.25)


@stoff("bluete_lila")
def _():
    return flaeche("#b48ad8", "bluete_lila", streu=0.3)


@stoff("bluetenmitte")
def _():
    return flaeche("#f2c94a", "bluetenmitte", streu=0.3)


@stoff("brillenglas")
def _():
    """Fast ganz durchsichtig, nur ein Glanzlicht: Die Augen bleiben sichtbar."""
    img = leer()
    for i in range(16):
        if i % 4 in (0, 1):
            img[i, (i + 3) % 16] = c("#ffffff", 255)
    return img


@stoff("herzglas")
def _():
    img = flaeche("#ff6fa8", "herzglas", streu=0.25)
    for i in range(0, 16, 4):
        img[i, i] = c("#ffd3e4")
    return img


@stoff("haarreif")
def _():
    return flaeche("#3b3340", "haarreif", streu=0.25)


@stoff("fell_grau")
def _():
    return gewebe("#8d8a95", "fell_grau", staerke=0.1)


@stoff("fell_fuchs")
def _():
    return gewebe("#e8843a", "fell_fuchs", staerke=0.1)


@stoff("fell_weiss")
def _():
    return gewebe("#f7f3ec", "fell_weiss", staerke=0.08)


@stoff("fell_dunkel")
def _():
    return gewebe("#4a3a34", "fell_dunkel", staerke=0.08)


@stoff("ohr_rosa")
def _():
    return flaeche("#f2a6b8", "ohr_rosa", streu=0.3)


def _vorschau_fell(gesicht: bool) -> np.ndarray:
    fell, auge, nase = c("#e9d2b4"), c("#3a2a30"), c("#c98b7a")
    def f(x, y):
        xi, yi = int(x), int(y)
        if gesicht and yi in (8, 9) and xi in (4, 5, 10, 11):
            return auge
        if gesicht and yi == 10 and xi in (7, 8):
            return nase
        return fell if (xi + 2 * yi) % 7 else dunkel(fell, 0.06)
    return male(16, f)


@stoff("vorschau_fell")
def _():
    """Nur für die Vorschau: ein schlichter Kopf, auf den die Accessoires gesetzt werden."""
    return _vorschau_fell(False)


@stoff("vorschau_gesicht")
def _():
    return _vorschau_fell(True)


# ---- Formen ------------------------------------------------------------------------------------
def stufen(m: Moebel, cx: float, schritte, z1: float, z2: float, stoff_name: str):
    """Ein Dreieck oder Bogen aus waagerechten Stufen: schritte = [(y1, y2, halbe Breite), …]."""
    for y1, y2, halb in schritte:
        m.q(cx - halb, y1, z1, cx + halb, y2, z2, stoff_name)


def pixelform(m: Moebel, zeilen_: list[str], x0: float, y_oben: float, p: float, z1: float, z2: float,
              stoff_name: str):
    """Eine flache Form aus einer Pixelkarte vor dem Gesicht ('X' = voll), Zeile für Zeile zusammengefasst."""
    for j, zeile in enumerate(zeilen_):
        i = 0
        while i < len(zeile):
            if zeile[i] != "X":
                i += 1
                continue
            k = i
            while k < len(zeile) and zeile[k] == "X":
                k += 1
            m.q(x0 + i * p, y_oben - (j + 1) * p, z1, x0 + k * p, y_oben - j * p, z2, stoff_name)
            i = k


def buegel(m: Moebel, stoff_name: str, y1: float, y2: float, innen_links: float, innen_rechts: float):
    """Brillenbügel: vom Rand der Gläser zur Seite und am Kopf entlang nach hinten bis zum Ohr."""
    m.q(-0.1, y1, 0.2, innen_links, y2, 0.55, stoff_name)          # Verbindung zum linken Glas
    m.q(innen_rechts, y1, 0.2, 16.1, y2, 0.55, stoff_name)        # … und zum rechten
    m.q(-0.1, y1, 0.55, 0.4, y2, 9.0, stoff_name)                 # Bügel links (außerhalb der Haut)
    m.q(15.6, y1, 0.55, 16.1, y2, 9.0, stoff_name)                # Bügel rechts


def band(m: Moebel, cx, cz, r, y1, y2, stoff_name, rz=None, dicke=0.4):
    """Ein Band um eine liegende Scheibe aus kreis(m, cx, cz, r, …): ringsum etwas dicker und mit Zeilen,
    deren Grenzen mitten in denen der Scheibe liegen. So liegt keine Seite des Bands genau auf einer Seite
    der Scheibe (das würde im Spiel flimmern)."""
    innen = mb.zeilen(cz, r, rz)
    rz = r if rz is None else rz
    mitten = [(z1 + z2) / 2 for z1, z2, _ in innen]
    grenzen_ = [cz - rz - dicke] + mitten + [cz + rz + dicke]
    for i in range(len(grenzen_) - 1):
        nachbarn = innen[max(i - 1, 0):i + 1]
        halb = max(h for _, _, h in nachbarn) + dicke
        m.q(cx - halb, y1, grenzen_[i], cx + halb, y2, grenzen_[i + 1], stoff_name)


def reif(m: Moebel):
    """Haarreif: über den Kopf und an beiden Seiten ein Stück hinunter."""
    H = "haarreif"
    m.q(0.4, 15.4, 6.8, 15.6, 16.0, 8.4, H)
    m.q(-0.1, 11.0, 6.8, 0.4, 16.0, 8.4, H).q(15.6, 11.0, 6.8, 16.1, 16.0, 8.4, H)


# ---- Hüte und Mützen -----------------------------------------------------------------------------
@accessoire("strohhut")
def _(m):
    kreis(m, 8, 8, 10.6, 14.6, 15.4, "stroh")                    # breite Krempe
    kreis(m, 8, 8, 6.6, 15.4, 19.0, "stroh")                     # Kopf des Huts
    kreis(m, 8, 8, 5.6, 19.0, 19.9, "stroh")
    band(m, 8, 8, 6.6, 15.45, 16.9, "hutband_rosa")              # Band
    m.q(-0.1, 15.6, 4.4, 1.7, 17.5, 7.6, "bluete_rosa")          # Blüte am Band (auf der Seite, die man
    m.q(-0.5, 16.2, 5.4, -0.1, 16.9, 6.6, "bluetenmitte")        # im Inventar sieht)


@accessoire("bommelmuetze")
def _(m):
    m.q(0.2, 11.2, 0.2, 15.8, 13.8, 15.8, "strick_creme")        # Umschlag
    m.q(0.5, 13.8, 0.5, 15.5, 17.6, 15.5, "strick_rot")
    m.q(1.6, 17.6, 1.6, 14.4, 18.8, 14.4, "strick_rot")          # rund nach oben
    m.q(3.4, 18.8, 3.4, 12.6, 19.6, 12.6, "strick_rot")
    kugel(m, 8, 21.7, 8, 2.6, "bommel")                          # Bommel


@accessoire("zylinder")
def _(m):
    kreis(m, 8, 8, 7.6, 14.8, 15.6, "filz_schwarz", rz=6.6)      # ovale Krempe
    kreis(m, 8, 8, 5.2, 15.6, 23.6, "filz_schwarz")
    band(m, 8, 8, 5.2, 15.65, 17.4, "hutband_rot")               # rotes Band


@accessoire("barett")
def _(m):
    W = "filz_weinrot"
    kreis(m, 7.2, 7.6, 7.6, 15.0, 16.4, W, rz=7.4)               # schräg aufgesetzt: steht zur Seite über
    kreis(m, 7.4, 7.6, 6.4, 16.4, 17.2, W, rz=6.2)
    m.q(-0.4, 13.8, 2.6, 0.6, 15.0, 12.6, W)                     # und fällt dort ein Stück herab
    m.q(7.0, 17.2, 7.2, 7.8, 18.2, 8.0, W)                       # Stiel


@accessoire("regenhut")
def _(m):
    G = "oelzeug_gelb"
    kreis(m, 8, 8.8, 10.0, 14.0, 14.8, G, rz=10.8)               # Krempe, hinten länger
    kreis(m, 8, 8, 7.4, 14.8, 18.6, G)
    kreis(m, 8, 8, 6.2, 18.6, 19.6, G)


@accessoire("kapitaensmuetze")
def _(m):
    m.q(0.4, 13.0, 0.4, 15.6, 15.6, 15.6, "marine")              # Band
    m.q(-0.4, 15.6, -0.2, 16.4, 17.6, 16.6, "weiss")             # weißer Deckel, leicht nach hinten
    m.q(3.0, 12.4, -2.8, 13.0, 13.2, 0.4, "lack_schwarz")        # Schirm
    m.q(6.8, 13.6, 0.1, 9.2, 15.2, 0.4, "gold")                  # Abzeichen


def bluete_vorn(m: Moebel, x: float, y: float, z: float, farbe: str, mitte: str):
    """Eine Blüte als kleines Kreuz, das nach Norden zeigt (vor dem Kranz)."""
    m.q(x - 1.3, y - 0.65, z - 0.6, x + 1.3, y + 0.65, z, farbe).q(x - 0.65, y - 1.3, z - 0.6, x + 0.65, y + 1.3, z, farbe)
    m.q(x - 0.45, y - 0.45, z - 0.85, x + 0.45, y + 0.45, z - 0.6, mitte)


def bluete_seite(m: Moebel, x: float, y: float, z: float, farbe: str, mitte: str, richtung: int):
    """Wie bluete_vorn, aber an einer Seite des Kranzes (richtung -1 = Westen, +1 = Osten)."""
    x1, x2 = (x - 0.6, x) if richtung < 0 else (x, x + 0.6)
    m.q(x1, y - 0.65, z - 1.3, x2, y + 0.65, z + 1.3, farbe).q(x1, y - 1.3, z - 0.65, x2, y + 1.3, z + 0.65, farbe)
    k1, k2 = (x1 - 0.25, x1) if richtung < 0 else (x2, x2 + 0.25)
    m.q(k1, y - 0.45, z - 0.45, k2, y + 0.45, z + 0.45, mitte)


@accessoire("blumenkranz")
def _(m):
    B = "blatt"
    y1, y2 = 13.4, 15.0                                           # ein Kranz aus Blättern ums Haar
    m.q(0.4, y1, 0.4, 15.6, y2, 1.4, B).q(0.4, y1, 14.6, 15.6, y2, 15.6, B)
    m.q(0.4, y1, 1.4, 1.4, y2, 14.6, B).q(14.6, y1, 1.4, 15.6, y2, 14.6, B)
    bluete_vorn(m, 3.4, 14.3, 0.4, "bluete_rosa", "bluetenmitte")
    bluete_vorn(m, 8.0, 14.6, 0.4, "bluete_weiss", "bluetenmitte")
    bluete_vorn(m, 12.6, 14.3, 0.4, "bluete_lila", "bluete_weiss")
    for z, farbe in ((5.0, "tulpe_gelb"), (10.6, "bluete_rosa")):
        bluete_seite(m, 0.4, 14.3, z, farbe, "bluete_weiss" if farbe == "tulpe_gelb" else "bluetenmitte", -1)
        bluete_seite(m, 15.6, 14.3, z, farbe, "bluete_weiss" if farbe == "tulpe_gelb" else "bluetenmitte", 1)
    m.q(4.2, 13.6, 15.6, 6.6, 14.8, 16.2, "bluete_lila").q(9.4, 13.6, 15.6, 11.8, 14.8, 16.2, "bluete_weiss")


# ---- Brillen ------------------------------------------------------------------------------------
@accessoire("rundbrille")
def _(m):
    F = "messing"
    for cx in (4.6, 11.4):
        ring(m, cx, 7.6, 2.5, 1.8, 0.2, 0.55, lambda x, y: F, schritt=0.5)
        scheibe(m, cx, 7.6, 1.8, 0.3, 0.4, "brillenglas")
    m.q(7.0, 8.0, 0.25, 9.0, 8.5, 0.5, F)                        # Steg
    buegel(m, F, 8.0, 8.5, 2.3, 13.7)


@accessoire("herzbrille")
def _(m):
    herz = [".X.X.", "XXXXX", "XXXXX", ".XXX.", "..X.."]
    for cx in (4.6, 11.4):
        pixelform(m, herz, cx - 2.25, 9.9, 0.9, 0.2, 0.55, "herzglas")
    m.q(6.85, 8.4, 0.25, 9.15, 8.9, 0.5, "weiss")                # Steg
    buegel(m, "weiss", 8.4, 8.9, 2.35, 13.65)


# ---- Ohrenreifen --------------------------------------------------------------------------------
@accessoire("katzenohren")
def _(m):
    reif(m)
    for cx in (3.6, 12.4):
        stufen(m, cx, [(16.0, 17.2, 2.4), (17.2, 18.4, 1.8), (18.4, 19.6, 1.2), (19.6, 20.6, 0.6)], 7.0, 8.2,
               "fell_grau")
        stufen(m, cx, [(16.0, 17.4, 1.2), (17.4, 18.6, 0.6)], 6.8, 7.0, "ohr_rosa")


@accessoire("fuchsohren")
def _(m):
    reif(m)
    for cx in (3.4, 12.6):
        stufen(m, cx, [(16.0, 17.4, 2.8), (17.4, 18.8, 2.2), (18.8, 20.2, 1.5), (20.2, 21.4, 0.9)], 7.0, 8.2,
               "fell_fuchs")
        stufen(m, cx, [(21.4, 22.3, 0.45)], 7.0, 8.2, "fell_dunkel")      # dunkle Spitze
        stufen(m, cx, [(16.0, 17.6, 1.6), (17.6, 19.0, 0.9)], 6.8, 7.0, "fell_weiss")


@accessoire("hasenohren")
def _(m):
    reif(m)
    W, R = "fell_weiss", "ohr_rosa"
    m.q(3.8, 16.0, 7.0, 6.6, 24.0, 8.2, W).q(4.3, 24.0, 7.0, 6.1, 24.8, 8.2, W)    # links: steht
    m.q(4.5, 16.6, 6.8, 5.9, 23.2, 7.0, R)
    m.q(9.4, 16.0, 7.0, 12.2, 21.2, 8.2, W)                                        # rechts: knickt nach vorn
    m.q(9.4, 20.0, 2.6, 12.2, 21.2, 7.0, W).q(9.9, 20.2, 1.8, 11.7, 21.0, 2.6, W)
    m.q(10.1, 16.6, 6.8, 11.5, 20.0, 7.0, R)


# ---- Ausgabe ------------------------------------------------------------------------------------
@dataclass
class Ergebnis:
    daten: dict[str, list[Stueck]]
    symbole: dict[str, Image.Image]
    geyser_items: list[dict]


def katalog() -> dict:
    """Namen und Texte aus items.yml (Abschnitt accessoires)."""
    y = yaml.safe_load((RES / "items.yml").read_text("utf-8"))
    return y.get("accessoires") or {}


def pruefen(kat: dict) -> dict[str, list[Stueck]]:
    fehlt = sorted(set(kat) - set(ACCESSOIRES))
    zuviel = sorted(set(ACCESSOIRES) - set(kat))
    if fehlt or zuviel:
        raise SystemExit(f"Accessoires: ohne Modell {fehlt}, ohne Eintrag in items.yml {zuviel}")
    daten, fehler = {}, []
    for aid in sorted(ACCESSOIRES):
        teile = mb.stuecke(ACCESSOIRES[aid])
        fehler += [f"{aid}: {f}" for f in mb.flackern(teile)]
        daten[aid] = teile
    if fehler:
        raise SystemExit("Accessoires fehlerhaft:\n  " + "\n  ".join(fehler))
    return daten


def _umziehen(modell: dict) -> dict:
    """Die Stoffe der Accessoires liegen in textures/item/accessoire/ statt bei den Möbeln."""
    modell["textures"] = {k: v.replace(f"{NS}:item/moebel/", f"{NS}:item/accessoire/")
                          for k, v in modell["textures"].items()}
    return modell


def inventar_anzeige(lo, hi) -> dict:
    """Wie bei den Möbeln, nur um 180° gedreht: Das Gesicht eines Accessoires zeigt nach Norden."""
    d = mb.anzeige(lo, hi)
    for k in ("gui", "thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand",
              "firstperson_lefthand"):
        d[k]["rotation"][1] = (d[k]["rotation"][1] + 180) % 360
    d["head"] = KOPF_ANZEIGE["head"]
    return d


def write_java(assets: Path, daten: dict[str, list[Stueck]]):
    tex_dir = assets / NS / "textures" / "item" / "accessoire"
    mod_dir = assets / NS / "models" / "accessoire"
    def_dir = assets / NS / "items" / "accessoire"
    for d in (tex_dir, mod_dir, def_dir):
        leeren(d)
    benutzt = set()
    for aid, teile in daten.items():
        m = ACCESSOIRES[aid]
        lo, hi = mb.grenzen(teile)
        mitte = [(lo[i] + hi[i]) / 2 for i in range(3)]
        versatz = tuple(8 - mitte[i] for i in range(3))
        kopf = _umziehen(mb.java_modell(m, teile, True, (0, 0, 0), KOPF_ANZEIGE))
        inv = _umziehen(mb.java_modell(m, teile, True, versatz, inventar_anzeige(lo, hi)))
        schreibe_json(mod_dir / f"{aid}_kopf.json", kopf, kompakt=True)
        schreibe_json(mod_dir / f"{aid}_inv.json", inv, kompakt=True)
        benutzt |= {t.rsplit("/", 1)[1] for k, t in kopf["textures"].items()}
        schreibe_json(def_dir / f"{aid}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "head", "model": {"type": "minecraft:model", "model": f"{NS}:accessoire/{aid}_kopf"}}],
            "fallback": {"type": "minecraft:model", "model": f"{NS}:accessoire/{aid}_inv"}}})
    for s in sorted(benutzt):
        Image.fromarray(mb.STOFFE[s].bild, "RGBA").save(tex_dir / f"{s}.png")


def bedrock_id(aid: str) -> str:
    return f"{NS}:accessoire_{aid}"


def _geo(aid: str, teile: list[Stueck]) -> tuple[dict, "mb.Atlas"]:
    """Geometrie wie bei java2bedrock: ein Knochen am Kopf (bzw. an der Hand), darunter drei zum Drehen."""
    m = ACCESSOIRES[aid]
    flaechen = mb.bedrock_flaechen(m, teile, 0)
    atlas = mb.packe([(f[4], f[7]) for f in flaechen])
    wuerfel: dict[tuple, dict] = {}
    for _zelle, a, b, seite, s, uv, groesse, gedreht in flaechen:
        w = wuerfel.setdefault((a, b), {"origin": [r4(8 - b[0]), r4(a[1]), r4(a[2] - 8)],
                                        "size": [r4(b[0] - a[0]), r4(b[1] - a[1]), r4(b[2] - a[2])], "uv": {}})
        ax, ay = atlas.platz[(s, gedreht)]
        w["uv"][seite] = {"uv": [r4(ax + uv[0]), r4(ay + uv[1])], "uv_size": [r4(groesse[0]), r4(groesse[1])]}
    knochen = [
        {"name": "pfotenhain", "binding": "c.item_slot == 'head' ? 'head' : q.item_slot_to_bone_name(c.item_slot)",
         "pivot": [0, 8, 0]},
        {"name": "pfotenhain_x", "parent": "pfotenhain", "pivot": [0, 8, 0]},
        {"name": "pfotenhain_y", "parent": "pfotenhain_x", "pivot": [0, 8, 0]},
        {"name": "pfotenhain_z", "parent": "pfotenhain_y", "pivot": [0, 8, 0], "cubes": list(wuerfel.values())},
    ]
    geo = {"format_version": "1.16.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{NS}.accessoire.{aid}", "texture_width": atlas.breite,
                        "texture_height": atlas.hoehe, "visible_bounds_width": 4, "visible_bounds_height": 4.5,
                        "visible_bounds_offset": [0, 0.75, 0]},
        "bones": knochen}]}
    return geo, atlas


def _animationen(aid: str, lo, hi) -> dict:
    """Kopf: Modellmitte auf die Kopfmitte, Maßstab 0,625 wie in Java. Hand: mittig wie im Inventar."""
    d = inventar_anzeige(lo, hi)
    mitte = [(lo[i] + hi[i]) / 2 for i in range(3)]
    zur_mitte = [r4(mitte[0] - 8), r4(8 - mitte[1]), r4(8 - mitte[2])]
    def hand(t: dict, erste: bool, links: bool) -> dict:
        rx, ry, rz = t["rotation"]
        tx, ty, tz = t["translation"]
        pos = [tx if links else -tx, ty, -tz if erste else tz]
        grund = {"rotation": [90, 60, -40], "position": [4, 10, 4], "scale": 1.5} if erste else \
            {"rotation": [90, 0, 0], "position": [0, 13, -3]}
        return {"loop": True, "bones": {
            "pfotenhain": grund,
            "pfotenhain_x": {"rotation": [-rx, 0, 0], "position": pos, "scale": t["scale"]},
            "pfotenhain_y": {"rotation": [0, -ry, 0]},
            "pfotenhain_z": {"rotation": [0, 0, rz], "position": zur_mitte},
        }}
    pre = f"animation.{NS}.accessoire.{aid}"
    return {"format_version": "1.8.0", "animations": {
        f"{pre}.kopf": {"loop": True, "bones": {"pfotenhain": {"position": [0, 19.9, 0]},
                                                "pfotenhain_x": {"scale": 0.625}}},
        f"{pre}.hand_rechts": hand(d["thirdperson_righthand"], False, False),
        f"{pre}.hand_links": hand(d["thirdperson_lefthand"], False, True),
        f"{pre}.hand_rechts_ich": hand(d["firstperson_righthand"], True, False),
        f"{pre}.hand_links_ich": hand(d["firstperson_lefthand"], True, True),
    }}


AUS = {"format_version": "1.8.0", "animations": {f"animation.{NS}.accessoire.aus": {
    "loop": True, "override_previous_animation": True, "bones": {"pfotenhain": {"scale": 0}}}}}


def _attachable(aid: str) -> dict:
    pre = f"animation.{NS}.accessoire.{aid}"
    return {"format_version": "1.10.0", "minecraft:attachable": {"description": {
        "identifier": bedrock_id(aid),
        "materials": {"default": "entity_alphatest_one_sided", "enchanted": "entity_alphatest_one_sided"},
        "textures": {"default": f"textures/{NS}/accessoire/{aid}", "enchanted": "textures/misc/enchanted_item_glint"},
        "geometry": {"default": f"geometry.{NS}.accessoire.{aid}"},
        "scripts": {
            "pre_animation": ["v.main_hand = c.item_slot == 'main_hand';", "v.off_hand = c.item_slot == 'off_hand';",
                              "v.head = c.item_slot == 'head';"],
            "animate": [{"hand_rechts": "v.main_hand && !c.is_first_person"},
                        {"hand_links": "v.off_hand && !c.is_first_person"},
                        {"kopf": "v.head && !c.is_first_person"},
                        {"hand_rechts_ich": "v.main_hand && c.is_first_person"},
                        {"hand_links_ich": "v.off_hand && c.is_first_person"},
                        {"kopf_ich": "v.head && c.is_first_person"}]},
        "animations": {"hand_rechts": f"{pre}.hand_rechts", "hand_links": f"{pre}.hand_links", "kopf": f"{pre}.kopf",
                       "hand_rechts_ich": f"{pre}.hand_rechts_ich", "hand_links_ich": f"{pre}.hand_links_ich",
                       "kopf_ich": f"animation.{NS}.accessoire.aus"},
        "render_controllers": ["controller.render.item_default"]}}}


def write_bedrock(out: Path, daten: dict[str, list[Stueck]]):
    ordner = {"att": out / "attachables" / NS, "geo": out / "models" / "entity" / NS,
              "ani": out / "animations" / NS, "tex": out / "textures" / NS / "accessoire"}
    for d in ordner.values():
        leeren(d)
    schreibe_json(ordner["ani"] / "accessoire_aus.animation.json", AUS)
    for aid, teile in daten.items():
        geo, atlas = _geo(aid, teile)
        lo, hi = mb.grenzen(teile)
        schreibe_json(ordner["geo"] / f"accessoire_{aid}.geo.json", geo, kompakt=True)
        schreibe_json(ordner["ani"] / f"accessoire_{aid}.animation.json", _animationen(aid, lo, hi))
        schreibe_json(ordner["att"] / f"accessoire_{aid}.json", _attachable(aid))
        atlas.bild(True).save(ordner["tex"] / f"{aid}.png")


def selbstpruefung(daten: dict[str, list[Stueck]], groesse=96) -> list[str]:
    """Zeichnet die Bedrock-Geometrie aus vier Richtungen und vergleicht sie mit dem Java-Modell."""
    probleme = []
    for aid, teile in daten.items():
        geo, atlas = _geo(aid, teile)
        bild = np.asarray(atlas.bild(True))
        flaechen, lo, hi = [], [1e9] * 3, [-1e9] * 3
        for knochen in geo["minecraft:geometry"][0]["bones"]:
            for w in knochen.get("cubes", []):
                (ox, oy, oz), (sx, sy, sz) = w["origin"], w["size"]
                a, b = (8 - ox - sx, oy, oz + 8), (8 - ox, oy + sy, oz + 8 + sz)
                for k in range(3):
                    lo[k], hi[k] = min(lo[k], a[k]), max(hi[k], b[k])
                for seite, f in w["uv"].items():
                    (u, v), (du, dv) = f["uv"], f["uv_size"]
                    if seite in ("up", "down"):               # Bedrock-Drehung um 180° wieder aufheben
                        u, v, du, dv = u + du, v + dv, -du, -dv
                    flaechen.append((seite, mb._ecken(a, b, seite), bild, (u, v, u + du, v + dv), False))
        lo_j, hi_j = mb.grenzen(teile)
        java = [f[:4] + (False,) for f in mb.flaechen_java(teile)]
        for winkel in (55, 145, 235, 325):
            bed = np.asarray(mb.zeichne_flaechen(flaechen, lo, hi, groesse, winkel_y=winkel, fein=1)).astype(int)
            ref = np.asarray(mb.zeichne_flaechen(java, lo_j, hi_j, groesse, winkel_y=winkel, fein=1)).astype(int)
            anders = (np.abs(bed - ref).max(axis=2) > 8).mean()
            if anders > 0.004:
                probleme.append(f"{aid} von {winkel}°: {anders:.1%} der Pixel weichen ab")
    return probleme


def geyser_items(kat: dict) -> list[dict]:
    """Einträge für pfotenhain_items.json (Format 2): aufsetzbar wie ein Helm, nicht stapelbar."""
    return [{"type": "definition", "model": f"{NS}:accessoire/{aid}", "bedrock_identifier": bedrock_id(aid),
             "display_name": kat[aid]["name"],
             "bedrock_options": {"icon": f"{NS}.accessoire_{aid}", "allow_offhand": True, "display_handheld": False},
             "components": {"minecraft:equippable": {"slot": "head"}, "minecraft:max_stack_size": 1}}
            for aid in sorted(ACCESSOIRES)]


def symbol(teile: list[Stueck]) -> Image.Image:
    """Bedrock-Symbol: von vorn-oben gezeichnet (das Gesicht zeigt nach Norden)."""
    img = mb.zeichne(teile, 64, winkel_y=135.0, rand=0.08)
    a = np.asarray(img)[:, :, 3].astype(float) / 255
    kontur = np.zeros_like(a)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        kontur = np.maximum(kontur, np.roll(np.roll(a, dx, axis=1), dy, axis=0))
    unter = np.zeros((64, 64, 4), dtype=np.uint8)
    unter[:, :, :3] = (42, 28, 34)
    unter[:, :, 3] = (np.clip(kontur - a, 0, 1) * 200).astype(np.uint8)
    out = Image.fromarray(unter, "RGBA")
    out.alpha_composite(img)
    return out


def mit_kopf(aid: str) -> list[Stueck]:
    """Für die Vorschau: das Accessoire auf einem schlichten Kopf."""
    m = Moebel(f"vorschau_{aid}", "klein")
    m.q(1.6, 1.6, 1.6, 14.4, 14.4, 14.4, "vorschau_fell", north="vorschau_gesicht")
    m.quader += ACCESSOIRES[aid].quader
    return mb.stuecke(m)


def vorschau(daten: dict[str, list[Stueck]], kat: dict, out: Path, zelle=170):
    from PIL import ImageFont
    from .schrift import FONT_FILE
    font = ImageFont.truetype(str(FONT_FILE), 14)
    kopf = ImageFont.truetype(str(FONT_FILE), 19)
    spalten = 6
    ids = sorted(daten, key=lambda k: list(kat).index(k))
    reihen = (len(ids) + spalten - 1) // spalten
    img = Image.new("RGBA", (spalten * zelle + 24, 56 + reihen * (zelle + 30)), (253, 248, 236, 255))
    d = ImageDraw.Draw(img)
    d.text((16, 14), "Sashas Atelier: Accessoires für den Kopf", font=kopf, fill=(122, 82, 54, 255))
    for n, aid in enumerate(ids):
        x, y = 12 + (n % spalten) * zelle, 50 + (n // spalten) * (zelle + 30)
        d.rounded_rectangle((x + 5, y, x + zelle - 5, y + zelle + 24), radius=14, fill=(244, 234, 212, 255))
        bild = mb.zeichne(mit_kopf(aid), zelle - 22, winkel_y=145.0, winkel_x=22.0, fein=3)
        img.alpha_composite(bild, (x + 11, y + 4))
        name = kat[aid]["name"]
        w = d.textlength(name, font=font)
        d.text((x + (zelle - w) / 2, y + zelle - 6), name, font=font, fill=(90, 62, 40, 255))
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out)


def build(assets: Path) -> Ergebnis:
    """Wird von tools.pack.build aufgerufen, nach den Möbeln (gemeinsame Stoffe) und vor den Gegenständen."""
    kat = katalog()
    daten = pruefen(kat)
    probleme = selbstpruefung(daten)
    if probleme:
        raise SystemExit("Accessoires: Bedrock weicht von Java ab:\n  " + "\n  ".join(probleme))
    write_java(assets, daten)
    symbole = {f"accessoire_{aid}": symbol(teile) for aid, teile in daten.items()}
    vorschau(daten, kat, ROOT / "docs" / "bilder" / "accessoires.png")
    return Ergebnis(daten, symbole, geyser_items(kat))


def main():
    kat = katalog()
    daten = pruefen(kat)
    vorschau(daten, kat, ROOT / "docs" / "bilder" / "accessoires.png")
    print(f"{len(daten)} Accessoires, Vorschau: docs/bilder/accessoires.png")


if __name__ == "__main__":
    main()
