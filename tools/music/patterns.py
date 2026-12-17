"""Rhythmus-, Begleit-, Bass- und Schlagzeug-Muster.

Alle Zeiten sind in Schlägen (Viertelnoten) relativ zum Taktanfang.
"""

# ---------------------------------------------------------------------------
# Melodie-Rhythmen: Liste von (Einsatz, Dauer)
# ---------------------------------------------------------------------------
MELODY_RHYTHMS = {
    4: {
        "sparse": [
            [(0, 2), (2, 2)],
            [(0, 3), (3, 1)],
            [(0, 1.5), (1.5, 2.5)],
            [(0, 1), (1, 1), (2, 2)],
            [(0.5, 1.5), (2, 2)],
            [(0, 2.5), (2.5, 0.5), (3, 1)],
            [(0, 1), (1, 3)],
        ],
        "medium": [
            [(0, 1), (1, 0.5), (1.5, 0.5), (2, 2)],
            [(0, 1.5), (1.5, 0.5), (2, 1), (3, 1)],
            [(0, 0.5), (0.5, 0.5), (1, 1), (2, 1.5), (3.5, 0.5)],
            [(0, 1), (1, 1), (2, 0.5), (2.5, 1.5)],
            [(0.5, 0.5), (1, 1), (2, 1), (3, 1)],
            [(0, 1.5), (1.5, 1.5), (3, 1)],
            [(0, 1), (1, 0.5), (1.5, 1.5), (3, 1)],
        ],
        "busy": [
            [(0, 0.5), (0.5, 0.5), (1, 0.5), (1.5, 0.5), (2, 1), (3, 1)],
            [(0, 0.5), (0.5, 1), (1.5, 0.5), (2, 0.5), (2.5, 1.5)],
            [(0, 1), (1, 0.5), (1.5, 0.5), (2, 0.5), (2.5, 0.5), (3, 1)],
            [(0.5, 0.5), (1, 0.5), (1.5, 1), (2.5, 0.5), (3, 1)],
            [(0, 0.5), (0.5, 0.5), (1, 1), (2, 0.5), (2.5, 0.5), (3, 0.5), (3.5, 0.5)],
            [(0, 1.5), (1.5, 0.5), (2, 0.5), (2.5, 0.5), (3, 1)],
        ],
    },
    3: {
        "sparse": [
            [(0, 3)],
            [(0, 2), (2, 1)],
            [(0, 1), (1, 2)],
            [(0, 1.5), (1.5, 1.5)],
        ],
        "medium": [
            [(0, 1), (1, 1), (2, 1)],
            [(0, 1.5), (1.5, 0.5), (2, 1)],
            [(0, 2), (2, 0.5), (2.5, 0.5)],
            [(0, 1), (1, 0.5), (1.5, 1.5)],
        ],
        "busy": [
            [(0, 0.5), (0.5, 0.5), (1, 1), (2, 1)],
            [(0, 1), (1, 0.5), (1.5, 0.5), (2, 1)],
            [(0, 0.5), (0.5, 0.5), (1, 0.5), (1.5, 0.5), (2, 1)],
        ],
    },
}

CADENCE_RHYTHMS = {
    4: {
        "close": [[(0, 4)], [(0, 1), (1, 3)], [(0, 0.5), (0.5, 0.5), (1, 3)], [(0, 2), (2, 2)]],
        "open": [[(0, 3), (3, 1)], [(0, 2), (2, 2)], [(0, 1), (1, 2), (3, 1)], [(0, 4)]],
    },
    3: {
        "close": [[(0, 3)], [(0, 1), (1, 2)]],
        "open": [[(0, 2), (2, 1)], [(0, 3)]],
    },
}

