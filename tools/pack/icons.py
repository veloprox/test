"""Eigene kleine Symbole für Texte: flach, mit runden Formen und ohne Umriss (keine fremden Grafiken).

Gezeichnet wird in einem Raster von 10 x 10, y zeigt nach unten. Farbige Symbole behalten ihre Farbe,
die einfarbigen (♥ ♪ ★ → …) sind weiß und nehmen im Spiel die Farbe des Textes an.
"""
from __future__ import annotations

import math

from PIL import Image

from .formen import Blatt, dreieck, ellipse_punkte, kurve, oder, ohne, stern, und

GROESSE = 9       # so viele GUI-Pixel ist ein Symbol in der Dialogschrift hoch und breit

# ---- Farben -------------------------------------------------------------------------------------
NUSS, NUSS_H = (221, 156, 86), (240, 190, 126)
HUT, HUT_H = (132, 88, 56), (160, 112, 76)
ROT, ROT_H = (230, 92, 92), (247, 148, 140)
GOLD, GOLD_H = (245, 182, 50), (254, 214, 108)
SONNE, SONNE_H = (250, 178, 58), (255, 210, 104)
LILA = (128, 102, 178)
GRUEN, GRUEN_H, GRUEN_D = (98, 172, 88), (138, 200, 112), (70, 136, 72)
BLAU, BLAU_H = (92, 160, 222), (166, 208, 242)
HIMMEL, HIMMEL_H = (150, 186, 216), (188, 212, 232)
EIS, EIS_H = (116, 182, 230), (176, 216, 244)
ROSA, ROSA_H = (240, 138, 170), (250, 178, 200)
PFIRSICH, PFIRSICH_D = (244, 170, 132), (222, 134, 100)
BRAUN, BRAUN_H = (150, 104, 70), (186, 140, 100)
PAPIER, PAPIER_D = (255, 255, 252), (206, 184, 156)
DUNKEL = (84, 64, 52)
WEISS = (255, 255, 255)


def herz_punkte(cx, cy, b, h):
    """Rundliches Herz, b breit und h hoch um die Mitte (cx, cy)."""
    halb = [(0, .20), (.10, .06), (.26, .0), (.42, .05), (.50, .22), (.49, .40), (.40, .60), (.24, .80), (.08, .96), (0, 1.0)]
    rechts = [(cx + x * b, cy - h / 2 + y * h) for x, y in halb]
    links = [(cx - x * b, cy - h / 2 + y * h) for x, y in reversed(halb[1:-1])]
    return kurve(rechts, 10, zu=False) + kurve([rechts[-1]] + links + [rechts[0]], 10, zu=False)


# ---- Farbige Symbole ----------------------------------------------------------------------------
def _eichel(b: Blatt):
    # leicht geneigt: alles um die Mitte gedreht
    def dreh(p, w=16):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        return [(5 + (x - 5) * c - (y - 5) * s, 5 + (x - 5) * s + (y - 5) * c) for x, y in p]
    nuss = kurve([(5, 3.4), (7.7, 4.0), (8.0, 6.0), (6.9, 8.2), (5.4, 9.1), (5, 9.9), (4.6, 9.1), (3.1, 8.2), (2.0, 6.0), (2.3, 4.0)])
    n = b.flaeche(dreh(nuss))
    b.farbe(n, NUSS)
    b.farbe(und(n, b.flaeche(dreh(ellipse_punkte(3.6, 6.2, .75, 1.7, 8)))), NUSS_H)
    b.farbe(b.linie(dreh([(5, 2.0), (5.3, .5)]), 1.1), HUT)
    hut = b.flaeche(dreh(kurve([(5, .95), (7.6, 1.7), (8.9, 3.6), (8.2, 4.7), (5, 5.0), (1.8, 4.7), (1.1, 3.6), (2.4, 1.7)])))
    b.farbe(hut, HUT)
    b.farbe(und(hut, b.flaeche(dreh(ellipse_punkte(3.9, 2.5, 1.7, .62, -20)))), HUT_H)


