"""Knöpfe und Symbole der Menüs: flache, weiche Bilder ohne Umriss (alles selbst gezeichnet).

Ein Gegenstand ist im Menü 16 GUI-Pixel groß, y zeigt nach unten. Die Bilder haben vier Texel je Pixel und
passen damit zu Tafel, Feldern und Schrift. Gegenstände, die man wirklich besitzt, bleiben Pixelbilder wie
in Minecraft (tools/pack/items.py).
"""
from __future__ import annotations

import math

from PIL import Image, ImageDraw, ImageFont

from .formen import Blatt, ellipse_punkte, kurve, oder, ohne, stern, und
from .schrift import FONT_FILE

GROSS = 16

# ---- Farben: jeweils Fläche, Licht und Schatten --------------------------------------------------
GRUEN, GRUEN_H, GRUEN_D = (116, 184, 96), (150, 206, 120), (82, 148, 74)
ROT, ROT_H, ROT_D = (232, 104, 88), (246, 150, 130), (194, 72, 62)
HONIG, HONIG_H, HONIG_D = (240, 176, 82), (252, 208, 128), (206, 136, 54)
BLAU, BLAU_H, BLAU_D = (98, 158, 218), (152, 198, 238), (68, 120, 184)
GRAU = (156, 162, 186)
TUERKIS, TUERKIS_D = (86, 170, 162), (58, 132, 128)
HOLZ, HOLZ_H, HOLZ_D = (178, 122, 78), (204, 152, 104), (138, 90, 56)
SACK, SACK_H, SACK_D = (226, 180, 116), (240, 204, 148), (194, 142, 82)
PAPIER, PAPIER_D, STRICH = (255, 253, 246), (214, 190, 158), (196, 172, 144)
WAND, GLAS = (252, 236, 204), (168, 212, 238)
STEIN, STEIN_H, STEIN_D = (184, 186, 200), (212, 214, 224), (150, 152, 170)
FRAGE = (182, 152, 116)
TAFEL, ROSA, ROSA_H = (66, 84, 78), (240, 142, 170), (250, 186, 204)
GOLD, WEISS = (248, 192, 64), (255, 255, 255)
NUSS, NUSS_H, HUT = (214, 146, 78), (238, 184, 120), (124, 82, 52)


def _dreh(punkte, winkel, m=(8, 8)):
    c, s = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))
    return [(m[0] + (x - m[0]) * c - (y - m[1]) * s, m[1] + (x - m[0]) * s + (y - m[1]) * c) for x, y in punkte]


def _kasten(x, y, b, h):
    return [(x, y), (x + b, y), (x + b, y + h), (x, y + h)]


# ---- Runde Knöpfe --------------------------------------------------------------------------------
def _scheibe(b: Blatt, farbe, tief):
    """Runder Knopf, unter dem ein dunklerer Streifen hervorschaut (wie bei Sprechblase und Tafel)."""
    b.farbe(b.ellipse(8, 8.7, 6.9, 6.7), tief)
    b.farbe(b.ellipse(8, 7.5, 6.9, 6.7), farbe)


def _ok(b: Blatt):
    _scheibe(b, GRUEN, GRUEN_D)
    b.farbe(b.linie([(5.0, 7.9), (7.2, 10.1), (11.2, 5.4)], 1.9), WEISS)


def _nein(b: Blatt):
    _scheibe(b, ROT, ROT_D)
    b.farbe(oder(b.linie([(5.6, 5.1), (10.4, 9.9)], 1.9), b.linie([(10.4, 5.1), (5.6, 9.9)], 1.9)), WEISS)


def _unbekannt(b: Blatt):
    """Ein Fragezeichen ohne Knopf darunter: Hier fehlt noch etwas, anklicken lässt es sich nicht."""
    m = b.leer()
    font = ImageFont.truetype(str(FONT_FILE), round(14 * b.k), layout_engine=ImageFont.Layout.BASIC)
    ImageDraw.Draw(m).text((8 * b.k, 8.2 * b.k), "?", font=font, fill=255, anchor="mm")
    b.farbe(m, FRAGE)


def _blaettern(b: Blatt, richtung):
    _scheibe(b, HONIG, HONIG_D)
    x = lambda v: 8 + v * richtung
    b.farbe(oder(b.linie([(x(-3.1), 7.5), (x(3.0), 7.5)], 1.8), b.linie([(x(.3), 4.7), (x(3.1), 7.5), (x(.3), 10.3)], 1.8)), WEISS)


