"""Der Pfotenhain-Soundtrack: 24 Stunden-Stücke, Orts-Themen, Wetter und Jingles.

Jedes Stück ist eine TrackSpec. Tonart, Tempo, Akkordfolgen und Instrumente sind
von Hand gewählt; Melodie, Begleitung und Details erzeugt der Komponist.
Leitmotiv: Das Hauptthema ("titel") kehrt mittags, bei der Ankunft und als
Gute-Nacht-Lied wieder.
"""
from __future__ import annotations

from .composer import Inst as I
from .composer import TrackSpec as T

LONG_FORM = ("intro", "A", "A", "B", "A", "B", "A", "outro")

# Hauptthema-Harmonik (wird mehrfach verwendet)
THEME_A = ["I", "V/3", "vi7", "iii7", "IVmaj7", "I/3", "ii7", "V7sus4 V7"]
THEME_A_END = ["IV V7", "Iadd9"]
THEME_B = ["IVmaj7", "V7", "iii7", "vi7", "ii7", "IV/5", "Iadd9", "V7sus4"]


def _t(**kw) -> T:
    spec = T(**kw)
    if "form" not in kw and spec.bpm >= 104:
        spec.form = LONG_FORM
    return spec


TRACKS = [
    # ------------------------------------------------------------------ Hauptthema
    _t(id="titel", title="Pfotenhain (Hauptthema)", key="C", bpm=100, mood="day",
       prog={"A": THEME_A, "A_end": THEME_A_END, "B": THEME_B},
       melody=I("flute", lo=72, hi=89, vel=72), melody_alt=I("strings", lo=67, hi=86, vel=70),
       counter=I("glockenspiel", lo=79, hi=94, vel=40),
       comp=I("ukulele", "strum_pop", lo=60, hi=76, vel=52),
       comp2=I("grand", "arp8_up", lo=48, hi=72, vel=42),
       pad=I("strings_slow", lo=55, hi=76, vel=30),
       bass=I("acoustic_bass", "pop8", vel=54), drums=I("kit_room", "pop_light", vel=50),
       melody_style="medium", penta=True, reverb=0.32, loudness=-17.5),

    # ------------------------------------------------------------------ Nacht
    _t(id="stunde_00", title="Mitternachtstee", key="Eb", bpm=68, swing=0.08, mood="night",
       prog={"A": ["Imaj7", "vi9", "ii9", "V7sus4"], "A_end": ["ii9 V7sus4", "Imaj9"],
             "B": ["IVmaj7", "iv6", "iii7", "vi7", "ii9", "V9sus4", "IVmaj7", "V7sus4"]},
       melody=I("tine_ep", lo=62, hi=82, vel=64), counter=I("vibraphone", lo=70, hi=88, vel=46),
       comp=I("mellow_grand", "ballad_half", lo=48, hi=72, vel=46, rootless=True),
       pad=I("warm_pad", lo=55, hi=76, vel=40),
       bass=I("fretless_bass", "two_feel", vel=56), drums=I("kit_brush", "brush_soft", vel=50),
       melody_style="sparse", jazz=0.5, lofi=0.55, reverb=0.45, loudness=-20),

    _t(id="stunde_01", title="Glühwürmchen-Wiegenlied", key="F", mode="lydian", bpm=76, meter=3, mood="night",
       prog={"A": ["Imaj7", "II", "vi7", "V7sus4"], "A_end": ["IVmaj7", "Imaj7"],
             "B": ["IVmaj7", "iii7", "ii7", "Imaj7", "IVmaj7", "iii7", "II", "V7sus4"]},
       melody=I("music_box", lo=72, hi=91, vel=62), counter=I("celesta", lo=67, hi=84, vel=40, style="guide"),
       comp=I("harp", "waltz_arp", lo=48, hi=72, vel=44), pad=I("halo_pad", lo=55, hi=76, vel=34),
       bass=I("acoustic_bass", "waltz_one", vel=46),
       melody_style="medium", penta=True, jazz=0.2, lofi=0.35, reverb=0.6, loudness=-21),

    _t(id="stunde_02", title="Sternenstaub", key="D", bpm=64, mood="night",
       prog={"A": ["Imaj9", "iii7", "vi9", "IVmaj7"], "A_end": ["V7sus4", "Imaj9"],
             "B": ["ii9", "V9sus4", "iii7", "vi9", "ii9", "IVmaj7", "IVmaj7", "V7sus4"]},
       melody=I("mellow_grand", lo=62, hi=84, vel=58, lowpass=4200),
       counter=I("celesta", lo=74, hi=91, vel=38),
       comp=I("mellow_grand", "ballad", lo=48, hi=70, vel=40, lowpass=4200),
       pad=I("atmosphere", lo=55, hi=79, vel=34), bass=I("fretless_bass", "sustain", vel=48),
       melody_style="sparse", jazz=0.5, lofi=0.75, reverb=0.55, loudness=-21),

    _t(id="stunde_03", title="Mondschein-Spaziergang", key="D", mode="dorian", bpm=72, swing=0.1, mood="night",
       prog={"A": ["i9", "IV9", "i9", "IV9"], "A_end": ["bVIImaj7", "i9"],
             "B": ["bIIImaj7", "IV9", "v9", "i9", "bVImaj7", "bVIImaj7", "IV9", "V7sus4"]},
       melody=I("vibraphone", lo=62, hi=84, vel=60), counter=I("french_horn", lo=50, hi=67, vel=38, style="guide"),
       comp=I("tine_ep", "ep_comp", lo=50, hi=72, vel=46, rootless=True),
       pad=I("warm_pad", lo=55, hi=76, vel=32),
       bass=I("fretless_bass", "walking", vel=56), drums=I("kit_brush", "brush_swing", vel=48),
       melody_style="medium", jazz=0.6, lofi=0.45, reverb=0.4, loudness=-20),

    _t(id="stunde_04", title="Frühe Füchse", key="G", bpm=78, mood="night",
       prog={"A": ["Imaj7", "iii7", "IVmaj7", "V7sus4"], "A_end": ["IVmaj7 V7sus4", "Imaj7"],
             "B": ["vi7", "iii7", "IVmaj7", "Imaj7", "vi7", "ii7", "IVmaj7", "V7sus4"]},
       melody=I("kalimba", lo=64, hi=86, vel=66), counter=I("flute", lo=67, hi=84, vel=34, style="guide"),
       comp=I("harp", "harp_arp", lo=47, hi=71, vel=40), pad=I("strings_slow", lo=52, hi=74, vel=30),
       bass=I("acoustic_bass", "two_feel", vel=46), drums=I("kit_standard", "night_shaker", vel=46),
       melody_style="medium", penta=True, lofi=0.3, reverb=0.45, loudness=-20),

    # ------------------------------------------------------------------ Morgen
    _t(id="stunde_05", title="Morgentau", key="A", bpm=84, mood="morning",
       prog={"A": ["Imaj7", "V/3", "vi7", "IVmaj7"], "A_end": ["IVmaj7 V7sus4", "Iadd9"],
             "B": ["ii7", "V7", "iii7", "vi7", "ii7", "IVmaj7", "IV/5", "V7sus4"]},
       melody=I("flute", lo=72, hi=88, vel=64), counter=I("clarinet", lo=58, hi=79, vel=44, style="harmony"),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=44), comp2=I("pizzicato", "pizz_beats", lo=48, hi=67, vel=42),
       pad=I("strings_slow", lo=55, hi=76, vel=34),
       bass=I("acoustic_bass", "half", vel=50), drums=I("kit_standard", "shaker_kick", vel=44),
       melody_style="medium", penta=True, lofi=0.15, reverb=0.4, loudness=-19),

    _t(id="stunde_06", title="Erste Sonnenstrahlen", key="D", bpm=92, mood="morning",
       prog={"A": ["I", "iii7", "IV", "V7sus4 V7"], "A_end": ["IV V7", "I"],
             "B": ["vi7", "IVmaj7", "I/3", "IV", "ii7", "V7sus4", "IVmaj7", "V7"]},
       melody=I("clarinet", lo=62, hi=82, vel=66), counter=I("glockenspiel", lo=79, hi=94, vel=40),
       comp=I("nylon_guitar", "fingerpick", lo=45, hi=69, vel=52), pad=I("strings", lo=55, hi=76, vel=30),
       bass=I("acoustic_bass", "pop8", vel=52), drums=I("kit_standard", "shaker_kick", vel=50),
       melody_style="medium", penta=True, lofi=0.1, reverb=0.35, loudness=-18.5),

    _t(id="stunde_07", title="Frühstück im Grünen", key="G", bpm=100, mood="morning",
       prog={"A": ["I", "V/3", "vi7", "IV", "I", "V/3", "IV", "V7sus4 V7"], "A_end": ["IV V7", "I"],
             "B": ["IV", "V", "iii7", "vi", "ii7", "V7", "IV", "V7sus4"]},
       melody=I("whistle", lo=72, hi=88, vel=62), counter=I("glockenspiel", lo=79, hi=94, vel=38),
       comp=I("ukulele", "strum_pop", lo=60, hi=76, vel=58),
       bass=I("acoustic_bass", "pop8", vel=54), drums=I("kit_standard", "pop_light", vel=50),
       melody_style="busy", penta=True, reverb=0.28, loudness=-18),

    _t(id="stunde_08", title="Pfoten hoch!", key="C", bpm=108, mood="day",
       prog={"A": ["I", "vi7", "ii7", "V7"], "A_end": ["ii7 V7", "I6"],
             "B": ["IVmaj7", "iii7", "VI7", "ii7", "IVmaj7", "iii7", "ii7", "V7sus4"]},
       melody=I("marimba", lo=62, hi=86, vel=72), counter=I("flute", lo=74, hi=91, vel=46),
       comp=I("bright_grand", "boom_chick", lo=50, hi=72, vel=52), comp2=I("pizzicato", "pizz_beats", lo=55, hi=72, vel=40),
       bass=I("picked_bass", "pop8", vel=56), drums=I("kit_room", "pop_light", vel=54),
       melody_style="busy", penta=True, reverb=0.25, loudness=-17.5),

    _t(id="stunde_09", title="Gießkannen-Groove", key="F", bpm=104, swing=0.14, mood="day",
       prog={"A": ["Imaj7", "VI7", "ii7", "V7"], "A_end": ["ii7 V7", "I6"],
             "B": ["iii7", "VI7", "ii7", "V7", "IVmaj7", "#ivo7", "I/5", "V7"]},
       melody=I("vibraphone", lo=62, hi=84, vel=66), counter=I("clarinet", lo=58, hi=79, vel=42),
       comp=I("tine_ep", "ep_comp", lo=50, hi=72, vel=50, rootless=True),
       bass=I("acoustic_bass", "walking", vel=58), drums=I("kit_brush", "brush_swing", vel=56),
       melody_style="medium", jazz=0.55, lofi=0.1, reverb=0.28, loudness=-18),

    _t(id="stunde_10", title="Sonnige Lichtung", key="Bb", bpm=112, mood="day",
       prog={"A": ["Iadd9", "iii7", "IVmaj7", "V7"], "A_end": ["IV V7sus4", "Iadd9"],
             "B": ["vi7", "iii7", "IVmaj7", "Iadd9", "ii7", "iii7", "IV", "V7sus4"]},
       melody=I("flute", lo=72, hi=89, vel=66), melody_alt=I("clarinet", lo=62, hi=82, vel=64),
       counter=I("glockenspiel", lo=79, hi=94, vel=36),
       comp=I("grand", "arp8_up", lo=48, hi=72, vel=46), pad=I("strings", lo=55, hi=76, vel=30),
       bass=I("acoustic_bass", "pop8", vel=52), drums=I("kit_room", "shaker_kick", vel=50),
       melody_style="busy", penta=True, reverb=0.3, loudness=-18),

    _t(id="stunde_11", title="Kleine Pause", key="D", bpm=116, mood="day",
       prog={"A": ["I", "IV", "vi", "V"], "A_end": ["IV V7", "I"],
             "B": ["ii", "V", "I", "vi", "ii", "IV", "IV/5", "V7"]},
       melody=I("recorder", lo=72, hi=88, vel=60), counter=I("xylophone", lo=72, hi=91, vel=40),
       comp=I("ukulele", "strum_pop", lo=60, hi=76, vel=56), comp2=I("marimba", "marimba_ostinato", lo=55, hi=74, vel=40),
       bass=I("picked_bass", "pop8", vel=54), drums=I("kit_standard", "pop_light", vel=52),
       melody_style="busy", penta=True, reverb=0.25, loudness=-17.5),

    _t(id="stunde_12", title="Mittagssonne", key="G", bpm=120, mood="day", theme_from="titel",
       prog={"A": THEME_A, "A_end": THEME_A_END, "B": THEME_B},
       melody=I("kalimba", lo=64, hi=86, vel=72), melody_alt=I("marimba", lo=62, hi=84, vel=68),
       counter=I("flute", lo=74, hi=91, vel=42),
       comp=I("steel_guitar", "strum_pop", lo=52, hi=74, vel=52),
       bass=I("picked_bass", "pop8", vel=56), drums=I("kit_room", "tropical", vel=52),
       melody_style="busy", penta=True, reverb=0.25, loudness=-17.5),

    # ------------------------------------------------------------------ Nachmittag
    _t(id="stunde_13", title="Hängematte", key="E", bpm=98, mood="day",
       prog={"A": ["Imaj7", "vi9", "ii9", "V13"], "A_end": ["ii9 V13", "Imaj9"],
             "B": ["IVmaj7", "iv6", "iii7", "VI7", "ii9", "V13", "Imaj9", "V9sus4"]},
       melody=I("steel_drums", lo=64, hi=84, vel=64), counter=I("flute", lo=67, hi=84, vel=34, style="guide"),
       comp=I("nylon_guitar", "bossa", lo=48, hi=72, vel=52, rootless=True),
       pad=I("warm_pad", lo=55, hi=76, vel=26),
       bass=I("fretless_bass", "bossa", vel=56), drums=I("kit_standard", "bossa", vel=50),
       melody_style="medium", jazz=0.6, lofi=0.1, reverb=0.3, loudness=-18.5),

    _t(id="stunde_14", title="Nachmittagskaffee", key="F", bpm=94, swing=0.15, mood="day",
       prog={"A": ["Imaj7", "VI7", "ii7", "V7"], "A_end": ["ii7 V7", "Imaj7"],
             "B": ["iii7", "VI7", "ii7", "V7", "IVmaj7", "iv6", "iii7 VI7", "ii7 V7"]},
       melody=I("jazz_guitar", lo=57, hi=79, vel=66), counter=I("vibraphone", lo=67, hi=86, vel=40),
       comp=I("tine_ep", "ep_comp", lo=50, hi=72, vel=48, rootless=True),
       bass=I("acoustic_bass", "walking", vel=58), drums=I("kit_brush", "brush_swing", vel=54),
       melody_style="medium", jazz=0.6, lofi=0.25, reverb=0.3, loudness=-18.5),

    _t(id="stunde_15", title="Wolkenzählen", key="C", mode="lydian", bpm=88, mood="day",
       prog={"A": ["Imaj7", "II", "iii7", "II", "Imaj7", "II", "vi7", "V7sus4"], "A_end": ["II", "Imaj7"],
             "B": ["vi7", "iii7", "II", "Imaj7", "vi7", "iii7", "II", "V7sus4"]},
       melody=I("vibraphone", lo=62, hi=84, vel=62), melody_alt=I("flute", lo=72, hi=88, vel=60),
       counter=I("celesta", lo=74, hi=91, vel=36),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=42), pad=I("warm_pad", lo=55, hi=76, vel=30),
       bass=I("fretless_bass", "half", vel=50), drums=I("kit_standard", "lofi", vel=46),
       melody_style="medium", lofi=0.4, reverb=0.4, loudness=-19),

    _t(id="stunde_16", title="Bienen und Blüten", key="A", bpm=104, mood="day",
       prog={"A": ["I", "IV", "I/3", "V7"], "A_end": ["IV V7", "I"],
             "B": ["vi", "iii", "IV", "I", "ii7", "V7", "IV", "V7"]},
       melody=I("clarinet", lo=62, hi=82, vel=66), counter=I("bassoon", lo=46, hi=65, vel=50),
       comp=I("pizzicato", "pizz_beats", lo=48, hi=72, vel=50),
       bass=I("acoustic_bass", "half", vel=50), drums=I("kit_standard", "woodblock_trot", vel=52),
       melody_style="busy", penta=True, reverb=0.3, loudness=-18),

    _t(id="stunde_17", title="Heimweg", key="D", bpm=90, mood="evening",
       prog={"A": ["Iadd9", "V/3", "IVmaj7", "IV/5 V7"], "A_end": ["IV V7sus4", "Iadd9"],
             "B": ["vi7", "IVmaj7", "I/3", "IV", "vi7", "V/3", "IVmaj7", "V7sus4"]},
       melody=I("harmonica", lo=62, hi=82, vel=62), counter=I("cello", lo=48, hi=67, vel=36, style="guide"),
       comp=I("steel_guitar", "fingerpick", lo=45, hi=69, vel=52), pad=I("strings_slow", lo=55, hi=76, vel=26),
       bass=I("acoustic_bass", "two_feel", vel=50), drums=I("kit_brush", "brush_soft", vel=48),
       melody_style="medium", penta=True, lofi=0.2, reverb=0.35, loudness=-18.5),

    # ------------------------------------------------------------------ Abend
    _t(id="stunde_18", title="Goldene Stunde", key="Bb", bpm=86, mood="evening",
       prog={"A": ["IVmaj7", "V7", "iii7", "vi7", "IVmaj7", "V7", "Imaj7", "Imaj7"], "A_end": ["ii7 V7", "Imaj9"],
             "B": ["ii7", "V7", "Imaj7", "vi7", "ii7", "iii7", "IVmaj7", "V7sus4"]},
       melody=I("grand", lo=64, hi=86, vel=62), counter=I("cello", lo=48, hi=67, vel=40, style="guide"),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=40), pad=I("strings_slow", lo=52, hi=76, vel=34),
       bass=I("acoustic_bass", "half", vel=50), drums=I("kit_brush", "brush_soft", vel=44),
       melody_style="medium", jazz=0.35, lofi=0.15, reverb=0.4, loudness=-19),

    _t(id="stunde_19", title="Laternen an", key="Eb", bpm=82, swing=0.12, mood="evening",
       prog={"A": ["IVmaj7", "iii7", "ii9", "Imaj9"], "A_end": ["ii9 V7sus4", "Imaj9"],
             "B": ["vi9", "bVIImaj7", "IVmaj7", "Imaj9", "vi9", "ii9", "bVImaj7", "V9sus4"]},
       melody=I("tine_ep", lo=60, hi=82, vel=62), counter=I("vibraphone", lo=67, hi=86, vel=38),
       comp=I("nylon_guitar", "fingerpick", lo=45, hi=69, vel=46), pad=I("warm_pad", lo=55, hi=76, vel=30),
       bass=I("fretless_bass", "lofi", vel=54), drums=I("kit_standard", "lofi", vel=50),
       melody_style="medium", jazz=0.55, lofi=0.5, reverb=0.38, loudness=-19.5),

    _t(id="stunde_20", title="Abendbrot", key="G", bpm=78, swing=0.1, mood="evening",
       prog={"A": ["Imaj7", "I7", "IVmaj7", "iv6", "iii7", "VI7", "ii7", "V7sus4"], "A_end": ["ii7 V7", "I6"],
             "B": ["vi7", "ii7", "V7", "Imaj7", "IVmaj7", "#ivo7", "I/5 VI7", "ii7 V7"]},
       melody=I("mellow_grand", lo=62, hi=84, vel=58, lowpass=4800),
       comp=I("tine_ep", "ballad_half", lo=50, hi=72, vel=44, rootless=True),
       pad=I("strings_slow", lo=52, hi=74, vel=24),
       bass=I("acoustic_bass", "two_feel", vel=52), drums=I("kit_brush", "brush_soft", vel=46),
       melody_style="sparse", jazz=0.5, lofi=0.45, reverb=0.38, loudness=-20),

    _t(id="stunde_21", title="Kaminfeuer-Walzer", key="C", bpm=80, meter=3, mood="night",
       prog={"A": ["I", "I", "iii7", "vi7", "IV", "I/3", "ii7", "V7"], "A_end": ["V7", "I"],
             "B": ["vi", "iii", "IV", "I", "ii7", "V7", "IV", "V7sus4"]},
       melody=I("nylon_guitar", lo=60, hi=81, vel=66), counter=I("cello", lo=45, hi=64, vel=40, style="guide"),
       comp=I("mellow_grand", "waltz", lo=48, hi=70, vel=42), pad=I("strings_slow", lo=52, hi=74, vel=24),
       bass=I("acoustic_bass", "waltz_one", vel=48),
       melody_style="medium", penta=True, lofi=0.35, reverb=0.38, loudness=-20),

    _t(id="stunde_22", title="Federleicht", key="F", bpm=70, mood="night",
       prog={"A": ["Imaj7", "IVmaj7", "Imaj7", "IVmaj7", "vi7", "iii7", "IVmaj7", "V7sus4"], "A_end": ["IVmaj7", "Imaj9"],
             "B": ["ii7", "iii7", "IVmaj7", "Imaj7", "ii7", "iii7", "IVmaj7", "V7sus4"]},
       melody=I("celesta", lo=72, hi=91, vel=60), counter=I("music_box", lo=79, hi=96, vel=36),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=40), pad=I("halo_pad", lo=55, hi=76, vel=30),
       bass=I("fretless_bass", "sustain", vel=44),
       melody_style="sparse", penta=True, lofi=0.35, reverb=0.55, loudness=-21),

    _t(id="stunde_23", title="Gute Nacht, Pfotenhain", key="D", bpm=66, mood="night", theme_from="titel",
       prog={"A": THEME_A, "A_end": THEME_A_END, "B": THEME_B},
       melody=I("mellow_grand", lo=62, hi=84, vel=54, lowpass=4000),
       counter=I("strings_slow", lo=55, hi=74, vel=30, style="guide"),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=36), pad=I("halo_pad", lo=55, hi=76, vel=26),
       bass=I("fretless_bass", "sustain", vel=44),
       melody_style="sparse", lofi=0.6, reverb=0.55, loudness=-21),

    # ------------------------------------------------------------------ Orte
    _t(id="lindengasse", title="Lindengasse (Einkaufsstraße)", key="F", bpm=112, swing=0.14, mood="day",
       prog={"A": ["Imaj7", "VI7", "ii7", "V7", "iii7", "VI7", "ii7", "V7"], "A_end": ["ii7 V7", "I6"],
             "B": ["IVmaj7", "#ivo7", "I/5", "VI7", "ii7", "V7", "iii7 VI7", "ii7 V7"]},
       melody=I("clarinet", lo=62, hi=84, vel=66), counter=I("trumpet_mute", lo=60, hi=79, vel=40),
       comp=I("grand", "boom_chick", lo=50, hi=72, vel=48, rootless=True),
       bass=I("acoustic_bass", "walking", vel=58), drums=I("kit_brush", "brush_swing", vel=56),
       melody_style="busy", jazz=0.55, reverb=0.28, loudness=-18),

    _t(id="laden", title="Kiko & Momos Laden", key="Bb", bpm=124, mood="day",
       prog={"A": ["I", "vi7", "ii7", "V7"], "A_end": ["ii7 V7", "I6"],
             "B": ["IVmaj7", "V7", "iii7", "vi7", "ii7", "V7/3", "Imaj7", "V7sus4"]},
       melody=I("vibraphone", lo=62, hi=84, vel=70), counter=I("marimba", lo=60, hi=82, vel=44),
       comp=I("tine_ep", "offbeat_soft", lo=50, hi=72, vel=46, rootless=True),
       bass=I("picked_bass", "pop8", vel=56), drums=I("kit_room", "pop_light", vel=52),
       melody_style="busy", penta=True, reverb=0.25, loudness=-18),

    _t(id="museum", title="Im Museum", key="D", mode="dorian", bpm=70, mood="night",
       prog={"A": ["i9", "bIIImaj7", "IV9", "i9"], "A_end": ["bVIImaj7", "i9"],
             "B": ["bVImaj7", "bVIImaj7", "i9", "v9", "bVImaj7", "IV9", "bIIImaj7", "V7sus4"]},
       melody=I("celesta", lo=72, hi=91, vel=54), counter=I("cello", lo=45, hi=64, vel=40, style="guide"),
       comp=I("harp", "harp_arp", lo=45, hi=69, vel=40), pad=I("bowed_glass", lo=55, hi=76, vel=26),
       bass=I("fretless_bass", "sustain", vel=42),
       melody_style="sparse", jazz=0.5, lofi=0.2, reverb=0.6, loudness=-21),

    _t(id="rathaus", title="Im Rathaus", key="G", bpm=92, mood="day",
       prog={"A": ["I", "ii7", "V7", "I", "IV", "I/3", "ii7", "V7sus4"], "A_end": ["V7", "I"],
             "B": ["IV", "V", "iii7", "vi", "ii7", "V7", "IV", "V7"]},
       melody=I("oboe", lo=62, hi=84, vel=62), counter=I("french_horn", lo=50, hi=69, vel=36, style="guide"),
       comp=I("grand", "alberti", lo=48, hi=72, vel=44), comp2=I("pizzicato", "pizz_beats", lo=50, hi=70, vel=40),
       bass=I("acoustic_bass", "half", vel=48),
       melody_style="medium", penta=True, lofi=0.05, reverb=0.35, loudness=-19),

    _t(id="lagerfeuer", title="Rowans Lagerfeuer", key="G", bpm=88, swing=0.08, mood="evening",
       prog={"A": ["I", "V", "vi", "IV"], "A_end": ["IV V", "I"],
             "B": ["IV", "I/3", "ii7", "V", "IV", "I/3", "IV", "V7sus4"]},
       melody=I("whistle", lo=72, hi=88, vel=58), melody_alt=I("harmonica", lo=62, hi=82, vel=58),
       counter=I("mandolin", lo=62, hi=84, vel=40),
       comp=I("steel_guitar", "strum_slow", lo=52, hi=74, vel=54),
       bass=I("acoustic_bass", "two_feel", vel=48), drums=I("kit_standard", "shaker_kick", vel=40),
       melody_style="medium", penta=True, lofi=0.25, reverb=0.3, loudness=-19),

    # ------------------------------------------------------------------ Wetter
    _t(id="regen_tag", title="Regentropfen am Fenster", key="C", bpm=80, swing=0.1, mood="rain",
       prog={"A": ["Imaj9", "IVmaj7", "Imaj9", "IVmaj7", "iii7", "vi9", "ii9", "V9sus4"], "A_end": ["ii9 V9sus4", "Imaj9"],
             "B": ["vi9", "iii7", "IVmaj7", "Imaj9", "bVImaj7", "bVIImaj7", "IVmaj7", "V9sus4"]},
       melody=I("tine_ep", lo=60, hi=82, vel=58), counter=I("vibraphone", lo=67, hi=86, vel=36),
       comp=I("mellow_grand", "ballad_half", lo=48, hi=72, vel=40, rootless=True),
       pad=I("warm_pad", lo=55, hi=76, vel=28),
       bass=I("fretless_bass", "two_feel", vel=50), drums=I("kit_standard", "lofi", vel=44),
       melody_style="medium", jazz=0.55, lofi=0.65, reverb=0.4, loudness=-20),

    _t(id="regen_nacht", title="Regen in der Nacht", key="A", bpm=66, mood="night",
       prog={"A": ["Imaj7", "vi9", "IVmaj7", "V9sus4"], "A_end": ["IVmaj7 V9sus4", "Imaj7"],
             "B": ["ii9", "iii7", "IVmaj7", "Imaj7", "ii9", "bVIImaj7", "IVmaj7", "V9sus4"]},
       melody=I("music_box", lo=72, hi=91, vel=54),
       comp=I("tine_ep", "ballad", lo=50, hi=72, vel=38, rootless=True),
       pad=I("halo_pad", lo=55, hi=76, vel=26), bass=I("fretless_bass", "sustain", vel=42),
       melody_style="sparse", jazz=0.5, lofi=0.7, reverb=0.55, loudness=-21),

    _t(id="schnee", title="Schneeflocken", key="F", bpm=84, mood="snow",
       prog={"A": ["Imaj7", "vi7", "IVmaj7", "V7sus4", "Imaj7", "vi7", "ii7", "V7"], "A_end": ["IV V7", "I"],
             "B": ["IVmaj7", "V/3", "vi7", "I/5", "IVmaj7", "iii7", "ii7", "V7sus4"]},
       melody=I("celesta", lo=72, hi=91, vel=62), counter=I("flute", lo=67, hi=84, vel=34, style="guide"),
       comp=I("pizzicato", "pizz_beats", lo=48, hi=70, vel=46), comp2=I("harp", "harp_arp", lo=45, hi=69, vel=36),
       pad=I("strings_slow", lo=52, hi=74, vel=26),
       bass=I("acoustic_bass", "half", vel=46), drums=I("kit_standard", "winter_bells", vel=44),
       melody_style="medium", penta=True, lofi=0.1, reverb=0.45, loudness=-19.5),

    # ------------------------------------------------------------------ Besonderes
    _t(id="ankunft", title="Ankunft", key="D", bpm=80, mood="day", theme_from="titel",
       form=("intro", "A", "B", "outro"),
       prog={"A": THEME_A, "A_end": THEME_A_END, "B": THEME_B},
       melody=I("flute", lo=72, hi=88, vel=58), comp=I("harp", "harp_arp", lo=45, hi=69, vel=40),
       pad=I("strings_slow", lo=55, hi=76, vel=30), bass=I("acoustic_bass", "sustain", vel=44),
       melody_style="medium", penta=True, reverb=0.45, loudness=-19),

    _t(id="wolkeninsel", title="Wolkeninsel", key="A", bpm=104, mood="day",
       prog={"A": ["Imaj7", "IVmaj7", "iii7", "vi7", "ii7", "V7", "Imaj7", "V7sus4"], "A_end": ["ii7 V7", "Imaj7"],
             "B": ["IVmaj7", "V/3", "vi7", "iii7", "IVmaj7", "I/3", "ii7", "V7sus4"]},
       melody=I("pan_flute", lo=67, hi=86, vel=62), melody_alt=I("steel_drums", lo=64, hi=84, vel=64),
       counter=I("kalimba", lo=67, hi=88, vel=44),
       comp=I("nylon_guitar", "strum_pop", lo=52, hi=74, vel=50),
       bass=I("fretless_bass", "pop8", vel=54), drums=I("kit_standard", "tropical", vel=52),
       melody_style="busy", penta=True, lofi=0.05, reverb=0.35, loudness=-18),
]

