"""Musiktheorie-Grundlagen: Tonarten, Akkorde (Stufen-Notation), Voicings.

Akkorde werden als Stufen geschrieben, relativ zur Tonika der Tonart:
    "Imaj7"  "vi9"  "ii7"  "V7sus4"  "IVmaj7"  "bVIImaj7"  "iii7"  "V/3"
Großbuchstaben = Dur-Basis, Kleinbuchstaben = Moll-Basis. Optionale Endung:
    maj7 maj9 6 69 add9 sus2 sus4 7sus4 9sus4 7 9 13 hd7 o7 o + maj7#11
Ein Schrägstrich legt den Basston fest, relativ zum Akkord: /3 /5 /7 /b7
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field

NOTE_PC = {
    "C": 0, "C#": 1, "Db": 1, "D": 2, "D#": 3, "Eb": 3, "E": 4, "F": 5, "F#": 6,
    "Gb": 6, "G": 7, "G#": 8, "Ab": 8, "A": 9, "A#": 10, "Bb": 10, "B": 11,
}

MODES = {
    "major": [0, 2, 4, 5, 7, 9, 11],
    "lydian": [0, 2, 4, 6, 7, 9, 11],
    "mixolydian": [0, 2, 4, 5, 7, 9, 10],
    "dorian": [0, 2, 3, 5, 7, 9, 10],
    "minor": [0, 2, 3, 5, 7, 8, 10],
}

_NUMERALS = {"I": 0, "II": 2, "III": 4, "IV": 5, "V": 7, "VI": 9, "VII": 11}

# Intervalle über dem Akkordgrundton
_UPPER = {
    "": [0, 4, 7],
    "maj7": [0, 4, 7, 11],
    "maj9": [0, 4, 7, 11, 14],
    "maj7#11": [0, 4, 7, 11, 18],
    "6": [0, 4, 7, 9],
    "69": [0, 4, 7, 9, 14],
    "add9": [0, 4, 7, 14],
    "sus2": [0, 2, 7],
    "sus4": [0, 5, 7],
    "7sus4": [0, 5, 7, 10],
    "9sus4": [0, 5, 7, 10, 14],
    "7": [0, 4, 7, 10],
    "9": [0, 4, 7, 10, 14],
    "13": [0, 4, 10, 14, 21],
    "+": [0, 4, 8],
    "o": [0, 3, 6],
    "o7": [0, 3, 6, 9],
    "hd7": [0, 3, 6, 10],
}
_LOWER = {
    "": [0, 3, 7],
    "7": [0, 3, 7, 10],
    "9": [0, 3, 7, 10, 14],
    "11": [0, 3, 7, 10, 14, 17],
    "6": [0, 3, 7, 9],
    "add9": [0, 3, 7, 14],
    "maj7": [0, 3, 7, 11],
    "hd7": [0, 3, 6, 10],
    "o": [0, 3, 6],
    "o7": [0, 3, 6, 9],
}

_CHORD_RE = re.compile(r"^(b|#)?(VII|VI|IV|V|III|II|I|vii|vi|iv|v|iii|ii|i)([^/]*)(?:/(b?\d+))?$")


@dataclass(frozen=True)
class Chord:
    symbol: str
    root: int            # Tonklasse 0..11 (absolut)
    intervals: tuple     # Intervalle über dem Grundton (inkl. Optionen)
    bass: int            # Tonklasse des Basstons
    minor: bool

    @property
    def pcs(self) -> set:
        return {(self.root + i) % 12 for i in self.intervals}

    @property
    def core_pcs(self) -> set:
        """Grundton, Terz/Sus, Quinte, Septime – ohne Optionstöne (9, 11, 13)."""
        return {(self.root + i) % 12 for i in self.intervals if i < 12}

    @property
    def third_pc(self) -> int:
        for i in self.intervals:
            if i in (3, 4):
                return (self.root + i) % 12
        for i in self.intervals:
            if i in (2, 5):
                return (self.root + i) % 12
        return self.root

    @property
    def fifth_pc(self) -> int:
        for i in self.intervals:
            if i in (6, 7, 8):
                return (self.root + i) % 12
        return (self.root + 7) % 12

    @property
    def seventh_pc(self):
        for i in self.intervals:
            if i in (9, 10, 11) and self.intervals != (0, 4, 7, 9):
                return (self.root + i) % 12
        return None


def parse_chord(symbol: str, key_pc: int) -> Chord:
    m = _CHORD_RE.match(symbol.strip())
    if not m:
        raise ValueError(f"Unbekannter Akkord: {symbol!r}")
    acc, numeral, quality, slash = m.groups()
    minor = numeral[0].islower()
    offset = _NUMERALS[numeral.upper()]
    if acc == "b":
        offset -= 1
    elif acc == "#":
        offset += 1
    root = (key_pc + offset) % 12
    table = _LOWER if minor else _UPPER
    if quality not in table:
        raise ValueError(f"Unbekannte Akkordart {quality!r} in {symbol!r}")
    intervals = tuple(table[quality])
    bass = root
    if slash:
        flat = slash.startswith("b")
        num = int(slash.lstrip("b"))
        rel = {3: 4 if not minor else 3, 5: 7, 7: 10 if (minor or quality in ("7", "9", "13")) else 11,
               2: 2, 4: 5, 6: 9}[num]
        if num == 3 and quality.startswith("sus"):
            rel = 5
        if flat:
            rel -= 1
        bass = (root + rel) % 12
    return Chord(symbol=symbol, root=root, intervals=intervals, bass=bass, minor=minor)


def scale_pcs(key_pc: int, mode: str) -> list:
    return [(key_pc + s) % 12 for s in MODES[mode]]


def pitches_in_range(pcs, lo: int, hi: int) -> list:
    pcs = set(pcs)
    return [p for p in range(lo, hi + 1) if p % 12 in pcs]


def nearest_pitch(pc: int, around: int) -> int:
    """Tonhöhe mit Tonklasse pc, die am nächsten an 'around' liegt."""
    base = around - ((around - pc) % 12)
    cands = [base, base + 12, base - 12]
    return min(cands, key=lambda p: abs(p - around))


# ---------------------------------------------------------------------------
# Voicings
# ---------------------------------------------------------------------------

@dataclass
class Voicer:
    """Erzeugt Akkord-Voicings mit weicher Stimmführung."""
    lo: int = 50
    hi: int = 76
    size: int = 4
    rootless: bool = False
    prev: list = field(default_factory=list)

    def voice(self, chord: Chord) -> list:
        tones = list(chord.intervals)
        # Bei 5+ Tönen: Quinte weglassen (klingt offener), ggf. Grundton weglassen
        if len(tones) > self.size and 7 in tones:
            tones.remove(7)
        if self.rootless and len(tones) >= 4 and 0 in tones:
            tones.remove(0)
        while len(tones) > self.size:
            tones.pop()  # höchste Option zuletzt entfernen
        pcs = [(chord.root + t) % 12 for t in tones]
        best, best_score = None, None
        for bottom in range(self.lo, self.lo + 12):
            for rot in range(len(pcs)):
                order = pcs[rot:] + pcs[:rot]
                notes, cur = [], bottom
                for pc in order:
                    cur = cur + ((pc - cur) % 12)
                    notes.append(cur)
                    cur += 1
                if notes[-1] > self.hi or notes[0] < self.lo:
                    continue
                score = self._score(notes)
                if best_score is None or score < best_score:
                    best, best_score = notes, score
        if best is None:  # Fallback: einfach eng ab lo
            best, cur = [], self.lo
            for pc in pcs:
                cur = cur + ((pc - cur) % 12)
                best.append(cur)
                cur += 1
        self.prev = best
        return best

    def _score(self, notes: list) -> float:
        score = 0.0
        if self.prev:
            # Stimmführung: Summe der Bewegungen (sortierte Stimmen)
            a, b = sorted(self.prev), sorted(notes)
            n = min(len(a), len(b))
            score += sum(abs(a[i] - b[i]) for i in range(n))
            score += 2.0 * abs(a[-1] - b[-1])  # Oberstimme besonders ruhig
        else:
            center = (self.lo + self.hi) / 2
            score += abs(sum(notes) / len(notes) - center)
        # Tiefe enge Intervalle vermeiden (Matsch)
        for x, y in zip(notes, notes[1:]):
            if x < 52 and (y - x) <= 4:
                score += 6
            if (y - x) == 1 and x < 64:
                score += 3
        return score