# ---- Bilder --------------------------------------------------------------------------------------
def _eichel(b: Blatt, x: float, y: float, g: float, w: float = 0):
    """Eine Eichel, mittig auf (x, y), g Pixel hoch und um w Grad gedreht."""
    f = g / 10
    p = lambda punkte: b.flaeche(_dreh([(x + (px - 5) * f, y + (py - 5) * f) for px, py in punkte], w, (x, y)))
    nuss = p(kurve([(5, 4.0), (7.9, 4.3), (7.9, 6.2), (6.3, 8.6), (5, 9.4), (3.7, 8.6), (2.1, 6.2), (2.1, 4.3)]))
    b.farbe(nuss, NUSS)
    b.farbe(und(nuss, p(ellipse_punkte(3.7, 6.4, .7, 1.4, 10))), NUSS_H)
    hut = kurve([(5, 1.6), (7.7, 2.3), (8.8, 4.1), (7.6, 4.9), (5, 5.1), (2.4, 4.9), (1.2, 4.1), (2.3, 2.3)])
    b.farbe(oder(p(hut), b.linie(_dreh([(x, y - 2.9 * f), (x + .5 * f, y - 4.4 * f)], w, (x, y)), 1.0 * f)), HUT)


def _haufen(b: Blatt, eicheln):
    for x, y, g, w in eicheln:
        _eichel(b, x, y, g, w)


def _konto(b: Blatt):
    b.farbe(b.rund(1.6, 5.0, 12.8, 9.9, 2.0), BLAU_D)
    b.farbe(b.rund(1.6, 4.2, 12.8, 9.8, 2.0), BLAU)
    b.farbe(b.rund(1.0, 3.0, 14.0, 3.0, 1.5), BLAU_H)
    b.farbe(b.rund(4.8, 4.0, 6.4, 1.1, .55), BLAU_D)
    _eichel(b, 8, 9.9, 6.2)


def _spardose(b: Blatt, richtung: int):
    """Dieselbe Sparkasse mit einem Pfeil darüber: 1 hinein (nach unten), -1 heraus."""
    b.farbe(b.rund(1.9, 7.9, 12.2, 7.4, 1.8), BLAU_D)
    b.farbe(b.rund(1.9, 7.1, 12.2, 7.2, 1.8), BLAU)
    b.farbe(b.rund(1.3, 6.2, 13.4, 2.6, 1.3), BLAU_H)
    b.farbe(b.rund(5.0, 7.0, 6.0, 1.0, .5), BLAU_D)
    _eichel(b, 8, 11.6, 4.8)
    y = lambda v: 3.1 + v * richtung
    b.farbe(oder(b.linie([(8, y(-1.9)), (8, y(1.6))], 1.5), b.linie([(6.1, y(0)), (8, y(1.9)), (9.9, y(0))], 1.5)), GRUEN if richtung > 0 else ROT)


def _eichelbeutel(b: Blatt):
    zipfel = b.flaeche(kurve([(4.9, 1.9), (6.5, 1.3), (8, 2.0), (9.5, 1.3), (11.1, 1.9), (10.3, 4.4), (5.7, 4.4)]))
    b.farbe(zipfel, SACK_D)
    beutel = b.flaeche(kurve([(5.9, 4.6), (10.1, 4.6), (13.2, 8.0), (13.8, 11.8), (11.5, 14.5), (8, 14.9), (4.5, 14.5), (2.2, 11.8), (2.8, 8.0)]))
    b.farbe(beutel, SACK)
    b.farbe(und(beutel, b.ellipse(4.9, 9.2, 1.3, 2.7, 22)), SACK_H)
    b.farbe(b.linie([(5.8, 4.5), (10.2, 4.5)], 1.5), ROT_D)
    _eichel(b, 8.4, 10.3, 7.9)


def _haus(b: Blatt):
    b.farbe(b.rund(10.6, 2.3, 1.9, 4.6, .5), STEIN_D)
    b.farbe(b.rund(3.0, 6.3, 10.0, 8.3, 1.2), WAND)
    b.farbe(b.rund(6.6, 9.6, 2.8, 5.0, 1.2), HOLZ)
    b.farbe(b.ellipse(8.75, 12.3, .32, .32), GOLD)
    for x in (4.1, 10.2):
        b.farbe(b.rund(x, 9.3, 1.7, 1.9, .5), GLAS)
    b.farbe(b.vieleck([(2.4, 7.6), (8, 2.6), (13.6, 7.6)], .95), ROT_D)
    b.farbe(b.vieleck([(2.4, 6.9), (8, 1.9), (13.6, 6.9)], .95), ROT)


def _ortsschild(b: Blatt):
    for x in (3.4, 11.2):
        b.farbe(b.rund(x, 8.0, 1.5, 7.0, .6), STEIN_D)
    b.farbe(b.rund(1.0, 3.0, 14.0, 8.2, 1.7), HONIG_D)
    b.farbe(b.rund(1.0, 2.2, 14.0, 8.2, 1.7), HONIG)
    b.farbe(ohne(b.rund(1.8, 3.0, 12.4, 6.6, 1.1), b.rund(2.4, 3.6, 11.2, 5.4, .7)), PAPIER)
    b.farbe(oder(b.linie([(4.4, 5.3), (11.6, 5.3)], 1.0), b.linie([(5.8, 7.3), (10.2, 7.3)], .8)), HOLZ_D)


