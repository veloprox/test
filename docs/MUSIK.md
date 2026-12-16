# Der Soundtrack von Pfotenhain

Alle Stücke sind eigene Kompositionen. Ein Komponisten-Programm (`tools/music`) erzeugt sie aus
von Hand gewählten Tonarten, Tempi, Akkordfolgen und Instrumenten. Es schreibt MIDI, rendert mit
FluidSynth und dem SoundFont MuseScore_General, mischt mit Hall und leichtem Lo-Fi-Charakter und
speichert als OGG.
Das Leitmotiv aus dem Hauptthema kehrt mittags, bei der Ankunft und im Gute-Nacht-Lied wieder.

## Wann was läuft

Der Musik-Director wählt das Stück pro Spieler in dieser Reihenfolge:

1. **Ort** mit eigener Musik (Laden, Museum, Rathaus, Lagerfeuer …), siehe `orte` in `config.yml`
2. **Wolkeninsel** (Gretas Inselwelt `pfotenhain_wolkeninsel` und Welten unter `stadt.inselwelten`)
3. **Ankunft**: in den ersten Minuten nach dem allerersten Besuch (`musik.ankunft-minuten`)
4. **Schnee**, dann **Regen** (tagsüber und nachts verschieden)
5. sonst das **Stundenstück** der aktuellen Uhrzeit des Spielers

Zur vollen Stunde spielt eine kleine Glocke, danach beginnt das neue Stundenstück.
Die Vanilla-Musik ist im Paket stumm geschaltet. Mit `/pfote musik aus` schaltet jeder Spieler die
Musik für sich ab.

## Die 24 Stundenstücke

| Uhr | Titel | Länge | | Uhr | Titel | Länge |
|---|---|---|---|---|---|---|
| 00 | Mitternachtstee | 2:10 | | 12 | Mittagssonne | 1:45 |
| 01 | Glühwürmchen-Wiegenlied | 1:27 | | 13 | Hängematte | 1:30 |
| 02 | Sternenstaub | 2:16 | | 14 | Nachmittagskaffee | 1:33 |
| 03 | Mondschein-Spaziergang | 2:02 | | 15 | Wolkenzählen | 1:40 |
| 04 | Frühe Füchse | 1:53 | | 16 | Bienen und Blüten | 2:02 |
| 05 | Morgentau | 1:45 | | 17 | Heimweg | 1:38 |
| 06 | Erste Sonnenstrahlen | 1:36 | | 18 | Goldene Stunde | 1:42 |
| 07 | Frühstück im Grünen | 1:28 | | 19 | Laternen an | 1:48 |
| 08 | Pfoten hoch! | 1:56 | | 20 | Abendbrot | 1:52 |
| 09 | Gießkannen-Groove | 2:01 | | 21 | Kaminfeuer-Walzer | 1:23 |
| 10 | Sonnige Lichtung | 1:53 | | 22 | Federleicht | 2:05 |
| 11 | Kleine Pause | 1:49 | | 23 | Gute Nacht, Pfotenhain | 2:13 |

Die Nachtstücke (21–4 Uhr) sind langsamer und leiser: Spieluhr, Celesta, E-Piano, gedämpftes Klavier, Kalimba und Besen am Schlagzeug.

## Weitere Stücke

| ID | Titel | Länge | Wo |
|---|---|---|---|
| `titel` | Pfotenhain (Hauptthema) | 1:28 | Rowans kleines Lied, Admin-Test |
| `ankunft` | Ankunft | 1:02 | erste Minuten in der Stadt |
| `regen_tag` | Regentropfen am Fenster | 1:50 | Regen 6–19 Uhr |
| `regen_nacht` | Regen in der Nacht | 2:13 | Regen 19–6 Uhr |
| `schnee` | Schneeflocken | 1:45 | Schneefall |
| `rathaus` | Im Rathaus | 1:36 | Ort |
| `laden` | Kiko & Momos Laden | 1:42 | Ort |
| `museum` | Im Museum | 2:04 | Ort |
| `lindengasse` | Lindengasse (Einkaufsstraße) | 1:53 | Ort |
| `lagerfeuer` | Rowans Lagerfeuer | 1:40 | Ort, Rowans Konzert |
| `wolkeninsel` | Wolkeninsel | 2:02 | Inselwelten |

Insgesamt 35 Stücke mit gut 62 Minuten Musik.

## Jingles, Geräusche und Stimmen

- **Jingles**: Stundenglocke, Ein neuer Tag, Willkommen daheim, Gefangen!, Etwas gefunden,
  Spende ans Museum, Post ist da, Geschafft!, Entwischt …, Alles Gute!, Das Haus wächst!
- **Oberfläche**: Dialog öffnen, schließen und weiter, Auswahl, Bestätigen, Fehler, Münze, Kaufen, Seite
- **Ambiente**: Vögel am Morgen und am Tag, Abend, Grillen, Regen, Wind, Meer, Fluss, Kamin
- **Dampfzug** (Version 1.1): Pfiff, Dampfstoß, Schienenstoß, Bremse und Zischen. Sie sind mono, damit
  sie in Minecraft aus der Richtung des Zugs kommen. Das Plugin spielt sie nach dem Weg, den der Zug
  fährt: Dampfstöße im Takt der Räder, alle paar Blöcke ein Schienenstoß, die Bremse kurz vor dem
  Halt, ein Zischen aus den Zylindern, wenn er steht, und der Pfiff beim Einsteigen und vor der
  Abfahrt.
- **Brabbelstimmen**: fünf Stimmlagen (piepsig, hell, mittel, tief, rau) mit je 16 Silben.
  Vokale klingen nach ihrem Vokal, damit Sätze „sprechend“ wirken.

## Stücke ändern oder neu bauen

Alle Stücke sind in `tools/music/soundtrack.py` beschrieben, mit Tonart, Tempo, Taktart,
Akkordfolgen, Instrumenten und Stil.

```bash
python -m tools.music.build --only stunde_08,titel --preview
```

```bash
python -m tools.music.build
```

Der erste Befehl baut nur zwei Stücke und legt MP3-Vorschauen nach `dist/vorschau/`. Der zweite baut
alles neu: 149 Klänge, das dauert einige Minuten. Danach `python -m tools.pack.build` für die Pakete.
`--only zug` baut nur die Klänge des Dampfzugs; die Geräusche stehen in `tools/music/sfx.py`.

## Hörseite

Alle Stücke kann man ohne Minecraft anhören. Dieser Befehl baut eine kleine Webseite nach `dist/hoerseite/`:

```bash
python -m tools.pack.hoerseite
```

Die Seite hat eine 24-Stunden-Uhr, die wie im Spiel nach der vollen Stunde mit der Glocke ins nächste Stück
wechselt. Wetter und Ambiente lassen sich zuschalten, so wie der Musik-Director sie wählt. Unten stellen
sich die Figuren in der nachgebauten Dialogbox vor, mit Schreibmaschinentext und Brabbelstimmen.
Zum Öffnen reicht ein beliebiger statischer Webserver:

```bash
python -m http.server -d dist/hoerseite 8000
```
