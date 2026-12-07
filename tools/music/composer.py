"""Prozeduraler Komponist für gemütliche Spielmusik.

Aus einer TrackSpec (Tonart, Tempo, Akkordfolgen, Instrumente, Stil) entsteht ein
Song: mehrere Spuren mit Noten in Schlägen. Die Melodie folgt einer klassischen
Perioden-Struktur (Vordersatz/Nachsatz) mit wiederkehrenden Motiven, damit sie
wie komponiert klingt und nicht wie Zufall.
"""
from __future__ import annotations

import math
import random
import zlib
from dataclasses import dataclass, field, replace

from . import patterns as P
from .theory import NOTE_PC, Chord, Voicer, nearest_pitch, parse_chord, pitches_in_range, scale_pcs

# (Bank, Programm) im SoundFont (MuseScore General, GM-kompatibel)
PRESETS = {
    "grand": (0, 0), "bright_grand": (0, 1), "mellow_grand": (8, 0), "tine_ep": (0, 4),
    "fm_ep": (0, 5), "detuned_ep": (8, 4), "celesta": (0, 8), "glockenspiel": (0, 9),
    "music_box": (0, 10), "vibraphone": (0, 11), "marimba": (0, 12), "xylophone": (0, 13),
    "tubular_bells": (0, 14), "dulcimer": (0, 15), "accordion": (0, 21), "harmonica": (0, 22),
    "bandoneon": (0, 23), "nylon_guitar": (0, 24), "steel_guitar": (0, 25), "jazz_guitar": (0, 26),
    "clean_guitar": (0, 27), "ukulele": (8, 24), "mandolin": (16, 25), "twelve_string": (8, 25),
    "acoustic_bass": (0, 32), "fingered_bass": (0, 33), "picked_bass": (0, 34),
    "fretless_bass": (0, 35), "violin": (0, 40), "viola": (0, 41), "cello": (0, 42),
    "contrabass": (0, 43), "pizzicato": (0, 45), "harp": (0, 46), "strings": (0, 48),
    "strings_slow": (0, 49), "synth_strings": (0, 50), "choir": (0, 52), "voice_oohs": (0, 53),
    "trumpet_mute": (0, 59), "french_horn": (0, 60), "soprano_sax": (0, 64), "alto_sax": (0, 65),
    "oboe": (0, 68), "english_horn": (0, 69), "bassoon": (0, 70), "clarinet": (0, 71),
    "piccolo": (0, 72), "flute": (0, 73), "recorder": (0, 74), "pan_flute": (0, 75),
    "whistle": (0, 78), "ocarina": (0, 79), "fantasia": (0, 88), "warm_pad": (0, 89),
    "space_voice": (0, 91), "bowed_glass": (0, 92), "halo_pad": (0, 94), "crystal": (0, 98),
    "atmosphere": (0, 99), "koto": (0, 107), "kalimba": (0, 108), "banjo": (0, 105),
    "tinker_bell": (0, 112), "steel_drums": (0, 114),
    # Schlagzeug-Sets (Kanal 10)
    "kit_standard": (128, 0), "kit_room": (128, 8), "kit_jazz": (128, 32), "kit_brush": (128, 40),
}

PIANO_LIKE = {"grand", "bright_grand", "mellow_grand", "tine_ep", "fm_ep", "detuned_ep"}
PLUCKED = {"kalimba", "music_box", "celesta", "glockenspiel", "marimba", "vibraphone", "harp",
           "nylon_guitar", "steel_guitar", "jazz_guitar", "ukulele", "mandolin", "koto",
           "pizzicato", "steel_drums", "xylophone", "dulcimer", "banjo", "tinker_bell"}


def stable_seed(*parts) -> int:
    return zlib.crc32("|".join(str(p) for p in parts).encode("utf-8"))


# ---------------------------------------------------------------------------
# Datenstrukturen
# ---------------------------------------------------------------------------

@dataclass
class Note:
    start: float
    dur: float
    pitch: int
    vel: int


@dataclass
class Inst:
    preset: str
    pattern: str | None = None
    vel: int = 70
    lo: int | None = None
    hi: int | None = None
    pan: int = 64
    gain_db: float = 0.0
    reverb: float | None = None
    size: int = 4
    rootless: bool = False
    style: str | None = None      # Gegenstimme: fills | harmony | guide
    lowpass: float | None = None  # Hz, für "Filz-Klavier" usw.


@dataclass
class Part:
    name: str
    inst: Inst
    notes: list = field(default_factory=list)
    pedal: list = field(default_factory=list)  # (start, ende) in Schlägen

    @property
    def bank_program(self):
        return PRESETS[self.inst.preset]

    @property
    def is_drum(self) -> bool:
        return PRESETS[self.inst.preset][0] == 128


