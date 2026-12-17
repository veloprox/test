"""Dialog-HUD für Java: Schrift-Sheets, Rahmen-Glyphen, Font-JSONs und Layout fürs Plugin.

Die Dialogbox wird als Actionbar-Text angezeigt. Bitmap-Glyphen mit eigenem "ascent" verschieben
Teile nach oben/unten, Leerzeichen-Glyphen mit negativer Breite schieben den Stift zurück.

Regeln von Minecraft, die das Layout bestimmen:
  * Actionbar: Zeilen-Oberkante liegt 72 GUI-Pixel über dem unteren Bildschirmrand.
  * Bitmap-Glyphe: Oberkante = Zeile + 7 - ascent, und ascent <= height.
  * Vorschub einer Bitmap-Glyphe = (int)(0.5 + breite_texel * skala) + 1,
    breite_texel = rechteste nicht-transparente Spalte + 1.
Alle Zahlen landen in hud-layout.json, damit das Plugin exakt dieselben Breiten benutzt.
"""
from __future__ import annotations

import json
import math
import random
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from . import icons

HERE = Path(__file__).resolve().parent
FONT_FILE = HERE / "vendor" / "VarelaRound-Regular.ttf"

NS = "pfotenhain"
TS = 3            # Texel pro GUI-Pixel (Text)
GS = 2            # Texel pro GUI-Pixel (Grafik)
CELL = 13         # Zellhöhe der Textglyphen in px (3 Akzentraum + 7 Versal + 3 Unterlänge)
BASE = 10         # Grundlinie ab Zelloberkante in px
FONT_SIZE = 30    # Varela Round in Texeln → Versalhöhe 21 Texel = 7 px
SPACE_ADV = 3     # Wortabstand in px

ACTIONBAR_TOP = -72  # Oberkante der Actionbar-Zeile relativ zum unteren Rand


def ascent_for(cell_top: int) -> int:
    """ascent, damit die Oberkante der Glyphenzelle bei cell_top (relativ zum unteren Rand) liegt."""
    return ACTIONBAR_TOP + 7 - cell_top


# ---- Layout der Box (GUI-Pixel) -------------------------------------------------------------
PANEL_W, PANEL_H, PANEL_TOP = 236, 58, -86
LINE_CAPS = [-72, -60, -48]           # Oberkante der Großbuchstaben pro Zeile
TEXT_X, TEXT_W = 12, 210
PLATE_X, PLATE_TOP, PLATE_H, PLATE_PAD = 10, -93, 13, 6
ARROW_X, ARROW_TOPS = 221, (-37, -36)
CHOICE_BOTTOM, CHOICE_RIGHT = -80, PANEL_W - 8
CHOICE_LINE_H, CHOICE_MAX = 12, 4
CHOICE_PAD_L, CHOICE_PAD_R, CHOICE_CURSOR_GAP = 6, 7, 2
STRIPS = (1, 2, 4, 8, 16, 32)
CAP_W = 5

COLORS = {
    "text": "#4b3621",
    "choice": "#4b3621",
    "choice_selected": "#b4532a",
    "name": "#ffffff",
    "hint": "#9c7a5b",
}


def choice_caps_top(k_from_bottom: int) -> int:
    return -93 - CHOICE_LINE_H * k_from_bottom


def choice_panel_top(n: int) -> int:
    return choice_caps_top(n - 1) - 5


PADDED_CELL = ascent_for(choice_caps_top(CHOICE_MAX - 1) - 3)  # Zellhöhe der hohen Sheets (px)


# ---- Hilfen ---------------------------------------------------------------------------------
def mc_advance(img: Image.Image, scale: float) -> int:
    """Vorschub wie Minecraft ihn für eine Bitmap-Glyphe berechnet."""
    a = img.getchannel("A")
    w, h = img.size
    px = a.load()
    aw = 0
    for x in range(w - 1, -1, -1):
        if any(px[x, y] for y in range(h)):
            aw = x + 1
            break
    return int(0.5 + aw * scale) + 1


def _clean_alpha(img: Image.Image, cut=40, boost=1.2) -> Image.Image:
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < cut:
                px[x, y] = (0, 0, 0, 0)
            elif a < 255:
                px[x, y] = (r, g, b, min(255, int(a * boost)))
    return img