def _tor(b: Blatt, wie: str):
    """Stadttor aus Stein. offen: Blick auf die Wiese, freunde: Tür mit Herz, zu: Tür mit Schloss."""
    bogen = lambda x, y, br: oder(b.ellipse(8, y + br / 2, br / 2, br / 2), b.rund(x, y + br / 2, br, 15.0 - y - br / 2, .4))
    aussen, innen = bogen(1.4, 1.2, 13.2), bogen(3.9, 3.7, 8.2)
    b.farbe(aussen, STEIN)
    b.farbe(und(aussen, b.ellipse(5.2, 3.6, 2.6, 1.0, -34)), STEIN_H)
    if wie == "offen":
        b.verlauf(innen, (150, 204, 240), (222, 240, 246), 4, 10.5)
        b.farbe(und(innen, b.ellipse(8, 15.4, 7.5, 5.0)), GRUEN)
        b.farbe(und(innen, b.flaeche([(7.4, 10.4), (8.6, 10.4), (10.6, 15.2), (5.4, 15.2)])), SACK_H)
    else:
        b.farbe(innen, HOLZ)
        for x in (5.95, 8.0, 10.05):
            b.farbe(und(innen, b.linie([(x, 3.5), (x, 15.2)], .45)), HOLZ_D)
        if wie == "freunde":
            b.farbe(b.flaeche(kurve([(8, 12.3), (5.4, 9.7), (5.3, 7.9), (6.5, 7.0), (8, 8.1), (9.5, 7.0), (10.7, 7.9), (10.6, 9.7)])), ROSA)
        else:
            b.farbe(ohne(b.ellipse(8, 8.5, 1.7, 1.9), b.ellipse(8, 8.5, .9, 1.1)), STEIN_H)
            b.farbe(b.rund(5.8, 8.7, 4.4, 3.7, .9), GOLD)
            b.farbe(b.ellipse(8, 10.4, .55, .75), HOLZ_D)
    for x in (.8, 12.6):
        b.farbe(b.rund(x, 13.7, 2.6, 1.6, .5), STEIN_D)


def _freunde(b: Blatt):
    # ein Hase und eine Katze, beide schauen nach vorn
    fell, fell_d, dunkel = (250, 240, 226), (222, 202, 180), (92, 62, 48)
    for x, w in ((9.1, -7), (12.5, 9)):
        b.farbe(b.ellipse(x, 4.6, 1.25, 3.5, w), fell)
        b.farbe(b.ellipse(x, 5.0, .6, 2.4, w), ROSA_H)
    b.farbe(b.ellipse(10.8, 10.0, 4.0, 3.7), fell_d)
    b.farbe(b.ellipse(10.8, 9.5, 4.0, 3.6), fell)
    b.farbe(oder(b.ellipse(10.4, 9.2, .5, .65), b.ellipse(13.0, 9.2, .5, .65)), dunkel)
    b.farbe(b.ellipse(11.7, 10.3, .55, .4), ROSA)
    for p in ([(1.4, 9.4), (1.5, 5.4), (4.6, 7.4)], [(8.4, 9.4), (8.3, 5.4), (5.2, 7.4)]):
        b.farbe(b.vieleck(p, .5), HONIG_D)
    b.farbe(b.ellipse(4.9, 11.4, 4.2, 3.7), HONIG_D)
    b.farbe(b.ellipse(4.9, 10.9, 4.2, 3.6), HONIG)
    b.farbe(b.ellipse(4.9, 12.5, 1.9, 1.4), PAPIER)
    b.farbe(oder(b.ellipse(3.2, 10.6, .5, .65), b.ellipse(6.6, 10.6, .5, .65)), dunkel)
    b.farbe(b.ellipse(4.9, 11.9, .55, .4), dunkel)


def _haustuer(b: Blatt):
    b.farbe(b.rund(1.9, 13.3, 12.2, 1.9, .7), STEIN_D)
    b.farbe(b.rund(3.0, 1.2, 10.0, 12.9, 1.4), PAPIER_D)
    b.farbe(b.rund(3.0, .8, 10.0, 12.7, 1.4), PAPIER)
    b.farbe(b.rund(4.1, 1.9, 7.8, 12.1, .8), TUERKIS)
    b.farbe(b.ellipse(8, 5.1, 1.9, 1.9), TUERKIS_D)
    b.farbe(b.ellipse(8, 5.1, 1.35, 1.35), (252, 226, 150))
    for x in (5.2, 8.6):
        b.farbe(b.rund(x, 8.5, 2.2, 4.2, .5), TUERKIS_D)
    b.farbe(b.ellipse(10.9, 8.1, .6, .6), GOLD)


def _papierkorb(b: Blatt):
    b.farbe(b.vieleck([(3.3, 5.0), (12.7, 5.0), (11.7, 15.0), (4.3, 15.0)], .9), STEIN_D)
    b.farbe(b.vieleck([(3.3, 5.0), (12.7, 5.0), (11.8, 14.2), (4.2, 14.2)], .9), STEIN)
    for x, d in ((5.7, .35), (8, 0), (10.3, -.35)):
        b.farbe(b.linie([(x, 7.4), (x + d, 12.3)], .9), STEIN_D)
    b.farbe(ohne(b.rund(5.9, 1.2, 4.2, 2.6, 1.0), b.rund(6.8, 2.1, 2.4, 2.4, .5)), STEIN_D)
    b.farbe(b.rund(2.2, 3.7, 11.6, 2.3, 1.1), STEIN_D)
    b.farbe(b.rund(2.2, 3.2, 11.6, 2.2, 1.1), STEIN_H)


