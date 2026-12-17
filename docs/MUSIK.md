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

Die Vanilla-Musik ist im Paket stumm geschaltet. Mit `/pfote musik aus` schaltet jeder Spieler die
Musik für sich ab.

## Weiche Wechsel

Seit Version 1.1 bricht die Musik nicht mehr mitten im Satz ab:

- **Hintergrundmusik** (Stundenstück, Regen, Schnee, Ankunft) spielt immer bis zu ihrem Ende. Nach
  der Pause (`musik.pause`) beginnt, was jetzt passt. Ist inzwischen eine neue Stunde angebrochen,
  klingt davor die kleine Stundenglocke (`musik.stundenglocke`).
- **Orte**: Wer einen Ort mit eigener Musik betritt oder verlässt, hört das laufende Stück bis zur
  nächsten Taktgrenze. Dort endet es mit seinem **Ausklang**, dem Schlussakkord des Stücks, der von
  selbst verklingt. Ist er um 20 dB leiser geworden, beginnt das neue Stück. Wer vor der Taktgrenze
  umkehrt, hört gar keinen Wechsel.
- **Auf Wunsch** (Rowans Lieder, die Dialog-Aktion `musik:`, `/pfote musik spiele`) wechselt die
  Musik sofort, aber ebenfalls mit Ausklang.
- Nach einem Weltwechsel oder einer Wiederbelebung hat Minecraft die Musik angehalten. Eine Sekunde
  später beginnt sie neu.

Der Director rechnet in echten Millisekunden statt in Server-Ticks, damit ein ruckelnder Server den
Takt nicht verschiebt, und schneidet im letzten Tick vor der Taktgrenze. Die Taktanfänge jedes
Stücks (`takte_ms`) und für jeden Ausklang die Stelle, an der er leise genug ist (`weiter_ms`),
stehen im Klang-Manifest.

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
| `club_glitzerkugel` | Glitzerkugel | 1:47 | Club (Reihe `club`) |
| `club_mondscheintanz` | Mondscheintanz | 1:51 | Club (Reihe `club`) |
| `club_sternenfunk` | Sternenfunk | 1:44 | Club (Reihe `club`) |

Insgesamt 38 Stücke mit gut 68 Minuten Musik.

## Disco für den Club

Die drei Disco-Stücke (Version 1.1) haben eigene Muster im Komponisten: die Kick auf jedem Schlag,
Snare und Klatschen auf 2 und 4, offene Hi-Hats auf den Offbeats, Shaker und Tamburin, dazu ein
Oktav- oder Funkbass und kurze Akkorde auf den Offbeats. Sie sind schneller als der Rest
(114 bis 122 BPM), werden zum Schluss nicht langsamer und enden ohne Schlagzeug, damit der
Ausklang weich bleibt.

| Titel | Tonart | Tempo | Vorne |
|---|---|---|---|
| Glitzerkugel | G-Dur | 118 | Streicher, Altsaxofon, Vibraphon |
| Mondscheintanz | A dorisch | 114 | Flöte, Streicher, gedämpfte Trompete |
| Sternenfunk | D-Dur | 122 | Altsaxofon, Synthie-Streicher, Glockenspiel |

Als **Reihe `club`** laufen sie nacheinander, ohne dazwischen zu wechseln: als Musik eines Orts
(`musik: club` unter `orte` in `config.yml`), mit `/pfote musik spiele club` oder in Dialogen mit
`musik:club dauerhaft`.

