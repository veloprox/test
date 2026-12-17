"""Rendert die Dialogbox so, wie der Java-Client sie zeichnen würde (zum Prüfen ohne Spiel).

    python -m tools.pack.vorschau            # schreibt dist/vorschau/dialog_*.png und brett_*.png
                                             # sowie docs/bilder/brettchen.png

Liest die erzeugten Font-JSONs und PNGs wie Minecraft (Bitmap- und Space-Provider) und
benutzt denselben Aufbau-Algorithmus wie das Plugin (DialogFrameComposer).
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageDraw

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


# ---- Aufbau (gleicher Algorithmus wie im Plugin) -----------------------------------------------
class Composer:
    def __init__(self, layout: dict):
        self.L = layout
        self.adv = layout["advances"]
        self.spaces = {int(k): v for k, v in layout["spaces"].items()}
        self.segs: list[tuple[str, str, str]] = []
        self.pen = 0

    def text_width(self, s: str) -> int:
        return sum(self.adv.get(ch, self.adv["?"]) for ch in s)

    def emit(self, font, text, color, adv):
        self.segs.append((font, text, color))
        self.pen += adv

    def move_to(self, x: int):
        d = x - self.pen
        if d == 0:
            return
        out, rest = "", d
        for v in sorted((k for k in self.spaces if (k < 0) == (d < 0)), key=abs, reverse=True):
            while abs(rest) >= abs(v) and (rest < 0) == (v < 0):
                out += self.spaces[v]
                rest -= v
        assert rest == 0
        self.emit(self.L["fonts"]["hud"], out, "#ffffff", d)

    def hud(self, key, color="#ffffff"):
        g = self.L["glyphs"][key]
        self.emit(self.L["fonts"]["hud"], g["char"], color, g["adv"])

    def strip_row(self, prefix: str, x: int, width: int, color="#ffffff"):
        cap = self.L["plate"]["cap"]
        self.move_to(x)
        self.hud(f"{prefix}.l", color)
        self.move_to(x + cap)
        rest = width - 2 * cap
        for s in sorted(self.L["strips"], reverse=True):
            while rest >= s:
                self.hud(f"{prefix}.m{s}", color)
                rest -= s
                self.move_to(x + width - cap - rest)
        self.move_to(x + width - cap)
        self.hud(f"{prefix}.r", color)

    def text(self, font, s, color):
        parts, cur, cur_col = [], "", None
        colored = set(self.L["colored"])
        for ch in s:
            col = "#ffffff" if ch in colored else color
            if col != cur_col and cur:
                parts.append((cur, cur_col))
                cur = ""
            cur_col = col
            cur += ch
        if cur:
            parts.append((cur, cur_col))
        for txt, col in parts:
            self.emit(font, txt, col, self.text_width(txt))

    def wrap(self, text: str) -> list[str]:
        width = self.L["text"]["width"]
        lines, cur = [], ""
        for word in text.split(" "):
            cand = word if not cur else cur + " " + word
            if self.text_width(cand) <= width:
                cur = cand
            else:
                lines.append(cur)
                cur = word
        if cur:
            lines.append(cur)
        return lines

    def frame(self, name, name_color, lines, choices=None, selected=0, arrow=None):
        if isinstance(lines, str):
            lines = self.wrap(lines)
        L = self.L
        self.segs, self.pen = [], 0
        panel_start = 0
        for i, key in enumerate(L["panel"]["pieces"]):
            self.move_to(panel_start + i * (L["panel"]["width"] // len(L["panel"]["pieces"])))
            self.hud(key)
        end = self.pen
        if name:
            w = self.text_width(name) + 2 * L["plate"]["pad"]
            self.strip_row("plate", L["plate"]["x"], w, name_color)
            self.move_to(L["plate"]["x"] + L["plate"]["pad"])
            self.text(L["fonts"]["name"], name, L["colors"]["name"])
        for i, line in enumerate(lines[: L["text"]["lines"]]):
            self.move_to(L["text"]["x"])
            self.text(L["fonts"]["lines"][i], line, L["colors"]["text"])
        if arrow is not None:
            self.move_to(L["arrow"]["x"])
            self.hud(L["arrow"]["frames"][arrow])
        if choices:
            C = L["choices"]
            n = len(choices)
            cur_w = self.adv[C["cursor"]] + C["cursor_gap"]
            w = C["pad_left"] + cur_w + max(self.text_width(c) for c in choices) + C["pad_right"]
            x = C["right"] - w
            self.strip_row(f"choice{n}", x, w)
            for j, ch in enumerate(choices):
                font = L["fonts"]["choices"][n - 1 - j]
                if j == selected:
                    self.move_to(x + C["pad_left"])
                    self.text(font, C["cursor"], L["colors"]["choice_selected"])
                    self.move_to(x + C["pad_left"] + cur_w)
                    self.text(font, ch, L["colors"]["choice_selected"])
                else:
                    self.move_to(x + C["pad_left"] + cur_w)
                    self.text(font, ch, L["colors"]["choice"])
        self.move_to(end)
        return self.segs


def _rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def render(segs, fonts: FontSet, gui_w=427, gui_h=240, scale=3, bg=None, line_top=None) -> Image.Image:
    """line_top: Oberkante der Textzeile in GUI-Pixeln (Standard: Actionbar, 72 über dem unteren Rand)."""
    W, H = gui_w * scale, gui_h * scale
    img = bg.resize((W, H)) if bg is not None else _background(W, H)
    total = 0.0
    for font, text, _ in segs:
        f = fonts.font(font)
        total += sum(f[ch].advance for ch in text)
    k = math.ceil(total)
    x = gui_w // 2 + int(-k / 2)
    if line_top is None:
        line_top = gui_h - 72
    for font, text, color in segs:
        f = fonts.font(font)
        tint = _rgb(color)
        for ch in text:
            g = f[ch]
            if g.img is not None:
                sx = g.height / (g.img.height)
                w = max(1, round(g.img.width * sx * scale))
                h = max(1, round(g.img.height * sx * scale))
                cell = g.img.resize((w, h), Image.Resampling.NEAREST)
                if tint != (255, 255, 255):
                    r, gg, b, a = cell.split()
                    r = r.point(lambda v: v * tint[0] // 255)
                    gg = gg.point(lambda v: v * tint[1] // 255)
                    b = b.point(lambda v: v * tint[2] // 255)
                    cell = Image.merge("RGBA", (r, gg, b, a))
                top = line_top + 7 - g.ascent
                img.alpha_composite(cell, (round(x * scale), round(top * scale)))
            x += g.advance
    return img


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


def main():
    layout = json.loads(LAYOUT.read_text("utf-8"))
    fonts = FontSet(ASSETS)
    comp = Composer(layout)
    out = ROOT / "dist" / "vorschau"
    out.mkdir(parents=True, exist_ok=True)
    I = layout["icons"]
    examples = {
        "dialog_text": dict(name="Mira", name_color="#e07b39",
                            lines="Oh! Hallo, du musst die neue Bewohnerin sein! Willkommen in "
                                  f"Pfotenhain {I['pfote']} Ich bin Mira und kümmere mich hier im "
                                  "Rathaus um fast alles.", arrow=0),
        "dialog_auswahl": dict(name="Kiko", name_color="#c0533a",
                               lines=[f"Das macht dann 1.200 Eicheln {I['eichel']}.",
                                      "Möchtest du die Gießkanne kaufen?"],
                               choices=["Ja, gerne!", "Hmm, zu teuer…", "Was ist das?"], selected=0),
        "dialog_nacht": dict(name="Rowan", name_color="#5a7bb5",
                             lines=["♪ Die Sterne summen leise mit… ♪",
                                    "Bleib doch noch ein Lied, ja?"], arrow=1),
    }
    # Zusätzliche Bilder nur für den Golden-Test (Plugin-Composer muss exakt dasselbe bauen)
    golden_only = {
        "vier_antworten": dict(name="Otto", name_color="#4a4f6a",
                               lines=["Krr! Was möchtest du verschicken?"],
                               choices=["Einen Brief", "Ein Paket", f"Etwas Glänzendes {I['stern']}", "Nichts"],
                               selected=3),
        "ohne_name": dict(name=None, name_color=None,
                          lines=f"Über {I['blatt']} Blättern und Äpfeln: „Grüße“ – ÄÖÜäöüß… 1.234 {I['eichel']}",
                          arrow=1),
        "eine_antwort": dict(name="Juniper", name_color="#5a8f4e", lines=["Hm …"], choices=["Weiter"], selected=0),
    }
    golden = []
    for key, ex in list(examples.items()) + list(golden_only.items()):
        text = ex["lines"] if isinstance(ex["lines"], str) else None
        segs = comp.frame(**ex)
        lines = comp.wrap(text) if text is not None else ex["lines"]
        golden.append({"id": key, "name": ex["name"], "name_color": ex["name_color"], "text": text,
                       "lines": lines, "choices": ex.get("choices"), "selected": ex.get("selected", 0),
                       "arrow": ex.get("arrow"), "segments": [list(sg) for sg in segs]})
        if key in examples:
            for sc in (2, 3):
                render(segs, fonts, scale=sc).convert("RGB").save(out / f"{key}_gui{sc}.png")
    GOLDEN.parent.mkdir(parents=True, exist_ok=True)
    GOLDEN.write_text(json.dumps({"frames": golden}, ensure_ascii=True, indent=1) + "\n", "utf-8")
    print("Golden-Datei geschrieben:", GOLDEN)
    from . import brett
    brett.vorschau(ROOT, ASSETS, LAYOUT, GOLDEN.parent / "brett-golden.json")
    # Fürs Handbuch: das Brettchen am Tag und in der Nacht (GUI-Größe 3), ohne den Himmel drumherum
    tag, nacht = (Image.open(out / f"brett_{k}_gui3.png") for k in ("tag", "nacht"))
    mitte = tag.width // 2
    doku = Image.new("RGB", (2 * 500 + 24, 150), (46, 40, 52))
    for i, b in enumerate((tag, nacht)):
        doku.paste(b.crop((mitte - 250, 0, mitte + 250, 140)), (8 + i * 508, 5))
    doku.save(ROOT / "docs" / "bilder" / "brettchen.png")
    print("Brettchen: dist/vorschau/brett_*.png, docs/bilder/brettchen.png, Golden-Datei brett-golden.json")
    print("Vorschau geschrieben:", out)


if __name__ == "__main__":
    main()