def _museum(b: Blatt):
    b.farbe(b.rund(1.5, 12.7, 13.0, 2.2, .7), STEIN_D)
    b.farbe(b.rund(1.5, 12.0, 13.0, 2.0, .7), STEIN_H)
    b.farbe(b.rund(2.7, 6.0, 10.6, 6.4, .4), STEIN)
    for x in (3.2, 6.9, 10.6):
        b.farbe(b.rund(x, 6.2, 2.2, 6.2, .5), PAPIER)
    b.farbe(b.vieleck([(1.9, 6.6), (8, 2.3), (14.1, 6.6)], .8), TUERKIS_D)
    b.farbe(b.vieleck([(1.9, 5.9), (8, 1.6), (14.1, 5.9)], .8), TUERKIS)
    b.farbe(b.ellipse(8, 4.5, 1.0, 1.0), PAPIER)


def _lindengasse(b: Blatt):
    # Laden mit Markise, davor eine Linde
    b.farbe(b.rund(6.6, 5.6, 8.0, 9.0, 1.0), WAND)
    b.farbe(b.vieleck([(6.9, 5.6), (10.6, 2.4), (14.3, 5.6)], .8), BLAU)
    b.farbe(b.rund(7.9, 10.6, 2.4, 4.0, .9), HOLZ)
    b.farbe(b.rund(11.3, 10.2, 2.3, 2.4, .5), GLAS)
    markise = b.rund(6.2, 7.2, 8.8, 2.3, .5)
    for i in range(5):
        markise = oder(markise, b.ellipse(7.08 + 1.76 * i, 9.3, .88, .8))
    b.farbe(markise, PAPIER)
    for i in range(0, 5, 2):
        b.farbe(und(markise, b.rund(6.2 + 1.76 * i, 7, 1.76, 4, 0)), ROT)
    b.farbe(b.rund(3.4, 9.0, 1.6, 5.6, .6), HOLZ_D)
    krone = oder(oder(b.ellipse(4.2, 6.2, 3.4, 3.5), b.ellipse(2.8, 8.0, 2.2, 2.1)), b.ellipse(5.8, 8.1, 2.1, 2.0))
    b.farbe(krone, GRUEN)
    b.farbe(und(krone, b.ellipse(3.4, 5.0, 1.7, 1.3, -30)), GRUEN_H)


def _fahrkarte(b: Blatt):
    w = -14
    karte = b.vieleck(_dreh(_kasten(1.9, 4.9, 12.2, 6.2), w), .8)
    for x in (1.1, 14.9):
        karte = ohne(karte, b.flaeche(_dreh(ellipse_punkte(x, 8, 1.35, 1.35), w)))
    b.farbe(karte, HONIG)
    b.farbe(und(karte, b.flaeche(_dreh(_kasten(0, 9.9, 16, 4), w))), HONIG_D)
    for y in (5.2, 6.75, 8.3):
        b.farbe(b.linie(_dreh([(10.9, y), (10.9, y + .55)], w), .6), PAPIER)
    b.farbe(b.vieleck(_dreh(stern(6.2, 7.3, 1.75, .95), w), .35), PAPIER)


def _preisschild(b: Blatt):
    w = -32
    form = [(1.9, 8), (5.2, 4.3), (13.2, 4.3), (13.2, 11.7), (5.2, 11.7)]
    b.farbe(b.vieleck([(x, y + .9) for x, y in _dreh(form, w)], 1.1), HONIG_D)
    b.farbe(b.vieleck(_dreh(form, w), 1.1), HONIG)
    loch = b.flaeche(_dreh(ellipse_punkte(4.8, 8, 1.1, 1.1), w))
    b.farbe(loch, PAPIER)
    x, y = _dreh([(4.8, 8)], w)[0]
    b.farbe(b.linie(kurve([(x, y), (x - 1.6, y - 2.2), (x - .6, y - 4.6), (x - 2.0, y - 6.4)], 14, zu=False), .75), ROT)
    x, y = _dreh([(9.6, 8)], w)[0]
    _eichel(b, x, y, 6)


def _umschlag(b: Blatt, x=1.2, y=3.3, br=13.6, h=9.8):
    b.farbe(b.rund(x, y, br, h, 1.6), PAPIER_D)
    b.farbe(b.rund(x + .7, y + .7, br - 1.4, h - 1.4, 1.1), PAPIER)
    b.farbe(b.linie([(x + 1.4, y + 1.6), (x + br / 2, y + 5.9), (x + br - 1.4, y + 1.6)], .8), PAPIER_D)


def _brief(b: Blatt):
    _umschlag(b)
    b.farbe(b.ellipse(8, 8.8, 1.9, 1.9), ROT)
    b.farbe(b.ellipse(7.45, 8.2, .6, .45, -35), ROT_H)