def _pfote(b: Blatt):
    # eine Form, eine Farbe: Ballen aus drei Bögen, vier schräge Zehen
    m = b.flaeche(kurve([(5, 4.5), (6.4, 5.2), (7.5, 6.7), (7.6, 8.3), (6.5, 9.1), (5, 8.7), (3.5, 9.1), (2.4, 8.3), (2.5, 6.7), (3.6, 5.2)]))
    for cx, cy, rx, ry, w in ((3.55, 2.3, 1.05, 1.5, -8), (6.45, 2.3, 1.05, 1.5, 8), (1.35, 4.6, .92, 1.3, -28), (8.65, 4.6, .92, 1.3, 28)):
        m = oder(m, b.ellipse(cx, cy, rx, ry, w))
    b.farbe(m, BRAUN)


def _herz(b: Blatt):
    m = b.flaeche(herz_punkte(5, 5.1, 9.2, 8.2))
    b.farbe(m, ROT)
    b.farbe(b.ellipse(2.9, 3.4, 1.0, .75, -38), ROT_H)


def _stern(b: Blatt):
    b.farbe(b.vieleck(stern(5, 5.35, 4.1, 2.15), .75), GOLD)
    b.farbe(b.vieleck(stern(5, 5.25, 2.1, 1.15), .55), GOLD_H)


def _note(b: Blatt):
    m = oder(b.ellipse(3.3, 7.7, 2.1, 1.65, -18), b.linie([(4.95, 7.4), (4.95, 1.2)], 1.05))
    m = oder(m, b.flaeche(kurve([(4.45, .8), (5.5, .8), (6.6, 2.2), (8.3, 3.3), (8.5, 5.4), (7.9, 6.2), (7.6, 4.8), (6.4, 3.9), (4.7, 3.4)], 12)))
    b.farbe(m, LILA)


def _sonne(b: Blatt, m=5.0, r=2.75, strahl=(3.85, 4.5), breit=1.05):
    for i in range(8):
        w = math.radians(i * 45 + 22.5)
        c, s = math.cos(w), math.sin(w)
        b.farbe(b.linie([(m + strahl[0] * c, m + strahl[0] * s), (m + strahl[1] * c, m + strahl[1] * s)], breit), SONNE)
    b.farbe(b.ellipse(m, m, r, r), SONNE)
    b.farbe(b.ellipse(m - r * .28, m - r * .3, r * .5, r * .42, -30), SONNE_H)


def wolke_maske(b: Blatt, x=0.0, y=0.0, s=1.0) -> Image.Image:
    """Wolke, 10 breit und etwa 6,6 hoch, ab (x, y), mit s vergrößert."""
    m = b.rund(x + .3 * s, y + 3.3 * s, 9.4 * s, 3.3 * s, 1.65 * s)
    for cx, cy, r in ((2.5, 4.3, 2.1), (5.1, 2.7, 2.7), (7.7, 4.4, 1.95)):
        m = oder(m, b.ellipse(x + cx * s, y + cy * s, r * s, r * s))
    return m


def _wolke(b: Blatt):
    m = wolke_maske(b, 0, 1.6)
    b.farbe(m, HIMMEL)
    b.farbe(und(m, b.ellipse(4.4, 3.5, 1.5, .95, -25)), HIMMEL_H)


def tropfen(cx, cy, r):
    """Regentropfen: Spitze oben, runder Bauch mit Radius r um (cx, cy)."""
    return kurve([(cx, cy - 2.1 * r), (cx + .52 * r, cy - 1.05 * r), (cx + r, cy + .05 * r), (cx + .7 * r, cy + .78 * r), (cx, cy + 1.06 * r),
                  (cx - .7 * r, cy + .78 * r), (cx - r, cy + .05 * r), (cx - .52 * r, cy - 1.05 * r)])


def _regen(b: Blatt):
    b.farbe(b.flaeche(tropfen(5, 6.2, 2.95)), BLAU)
    b.farbe(b.ellipse(3.8, 6.6, .65, 1.15, 14), BLAU_H)