# ------------------------------------------------------------------ Club (am Wochenende)
# Disco zum Tanzen: Bassdrum auf jedem Schlag, Oktav-Bass, Gitarren-Anschläge, Streicher. Ohne
# Ritardando, damit das Stück im Takt endet; der Schluss ist ein gehaltener Akkord ohne Schlagzeug.
CLUB_ARRANGEMENT = {
    "intro": {"drums", "bass", "comp", "pad"},
    "A1": {"melody", "comp", "comp2", "pad", "bass", "drums"},
    "outro": {"melody", "comp", "comp2", "pad", "bass"},
}

TRACKS += [
    _t(id="club_glitzerkugel", title="Glitzerkugel", key="G", bpm=118, mood="club",
       prog={"A": ["Imaj7", "vi7", "ii7", "V7sus4 V7", "Imaj7", "vi7", "IVmaj7", "V7sus4"],
             "A_end": ["ii7 V7", "Imaj7"],
             "B": ["IVmaj7", "V7", "iii7", "vi7", "IVmaj7", "V7", "Imaj7", "V7sus4"]},
       melody=I("strings", lo=67, hi=86, vel=76), melody_alt=I("alto_sax", lo=62, hi=81, vel=70),
       counter=I("vibraphone", lo=72, hi=88, vel=38, style="fills"),
       comp=I("clean_guitar", "disco_stabs", lo=60, hi=76, vel=58),
       comp2=I("tine_ep", "disco_ep", lo=52, hi=72, vel=46),
       pad=I("strings_slow", lo=55, hi=79, vel=32),
       bass=I("fingered_bass", "disco_octave", lo=28, hi=43, vel=68), drums=I("kit_standard", "disco", vel=64),
       melody_style="busy", penta=True, jazz=0.25, reverb=0.26, loudness=-17, ritard=1.0,
       arrangement=CLUB_ARRANGEMENT),

    _t(id="club_mondscheintanz", title="Mondscheintanz", key="A", mode="dorian", bpm=114, mood="club",
       prog={"A": ["i7", "IV7", "i7", "IV7", "bIIImaj7", "IV7", "v7", "i7"],
             "A_end": ["bVIImaj7 IV7", "i9"],
             "B": ["bVImaj7", "bVIImaj7", "i7", "i7", "bVImaj7", "bVIImaj7", "IV7", "V7sus4"]},
       melody=I("flute", lo=72, hi=91, vel=70), melody_alt=I("strings", lo=67, hi=86, vel=72),
       counter=I("trumpet_mute", lo=64, hi=82, vel=44, style="fills"),
       comp=I("clean_guitar", "disco_stabs", lo=60, hi=76, vel=56),
       comp2=I("fm_ep", "offbeat_soft", lo=55, hi=74, vel=42),
       pad=I("synth_strings", lo=55, hi=76, vel=30),
       bass=I("picked_bass", "disco_funk", lo=28, hi=45, vel=68), drums=I("kit_room", "disco", vel=62),
       melody_style="busy", penta=True, jazz=0.35, reverb=0.28, loudness=-17, ritard=1.0,
       arrangement=CLUB_ARRANGEMENT),

    _t(id="club_sternenfunk", title="Sternenfunk", key="D", bpm=122, mood="club",
       prog={"A": ["Imaj9", "IVmaj7", "iii7", "vi7", "ii7", "V7", "Imaj9", "V7sus4"],
             "A_end": ["IV V7", "I6"],
             "B": ["vi7", "iii7", "IVmaj7", "Imaj7/3", "ii7", "iii7", "IVmaj7", "V7sus4"]},
       melody=I("alto_sax", lo=62, hi=82, vel=72), melody_alt=I("synth_strings", lo=67, hi=86, vel=66),
       counter=I("glockenspiel", lo=79, hi=96, vel=32, style="guide"),
       comp=I("clean_guitar", "disco_stabs", lo=62, hi=78, vel=56),
       comp2=I("bright_grand", "disco_ep", lo=55, hi=76, vel=44),
       pad=I("strings", lo=60, hi=81, vel=28),
       bass=I("fingered_bass", "disco_octave", lo=28, hi=43, vel=68), drums=I("kit_standard", "disco", vel=66),
       melody_style="busy", penta=True, jazz=0.3, reverb=0.25, loudness=-17, ritard=1.0,
       arrangement=CLUB_ARRANGEMENT),
]