def _brief_geschenk(b: Blatt):
    _umschlag(b, 1.0, 2.0, 12.4, 9.0)
    schleife = oder(b.ellipse(10.1, 7.2, 1.55, 1.05, 28), b.ellipse(12.9, 7.2, 1.55, 1.05, -28))
    b.farbe(schleife, GOLD)
    b.farbe(b.rund(8.0, 9.2, 7.0, 5.8, 1.0), BLAU)
    b.farbe(b.rund(7.4, 8.0, 8.2, 2.3, .8), BLAU_H)
    b.farbe(b.rund(10.7, 8.0, 1.6, 7.0, 0), GOLD)


def _bauplan(b: Blatt):
    w = -8
    blatt = b.vieleck(_dreh(_kasten(2.3, 3.0, 11.4, 9.8), w), .9)
    b.farbe(blatt, BLAU)
    haus = _dreh([(4.6, 11.0), (4.6, 7.5), (8, 4.7), (11.4, 7.5), (11.4, 11.0), (4.6, 11.0)], w)
    b.farbe(b.linie(haus, .75), WEISS)
    b.farbe(b.linie(_dreh([(7.2, 11.0), (7.2, 8.9), (8.8, 8.9), (8.8, 11.0)], w), .6), WEISS)
    _stift(b)


def _stift(b: Blatt):
    """Ein kurzer Bleistift unten rechts, die Spitze zeigt nach links unten."""
    b.farbe(b.linie([(9.7, 14.3), (14.2, 9.4)], 1.7), GOLD)
    b.farbe(b.linie([(13.5, 10.2), (14.3, 9.3)], 1.7), ROSA)
    b.farbe(b.vieleck([(8.6, 15.4), (9.0, 13.9), (10.1, 14.9)], .15), HOLZ_D)


def _charta(b: Blatt):
    b.farbe(b.rund(2.9, 2.6, 10.2, 11.0, .4), (255, 249, 230))
    for y in (5.6, 7.4, 9.2):
        b.farbe(b.linie([(5.2, y), (10.8 if y < 9 else 7.6, y)], .7), STRICH)
    for y in (1.3, 12.7):
        b.farbe(b.rund(1.8, y, 12.4, 2.3, 1.15), SACK_D)
        b.farbe(b.rund(1.8, y, 12.4, 1.6, .8), SACK_H)
    for x, d in ((9.9, -.5), (11.5, .5)):
        b.farbe(b.vieleck([(x, 11.6), (x + 1.0, 11.6), (x + 1.0 + d, 15.0), (x + d, 15.0)], .15), ROT_D)
    b.farbe(b.ellipse(11.2, 10.9, 2.3, 2.3), ROT)
    b.farbe(b.vieleck(stern(11.2, 11.0, 1.15, .62), .25), ROT_H)


def _stadtbericht(b: Blatt):
    b.farbe(b.rund(2.4, 2.4, 11.2, 12.4, 1.5), HOLZ)
    b.farbe(b.rund(3.6, 3.7, 8.8, 9.9, .8), PAPIER)
    b.farbe(oder(b.rund(5.5, 1.8, 5.0, 2.5, .8), b.ellipse(8, 1.9, 1.3, 1.2)), GRAU)
    b.farbe(b.vieleck(stern(8, 7.7, 2.35, 1.25), .5), GOLD)
    for x0, x1, y in ((5.2, 10.8, 11.0), (6.2, 9.8, 12.4)):
        b.farbe(b.linie([(x0, y), (x1, y)], .65), STRICH)


def _bauwerke(b: Blatt):
    # Springbrunnen
    for r in (-1, 1):
        b.farbe(b.linie(kurve([(8 + .5 * r, 4.2), (8 + 1.4 * r, 2.2), (8 + 3.4 * r, 2.0), (8 + 4.6 * r, 4.4), (8 + 4.9 * r, 10.6)], 14, zu=False), 1.25), BLAU_H)
    b.farbe(b.flaeche(kurve([(8, .9), (8.9, 2.6), (8.6, 4.8), (7.4, 4.8), (7.1, 2.6)])), BLAU_H)
    b.farbe(b.rund(7.0, 5.4, 2.0, 7.0, .5), STEIN)
    b.farbe(b.rund(5.2, 4.3, 5.6, 1.9, .95), STEIN_D)
    b.farbe(b.rund(5.2, 3.9, 5.6, 1.7, .85), STEIN_H)
    b.farbe(b.rund(1.2, 10.6, 13.6, 4.4, 2.0), STEIN_D)
    b.farbe(b.rund(1.2, 9.9, 13.6, 3.0, 1.5), STEIN_H)
    b.farbe(b.rund(2.5, 10.6, 11.0, 1.6, .8), BLAU)


def _buch(b: Blatt, deckel, ruecken):
    b.farbe(b.rund(2.6, 2.4, 11.2, 12.6, 1.3), ruecken)
    b.farbe(b.rund(4.4, 11.9, 9.0, 2.2, .8), PAPIER)
    b.farbe(b.rund(2.6, 1.4, 11.2, 11.4, 1.3), deckel)
    b.farbe(b.rund(2.6, 1.4, 1.7, 12.2, .8), ruecken)


