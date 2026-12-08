# Entwicklung

## Aufbau

```
plugin/                 Paper-Plugin (Java 25, Gradle)
  src/main/java/dev/pfotenhain/
    zeit/               Echtzeit, Spieltag, Jahreszeiten, Wettervorhersage
    musik/              Musik-Director (Stundenstücke, Glocke, Wetter, Orte) und Ambiente
    dialog/             Dialog-Engine, Loader, Brabbelstimmen, Platzhalter
    dialog/hud/         Dialogbox als Actionbar-Bild (gleicher Algorithmus wie tools/pack/vorschau.py)
    npc/                Figuren (Mannequin-Entities mit Skin aus dem Ressourcenpaket)
    ort/                Orte mit eigener Musik/Ambiente
    pack/               eingebauter Webserver für das Ressourcenpaket
    plattform/          Bedrock-Erkennung und Formulare über Floodgate (optional)
    befehl/             /pfote
    stadt/              eigene Städte: Parzellen, Layout-Generator, Chunk-Generator, Baupläne,
                        Schutz, Reisen, gemütliche Regeln, Wege (A*-Wegesuche für die Nachbarn)
    bewohner/           Nachbarn: Katalog (bewohner.yml), Einzug, Tagesablauf, Geschmack,
                        Wünsche, Freundschaft
    natur/              Angeln, Insekten, Fossilien, Verfügbarkeit nach Monat/Uhrzeit/Wetter
    item/               Gegenstands-Katalog (items.yml + kreaturen.yml) und Item-Erzeugung
    wirtschaft/         Eicheln, Geldbeutel, Läden (laden.yml)
    museum/             Spenden, Fossilien bestimmen, Ausstellungswände, Sammelbuch
    spieler/            Spielstand pro Spieler (plugins/Pfotenhain/spieler/<uuid>.yml)
    gui/                Truhen-Menüs (gehen auch auf Bedrock)
  src/main/resources/   config.yml, npcs.yml, bewohner.yml, dialoge/, items.yml, kreaturen.yml, laden.yml,
                        Datapack (Jahreszeiten-Biome), geyser/pfotenhain_items.json,
                        hud-layout.json und klang-manifest.json (die letzten drei generiert)
  src/test/             JUnit-Tests und hud-golden.json (generiert)
resourcepack/           generiertes Java-Ressourcenpaket (Klänge, Schrift, Skins, HUD, Gegenstände)
tools/music/            Komponist und Klang-Synthese (Python)
tools/pack/             Schrift, Icons, Dialogbox, Skins (skins.py: Dorf, bewohner_skins.py:
                        Nachbarn), Pakete (Python)
dist/                   Ausgabe: Pakete und Vorschauen (nicht im Git)
```

## Voraussetzungen

- Java 25. Gradle lädt sich über `./gradlew` selbst.
- Python 3.12 oder neuer mit den Paketen aus `tools/requirements.txt`.
- Für die Musik: `fluidsynth`, `ffmpeg` und der SoundFont MuseScore_General. Unter Debian/Ubuntu
  gibt es das Paket `musescore-general-soundfont`; einen anderen Pfad setzt die Umgebungsvariable
  `PFOTENHAIN_SOUNDFONT`.

```bash
pip install -r tools/requirements.txt
```

## Bauen

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Musik und Klänge | `python -m tools.music.build` | `resourcepack/assets/pfotenhain/sounds/`, `klang-manifest.json` |
| Pakete | `python -m tools.pack.build` | Schrift, Icons, Dialogbox, Skins, Gegenstandsbilder, Datapack, Geyser-Zuordnung, `dist/Pfotenhain-Java.zip`, `dist/Pfotenhain-Bedrock.mcpack` |
| Vorschau | `python -m tools.pack.vorschau` | Bilder der Dialogbox in `dist/vorschau/`, `hud-golden.json` |
| Hörseite | `python -m tools.pack.hoerseite` | Webseite mit allen Stücken, Jingles, Ambiente und der Dialogbox zum Ausprobieren in `dist/hoerseite/` |
| Plugin | `./gradlew build` | `plugin/build/libs/Pfotenhain-<version>.jar`, Tests |

Die generierten Dateien liegen im Git, damit das Plugin auch ohne Python-Werkzeuge gebaut werden
kann. Wer Schrift oder Dialogbox ändert, baut danach die Pakete und die Vorschau neu, sonst schlägt
der Golden-Test fehl.

`python -m tools.pack.build --vanilla-hud` lässt Herzen, Hunger und Rüstung sichtbar.

## Tests

