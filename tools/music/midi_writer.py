"""Schreibt einzelne Spuren eines Songs als MIDI-Dateien (eine Datei pro Stem)."""
from __future__ import annotations

import mido

from .composer import Part, Song

TPB = 480  # Ticks pro Schlag


def _tempo_events(tempo_map):
    return [(beat, mido.bpm2tempo(bpm)) for beat, bpm in tempo_map]


def write_part(song: Song, part: Part, path: str, tail_beats: float = 8.0, channel: int = 0):
    mid = mido.MidiFile(type=1, ticks_per_beat=TPB)
    conductor = mido.MidiTrack()
    mid.tracks.append(conductor)
    last_tick = 0
    for beat, tempo in _tempo_events(song.tempo_map):
        tick = int(round(beat * TPB))
        conductor.append(mido.MetaMessage("set_tempo", tempo=tempo, time=tick - last_tick))
        last_tick = tick

    track = mido.MidiTrack()
    mid.tracks.append(track)
    bank, program = part.bank_program
    ch = 9 if part.is_drum else channel
    events = []  # (tick, prio, message)
    if not part.is_drum:
        events.append((0, 0, mido.Message("control_change", channel=ch, control=0, value=bank)))
        events.append((0, 0, mido.Message("control_change", channel=ch, control=32, value=0)))
    events.append((0, 1, mido.Message("program_change", channel=ch, program=program)))
    events.append((0, 2, mido.Message("control_change", channel=ch, control=7, value=110)))
    events.append((0, 2, mido.Message("control_change", channel=ch, control=10, value=part.inst.pan)))
    events.append((0, 2, mido.Message("control_change", channel=ch, control=11, value=127)))
    events.append((0, 2, mido.Message("control_change", channel=ch, control=91, value=0)))
    events.append((0, 2, mido.Message("control_change", channel=ch, control=93, value=0)))

    for a, b in part.pedal:
        events.append((int(a * TPB), 3, mido.Message("control_change", channel=ch, control=64, value=127)))
        events.append((max(int(a * TPB) + 1, int(b * TPB)), 2, mido.Message("control_change", channel=ch, control=64, value=0)))

    # Gleiche Tonhöhe darf sich nicht überlappen (sonst schneidet das Note-Off den neuen Ton ab)
    by_pitch = {}
    for n in part.notes:
        by_pitch.setdefault(int(n.pitch), []).append(n)
    spans = []
    for pitch, group in by_pitch.items():
        group.sort(key=lambda n: n.start)
        for i, n in enumerate(group):
            on = int(round(n.start * TPB))
            if i + 1 < len(group) and int(round(group[i + 1].start * TPB)) <= on:
                continue  # doppelte Note am selben Zeitpunkt
            off = max(on + 1, int(round((n.start + n.dur) * TPB)))
            if i + 1 < len(group):
                nxt = int(round(group[i + 1].start * TPB))
                if off > nxt - 1:
                    off = max(on + 1, nxt - 1)
            spans.append((on, off, n))
    for on, off, n in spans:
        vel = max(1, min(127, int(n.vel)))
        events.append((on, 5, mido.Message("note_on", channel=ch, note=int(n.pitch), velocity=vel)))
        events.append((off, 4, mido.Message("note_off", channel=ch, note=int(n.pitch), velocity=0)))

    end_tick = int((song.total_beats + tail_beats) * TPB)
    events.append((end_tick, 9, mido.Message("control_change", channel=ch, control=7, value=110)))
    events.sort(key=lambda e: (e[0], e[1]))
    last = 0
    for tick, _, msg in events:
        track.append(msg.copy(time=tick - last))
        last = tick
    mid.save(path)