# ---- Textglyphen ----------------------------------------------------------------------------
def glyph_set() -> list[str]:
    chars = [chr(c) for c in range(0x21, 0x7F)]
    chars += [chr(c) for c in range(0xA1, 0x100) if c != 0xAD]
    chars += list("–—‘’‚“”„•…‹›€™")
    for name, (ch, _fn, _col) in icons.ICONS.items():
        if ch not in chars:
            chars.append(ch)
    return chars


@dataclass
class TextGlyph:
    ch: str
    img: Image.Image          # Tinte, Höhe CELL*TS, linksbündig ohne Rand
    colored: bool = False
    advance: int = 0
    lsb: int = 0
    cell: Image.Image | None = None


def render_text_glyphs() -> list[TextGlyph]:
    font = ImageFont.truetype(str(FONT_FILE), FONT_SIZE)
    icon_by_char = {ch: (name, colored) for name, (ch, _fn, colored) in icons.ICONS.items()}
    out = []
    H = CELL * TS
    for ch in glyph_set():
        if ch in icon_by_char:
            name, colored = icon_by_char[ch]
            ic = icons.render_icon(name, 9.0, TS)
            ink = Image.new("RGBA", (ic.width, H), (0, 0, 0, 0))
            ink.alpha_composite(ic, (0, (BASE - 8) * TS))  # 1 px über Versalhöhe bis 1 px unter Grundlinie
            bbox = ink.getbbox()
            ink = ink.crop((bbox[0], 0, bbox[2], H))
            out.append(TextGlyph(ch, ink, colored))
            continue
        best = None
        for frac in (0.0, 1 / 3, 2 / 3):
            canvas = Image.new("L", (FONT_SIZE * 3, H), 0)
            d = ImageDraw.Draw(canvas)
            d.text((FONT_SIZE + frac, BASE * TS), ch, font=font, fill=255, anchor="ls")
            bbox = canvas.getbbox()
            if bbox is None:
                break
            mask = canvas.crop((bbox[0], 0, bbox[2], H))
            score = abs(((mask.width % TS) or TS) - TS)  # 0, wenn die Breite ein Vielfaches von 3 ist
            if best is None or score < best[0]:
                best = (score, mask)
        if best is None:
            continue
        mask = best[1]
        ink = Image.new("RGBA", mask.size, (255, 255, 255, 0))
        ink.putalpha(mask)
        out.append(TextGlyph(ch, _clean_alpha(ink, cut=48, boost=1.35)))
    return out


def layout_glyph_cells(glyphs: list[TextGlyph]) -> int:
    """Setzt jede Glyphe in eine Zelle und sorgt für gleichmäßige Abstände.

    Minecraft rechnet den Vorschub aus der rechtesten sichtbaren Spalte (+1 px). Ein unsichtbares
    Marker-Pixel (Alpha 1) verlängert die Glyphe bei Bedarf, ein linker Rand zentriert die Tinte.
    Gibt die Zellbreite in Texeln zurück."""
    for g in glyphs:
        ink = g.img.width
        adv = max(2, round((ink + TS) / TS))
        while TS * adv - ink < 2:
            adv += 1
        free = TS * adv - ink
        g.lsb = {2: 0, 3: 1, 4: 1}.get(free, max(0, free - 3))
        g.advance = adv
    cw = max(g.advance for g in glyphs) * TS
    for g in glyphs:
        cell = Image.new("RGBA", (cw, CELL * TS), (0, 0, 0, 0))
        cell.alpha_composite(g.img, (g.lsb, 0))
        aw = g.lsb + g.img.width
        if aw < TS * g.advance - 4:
            cell.putpixel((TS * g.advance - 4, BASE * TS - 1), (255, 255, 255, 1))
        got = mc_advance(cell, 1.0 / TS)
        assert got == g.advance, (g.ch, got, g.advance)
        g.cell = cell
    return cw


