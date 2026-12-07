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
  src/main/resources/   config.yml, npcs.yml, dialoge/, Datapack (Jahreszeiten-Biome),
                        hud-layout.json und klang-manifest.json (beide generiert)
  src/test/             JUnit-Tests und hud-golden.json (generiert)
resourcepack/           generiertes Java-Ressourcenpaket (Klänge, Schrift, Skins, HUD)
tools/music/            Komponist und Klang-Synthese (Python)
tools/pack/             Schrift, Icons, Dialogbox, Skins, Pakete (Python)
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
| Pakete | `python -m tools.pack.build` | Schrift, Icons, Dialogbox, Skins, Datapack, `dist/Pfotenhain-Java.zip`, `dist/Pfotenhain-Bedrock.mcpack` |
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
  Seitenlängen, Klänge, Skins und erreichbare Dialoge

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
  Schnee erscheint.