def flocke(b: Blatt, m, r, breit) -> Image.Image:
    maske = b.leer()
    for i in range(6):
        w = math.radians(i * 60 + 30)
        c, s = math.cos(w), math.sin(w)
        maske = oder(maske, b.linie([(m, m), (m + r * c, m + r * s)], breit))
        for v in (-1, 1):
            w2 = w + v * math.radians(48)
            ax, ay = m + r * .56 * c, m + r * .56 * s
            maske = oder(maske, b.linie([(ax, ay), (ax + r * .36 * math.cos(w2), ay + r * .36 * math.sin(w2))], breit * .8))
    return maske


def _schnee(b: Blatt):
    b.farbe(flocke(b, 5, 4.4, .95), EIS)


def _blatt(b: Blatt):
    m = b.flaeche(kurve([(1.5, 8.6), (1.3, 5.6), (3.2, 2.6), (6.2, 1.2), (9.0, 1.0), (8.9, 3.8), (7.4, 6.8), (4.4, 8.7)]))
    b.farbe(m, GRUEN)
    b.farbe(und(m, b.flaeche([(1.2, 8.8), (9.4, .6), (0, 0)])), GRUEN_H)
    b.farbe(b.linie([(.9, 9.2), (6.9, 3.1)], .6), GRUEN_D)


def _blume(b: Blatt):
    for i in range(5):
        w = math.radians(-90 + i * 72)
        b.farbe(b.ellipse(5 + 2.55 * math.cos(w), 5.1 + 2.55 * math.sin(w), 2.15, 1.95, -90 + i * 72), ROSA)
    for i in range(5):
        w = math.radians(-90 + i * 72)
        b.farbe(b.ellipse(5 + 2.75 * math.cos(w), 5.1 + 2.75 * math.sin(w), 1.05, .8, -90 + i * 72), ROSA_H)
    b.farbe(b.ellipse(5, 5.1, 1.55, 1.55), GOLD)


def _fisch(b: Blatt):
    b.farbe(b.flaeche(kurve([(6.3, 5), (8.3, 3.0), (9.6, 2.7), (9.1, 5), (9.6, 7.3), (8.3, 7.0)])), BLAU)
    k = b.flaeche(kurve([(.4, 5.2), (1.9, 3.1), (4.4, 2.3), (6.8, 3.6), (7.7, 5), (6.8, 6.4), (4.4, 7.7), (1.9, 7.2)]))
    b.farbe(k, BLAU)
    b.farbe(und(k, b.ellipse(3.9, 7.4, 3.1, 1.6)), BLAU_H)
    b.farbe(b.ellipse(2.5, 4.5, .55, .62), DUNKEL)


def _kaefer(b: Blatt):
    b.farbe(b.ellipse(5, 2.4, 2.1, 1.8), DUNKEL)
    k = b.ellipse(5, 5.9, 4.1, 3.75)
    b.farbe(k, ROT)
    b.farbe(und(k, b.linie([(5, 1.6), (5, 9.8)], .6)), DUNKEL)
    for cx, cy, r in ((3.0, 4.7, .85), (7.0, 4.7, .85), (3.2, 7.4, .7), (6.8, 7.4, .7)):
        b.farbe(b.ellipse(cx, cy, r, r), DUNKEL)


def _muschel(b: Blatt):
    m = b.flaeche(kurve([(5, 9.3), (3.2, 7.9), (.8, 5.4), (.7, 3.2), (2.1, 1.8), (3.5, 1.7), (5, 1.0), (6.5, 1.7), (7.9, 1.8), (9.3, 3.2), (9.2, 5.4), (6.8, 7.9)]))
    b.farbe(m, PFIRSICH)
    for x in (2.2, 5, 7.8):
        b.farbe(und(m, b.linie([(5, 8.4), (x, 3.1 if x != 5 else 2.6)], .55)), PFIRSICH_D)


