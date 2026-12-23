"""Die Häuser der Lindengasse als Baupläne: schreibt plugin/src/main/resources/lindengasse.yml und die
englischen Namen und Schilder nach plugin/src/main/resources/sprache/en/lindengasse.yml.

    python3 tools/lindengasse.py

Die Pläne entstehen hier aus einfachen Bausteinen (Wände, Fenster, Dächer), damit Kanten gerade und
Dächer gleichmäßig werden. Ergebnis ist das normale Format der Stadtprojekte (Zeichen und Schichten),
das Admins auch von Hand ändern können. Achtung: Ein neuer Lauf überschreibt solche Änderungen.

Koordinaten im Plan: x von West nach Ost, z von Nord nach Süd, y = Schicht (0 = Bodenhöhe).
Vorne ist immer Süden (die letzte Reihe); das Plugin dreht jedes Haus zur Gasse.
Zäune, Glasscheiben und Mauern ohne Angaben in eckigen Klammern verbinden sich am Ende von selbst mit
ihren Nachbarn. Eine Vorschau zeichnet der Test LindengasseVorschauTest (plugin/build/lindengasse/).
"""
from __future__ import annotations

import math
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[1]
ZIEL = ROOT / "plugin" / "src" / "main" / "resources" / "lindengasse.yml"
ZIEL_EN = ROOT / "plugin" / "src" / "main" / "resources" / "sprache" / "en" / "lindengasse.yml"

# Zeichen, die das Skript selbst vergibt. 1 bis 5 bleiben frei: Diese Schilder beschreibt das Plugin.
POOL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!#$%*+,-/:;<=>?[]^_`{|}~()'06789"
DYNAMISCH = "12345"
# Plätze der Figuren: @ für die erste, & für eine zweite (z. B. Momo neben Kiko)
FIGUREN = "@&"
SEITEN = (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0))

# Woran Zäune, Scheiben und Mauern nicht andocken: Pflanzen, kleine und halbe Blöcke
PFLANZEN = {"dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip",
            "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "sunflower", "lilac",
            "rose_bush", "peony", "short_grass", "tall_grass", "fern", "large_fern", "sugar_cane", "bamboo",
            "torchflower", "dead_bush", "wildflowers", "pink_petals", "air", "water", "lava", "cobweb"}
NICHT_VOLL = ("stairs", "slab", "fence", "_wall", "pane", "iron_bars", "door", "sign", "lantern", "torch", "pot",
              "carpet", "button", "pressure_plate", "_bed", "chain", "campfire", "bell", "leaves", "rail", "ladder",
              "scaffolding", "banner", "candle", "cake", "brewing_stand", "cauldron", "lily_pad", "head", "skull",
              "anvil", "grindstone", "lectern", "hopper", "chest", "_rod", "dirt_path", "farmland", "honey_block",
              "snow", "stonecutter", "enchanting_table", "daylight_detector", "lever", "vine", "pumpkin", "melon",
              "shulker", "barrier", "sapling", "bush", "azalea", "flower", "tulip", "fern")


def mc(block: str) -> str:
    return block if block.startswith("minecraft:") else "minecraft:" + block


def art(block: str) -> str:
    """Name ohne Namensraum und Zustände: "minecraft:oak_stairs[facing=north]" → "oak_stairs"."""
    return block.removeprefix("minecraft:").split("[", 1)[0]


def zustand(block: str, schluessel: str) -> str | None:
    if "[" not in block:
        return None
    for teil in block[block.index("[") + 1:-1].split(","):
        k, _, v = teil.partition("=")
        if k == schluessel:
            return v
    return None


def voll(name: str) -> bool:
    if name in ("grass_block", "bamboo_block", "stripped_bamboo_block", "bamboo_planks", "bamboo_mosaic"):
        return True
    return name not in PFLANZEN and not any(t in name for t in NICHT_VOLL)


def verbinder(name: str) -> str | None:
    if name.endswith("_fence"):
        return "zaun"
    if name.endswith("glass_pane") or name == "iron_bars":
        return "scheibe"
    if name.endswith("_wall"):
        return "mauer"
    return None


def haengt_an(sorte: str, nachbar: str, richtung: str) -> bool:
    n = art(nachbar)
    if n.endswith("_fence_gate"):
        quer = zustand(nachbar, "facing") in ("north", "south")
        return sorte != "scheibe" and quer == (richtung in ("east", "west"))
    andere = verbinder(n)
    if sorte == "zaun":
        return andere == "zaun" or voll(n)
    return andere in ("scheibe", "mauer") or voll(n)


class Plan:
    def __init__(self, hid: str, name: str, breite: int, tiefe: int, hoehe: int = 32, figur: str = "",
                 name_en: str = ""):
        self.id, self.name, self.name_en = hid, name, name_en or name
        self.figuren: dict[str, str] = {"@": figur} if figur else {}
        self.W, self.D, self.H = breite, tiefe, hoehe
        self.g = [[[" "] * breite for _ in range(tiefe)] for _ in range(hoehe)]
        self.pal: dict[str, str] = {}
        self.zu: dict[str, str] = {}
        self.schilder: dict[str, list[str]] = {}
        self.schilder_en: dict[str, list[str]] = {}
        self.waende: dict[str, dict] = {}

    def _frei(self, wunsch: str | None = None) -> str:
        if wunsch and wunsch in POOL and wunsch not in self.pal:
            return wunsch
        for ch in POOL:
            if ch not in self.pal:
                return ch
        raise RuntimeError(f"{self.id}: zu viele verschiedene Blöcke")

    def z(self, block: str) -> str:
        """Das Zeichen eines Blocks; neue Blöcke bekommen das nächste freie Zeichen."""
        if len(block) == 1:
            assert block in " ." + FIGUREN or block in self.pal, (self.id, block)
            return block
        block = mc(block)
        if block not in self.zu:
            ch = self._frei()
            self.pal[ch] = block
            self.zu[block] = ch
        return self.zu[block]

    def eigen(self, block: str, ch: str | None = None) -> str:
        """Ein eigenes Zeichen, auch wenn derselbe Block schon eins hat (für Schilder mit eigenem Text)."""
        ch = ch or self._frei()
        assert ch not in self.pal, (self.id, ch)
        self.pal[ch] = mc(block)
        return ch

    def s(self, x: int, y: int, z: int, block: str):
        assert 0 <= x < self.W and 0 <= y < self.H and 0 <= z < self.D, (self.id, x, y, z, block)
        self.g[y][z][x] = self.z(block)

    def f(self, x1, y1, z1, x2, y2, z2, block: str):
        ch = self.z(block)
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                for x in range(min(x1, x2), max(x1, x2) + 1):
                    self.s(x, y, z, ch)

    def ring(self, x1, z1, x2, z2, y1, y2, block: str):
        """Wände rund um das Rechteck (einschließlich der Ecken)."""
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                self.s(x, y, z1, block)
                self.s(x, y, z2, block)
            for z in range(z1, z2 + 1):
                self.s(x1, y, z, block)
                self.s(x2, y, z, block)

    def get(self, x, y, z) -> str:
        return self.g[y][z][x]

    def block(self, x, y, z) -> str | None:
        if not (0 <= x < self.W and 0 <= y < self.H and 0 <= z < self.D):
            return None
        ch = self.g[y][z][x]
        return None if ch in " ." + FIGUREN else self.pal[ch]

    def schild(self, x, y, z, block: str, zeilen: list[str], ch: str | None = None,
               en: list[str] | None = None) -> str:
        """Ein Schild mit bis zu vier Zeilen (je höchstens 15 Zeichen), dazu die englische Fassung."""
        en = list(zeilen) if en is None else en
        for t in (zeilen, en):
            assert len(t) <= 4 and all(len(z_) <= 15 for z_ in t), (self.id, t)
        ch = self.eigen(block, ch)
        self.schilder[ch] = list(zeilen) + [""] * (4 - len(zeilen))
        self.schilder_en[ch] = list(en) + [""] * (4 - len(en))
        self.s(x, y, z, ch)
        return ch

    def figur(self, x, y, z, npc: str, ch: str = "@"):
        """Der Platz einer Figur: Sie steht hier und schaut nach vorn (zur Gasse)."""
        assert ch in FIGUREN and self.figuren.get(ch, npc) == npc, (self.id, ch)
        self.figuren[ch] = npc
        self.s(x, y, z, ch)

    def wand(self, art_: str, x: float, y: float, z: float, blick: str, pro_reihe: int = 8):
        """Eine Ausstellungswand im Museum. (x, y, z) ist die Mitte des ersten Stücks (unten links, vom
        Betrachter aus) in Blockeinheiten des Plans, blick die Richtung, in die man auf die Wand schaut. Die
        Stücke reihen sich nach rechts (1,3 Blöcke Abstand), die Reihen stapeln sich nach oben (1,45 Blöcke)."""
        assert blick in ("north", "east", "south", "west"), blick
        self.waende[art_] = {"x": x, "y": y, "z": z, "blick": blick, "pro_reihe": pro_reihe}

    def verbinden(self):
        """Zäune, Scheiben und Mauern ohne Zustände an ihre Nachbarn anschließen."""
        neu = {}
        for y in range(self.H):
            for z in range(self.D):
                for x in range(self.W):
                    b = self.block(x, y, z)
                    if b is None or "[" in b:
                        continue
                    sorte = verbinder(art(b))
                    if not sorte:
                        continue
                    seiten = [r for r, dx, dz in SEITEN
                              if (nb := self.block(x + dx, y, z + dz)) is not None and haengt_an(sorte, nb, r)]
                    if sorte == "mauer":
                        gerade = set(seiten) in ({"north", "south"}, {"east", "west"})
                        teile = [f"{r}={'low' if r in seiten else 'none'}" for r, _, _ in SEITEN]
                        teile.append(f"up={'false' if gerade else 'true'}")
                    else:
                        teile = [f"{r}=true" for r in seiten]
                    neu[(x, y, z)] = b + ("[" + ",".join(teile) + "]" if teile else "")
        for (x, y, z), b in neu.items():
            self.s(x, y, z, b)

    def pfade(self):
        """Unter einem Block bleibt ein Trampelpfad nicht lange einer: Dort liegt gleich Erde."""
        for y in range(self.H - 1):
            for z in range(self.D):
                for x in range(self.W):
                    oben = self.block(x, y + 1, z)
                    if self.block(x, y, z) == "minecraft:dirt_path" and oben and art(oben) not in PFLANZEN:
                        self.s(x, y, z, "dirt")

    def schichten(self) -> list[list[str]]:
        schichten = [["".join(r) for r in schicht] for schicht in self.g]
        while len(schichten) > 2 and all(not r.strip() for r in schichten[-1]):
            schichten.pop()
        return schichten


# ---- Bausteine -------------------------------------------------------------------------------------
def tuer(p: Plan, x, y, z, holz: str, facing="north", hinge="left"):
    p.s(x, y, z, f"{holz}_door[facing={facing},half=lower,hinge={hinge}]")
    p.s(x, y + 1, z, f"{holz}_door[facing={facing},half=upper,hinge={hinge}]")


def laden(p: Plan, x, y1, y2, z, holz: str, facing="south"):
    """Fensterladen: offene Falltür, ihre Platte liegt an der Wand hinter ihr (der Seite gegenüber von facing)."""
    p.f(x, y1, z, x, y2, z, f"{holz}_trapdoor[facing={facing},half=bottom,open=true]")


def kasten(p: Plan, x, y, z, holz: str, blume: str):
    """Blumenkasten vor einem Fenster: Falltür oben in der Zelle, der Topf steht darüber."""
    p.s(x, y, z, f"{holz}_trapdoor[facing=south,half=top,open=false]")
    p.s(x, y + 1, z, blume)


def laterne(p: Plan, x, y, z, haengend=True):
    p.s(x, y, z, f"lantern[hanging={'true' if haengend else 'false'}]")


def schornstein(p: Plan, x, z, y1, y2, stein="bricks"):
    p.f(x, y1, z, x, y2, z, stein)
    p.s(x, y2 + 1, z, "campfire[facing=south,lit=true,signal_fire=false]")


def tisch(p: Plan, x, z, holz="spruce", y=1, stuehle="wo"):
    """Tisch aus einem Zaunpfosten (verbindet sich nie) mit Druckplatte; Stühle (Treppen) nach Wahl im
    Westen, Osten, Norden oder Süden."""
    p.s(x, y, z, f"{holz}_fence[east=false,north=false,south=false,west=false]")
    p.s(x, y + 1, z, f"{holz}_pressure_plate")
    for k, dx, dz, f in (("w", -1, 0, "west"), ("o", 1, 0, "east"), ("n", 0, -1, "north"), ("s", 0, 1, "south")):
        if k in stuehle:
            p.s(x + dx, y, z + dz, f"{holz}_stairs[facing={f},half=bottom]")