def _katalog(b: Blatt):
    _buch(b, HONIG, HONIG_D)
    # Sessel auf dem Umschlag
    b.farbe(oder(b.linie([(7.1, 10.1), (6.9, 11.0)], .7), b.linie([(11.3, 10.1), (11.5, 11.0)], .7)), HOLZ_D)
    b.farbe(b.rund(6.6, 3.6, 5.2, 5.4, 1.6), TUERKIS)
    b.farbe(b.rund(7.0, 6.9, 4.4, 2.2, .7), (128, 200, 190))
    b.farbe(oder(b.rund(5.4, 6.2, 1.9, 4.1, .9), b.rund(11.1, 6.2, 1.9, 4.1, .9)), TUERKIS_D)
    b.farbe(b.rund(6.6, 8.8, 5.2, 1.6, .5), TUERKIS_D)


def _staffelei(b: Blatt):
    b.farbe(b.linie([(8, 1.3), (8, 14.0)], 1.1), HOLZ_D)
    for x in (3.6, 12.4):
        b.farbe(b.linie([(8 + (x - 8) * .2, 2.4), (x, 14.9)], 1.2), HOLZ)
    b.farbe(b.rund(2.0, 2.9, 12.0, 8.4, .9), PAPIER_D)
    bild = b.rund(2.7, 3.6, 10.6, 7.0, .5)
    b.verlauf(bild, (150, 204, 240), (214, 236, 246), 3.6, 9)
    b.farbe(und(bild, b.ellipse(10.7, 5.5, 1.1, 1.1)), GOLD)
    b.farbe(und(bild, b.ellipse(10.6, 12.2, 5.0, 4.0)), GRUEN_H)
    b.farbe(und(bild, b.ellipse(5.0, 12.4, 4.9, 4.0)), GRUEN)
    b.farbe(b.linie([(2.2, 11.6), (13.8, 11.6)], 1.2), HOLZ_H)


def _bluete(b: Blatt, x, y, r, farbe=PAPIER, mitte=GOLD):
    m = b.leer()
    for i in range(5):
        w = math.radians(-90 + 72 * i)
        m = oder(m, b.ellipse(x + r * .62 * math.cos(w), y + r * .62 * math.sin(w), r * .5, r * .5))
    b.farbe(m, farbe)
    b.farbe(b.ellipse(x, y, r * .36, r * .36), mitte)


def _muster(b: Blatt):
    b.farbe(b.rund(1.3, 1.5, 13.4, 13.4, 1.7), HOLZ_D)
    b.farbe(b.rund(1.3, 1.0, 13.4, 13.2, 1.7), HOLZ_H)
    stoff = b.rund(2.6, 2.3, 10.8, 10.6, .7)
    b.farbe(stoff, ROSA_H)
    for i in range(3):
        for j in range(3):
            if (i + j) % 2:
                b.farbe(und(stoff, b.rund(2.6 + 3.6 * i, 2.3 + 3.54 * j, 3.6, 3.54, 0)), ROSA)
    for x, y in ((4.4, 4.05), (11.6, 4.05), (8, 7.6), (4.4, 11.1), (11.6, 11.1)):
        _bluete(b, x, y, 1.45)


def _musterbuch(b: Blatt):
    _buch(b, TUERKIS, TUERKIS_D)
    for x, y, farbe in ((5.7, 3.1, ROSA), (9.5, 3.1, GOLD), (5.7, 7.1, BLAU_H), (9.5, 7.1, ROT)):
        b.farbe(b.rund(x, y, 3.1, 3.2, .8), farbe)
    _bluete(b, 7.25, 4.7, 1.05)
    b.farbe(oder(b.linie([(9.9, 4.2), (12.2, 4.2)], .5), b.linie([(9.9, 5.4), (12.2, 5.4)], .5)), PAPIER)
    for dx, dy in ((.9, .9), (2.2, .9), (1.55, 1.65), (.9, 2.4), (2.2, 2.4)):
        b.farbe(b.ellipse(5.7 + dx, 7.1 + dy, .3, .3), PAPIER)
    b.farbe(b.vieleck(stern(11.05, 8.75, .95, .5), .15), PAPIER)


def _melden(b: Blatt):
    b.farbe(b.linie([(3.7, 2.2), (3.7, 14.7)], 1.4), HOLZ)
    fahne = b.flaeche(kurve([(4.3, 2.8), (7.0, 2.0), (10.0, 3.2), (13.9, 2.5)], 14, zu=False)
                      + kurve([(13.9, 2.5), (12.7, 5.8), (13.9, 9.2)], 14, zu=False)
                      + kurve([(13.9, 9.2), (10.0, 9.9), (7.0, 8.7), (4.3, 9.6)], 14, zu=False))
    b.farbe(fahne, ROT)
    b.farbe(und(fahne, b.flaeche(kurve([(3, 8.6), (7.0, 7.3), (10.0, 8.5), (14.5, 7.7)], 14, zu=False) + [(14.5, 12), (3, 12)])), ROT_D)
    b.farbe(b.ellipse(3.7, 1.9, 1.05, 1.05), GOLD)