def _geschenk(b: Blatt):
    b.farbe(oder(b.ellipse(3.5, 2.0, 1.75, 1.2, 28), b.ellipse(6.5, 2.0, 1.75, 1.2, -28)), GOLD)
    b.farbe(b.rund(1.2, 4.2, 7.6, 5.2, 1.0), ROT)
    b.farbe(b.rund(.6, 2.9, 8.8, 2.4, .8), ROT_H)
    b.farbe(b.rund(4.2, 2.9, 1.6, 6.5, 0), GOLD)


def _brief(b: Blatt):
    b.farbe(b.rund(.5, 1.7, 9.0, 6.9, 1.2), PAPIER_D)
    b.farbe(b.rund(1.0, 2.2, 8.0, 5.9, .8), PAPIER)
    b.farbe(b.linie([(1.4, 2.7), (5, 5.5), (8.6, 2.7)], .6), PAPIER_D)
    b.farbe(b.ellipse(5, 5.6, 1.05, 1.05), ROT)


def _haus(b: Blatt):
    b.farbe(b.rund(1.6, 4.0, 6.8, 5.3, .8), (246, 222, 178))
    b.farbe(b.rund(4.0, 6.0, 2.0, 3.3, .7), BRAUN)
    b.farbe(b.vieleck([(1.2, 4.3), (5, 1.3), (8.8, 4.3)], .6), ROT)


def mond_maske(b: Blatt, cx, cy, r) -> Image.Image:
    return ohne(b.ellipse(cx, cy, r, r), b.ellipse(cx + .52 * r, cy - .34 * r, .82 * r, .82 * r))


def _mond(b: Blatt):
    b.farbe(mond_maske(b, 4.8, 5.2, 4.3), GOLD)


def _stempel(b: Blatt):
    m = b.ellipse(5, 5, 3.9, 3.9)
    for i in range(12):
        w = math.radians(i * 30)
        m = oder(m, b.ellipse(5 + 3.75 * math.cos(w), 5 + 3.75 * math.sin(w), .95, .95))
    b.farbe(m, ROT)
    b.farbe(b.vieleck(stern(5, 5.15, 2.0, 1.05), .4), (255, 250, 236))


def _uhr(b: Blatt):
    b.farbe(b.ellipse(5, 5, 4.4, 4.4), BRAUN)
    b.farbe(b.ellipse(5, 5, 3.45, 3.45), PAPIER)
    b.farbe(b.linie([(5, 2.9), (5, 5.1), (6.6, 5.9)], .8), DUNKEL)


# ---- Einfarbige Symbole (nehmen die Textfarbe an) -----------------------------------------------
def _s_herz(b: Blatt, hohl=False):
    m = b.flaeche(herz_punkte(5, 5.2, 8.2, 7.2))
    b.farbe(ohne(m, b.flaeche(herz_punkte(5, 5.05, 5.4, 4.5))) if hohl else m, WEISS)


def _s_note(b: Blatt):
    m = oder(b.ellipse(3.6, 7.3, 1.85, 1.45, -18), b.linie([(5.05, 7.0), (5.05, 1.4)], 1.0))
    b.farbe(oder(m, b.linie(kurve([(5.05, 1.4), (6.2, 2.7), (7.6, 3.6), (7.7, 5.2)], 12, zu=False), 1.0)), WEISS)


def _s_noten(b: Blatt):
    m = oder(b.ellipse(2.2, 7.7, 1.65, 1.35, -18), b.ellipse(7.0, 6.9, 1.65, 1.35, -18))
    for linie, breit in (([(3.45, 7.4), (3.45, 2.2)], .95), ([(8.25, 6.6), (8.25, 1.4)], .95), ([(3.45, 2.35), (8.25, 1.55)], 1.3)):
        m = oder(m, b.linie(linie, breit))
    b.farbe(m, WEISS)


def _s_stern(b: Blatt, hohl=False):
    m = b.vieleck(stern(5, 5.4, 3.7, 1.85), .6)
    b.farbe(ohne(m, b.vieleck(stern(5, 5.4, 2.25, 1.15), .25)) if hohl else m, WEISS)