def dach_x(p: Plan, x1, x2, z1, z2, y0, stoff: str, giebel: str | None = None, gx=(), first: str | None = None):
    """Satteldach mit First von West nach Ost. Die Reihen z1 (Nordhang) und z2 (Südhang) liegen auf Schicht y0
    neben der Wandkrone, jede weitere Reihe eins höher und eins weiter innen. Die Giebelwände bei den x-Werten in
    gx werden ab der zweiten Reihe mit `giebel` gefüllt. Gibt die Schicht des Firsts zurück."""
    nord, sued = f"{stoff}_stairs[facing=south,half=bottom]", f"{stoff}_stairs[facing=north,half=bottom]"
    a, b, y = z1, z2, y0
    while a < b:
        for x in range(x1, x2 + 1):
            p.s(x, y, a, nord)
            p.s(x, y, b, sued)
        if giebel and y > y0:
            for g in gx:
                if a + 1 <= b - 1:
                    p.f(g, y, a + 1, g, y, b - 1, giebel)
        a, b, y = a + 1, b - 1, y + 1
    if a == b:
        p.f(x1, y, a, x2, y, a, first or f"{stoff}_slab[type=bottom]")
        return y
    return y - 1


def dach_z(p: Plan, x1, x2, z1, z2, y0, stoff: str, giebel: str | None = None, gz=(), first: str | None = None):
    """Satteldach mit First von Nord nach Süd (Giebel zur Gasse): Spalten x1 (Westhang) und x2 (Osthang)."""
    west, ost = f"{stoff}_stairs[facing=east,half=bottom]", f"{stoff}_stairs[facing=west,half=bottom]"
    a, b, y = x1, x2, y0
    while a < b:
        for z in range(z1, z2 + 1):
            p.s(a, y, z, west)
            p.s(b, y, z, ost)
        if giebel and y > y0:
            for g in gz:
                if a + 1 <= b - 1:
                    p.f(a + 1, y, g, b - 1, y, g, giebel)
        a, b, y = a + 1, b - 1, y + 1
    if a == b:
        p.f(a, y, z1, a, y, z2, first or f"{stoff}_slab[type=bottom]")
        return y
    return y - 1


def rahmen(p: Plan, zellen: set[tuple[int, int, int]], block: str, nur: str):
    """Rahmen um eine Fensterfläche in einer Wand (auch schräg), aber nur dort, wo bisher `nur` steht."""
    eben_z = len({c[2] for c in zellen}) == 1
    for x, y, z in zellen:
        for d in (-1, 0, 1):
            for dy in (-1, 0, 1):
                n = (x + d, y + dy, z) if eben_z else (x, y + dy, z + d)
                if n not in zellen and p.block(*n) == mc(nur):
                    p.s(*n, block)


# ---- Bahnhof ---------------------------------------------------------------------------------------
def bahnhof() -> Plan:
    """Kleiner Ziegelbahnhof. Hinten (Norden) der Bahnsteig, vorn (Süden) die Gasse."""
    p = Plan("bahnhof", "Bahnhof Lindengasse", 15, 9, name_en="Linden Lane Station")
    pfl = "polished_andesite"
    p.f(0, 0, 0, 14, 0, 1, pfl)
    p.f(0, 0, 7, 14, 0, 8, pfl)
    p.f(2, 0, 2, 12, 0, 6, "stone_bricks")
    p.f(3, 0, 3, 11, 0, 5, "spruce_planks")
    # Halle x 2..12, z 2..6: Sockel und Fenstersturz aus Stein, dazwischen Ziegel, darüber der Kniestock
    p.ring(2, 2, 12, 6, 1, 1, "stone_bricks")
    p.ring(2, 2, 12, 6, 2, 3, "bricks")
    p.ring(2, 2, 12, 6, 4, 4, "stone_bricks")
    p.ring(2, 2, 12, 6, 5, 5, "bricks")
    for x in (2, 12):
        for z in (2, 6):
            p.f(x, 1, z, x, 5, z, "stone_bricks")
    p.f(3, 1, 3, 11, 4, 5, ".")
    p.f(3, 5, 3, 11, 5, 5, "spruce_planks")
    for z in (2, 6):
        for x in (4, 5, 9, 10):
            p.f(x, 2, z, x, 3, z, "glass_pane")
    for x in (2, 12):
        p.f(x, 2, 4, x, 3, 4, "glass_pane")
    tuer(p, 7, 1, 2, "spruce", "south")
    tuer(p, 7, 1, 6, "spruce", "north")
    p.s(7, 3, 2, "stone_bricks")
    p.s(7, 3, 6, "stone_bricks")
    # drinnen: Bänke an den Stirnseiten, Blumen unter den Fenstern, Laterne
    for z in (3, 5):
        p.s(3, 1, z, "spruce_stairs[facing=west,half=bottom]")
        p.s(11, 1, z, "spruce_stairs[facing=east,half=bottom]")
    p.s(3, 1, 4, "potted_azure_bluet")
    p.s(11, 1, 4, "potted_red_tulip")
    laterne(p, 7, 4, 4)
    # Bahnsteigdach (Norden) und Vordach (Süden) auf Pfosten
    for x in (1, 13):
        p.f(x, 1, 0, x, 3, 0, "spruce_fence")
        p.f(x, 1, 8, x, 3, 8, "spruce_fence")
    p.f(0, 4, 0, 14, 4, 1, "dark_oak_slab[type=top]")
    p.f(0, 4, 7, 14, 4, 8, "dark_oak_slab[type=top]")
    # Querbalken unter den Dächern: Sie liegen auf den Pfosten, und an ihnen hängen Laternen und Glocke
    # (unter einer oberen Stufe hinge beides mit einem halben Block Abstand in der Luft). Das Zeichen ist fest
    # vergeben, damit sich die Zeichen der Schilder nicht verschieben (sprache/en/lindengasse.yml nennt sie).
    balken = p.eigen("stripped_dark_oak_log[axis=z]", "a")
    for x in (1, 4, 10, 13):
        p.f(x, 4, 0, x, 4, 1, balken)
        p.f(x, 4, 7, x, 4, 8, balken)
    for x in (4, 10):
        laterne(p, x, 3, 1)
    laterne(p, 4, 3, 8)
    # Glocke für den Fahrplan, Schilder über den Türen und daneben
    p.s(10, 3, 8, "bell[attachment=ceiling,facing=south]")
    p.schild(7, 3, 7, "spruce_wall_sign[facing=south]", ["", "Bahnhof", "Lindengasse", ""],
             en=["", "Linden Lane", "Station", ""])
    p.schild(11, 2, 7, "spruce_wall_sign[facing=south]", ["Fahrplan:", "einfach die", "Glocke läuten", ""],
             en=["Timetable:", "just ring", "the bell", ""])
    p.schild(7, 3, 1, "spruce_wall_sign[facing=north]", ["", "Lindengasse", "", ""], en=["", "Linden Lane", "", ""])
    # Mira wartet vor dem Bahnhof auf alle, die ankommen
    p.figur(5, 1, 8, "mira")
    # Dach aus Schieferziegeln mit Schornstein
    dach_x(p, 1, 13, 1, 7, 5, "deepslate_tile", giebel="bricks", gx=(2, 12))
    schornstein(p, 10, 3, 5, 9)
    return p


# ---- Sashas Atelier --------------------------------------------------------------------------------
def atelier() -> Plan:
    """Dunkler Laden mit Schaufenstern, darüber ein Fachwerk-Obergeschoss, das über die Front kragt, und ein
    hoher Giebel zur Gasse mit dem großen Atelierfenster."""
    p = Plan("atelier", "Sashas Atelier", 15, 13, figur="sasha", name_en="Sasha's Studio")
    log = "stripped_dark_oak_log"
    pf, bx, bz = f"{log}[axis=y]", f"{log}[axis=x]", f"{log}[axis=z]"
    dunkel = "polished_deepslate"
    p.f(0, 0, 11, 14, 0, 12, "polished_andesite")
    p.f(1, 0, 1, 13, 0, 10, "dark_oak_planks")
    # Dach zuerst: Die Wände setzen danach ihre Krone darunter
    dach_z(p, 0, 14, 0, 12, 9, "deepslate_tile", giebel="calcite", gz=(1, 11))
    # Erdgeschoss x 1..13, z 1..10
    p.ring(1, 1, 13, 10, 1, 4, dunkel)
    p.f(2, 1, 2, 12, 4, 9, ".")
    for x in (1, 13):
        for z in (1, 10):
            p.f(x, 1, z, x, 4, z, pf)
    for x in (1, 6, 8, 13):
        p.f(x, 1, 10, x, 4, 10, pf)
    for x in (2, 3, 4, 5, 9, 10, 11, 12):
        p.s(x, 1, 10, dunkel)
        p.f(x, 2, 10, x, 3, 10, "glass_pane")
        p.s(x, 4, 10, "dark_oak_planks")
    tuer(p, 7, 1, 10, "dark_oak", "north")
    p.s(7, 3, 10, "glass_pane")
    p.s(7, 4, 10, "dark_oak_planks")
    for z in (5, 6):
        p.f(1, 2, z, 1, 3, z, "glass_pane")
        p.f(13, 2, z, 13, 3, z, "glass_pane")
    for x in (4, 10):
        p.f(x, 2, 1, x, 3, 1, "glass_pane")
    # Balkenlage, vorn eine Reihe weiter (Auskragung) und auf Knaggen
    p.f(1, 5, 1, 13, 5, 11, "dark_oak_planks")
    for x in range(1, 14):
        p.s(x, 5, 1, bx)
        p.s(x, 5, 11, bx)
    for z in range(1, 12):
        p.s(1, 5, z, bz)
        p.s(13, 5, z, bz)
    for x in (1, 4, 10, 13):
        p.s(x, 4, 11, "dark_oak_stairs[facing=north,half=top]")
    # Obergeschoss: weißes Fachwerk x 1..13, z 1..11
    p.ring(1, 1, 13, 11, 6, 9, "calcite")
    p.f(2, 6, 2, 12, 9, 10, ".")
    for x in (1, 4, 7, 10, 13):
        p.f(x, 6, 1, x, 9, 1, pf)
        p.f(x, 6, 11, x, 9, 11, pf)
    for z in (4, 8):
        p.f(1, 6, z, 1, 9, z, pf)
        p.f(13, 6, z, 13, 9, z, pf)
    blumen = ["potted_pink_tulip", "potted_azure_bluet", "potted_allium", "potted_white_tulip"]
    for i, x in enumerate((2, 3, 5, 6, 8, 9, 11, 12)):
        p.f(x, 7, 11, x, 8, 11, "glass_pane")
        p.f(x, 7, 1, x, 8, 1, "white_stained_glass_pane")
        kasten(p, x, 6, 12, "dark_oak", blumen[i % 4])
    for z in (2, 3, 6, 9, 10):
        p.f(1, 7, z, 1, 8, z, "white_stained_glass_pane")
        p.f(13, 7, z, 13, 8, z, "white_stained_glass_pane")
    # das große Atelierfenster im Giebel mit dunklem Rahmen; hinten ein kleines Fenster
    fenster = {(x, y, 11) for y in (10, 11, 12) for x in range(5, 10)} | {(x, 13, 11) for x in (6, 7, 8)}
    rahmen(p, fenster, pf, "calcite")
    for c in fenster:
        p.s(*c, "glass_pane")
    p.f(7, 11, 1, 7, 12, 1, "white_stained_glass_pane")
    for x in range(1, 14):
        p.s(x, 9, 1, bx)
        p.s(x, 9, 11, bx)
    for z in range(1, 12):
        p.s(1, 9, z, bz)
        p.s(13, 9, z, bz)
    # Schild und Laternen unter der Auskragung
    p.schild(7, 4, 11, "dark_oak_wall_sign[facing=south]", ["Sashas", "Atelier", "Hüte & Porträts", ""],
             en=["Sasha's", "Studio", "Hats, Portraits", ""])
    laterne(p, 2, 4, 11)
    laterne(p, 12, 4, 11)
    # Laden: Stoffregale an der Rückwand, Tresen mit Tor, Sasha dahinter, Hutständer in den Schaufenstern
    stoffe = ["pink_wool", "light_blue_wool", "white_wool", "yellow_wool", "lime_wool", "orange_wool",
              "purple_wool", "cyan_wool", "red_wool"]
    for i, x in enumerate((2, 3, 4, 5, 9, 10, 11, 12)):
        for y in (1, 2, 3):
            p.s(x, y, 2, stoffe[(i * 4 + y * 3) % len(stoffe)])
    p.f(6, 1, 2, 8, 3, 2, "bookshelf")
    p.f(2, 1, 4, 12, 1, 4, "dark_oak_planks")
    p.s(11, 1, 4, "dark_oak_fence_gate[facing=south,open=false]")
    p.s(4, 2, 4, "decorated_pot[facing=south]")
    p.s(9, 2, 4, "potted_cornflower")
    p.s(7, 1, 3, "@")
    p.s(2, 1, 6, "loom[facing=east]")
    p.f(4, 1, 6, 10, 1, 8, "light_blue_carpet")
    for x, hut in ((3, "red_carpet"), (5, "yellow_carpet"), (9, "purple_carpet"), (11, "lime_carpet")):
        p.s(x, 1, 9, "dark_oak_fence[east=false,north=false,south=false,west=false]")
        p.s(x, 2, 9, hut)
    p.s(12, 1, 7, "dark_oak_stairs[facing=east,half=bottom]")
    p.s(12, 1, 8, "potted_fern")
    for x, z in ((5, 6), (9, 6), (7, 8)):
        laterne(p, x, 4, z)
    # Atelier oben: Kartentisch, Lesepult, Truhe, Pflanze
    p.s(3, 6, 3, "cartography_table")
    p.s(11, 6, 3, "lectern[facing=south]")
    p.s(6, 6, 9, "potted_azalea_bush")
    p.s(2, 6, 9, "chest[facing=east]")
    return p