def _musterheft(b: Blatt):
    b.farbe(b.rund(2.0, 2.2, 11.2, 12.4, 1.3), ROSA)
    b.farbe(b.rund(2.0, 1.4, 11.2, 12.2, 1.3), ROSA_H)
    b.farbe(b.rund(2.0, 1.4, 2.2, 12.2, .9), ROSA)
    _bluete(b, 8.6, 6.2, 3.1)
    _stift(b)


# ---- Gründe beim Melden --------------------------------------------------------------------------
def _sprechblase(b: Blatt):
    for dy, farbe in ((.9, PAPIER_D), (0, PAPIER)):
        b.farbe(oder(b.rund(1.2, 2.0 + dy, 13.6, 9.6, 3.6), b.vieleck([(4.0, 10.6 + dy), (7.6, 10.6 + dy), (4.2, 13.7 + dy)], .5)), farbe)


def _grund_beleidigt(b: Blatt):
    _sprechblase(b)
    b.farbe(b.linie([(4.1, 8.4), (5.6, 5.2), (7.2, 8.4), (8.8, 5.2), (10.4, 8.4), (11.9, 5.2)], 1.5), ROT)


def _grund_anderes(b: Blatt):
    _sprechblase(b)
    for x in (4.9, 8, 11.1):
        b.farbe(b.ellipse(x, 6.8, 1.05, 1.05), FRAGE)


def _grund_kaputt(b: Blatt):
    # umgekippter Blumentopf: zerbrochen, die Blume hängt heraus
    ton, ton_h, ton_d, erde = (222, 134, 92), (240, 164, 122), (184, 100, 66), (120, 84, 60)
    b.farbe(b.linie(kurve([(8.2, 6.4), (8.4, 3.6), (10.6, 2.6), (12.4, 4.2)], 14, zu=False), 1.0), GRUEN_D)
    b.farbe(b.ellipse(6.7, 4.4, 1.7, .8, 28), GRUEN)
    _bluete(b, 12.2, 5.0, 2.0, ROSA)
    b.farbe(b.rund(3.4, 6.0, 9.2, 1.8, .9), erde)
    topf = b.vieleck([(3.7, 7.4), (12.3, 7.4), (11.2, 14.4), (4.8, 14.4)], .8)
    riss = b.linie([(7.6, 5.5), (9.0, 8.6), (7.2, 11.0), (8.6, 15.8)], 1.1)
    b.farbe(ohne(topf, riss), ton)
    b.farbe(und(ohne(topf, riss), b.rund(0, 13.2, 16, 3, 0)), ton_d)
    b.farbe(ohne(b.rund(2.7, 6.6, 10.6, 2.6, .9), riss), ton_h)
    b.farbe(b.vieleck([(12.7, 13.0), (14.9, 13.6), (13.4, 14.9)], .3), ton)


def _grund_name(b: Blatt):
    # Ausweis mit Gesicht und Namen
    b.farbe(b.rund(1.0, 3.4, 14.0, 10.2, 1.7), TUERKIS_D)
    karte = b.rund(1.0, 2.6, 14.0, 10.2, 1.7)
    b.farbe(karte, PAPIER)
    b.farbe(und(karte, b.rund(0, 2, 16, 2.8, 0)), TUERKIS)
    for p in ([(2.9, 8.2), (3.0, 5.6), (5.0, 6.8)], [(7.3, 8.2), (7.2, 5.6), (5.2, 6.8)]):
        b.farbe(b.vieleck(p, .3), HONIG_D)
    b.farbe(b.ellipse(5.1, 8.9, 2.4, 2.2), HONIG)
    b.farbe(oder(b.ellipse(4.2, 8.7, .36, .48), b.ellipse(6.0, 8.7, .36, .48)), HUT)
    b.farbe(oder(b.linie([(9.2, 7.5), (13.0, 7.5)], 1.1), b.linie([(9.2, 9.9), (11.9, 9.9)], 1.1)), STRICH)


def _kachel(b: Blatt, x, y, g):
    """Ein kleines Muster: rosa Stoff mit einer Blüte."""
    b.farbe(b.rund(x, y + .7, g, g, 1.4), HOLZ_D)
    b.farbe(b.rund(x, y, g, g, 1.4), HOLZ_H)
    b.farbe(b.rund(x + 1, y + 1, g - 2, g - 2, .7), ROSA_H)
    _bluete(b, x + g / 2, y + g / 2, (g - 2) * .36)


def _grund_unpassend(b: Blatt):
    _kachel(b, 1.2, 1.2, 11.6)
    b.farbe(b.ellipse(11.0, 11.2, 4.1, 4.1), PAPIER)
    ring = ohne(b.ellipse(11.0, 11.2, 3.6, 3.6), b.ellipse(11.0, 11.2, 2.3, 2.3))
    b.farbe(oder(ring, b.linie([(9.0, 9.2), (13.0, 13.2)], 1.3)), ROT)