# ---------------------------------------------------------------------------
# Begleitmuster: (Einsatz, Dauer, Art)
#   Art: "chord" = ganzes Voicing, int = Index im (erweiterten) Voicing,
#        "bass"/"bass5" = Basston/Quinte tief, "top2" = obere zwei Töne
# Optional pro Eintrag ein 4. Feld: Strum-Richtung "D"/"U"
# ---------------------------------------------------------------------------
COMP_PATTERNS = {
    4: {
        "ballad": [(0, 4, "chord")],
        "ballad_half": [(0, 2, "chord"), (2, 2, "chord")],
        "pad": [(0, 4, "chord")],
        "arp8_up": [(i * 0.5, 0.5, i % 4) for i in range(8)],
        "arp8_wave": [(i * 0.5, 0.5, v) for i, v in enumerate([0, 1, 2, 3, 4, 3, 2, 1])],
        "alberti": [(i * 0.5, 0.5, v) for i, v in enumerate([0, 2, 1, 2, 0, 2, 1, 2])],
        "boom_chick": [(0, 1, "bass"), (1, 1, "chord"), (2, 1, "bass5"), (3, 1, "chord")],
        "ep_comp": [(0, 1.5, "chord"), (1.5, 0.5, "chord"), (2.5, 1.5, "chord")],
        "charleston": [(0, 1.5, "chord"), (1.5, 2.5, "chord")],
        "strum_pop": [(0, 1, "chord", "D"), (1, 0.5, "chord", "D"), (1.5, 1, "chord", "U"),
                      (2.5, 0.5, "chord", "U"), (3, 0.5, "chord", "D"), (3.5, 0.5, "chord", "U")],
        "strum_slow": [(0, 2, "chord", "D"), (2, 1, "chord", "D"), (3, 1, "chord", "U")],
        "bossa": [(0, 1, "bass"), (0, 1.5, "top3"), (1.5, 1, "top3"), (2, 1, "bass5"),
                  (3, 1, "top3")],
        "fingerpick": [(0, 1, "bass"), (0.5, 0.5, 2), (1, 1, "bass5"), (1.5, 0.5, 3),
                       (2, 1, "bass"), (2.5, 0.5, 1), (3, 1, "bass5"), (3.5, 0.5, 2)],
        "harp_arp": [(i * 0.5, 1.0, i) for i in range(8)],
        "musicbox": [(i * 0.5, 0.5, v) for i, v in enumerate([4, 2, 3, 1, 4, 2, 3, 5])],
        "pizz_beats": [(0, 0.5, "bass"), (1, 0.5, "top2"), (2, 0.5, "bass5"), (3, 0.5, "top2")],
        "marimba_ostinato": [(i * 0.5, 0.5, v) for i, v in enumerate([0, 2, 1, 3, 0, 2, 1, 3])],
        "offbeat_soft": [(0.5, 0.5, "chord"), (1.5, 0.5, "chord"), (2.5, 0.5, "chord"),
                         (3.5, 0.5, "chord")],
        "quarters": [(0, 1, "chord"), (1, 1, "chord"), (2, 1, "chord"), (3, 1, "chord")],
        # Disco: kurze Gitarren-Anschläge vor allem auf den Achtel-Nachschlägen
        "disco_stabs": [(0.5, 0.2, "top3", "U"), (1.25, 0.15, "top3", "D"), (1.5, 0.2, "top3", "U"),
                        (2.5, 0.2, "top3", "U"), (3.25, 0.15, "top3", "D"), (3.5, 0.2, "top3", "U")],
        "disco_ep": [(0, 0.75, "chord"), (1.5, 0.5, "chord"), (2.5, 0.75, "chord"), (3.5, 0.5, "chord")],
    },
    3: {
        "ballad": [(0, 3, "chord")],
        "pad": [(0, 3, "chord")],
        "waltz": [(0, 1, "bass"), (1, 1, "chord"), (2, 1, "chord")],
        "waltz_arp": [(i * 0.5, 0.5, v) for i, v in enumerate([0, 1, 2, 3, 2, 1])],
        "harp_arp": [(i * 0.5, 1.0, i) for i in range(6)],
        "musicbox": [(i * 0.5, 0.5, v) for i, v in enumerate([3, 1, 2, 4, 2, 1])],
        "strum_slow": [(0, 1, "chord", "D"), (1, 1, "chord", "D"), (2, 1, "chord", "U")],
        "fingerpick": [(0, 1, "bass"), (0.5, 0.5, 2), (1, 0.5, 3), (1.5, 0.5, 1),
                       (2, 0.5, 2), (2.5, 0.5, 3)],
        "pizz_beats": [(0, 0.5, "bass"), (1, 0.5, "top2"), (2, 0.5, "top2")],
    },
}

