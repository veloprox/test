"""Bild fürs Handbuch: Menüs des Plugins, belegt wie im Spiel, dazu Inventar, Werkbank und Schnellleiste.

    python -m tools.pack.menuebild    -> docs/bilder/menues.png   (läuft auch bei tools.pack.vorschau mit)

Gezeichnet wird aus dem fertigen Paket mit demselben Aufbau wie im Plugin (setzer.Menuetitel). Zu sehen sind nur
eigene Bilder: Gegenstände von Minecraft liegen nicht im Paket.
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
import yaml
from PIL import Image

from . import knoepfe, menues, vorschau
from .formen import D
from .setzer import Menuetitel

BILD = vorschau.ROOT / "docs" / "bilder" / "menues.png"
GEGENSTAENDE = vorschau.ASSETS / "pfotenhain" / "textures" / "item"
SPIEL = "minecraft:default"                              # die runde Schrift im ganzen Spiel
RUND = {"knopf_ok", "knopf_nein", "pfeil_links", "pfeil_rechts"}
B, LUFT = 176, 14                                        # Breite einer Tafel, Abstand


def _reihe(ab: int, *namen: str) -> dict[int, str]:
    return {ab + i: n for i, n in enumerate(namen)}


# Titel, Figur, Reihen, Feld → Bild. + davor: anklickbar, ! davor: große Kachel (wie Feldart im Plugin), *3: Anzahl.
# "mulden": Felder, die auch leer zu sehen sind.
MENUES = [
    dict(titel="Stadtmappe: Lindenhain", figur="mira", reihen=3, felder={
        4: "haus", 10: "!stadtbericht", 12: "!bauplan", 14: "!charta", 16: "!bauwerke", 22: "+knopf_nein"}),
    dict(titel="Nachbarn in Lindenhain", figur="mira", reihen=3, felder={
        4: "haustuer", **_reihe(11, *("+gesicht/" + n for n in ("funkel", "odette", "fabrice", "saphir", "malve"))),
        18: "+pfeil_links", 22: "+knopf_nein"}),
    dict(titel="Rathaus von Lindenhain", figur="mira", reihen=4, felder={
        4: "haus", 10: "!ortsschild", 12: "!tor_freunde", 14: "!freunde", 16: "!haustuer", 31: "+stadtbericht", 35: "+knopf_nein"}),
    dict(titel="Briefkasten", figur="otto", reihen=4, mulden=range(20), felder={
        **_reihe(0, "+brief_geschenk", "+brief", "+brief"), 31: "brief", 35: "+knopf_ok"}),
    dict(titel="Pennys Bank", figur="penny", reihen=5, felder={
        4: "konto", 10: "einzahlen", **_reihe(13, "+eicheln_wenig", "+eicheln_mittel", "+eicheln_viel", "+eichelbeutel"),
        19: "abheben", **_reihe(22, "+eicheln_wenig", "+eicheln_mittel", "+eicheln_viel", "+konto"),
        28: "haus", **_reihe(31, "+eicheln_mittel", "+eicheln_viel", "+eichelbeutel", "+konto"), 40: "+knopf_nein"}),
    dict(titel="Meine Muster", figur="sasha", reihen=5, mulden=[*range(10, 17), *range(19, 24)], felder={
        4: "musterheft", **_reihe(10, "+muster", "+muster", "+muster"), 36: "eichelbeutel", 39: "!staffelei",
        41: "!musterbuch", 44: "+knopf_nein"}),
]
TASCHE = {**_reihe(0, "apfel*5", "birne*3"), 3: "kirschbluetenlimo*2", 9: "zitronenfalter", 10: "karpfen",
          **_reihe(27, "netz", "giesskanne", "pflasterkelle"), 31: "waldhonig*4", 35: "schokotaler*12"}


class Zeichner:

    def __init__(self, gross: int):
        self.g = gross
        self.layout = json.loads(vorschau.LAYOUT.read_text("utf-8"))
        self.fonts = vorschau.FontSet(vorschau.ASSETS)
        self.titel = Menuetitel(self.layout)
        npcs = yaml.safe_load((vorschau.LAYOUT.parent / "npcs.yml").read_text("utf-8"))
        self.farben = {nid: n["farbe"] for nid, n in npcs.items()}

    def lege(self, img: Image.Image, bild: Image.Image, x: float, y: float, d=D):
        """Bild mit d Texeln je GUI-Pixel an die Stelle (x, y)."""
        gross = (round(bild.width * self.g / d), round(bild.height * self.g / d))
        img.alpha_composite(bild.resize(gross, Image.Resampling.NEAREST), (round(x * self.g), round(y * self.g)))

    def schreibe(self, img: Image.Image, segs, x: float, zeile: float):
        """Text wie im Spiel; zeile: Oberkante der Textzeile."""
        flaeche = np.asarray(img.convert("RGB"), dtype=np.float32).copy()
        for font, text, farbe in segs:
            tint = np.array(vorschau._rgb(farbe), dtype=np.float32) / 255
            for ch in text:
                g = self.fonts.font(font)[ch]
                if g.img is not None:
                    vorschau._glyphe(flaeche, g, x * self.g, (zeile + 7 - g.ascent) * self.g, self.g, tint)
                x += g.advance
        img.paste(Image.fromarray(flaeche.round().astype("uint8"), "RGB"))

    def gegenstand(self, img: Image.Image, name: str, x: float, y: float):
        name, _, zahl = name.lstrip("+!").partition("*")
        bild = knoepfe.zeichne(name) if name in knoepfe.SYMBOLE else Image.open(GEGENSTAENDE / f"{name}.png").convert("RGBA")
        self.lege(img, bild, x, y, bild.width / 16)
        if zahl:
            rechts = x + 17 - sum(self.fonts.font(SPIEL)[z].advance for z in zahl)
            self.schreibe(img, [(SPIEL, zahl, "#3e3e3e")], rechts + 1, y + 10)
            self.schreibe(img, [(SPIEL, zahl, "#ffffff")], rechts, y + 9)

    def tasche(self, img: Image.Image, x: float, y: float):
        """Was man selbst dabeihat; y: oberste Reihe."""
        for i, name in TASCHE.items():
            self.gegenstand(img, name, x + 8 + 18 * (i % 9), y + (18 * (i // 9) if i < 27 else 58))

    def menue(self, img: Image.Image, x: int, y: int, titel: str, figur: str, reihen: int, felder: dict[int, str], mulden=()):
        g, oben = menues.generic_54(), reihen * 18 + 17
        self.lege(img, g.crop((0, 0, B * D, oben * D)), x, y)
        self.lege(img, g.crop((0, 126 * D, B * D, 222 * D)), x, y + oben)
        arten = {i: "feld" for i in mulden}
        for i, name in felder.items():
            kurz = name.lstrip("+!")
            symbol = kurz in RUND or kurz in knoepfe.SYMBOLE and name[0] not in "+!"
            arten[i] = "wahl" if name[0] == "!" else "symbol" if symbol else "feld"
        self.schreibe(img, self.titel.setze(titel, self.farben[figur], reihen, arten), x + 8, y + 6)
        self.schreibe(img, [(SPIEL, "Inventar", "#404040")], x + 8, y + oben + 3)
        for i, name in felder.items():
            self.gegenstand(img, name, x + 8 + 18 * (i % 9), y + 18 + 18 * (i // 9))
        self.tasche(img, x, y + oben + 14)


def zeichne(gross=2) -> Image.Image:
    z = Zeichner(gross)
    spalten = 3
    hoehen = [max(m["reihen"] for m in MENUES[i:i + spalten]) * 18 + 113 + LUFT + 6 for i in range(0, len(MENUES), spalten)]
    w, h = spalten * (B + LUFT) + LUFT, sum(hoehen) + 166 + 24 + 3 * LUFT
    img = vorschau.szene("tag", w * gross, h * gross)
    y = LUFT + 2                                         # das Namensschild ragt oben heraus
    for i, m in enumerate(MENUES):
        z.menue(img, LUFT + i % spalten * (B + LUFT), y, **m)
        if i % spalten == spalten - 1:
            y += hoehen[i // spalten]
    # Eigenes Inventar und Werkbank, darunter die Schnellleiste mit der Zweithand
    x = (w - 2 * B - LUFT) // 2
    for tafel in (menues.inventar(), menues.werkbank()):
        z.lege(img, tafel.crop((0, 0, B * D, 166 * D)), x, y)
        z.tasche(img, x, y + 84)
        x += B + LUFT
    x, y = (w - 182) // 2, y + 166 + LUFT
    z.lege(img, menues.leiste(), x, y + 1)
    z.lege(img, menues.zweithand(True), x - 29, y)
    z.lege(img, menues.wahl(), x - 1 + 20, y)
    for i in range(27, 36):
        if i in TASCHE:
            z.gegenstand(img, TASCHE[i], x + 3 + 20 * (i - 27), y + 4)
    return img


def main():
    BILD.parent.mkdir(parents=True, exist_ok=True)
    zeichne().convert("RGB").save(BILD, optimize=True)
    print(f"Menüs: {BILD.relative_to(vorschau.ROOT)}")


if __name__ == "__main__":
    main()
