"""Rendert die Dialogbox so, wie der Java-Client sie zeichnen würde (zum Prüfen ohne Spiel).

    python -m tools.pack.vorschau            # schreibt dist/vorschau/dialog_*.png und brett_*.png
                                             # sowie docs/bilder/dialog.png, brettchen.png und menues.png

Liest die erzeugten Font-JSONs und PNGs wie Minecraft (Bitmap- und Space-Provider) und
benutzt denselben Aufbau-Algorithmus wie das Plugin (setzer.py, FrameComposer).
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from .setzer import Composer, Menuetitel

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "resourcepack" / "assets"
LAYOUT = ROOT / "plugin" / "src" / "main" / "resources" / "hud-layout.json"
GOLDEN = ROOT / "plugin" / "src" / "test" / "resources" / "hud-golden.json"


@dataclass
class Glyph:
    img: Image.Image | None
    ascent: int
    height: int
    advance: float

    def texel(self) -> np.ndarray:
        if not hasattr(self, "_t"):
            self._t = np.asarray(self.img, dtype=np.float32)
        return self._t


class FontSet:
    """Minimaler Nachbau der Minecraft-Fontauflösung für bitmap/space."""

    def __init__(self, assets: Path):
        self.assets = assets
        self.fonts: dict[str, dict[str, Glyph]] = {}

    def font(self, fid: str) -> dict[str, Glyph]:
        if fid in self.fonts:
            return self.fonts[fid]
        ns, path = fid.split(":")
        data = json.loads((self.assets / ns / "font" / f"{path}.json").read_text("utf-8"))
        glyphs: dict[str, Glyph] = {}
        for p in data["providers"]:
            if p["type"] == "space":
                for ch, adv in p["advances"].items():
                    glyphs.setdefault(ch, Glyph(None, 0, 0, adv))
            elif p["type"] == "bitmap":
                fns, fpath = p["file"].split(":")
                img = Image.open(self.assets / fns / "textures" / fpath).convert("RGBA")
                rows = p["chars"]
                gh = img.height // len(rows)
                gw = img.width // len(rows[0])
                scale = p["height"] / gh
                assert p["ascent"] <= p["height"], p
                for r, row in enumerate(rows):
                    for c, ch in enumerate(row):
                        if ch == "\u0000" or ch in glyphs:
                            continue
                        cell = img.crop((c * gw, r * gh, (c + 1) * gw, (r + 1) * gh))
                        aw = 0
                        a = cell.getchannel("A").load()
                        for x in range(gw - 1, -1, -1):
                            if any(a[x, y] for y in range(gh)):
                                aw = x + 1
                                break
                        glyphs[ch] = Glyph(cell, p["ascent"], p["height"], int(0.5 + aw * scale) + 1)
        self.fonts[fid] = glyphs
        return glyphs


def _rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def render(segs, fonts: FontSet, gui_w=427, gui_h=240, scale=3, bg=None, line_top=None) -> Image.Image:
    """Zeichnet wie das Spiel: Jeder Bildpunkt nimmt das Texel unter seiner Mitte ("nearest"), Texel mit
    weniger als 10 % Deckkraft fallen weg.

    line_top: Oberkante der Textzeile in GUI-Pixeln (Standard: Actionbar, 72 über dem unteren Rand)."""
    W, H = gui_w * scale, gui_h * scale
    img = bg.resize((W, H)) if bg is not None else _background(W, H)
    flaeche = np.asarray(img.convert("RGB"), dtype=np.float32).copy()
    total = sum(fonts.font(font)[ch].advance for font, text, _ in segs for ch in text)
    x = gui_w // 2 + int(-math.ceil(total) / 2)
    if line_top is None:
        line_top = gui_h - 72
    for font, text, color in segs:
        f = fonts.font(font)
        tint = np.array(_rgb(color), dtype=np.float32) / 255
        for ch in text:
            g = f[ch]
            if g.img is not None:
                _glyphe(flaeche, g, x * scale, (line_top + 7 - g.ascent) * scale, scale, tint)
            x += g.advance
    return Image.fromarray(flaeche.round().astype("uint8"), "RGB").convert("RGBA")


def _glyphe(flaeche, g: Glyph, x: float, y: float, scale: float, tint):
    t = g.texel()
    s = g.height / t.shape[0] * scale                   # Bildpunkte je Texel
    H, W = flaeche.shape[:2]
    xs = np.arange(max(0, math.ceil(x - .5)), min(W, math.ceil(x + t.shape[1] * s - .5)))
    ys = np.arange(max(0, math.ceil(y - .5)), min(H, math.ceil(y + t.shape[0] * s - .5)))
    if not len(xs) or not len(ys):
        return
    u = np.clip(((xs + .5 - x) / s).astype(int), 0, t.shape[1] - 1)
    v = np.clip(((ys + .5 - y) / s).astype(int), 0, t.shape[0] - 1)
    stueck = t[np.ix_(v, u)]
    a = stueck[..., 3:4] / 255
    a = np.where(a < .1, 0, a)
    ziel = flaeche[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]
    ziel += (stueck[..., :3] * tint - ziel) * a


def _background(W, H) -> Image.Image:
    img = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / H
        if t < 0.55:
            c = (int(150 + 60 * t), int(200 + 30 * t), 250)
        else:
            u = (t - 0.55) / 0.45
            c = (int(110 - 30 * u), int(170 - 40 * u), int(80 - 20 * u))
        d.line([(0, y), (W, y)], fill=c + (255,))
    # Hotbar-Platzhalter
    s = H / 240
    hb_w, hb_h = int(182 * s), int(22 * s)
    d.rectangle(((W - hb_w) // 2, H - hb_h, (W + hb_w) // 2, H - 1), fill=(40, 40, 40, 200),
                outline=(200, 200, 200, 255), width=max(1, int(s)))
    return img


def himmel(art: str, W: int, H: int) -> Image.Image:
    """Einfacher Hintergrund für die Bilder: Himmel passend zur Tageszeit."""
    oben, unten = {"morgen": ((150, 190, 226), (252, 214, 170)), "tag": ((118, 184, 236), (196, 228, 246)),
                   "abend": ((112, 120, 178), (246, 172, 132)), "nacht": ((20, 26, 56), (52, 62, 104))}[art]
    img = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(oben, unten)) + (255,))
    return img


def szene(art: str, W: int, H: int) -> Image.Image:
    """Himmel und zwei weiche Hügel, damit die Blase nicht vor einer leeren Fläche steht."""
    img = himmel(art, W, H)
    d = ImageDraw.Draw(img)
    hinten, vorn = {"morgen": ((150, 196, 128), (118, 176, 100)), "tag": ((132, 196, 116), (102, 172, 88)),
                    "abend": ((120, 140, 110), (92, 116, 88)), "nacht": ((44, 70, 78), (34, 56, 62))}[art]
    for farbe, y0, hub, weite, ph in ((hinten, .50, .07, 1.3, .4), (vorn, .64, .05, 1.0, 2.1)):
        d.polygon([(0, H)] + [(x, H * (y0 - hub * math.sin(x / W * math.pi * 2 * weite + ph))) for x in range(0, W + 8, 8)]
                  + [(W + 8, H)], fill=farbe + (255,))
    return img


# Bilder der Dialogbox; die übrigen Beispiele stehen nur in der Golden-Datei für den Test im Plugin.
# {eichel}, {blatt} … sind die Symbole der Schrift.
BEISPIELE = {
    "dialog_text": dict(name="Mira", name_color="#e07b39", arrow=0, himmel="tag",
                        lines="Oh! Hallo, wie schön, dass du da bist! Ich bin Mira und kümmere mich hier im "
                              "Rathaus um fast alles."),
    "dialog_auswahl": dict(name="Kiko", name_color="#c0533a", himmel="morgen", arrow=1, selected=0,
                           lines=["Das macht dann 1.200 Eicheln {eichel}.", "Möchtest du die Gießkanne kaufen?"],
                           choices=["Ja, gerne!", "Hmm, zu teuer …", "Was ist das?"]),
    "dialog_nacht": dict(name="Rowan", name_color="#5a7bb5", himmel="nacht", arrow=1,
                         lines=["♪ Die Sterne summen leise mit … ♪", "Bleib doch noch ein Lied, ja?"]),
}
NUR_GOLDEN = {
    "umbruch": dict(name="Mira", name_color="#e07b39", arrow=1,
                    lines="Ich bin Mira und kümmere mich hier im Rathaus um fast alles. Nur wo der Stempel liegt, weiß ich "
                          "gerade nicht … Hast du ihn vielleicht gesehen? Er ist aus Holz und riecht nach Pflaumenkuchen."),
    "vier_antworten": dict(name="Otto", name_color="#4a4f6a", lines=["Krr! Was möchtest du verschicken?"], selected=3,
                           arrow=0, choices=["Einen Brief", "Ein Paket", "Etwas Glänzendes {stern}", "Nichts"]),
    "ohne_name": dict(name=None, name_color=None, arrow=1,
                      lines="Über {blatt} Blättern und Äpfeln: „Grüße“ – ÄÖÜäöüß … 1.234 {eichel}. Tüten, Vögel, AVA."),
    "eine_antwort": dict(name="Juniper", name_color="#5a8f4e", lines=["Hm …"], choices=["Weiter"], selected=0),
    "helles_schild": dict(name="Tau", name_color="#f4b8c8", arrow=0, lines=["Ganz helle Farben: dunkle Schrift, kräftiger Pfeil."]),
}
# Titel von Menüs: kurz, mit engem Rand, zu lang, ohne Figur
MENUETITEL = (("Kikos Laden", "#c0533a"), ("Stadtbericht von Holunderwiese", "#e07b39"),
              ("Stadt-Charta von Brombeermühlenwinkel", "#e07b39"), ("Melden (2/3)", None))
# Dazu mit Feldern: s = Symbol, w = Wahl, f = Feld, · = nichts (zeilenweise)
MENUEFELDER = (("Stadtmappe: Lindenhain", "#e07b39", "····s···· ·w·w·w·w· ····s····"),
               ("Kikos Laden", "#c0533a", "····s···· ·fffffff· ··fffff·· s·······s"),
               ("Kiko kauft an", "#c0533a", "fffffffff " * 5 + "s······ss"),
               ("Wohin soll die Reise gehen?", None, "···w·w··· ····s···· www······ ·w·w····· ········w ··w·s·w··"))


def _mit_symbolen(x, icons: dict[str, str]):
    if isinstance(x, list):
        return [_mit_symbolen(t, icons) for t in x]
    if isinstance(x, str):
        for name, ch in icons.items():
            x = x.replace("{" + name + "}", ch)
    return x


def main():
    layout = json.loads(LAYOUT.read_text("utf-8"))
    fonts = FontSet(ASSETS)
    comp = Composer(layout)
    out = ROOT / "dist" / "vorschau"
    out.mkdir(parents=True, exist_ok=True)
    golden, bilder = [], []
    for key, ex in (BEISPIELE | NUR_GOLDEN).items():
        ex = {k: _mit_symbolen(v, layout["icons"]) for k, v in ex.items()}
        art = ex.pop("himmel", None)
        text = ex["lines"] if isinstance(ex["lines"], str) else None
        segs = comp.frame(**ex)
        lines = comp.wrap(text) if text is not None else ex["lines"]
        golden.append({"id": key, "name": ex["name"], "name_color": ex["name_color"], "text": text,
                       "lines": lines, "choices": ex.get("choices"), "selected": ex.get("selected", 0),
                       "arrow": ex.get("arrow"), "segments": [list(sg) for sg in segs]})
        if art:
            for sc in (2, 3, 4):
                bild = render(segs, fonts, gui_w=270, gui_h=130, scale=sc, bg=szene(art, 270 * sc, 130 * sc)).convert("RGB")
                bild.save(out / f"{key}_gui{sc}.png")
            bilder.append(bild.crop((0, 0, bild.width, 114 * sc)))
    GOLDEN.parent.mkdir(parents=True, exist_ok=True)
    titel = Menuetitel(layout)
    menues = [{"titel": t, "farbe": f, "kurz": titel.kuerzen(t), "segments": [list(sg) for sg in titel.setze(t, f)]}
              for t, f in MENUETITEL]
    for t, f, plan in MENUEFELDER:
        reihen = plan.split()
        felder = {9 * r + c: {"s": "symbol", "w": "wahl", "f": "feld"}[z] for r, reihe in enumerate(reihen)
                  for c, z in enumerate(reihe) if z != "·"}
        menues.append({"titel": t, "farbe": f, "kurz": titel.kuerzen(t), "reihen": len(reihen), "felder": felder,
                       "segments": [list(sg) for sg in titel.setze(t, f, len(reihen), felder)]})
    GOLDEN.write_text(json.dumps({"frames": golden, "menues": menues}, ensure_ascii=True, indent=1) + "\n", "utf-8")
    from . import brett
    bretter = brett.vorschau(ROOT, ASSETS, LAYOUT, GOLDEN.parent / "brett-golden.json")
    # Fürs Handbuch: Text und Auswahl nebeneinander, das Brettchen in vier Tageszeiten (GUI-Größe 4)
    nebeneinander(bilder[:2], 2).save(ROOT / "docs" / "bilder" / "dialog.png", optimize=True)
    nebeneinander(bretter, 2).save(ROOT / "docs" / "bilder" / "brettchen.png", optimize=True)
    from . import menuebild
    menuebild.main()
    print("Golden-Dateien: hud-golden.json, brett-golden.json")
    print("Bilder: dist/vorschau/dialog_*.png und brett_*.png, docs/bilder/dialog.png und brettchen.png")


def nebeneinander(bilder: list[Image.Image], spalten: int, luft=12) -> Image.Image:
    b, h = bilder[0].size
    zeilen = math.ceil(len(bilder) / spalten)
    blatt = Image.new("RGB", (spalten * (b + luft) + luft, zeilen * (h + luft) + luft), (250, 244, 230))
    for i, x in enumerate(bilder):
        blatt.paste(x, (luft + i % spalten * (b + luft), luft + i // spalten * (h + luft)))
    return blatt


if __name__ == "__main__":
    main()