`./gradlew test` prüft:

- Zeit: Minecraft-Ticks aus der echten Uhr, Spieltag ab 5 Uhr, Tageszeiten und Grüße
- Jahreszeiten, Südhalbkugel und Kirschblüte; Bereich der Jahreszeiten-Farben
- Wetter: gleich für alle, plausibler Regenanteil, Schnee im Winter, nächste Änderung
- Musikauswahl: Reihenfolge Ort → Insel → Ankunft → Schnee → Regen → Stunde
- Klang-Katalog: alle 24 Stunden, Jingles, Oberfläche und alle 80 Stimmsilben vorhanden
- **Golden-Test der Dialogbox**: Der Java-Composer muss Zeichen für Zeichen dasselbe bauen wie die
  Python-Vorschau. Das gilt auch für den Zeilenumbruch.
- Zeilenumbruch, Seiten und Schreibmaschinen-Effekt
- Brabbelsilben: identisch mit `tools/music/sfx.py`, Vokale klingen nach ihrem Vokal
- Begrüßungsauswahl: Gewichtung und keine direkte Wiederholung
- **Dialoginhalte**: alle Verweise, Sprecher, Platzhalter, Schriftzeichen, Antwortbreiten,
  Seitenlängen, Klänge, Skins und erreichbare Dialoge. Aktionen wie `laden:kaufen kiko` oder
  `item:netz` müssen auf echte Läden und Gegenstände zeigen. Dialog-IDs im Java-Code
  (`"tamsin.stand"`) müssen existieren. Fang-Meldungen und Fossil-Texte passen in die Box. Jeder
  Charakter der Nachbarn hat alle Gespräche, die das Plugin startet, auch mit dem längsten Wunschtext.
- **Stadt-Layout**: gleicher Seed = gleiche Stadt, alle Bestandteile vorhanden (Brücken, Rampen,
  Teiche, Wasserfälle …), Fluss von der Quelle bis ins Meer, vom Bahnhof zu Fuß zum Haus und an den
  Strand, Grabstellen jeden Tag woanders. Schreibt Kartenvorschauen nach `plugin/build/stadt/`.
- **Parzellen**: Spirale ohne Lücken und Doppelte, keine Zelle teilt einen Chunk, jede Zelle hat
  einen eigenen Seed
- **Baupläne**: Tür und Ankunftspunkt passen zusammen, das Nachbarhäuschen steht mit Tür und
  Schild auf seinem Grundstück, alle Blöcke gibt es für jedes Dach, jede Wand und jede Farbe
- **Wege**: In zwölf Städten gibt es mindestens fünf ebene Grundstücke mit Abstand zu Haus, Bäumen
  und einander. Von jeder Haustür erreichen die Nachbarn Platz, Ufer, Strand, Wiese und Bahnsteig.
  Wege machen nur Schritte von höchstens einem Block, sind geglättet und gehen um Hindernisse herum.
- **Nachbarn**: `bewohner.yml` ohne Fehler, zwölf Nachbarn mit je zwei pro Charakter, keine Tierart
  doppelt (auch nicht mit den Dorffiguren), Skins im richtigen Format (schmal oder breit), Hobby-Blöcke
  und Dankeschöns gibt es wirklich, Wachzeiten über Mitternacht
- **Geschmack**: Einordnung von Gegenständen, jeder Name in den Listen ist ein echtes Material,
  Reaktionen je nach Vorlieben und Wert
- **Freundschaft, Wünsche, Spaziergänge**: Stufen und Herzen, Belohnungen, Wunsch-Gewichte,
  Gehen um Ecken und Blickrichtung
- **Stadt**: Namensvorschläge, gültige Namen, Freunde und Stadttor, Grabstellen pro Tag, freie
  Grundstücke, Ein- und Auszug, Speichern der Nachbarn (kaputte Einträge kosten nicht die ganze Stadt)
- **Läden**: alle Angebote bekannt, Tagesauswahl gleich für alle und abwechslungsreich, kein
  Gegenstand wird teurer angekauft als verkauft
- **Gegenstände**: jedes Item hat Bild, Modell, Item-Definition und einen Geyser-Eintrag
- **Verfügbarkeit**: Zeitfenster über Mitternacht, Südhalbkugel, und zu jeder Stunde jedes Monats
  beißt im Fluss und im Meer etwas an
- **Spielstand**: Speichern und Laden ergibt denselben Stand, auch Freundschaften und Wünsche

## Update auf Paper 26.4

1. In `gradle.properties` die Zeile `paperApiVersion` auf die 26.4-Version setzen
   (siehe repo.papermc.io).