# ---- Café Gemächlich -------------------------------------------------------------------------------
def cafe() -> Plan:
    """Zweistöckiges Café mit rot-weißer Markise und einer Terrasse unter einer blühenden Pergola."""
    p = Plan("cafe", "Café Gemächlich", 17, 16, figur="elio", name_en="Unhurried Café")
    pf, bx, bz = "spruce_log[axis=y]", "spruce_log[axis=x]", "spruce_log[axis=z]"
    putz, oben = "white_terracotta", "orange_terracotta"
    p.f(1, 0, 1, 15, 0, 9, "spruce_planks")
    dach_x(p, 0, 16, 0, 10, 8, "brick", giebel=oben, gx=(1, 15))
    # Erdgeschoss x 1..15, z 1..9
    p.ring(1, 1, 15, 9, 1, 4, putz)
    p.f(2, 1, 2, 14, 4, 8, ".")
    for x in (1, 5, 7, 9, 11, 15):
        p.f(x, 1, 9, x, 4, 9, pf)
    for x in (1, 15):
        for z in (1, 5):
            p.f(x, 1, z, x, 4, z, pf)
    for x in (5, 11):
        p.f(x, 1, 1, x, 4, 1, pf)
    for x in (2, 3, 4, 6, 10, 12, 13, 14):
        p.f(x, 2, 9, x, 3, 9, "glass_pane")
    tuer(p, 8, 1, 9, "spruce", "north")
    p.s(8, 3, 9, "glass_pane")
    for z in (3, 7):
        p.f(15, 2, z, 15, 3, z, "glass_pane")
    p.f(1, 2, 7, 1, 3, 7, "glass_pane")
    for x in (3, 13):
        p.f(x, 2, 1, x, 3, 1, "glass_pane")
    # Balkenlage
    p.f(2, 5, 2, 14, 5, 8, "spruce_planks")
    for x in range(1, 16):
        p.s(x, 5, 1, bx)
        p.s(x, 5, 9, bx)
    for z in range(1, 10):
        p.s(1, 5, z, bz)
        p.s(15, 5, z, bz)
    # Obergeschoss in warmem Orange mit Vorhängen, Läden und Blumenkästen
    p.ring(1, 1, 15, 9, 6, 8, oben)
    p.f(2, 6, 2, 14, 8, 8, ".")
    for x in (1, 15):
        for z in (1, 9):
            p.f(x, 6, z, x, 8, z, pf)
    for x in (3, 6, 10, 13):
        p.f(x, 6, 9, x, 7, 9, "white_stained_glass_pane")
        p.f(x, 6, 1, x, 7, 1, "white_stained_glass_pane")
        laden(p, x - 1, 6, 7, 10, "dark_oak")
        laden(p, x + 1, 6, 7, 10, "dark_oak")
        kasten(p, x, 5, 10, "spruce", "potted_red_tulip" if x in (3, 13) else "potted_oxeye_daisy")
    for z in (3, 7):
        p.f(1, 6, z, 1, 7, z, "white_stained_glass_pane")
        p.f(15, 6, z, 15, 7, z, "white_stained_glass_pane")
    # Markise in Rot und Weiß, darüber das Schild
    for x in range(1, 16):
        p.s(x, 4, 10, "red_wool" if x % 2 else "white_wool")
    p.schild(8, 5, 10, "spruce_wall_sign[facing=south]", ["Café", "Gemächlich", "nur keine Eile", ""],
             en=["Café", "Unhurried", "no rush at all", ""])
    # Kamin an der Westwand, der Schornstein geht durchs Dach
    p.s(2, 1, 4, "bricks")
    p.s(2, 1, 6, "bricks")
    p.s(2, 1, 5, "campfire[facing=east,lit=true,signal_fire=false]")
    p.f(2, 2, 4, 2, 2, 6, "brick_slab[type=top]")
    schornstein(p, 2, 5, 3, 14)
    p.s(4, 1, 4, "spruce_stairs[facing=east,half=bottom]")
    p.s(4, 1, 6, "spruce_stairs[facing=east,half=bottom]")
    # Theke mit Kaffeemaschine und Kuchen, Elio dahinter, Regale an der Rückwand
    p.f(5, 1, 4, 13, 1, 4, "stripped_spruce_wood[axis=y]")
    p.s(12, 1, 4, "spruce_fence_gate[facing=south,open=false]")
    p.s(6, 2, 4, "brewing_stand")
    p.s(8, 2, 4, "decorated_pot[facing=south]")
    p.s(10, 2, 4, "cake")
    p.s(8, 1, 3, "@")
    p.f(5, 1, 2, 11, 1, 2, "barrel[facing=up]")
    p.f(5, 2, 2, 11, 3, 2, "bookshelf")
    p.s(8, 2, 2, "honeycomb_block")
    tisch(p, 5, 7)
    tisch(p, 11, 7)
    p.s(14, 1, 8, "potted_fern")
    p.s(14, 1, 2, "potted_bamboo")
    for x, z in ((5, 6), (11, 6), (8, 3)):
        laterne(p, x, 4, z)
    # oben wohnt Elio
    p.s(13, 6, 3, "light_blue_bed[facing=north,part=head]")
    p.s(13, 6, 4, "light_blue_bed[facing=north,part=foot]")
    p.f(4, 6, 2, 6, 6, 2, "bookshelf")
    # Terrasse: Holzdeck, Geländer mit Eingang, links und rechts je eine Pergola mit blühendem Laub;
    # die Mitte mit Markise, Tür und Schild bleibt offen
    p.f(0, 0, 10, 16, 0, 15, "stripped_spruce_wood[axis=x]")
    p.f(7, 0, 10, 9, 0, 15, "spruce_planks")
    for x in list(range(0, 6)) + list(range(11, 17)):
        p.s(x, 1, 15, "spruce_fence")
    for z in range(10, 15):
        p.s(0, 1, z, "spruce_fence")
        p.s(16, 1, z, "spruce_fence")
    for x1, x2 in ((0, 5), (11, 16)):
        for x, z in ((x1, 11), (x2, 11), (x1, 15), (x2, 15)):
            p.f(x, 1, z, x, 3, z, "spruce_fence")
        for x in range(x1, x2 + 1):
            p.s(x, 4, 11, bx)
            p.s(x, 4, 15, bx)
        for z in range(11, 16):
            p.s(x1, 4, z, bz)
            p.s(x2, 4, z, bz)
        p.f(x1 + 1, 4, 13, x2 - 1, 4, 13, "spruce_fence")
        for x in range(x1, x2 + 1):
            for z in range(11, 16):
                if (x * 5 + z * 3) % 7 == 0 and x1 < x < x2:
                    continue
                p.s(x, 5, z, "flowering_azalea_leaves[persistent=true]" if (x + 2 * z) % 3
                    else "azalea_leaves[persistent=true]")
        laterne(p, (x1 + x2) // 2, 3, 15)
    tisch(p, 2, 12)
    tisch(p, 3, 14)
    tisch(p, 14, 12)
    tisch(p, 13, 14)
    p.s(6, 1, 15, "potted_red_tulip")
    p.s(10, 1, 15, "potted_oxeye_daisy")
    # Tafel am Eingang: Die Tageskarte (Getränk der Jahreszeit) schreibt das Plugin
    p.s(6, 1, 14, "spruce_fence[east=false,north=false,south=false,west=false]")
    p.schild(6, 2, 14, "spruce_sign[rotation=0]", ["Heute", "frisch", "gebrüht", ""], ch="1",
             en=["Today", "freshly", "brewed", ""])
    return p


# ---- Wilmas Imkerei --------------------------------------------------------------------------------
def imkerei() -> Plan:
    """Fachwerkhäuschen mit Strohdach hinten, davor ein Blumengarten mit Bienenstöcken und vorn am Zaun
    der Honigstand, an dem Wilma verkauft."""
    p = Plan("imkerei", "Wilmas Imkerei", 17, 16, figur="wilma", name_en="Wilma's Apiary")
    pf, bx, bz = "stripped_spruce_log[axis=y]", "stripped_spruce_log[axis=x]", "stripped_spruce_log[axis=z]"
    putz = "white_terracotta"
    dach_x(p, 2, 14, 0, 8, 4, "bamboo_mosaic", giebel=putz, gx=(3, 13), first="hay_block[axis=x]")
    # Häuschen x 3..13, z 1..7, Wände bis Schicht 4
    p.f(3, 0, 1, 13, 0, 7, "spruce_planks")
    p.ring(3, 1, 13, 7, 1, 3, putz)
    for x in (3, 8, 13):
        for z in (1, 7):
            p.f(x, 1, z, x, 3, z, pf)
    for z in (1, 4, 7):
        for x in (3, 13):
            p.f(x, 1, z, x, 3, z, pf)
    for x in range(3, 14):
        p.s(x, 4, 1, bx)
        p.s(x, 4, 7, bx)
    for z in range(1, 8):
        p.s(3, 4, z, bz)
        p.s(13, 4, z, bz)
    p.f(4, 1, 2, 12, 4, 6, ".")
    p.f(4, 5, 2, 12, 5, 6, "spruce_planks")
    for x in (5, 6, 10, 11):
        p.f(x, 2, 7, x, 3, 7, "glass_pane")
        p.f(x, 2, 1, x, 3, 1, "glass_pane")
    for z in (2, 3, 5, 6):
        p.f(3, 2, z, 3, 3, z, "glass_pane")
        p.f(13, 2, z, 13, 3, z, "glass_pane")
    tuer(p, 8, 1, 7, "spruce", "north")
    for x in (4, 7, 9, 12):
        laden(p, x, 2, 3, 8, "spruce")
    p.schild(8, 3, 8, "spruce_wall_sign[facing=south]", ["Wilmas", "Imkerei", "Honig & Bienen", ""],
             en=["Wilma's", "Apiary", "Honey & Bees", ""])
    schornstein(p, 11, 3, 5, 9, "mossy_cobblestone")
    # drinnen: Honigregal, Werkbank, Kessel, Tisch, Laterne
    for x in (4, 5, 6, 10, 11, 12):
        p.s(x, 1, 2, "barrel[facing=up]")
        p.s(x, 2, 2, "honeycomb_block" if x % 2 else "bee_nest[facing=south,honey_level=0]")
    p.s(7, 1, 2, "crafting_table")
    p.s(9, 1, 2, "cauldron")
    tisch(p, 8, 4)
    laterne(p, 8, 4, 4)
    # Garten: Zaun rundherum, Weg zur Tür, Blumenbeete, Bienenstöcke auf Ständern
    for z in range(0, 16):
        p.s(0, 1, z, "spruce_fence")
        p.s(16, 1, z, "spruce_fence")
    for x in (1, 2, 14, 15):
        p.s(x, 1, 0, "spruce_fence")
    for x in (1, 2, 3, 4, 5, 6, 10):
        p.s(x, 1, 15, "spruce_fence")
    for x in (6, 10):
        laterne(p, x, 2, 15, haengend=False)
    p.f(7, 0, 8, 9, 0, 15, "dirt_path")
    p.s(8, 0, 11, "coarse_dirt")
    p.s(7, 0, 13, "coarse_dirt")
    for x, z in ((1, 9), (1, 12), (3, 9), (15, 9), (1, 3), (15, 3)):
        p.s(x, 1, z, "stripped_spruce_log[axis=y]")
        p.s(x, 2, z, "beehive[facing=south,honey_level=5]")
        p.s(x, 3, z, "bamboo_mosaic_slab[type=bottom]")
    hoch = {"1": "sunflower", "2": "lilac", "3": "rose_bush", "4": "peony"}
    klein = {"a": "cornflower", "b": "allium", "c": "oxeye_daisy", "d": "dandelion", "e": "poppy", "f": "azure_bluet",
             "g": "lily_of_the_valley", "h": "pink_tulip"}
    beete = ["bc2ae1", "2fga3h", "c1edb4", "h4bf2c", "ea3gd1"]
    for i, reihe in enumerate(beete):
        z = 10 + i
        for j, ch in enumerate(reihe):
            for x0 in (1, 11):
                x = x0 + j
                if (x0 == 11 and z >= 12) or p.get(x, 1, z) != " ":
                    continue
                if ch in hoch:
                    p.s(x, 1, z, f"{hoch[ch]}[half=lower]")
                    p.s(x, 2, z, f"{hoch[ch]}[half=upper]")
                else:
                    p.s(x, 1, z, klein[ch])
    for x, z in ((2, 2), (2, 5), (14, 2), (14, 5), (1, 6), (15, 6)):
        if p.get(x, 1, z) == " ":
            p.s(x, 1, z, klein["acegfbdh"[(x + z) % 8]])
    # Honigstand am Zaun: Theke mit Gläsern, Dach auf vier Pfosten, Wilma dahinter
    for x in (11, 15):
        p.f(x, 1, 15, x, 3, 15, "spruce_fence")
        p.f(x, 1, 13, x, 3, 13, "spruce_fence")
    p.f(12, 1, 15, 14, 1, 15, "stripped_birch_wood[axis=x]")
    p.s(12, 2, 15, "honey_block")
    p.s(13, 2, 15, "honeycomb_block")
    p.s(14, 2, 15, "honey_block")
    p.s(13, 1, 14, "@")
    p.s(12, 1, 13, "barrel[facing=up]")
    p.s(14, 1, 13, "barrel[facing=up]")
    p.f(10, 4, 12, 16, 4, 15, "bamboo_mosaic_slab[type=bottom]")
    p.schild(13, 3, 15, "spruce_hanging_sign[attached=false,rotation=0]", ["Wilmas", "Honig", "", ""],
             en=["Wilma's", "Honey", "", ""])
    return p


# ---- Zaras Wagen -----------------------------------------------------------------------------------
def wagen() -> Plan:
    """Ein bunter Reisewagen mit Sonnensegel; darunter breitet Zara ihre Fundstücke aus."""
    p = Plan("wagen", "Zaras Wagen", 13, 12, figur="zara", name_en="Zara's Wagon")
    lila, gold = "purple_terracotta", "yellow_terracotta"
    # Wagenkasten x 2..10, z 1..4: Boden auf Schicht 1, Wände 2..4, gewölbtes Dach 5..6
    p.f(2, 1, 1, 10, 1, 4, "dark_oak_planks")
    p.ring(2, 1, 10, 4, 2, 4, lila)
    for x in (2, 10):
        for z in (1, 4):
            p.f(x, 2, z, x, 4, z, "dark_oak_log[axis=y]")
    p.f(3, 2, 2, 9, 4, 3, ".")
    for x in range(3, 10):
        p.s(x, 4, 1, gold)
        p.s(x, 4, 4, gold)
    for x in (4, 8):
        p.s(x, 3, 1, "glass_pane")
        p.s(x, 3, 4, "glass_pane")
        laden(p, x - 1, 3, 3, 5, "dark_oak")
        laden(p, x + 1, 3, 3, 5, "dark_oak")
    p.s(2, 3, 2, "glass_pane")
    p.s(10, 3, 3, "glass_pane")
    tuer(p, 6, 2, 4, "dark_oak", "north")
    p.s(6, 1, 5, "dark_oak_stairs[facing=north,half=bottom]")
    # Räder an den Längsseiten, Deichsel nach Osten
    for x in (3, 9):
        p.s(x, 1, 0, "dark_oak_trapdoor[facing=north,half=bottom,open=true]")
        p.s(x, 1, 5, "dark_oak_trapdoor[facing=south,half=bottom,open=true]")
    p.s(11, 1, 2, "dark_oak_fence")
    p.s(12, 1, 2, "dark_oak_fence")
    # gewölbtes Dach aus Stoffbahnen
    for x in range(1, 12):
        st = "magenta_wool" if x % 2 else "purple_wool"
        p.s(x, 5, 0, "dark_oak_stairs[facing=south,half=bottom]")
        p.s(x, 5, 5, "dark_oak_stairs[facing=north,half=bottom]")
        p.f(x, 5, 1, x, 5, 4, st)
        p.f(x, 6, 2, x, 6, 3, st)
    schornstein(p, 9, 2, 7, 7, "deepslate_tile_wall")
    # Sonnensegel vor dem Wagen auf zwei Stangen, Teppiche, Kisten und Fässer
    for x in (2, 10):
        p.f(x, 1, 10, x, 3, 10, "dark_oak_fence")
    for x in range(2, 11):
        for z in range(5, 11):
            if z == 5 and p.get(x, 4, z) != " ":
                continue
            p.s(x, 4, z, "red_wool" if x % 2 else "orange_wool")
    for x in range(3, 10):
        for z in range(6, 10):
            p.s(x, 1, z, ("red_carpet", "orange_carpet", "magenta_carpet")[(x + z) % 3])
    p.s(6, 1, 7, "@")
    p.s(3, 1, 6, "barrel[facing=up]")
    p.s(3, 2, 6, "decorated_pot[facing=south]")
    p.s(4, 1, 6, "chest[facing=south]")
    p.s(9, 1, 6, "barrel[facing=up]")
    p.s(9, 2, 6, "potted_dead_bush")
    p.s(8, 1, 6, "brewing_stand")
    p.s(3, 1, 9, "cauldron")
    p.s(9, 1, 9, "lantern[hanging=false]")
    laterne(p, 6, 3, 9)
    laterne(p, 4, 3, 7)
    # Schild am Pfosten: Ob Zara da ist, schreibt das Plugin hinein
    p.s(11, 1, 11, "dark_oak_fence")
    p.schild(11, 2, 11, "dark_oak_sign[rotation=0]", ["Zaras", "Schätze", "", ""], ch="1",
             en=["Zara's", "Treasures", "", ""])
    # Feuerstelle mit Holzstämmen zum Sitzen, ein Heuballen
    p.s(0, 1, 8, "campfire[facing=south,lit=false,signal_fire=false]")
    p.s(0, 1, 7, "oak_log[axis=x]")
    p.s(0, 1, 9, "oak_log[axis=x]")
    p.s(12, 1, 8, "hay_block[axis=y]")
    return p


# ---- Gretas Ballon ---------------------------------------------------------------------------------
def ballon() -> Plan:
    """Ein Heißluftballon auf der Wiese, mit Ketten am Boden gehalten. Greta wartet davor."""
    p = Plan("ballon", "Gretas Ballon", 15, 15, figur="greta", name_en="Greta's Balloon")
    p.f(4, 0, 4, 10, 0, 12, "dirt_path")
    # Korb 3 × 3 (x 6..8, z 6..8) mit Einstieg vorn
    p.f(6, 0, 6, 8, 0, 8, "bamboo_planks")
    p.ring(6, 6, 8, 8, 1, 2, "stripped_bamboo_block[axis=y]")
    p.f(7, 1, 7, 7, 2, 8, ".")
    # Ketten von den Korbecken hinauf, dazwischen der Brenner
    for x, z in ((6, 6), (8, 6), (6, 8), (8, 8)):
        p.f(x, 3, z, x, 7, z, "iron_chain[axis=y]")
    p.s(7, 7, 6, "iron_chain[axis=x]")
    p.s(7, 7, 8, "iron_chain[axis=x]")
    p.s(6, 7, 7, "iron_chain[axis=z]")
    p.s(8, 7, 7, "iron_chain[axis=z]")
    p.s(7, 7, 7, "campfire[facing=south,lit=true,signal_fire=false]")
    # Hülle: oben rund, unten zum Korb hin schmaler, Streifen nach dem Winkel, oben eine Kappe
    farben = ["orange_wool", "white_wool", "red_wool", "yellow_wool"]
    cx, cz, cy = 7.5, 7.5, 14.5
    for y in range(8, 22):
        dy = y + 0.5 - cy
        if dy >= 6.8:
            continue
        if dy >= 0:
            r = 6.4 * math.sqrt(1 - (dy / 6.8) ** 2)
        else:
            r = 1.6 + 4.8 * ((y + 0.5 - 8) / (cy - 8)) ** 0.55
        for z in range(15):
            for x in range(15):
                d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
                if d > r or (y <= 9 and d < 1.2):
                    continue
                winkel = (math.degrees(math.atan2(z + 0.5 - cz, x + 0.5 - cx)) + 360) % 360
                p.s(x, y, z, "orange_wool" if dy > 5.2 else farben[int(winkel // 30) % 4])
    # Flicken: Hier hat Greta die Löcher gestopft
    for x, y, z in ((1, 14, 7), (1, 15, 7), (1, 14, 8), (13, 15, 6), (13, 16, 6)):
        if p.get(x, y, z) != " ":
            p.s(x, y, z, "light_blue_wool")
    # Halteketten zu Pflöcken im Boden
    for x, z in ((1, 7), (13, 7), (7, 1)):
        h = next(y for y in range(8, 22) if p.get(x, y, z) != " ")
        p.f(x, 1, z, x, h - 1, z, "iron_chain[axis=y]")
        p.s(x, 0, z, "stripped_spruce_log[axis=y]")
    # Sandsäcke, Fässer, Greta und ihr Schild vorn
    for x, z in ((5, 6), (5, 8), (9, 6), (9, 8)):
        p.s(x, 1, z, "brown_wool")
    p.s(9, 2, 8, "brown_carpet")
    p.s(11, 1, 10, "barrel[facing=up]")
    p.s(12, 1, 10, "barrel[facing=up]")
    p.s(11, 2, 10, "barrel[facing=north]")
    p.s(7, 1, 11, "@")
    p.s(4, 1, 12, "spruce_fence")
    p.schild(4, 2, 12, "spruce_sign[rotation=0]", ["Ballonfahrten", "zur Wolkeninsel", "bei Greta", ""],
             en=["Balloon rides", "to Cloud Island", "with Greta", ""])
    return p


# ---- Schwarzes Brett und Brunnen -------------------------------------------------------------------
def brett() -> Plan:
    """Die Anschlagtafel am Lindenplatz. Die Schilder 1 bis 5 beschreibt das Plugin jeden Tag neu."""
    p = Plan("brett", "Schwarzes Brett", 7, 3, name_en="Notice Board")
    p.f(0, 1, 1, 0, 5, 1, "spruce_log[axis=y]")
    p.f(6, 1, 1, 6, 5, 1, "spruce_log[axis=y]")
    p.f(1, 2, 1, 5, 4, 1, "dark_oak_planks")
    p.s(3, 5, 1, "dark_oak_planks")
    p.schild(3, 5, 2, "spruce_wall_sign[facing=south]", ["Schwarzes", "Brett", "", ""], en=["Notice", "Board", "", ""])
    for i, (x, y) in enumerate(((1, 4), (3, 4), (5, 4), (2, 3), (4, 3))):
        p.schild(x, y, 2, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[i])
    dach_x(p, 0, 6, 0, 2, 6, "spruce")
    laterne(p, 0, 5, 2)
    laterne(p, 6, 5, 2)
    p.s(1, 1, 2, "potted_red_tulip")
    p.s(5, 1, 2, "potted_cornflower")
    return p


def tafel() -> Plan:
    """Die Siegertafel am Lindenplatz, gegenüber dem Schwarzen Brett: Am Naturtag stehen hier die Besten.
    Schild 1 sagt, welcher Tag heute ist (oder der nächste), Schild 2 nennt die Plätze 4 und 5 (sonst den
    letzten Naturtag), 3 bis 5 stehen am Treppchen davor: in der Mitte der erste Platz, links der zweite,
    rechts der dritte. Rechts neben dem Treppchen steht am Naturtag Dr. Tamsin."""
    p = Plan("tafel", "Siegertafel", 7, 5, name_en="Winners' Board")
    p.f(0, 1, 1, 0, 6, 1, "spruce_log[axis=y]")
    p.f(6, 1, 1, 6, 6, 1, "spruce_log[axis=y]")
    p.f(1, 2, 1, 5, 5, 1, "dark_oak_planks")
    p.s(3, 6, 1, "dark_oak_planks")
    p.schild(3, 6, 2, "spruce_wall_sign[facing=south]", ["", "Siegertafel", "", ""], en=["", "Winners' Board", "", ""])
    p.schild(1, 4, 2, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[1])
    p.schild(3, 4, 2, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[0])
    p.schild(5, 4, 2, "birch_wall_sign[facing=south]", ["Preise:", "Pokal in Gold,", "Silber, Bronze", "von Dr. Tamsin"],
             en=["Prizes:", "gold, silver,", "bronze trophies", "from Dr. Tamsin"])
    dach_x(p, 0, 6, 0, 2, 7, "spruce")
    laterne(p, 0, 6, 2)
    laterne(p, 6, 6, 2)
    # Treppchen: Mitte erster Platz (zwei hoch), links zweiter, rechts dritter; die Schilder vorn dran
    p.f(3, 1, 3, 3, 2, 3, "gold_block")
    p.s(2, 1, 3, "iron_block")
    p.s(4, 1, 3, "raw_copper_block")
    p.schild(3, 2, 4, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[2])
    p.schild(2, 1, 4, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[3])
    p.schild(4, 1, 4, "birch_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[4])
    p.s(1, 1, 3, "potted_azure_bluet")
    p.s(0, 1, 4, "potted_red_tulip")
    p.s(6, 1, 4, "potted_cornflower")
    return p


def brunnen() -> Plan:
    """Der Lindenbrunnen: Becken mit Wasser, aus der Säule plätschert es (das Plugin lässt es fließen)."""
    p = Plan("brunnen", "Lindenbrunnen", 7, 7, name_en="Linden Fountain")
    p.f(0, 0, 0, 6, 0, 6, "stone_bricks")
    p.ring(0, 0, 6, 6, 1, 1, "stone_bricks")
    p.ring(0, 0, 6, 6, 2, 2, "stone_brick_slab[type=bottom]")
    p.f(1, 1, 1, 5, 1, 5, "water")
    p.f(3, 1, 3, 3, 2, 3, "chiseled_stone_bricks")
    p.s(3, 3, 3, "stone_brick_wall")
    p.s(3, 4, 3, "water")
    p.s(1, 2, 1, "lily_pad")
    p.s(5, 2, 4, "lily_pad")
    for x, z in ((0, 0), (6, 0), (0, 6), (6, 6)):
        p.s(x, 2, z, "potted_red_tulip" if x == z else "potted_white_tulip")
    return p


# ---- Wohnhaus (zweimal, in anderen Farben) ----------------------------------------------------------
NAMENSSCHILD: dict[str, str] = {}


def wohnhaus() -> Plan:
    """Schmales Stadthaus mit Giebel zur Gasse. Wand, Holz, Läden, Dach und Bett kommen aus den Werten."""
    p = Plan("haus_nw", "Haus am Bach", 9, 11, name_en="House by the Brook")
    pf, bx, bz = "{holz}_log[axis=y]", "{holz}_log[axis=x]", "{holz}_log[axis=z]"
    wand = "{wand}"
    p.f(1, 0, 1, 7, 0, 9, "{holz}_planks")
    dach_z(p, 0, 8, 0, 10, 8, "{dach}", giebel=wand, gz=(1, 9))
    # x 1..7, z 1..9; Erdgeschoss 1..4, Balken 5, Obergeschoss 6..8
    p.ring(1, 1, 7, 9, 1, 8, wand)
    for x in (1, 7):
        for z in (1, 9):
            p.f(x, 1, z, x, 8, z, pf)
    for x in range(1, 8):
        p.s(x, 5, 1, bx)
        p.s(x, 5, 9, bx)
    for z in range(1, 10):
        p.s(1, 5, z, bz)
        p.s(7, 5, z, bz)
    p.f(2, 1, 2, 6, 4, 8, ".")
    p.f(2, 5, 2, 6, 5, 8, "{holz}_planks")
    p.f(2, 6, 2, 6, 8, 8, ".")
    # vorn: Tür, Fenster mit Läden, Blumenkästen oben, kleines Fenster im Giebel
    tuer(p, 4, 1, 9, "{holz}", "north")
    for x in (2, 6):
        p.f(x, 2, 9, x, 3, 9, "glass_pane")
        laden(p, x - 1, 2, 3, 10, "{laden}")
        laden(p, x + 1, 2, 3, 10, "{laden}")
    for x in (2, 3, 5, 6):
        p.f(x, 6, 9, x, 7, 9, "glass_pane")
        kasten(p, x, 5, 10, "{holz}", "potted_red_tulip" if x in (2, 6) else "potted_white_tulip")
    p.f(4, 9, 9, 4, 10, 9, "glass_pane")
    p.f(4, 9, 1, 4, 10, 1, "glass_pane")
    for z in (3, 4, 6, 7):
        p.f(1, 2, z, 1, 3, z, "glass_pane")
        p.f(7, 2, z, 7, 3, z, "glass_pane")
        p.f(1, 6, z, 1, 7, z, "glass_pane")
        p.f(7, 6, z, 7, 7, z, "glass_pane")
    NAMENSSCHILD["haus_nw"] = p.schild(4, 4, 10, "{holz}_wall_sign[facing=south]", ["", "Haus am Bach", "", ""],
                                    en=["", "House by", "the Brook", ""])
    p.s(4, 0, 10, "stone_bricks")
    # drinnen: Tisch, Bett, Regal, Blumen, oben ein Teppich und eine Werkbank
    tisch(p, 3, 4, holz="{holz}")
    p.s(6, 1, 2, "{farbe}_bed[facing=north,part=head]")
    p.s(6, 1, 3, "{farbe}_bed[facing=north,part=foot]")
    p.s(2, 1, 8, "bookshelf")
    p.s(6, 1, 8, "potted_cornflower")
    p.s(2, 1, 2, "barrel[facing=up]")
    laterne(p, 4, 4, 5)
    p.s(3, 6, 4, "{farbe}_carpet")
    p.s(5, 6, 3, "crafting_table")
    return p


# ---- Museum ----------------------------------------------------------------------------------------
def museum() -> Plan:
    """Das Museum am Kopf des Lindenplatzes: eine hohe, helle Halle unter einem Kupferdach mit Laterne,
    davor ein Säulenvorbau mit flachem Giebel. Drinnen hängen Insekten und Fische an der Rückwand und
    Fossilien an der Westwand; in der Mitte steht ein Skelett, daneben ein Aquarium. Tamsin empfängt die
    Gäste gleich hinter dem Eingang."""
    p = Plan("museum", "Museum", 29, 16, name_en="Museum")
    wand, stein, glatt = "calcite", "stone_bricks", "smooth_quartz"
    saeule, kupfer = "quartz_pillar[axis=y]", "waxed_oxidized_cut_copper"
    # Dach zuerst (Traufen hinten bei z 0 und vorn bei z 12), die Wände setzen danach ihre Krone darunter
    dach_x(p, 0, 28, 0, 12, 11, kupfer, giebel=wand, gx=(1, 27))
    for i, y in enumerate(range(12, 17)):
        p.f(2, y, 2 + i, 26, y, 10 - i, ".")
    # Halle x 1..27, z 1..11 auf einem Sockel: Fußboden auf Schicht 1, eine Stufe über der Gasse
    p.f(1, 0, 1, 27, 0, 11, stein)
    p.ring(1, 1, 27, 11, 1, 11, wand)
    p.ring(1, 1, 27, 11, 1, 1, stein)
    p.ring(1, 1, 27, 11, 11, 11, glatt)
    for x, z in ((1, 1), (27, 1), (1, 11), (27, 11), (7, 11), (21, 11), (12, 1), (16, 1)):
        p.f(x, 2, z, x, 10, z, saeule)
    p.f(2, 2, 2, 26, 11, 10, ".")
    for x in range(2, 27):
        for z in range(2, 11):
            p.s(x, 1, z, "polished_diorite" if (x + z) % 2 else "polished_andesite")
    # Eingang mit Rundbogen, Fenster vorn, hoch oben an den Seiten und hinten in der Mitte
    p.f(13, 1, 11, 15, 1, 11, "polished_andesite")
    p.f(13, 2, 11, 15, 5, 11, ".")
    p.s(13, 5, 11, "smooth_quartz_stairs[facing=west,half=top]")
    p.s(15, 5, 11, "smooth_quartz_stairs[facing=east,half=top]")
    for x in (3, 4, 24, 25):
        p.f(x, 3, 11, x, 8, 11, "glass_pane")
    for x in (9, 10, 18, 19):
        p.f(x, 3, 11, x, 8, 11, "glass_pane")
    p.f(1, 7, 5, 1, 9, 7, "glass_pane")
    p.f(27, 4, 4, 27, 9, 8, "glass_pane")
    p.f(13, 3, 1, 15, 9, 1, "glass_pane")
    p.s(13, 10, 1, "smooth_quartz_stairs[facing=west,half=top]")
    p.s(14, 10, 1, "glass_pane")
    p.s(15, 10, 1, "smooth_quartz_stairs[facing=east,half=top]")
    # Laterne auf dem First
    p.f(13, 17, 5, 15, 17, 7, glatt)
    for x, z in ((13, 5), (15, 5), (13, 7), (15, 7)):
        p.f(x, 18, z, x, 19, z, saeule)
    for x, z in ((14, 5), (14, 7), (13, 6), (15, 6)):
        p.f(x, 18, z, x, 19, z, "glass_pane")
    p.s(14, 18, 6, ".")
    laterne(p, 14, 19, 6)
    p.f(13, 20, 5, 15, 20, 7, f"{kupfer}_slab[type=bottom]")
    p.s(14, 20, 6, kupfer)
    p.s(14, 21, 6, "lightning_rod[facing=up]")
    # Säulenvorbau: Boden, Stufen zum Platz, sechs Säulen, Gebälk und ein flacher Giebel
    p.f(7, 0, 12, 21, 0, 14, stein)
    p.f(7, 1, 12, 21, 1, 14, "polished_andesite")
    p.f(7, 1, 15, 21, 1, 15, "polished_andesite_stairs[facing=north,half=bottom]")
    for x in (8, 10, 12, 16, 18, 20):
        p.f(x, 2, 14, x, 8, 14, saeule)
        p.s(x, 9, 14, "chiseled_quartz_block")
    p.f(7, 10, 12, 21, 10, 14, glatt)
    # Giebel mit halber Neigung (Stufe und Platte im Wechsel); er steht vor der Traufe des Hallendachs
    for d in range(7):
        y = 11 + d // 2
        for x, seite in ((7 + d, "east"), (21 - d, "west")):
            oben = f"{glatt}_slab[type=bottom]" if d % 2 == 0 else f"{glatt}_stairs[facing={seite},half=bottom]"
            if y > 11:
                p.f(x, 11, 12, x, y - 1, 14, wand)
            p.f(x, y, 12, x, y, 14, oben)
    p.f(14, 11, 12, 14, 13, 14, wand)
    p.f(14, 14, 12, 14, 14, 14, glatt)
    p.schild(14, 12, 15, "birch_wall_sign[facing=south]", ["", "Museum", "", ""])
    p.schild(14, 6, 12, "birch_wall_sign[facing=south]", ["Fische", "Insekten", "Fossilien", "Eintritt frei"],
             en=["Fish", "Insects", "Fossils", "Free entry"])
    # Beete links und rechts vom Vorbau, Laternen an den Stufen
    blumen = ["allium", "cornflower", "oxeye_daisy", "pink_tulip", "azure_bluet"]
    for x in list(range(2, 7)) + list(range(22, 27)):
        p.s(x, 1, 12, "flowering_azalea_leaves[persistent=true]")
        p.s(x, 1, 13, blumen[x % len(blumen)])
    for x in (6, 22):
        p.f(x, 1, 15, x, 2, 15, "stone_brick_wall")
        p.s(x, 3, 15, "lantern[hanging=false]")
    # Ausstellungswände: Insekten und Fische an der Rückwand, Fossilien an der Westwand (Mitte des ersten
    # Stücks unten links; die Halle beginnt auf Höhe 2, die unterste Reihe schwebt einen Block darüber)
    p.wand("insekten", 3.4, 3.0, 2.55, "north")
    p.wand("fische", 16.5, 3.0, 2.55, "north")
    p.wand("fossilien", 2.55, 3.0, 9.1, "west", 5)
    # Skelett auf einem Sockel: vier Beine, Rippen, Wirbelsäule, langer Hals und Schwanz
    p.f(7, 2, 5, 20, 2, 7, "polished_andesite")
    for x in (11, 16):
        for z in (5, 7):
            p.f(x, 3, z, x, 4, z, "bone_block[axis=y]")
        p.f(x, 5, 5, x, 5, 7, "bone_block[axis=z]")
    for x in (12, 14):
        p.s(x, 5, 5, "bone_block[axis=y]")
        p.s(x, 5, 7, "bone_block[axis=y]")
    p.f(10, 6, 6, 17, 6, 6, "bone_block[axis=x]")
    for x, y in ((18, 7), (20, 10), (21, 10), (9, 6), (8, 5), (7, 4)):
        p.s(x, y, 6, "bone_block[axis=x]")
    p.f(19, 8, 6, 19, 9, 6, "bone_block[axis=y]")
    # Aquarium mit Sand, Seegras und Meeresgurken
    p.ring(22, 5, 25, 8, 2, 3, "glass")
    p.f(23, 1, 6, 24, 1, 7, "sand")
    p.s(23, 2, 6, "seagrass")
    p.s(24, 2, 7, "seagrass")
    p.s(24, 2, 6, "sea_pickle[pickles=3,waterlogged=true]")
    p.s(23, 2, 7, "sea_pickle[pickles=2,waterlogged=true]")
    p.f(23, 3, 6, 24, 3, 7, "water")
    # Tamsin gleich rechts hinter dem Eingang, daneben ihr Pult; ein Läufer, Bänke, Pflanzen, Laternen
    p.figur(19, 2, 9, "tamsin")
    p.s(21, 2, 9, "lectern[facing=south]")
    p.f(14, 2, 8, 14, 2, 10, "red_carpet")
    for x in (3, 4, 5, 23, 24, 25):
        p.s(x, 2, 10, "spruce_stairs[facing=south,half=bottom]")
    for x in (2, 26):
        p.s(x, 2, 10, "potted_azalea_bush")
    for x in (4, 10, 18, 24):
        p.f(x, 11, 6, x, 16, 6, "iron_chain[axis=y]")
        laterne(p, x, 10, 6)
    return p


# ---- Kikos Laden mit Momos Möbelecke -----------------------------------------------------------------
def kaufladen() -> Plan:
    """Ein grüner Laden mit großen Schaufenstern und gestreifter Markise. Links verkauft Kiko, rechts
    zeigt Momo Möbel; vor der Tür stehen Fässer mit Kürbissen und Melonen und eine Bank."""
    p = Plan("laden", "Kikos Laden", 13, 12, figur="kiko", name_en="Kiko's Shop")
    pf, bx, bz = "dark_oak_log[axis=y]", "dark_oak_log[axis=x]", "dark_oak_log[axis=z]"
    wand, oben = "green_terracotta", "white_terracotta"
    p.f(1, 0, 1, 11, 0, 9, "spruce_planks")
    dach_x(p, 0, 12, 0, 10, 8, "deepslate_tile", giebel=oben, gx=(1, 11))
    # x 1..11, z 1..9; Laden 1..4, Balken 5, oben 6..8
    p.ring(1, 1, 11, 9, 1, 4, wand)
    p.ring(1, 1, 11, 9, 6, 8, oben)
    for x in (1, 11):
        for z in (1, 9):
            p.f(x, 1, z, x, 8, z, pf)
    for x in range(1, 12):
        p.s(x, 5, 1, bx)
        p.s(x, 5, 9, bx)
    for z in range(1, 10):
        p.s(1, 5, z, bz)
        p.s(11, 5, z, bz)
    p.f(2, 1, 2, 10, 4, 8, ".")
    p.f(2, 5, 2, 10, 5, 8, "spruce_planks")
    p.f(2, 6, 2, 10, 8, 8, ".")
    # vorn: Tür in der Mitte, zwei breite Schaufenster, oben Fenster mit Läden und Blumenkästen
    tuer(p, 6, 1, 9, "dark_oak", "north")
    p.s(6, 3, 9, "glass_pane")
    for x in list(range(2, 6)) + list(range(7, 11)):
        p.s(x, 1, 9, "dark_oak_planks")
        p.f(x, 2, 9, x, 3, 9, "glass_pane")
        p.s(x, 4, 9, "dark_oak_planks")
    for x in (3, 4, 8, 9):
        p.f(x, 6, 9, x, 7, 9, "glass_pane")
        kasten(p, x, 5, 10, "dark_oak", "potted_red_tulip" if x in (3, 9) else "potted_oxeye_daisy")
    for x in (2, 5, 7, 10):
        laden(p, x, 6, 7, 10, "dark_oak")
    for z in (4, 5, 6):
        p.f(1, 2, z, 1, 3, z, "glass_pane")
        p.f(11, 2, z, 11, 3, z, "glass_pane")
    for z in (4, 6):
        p.f(1, 6, z, 1, 7, z, "glass_pane")
        p.f(11, 6, z, 11, 7, z, "glass_pane")
    for x in (3, 9):
        p.f(x, 2, 1, x, 3, 1, "glass_pane")
        p.f(x, 6, 1, x, 7, 1, "glass_pane")
    # kleine Fenster in den Giebeln
    p.s(1, 10, 5, "glass_pane")
    p.s(11, 10, 5, "glass_pane")
    # Markise in Grün und Weiß, darüber das Schild
    for x in range(1, 12):
        p.s(x, 4, 10, "lime_wool" if x % 2 else "white_wool")
    p.schild(6, 5, 10, "spruce_wall_sign[facing=south]", ["Kiko & Momo", "Laden und", "Möbelecke", ""],
             en=["Kiko & Momo", "Shop and", "Furniture", ""])
    # Kiko links: Tresen, dahinter Fässer und Regale
    p.f(2, 1, 5, 5, 1, 5, "stripped_dark_oak_wood[axis=x]")
    p.s(2, 2, 5, "lantern[hanging=false]")
    p.s(5, 2, 5, "decorated_pot[facing=south]")
    p.s(3, 1, 4, "@")
    p.f(2, 1, 2, 5, 2, 2, "barrel[facing=south]")
    p.f(2, 3, 2, 5, 3, 2, "bookshelf")
    p.schild(3, 4, 5, "spruce_hanging_sign[attached=false,rotation=0]", ["Kikos", "Laden", "", ""],
             en=["Kiko's", "Shop", "", ""])
    # Momo rechts: Tresen, ein gedeckter Tisch mit Stühlen, Lampe und Bett zum Probeliegen
    p.f(7, 1, 5, 10, 1, 5, "stripped_oak_wood[axis=x]")
    p.s(10, 2, 5, "potted_allium")
    p.figur(9, 1, 4, "momo", "&")
    tisch(p, 9, 7, holz="oak", stuehle="wo")
    p.s(10, 1, 2, "pink_bed[facing=north,part=head]")
    p.s(10, 1, 3, "pink_bed[facing=north,part=foot]")
    p.s(7, 1, 2, "oak_fence[east=false,north=false,south=false,west=false]")
    p.s(7, 2, 2, "lantern[hanging=false]")
    p.s(8, 1, 2, "bookshelf")
    p.schild(9, 4, 5, "spruce_hanging_sign[attached=false,rotation=0]", ["Momos", "Möbelecke", "", ""],
             en=["Momo's", "Furniture", "", ""])
    p.s(6, 1, 2, "potted_fern")
    laterne(p, 6, 4, 6)
    # vor der Tür: Fässer mit Kürbis und Melone, eine Bank mit Blick auf die Gasse
    for x, oben_ in ((1, "pumpkin"), (2, "melon")):
        p.s(x, 1, 10, "barrel[facing=up]")
        p.s(x, 2, 10, oben_)
    p.s(9, 1, 10, "spruce_stairs[facing=north,half=bottom]")
    p.s(10, 1, 10, "spruce_stairs[facing=north,half=bottom]")
    p.s(11, 1, 10, "potted_red_tulip")
    return p


# ---- Junipers Gärtnerei -----------------------------------------------------------------------------
def gaertnerei() -> Plan:
    """Ein Gewächshaus mit weißen Rahmen und Glasdach, drinnen Beete und Pflanztische. Davor verkauft
    Juniper unter einer blühenden Pergola Blumen und Samen."""
    p = Plan("gaertnerei", "Junipers Gärtnerei", 13, 13, figur="juniper", name_en="Juniper's Garden Shop")
    rahmen_, glas = "stripped_birch_log[axis=y]", "glass"
    # Gewächshaus x 1..11, z 1..8, Wände 1..4, Glasdach in Stufen
    p.f(1, 0, 1, 11, 0, 8, "grass_block")
    p.f(6, 0, 2, 6, 0, 8, "packed_mud")
    p.ring(1, 1, 11, 8, 1, 4, glas)
    for x in (1, 4, 8, 11):
        for z in (1, 8):
            p.f(x, 1, z, x, 4, z, rahmen_)
    for z in (4, 5):
        p.f(1, 1, z, 1, 4, z, rahmen_)
        p.f(11, 1, z, 11, 4, z, rahmen_)
    p.f(2, 1, 2, 10, 4, 7, ".")
    for k in range(3):
        p.ring(1 + k, 1 + k, 11 - k, 8 - k, 5 + k, 5 + k, glas)
        for x in (1 + k, 11 - k):
            for z in (1 + k, 8 - k):
                p.s(x, 5 + k, z, "birch_planks")
        p.f(2 + k, 5 + k, 2 + k, 10 - k, 5 + k, 7 - k, ".")
    p.f(4, 8, 4, 8, 8, 5, "birch_slab[type=bottom]")
    tuer(p, 6, 1, 8, "birch", "north")
    # drinnen: Beete an den Wänden, Pflanztische, eine Bank
    hoch = ["sunflower", "lilac", "rose_bush", "peony"]
    klein = ["cornflower", "allium", "oxeye_daisy", "azure_bluet", "red_tulip", "lily_of_the_valley", "fern"]
    for i, x in enumerate(range(2, 11)):
        if x == 6:
            continue
        b = hoch[i % 4]
        p.s(x, 1, 2, f"{b}[half=lower]")
        p.s(x, 2, 2, f"{b}[half=upper]")
    for i, z in enumerate(range(3, 8)):
        p.s(2, 1, z, klein[i % len(klein)])
        p.s(10, 1, z, klein[(i + 3) % len(klein)])
    for x in (4, 8):
        p.f(x, 1, 4, x, 1, 6, "spruce_slab[type=top]")
        for z, topf in ((4, "potted_red_tulip"), (5, "potted_fern"), (6, "potted_cornflower")):
            p.s(x, 2, z, topf if x == 4 else topf.replace("red_tulip", "orange_tulip"))
    p.s(3, 1, 7, "composter[level=5]")
    p.s(9, 1, 7, "spruce_stairs[facing=east,half=bottom]")
    laterne(p, 6, 7, 4)
    laterne(p, 6, 7, 5)
    # vorn: Juniper am Tresen unter der Pergola, Blumenbeete links und rechts
    p.f(0, 0, 9, 12, 0, 12, "grass_block")
    p.f(3, 0, 9, 9, 0, 12, "packed_mud")
    p.figur(6, 1, 10, "juniper")
    p.f(5, 1, 11, 7, 1, 11, "stripped_spruce_wood[axis=x]")
    p.s(5, 2, 11, "potted_red_tulip")
    p.s(6, 2, 11, "decorated_pot[facing=south]")
    p.s(7, 2, 11, "potted_blue_orchid")
    for x in (4, 8):
        p.f(x, 1, 11, x, 3, 11, "spruce_fence")
    for x in range(3, 10):
        for z in range(9, 13):
            p.s(x, 4, z, "flowering_azalea_leaves[persistent=true]" if (x + 2 * z) % 3
                else "azalea_leaves[persistent=true]")
    # ein Balken vorn an der Pergola trägt das Schild (Laub hält nichts)
    p.f(3, 4, 12, 9, 4, 12, "stripped_spruce_wood[axis=x]")
    p.schild(6, 3, 12, "spruce_hanging_sign[attached=false,rotation=0]",
             ["Junipers", "Gärtnerei", "Blumen & Samen", ""], en=["Juniper's", "Garden Shop", "Flowers & Seeds", ""])
    for x in (0, 1, 2, 10, 11, 12):
        for z in (9, 10, 11, 12):
            if (x + z) % 3 == 0:
                b = hoch[(x + z) % 4]
                p.s(x, 1, z, f"{b}[half=lower]")
                p.s(x, 2, z, f"{b}[half=upper]")
            else:
                p.s(x, 1, z, klein[(x * 3 + z) % len(klein)])
    return p


# ---- Post ------------------------------------------------------------------------------------------
def post() -> Plan:
    """Die Post: ein kleines Backsteinhaus mit dem Giebel zur Gasse. Drinnen sortiert Otto die Briefe in
    die Fächer hinter seinem Schalter; vor der Tür steht ein Briefkasten."""
    p = Plan("post", "Post", 11, 11, figur="otto", name_en="Post Office")
    p.f(1, 0, 1, 9, 0, 8, "spruce_planks")
    dach_z(p, 0, 10, 0, 9, 5, "deepslate_tile", giebel="white_terracotta", gz=(1, 8))
    p.ring(1, 1, 9, 8, 1, 5, "bricks")
    for x in (1, 9):
        for z in (1, 8):
            p.f(x, 1, z, x, 5, z, "spruce_log[axis=y]")
    p.f(2, 1, 2, 8, 4, 7, ".")
    p.f(2, 5, 2, 8, 5, 7, "spruce_planks")
    # vorn: Tür, Fenster, kleines Giebelfenster; seitlich und hinten je ein Fenster
    tuer(p, 5, 1, 8, "spruce", "north")
    for x in (2, 3, 7, 8):
        p.f(x, 2, 8, x, 3, 8, "glass_pane")
    for x in (1, 4, 6, 9):
        laden(p, x, 2, 3, 9, "spruce")
    p.f(5, 7, 8, 5, 8, 8, "glass_pane")
    for z in (4, 5):
        p.f(1, 2, z, 1, 3, z, "glass_pane")
        p.f(9, 2, z, 9, 3, z, "glass_pane")
    p.schild(5, 4, 9, "spruce_wall_sign[facing=south]", ["", "Post", "Briefe & Pakete", ""],
             en=["Post Office", "Letters and", "Parcels", ""])
    # Schalter mit Otto, dahinter die Fächer; Pakete, eine Wartebank und eine Laterne
    p.f(2, 1, 4, 8, 1, 4, "stripped_spruce_wood[axis=x]")
    p.s(3, 2, 4, "decorated_pot[facing=south]")
    p.s(7, 2, 4, "lantern[hanging=false]")
    p.s(5, 1, 3, "@")
    p.f(2, 1, 2, 8, 3, 2, "chiseled_bookshelf[facing=south]")
    p.s(2, 1, 6, "barrel[facing=up]")
    p.s(2, 2, 6, "barrel[facing=north]")
    p.s(2, 1, 7, "chest[facing=east]")
    p.s(8, 1, 6, "spruce_stairs[facing=east,half=bottom]")
    p.s(8, 1, 7, "spruce_stairs[facing=east,half=bottom]")
    laterne(p, 5, 4, 6)
    # vorn: Briefkasten, Blumen und ein Weg zur Tür
    p.f(5, 0, 9, 5, 0, 10, "dirt_path")
    p.s(2, 1, 10, "dark_oak_fence[east=false,north=false,south=false,west=false]")
    p.s(2, 2, 10, "light_blue_terracotta")
    p.s(2, 3, 10, "dark_oak_slab[type=bottom]")
    for x, b in ((1, "cornflower"), (3, "oxeye_daisy"), (4, "poppy"), (6, "allium"), (7, "dandelion"),
                 (8, "azure_bluet"), (9, "cornflower")):
        p.s(x, 1, 10, b)
    return p


# ---- Pennys Bank und Brunos Bauamt -------------------------------------------------------------------
def bank() -> Plan:
    """Ein solides Sandsteinhaus mit Vordach auf zwei Säulen. Links verwaltet Penny Konten und Kredite vor
    ihrem Tresor, rechts plant Bruno an seinem Kartentisch die Häuser."""
    p = Plan("bank", "Bank und Bauamt", 13, 12, figur="penny", name_en="Bank & Building Office")
    wand, sockel, saeule = "smooth_sandstone", "cut_sandstone", "chiseled_sandstone"
    p.f(1, 0, 1, 11, 0, 9, "polished_granite")
    dach_x(p, 0, 12, 0, 10, 6, "deepslate_tile", giebel=wand, gx=(1, 11))
    p.ring(1, 1, 11, 9, 1, 6, wand)
    p.ring(1, 1, 11, 9, 1, 1, sockel)
    p.ring(1, 1, 11, 9, 6, 6, sockel)
    for x in (1, 11):
        for z in (1, 9):
            p.f(x, 1, z, x, 6, z, saeule)
    p.f(2, 1, 2, 10, 5, 8, ".")
    p.f(2, 6, 2, 10, 6, 8, "dark_oak_planks")
    # vorn: Tür, hohe Fenster, Vordach auf zwei Säulen, Schild über der Tür
    tuer(p, 6, 1, 9, "dark_oak", "north")
    p.s(6, 3, 9, "glass_pane")
    for x in (2, 3, 4, 8, 9, 10):
        p.f(x, 2, 9, x, 4, 9, "glass_pane")
    for x in (4, 8):
        p.f(x, 1, 11, x, 4, 11, "sandstone_wall")
    p.f(3, 5, 10, 9, 5, 11, "smooth_sandstone_slab[type=bottom]")
    p.f(5, 0, 10, 7, 0, 11, "polished_granite")
    p.schild(6, 4, 10, "birch_wall_sign[facing=south]", ["Pennys Bank", "und Brunos", "Bauamt", ""],
             en=["Penny's Bank", "and Bruno's", "Building Office", ""])
    for z in (4, 5, 6):
        p.f(1, 2, z, 1, 4, z, "glass_pane")
        p.f(11, 2, z, 11, 4, z, "glass_pane")
    p.s(1, 8, 5, "glass_pane")
    p.s(11, 8, 5, "glass_pane")
    # Penny links: Tresen, dahinter die Tresortür
    p.f(2, 1, 5, 5, 1, 5, "stripped_dark_oak_wood[axis=x]")
    p.s(2, 2, 5, "lantern[hanging=false]")
    p.s(5, 2, 5, "decorated_pot[facing=south]")
    p.s(3, 1, 4, "@")
    p.f(2, 1, 2, 4, 3, 2, "iron_block")
    tuer(p, 3, 1, 2, "iron", "north")
    p.s(5, 1, 2, "barrel[facing=up]")
    p.s(5, 2, 2, "gold_block")
    p.schild(3, 5, 5, "spruce_hanging_sign[attached=false,rotation=0]", ["Pennys", "Bank", "", ""],
             en=["Penny's", "Bank", "", ""])
    # Bruno rechts: Kartentisch, Pult, Regale mit Plänen
    p.s(7, 1, 5, "cartography_table")
    p.f(8, 1, 5, 9, 1, 5, "stripped_spruce_wood[axis=x]")
    p.s(10, 1, 5, "lectern[facing=south]")
    p.s(8, 2, 5, "light_blue_carpet")
    p.figur(9, 1, 4, "bruno", "&")
    p.f(7, 1, 2, 10, 2, 2, "bookshelf")
    p.s(8, 3, 2, "potted_bamboo")
    p.schild(9, 5, 5, "spruce_hanging_sign[attached=false,rotation=0]", ["Brunos", "Bauamt", "", ""],
             en=["Bruno's", "Building Office", "", ""])
    p.s(6, 1, 2, "potted_fern")
    laterne(p, 6, 5, 6)
    p.s(2, 1, 8, "spruce_stairs[facing=west,half=bottom]")
    p.s(10, 1, 8, "spruce_stairs[facing=east,half=bottom]")
    return p


# ---- Rowans Laube ----------------------------------------------------------------------------------
def laube() -> Plan:
    """Ein offener Holzpavillon mit Zeltdach. In der Mitte brennt das Lagerfeuer, rundherum stehen Bänke;
    samstags abends spielt Rowan hier."""
    p = Plan("laube", "Rowans Laube", 11, 11, figur="rowan", name_en="Rowan's Gazebo")
    holz = "dark_oak"
    p.f(1, 0, 1, 9, 0, 9, "spruce_planks")
    p.f(4, 0, 4, 6, 0, 6, "cobblestone")
    p.s(5, 1, 5, "campfire[facing=south,lit=true,signal_fire=false]")
    # Pfosten und Geländer, vorn der Eingang
    for x, z in ((1, 1), (5, 1), (9, 1), (1, 5), (9, 5), (1, 9), (9, 9)):
        p.f(x, 1, z, x, 3, z, "spruce_log[axis=y]")
    for i in range(2, 9):
        if i != 5:
            p.s(i, 1, 1, "spruce_fence")
            p.s(1, 1, i, "spruce_fence")
            p.s(9, 1, i, "spruce_fence")
    for x in (2, 3, 7, 8):
        p.s(x, 1, 9, "spruce_fence")
    # Zeltdach: Ringe nach innen und oben, die Ecken voll, oben eine Öffnung für den Rauch
    for k in range(5):
        y, a, b = 4 + k, k, 10 - k
        for i in range(a, b + 1):
            for x, z, f in ((i, a, "south"), (i, b, "north"), (a, i, "east"), (b, i, "west")):
                ecke = (x in (a, b)) and (z in (a, b))
                p.s(x, y, z, f"{holz}_planks" if ecke else f"{holz}_stairs[facing={f},half=bottom]")
        if b - a > 2:
            p.f(a + 1, y, a + 1, b - 1, y, b - 1, ".")
    p.s(5, 8, 5, ".")
    p.s(5, 9, 5, f"{holz}_slab[type=bottom]")
    # Bänke rund ums Feuer, Rowan hinter dem Feuer mit Blick zur Gasse
    for z in (4, 5, 6):
        p.s(3, 1, z, "spruce_stairs[facing=west,half=bottom]")
        p.s(7, 1, z, "spruce_stairs[facing=east,half=bottom]")
    for x in (4, 6):
        p.s(x, 1, 7, "spruce_stairs[facing=south,half=bottom]")
    p.s(5, 1, 3, "@")
    p.s(3, 1, 2, "barrel[facing=up]")
    p.s(7, 1, 2, "oak_log[axis=x]")
    p.s(8, 1, 2, "oak_log[axis=x]")
    for x, z in ((2, 2), (8, 2), (2, 8), (8, 8)):
        laterne(p, x, 5, z)
    # Weg zur Gasse und das Schild am Eingang
    p.f(5, 0, 9, 5, 0, 10, "dirt_path")
    p.s(8, 1, 10, "spruce_fence[east=false,north=false,south=false,west=false]")
    p.schild(8, 2, 10, "spruce_sign[rotation=0]", ["Rowans", "Lagerfeuer", "Sa. abends", ""],
             en=["Rowan's", "Campfire", "Sat. evenings", ""])
    return p


# ---- Sternenkeller (Club) ----------------------------------------------------------------------------
def sternenkeller() -> Plan:
    """Der Eingang zum Club: ein dunkles Backsteinhaus mit Vordach, Sternen an der Fassade und lila
    Fenstern. Die Tür führt hinunter in den Keller (das Plugin bringt alle hin, solange geöffnet ist).
    Schild 1 neben der Tür nennt die Öffnungszeiten und ob gerade offen ist."""
    p = Plan("sternenkeller", "Sternenkeller", 9, 11, name_en="Star Cellar")
    wand, saeule = "deepslate_bricks", "polished_deepslate"
    # das Haus: x 1..7, z 3..9, Wände bis Schicht 5, flaches Dach mit Brüstung
    p.f(1, 0, 3, 7, 0, 9, "polished_deepslate")
    p.ring(1, 3, 7, 9, 1, 5, wand)
    for x in (1, 7):
        for z in (3, 9):
            p.f(x, 1, z, x, 6, z, saeule)
    p.f(2, 1, 4, 6, 5, 8, ".")
    p.f(1, 6, 3, 7, 6, 9, "deepslate_tiles")
    p.ring(1, 3, 7, 9, 7, 7, "deepslate_brick_wall")
    p.s(4, 5, 6, "shroomlight")
    # lila Fenster an den Seiten, drinnen glimmt es
    for x in (1, 7):
        p.f(x, 2, 5, x, 3, 7, "purple_stained_glass_pane")
    # Tür mit Bogen, Vordach mit Teppich, darüber das Namensschild; Sterne an der Fassade
    tuer(p, 4, 1, 9, "dark_oak", "north")
    p.s(4, 3, 9, "chiseled_deepslate")
    for x in (3, 4, 5):
        p.s(x, 3, 10, "dark_oak_trapdoor[facing=south,half=top,open=false]")
        p.s(x, 4, 10, "purple_carpet")
    p.schild(4, 5, 10, "dark_oak_wall_sign[facing=south]", ["", "Sternenkeller", "", ""], en=["", "Star Cellar", "", ""])
    for x, y in ((2, 4), (6, 4), (3, 5), (5, 5)):
        p.s(x, y, 9, "pearlescent_froglight")
    p.s(2, 2, 10, "amethyst_cluster[facing=south]")
    p.schild(6, 2, 10, "dark_oak_wall_sign[facing=south]", ["", "", "", ""], ch=DYNAMISCH[0])
    # Weg zur Tür, Laternen auf Pfosten
    p.f(3, 0, 10, 5, 0, 10, "deepslate_tiles")
    for x in (1, 7):
        p.s(x, 1, 10, "deepslate_brick_wall")
        laterne(p, x, 2, 10, haengend=False)
    return p


def keller() -> Plan:
    """Der Club unter dem Sternenkeller, 17 × 17 Blöcke tief unter der Gasse. In der Mitte die Tanzfläche
    aus dunklem Glas über Seelaternen (das Plugin lässt sie im Takt der Musik in Farben leuchten), hinten
    das DJ-Pult mit Lux, links die Saftbar, rechts die Lounge. Über der Tanzfläche hängt an einer Kette die
    Discokugel, an der Decke funkeln Sterne. Durch die Tür vorn geht es wieder hinauf in die Gasse."""
    p = Plan("keller", "Im Sternenkeller", 17, 17, figur="lux", name_en="Inside the Star Cellar")
    w = 16
    wand = "polished_blackstone_bricks"
    p.f(0, 0, 0, w, 0, w, "polished_blackstone")
    p.ring(0, 0, w, w, 1, 7, wand)
    p.f(1, 1, 1, w - 1, 1, w - 1, "dark_oak_planks")
    p.f(1, 2, 1, w - 1, 7, w - 1, ".")
    p.f(0, 8, 0, w, 8, w, "deepslate_tiles")
    # lila glimmende Säulen in den Wänden
    for x, z in ((0, 4), (0, 12), (w, 4), (w, 12), (4, 0), (12, 0), (4, w), (12, w)):
        p.f(x, 2, z, x, 7, z, "crying_obsidian")
    # Tanzfläche 7 × 7: dunkles Glas über Seelaternen
    p.f(5, 0, 5, 11, 0, 11, "sea_lantern")
    p.f(5, 1, 5, 11, 1, 11, "black_stained_glass")
    # Discokugel an der Kette über der Mitte
    p.f(8, 6, 8, 8, 7, 8, "iron_chain[axis=y]")
    # DJ-Pult hinten auf einer Bühne: Plattenspieler, Mischpult, Boxen; Lux dahinter
    p.f(5, 2, 1, 11, 2, 3, wand)
    p.figur(8, 3, 2, "lux")
    for x in (6, 10):
        p.s(x, 3, 3, "jukebox")
    for x in (7, 8, 9):
        p.s(x, 3, 3, "polished_blackstone")
    p.s(8, 4, 3, "daylight_detector")
    for x in (5, 11):
        p.f(x, 3, 1, x, 4, 1, "note_block")
        p.s(x, 5, 1, "polished_blackstone_slab[type=bottom]")
        p.s(x, 3, 3, "amethyst_cluster[facing=up]")
    p.schild(8, 6, 1, "crimson_wall_sign[facing=south]", ["", "Sternenkeller", "", ""], en=["", "Star Cellar", "", ""])
    for x, y in ((2, 5), (6, 6), (10, 6), (14, 5)):
        p.s(x, y, 0, "pearlescent_froglight")
    # Saftbar links: Tresen, Regal mit Flaschen und Kerzen, Hocker, Laternen darüber
    for z in range(5, 12):
        p.s(3, 2, z, "stripped_dark_oak_wood[axis=y]")
        p.s(3, 3, z, "dark_oak_slab[type=bottom]")
        p.s(1, 2, z, "barrel[facing=east]")
    regal = ["brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]", "pink_candle[candles=3,lit=true]",
             "potted_fern", "decorated_pot[facing=east]"]
    for i, z in enumerate(range(5, 12)):
        p.s(1, 3, z, regal[i % len(regal)])
    p.f(1, 4, 5, 1, 4, 11, "dark_oak_slab[type=top]")
    p.schild(1, 5, 8, "dark_oak_wall_sign[facing=east]", ["Saftbar", "Kakao, Limo", "& Sternenpunsch", ""],
             en=["Juice Bar", "cocoa, lemonade", "& star punch", ""])
    for z in (6, 8, 10):
        p.s(4, 2, z, "dark_oak_fence[east=false,north=false,south=false,west=false]")
        p.s(4, 3, z, "purple_carpet")
    for z in (6, 10):
        laterne(p, 3, 7, z)
    # Lounge rechts: Sofa aus Karmesinholz mit Armlehnen, kleine Tische mit Kerzen
    for z in range(5, 12):
        p.s(15, 2, z, "crimson_stairs[facing=east,half=bottom]")
    p.s(15, 2, 4, "crimson_trapdoor[facing=north,half=bottom,open=true]")
    p.s(15, 2, 12, "crimson_trapdoor[facing=south,half=bottom,open=true]")
    for z, oben in ((6, "magenta_candle[candles=2,lit=true]"), (8, "potted_azalea_bush"), (10, "magenta_candle[candles=3,lit=true]")):
        p.s(13, 2, z, "polished_blackstone_slab[type=top]")
        p.s(13, 3, z, oben)
    # Sterne an der Decke: Endstäbe und Amethyst
    for x, z in ((3, 3), (13, 3), (3, 14), (13, 14), (8, 13), (1, 13), (15, 13)):
        p.s(x, 7, z, "end_rod[facing=down]")
    for x, z in ((5, 4), (11, 4), (5, 12), (11, 12), (14, 8)):
        p.s(x, 7, z, "amethyst_cluster[facing=down]")
    # vorn: Tür hinauf, daneben ein Schild, Pflanzen in den Ecken
    tuer(p, 8, 2, w, "crimson", "north")
    p.s(8, 4, w, "chiseled_polished_blackstone")
    p.schild(9, 3, w - 1, "crimson_wall_sign[facing=north]", ["", "Hinauf zur", "Lindengasse", ""],
             en=["", "Up to", "Linden Lane", ""])
    for x in (1, w - 1):
        p.s(x, 2, w - 1, "potted_flowering_azalea_bush")
    return p


def alle() -> list[Plan]:
    plaene = [bahnhof(), atelier(), cafe(), imkerei(), wagen(), ballon(), brett(), tafel(), brunnen(), wohnhaus(),
              museum(), kaufladen(), gaertnerei(), post(), bank(), laube(), sternenkeller(), keller()]
    for p in plaene:
        p.verbinden()
        p.pfade()
    return plaene


# Größe der Bauplätze (Breite × Tiefe, ungedreht) wie in LindengasseLayout.PLAETZE
PLAETZE = {"bahnhof": (15, 9), "atelier": (15, 13), "cafe": (17, 16), "imkerei": (17, 16), "wagen": (13, 12),
           "ballon": (15, 15), "brett": (7, 3), "tafel": (7, 5), "brunnen": (7, 7), "museum": (29, 16), "laden": (13, 12),
           "gaertnerei": (13, 13), "post": (11, 11), "bank": (13, 12), "laube": (11, 11),
           "haus_nw": (9, 11), "sternenkeller": (9, 11), "keller": (17, 17)}

WERTE = {
    "haus_nw": {"wand": "light_blue_terracotta", "holz": "spruce", "laden": "spruce", "dach": "deepslate_tile",
                "farbe": "light_blue"},
}
# Häuser nach dem Plan eines anderen: Name, Vorlage, Werte, Namensschild, englischer Name und Namensschild
# (Das „Haus mit den blauen Läden“ war bis 1.0 eine solche Kopie; an seiner Stelle steht seit 1.1 der Sternenkeller.)
KOPIEN: dict[str, tuple] = {}


def platzliste() -> str:
    """Die Bauplätze für den Kopf der Datei, vier je Zeile."""
    gleich: dict[tuple[int, int], list[str]] = {}
    for hid, groesse in PLAETZE.items():
        gleich.setdefault(groesse, []).append(hid)
    teile = [f"{', '.join(ids)} {b} × {t}" for (b, t), ids in gleich.items()]
    zeilen, zeile = [], ""
    for t in teile:
        if zeile and len(zeile) + len(t) + 3 > 100:
            zeilen.append(zeile)
            zeile = ""
        zeile = f"{zeile}   {t}" if zeile else t
    zeilen.append(zeile)
    return "\n".join("#   " + z for z in zeilen)


KOPF = """# ──────────────────────────────────────────────────────────────────────────────
#  Pfotenhain – Die Lindengasse
#  Nach Änderungen: /pfote lindengasse bauen
# ──────────────────────────────────────────────────────────────────────────────
#
# Die Häuser der Lindengasse, der Mitte für alle: Bahnhof, Läden, Museum, Post, Bank, Café und mehr.
# Das Plugin legt die Welt "pfotenhain_lindengasse" selbst an und baut beim ersten Start alle Häuser.
# Wer hier etwas ändert, baut sie mit /pfote lindengasse bauen neu: Der Bauplatz wird dabei geräumt
# (Leerzeichen im Plan werden zu dem, was der Lageplan dort vorsieht, meist Wiese und Luft).
#
# Jedes Haus steht auf einem festen Bauplatz (sein Name ist der Schlüssel) und darf höchstens so groß
# sein (Breite × Tiefe, vorne = Süden), höchstens 32 Schichten hoch:
{plaetze}
# Das Plugin dreht jedes Haus so, dass seine Vorderseite zur Gasse (oder zum Platz) zeigt. Der Bauplatz
# "keller" liegt 24 Blöcke unter der Gasse, unter dem Sternenkeller: Dort ist der Club. Leerzeichen sind
# dort Stein, alles, was Raum sein soll, steht also als Punkt im Plan.
#
#   name      Anzeigename
#   figur     wer hier arbeitet; steht auf dem Zeichen "@" im Plan und schaut nach vorn
#   figuren   weitere Figuren auf eigenen Zeichen, z. B. "&": momo (das Zeichen steht nicht unter
#             zeichen und kommt im Plan genau einmal vor)
#   wie       übernimmt Zeichen und Schichten eines anderen Hauses (mit eigenen "werte")
#   werte     Platzhalter in den Blöcken, z. B. {{holz}} → spruce
#   schilder  Text der Schilder: Zeichen → bis zu vier Zeilen (je höchstens 15 Zeichen)
#   waende    Ausstellungswände des Museums (fische, insekten, fossilien): x, y, z ist die Mitte des
#             ersten Stücks unten links in Blöcken des Plans (y zählt wie die Schichten), blick die Richtung, in
#             die man auf die Wand schaut (north, east, south, west im ungedrehten Plan), pro-reihe die
#             Stücke je Reihe. Die Stücke reihen sich mit 1,3 Blöcken Abstand nach rechts, die Reihen
#             mit 1,45 Blöcken nach oben.
#   zeichen   welcher Buchstabe welcher Block ist (in Anführungszeichen)
#   schichten von unten nach oben; die erste Schicht liegt auf Bodenhöhe. Jede Schicht sind
#             Reihen von Norden nach Süden, jede Reihe Zeichen von Westen nach Osten.
#             Leerzeichen = Lageplan; Punkt = Luft; @ (und die Zeichen unter figuren) = Platz einer Figur.
#
# Die Glocke am Bahnhof öffnet den Fahrplan. Schilder mit den Zeichen 1 bis 5 beschreibt das Plugin
# selbst: am Schwarzen Brett die Aushänge des Tages, an der Siegertafel die Besten des Naturtags, am
# Café die Tageskarte (das Getränk der Jahreszeit, mittags der Mittagsschlaf), an Zaras Wagen, ob
# Zara gerade da ist, und am Sternenkeller, wann der Club offen hat. Wasser im Brunnen fließt nach dem
# Bauen los. Englische Namen und Schilder: sprache/en/lindengasse.yml.
#
# Erzeugt von tools/lindengasse.py.

haeuser:
"""

KOPF_EN = """# ──────────────────────────────────────────────────────────────────────────────
#  Pfotenhain – English names and signs of Linden Lane
#  After changes: /paw reload
#  Signs: /paw lane build
# ──────────────────────────────────────────────────────────────────────────────
#
# The English texts for lindengasse.yml, used when config.yml says sprache: "en".
# Only names and texts live here. Everything else (the houses themselves)
# stays in lindengasse.yml in the main folder, and the keys here must match the keys there.
# Anything missing here is shown in German.
#
#   haeuser.<id>.name       what the house is called
#   haeuser.<id>.schilder   sign texts: character → up to four lines of at most 15 characters
# Signs that already stand in the world change after /paw lane build.
#
# Generated by tools/lindengasse.py.

haeuser:
"""


def q(text: str) -> str:
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def zahl(v: float) -> str:
    return f"{v:g}" if v != int(v) else f"{v:.1f}"


def eintrag(hid: str, name: str, figur: str, plan: Plan | None, werte: dict, wie: str | None,
            schilder: dict, figuren: dict | None = None, waende: dict | None = None) -> str:
    z = [f"  {hid}:", f"    name: {q(name)}"]
    if figur:
        z.append(f"    figur: {figur}")
    if figuren:
        z.append("    figuren:")
        for k, npc in figuren.items():
            z.append(f"      {q(k)}: {npc}")
    if wie:
        z.append(f"    wie: {wie}")
    if werte:
        z.append("    werte:")
        for k, v in werte.items():
            z.append(f"      {k}: {q(v)}")
    if schilder:
        z.append("    schilder:")
        for k, zeilen in schilder.items():
            z.append(f"      {q(k)}: [{', '.join(q(t) for t in zeilen)}]")
    if waende:
        z.append("    waende:")
        for a, w in waende.items():
            z.append(f"      {a}: {{x: {zahl(w['x'])}, y: {zahl(w['y'])}, z: {zahl(w['z'])}, "
                     f"blick: {w['blick']}, pro-reihe: {w['pro_reihe']}}}")
    if plan is not None:
        z.append("    zeichen:")
        for k in sorted(plan.pal):
            z.append(f"      {q(k)}: {q(plan.pal[k])}")
        z.append("    schichten:")
        for i, schicht in enumerate(plan.schichten()):
            z.append(f"      - # Schicht {i}")
            for reihe in schicht:
                z.append(f"        - {q(reihe)}")
    return "\n".join(z)


def main():
    teile = [KOPF.format(plaetze=platzliste())]
    teile_en = [KOPF_EN]
    plaene = alle()
    for p in plaene:
        b, t = PLAETZE[p.id]
        assert p.W <= b and p.D <= t, (p.id, p.W, p.D, b, t)
        for ch in p.figuren:
            anzahl = sum(r.count(ch) for schicht in p.g for r in schicht)
            assert anzahl == 1, (p.id, ch, anzahl)
        weitere = {k: v for k, v in p.figuren.items() if k != "@"}
        teile.append(eintrag(p.id, p.name, p.figuren.get("@", ""), p, WERTE.get(p.id, {}), None, p.schilder,
                             weitere, p.waende) + "\n")
        teile_en.append(eintrag(p.id, p.name_en, "", None, {}, None, p.schilder_en) + "\n")
    for hid, (name, wie, werte, zeilen, name_en, zeilen_en) in KOPIEN.items():
        teile.append(eintrag(hid, name, "", None, werte, wie, {NAMENSSCHILD[wie]: zeilen}) + "\n")
        teile_en.append(eintrag(hid, name_en, "", None, {}, None, {NAMENSSCHILD[wie]: zeilen_en}) + "\n")
    text, text_en = "\n".join(teile), "\n".join(teile_en)
    daten, daten_en = yaml.safe_load(text), yaml.safe_load(text_en)
    alle_ids = {p.id for p in plaene} | set(KOPIEN)
    assert set(daten["haeuser"]) == alle_ids == set(PLAETZE), daten["haeuser"].keys()
    assert set(daten_en["haeuser"]) == alle_ids
    for hid, e in daten_en["haeuser"].items():
        assert set(e.get("schilder", {})) == set(daten["haeuser"][hid].get("schilder", {})), hid
        assert len(e["name"]) <= 32, hid
    for p in plaene:
        eintrag_ = daten["haeuser"][p.id]
        assert all(len(k) == 1 for k in eintrag_["zeichen"]), p.id
        print(f"  {p.id:10} {p.W:2} × {p.D:2} × {len(eintrag_['schichten']):2}  {len(p.pal):2} Blockarten"
              + (f"  Figuren: {', '.join(p.figuren.values())}" if p.figuren else ""))
    ZIEL.write_text(text, encoding="utf-8")
    ZIEL_EN.write_text(text_en, encoding="utf-8")
    print(f"{ZIEL.relative_to(ROOT)}: {len(daten['haeuser'])} Häuser")
    print(f"{ZIEL_EN.relative_to(ROOT)}: Namen und Schilder auf Englisch")


if __name__ == "__main__":
    main()