def _grund_abgemalt(b: Blatt):
    _kachel(b, 1.0, 1.0, 9.0)
    b.farbe(b.rund(5.2, 5.2, 9.8, 9.8, 1.6), PAPIER)
    _kachel(b, 5.7, 5.7, 9.0)


def _cafe_tafel(b: Blatt):
    for x0, x1 in ((4.0, 2.9), (12.0, 13.1)):
        b.farbe(b.linie([(x0, 11.5), (x1, 14.8)], 1.3), HOLZ_D)
    b.farbe(b.rund(1.7, 1.2, 12.6, 11.6, 1.4), HOLZ)
    b.farbe(b.rund(2.9, 2.4, 10.2, 9.2, .8), TAFEL)
    kreide = (244, 244, 234)
    tasse = b.flaeche(kurve([(5.0, 6.2), (7.4, 6.1), (9.8, 6.2), (9.6, 8.6), (8.5, 10.0), (6.3, 10.0), (5.2, 8.6)], 12))
    b.farbe(oder(tasse, ohne(b.ellipse(10.0, 7.6, 1.5, 1.3), b.ellipse(10.0, 7.6, .8, .65))), kreide)
    for x in (6.4, 8.4):
        b.farbe(b.linie(kurve([(x, 5.1), (x + .45, 4.5), (x - .1, 3.9), (x + .3, 3.4)], 10, zu=False), .6), kreide, .75)


def _stempelkarte(b: Blatt):
    b.farbe(b.rund(1.0, 3.6, 14.0, 9.6, 1.5), HONIG_D)
    b.farbe(b.rund(1.0, 3.0, 14.0, 9.6, 1.5), (255, 244, 218))
    kopf = und(b.rund(1.0, 3.0, 14.0, 9.6, 1.5), b.rund(0, 2, 16, 3.1, 0))
    b.farbe(kopf, HONIG)
    for i in range(10):
        x, y = 3.4 + 2.3 * (i % 5), 7.1 + 2.9 * (i // 5)
        if i < 6:
            b.farbe(b.ellipse(x, y, 1.0, 1.0), ROT)
        else:
            b.farbe(ohne(b.ellipse(x, y, .95, .95), b.ellipse(x, y, .5, .5)), PAPIER_D)


SYMBOLE = {
    "eichelbeutel": _eichelbeutel, "konto": _konto, "einzahlen": lambda b: _spardose(b, 1),
    "abheben": lambda b: _spardose(b, -1),
    "eicheln_wenig": lambda b: _haufen(b, [(8, 8.2, 11, 12)]),
    "eicheln_mittel": lambda b: _haufen(b, [(11.2, 6.0, 8.4, 24), (5.0, 6.6, 8.4, -20), (8.4, 10.9, 8.8, 4)]),
    "eicheln_viel": lambda b: _haufen(b, [(8.0, 4.3, 7, 8), (4.0, 7.6, 7, -26), (12.1, 7.4, 7, 24), (3.6, 12.2, 7, -14),
                                          (12.6, 12.0, 7, 18), (8.1, 9.2, 7.4, -4), (8.2, 13.0, 7, 6)]),
    "knopf_ok": _ok, "knopf_nein": _nein, "unbekannt": _unbekannt,
    "pfeil_links": lambda b: _blaettern(b, -1), "pfeil_rechts": lambda b: _blaettern(b, 1),
    "haus": _haus, "lindengasse": _lindengasse, "ortsschild": _ortsschild, "tor_offen": lambda b: _tor(b, "offen"),
    "tor_freunde": lambda b: _tor(b, "freunde"), "tor_zu": lambda b: _tor(b, "zu"), "freunde": _freunde,
    "haustuer": _haustuer, "papierkorb": _papierkorb, "museum": _museum, "preisschild": _preisschild,
    "fahrkarte": _fahrkarte, "brief": _brief, "brief_geschenk": _brief_geschenk, "bauplan": _bauplan,
    "charta": _charta, "stadtbericht": _stadtbericht,
    "bauwerke": _bauwerke, "katalog": _katalog, "staffelei": _staffelei, "muster": _muster,
    "musterbuch": _musterbuch, "musterheft": _musterheft, "melden": _melden, "cafe_tafel": _cafe_tafel,
    "stempelkarte": _stempelkarte,
    "grund_beleidigt": _grund_beleidigt, "grund_kaputt": _grund_kaputt, "grund_name": _grund_name,
    "grund_unpassend": _grund_unpassend, "grund_abgemalt": _grund_abgemalt, "grund_anderes": _grund_anderes,
}


def zeichne(name: str) -> Image.Image:
    b = Blatt(0, 0, GROSS, GROSS)
    SYMBOLE[name](b)
    # Minecraft verwirft Texel unter 10 % Deckkraft, solche Reste stören nur beim Zuschneiden
    a = b.bild.getchannel("A").point(lambda v: 0 if v < 26 else v)
    b.bild.putalpha(a)
    return b.bild


def symbole() -> dict[str, Image.Image]:
    """Alle Knöpfe und Symbole der Menüs: id aus items.yml → Bild (64 × 64)."""
    return {name: zeichne(name) for name in SYMBOLE}