2. In `tools/pack/build.py` `RESOURCE_FORMAT["max_format"]` und `DATA_FORMAT["max_format"]` auf
   die Formate von 26.4 erhöhen und die Pakete neu bauen.
3. `api-version` in `plugin/src/main/resources/paper-plugin.yml` kann auf `'26.3'` bleiben.

## Technische Notizen

- **Dialogbox**: Die Actionbar zeigt eine Zeile Text. Bitmap-Schriften mit verschiedenen
  `ascent`-Werten verschieben Glyphen nach oben, Leerzeichen-Glyphen (±2ⁿ Pixel) setzen den Stift.
  So entstehen Rahmen, Namensschild, drei Textzeilen und das Auswahlschild. Alle Breiten stehen
  in `hud-layout.json`, damit Plugin und Vorschau exakt gleich rechnen.
- **Musik**: Der Client wiederholt Server-Klänge nicht. Der Director kennt deshalb die Länge jedes
  Stücks aus dem Manifest und startet es selbst neu.
- **Figuren**: Paper-`Mannequin` mit `ResolvableProfile.skinPatch(...)`. Der Skin kommt aus dem
  Ressourcenpaket, das klappt nur auf Java.
- **Bedrock**: Geyser zeigt die Java-Bitmapschrift nicht. Dialoge laufen dort über
  Floodgate-Formulare (Cumulus `SimpleForm`), Icons werden zu Zeichen oder Wörtern.
- **Dialog-YAML** wird mit `/` als Pfadtrenner gelesen, weil Dialog-IDs Punkte enthalten.
- **Jahreszeiten-Farben**: Das Plugin meldet beim Bootstrap ein eigenes Datapack mit fünf Biomen an
  (`pfotenhain:stadt_fruehling` … `stadt_winter`, `stadt_kirschbluete`). Der `SeasonPainter` setzt
  im eingestellten Bereich die Biome der geladenen Chunks (alle 4×4×4-Zellen) und schickt die
  Chunks neu. Im Chunk-PDC steht, welche Jahreszeit schon gemalt ist. So kostet ein Chunk nur
  einmal pro Jahreszeitwechsel Arbeit. Im Winter-Biom ist es kalt genug, dass Niederschlag als
  Schnee erscheint. Die Stadtwelt bekommt ihr Biom direkt vom `BiomeProvider` und wird als ganze
  Welt umgefärbt.
- **Stadtwelt**: Jede Stadt liegt in einer Zelle von 1024 × 1024 Blöcken (Zellgrenzen bei
  512 + 1024·k, also nie mitten durch einen Chunk). `StadtLayout` rechnet die ganze Stadt aus dem
  Zell-Seed vorab aus (rein, ohne Bukkit, testbar). `StadtGenerator` füllt daraus nur die Chunks,
  `StadtPopulator` pflanzt die Bäume. Haus und Bahnhof setzt erst das Gründen über die Welt-API,
  damit Truhen, Schilder und Betten echte Block-Entities werden. Alle `BlockData` entstehen beim
  Start im Hauptthread, weil der Generator auf Worker-Threads läuft.
- **Nachbarn**: Jede Stadt bekommt im Layout fünf oder sechs Grundstücke (13 × 13, eingezäunt,
  eben). `Wege` sucht mit A* auf dem Stadtplan (8 Richtungen, keine Ecken abschneiden, höchstens
  ein Block Höhenunterschied, Treppen und Brücken eingerechnet) und glättet den Weg mit
  Sichtlinien. Was Spieler gebaut haben, sieht der Plan nicht: Die Figuren prüfen das nächste Feld in
  der echten Welt und merken sich Hindernisse fünf Minuten lang. Eine Stadt „lebt“ nur, solange
  jemand darin ist; die Mannequins sind nicht persistent und tragen im PDC
  `pfotenhain:bewohner = <Besitzer>/<id>`, damit das Aufräumen der Dorf-NPCs sie nicht erwischt.
  Sie bewegen sich per Teleport (ohne Schwerkraft), das ist auf dem Hauptthread billig und bleibt
  genau auf dem Weg.
- **Grenzen pro Spieler**: Jeder Spieler bekommt eine eigene `WorldBorder` um die Stadt, in der er
  gerade steht (`Player#setWorldBorder`).
- **Fossilien**: flache `ItemDisplay`s auf dem Gras, nur in Sichtweite und nicht gespeichert. Für
  Bedrock zusätzlich ein falscher Block (`sendBlockChange`) und Partikel.