@dataclass
class TrackSpec:
    id: str
    title: str
    key: str
    mode: str = "major"
    bpm: float = 90
    meter: int = 4
    swing: float = 0.0
    form: tuple = ("intro", "A", "A", "B", "A", "outro")
    prog: dict = field(default_factory=dict)
    section_bars: int = 8
    intro_bars: int = 2
    outro_bars: int = 2
    melody: Inst | None = None
    melody_alt: Inst | None = None
    counter: Inst | None = None
    comp: Inst | None = None
    comp2: Inst | None = None
    pad: Inst | None = None
    bass: Inst | None = None
    drums: Inst | None = None
    melody_style: str = "medium"
    b_style: str | None = None
    penta: bool = False
    jazz: float = 0.3
    lofi: float = 0.0
    reverb: float = 0.3
    loudness: float = -18.0
    ritard: float = 0.86
    seed: str | None = None
    theme_from: str | None = None   # Melodie eines anderen Tracks übernehmen (Leitmotiv)
    arrangement: dict | None = None
    category: str = "music"
    mood: str = "day"


@dataclass
class Bar:
    index: int
    start: float
    beats: int
    section: str          # z. B. "A1", "B1", "intro"
    pos: int              # Takt innerhalb des Abschnitts
    length: int           # Länge des Abschnitts in Takten
    chords: list          # [(offset, Chord, dauer)]

    def chord_at(self, t: float) -> Chord:
        current = self.chords[0][1]
        for off, ch, _ in self.chords:
            if off <= t + 1e-6:
                current = ch
        return current


@dataclass
class Song:
    spec: TrackSpec
    bars: list
    parts: dict
    tempo_map: list        # [(schlag, bpm)]
    total_beats: float


# Gemeinsamer Speicher für Leitmotive (Melodien in Tonleiterstufen)
THEMES: dict = {}


# ---------------------------------------------------------------------------
# Hilfsfunktionen
# ---------------------------------------------------------------------------

def _section_labels(form):
    counts, out = {}, []
    for s in form:
        if s in ("intro", "outro"):
            out.append(s)
            continue
        counts[s] = counts.get(s, 0) + 1
        out.append(f"{s}{counts[s]}")
    return out


def _parse_bar_entries(entries, key_pc, meter):
    """['Imaj7', 'ii7 V7', 'vi9:2'] -> Liste von Takten mit Akkordsegmenten."""
    bars = []
    for entry in entries:
        hold = 1
        if ":" in entry:
            entry, h = entry.rsplit(":", 1)
            hold = int(h)
        symbols = entry.split()
        seg = meter / len(symbols)
        chords = [(i * seg, parse_chord(sym, key_pc), seg) for i, sym in enumerate(symbols)]
        bars.append(chords)
        for _ in range(hold - 1):
            last = chords[-1][1]
            bars.append([(0.0, last, float(meter))])
    return bars


def _swing_time(t: float, swing: float) -> float:
    if swing <= 0:
        return t
    beat = math.floor(t + 1e-9)
    frac = t - beat
    split = 0.5 + swing
    if frac < 0.5:
        return beat + frac * (split / 0.5)
    return beat + split + (frac - 0.5) * ((1 - split) / 0.5)


# ---------------------------------------------------------------------------
# Melodie
# ---------------------------------------------------------------------------