# ---------------------------------------------------------------------------
# Bassmuster: (Einsatz, Dauer, Ton)
#   Ton: root, fifth, third, octave, approach (chromatisch zum nächsten Grundton)
# "walking" wird algorithmisch erzeugt.
# ---------------------------------------------------------------------------
BASS_PATTERNS = {
    4: {
        "sustain": [(0, 4, "root")],
        "half": [(0, 2, "root"), (2, 2, "fifth")],
        "two_feel": [(0, 1.5, "root"), (2, 1.5, "fifth")],
        "pop8": [(0, 1.5, "root"), (1.5, 0.5, "root"), (2, 1, "fifth"), (3, 0.5, "root"),
                 (3.5, 0.5, "approach")],
        "bossa": [(0, 1.5, "root"), (1.5, 0.5, "fifth"), (2, 1.5, "fifth"), (3.5, 0.5, "approach")],
        "lofi": [(0, 1.5, "root"), (1.5, 0.5, "octave"), (2.5, 1, "fifth"), (3.5, 0.5, "approach")],
        "pulse": [(0, 1, "root"), (1, 1, "root"), (2, 1, "fifth"), (3, 1, "root")],
        # Disco: Oktav-Bass in Achteln und eine funkigere Variante
        "disco_octave": [(i * 0.5, 0.45, "root" if i % 2 == 0 else "octave") for i in range(8)],
        "disco_funk": [(0, 0.7, "root"), (0.75, 0.25, "octave"), (1.5, 0.45, "root"), (2, 0.45, "fifth"),
                       (2.5, 0.45, "octave"), (3, 0.45, "root"), (3.5, 0.45, "approach")],
        "walking": "walking",
    },
    3: {
        "sustain": [(0, 3, "root")],
        "waltz": [(0, 2, "root"), (2, 1, "fifth")],
        "waltz_one": [(0, 1, "root")],
    },
}

# ---------------------------------------------------------------------------
# Schlagzeug (GM-Belegung). Muster: (Einsatz, Taste, Velocity)
# ---------------------------------------------------------------------------
KICK, SIDESTICK, SNARE, BRUSH_SLAP, BRUSH_SWIRL = 36, 37, 38, 39, 40
HH_CLOSED, HH_PEDAL, HH_OPEN, CRASH, RIDE, RIDE_BELL = 42, 44, 46, 49, 51, 53
TAMBOURINE, COWBELL, BONGO_HI, BONGO_LO = 54, 56, 60, 61
CONGA_MUTE, CONGA_OPEN, CONGA_LO, CABASA, MARACAS = 62, 63, 64, 69, 70
CLAVES, WOODBLOCK_HI, WOODBLOCK_LO, TRIANGLE_MUTE, TRIANGLE = 75, 76, 77, 80, 81
SHAKER, JINGLE_BELL, BELL_TREE = 82, 83, 84
CLAP = 39  # im Standard-Set ein Händeklatschen (im Besen-Set ein Schlag mit dem Besen)

