"""Setzt Dialogbox und Brettchen aus Glyphen zusammen, genau wie das Plugin im Spiel.

Gleicher Algorithmus wie dev.pfotenhain.dialog.hud.Stift und FrameComposer; Golden-Tests vergleichen
beide. Der Stift rechnet in Viertelpixeln ("teil" im Layout), alle Maße im Layout sind GUI-Pixel.
"""
from __future__ import annotations

WEISS = "#ffffff"


class Stift:
    """Reiht Glyphen aneinander und merkt sich, wo der Stift gerade steht."""

    def __init__(self, layout: dict, font: str, glyphs: dict, strips: list[int], strip: dict):
        self.L, self.font, self.glyphs, self.strip = layout, font, glyphs, strip
        self.strips = sorted(strips, reverse=True)
        self.T = layout["teil"]
        self.adv = layout["advances"]
        self.kern = {a: {b: int(v) for v, bs in w.items() for b in bs} for a, w in layout["kern"].items()}
        self.colored = set(layout["colored"])
        self.spaces = {int(k): v for k, v in layout["spaces"].items()}
        self.weiten = sorted(self.spaces, key=abs, reverse=True)
        self.segs: list[tuple[str, str, str]] = []
        self.pen = 0

    def neu(self):
        self.segs, self.pen = [], 0

    # ---- Breiten ----------------------------------------------------------------------------
    def _kern(self, s: str, i: int) -> int:
        return self.kern.get(s[i], {}).get(s[i + 1], 0) if i + 1 < len(s) else 0

    def breite(self, s: str) -> int:
        """Breite in Viertelpixeln, mit Unterschneidung."""
        return sum(self.adv.get(ch, self.adv["?"])[0] + self._kern(s, i) for i, ch in enumerate(s))

    def px(self, s: str) -> int:
        """Breite in ganzen GUI-Pixeln, aufgerundet."""
        return -(-self.breite(s) // self.T)

    # ---- Setzen -----------------------------------------------------------------------------
    def emit(self, font, text, color, adv):
        self.segs.append((font, text, color))
        self.pen += adv

    def abstand(self, d: int) -> str:
        out, rest = "", d
        for v in self.weiten:
            while abs(rest) >= abs(v) and (rest < 0) == (v < 0) and rest:
                out += self.spaces[v]
                rest -= v
        assert rest == 0
        return out

    def zu(self, x: int):
        """Stift auf x (Viertelpixel) setzen."""
        if x != self.pen:
            self.emit(self.font, self.abstand(x - self.pen), WEISS, x - self.pen)

    def bild(self, key: str, x: int, color=WEISS):
        """Bildstück mit der linken Kante bei x (GUI-Pixel)."""
        self.zu(x * self.T)
        g = self.glyphs[key]
        self.emit(self.font, g["char"], color, g["adv"] * self.T)

    def streifen(self, name: str, x: int, w: int, color=WEISS):
        """Element aus Enden und Streifen, das von x bis x + w reicht (GUI-Pixel)."""
        cap, rand = self.strip[name]["cap"], self.strip[name]["rand"]
        links, rechts = x - rand, x + w + rand
        self.bild(f"{name}.l", links, color)
        rest = rechts - links - 2 * cap
        for s in self.strips:
            while rest >= s:
                self.bild(f"{name}.m{s}", rechts - cap - rest, color)
                rest -= s
        self.bild(f"{name}.r", rechts - cap, color)

    def text(self, font: str, s: str, x: int, color: str):
        """Text ab x (Viertelpixel). Farbige Symbole behalten ihre Farbe."""
        self.zu(x - self.L["vorlauf"])
        cur, cur_col, adv = "", None, 0
        for i, ch in enumerate(s):
            col = WEISS if ch in self.colored else color
            if col != cur_col and cur:
                self.emit(font, cur, cur_col, adv)
                cur, adv = "", 0
            cur_col = col
            breite, rest = self.adv.get(ch, self.adv["?"])
            kern = self._kern(s, i)
            cur += ch
            if rest + kern:
                cur += self.abstand(rest + kern)
            adv += breite + kern
        if cur:
            self.emit(font, cur, cur_col, adv)


def namensfarbe(schild: str) -> str:
    """Schriftfarbe für ein Namensschild: weiß, auf hellen Farben ein sehr dunkler Ton derselben Farbe."""
    r, g, b = (int(schild[i:i + 2], 16) for i in (1, 3, 5))
    if 299 * r + 587 * g + 114 * b < 168000:
        return WEISS
    return "#%02x%02x%02x" % (r * 38 // 100, g * 34 // 100, b * 34 // 100)


def kraeftig(farbe: str) -> str:
    """Helle Farben etwas dunkler, damit der Pfeil auf der hellen Blase gut zu sehen ist."""
    r, g, b = (int(farbe[i:i + 2], 16) for i in (1, 3, 5))
    hell = 299 * r + 587 * g + 114 * b
    if hell <= 145000:
        return farbe
    return "#%02x%02x%02x" % (r * 145000 // hell, g * 145000 // hell, b * 145000 // hell)


class Composer:
    """Baut ein Bild der Dialogbox als Liste von (Schrift, Text, Farbe)."""

    def __init__(self, layout: dict):
        self.L = layout
        self.s = Stift(layout, layout["fonts"]["hud"], layout["glyphs"], layout["strips"], layout["strip"])

    def wrap(self, text: str) -> list[str]:
        breite = self.L["text"]["width"] * self.s.T
        lines, cur = [], ""
        for word in text.split(" "):
            cand = word if not cur else cur + " " + word
            if self.s.breite(cand) <= breite:
                cur = cand
            else:
                lines.append(cur)
                cur = word
        if cur:
            lines.append(cur)
        return lines

    def frame(self, name, name_color, lines, choices=None, selected=0, arrow=None):
        """arrow: Phase der Bewegung (0 oder 1) für Weiter-Pfeil und Zeiger, None ohne Pfeil."""
        if isinstance(lines, str):
            lines = self.wrap(lines)
        L, s, T, F = self.L, self.s, self.s.T, self.L["colors"]
        s.neu()
        farbe = name_color or F["ohne"]
        for key, x in L["panel"]["back"]:
            s.bild(key, x, farbe)
        for key, x in L["panel"]["front"]:
            s.bild(key, x)
        if name:
            P = L["plate"]
            w = s.px(name) + 2 * P["pad"]
            s.streifen("schild_rand", P["x"], w)
            s.streifen("schild", P["x"], w, farbe)
            s.text(L["fonts"]["name"], name, P["x"] * T + (w * T - s.breite(name)) // 2, namensfarbe(farbe))
        for i, line in enumerate(lines[: L["text"]["lines"]]):
            s.text(L["fonts"]["lines"][i], line, L["text"]["x"] * T, F["text"])
        if choices:
            C = L["choices"]
            n = min(len(choices), C["max"])
            choices = choices[:n]
            w = max(C["min"], C["pad_left"] + max(s.px(c) for c in choices) + C["pad_right"])
            x = C["right"] - w
            s.streifen(f"antwort{n}_hinten", x, w, farbe)
            s.streifen(f"antwort{n}_vorn", x, w)
            if 0 <= selected < n:
                k = n - selected
                s.streifen(f"band{k}", x + C["band"], w - 2 * C["band"])
                s.bild(f"zeiger{k}", x + C["pointer"] + (C["step"] if arrow == 1 else 0))
            for j, c in enumerate(choices):
                s.text(L["fonts"]["choices"][n - 1 - j], c, (x + C["pad_left"]) * T,
                       F["choice_selected"] if j == selected else F["choice"])
        elif arrow is not None:
            s.bild(L["arrow"]["frames"][arrow], L["arrow"]["x"], kraeftig(farbe))
        s.zu(L["panel"]["width"] * T)
        return s.segs


def aufhellen(farbe: str, creme: str, prozent: int) -> str:
    """Mischt so viel Prozent Creme in eine Farbe."""
    kanal = lambda i: (int(farbe[i:i + 2], 16) * (100 - prozent) + int(creme[i:i + 2], 16) * prozent + 50) // 100
    return "#%02x%02x%02x" % (kanal(1), kanal(3), kanal(5))


class Menuetitel:
    """Titel eines Menüs: Namensschild und dazu die Felder (dev.pfotenhain.dialog.hud.MenueTitel).

    Belegte Felder haben eine von drei Arten: "feld" (eine Mulde, für alles, was man nehmen oder hineinlegen
    kann), "wahl" (eine große Kachel zum Anklicken, wenn rundherum Platz ist) und "symbol" (nur das Bild: runde
    Knöpfe und Hinweise)."""

    GROSS = {"symbol": 16, "feld": 18}

    def __init__(self, layout: dict):
        self.L, self.M = layout, layout["menue"]
        self.s = Stift(layout, self.M["fonts"]["schild"], layout["glyphs"] | self.M["glyphs"], layout["strips"], layout["strip"])

    def arten(self, reihen: int, felder: dict[int, str]) -> dict[int, str]:
        """Entscheidet für jede "wahl", ob sie eine "kachel" wird oder ein gewöhnliches "feld"."""
        eng = {slot // 9 for slot, art in felder.items() if art == "wahl" and self._stoesst_an(slot, reihen, felder)}
        return {slot: art if art != "wahl" else "feld" if slot // 9 in eng else "kachel" for slot, art in felder.items()}

    def _stoesst_an(self, slot: int, reihen: int, felder: dict[int, str]) -> bool:
        if slot // 9 == reihen - 1 and slot % 9 < 3:
            return True             # darunter steht „Inventar“
        for anderer, art in felder.items():
            if anderer == slot:
                continue
            halb = (self.M["kachel"] + self.GROSS.get(art, self.M["kachel"])) // 2
            x = halb - 18 * abs(anderer % 9 - slot % 9)
            y = halb - 18 * abs(anderer // 9 - slot // 9)
            # ein Symbol darf schräg daneben stehen: Die Ecken der Kachel sind rund
            if x > 0 and y > 0 and (art != "symbol" or max(x, y) > 4):
                return True
        return False

    def _felder(self, farbe: str, reihen: int, felder: dict[int, str]):
        s, M = self.s, self.M
        arten = self.arten(reihen, felder)
        offen = [r for r in range(reihen) if any(arten.get(9 * r + c) != "feld" for c in range(9))]
        for r in offen:
            s.bild(f"leer{r}", M["feld_x"])
        for slot in sorted(arten):
            r, x = slot // 9, M["feld_x"] + 18 * (slot % 9)
            if arten[slot] == "kachel":
                x -= (M["kachel"] - 18) // 2
                s.bild(f"kachel_rand{r}", x, aufhellen(farbe, M["creme"], M["hell"]["rand"]))
                s.bild(f"kachel{r}", x, aufhellen(farbe, M["creme"], M["hell"]["flaeche"]))
            elif arten[slot] == "feld" and r in offen:
                s.bild(f"feld{r}", x)

    def kuerzen(self, titel: str) -> str:
        """Der Titel, nötigenfalls mit … am Ende, damit das Schild auf das Menü passt."""
        platz = (self.M["max"] - 2 * self.M["pad_eng"]) * self.s.T
        if self.s.breite(titel) <= platz:
            return titel
        while titel and self.s.breite(titel.rstrip() + "…") > platz:
            titel = titel[:-1]
        return titel.rstrip() + "…"

    def setze(self, titel: str, farbe: str | None = None, reihen: int = 0, felder: dict[int, str] | None = None):
        """felder: Feldnummer → Art; ohne Angabe bleiben alle Felder zu sehen."""
        s, M, T = self.s, self.M, self.s.T
        s.neu()
        farbe = farbe or M["farbe"]
        if felder is not None:
            self._felder(farbe, reihen, felder)
        titel = self.kuerzen(titel)
        breit = s.px(titel)
        w = breit + 2 * (M["pad"] if breit + 2 * M["pad"] <= M["max"] else M["pad_eng"])
        s.streifen("schild_rand", M["x"], w)
        s.streifen("schild", M["x"], w, farbe)
        s.text(M["fonts"]["text"], titel, M["x"] * T + (w * T - s.breite(titel)) // 2, namensfarbe(farbe))
        return s.segs