TRACKS_BY_ID = {t.id: t for t in TRACKS}


# ---------------------------------------------------------------------------
# Jingles und UI-Klänge (handgeschrieben)
# ---------------------------------------------------------------------------

_PC = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def n(name: str) -> int:
    """'C5' -> 72, 'F#4' -> 66, 'Bb3' -> 58"""
    letter, rest = name[0], name[1:]
    acc = 0
    while rest and rest[0] in "#b":
        acc += 1 if rest[0] == "#" else -1
        rest = rest[1:]
    return 12 * (int(rest) + 1) + _PC[letter] + acc


def seq(*items):
    """seq(("C5", 0, 0.5, 70), ...) -> [(start, dur, pitch, vel)]"""
    return [(s, d, n(p), v) for p, s, d, v in items]


def arp(names, start, step, dur, vel, vel_step=0):
    return [(start + i * step, dur, n(p), vel + i * vel_step) for i, p in enumerate(names)]


# id: (Titel, bpm, Lautheit, Lofi, Hall, {preset: Noten}, category)
JINGLES = {
    "stunde": ("Stundenglocke", 90, -20, 0.0, 0.55, {
        "celesta": arp(["G5", "C6", "E6", "G6"], 0, 0.5, 0.6, 58, 4)[:3] + [(1.5, 2.5, n("G6"), 66)],
        "vibraphone": [(1.5, 2.5, n(x), 44) for x in ("C5", "E5", "G5", "B5", "D6")],
        "harp": arp(["C4", "E4", "G4", "C5", "E5"], 0, 0.25, 2.0, 40, 3),
    }),
    "neuer_tag": ("Ein neuer Tag", 72, -19, 0.0, 0.5, {
        "harp": arp(["D3", "A3", "D4", "E4", "F#4", "A4", "D5", "E5"], 0, 0.25, 3.0, 40, 3),
        "strings_slow": [(0.5, 3.5, n(x), 40) for x in ("D4", "F#4", "A4", "E5")],
        "flute": seq(("A5", 2.0, 0.5, 58), ("D6", 2.5, 2.0, 62)),
        "glockenspiel": seq(("F#6", 2.5, 1.5, 34)),
    }),
    "fang": ("Gefangen!", 132, -17, 0.0, 0.3, {
        "marimba": arp(["G4", "A4", "B4"], 0, 0.25, 0.25, 60, 4) + arp(["C5", "E5", "G5"], 0.75, 0.25, 0.25, 72, 3)
        + [(1.5, 1.5, n("C6"), 80)],
        "glockenspiel": [(1.5, 1.5, n("C7"), 44), (1.5, 1.5, n("G6"), 40)],
        "pizzicato": [(1.5, 0.5, n(x), 56) for x in ("C4", "G4", "E5")],
        "bright_grand": [(1.5, 1.6, n(x), 50) for x in ("C4", "E4", "G4", "C5")],
    }),
    "gegenstand": ("Etwas gefunden", 120, -18, 0.0, 0.35, {
        "glockenspiel": arp(["E6", "G6"], 0, 0.25, 0.3, 44) + [(0.5, 1.5, n("C7"), 50)],
        "celesta": arp(["E5", "G5"], 0, 0.25, 0.3, 50) + [(0.5, 1.5, n("C6"), 56)],
        "vibraphone": [(0.5, 1.6, n(x), 40) for x in ("C5", "E5", "G5", "D6")],
    }),
    "museum": ("Spende ans Museum", 80, -19, 0.0, 0.55, {
        "harp": arp(["F3", "C4", "E4", "A4", "C5", "E5"], 0, 0.25, 3.0, 40, 3),
        "cello": [(0, 3.0, n("F2"), 50)],
        "celesta": seq(("A5", 0.5, 0.5, 52), ("C6", 1.0, 0.5, 54), ("E6", 1.5, 0.5, 56), ("F6", 2.0, 1.8, 60)),
        "strings_slow": [(1.0, 2.8, n(x), 34) for x in ("A4", "C5", "E5")],
    }),
    "brief": ("Post ist da", 110, -18, 0.0, 0.3, {
        "whistle": seq(("G5", 0, 0.45, 56), ("C6", 0.5, 1.2, 60)),
        "pizzicato": seq(("C4", 0, 0.5, 52), ("G4", 0.5, 0.5, 50)),
        "glockenspiel": seq(("E7", 0.5, 0.8, 30), ("G7", 0.75, 0.8, 28)),
    }),
    "erfolg": ("Geschafft!", 116, -17, 0.0, 0.35, {
        "flute": seq(("C5", 0, 0.5, 62), ("D5", 0.5, 0.5, 64), ("E5", 1.0, 0.5, 66), ("G5", 1.5, 0.5, 68),
                     ("C6", 2.0, 2.0, 72)),
        "ukulele": [(0, 0.9, n(x), 48) for x in ("C4", "E4", "G4", "C5")]
        + [(1.0, 0.9, n(x), 48) for x in ("C4", "F4", "A4", "C5")]
        + [(2.0, 2.0, n(x), 52) for x in ("C4", "E4", "G4", "C5")],
        "strings": [(2.0, 2.0, n(x), 40) for x in ("E4", "G4", "C5")],
        "glockenspiel": seq(("G6", 2.0, 1.0, 34), ("C7", 2.25, 1.5, 36)),
    }),
    "schade": ("Entwischt …", 96, -19, 0.0, 0.3, {
        "pizzicato": seq(("E4", 0, 0.5, 58), ("D4", 0.5, 0.5, 54), ("C4", 1.0, 1.0, 50)),
        "bassoon": seq(("B2", 1.0, 0.7, 48), ("Bb2", 1.75, 1.2, 44)),
    }),
    "geburtstag": ("Alles Gute!", 120, -17, 0.0, 0.32, {
        "flute": seq(("C5", 0, 0.5, 64), ("C5", 0.5, 0.5, 60), ("D5", 1.0, 1.0, 66), ("E5", 2.0, 1.0, 66),
                     ("G5", 3.0, 0.5, 68), ("E5", 3.5, 0.5, 62), ("C5", 4.0, 0.5, 62), ("D5", 4.5, 1.5, 64),
                     ("E5", 6.0, 0.5, 66), ("G5", 6.5, 0.5, 68), ("A5", 7.0, 1.0, 70), ("G5", 8.0, 0.5, 66),
                     ("C6", 8.5, 2.5, 74)),
        "ukulele": [(b, 0.9, n(x), 46) for b in (0, 1, 2, 3) for x in ("C4", "E4", "G4", "C5")]
        + [(b, 0.9, n(x), 46) for b in (4, 5) for x in ("C4", "F4", "A4", "C5")]
        + [(b, 0.9, n(x), 46) for b in (6, 7) for x in ("B3", "D4", "G4", "B4")]
        + [(8.5, 2.5, n(x), 50) for x in ("C4", "E4", "G4", "C5")],
        "glockenspiel": seq(("C7", 8.5, 1.5, 36), ("E7", 8.75, 1.5, 34), ("G7", 9.0, 1.5, 32)),
        "acoustic_bass": seq(("C2", 0, 1.8, 54), ("C2", 2, 1.8, 54), ("F2", 4, 1.8, 54), ("G2", 6, 1.8, 54),
                             ("C2", 8.5, 2.5, 56)),
    }),
    "ausbau": ("Das Haus wächst!", 112, -17, 0.0, 0.38, {
        "french_horn": seq(("C4", 0, 0.5, 58), ("E4", 0.5, 0.5, 60), ("G4", 1.0, 0.5, 62), ("C5", 1.5, 2.5, 66)),
        "strings": [(1.5, 2.5, n(x), 46) for x in ("C4", "G4", "C5", "E5", "G5")],
        "glockenspiel": arp(["C6", "E6", "G6", "C7"], 1.5, 0.25, 1.0, 34, 2),
    }),
    "willkommen": ("Willkommen daheim", 92, -19, 0.0, 0.45, {
        "flute": seq(("E5", 0, 0.5, 58), ("G5", 0.5, 0.5, 60), ("A5", 1.0, 0.5, 62), ("C6", 1.5, 2.5, 64)),
        "harp": arp(["C3", "G3", "C4", "E4", "G4", "C5"], 0, 0.25, 3.5, 40, 2),
        "strings_slow": [(1.5, 2.5, n(x), 32) for x in ("E4", "G4", "C5")],
    }),
}