DRUM_PATTERNS = {
    4: {
        "brush_swing": [
            (0, RIDE, 48), (1, RIDE, 40), (1.5, RIDE, 32), (2, RIDE, 46), (3, RIDE, 40), (3.5, RIDE, 32),
            (0, KICK, 34), (2, KICK, 28),
            (1, SNARE, 36), (3, SNARE, 40),
            (1, HH_PEDAL, 34), (3, HH_PEDAL, 34),
        ],
        "brush_soft": [
            (0, BRUSH_SWIRL, 42), (2, BRUSH_SWIRL, 38),
            (1, SNARE, 34), (3, SNARE, 38),
            (0, KICK, 32),
        ],
        "lofi": [
            (0, KICK, 66), (2.5, KICK, 50),
            (1, SIDESTICK, 54), (3, SIDESTICK, 58),
            (0, HH_CLOSED, 38), (0.5, HH_CLOSED, 24), (1, HH_CLOSED, 34), (1.5, HH_CLOSED, 24),
            (2, HH_CLOSED, 38), (2.5, HH_CLOSED, 24), (3, HH_CLOSED, 34), (3.5, HH_CLOSED, 26),
        ],
        "shaker_kick": [
            (0, KICK, 44), (2, KICK, 36),
            (0, SHAKER, 34), (0.5, SHAKER, 24), (1, SHAKER, 30), (1.5, SHAKER, 24),
            (2, SHAKER, 34), (2.5, SHAKER, 24), (3, SHAKER, 30), (3.5, SHAKER, 24),
            (3, SIDESTICK, 30),
        ],
        "pop_light": [
            (0, KICK, 56), (2, KICK, 48), (2.5, KICK, 30),
            (1, SNARE, 46), (3, SNARE, 50),
            (0, HH_CLOSED, 36), (0.5, HH_CLOSED, 26), (1, HH_CLOSED, 34), (1.5, HH_CLOSED, 26),
            (2, HH_CLOSED, 36), (2.5, HH_CLOSED, 26), (3, HH_CLOSED, 34), (3.5, HH_CLOSED, 26),
            (1, TAMBOURINE, 24), (3, TAMBOURINE, 26),
        ],
        "bossa": [
            (0, KICK, 44), (1.5, KICK, 30), (2, KICK, 40), (3.5, KICK, 30),
            (0, SIDESTICK, 40), (1.5, SIDESTICK, 36), (3, SIDESTICK, 38),
            (0, SHAKER, 30), (0.5, SHAKER, 20), (1, SHAKER, 26), (1.5, SHAKER, 20),
            (2, SHAKER, 30), (2.5, SHAKER, 20), (3, SHAKER, 26), (3.5, SHAKER, 20),
        ],
        "night_shaker": [
            (0.5, SHAKER, 22), (1.5, SHAKER, 18), (2.5, SHAKER, 22), (3.5, SHAKER, 18),
            (0, KICK, 22),
        ],
        "tropical": [
            (0, KICK, 46), (2, KICK, 40),
            (0.5, BONGO_HI, 34), (1, CONGA_MUTE, 30), (1.5, CONGA_LO, 34), (2.5, BONGO_HI, 32),
            (3, CONGA_OPEN, 32), (3.5, CONGA_MUTE, 26),
            (0, SHAKER, 28), (0.5, SHAKER, 20), (1, SHAKER, 26), (1.5, SHAKER, 20),
            (2, SHAKER, 28), (2.5, SHAKER, 20), (3, SHAKER, 26), (3.5, SHAKER, 20),
        ],
        "woodblock_trot": [
            (0, WOODBLOCK_LO, 34), (1, WOODBLOCK_HI, 28), (2, WOODBLOCK_LO, 32), (3, WOODBLOCK_HI, 28),
            (0, KICK, 30), (2, KICK, 26), (3.5, TRIANGLE_MUTE, 22),
        ],
        # Disco: Bassdrum auf jedem Schlag, Klatschen auf 2 und 4, offene Hi-Hat auf den Nachschlägen
        "disco": [
            (0, KICK, 72), (1, KICK, 68), (2, KICK, 72), (3, KICK, 68),
            (1, SNARE, 44), (3, SNARE, 48), (1, CLAP, 50), (3, CLAP, 54),
            (0.5, HH_OPEN, 40), (1.5, HH_OPEN, 36), (2.5, HH_OPEN, 40), (3.5, HH_OPEN, 36),
            (0, HH_CLOSED, 32), (1, HH_CLOSED, 28), (2, HH_CLOSED, 32), (3, HH_CLOSED, 28),
            (0.25, SHAKER, 20), (0.75, SHAKER, 16), (1.25, SHAKER, 20), (1.75, SHAKER, 16),
            (2.25, SHAKER, 20), (2.75, SHAKER, 16), (3.25, SHAKER, 20), (3.75, SHAKER, 16),
            (1, TAMBOURINE, 24), (3, TAMBOURINE, 26),
        ],
        "winter_bells": [
            (0, KICK, 30), (2, KICK, 26),
            (0, JINGLE_BELL, 30), (0.5, JINGLE_BELL, 20), (1, JINGLE_BELL, 26), (1.5, JINGLE_BELL, 20),
            (2, JINGLE_BELL, 30), (2.5, JINGLE_BELL, 20), (3, JINGLE_BELL, 26), (3.5, JINGLE_BELL, 20),
        ],
    },
    3: {
        "waltz_light": [
            (0, KICK, 34), (1, SNARE, 26), (2, SNARE, 24),
            (0, SHAKER, 22), (1, SHAKER, 18), (2, SHAKER, 18),
        ],
        "waltz_brush": [
            (0, BRUSH_SWIRL, 34), (1, SNARE, 26), (2, SNARE, 26), (0, KICK, 26),
        ],
        "night_shaker": [(1, SHAKER, 18), (2, SHAKER, 16)],
    },
}

# Fills am Ende eines Abschnitts (ersetzen/ergänzen den letzten halben Takt)
DRUM_FILLS = {
    "brush": [(3, SNARE, 40), (3.33, SNARE, 34), (3.67, SNARE, 46)],
    "kit": [(3, SNARE, 44), (3.5, SNARE, 52), (3.5, HH_OPEN, 30)],
    "hand": [(3, CONGA_OPEN, 36), (3.5, CONGA_LO, 40)],
    "none": [],
}