def _s_pfeil(b: Blatt, winkel):
    c, s = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))

    def p(x, y):
        return (5 + (x - 5) * c - (y - 5) * s, 5 + (x - 5) * s + (y - 5) * c)
    b.farbe(oder(b.linie([p(1.7, 5), p(8.2, 5)], 1.15), b.linie([p(5.6, 2.3), p(8.3, 5), p(5.6, 7.7)], 1.15)), WEISS)


def _s_pfeil_beide(b: Blatt):
    m = b.linie([(1.0, 5), (9.0, 5)], 1.1)
    for x, d in ((.95, 2.0), (9.05, -2.0)):
        m = oder(m, b.linie([(x + d, 3.0), (x, 5), (x + d, 7.0)], 1.1))
    b.farbe(m, WEISS)


def _s_haken(b: Blatt, breit=1.25):
    b.farbe(b.linie([(1.7, 5.5), (4.0, 7.8), (8.3, 2.5)], breit), WEISS)


def _s_kreuz(b: Blatt):
    b.farbe(oder(b.linie([(2.2, 2.4), (7.8, 8.0)], 1.25), b.linie([(7.8, 2.4), (2.2, 8.0)], 1.25)), WEISS)


def _s_blume(b: Blatt):
    m = b.leer()
    for i in range(5):
        w = math.radians(-90 + i * 72)
        m = oder(m, b.ellipse(5 + 2.5 * math.cos(w), 5.15 + 2.5 * math.sin(w), 2.0, 1.75, -90 + i * 72))
    b.farbe(ohne(m, b.ellipse(5, 5.15, 1.15, 1.15)), WEISS)


def _s_funkeln(b: Blatt):
    zacke, taille = 4.4, 1.05
    m = b.flaeche(kurve([(5, 5 - zacke), (5 + taille * .5, 5 - taille * 1.7), (5 + taille, 5 - taille), (5 + taille * 1.7, 5 - taille * .5)], 12, zu=False)
                  + [(5 + zacke, 5), (5 + taille, 5 + taille), (5, 5 + zacke), (5 - taille, 5 + taille), (5 - zacke, 5), (5 - taille, 5 - taille)])
    b.farbe(oder(m, b.vieleck(stern(5, 5, zacke - .3, 1.25, 4), .3)), WEISS)


def _s_brief(b: Blatt):
    m = ohne(b.rund(.6, 1.9, 8.8, 6.4, 1.3), b.rund(1.6, 2.9, 6.8, 4.4, .5))
    b.farbe(oder(m, b.linie([(1.3, 2.6), (5, 5.6), (8.7, 2.6)], .95)), WEISS)


def _s_kreis(b: Blatt, hohl=False):
    m = b.ellipse(5, 5, 3.3, 3.3)
    b.farbe(ohne(m, b.ellipse(5, 5, 2.2, 2.2)) if hohl else m, WEISS)


def _s_kasten(b: Blatt, breit, hoch, hohl=False):
    x, y = 5 - breit / 2, 5 - hoch / 2
    m = b.rund(x, y, breit, hoch, 1.3)
    b.farbe(ohne(m, b.rund(x + 1, y + 1, breit - 2, hoch - 2, .5)) if hohl else m, WEISS)


def _s_spitze(b: Blatt):
    b.farbe(b.vieleck([(3.4, 2.9), (6.9, 5), (3.4, 7.1)], .6), WEISS)


def _s_tasse(b: Blatt):
    m = b.flaeche(kurve([(1.2, 4.4), (4.2, 4.3), (7.2, 4.4), (7.0, 7.2), (5.6, 8.8), (2.8, 8.8), (1.4, 7.2)], 12))
    m = oder(m, ohne(b.ellipse(7.3, 6.1, 1.9, 1.6), b.ellipse(7.3, 6.1, 1.0, .75)))
    for x in (3.0, 5.4):
        m = oder(m, b.linie(kurve([(x, 3.2), (x + .55, 2.4), (x - .1, 1.6), (x + .4, .8)], 10, zu=False), .8))
    b.farbe(m, WEISS)