class MelodyWriter:
    def __init__(self, rng, key_pc, mode, lo, hi, meter, jazz, penta):
        self.rng = rng
        self.key_pc = key_pc
        self.scale = scale_pcs(key_pc, mode)
        self.meter = meter
        self.jazz = jazz
        self.penta = penta
        self.lo, self.hi = lo, hi
        self.scale_pitches = pitches_in_range(self.scale, lo - 7, hi + 7)
        if penta:
            deg = [0, 1, 2, 4, 5] if mode in ("major", "lydian", "mixolydian") else [0, 2, 3, 4, 6]
            self.penta_pcs = {self.scale[d] for d in deg}
        else:
            self.penta_pcs = set(self.scale)
        self.prev = None
        self.prev_interval = 0

    # --- Bewertung --------------------------------------------------------
    def chord_costs(self, chord: Chord) -> dict:
        """Tonklasse -> Kosten für betonte Zählzeiten (klein = gut)."""
        costs = {}
        root = chord.root
        for iv in chord.intervals:
            pc = (root + iv) % 12
            if iv == 0:
                c = 0.45
            elif iv in (3, 4):
                c = 0.0
            elif iv in (6, 7, 8):
                c = 0.25
            elif iv in (9, 10, 11):
                c = 0.15
            elif iv in (2, 5):  # sus
                c = 0.2
            elif iv % 12 == 2:  # None
                c = 0.35 if self.jazz >= 0.2 else 1.6
            elif iv % 12 == 9:  # 13
                c = 0.55 if self.jazz >= 0.4 else 2.0
            elif iv % 12 == 5:  # 11
                c = 0.6 if chord.minor else 2.5
            else:
                c = 1.0
            costs[pc] = min(costs.get(pc, 9), c)
        # Erlaubte Optionen, auch wenn sie nicht im Symbol stehen
        ninth = (root + 2) % 12
        if ninth in self.scale and ninth not in costs and chord.seventh_pc is not None:
            costs[ninth] = 0.5 if self.jazz >= 0.3 else 2.2
        return costs

    def is_strong(self, onset: float, dur: float) -> bool:
        if dur >= 1.5:
            return True
        if self.meter == 4:
            return abs(onset - 0) < 1e-6 or abs(onset - 2) < 1e-6
        return abs(onset) < 1e-6

    def candidates(self, chord: Chord) -> list:
        allowed = set(self.penta_pcs) | chord.pcs
        return [p for p in range(self.lo, self.hi + 1) if p % 12 in allowed]

    def choose(self, chord, strong, target, temperature=0.55, forced_pcs=None, onbeat=False):
        cands = self.candidates(chord)
        if forced_pcs:
            f = [p for p in cands if p % 12 in forced_pcs]
            cands = f or cands
        ccost = self.chord_costs(chord)
        scored = []
        for c in cands:
            s = 0.0
            if self.prev is not None:
                iv = c - self.prev
                a = abs(iv)
                s += {0: 2.2, 1: 0.1, 2: 0.0, 3: 0.7, 4: 0.9, 5: 1.6, 7: 2.0, 8: 3.0, 9: 3.0}.get(a, 4 + a * 0.3)
                if a == 6:
                    s += 5
                # Sprünge wieder ausgleichen (Gegenbewegung in Schritten)
                if abs(self.prev_interval) >= 5:
                    if iv == 0 or (iv > 0) == (self.prev_interval > 0) or a > 3:
                        s += 2.0
                # Richtung zum Kontur-Ziel
                d = target - self.prev
                if iv != 0 and abs(d) > 1 and (iv > 0) != (d > 0):
                    s += 0.9 * min(1.0, abs(d) / 6)
            else:
                s += abs(c - target) * 0.25
            s += abs(c - target) * 0.06
            pc = c % 12
            if strong:
                s += ccost.get(pc, 4.0) * 2.2
                # kleine Sekunde über einem Akkordton auf betonter Zeit vermeiden
                if pc not in ccost and any((pc - x) % 12 == 1 for x in chord.core_pcs):
                    s += 2.5
            else:
                if pc not in chord.pcs:
                    s += 0.5
                    if self.prev is not None and abs(c - self.prev) > 2:
                        s += 2.5  # Durchgangstöne nur schrittweise
                if onbeat and pc not in ccost:
                    s += 0.5
            if c < self.lo + 2 or c > self.hi - 2:
                s += 0.6
            scored.append((s, c))
        scored.sort()
        best = scored[: max(3, len(scored) // 4)]
        weights = [math.exp(-(s - best[0][0]) / temperature) for s, _ in best]
        pick = self.rng.choices([c for _, c in best], weights=weights)[0]
        self._advance(pick)
        return pick

    def _advance(self, pitch):
        if self.prev is not None:
            self.prev_interval = pitch - self.prev
        self.prev = pitch

    # --- Kontur --------------------------------------------------------------
    def target(self, p: float, lift: float = 0.0) -> float:
        span = self.hi - self.lo
        base = self.lo + span * (0.32 + lift)
        peak = self.lo + span * (0.78 + lift * 0.5)
        return base + (peak - base) * math.sin(math.pi * min(max(p, 0.0), 1.0)) ** 0.9

    # --- Stufen-Darstellung (tonartunabhängig: 7 Stufen pro Oktave) -------
    def to_degree(self, pitch: int) -> float:
        mode = [(x - self.key_pc) % 12 for x in self.scale]
        octave, rel = divmod(pitch - self.key_pc, 12)
        idx = min(range(7), key=lambda i: abs(mode[i] - rel))
        return octave * 7 + idx + (rel - mode[idx]) * 0.01

    def from_degree(self, deg: float) -> int:
        mode = [(x - self.key_pc) % 12 for x in self.scale]
        d = int(round(deg))
        octave, idx = divmod(d, 7)
        return self.key_pc + 12 * octave + mode[idx]

    # --- Takt mit Vorlage (Sequenz/Wiederholung) ----------------------------
    def apply_template(self, template, bar: Bar, offset_beats: float):
        """template: [(onset, dur, degree)] -> Noten, passend zum neuen Akkord verschoben."""
        center = (self.lo + self.hi) / 2
        mean = sum(self.from_degree(d) for _, _, d in template) / len(template)
        while mean - center > 7:
            template = [(o, du, d - 7) for o, du, d in template]
            mean -= 12
        while center - mean > 7:
            template = [(o, du, d + 7) for o, du, d in template]
            mean += 12
        best_k, best_cost = 0, None
        for k in range(-4, 5):
            cost = abs(k) * 0.35
            for onset, dur, deg in template:
                p = self.from_degree(deg + k)
                ch = bar.chord_at(onset)
                if self.is_strong(onset, dur):
                    cost += self.chord_costs(ch).get(p % 12, 4.0)
                if p < self.lo or p > self.hi:
                    cost += 3
            if self.prev is not None:
                cost += abs(self.from_degree(template[0][2] + k) - self.prev) * 0.12
            if best_cost is None or cost < best_cost:
                best_k, best_cost = k, cost
        notes = []
        for onset, dur, deg in template:
            p = self.from_degree(deg + best_k)
            ch = bar.chord_at(onset)
            if self.is_strong(onset, dur) and self.chord_costs(ch).get(p % 12, 4.0) > 1.0:
                p = min((x for x in self.candidates(ch) if x % 12 in self.chord_costs(ch)
                         and self.chord_costs(ch)[x % 12] <= 0.6),
                        key=lambda x: abs(x - p), default=p)
            p = max(self.lo, min(self.hi, p))
            notes.append(Note(offset_beats + onset, dur, p, 0))
            self._advance(p)
        return notes

    # --- Abschnitt schreiben -------------------------------------------------
    def write_section(self, bars, style, cadences=("open", "close"), lift=0.0, reuse=None):
        """Schreibt eine Melodie über die Takte eines Abschnitts.

        reuse: vorher geschriebene Abschnitts-Melodie (Liste von Takt-Templates),
               die mit kleinen Variationen wiederholt wird.
        Rückgabe: (noten, templates)
        """
        meter = self.meter
        lib = P.MELODY_RHYTHMS[meter][style]
        n = len(bars)
        notes, templates = [], []

        if reuse is not None:
            for i, bar in enumerate(bars):
                tmpl = reuse[i % len(reuse)]
                bar_notes = self.apply_template(tmpl, bar, bar.start)
                if i == len(bars) - 1 and bar_notes:
                    # Schlusston neu setzen: Abschluss auf Grundton/Terz bzw. offen
                    last = bar_notes[-1]
                    ch = bar.chord_at(last.start - bar.start)
                    pcs = self.cadence_pcs(ch, cadences[-1])
                    cands = [p for p in range(self.lo, self.hi + 1) if p % 12 in pcs]
                    if cands:
                        ref = bar_notes[-2].pitch if len(bar_notes) > 1 else last.pitch
                        last.pitch = min(cands, key=lambda p: abs(p - ref))
                notes += bar_notes
                templates.append(tmpl)
            return notes, templates

        r_a = self.rng.choice(lib)
        r_b = self.rng.choice([r for r in lib if r != r_a] or lib)
        r_c = self.rng.choice([r for r in lib if r not in (r_a, r_b)] or lib)
        phrase_len = 4 if n >= 4 else n
        motif_template = None
        for i, bar in enumerate(bars):
            pos_in_phrase = i % phrase_len
            phrase_idx = i // phrase_len
            is_last = pos_in_phrase == phrase_len - 1
            cad = cadences[min(phrase_idx, len(cadences) - 1)]
            p_phrase = (pos_in_phrase + 0.5) / phrase_len
            lift_now = lift + (0.06 if phrase_idx == 1 else 0.0)

            if phrase_idx >= 1 and pos_in_phrase < 2 and len(templates) >= 2:
                # Nachsatz beginnt wie der Vordersatz (Wiedererkennung!)
                tmpl = templates[pos_in_phrase]
                bar_notes = self.apply_template(tmpl, bar, bar.start)
                notes += bar_notes
                templates.append(tmpl)
                continue
            if phrase_idx == 0 and pos_in_phrase == 2 and motif_template is not None and self.rng.random() < 0.7:
                # Sequenz: Motiv aus Takt 1 auf neuem Akkord
                bar_notes = self.apply_template(motif_template, bar, bar.start)
                notes += bar_notes
                templates.append([(nn.start - bar.start, nn.dur, self.to_degree(nn.pitch)) for nn in bar_notes])
                continue

            if is_last:
                rhythm = self.rng.choice(P.CADENCE_RHYTHMS[meter][cad])
            elif pos_in_phrase == 0:
                rhythm = r_a
            elif pos_in_phrase == 1:
                rhythm = r_b
            else:
                rhythm = r_c if phrase_idx >= 1 else r_a

            bar_notes = []
            for j, (onset, dur) in enumerate(rhythm):
                chord = bar.chord_at(onset)
                strong = self.is_strong(onset, dur)
                tgt = self.target(p_phrase + onset / (meter * phrase_len), lift_now)
                forced = None
                if is_last and j == len(rhythm) - 1 and dur >= 1:
                    forced = self.cadence_pcs(chord, cad)
                elif is_last and j == 0 and cad == "close":
                    forced = self.cadence_pcs(chord, cad)
                p = self.choose(chord, strong, tgt, forced_pcs=forced,
                                onbeat=abs(onset - round(onset)) < 1e-6)
                bar_notes.append(Note(bar.start + onset, dur, p, 0))
            notes += bar_notes
            tmpl = [(nn.start - bar.start, nn.dur, self.to_degree(nn.pitch)) for nn in bar_notes]
            templates.append(tmpl)
            if pos_in_phrase == 0 and phrase_idx == 0:
                motif_template = tmpl
        return notes, templates

    def cadence_pcs(self, chord: Chord, cad: str) -> set:
        s = self.scale
        if cad == "close":
            prefs = [{s[0]}, {s[2]}, {s[4]}]
        else:
            prefs = [{s[1], s[4]}, {s[6] if len(s) > 6 else s[4]}, {s[2]}]
        for pref in prefs:
            inter = pref & chord.pcs
            if inter:
                return inter
        return {chord.third_pc, chord.fifth_pc}


# ---------------------------------------------------------------------------
# Komponist
# ---------------------------------------------------------------------------

class Composer:
    def __init__(self, spec: TrackSpec):
        self.spec = spec
        self.rng = random.Random(stable_seed(spec.seed or spec.id))
        self.key_pc = NOTE_PC[spec.key]

    # Taktplan ---------------------------------------------------------------
    def plan_bars(self):
        s = self.spec
        labels = _section_labels(s.form)
        bars, t, idx = [], 0.0, 0
        for label, raw in zip(labels, s.form):
            if raw == "intro":
                entries = s.prog.get("intro") or s.prog["A"][: s.intro_bars]
                n = s.intro_bars
            elif raw == "outro":
                default_end = "i9" if s.mode in ("dorian", "minor") else "Imaj9"
                entries = s.prog.get("outro") or [default_end] * s.outro_bars
                n = s.outro_bars
            else:
                entries = list(s.prog[raw])
                n = s.section_bars
                end_key = f"{raw}_end"
                if end_key in s.prog and label != f"{raw}1":
                    end = s.prog[end_key]
                    base = _parse_bar_entries(entries, self.key_pc, s.meter)
                    while len(base) < n:
                        base += base
                    base = base[:n]
                    tail = _parse_bar_entries(end, self.key_pc, s.meter)
                    parsed = base[: n - len(tail)] + tail
                    for pos, chords in enumerate(parsed):
                        bars.append(Bar(idx, t, s.meter, label, pos, n, chords))
                        idx += 1
                        t += s.meter
                    continue
            parsed = _parse_bar_entries(entries, self.key_pc, s.meter)
            while len(parsed) < n:
                parsed += parsed
            parsed = parsed[:n]
            for pos, chords in enumerate(parsed):
                bars.append(Bar(idx, t, s.meter, label, pos, n, chords))
                idx += 1
                t += s.meter
        return bars

    def active(self, label: str, role: str) -> bool:
        s = self.spec
        if s.arrangement and label in s.arrangement:
            return role in s.arrangement[label]
        if s.arrangement and label.rstrip("0123456789") in s.arrangement:
            return role in s.arrangement[label.rstrip("0123456789")]
        if label == "intro":
            return role in ("comp", "pad", "comp2")
        if label == "outro":
            return role in ("comp", "pad", "bass", "melody")
        if label == "A1":
            return role in ("melody", "comp", "pad", "bass", "comp2")
        return True

    # Hauptablauf ------------------------------------------------------------
    def compose(self) -> Song:
        s = self.spec
        bars = self.plan_bars()
        parts = {}
        if s.melody:
            parts["melody"], alt = self.make_melody(bars)
            if alt is not None:
                parts["melody_alt"] = alt
        if s.counter and "melody" in parts:
            parts["counter"] = self.make_counter(bars, parts)
        for role in ("comp", "comp2", "pad"):
            inst = getattr(s, role)
            if inst:
                parts[role] = self.make_comp(bars, inst, role)
        if s.bass:
            parts["bass"] = self.make_bass(bars)
        if s.drums:
            parts["drums"] = self.make_drums(bars)
        total = bars[-1].start + bars[-1].beats
        tempo_map = self.make_tempo_map(bars)
        self.finalize(parts)
        return Song(s, bars, parts, tempo_map, total)

    # Melodie ----------------------------------------------------------------
    def make_melody(self, bars):
        s = self.spec
        inst = s.melody
        lo, hi = inst.lo or 64, inst.hi or 84
        mw = MelodyWriter(random.Random(stable_seed(s.seed or s.id, "melody")), self.key_pc, s.mode,
                          lo, hi, s.meter, s.jazz, s.penta)
        sections = {}
        for b in bars:
            sections.setdefault(b.section, []).append(b)
        notes_main, notes_alt = [], []
        a_templates = None
        b_templates = None
        theme = THEMES.get(s.theme_from) if s.theme_from else None

        for label, sbars in sections.items():
            kind = label.rstrip("0123456789")
            if label == "intro":
                continue
            if label == "outro":
                notes_main += self.melody_tag(mw, sbars, a_templates)
                continue
            if kind == "A":
                if a_templates is None:
                    if theme is not None:
                        notes, a_templates = mw.write_section(sbars, s.melody_style, reuse=theme)
                    else:
                        notes, a_templates = mw.write_section(sbars, s.melody_style)
                else:
                    notes, _ = mw.write_section(sbars, s.melody_style, reuse=a_templates)
                    if label == "A3" or (label == "A2" and len([1 for x in sections if x.startswith("A")]) == 2):
                        notes = self.ornament(notes, mw)
                notes_main += notes
            else:
                style = s.b_style or {"sparse": "medium", "medium": "sparse", "busy": "medium"}[s.melody_style]
                if b_templates is None:
                    notes, b_templates = mw.write_section(sbars, style, cadences=("open", "open"), lift=0.12)
                else:
                    notes, _ = mw.write_section(sbars, style, reuse=b_templates)
                if s.melody_alt:
                    notes_alt += notes
                else:
                    notes_main += notes

        if s.id not in THEMES and a_templates is not None:
            THEMES[s.id] = a_templates

        self.shape_velocity(notes_main, inst.vel)
        self.shape_velocity(notes_alt, (s.melody_alt or inst).vel)
        for n in notes_main + notes_alt:
            if s.melody.preset not in PLUCKED:
                n.dur *= 0.94
        main = Part("melody", inst, notes_main)
        alt = Part("melody_alt", s.melody_alt, notes_alt) if s.melody_alt else None
        return main, alt

    def ornament(self, notes, mw: MelodyWriter):
        """Kleine Verzierungen bei Wiederholungen: Vorschläge/Durchgänge."""
        out = []
        rng = random.Random(stable_seed(self.spec.id, "orn"))
        for i, n in enumerate(notes):
            out.append(n)
            if i + 1 < len(notes) and n.dur >= 1.5 and rng.random() < 0.35:
                nxt = notes[i + 1]
                if abs(nxt.pitch - n.pitch) >= 3:
                    step = 1 if nxt.pitch > n.pitch else -1
                    mid = n.pitch + step * 2
                    mid_pc_ok = [p for p in mw.scale_pitches if (p - n.pitch) * step > 0 and (nxt.pitch - p) * step > 0]
                    if mid_pc_ok:
                        mid = mid_pc_ok[0] if step > 0 else mid_pc_ok[-1]
                        n.dur -= 0.5
                        out.append(Note(n.start + n.dur, 0.5, mid, n.vel))
        return out

    def melody_tag(self, mw: MelodyWriter, sbars, a_templates):
        """Kurzer Ausklang: Anfang des Motivs, dann langer Grundton."""
        notes = []
        if not sbars:
            return notes
        first = sbars[0]
        if a_templates:
            tmpl = a_templates[0]
            short = [(o, d, g) for o, d, g in tmpl if o < first.beats - 1][:3]
            if short:
                notes += mw.apply_template(short, first, first.start)
        last = sbars[-1]
        ch = last.chord_at(0)
        tonic = mw.cadence_pcs(ch, "close")
        p = mw.choose(ch, True, mw.target(0.2), forced_pcs=tonic)
        dur = last.beats * (len(sbars) - (1 if len(sbars) > 1 else 0)) if len(sbars) > 1 else last.beats
        notes.append(Note(last.start, max(dur, last.beats), p, 0))
        return notes

    def shape_velocity(self, notes, base):
        if not notes:
            return
        rng = random.Random(stable_seed(self.spec.id, "vel", base))
        meter = self.spec.meter
        phrase_beats = meter * 4
        for n in notes:
            p = (n.start % phrase_beats) / phrase_beats
            arch = 0.9 + 0.18 * math.sin(math.pi * p)
            accent = 1.06 if abs(n.start % meter) < 1e-6 else 1.0
            if n.dur >= 2:
                accent *= 1.04
            n.vel = int(max(24, min(118, base * arch * accent + rng.randint(-5, 5))))

    # Gegenstimme ----------------------------------------------------------------
    def make_counter(self, bars, parts):
        s = self.spec
        inst = s.counter
        style = inst.style or "fills"
        lo, hi = inst.lo or 60, inst.hi or 84
        rng = random.Random(stable_seed(s.id, "counter"))
        melody = sorted(parts["melody"].notes + (parts["melody_alt"].notes if "melody_alt" in parts else []),
                        key=lambda n: n.start)
        notes = []
        prev = None
        mw = MelodyWriter(rng, self.key_pc, s.mode, lo, hi, s.meter, s.jazz, False)
        for bar in bars:
            if not self.active(bar.section, "counter"):
                continue
            if style == "guide":
                for off, ch, dur in bar.chords:
                    pcs = [ch.third_pc] + ([ch.seventh_pc] if ch.seventh_pc is not None else [ch.fifth_pc])
                    cands = [p for p in range(lo, hi + 1) if p % 12 in pcs]
                    if not cands:
                        continue
                    ref = prev if prev is not None else (lo + hi) // 2
                    p = min(cands, key=lambda x: abs(x - ref) + (0.5 if x % 12 == ch.fifth_pc else 0))
                    prev = p
                    notes.append(Note(bar.start + off, dur, p, inst.vel))
            elif style == "harmony":
                for m in melody:
                    if bar.start <= m.start < bar.start + bar.beats:
                        ch = bar.chord_at(m.start - bar.start)
                        cands = [p for p in mw.candidates(ch) if 3 <= m.pitch - p <= 9]
                        strong = mw.is_strong(m.start - bar.start, m.dur)
                        if strong:
                            cands = [p for p in cands if p % 12 in ch.pcs] or cands
                        if not cands:
                            continue
                        p = min(cands, key=lambda x: (abs((m.pitch - x) - 4) if (m.pitch - x) in (3, 4) else 2 + abs((m.pitch - x) - 8)))
                        if lo <= p <= hi:
                            notes.append(Note(m.start, m.dur, p, max(20, m.vel - 14)))
            else:  # fills: Antworten in Pausen und unter langen Tönen
                in_bar = [m for m in melody if bar.start <= m.start < bar.start + bar.beats]
                if in_bar:
                    last = max(in_bar, key=lambda m: m.start)
                    window_start = max(last.start + 1.0, bar.start + 1.0)
                else:
                    window_start = bar.start + 0.5
                window_start = math.ceil(window_start * 2 - 1e-6) / 2
                space = bar.start + bar.beats - window_start
                if space >= 1.5 and rng.random() < 0.75:
                    ch = bar.chord_at(window_start - bar.start)
                    tones = sorted(p for p in range(lo, hi + 1) if p % 12 in ch.core_pcs)
                    if not tones:
                        continue
                    count = min(4, int(space / 0.5))
                    start_i = rng.randrange(0, max(1, len(tones) - count + 1))
                    seq = tones[start_i:start_i + count]
                    if rng.random() < 0.35:
                        seq = list(reversed(seq))
                    t = window_start
                    for k, p in enumerate(seq):
                        if t + 0.5 > bar.start + bar.beats + 1e-6:
                            break
                        dur = 0.5 if k < len(seq) - 1 else max(0.5, bar.start + bar.beats - t)
                        notes.append(Note(t, dur, p, int(inst.vel * (0.85 + 0.08 * k))))
                        t += 0.5
        return Part("counter", inst, notes)

    # Begleitung ---------------------------------------------------------------
    def make_comp(self, bars, inst: Inst, role: str):
        s = self.spec
        lo = inst.lo or (55 if role == "pad" else 50)
        hi = inst.hi or (79 if role == "pad" else 74)
        voicer = Voicer(lo=lo, hi=hi, size=inst.size, rootless=inst.rootless)
        pattern_name = inst.pattern or ("pad" if role == "pad" else "ballad")
        pattern = P.COMP_PATTERNS[s.meter][pattern_name]
        rng = random.Random(stable_seed(s.id, role))
        notes, pedal = [], []
        for bar in bars:
            if not self.active(bar.section, role):
                continue
            is_outro = bar.section == "outro"
            for off, ch, seg in bar.chords:
                voicing = voicer.voice(ch)
                ext = voicing + [v + 12 for v in voicing]
                bass_pitch = nearest_pitch(ch.bass, 45)
                bass5 = nearest_pitch(ch.fifth_pc, bass_pitch + 7)
                pat = pattern if not is_outro else [(0, seg, "chord")]
                for ev in pat:
                    onset, dur, kind = ev[0], ev[1], ev[2]
                    direction = ev[3] if len(ev) > 3 else None
                    if onset < off - 1e-6 or onset >= off + seg - 1e-6:
                        if len(bar.chords) > 1:
                            continue
                    dur = min(dur, off + seg - onset) if len(bar.chords) > 1 else dur
                    t0 = bar.start + onset
                    if kind == "chord":
                        pitches = list(voicing)
                    elif kind == "bass":
                        pitches = [bass_pitch]
                    elif kind == "bass5":
                        pitches = [bass5]
                    elif kind == "top2":
                        pitches = voicing[-2:]
                    elif kind == "top3":
                        pitches = voicing[-3:]
                    else:
                        pitches = [ext[int(kind) % len(ext)]]
                    vel = inst.vel + (6 if abs(onset) < 1e-6 else 0) + rng.randint(-4, 4)
                    if direction == "U":
                        vel -= 8
                    order = list(pitches)
                    if direction == "U":
                        order = list(reversed(order))
                    spread = 0.0
                    if direction:
                        spread = 0.035
                    elif kind == "chord" and pattern_name in ("ballad", "ballad_half") and inst.preset in PIANO_LIKE | {"harp"}:
                        spread = 0.025
                    for k, p in enumerate(order):
                        notes.append(Note(t0 + k * spread, max(0.1, dur - k * spread), p, max(20, min(115, vel - k * 2))))
                if inst.preset in PIANO_LIKE:
                    pedal.append((bar.start + off + 0.06, bar.start + off + seg - 0.04))
        part = Part(role, inst, notes, pedal)
        return part

    # Bass -----------------------------------------------------------------------
    def make_bass(self, bars):
        s = self.spec
        inst = s.bass
        lo, hi = inst.lo or 33, inst.hi or 52
        pname = inst.pattern or "half"
        rng = random.Random(stable_seed(s.id, "bass"))
        notes = []
        prev = (lo + hi) // 2
        flat = []
        for bar in bars:
            for off, ch, seg in bar.chords:
                flat.append((bar, off, ch, seg))

        def root_near(pc, ref):
            p = nearest_pitch(pc, ref)
            while p < lo:
                p += 12
            while p > hi:
                p -= 12
            return p

        for i, (bar, off, ch, seg) in enumerate(flat):
            if not self.active(bar.section, "bass"):
                continue
            nxt = flat[i + 1][2] if i + 1 < len(flat) else ch
            is_outro = bar.section == "outro"
            root = root_near(ch.bass, prev)
            if pname == "walking" and not is_outro and s.meter == 4:
                beats = int(round(seg))
                line = [root]
                tones = sorted({root_near(pc, root) for pc in (ch.third_pc, ch.fifth_pc)})
                target = root_near(nxt.bass, root)
                for b in range(1, beats):
                    if b == beats - 1:
                        cand = [target - 1, target + 1, target - 2 if (target - 2) % 12 in scale_pcs(self.key_pc, s.mode) else target + 2]
                        p = rng.choice(cand[:2]) if rng.random() < 0.7 else cand[2]
                    else:
                        p = rng.choice(tones) if tones else root + 7
                        if abs(p - line[-1]) > 7:
                            p += -12 if p > line[-1] else 12
                    p = max(lo, min(hi, p))
                    line.append(p)
                for b, p in enumerate(line):
                    notes.append(Note(bar.start + off + b, 0.95, p, inst.vel + (6 if b == 0 else rng.randint(-4, 2))))
                prev = line[-1]
                continue
            pattern = P.BASS_PATTERNS[s.meter].get(pname, P.BASS_PATTERNS[s.meter]["sustain"])
            if is_outro:
                pattern = [(0, seg, "root")]
            for onset, dur, kind in pattern:
                if onset >= seg - 1e-6:
                    continue
                dur = min(dur, seg - onset)
                if kind == "root":
                    p = root
                elif kind == "fifth":
                    p = root_near(ch.fifth_pc, root + 5)
                elif kind == "third":
                    p = root_near(ch.third_pc, root + 3)
                elif kind == "octave":
                    p = root + 12 if root + 12 <= hi + 5 else root
                else:  # approach
                    tgt = root_near(nxt.bass, root)
                    p = tgt - 1 if rng.random() < 0.6 else tgt + 2
                notes.append(Note(bar.start + off + onset, dur * 0.97, p,
                                  inst.vel + (5 if onset == 0 else 0) + rng.randint(-3, 3)))
            prev = root
        return Part("bass", inst, notes)

    # Schlagzeug -------------------------------------------------------------------
    def make_drums(self, bars):
        s = self.spec
        inst = s.drums
        pattern = P.DRUM_PATTERNS[s.meter][inst.pattern]
        kit_kind = "brush" if inst.preset == "kit_brush" else ("hand" if inst.pattern == "tropical" else "kit")
        if inst.pattern in ("night_shaker", "winter_bells", "woodblock_trot", "shaker_kick"):
            kit_kind = "none"
        rng = random.Random(stable_seed(s.id, "drums"))
        notes = []
        for bar in bars:
            if not self.active(bar.section, "drums"):
                continue
            events = list(pattern)
            if bar.pos == bar.length - 1 and bar.section not in ("intro", "outro") and s.meter == 4:
                fill = P.DRUM_FILLS[kit_kind]
                if fill:
                    events = [e for e in events if e[0] < 3 or e[1] in (P.KICK, P.RIDE, P.SHAKER)] + fill
            if bar.pos == 0 and bar.section in ("A2", "B1", "A3") and inst.preset in ("kit_standard", "kit_room") and s.mood != "night":
                events.append((0, P.CRASH, 26))
            for onset, key, vel in events:
                v = int(vel * (inst.vel / 70.0)) + rng.randint(-4, 4)
                notes.append(Note(bar.start + onset, 0.25, key, max(8, min(110, v))))
        return Part("drums", inst, notes)

    # Tempo -----------------------------------------------------------------------
    def make_tempo_map(self, bars):
        s = self.spec
        tm = [(0.0, s.bpm)]
        outro = [b for b in bars if b.section == "outro"]
        if outro and s.ritard < 1.0:
            start = outro[0].start
            end = outro[-1].start + outro[-1].beats
            steps = int((end - start) * 2)
            for k in range(1, steps + 1):
                beat = start + k * 0.5
                frac = k / steps
                tm.append((beat, s.bpm * (1 - (1 - s.ritard) * frac)))
        return tm

    # Abschluss: Swing + Humanisierung ---------------------------------------------
    def finalize(self, parts):
        s = self.spec
        rng = random.Random(stable_seed(s.id, "human"))
        sec_per_beat = 60.0 / s.bpm
        for name, part in parts.items():
            jitter = 0.0 if name == "pad" else (0.004 if name == "drums" else 0.007)
            for n in part.notes:
                start = _swing_time(n.start, s.swing)
                end = _swing_time(n.start + n.dur, s.swing)
                if jitter:
                    start += rng.gauss(0, jitter / sec_per_beat)
                n.start = max(0.0, start)
                n.dur = max(0.05, end - start)
            part.pedal = [(_swing_time(a, s.swing), _swing_time(b, s.swing)) for a, b in part.pedal]
            part.notes.sort(key=lambda n: (n.start, n.pitch))


def compose(spec: TrackSpec) -> Song:
    return Composer(spec).compose()


def melody_stats(song: Song) -> dict:
    """Kleine Qualitätskontrolle: Anteil betonter Melodietöne außerhalb des Akkords."""
    if "melody" not in song.parts:
        return {}
    meter = song.spec.meter
    bad = total = 0
    for n in song.parts["melody"].notes:
        bar = next((b for b in song.bars if b.start <= n.start + 0.05 < b.start + b.beats), None)
        if bar is None:
            continue
        rel = round((n.start - bar.start) * 2) / 2
        if rel in (0, 2) if meter == 4 else rel == 0:
            total += 1
            ch = bar.chord_at(rel)
            if n.pitch % 12 not in ch.pcs and (n.pitch - ch.root) % 12 not in (2, 9):
                bad += 1
    return {"strong_notes": total, "outside_chord": bad,
            "ratio": round(bad / total, 3) if total else 0.0,
            "notes": len(song.parts["melody"].notes)}