def build_text_sheets(glyphs, cw, out_dir: Path):
    cols = 16
    rows = math.ceil(len(glyphs) / cols)
    normal = Image.new("RGBA", (cols * cw, rows * CELL * TS), (0, 0, 0, 0))
    hoch = Image.new("RGBA", (cols * cw, rows * PADDED_CELL * TS), (0, 0, 0, 0))
    grid = []
    for r in range(rows):
        row = ""
        for c in range(cols):
            i = r * cols + c
            if i < len(glyphs):
                g = glyphs[i]
                normal.alpha_composite(g.cell, (c * cw, r * CELL * TS))
                hoch.alpha_composite(g.cell, (c * cw, r * PADDED_CELL * TS))
                row += g.ch
            else:
                row += "\u0000"
        grid.append(row)
    out_dir.mkdir(parents=True, exist_ok=True)
    normal.save(out_dir / "text.png", optimize=True)
    hoch.save(out_dir / "text_hoch.png", optimize=True)
    return grid


# ---- Rahmen und Holz ------------------------------------------------------------------------
WOOD_D = (110, 74, 47)
WOOD = (150, 104, 66)
WOOD_H = (190, 140, 92)
PAPER = (252, 245, 228)
PAPER_EDGE = (240, 226, 196)


def _noise_strip(n, rng, octaves=3):
    vals = [0.0] * n
    for o in range(octaves):
        step = max(2, n // (4 * (o + 1) ** 2))
        pts = [rng.uniform(-1, 1) for _ in range(n // step + 2)]
        for i in range(n):
            t = i / step
            a, b = pts[int(t)], pts[int(t) + 1]
            f = t - int(t)
            f = f * f * (3 - 2 * f)
            vals[i] += (a + (b - a) * f) / (o + 1)
    return vals


def wooden_panel(w_px: int, h_px: int, seed: int, radius=6, frame=3, ruled: list[int] | None = None,
                 grain_x=True, shadow=True, deco=False) -> Image.Image:
    """Papierfläche mit Holzrahmen. Maße in GUI-Pixeln, Ausgabe in GS-Texeln."""
    rng = random.Random(seed)
    W, H = w_px * GS, h_px * GS
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sh = 2 * GS if shadow else 0
    body = (0, 0, W - 1 - sh // 2, H - 1 - sh // 2)
    if shadow:
        s = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(s).rounded_rectangle((sh // 2, sh, W - 1, H - 1), radius=radius * GS,
                                            fill=(60, 36, 18, 90))
        img.alpha_composite(s.filter(ImageFilter.GaussianBlur(1.2)))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(body, radius=radius * GS, fill=WOOD_D + (255,))
    inner = (body[0] + GS, body[1] + GS, body[2] - GS, body[3] - GS)
    d.rounded_rectangle(inner, radius=(radius - 1) * GS, fill=WOOD + (255,))
    # Maserung auf dem Rahmen
    px = img.load()
    grain = _noise_strip(W if grain_x else H, rng, 4)
    for y in range(H):
        for x in range(W):
            r, g, b, a = px[x, y]
            if a == 255 and (r, g, b) == WOOD:
                v = grain[x] if grain_x else grain[y]
                v += 0.35 * math.sin((y if grain_x else x) * 1.7 + v * 3)
                k = 1.0 + 0.10 * v
                px[x, y] = (int(min(255, r * k)), int(min(255, g * k)), int(min(255, b * k)), 255)
    # Lichtkante oben
    d.rounded_rectangle((inner[0] + GS, inner[1], inner[2] - GS, inner[1] + GS - 1),
                        radius=GS, fill=WOOD_H + (255,))
    paper = (body[0] + frame * GS, body[1] + frame * GS, body[2] - frame * GS, body[3] - frame * GS)
    d.rounded_rectangle((paper[0] - 1, paper[1] - 1, paper[2] + 1, paper[3] + 1),
                        radius=(radius - frame + 2) * GS, fill=WOOD_D + (255,))
    d.rounded_rectangle(paper, radius=(radius - frame + 2) * GS, fill=PAPER + (255,))
    # Papierstruktur und leichte Vignette
    cx0, cy0, cx1, cy1 = paper
    for y in range(cy0, cy1 + 1):
        for x in range(cx0, cx1 + 1):
            r, g, b, a = px[x, y]
            if (r, g, b) != PAPER:
                continue
            ex = min(x - cx0, cx1 - x) / GS
            ey = min(y - cy0, cy1 - y) / GS
            e = min(ex, ey)
            t = max(0.0, 1.0 - e / 4.0)
            n = rng.uniform(-2.5, 2.5)
            col = tuple(int(PAPER[i] + (PAPER_EDGE[i] - PAPER[i]) * t + n) for i in range(3))
            px[x, y] = col + (255,)
    if ruled:
        for ly in ruled:
            y = ly * GS
            for x in range(cx0 + 6 * GS, cx1 - 6 * GS):
                r, g, b, a = px[x, y]
                px[x, y] = (int(r * 0.93), int(g * 0.92), int(b * 0.90), 255)
    if deco:
        _decorate(img, paper, rng)
    return img


def _decorate(img: Image.Image, paper, rng):
    """Kleine Pfotenabdrücke unten rechts und ein Blattzweig oben rechts."""
    x0, y0, x1, y1 = paper
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    col = (150, 104, 66, 30)
    for i, (dx, dy, rot) in enumerate(((52, 4.5, -20), (41, 2.5, -10), (30, 4.5, -25))):
        cx = x1 - dx * GS
        cy = y1 - dy * GS
        s = GS * 0.75
        ld.ellipse((cx - 2.2 * s, cy - 1.0 * s, cx + 2.2 * s, cy + 2.6 * s), fill=col)
        for tx, ty in ((-2.6, -2.2), (-0.9, -3.6), (0.9, -3.6), (2.6, -2.2)):
            ld.ellipse((cx + (tx - 0.8) * s, cy + (ty - 0.9) * s, cx + (tx + 0.8) * s, cy + (ty + 0.9) * s), fill=col)
    img.alpha_composite(layer)
    # Blattzweig auf der rechten oberen Rahmenecke
    k = GS * 6
    leaf = Image.new("RGBA", (14 * k, 9 * k), (0, 0, 0, 0))
    l = ImageDraw.Draw(leaf)
    l.line([(1 * k, 7.5 * k), (5 * k, 5.2 * k), (9.5 * k, 4.6 * k)], fill=(96, 66, 40, 255), width=int(1.0 * k))
    for (cx, cy, ang, sc) in ((5.2, 3.0, -35, 1.0), (9.6, 3.2, 20, 1.05), (7.6, 7.0, 35, 0.8)):
        pts = []
        for t in range(32):
            a = 2 * math.pi * t / 32
            px_, py_ = 2.7 * math.cos(a) * sc, 1.25 * math.sin(a) * sc * (1 - 0.35 * math.cos(a))
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            pts.append(((cx + px_ * ca - py_ * sa) * k, (cy + px_ * sa + py_ * ca) * k))
        l.polygon(pts, fill=(52, 104, 48, 255))
        inner = [(cx * k + (x - cx * k) * 0.72, cy * k + (y - cy * k) * 0.62) for x, y in pts]
        l.polygon(inner, fill=(104, 172, 80, 255))
    leaf = leaf.resize((leaf.width // 6, leaf.height // 6), Image.Resampling.LANCZOS)
    img.alpha_composite(_clean_alpha(leaf, cut=70, boost=1.4), (x1 - 13 * GS, max(0, y0 - 6 * GS)))


def pill(w_px: int, h_px: int) -> Image.Image:
    """Namensschild in Graustufen (wird im Spiel mit der Farbe der Figur eingefärbt)."""
    W, H = w_px * GS, h_px * GS
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    r = H // 2
    d.rounded_rectangle((0, 0, W - 1, H - 1), radius=r, fill=(96, 96, 96, 255))
    d.rounded_rectangle((GS, GS, W - 1 - GS, H - 1 - GS), radius=r - GS, fill=(222, 222, 222, 255))
    d.rounded_rectangle((GS + 2, GS, W - 1 - GS - 2, GS + 2), radius=1, fill=(250, 250, 250, 255))
    d.rounded_rectangle((GS + 2, H - GS - 3, W - 1 - GS - 2, H - GS - 1), radius=1, fill=(196, 196, 196, 255))
    return img


def arrow_img() -> Image.Image:
    W, H = 7 * GS * 4, 6 * GS * 4
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    k = GS * 4
    d.polygon([(0.2 * k, 0.6 * k), (6.8 * k, 0.6 * k), (3.5 * k, 5.6 * k)], fill=(120, 60, 30, 255))
    d.polygon([(1.4 * k, 1.3 * k), (5.6 * k, 1.3 * k), (3.5 * k, 4.4 * k)], fill=(232, 128, 58, 255))
    img = img.resize((W // 4, H // 4), Image.Resampling.LANCZOS)
    return _clean_alpha(img)


# ---- Glyphen-Register ------------------------------------------------------------------------
@dataclass
class HudSheet:
    name: str
    height: int        # px (inkl. transparentem Rand unten)
    ascent: int
    cell_w: int        # Texel
    cells: list = field(default_factory=list)  # (char, Image)


class Hud:
    def __init__(self):
        self.next_char = 0xE000
        self.sheets: list[HudSheet] = []
        self.glyphs: dict[str, dict] = {}

    def sheet(self, name, height, ascent, pieces: list[tuple[str, Image.Image]]):
        cell_w = max(img.width for _, img in pieces)
        sheet = HudSheet(name, height, ascent, cell_w)
        for key, img in pieces:
            ch = chr(self.next_char)
            self.next_char += 1
            cell = Image.new("RGBA", (cell_w, height * GS), (0, 0, 0, 0))
            cell.alpha_composite(img, (0, 0))
            adv = mc_advance(cell, 1.0 / GS)
            sheet.cells.append((ch, cell))
            self.glyphs[key] = {"char": ch, "adv": adv, "width": img.width // GS}
        self.sheets.append(sheet)

    def write(self, tex_dir: Path) -> list[dict]:
        providers = []
        tex_dir.mkdir(parents=True, exist_ok=True)
        for s in self.sheets:
            img = Image.new("RGBA", (s.cell_w * len(s.cells), s.height * GS), (0, 0, 0, 0))
            for i, (_, cell) in enumerate(s.cells):
                img.alpha_composite(cell, (i * s.cell_w, 0))
            img.save(tex_dir / f"{s.name}.png", optimize=True)
            providers.append({"type": "bitmap", "file": f"{NS}:font/dialog/{s.name}.png",
                              "height": s.height, "ascent": s.ascent,
                              "chars": ["".join(ch for ch, _ in s.cells)]})
        return providers


def _cut_strips(full: Image.Image, prefix: str) -> list[tuple[str, Image.Image]]:
    """Schneidet ein waagerecht kachelbares Element in Kappen und Mittelstreifen."""
    W, H = full.size
    cap = CAP_W * GS
    pieces = [(f"{prefix}.l", full.crop((0, 0, cap, H))), (f"{prefix}.r", full.crop((W - cap, 0, W, H)))]
    col = full.crop((W // 2, 0, W // 2 + GS, H))
    for s in STRIPS:
        strip = Image.new("RGBA", (s * GS, H), (0, 0, 0, 0))
        for i in range(s):
            strip.alpha_composite(col, (i * GS, 0))
        pieces.append((f"{prefix}.m{s}", strip))
    return pieces


def _space_maps():
    neg, pos = {}, {}
    for i in range(11):
        neg[-(1 << i)] = chr(0xF800 + i)
        pos[1 << i] = chr(0xF820 + i)
    return neg, pos


def build(assets: Path, plugin_resources: Path) -> dict:
    """Erzeugt Texturen + Font-JSONs unter assets/pfotenhain und hud-layout.json fürs Plugin."""
    tex = assets / NS / "textures" / "font"
    fonts = assets / NS / "font" / "dialog"
    fonts.mkdir(parents=True, exist_ok=True)

    # Text
    glyphs = render_text_glyphs()
    cw = layout_glyph_cells(glyphs)
    grid = build_text_sheets(glyphs, cw, tex)
    advances = {g.ch: g.advance for g in glyphs}
    advances[" "] = SPACE_ADV
    advances[" "] = SPACE_ADV
    colored = sorted(g.ch for g in glyphs if g.colored)

    space_text = {"type": "space", "advances": {" ": SPACE_ADV, " ": SPACE_ADV}}

    def text_font(file, height, ascent):
        return {"providers": [space_text, {"type": "bitmap", "file": f"{NS}:font/{file}.png",
                                           "height": height, "ascent": ascent, "chars": grid}]}

    line_fonts = []
    for i, caps in enumerate(LINE_CAPS, 1):
        a = ascent_for(caps - (BASE - 7))
        assert a <= CELL, (i, a)
        _dump(fonts / f"z{i}.json", text_font("text", CELL, a))
        line_fonts.append(f"{NS}:dialog/z{i}")
    name_ascent = ascent_for(PLATE_TOP + (PLATE_H - 7) // 2 - (BASE - 7))
    _dump(fonts / "name.json", text_font("text_hoch", PADDED_CELL, name_ascent))
    choice_fonts = []
    for k in range(CHOICE_MAX):
        a = ascent_for(choice_caps_top(k) - (BASE - 7))
        assert a <= PADDED_CELL
        _dump(fonts / f"c{k + 1}.json", text_font("text_hoch", PADDED_CELL, a))
        choice_fonts.append(f"{NS}:dialog/c{k + 1}")

    # Grafik
    hud = Hud()
    panel = wooden_panel(PANEL_W, PANEL_H, seed=7, ruled=[c + 7 - PANEL_TOP for c in LINE_CAPS], deco=True)
    half = PANEL_W * GS // 2
    hud.sheet("panel", PANEL_H, ascent_for(PANEL_TOP),
              [("panel.0", panel.crop((0, 0, half, PANEL_H * GS))),
               ("panel.1", panel.crop((half, 0, PANEL_W * GS, PANEL_H * GS)))])
    plate_a = ascent_for(PLATE_TOP)
    hud.sheet("plate", plate_a, plate_a, _cut_strips(pill(2 * CAP_W + 8, PLATE_H), "plate"))
    for n in range(1, CHOICE_MAX + 1):
        top = choice_panel_top(n)
        h = CHOICE_BOTTOM - top
        a = ascent_for(top)
        full = wooden_panel(2 * CAP_W + 8, h, seed=11 + n, radius=4, frame=2, grain_x=False, shadow=False)
        hud.sheet(f"choice{n}", a, a, _cut_strips(full, f"choice{n}"))
    ar = arrow_img()
    hud.sheet("arrow0", ar.height // GS, ascent_for(ARROW_TOPS[0]), [("arrow.0", ar)])
    hud.sheet("arrow1", ar.height // GS, ascent_for(ARROW_TOPS[1]), [("arrow.1", ar)])

    neg, pos = _space_maps()
    space_hud = {"type": "space", "advances": {**{c: v for v, c in neg.items()}, **{c: v for v, c in pos.items()}}}
    providers = [space_hud] + hud.write(tex / "dialog")
    _dump(fonts / "hud.json", {"providers": providers})

    layout = {
        "version": 1,
        "fonts": {"hud": f"{NS}:dialog/hud", "lines": line_fonts, "name": f"{NS}:dialog/name",
                  "choices": choice_fonts},
        "spaces": {str(v): c for v, c in sorted({**neg, **pos}.items())},
        "advances": dict(sorted(advances.items())),
        "colored": colored,
        "icons": {name: ch for name, (ch, _f, _c) in icons.ICONS.items() if name.isascii()},
        "glyphs": hud.glyphs,
        "strips": list(STRIPS),
        "panel": {"width": PANEL_W, "pieces": ["panel.0", "panel.1"]},
        "text": {"x": TEXT_X, "width": TEXT_W, "lines": len(LINE_CAPS)},
        "plate": {"x": PLATE_X, "pad": PLATE_PAD, "cap": CAP_W},
        "arrow": {"x": ARROW_X, "frames": ["arrow.0", "arrow.1"]},
        "choices": {"right": CHOICE_RIGHT, "max": CHOICE_MAX, "pad_left": CHOICE_PAD_L,
                    "pad_right": CHOICE_PAD_R, "cursor": icons.ICONS["pfote"][0],
                    "cursor_gap": CHOICE_CURSOR_GAP, "cap": CAP_W},
        "colors": COLORS,
    }
    from . import brett  # erst hier: brett.py benutzt Teile dieses Moduls
    layout["brett"] = brett.build(assets, grid, space_hud, space_text, advances)
    plugin_resources.mkdir(parents=True, exist_ok=True)
    _dump(plugin_resources / "hud-layout.json", layout)
    return layout


def _dump(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=True, indent=1) + "\n", "utf-8")