def _s_sonne(b: Blatt):
    m = b.ellipse(5, 5, 2.35, 2.35)
    for i in range(8):
        c, s = math.cos(math.radians(i * 45)), math.sin(math.radians(i * 45))
        m = oder(m, b.linie([(5 + 3.55 * c, 5 + 3.55 * s), (5 + 4.4 * c, 5 + 4.4 * s)], .95))
    b.farbe(m, WEISS)


def _s_schirm(b: Blatt):
    m = und(b.ellipse(5, 5.2, 4.4, 4.2), b.rund(0, 0, 10, 5.3, 0))
    for x in (2.1, 5, 7.9):
        m = ohne(m, b.ellipse(x, 5.75, 1.45, .95))
    m = oder(m, b.linie([(5, .7), (5, 8.0)], .9))
    b.farbe(oder(m, b.linie(kurve([(5, 8.0), (5.4, 9.0), (6.4, 9.1), (6.9, 8.3)], 10, zu=False), .9)), WEISS)


# name -> (Zeichen, Zeichenfunktion, farbig?)
ICONS = {name: (chr(0xE100 + i), fn, True) for i, (name, fn) in enumerate((
    ("eichel", _eichel), ("pfote", _pfote), ("herz", _herz), ("stern", _stern), ("note", _note), ("sonne", _sonne),
    ("wolke", _wolke), ("regen", _regen), ("schnee", _schnee), ("blatt", _blatt), ("blume", _blume), ("fisch", _fisch),
    ("kaefer", _kaefer), ("muschel", _muschel), ("geschenk", _geschenk), ("brief", _brief), ("haus", _haus),
    ("mond", _mond), ("stempel", _stempel), ("uhr", _uhr)))}
# Unicode-Symbole, die die Schrift nicht hat
ICONS |= {ch: (ch, fn, False) for ch, fn in (
    ("♥", _s_herz), ("♡", lambda b: _s_herz(b, hohl=True)), ("♪", _s_note), ("♫", _s_noten),
    ("★", _s_stern), ("☆", lambda b: _s_stern(b, hohl=True)),
    ("→", lambda b: _s_pfeil(b, 0)), ("←", lambda b: _s_pfeil(b, 180)), ("↑", lambda b: _s_pfeil(b, 270)),
    ("↓", lambda b: _s_pfeil(b, 90)), ("↔", _s_pfeil_beide), ("✓", _s_haken), ("✔", lambda b: _s_haken(b, 1.75)),
    ("✗", _s_kreuz), ("✿", _s_blume), ("✦", _s_funkeln), ("✉", _s_brief), ("☕", _s_tasse),
    ("●", _s_kreis), ("○", lambda b: _s_kreis(b, hohl=True)), ("▸", _s_spitze),
    ("■", lambda b: _s_kasten(b, 7.4, 7.4)), ("□", lambda b: _s_kasten(b, 7.4, 7.4, hohl=True)),
    ("▮", lambda b: _s_kasten(b, 3.6, 8.0)), ("▯", lambda b: _s_kasten(b, 3.6, 8.0, hohl=True)),
    ("☀", _s_sonne), ("☁", lambda b: b.farbe(wolke_maske(b, 0, 1.6), WEISS)), ("☂", _s_schirm),
    ("❄", lambda b: b.farbe(flocke(b, 5, 4.4, .95), WEISS)), ("☾", lambda b: b.farbe(mond_maske(b, 4.8, 5.2, 4.3), WEISS)))}


def zeichne(fn, groesse: float, texel: int, raster: float = 10.0) -> Image.Image:
    """Zeichnet fn (im Raster raster x raster) in der Größe groesse GUI-Pixel mit texel Texeln je Pixel."""
    n = round(groesse * texel)
    b = Blatt(0, 0, raster, raster, d=1, ss=1)
    b.d, b.ss = n / raster, 8
    b.k = b.d * b.ss
    b.bild = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    fn(b)
    return b.bild


def render_icon(name: str, size_px: float = GROESSE, texel: int = 4) -> Image.Image:
    return zeichne(ICONS[name][1], size_px, texel)