# UI-Klänge: kurze, weiche Töne
UI_SOUNDS = {
    "dialog_oeffnen": (180, {"vibraphone": seq(("E5", 0, 0.4, 46), ("B5", 0.25, 0.8, 50))}),
    "dialog_schliessen": (180, {"vibraphone": seq(("B5", 0, 0.4, 44), ("E5", 0.25, 0.8, 40))}),
    "dialog_weiter": (200, {"marimba": seq(("G6", 0, 0.2, 40))}),
    "auswahl": (200, {"marimba": seq(("D6", 0, 0.2, 36))}),
    "bestaetigen": (180, {"marimba": seq(("C6", 0, 0.25, 50), ("G6", 0.25, 0.4, 56))}),
    "fehler": (160, {"pizzicato": seq(("C3", 0, 0.5, 60)), "bassoon": seq(("C3", 0, 0.4, 40))}),
    "muenze": (220, {"tinker_bell": seq(("G6", 0, 0.4, 56), ("D7", 0, 0.4, 50), ("G6", 0.3, 0.6, 40)),
                     "celesta": seq(("D7", 0.3, 0.6, 30))}),
    "kaufen": (200, {"marimba": seq(("E6", 0, 0.2, 48), ("A6", 0.2, 0.2, 50), ("E7", 0.4, 0.6, 54)),
                     "tinker_bell": seq(("A6", 0.4, 0.6, 36))}),
}