**Im Sternenkeller** (Version 1.1, der Club unter der Lindengasse, siehe
[STADT.md](STADT.md#der-sternenkeller-version-11)) ist die Reihe `club` die Musik des Orts
`lindengasse_club`. Das Ambiente schweigt dort ganz: kein Wind, keine Grillen, kein Kamin. Lux
spielt auf Wunsch ein bestimmtes Stück für alle im Keller (`club:wunsch`, höchstens eins pro Minute).

Das **Licht geht im Takt der Musik.** Das Plugin weiß, wann bei jeder Person das laufende Stück
begonnen hat, und kennt aus `klang-manifest.json` die Taktanfänge (`takte_ms`, die auch die weichen
Wechsel nutzen). Daraus rechnet es die Schläge, vier je Takt. Die Tanzfläche färbt sich deshalb für
jede Person im Takt ihrer eigenen Musik, auch wenn jemand später hereinkommt. Das Licht kommt 120 ms
nach dem Schlag, ungefähr so lange braucht der Klang bis ins Ohr. Fürs Tanzen zählt ein Sprung oder
ein Ducken bis 140 ms vor oder nach einem Schlag. Ohne Musik (Musik aus oder gerade kein Clubstück)
blinkt es mit 118 Schlägen pro Minute.

## Jingles, Geräusche und Stimmen

- **Jingles**: Stundenglocke, Ein neuer Tag, Willkommen daheim, Gefangen!, Etwas gefunden,
  Spende ans Museum, Post ist da, Geschafft!, Entwischt …, Alles Gute!, Das Haus wächst!
- **Oberfläche**: Dialog öffnen, schließen und weiter, Auswahl, Bestätigen, Fehler, Münze, Kaufen, Seite
- **Ambiente**: Vögel am Morgen und am Tag, Abend, Grillen, Regen, Wind, Meer, Fluss, Kamin (mehr
  im nächsten Abschnitt)
- **Dampfzug** (Version 1.1): Pfiff, Dampfstoß, Schienenstoß, Bremse und Zischen. Sie sind mono, damit
  sie in Minecraft aus der Richtung des Zugs kommen. Das Plugin spielt sie nach dem Weg, den der Zug
  fährt: Dampfstöße im Takt der Räder, alle paar Blöcke ein Schienenstoß, die Bremse kurz vor dem
  Halt, ein Zischen aus den Zylindern, wenn er steht, und der Pfiff beim Einsteigen und vor der
  Abfahrt.
- **Brabbelstimmen**: fünf Stimmlagen (piepsig, hell, mittel, tief, rau) mit je 16 Silben.
  Vokale klingen nach ihrem Vokal, damit Sätze „sprechend“ wirken.

## Ambiente

Die Geräusche liegen als Schleifen übereinander, je nach Tageszeit, Wetter und Ort. Seit
Version 1.1 setzt keine Schicht hart ein oder aus: Sie beginnt mit `…_ein`, den letzten Sekunden
ihrer Schleife, die über drei Sekunden lauter werden und nahtlos in die Schleife übergehen, und
endet mit `…_aus`, ihrem Anfang, der über drei Sekunden verklingt.

**Meer und Fluss** kommen auf Java aus der Richtung des Wassers. Das Plugin tastet jede Sekunde die
Oberfläche ringsum ab, bis 32 Blöcke weit. Wasser zählt nur, wenn es höchstens 24 Blöcke tiefer und
8 Blöcke höher liegt als man selbst. Ist gut ein Drittel ringsum Wasser, rauscht das Meer, sonst
plätschert schon ein schmaler Bach in der Nähe. Zwei unsichtbare Klanganker stehen links und rechts des nächsten
Wasserpunkts und tragen die beiden Kanäle des Rauschens als Mono-Klänge, aus denen Minecraft
Richtung und Entfernung macht (`attenuation_distance` 40 für das Meer, 24 für den Fluss). Wer zum
Wasser geht, hört es lauter, wer sich wegdreht, hört es von der Seite. Die Anker gleiten mit, wenn
man am Ufer entlanggeht; kommt Wasser in Hörweite, gleiten sie von weit her heran, und geht man
weg, gleiten sie davon. Bedrock hört das Rauschen wie bisher in Stereo, mit Ein- und Ausblenden.

**Unter Wasser** ersetzt das Java-Paket die lauten Unterwasser-Klänge von Minecraft
(`ambient.underwater.enter`, `.exit`, `.loop` und die Blubberer) durch eigene, leise: ein dumpfes
Rauschen, gedämpftes Ein- und Auftauchen und ab und zu ein paar Bläschen.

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
alles neu: 219 Klänge, das dauert einige Minuten. Danach `python -m tools.pack.build` für die Pakete.
`--only zug` baut nur die Klänge des Dampfzugs; die Geräusche stehen in `tools/music/sfx.py`.

Zu jedem neu gebauten Stück rechnet `tools/music/ausklang.py` gleich Taktraster und Ausklang mit.
`--only ausklang` macht nur das, aus den fertigen Stücken und ohne neu zu rendern. `--only ambiente`
baut aus den vorhandenen Schleifen das Ein- und Ausblenden, die Mono-Kanäle für Meer und Fluss und
die Unterwasser-Klänge.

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
