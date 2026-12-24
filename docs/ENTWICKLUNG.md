# Entwicklung

## Aufbau

```
plugin/                 Paper-Plugin (Java 25, Gradle)
  src/main/java/dev/pfotenhain/
    zeit/               Echtzeit, Spieltag, Jahreszeiten, Wettervorhersage
    musik/              Musik-Director (Stundenstücke, Glocke, Wetter, Orte) mit weichen Wechseln
                        (Musikablauf, rein), Ambiente mit Ein- und Ausblenden (Ambienteablauf), Meer
                        und Fluss aus Richtung des Wassers (Wasserlage, rein; Klanganker)
    klang/              Verzeichnis aller Stücke, Jingles und Geräusche mit Längen und Taktraster
                        (SoundCatalog liest klang-manifest.json)
    sprache/            Englisch und Deutsch: Texte aus dem Code (T, Sprache), englische Inhaltsdateien
                        über den deutschen (Uebersetzung), Zahlen, Daten und Uhrzeiten (Formate)
    dialog/             Dialog-Engine, Loader, Brabbelstimmen, Platzhalter
    dialog/hud/         Bilder aus Schriftzeichen, gesetzt wie in tools/pack/setzer.py: die Dialogbox in der
                        Actionbar (FrameComposer), das Brettchen als Bossbar-Titel (BrettComposer, wie
                        tools/pack/brett.py) und der Titel der Menüs mit Schild und Feldern (MenueTitel)
    anzeige/            das Brettchen oben am Bildschirm: Uhrzeit, Tag, Eicheln und Wetter, die Eicheln
                        zählen zum neuen Stand hin; auf Bedrock schlichter Text (Brettchen); große
                        Titel nacheinander statt übereinander (Titel, Titelfolge)
    npc/                Figuren (Mannequin-Entities mit Skin aus dem Ressourcenpaket)
    ort/                Orte mit eigener Musik/Ambiente
    pack/               Ressourcenpaket: Prüfsumme, Auslieferung über den Webserver, Senden an Spieler
    web/                eingebauter Webserver (JDK-HttpServer), den Ressourcenpaket und Muster-Leinwand teilen
    plattform/          Bedrock-Erkennung und Formulare über Floodgate (optional)
    befehl/             /pfote
    stadt/              eigene Städte: Parzellen, Layout-Generator mit Fassungen und Varianten,
                        Chunk-Generator, Baupläne, Stadtwahl (Stadtplan, Namensvorschläge),
                        Gründungsbaum, Schutz (Selbstgesetztes: Gesetzt, aus der Zeit vor 1.1:
                        Altbestand), Verlorenes neu bauen (Wiederaufbau), Reisen, gemütliche
                        Regeln, Wege (A*-Wegesuche für die
                        Nachbarn), welche Bäume fallen (Baumfaeller), die Pflasterkelle mit ihren
                        Belägen und dem Boden unter den Wegen (Wegboden)
    bewohner/           Nachbarn: Katalog (bewohner.yml), Einzug, Tagesablauf, Geschmack,
                        Wünsche, Freundschaft, Erinnerungen, Lieblingswörter und Umzüge
                        (Nachbarschaft), Zimmer samt Lieblingsmöbel (Zimmerstueck),
                        Tür und Klingel am Häuschen (Nachbarhaus, nachts: Nachtklingel),
                        wann sie von Geburtstagen erzählen (Geburtstage)
    haus/               eigenes Haus: Hausstufen, Fassaden, Raumplan der Innenräume, Ausbau,
                        Tapezieren (auch mit Brunos Tapeten und Böden, die keine Axt abschabt), Pennys
                        Bank (Konto, Zinsen, Kredit), Sitzen, Haus-Bewertung
                        (reine Rechnung), Rundgang und Wege der Gäste durch die Zimmer,
                        Licht in den Fenstern (Fensterlicht, auch für die Nachbarn)
    post/               Post: Briefkasten vor dem Haus, Postfach pro Spieler
                        (plugins/Pfotenhain/post/<uuid>.yml), Ottos Runden, Briefvorlagen (briefe.yml),
                        Schreiben und Abholen bei Otto
    fest/               Festkalender (feste.yml), Ankündigungen, Blüten, Laternen (bunte 3D-Laternen
                        in der Hand: Laternen; Licht, das mit ihnen wandert: Laternenschein),
                        Neujahrsfeuerwerk und Geburtstage
    gemeinde/           Stadtprojekte (projekte.yml): Bauplatz-Prüfung, Bauschild, Spendenkasse,
                        Bruno baut über Nacht, Stiftertafel und Wegweiser, Geisterbild beim Abstecken;
                        Stadttafel und Stadtmappe, Stadt-Charta, Miras Stadtbericht und Treibgut
    moebel/             eigene Möbel: Katalog (moebel.yml + moebel-modelle.json), Raster und Drehung,
                        Aufstellregeln, Einrichtung pro Stadt, Belegung der Blöcke, Vorschau,
                        Darstellung (Java: Item-Display, Bedrock: Träger-Blöcke), Möbelkatalog
                        zum Nachbestellen und Momos Möbelecke
    gasse/              die Lindengasse: Welt-Generator, Layout, Baupläne der Häuser (lindengasse.yml),
                        Bauen nur bei geändertem Plan, Aushänge auf Schildern, wer wann da ist
    imkerei/            Wilmas Imkerei: Bienenkästen, Honigsorten, Ertrag, Wochenbestellung
    schatz/             Zaras Schatzkarten: Kreuz, kalt und warm, Kartenbild, Grabung und Truhe
    atelier/            Sashas Porträts als Karten mit fertigem Bild (die Accessoires sind Gegenstände)
    cafe/               Elios Café: Karte (cafe.yml), Wirkungen, Stempelkarte, das Übliche
    insel/              die Wolkeninsel: Inselplan (32 Inseln, reine Rechnung), Welt-Generator mit
                        Wolkenmeer, Gretas Ausflüge (Buchen, Flug, Aufgabe, Federn, Dank, Heimflug)
    tagebuch/           das Tagebuch: Erlebnisse, Kapitel, Seitenaufbau (reine Rechnung) und das Buch
    tutorial/           Rundflüge mit der Kamera (Wege über Dächer und Bäume und eine gleichmäßige
                        Bahn als reine Rechnung, die Fahrt selbst) und die Liste der ersten Schritte
    reise/              der Dampfzug: Fahrplan (Einfahren, Bremsen, Anfahren), Gleise an den Bahnhöfen
                        und Zugmodell (zug-modelle.json) als reine Rechnung, die Fahrt selbst (Zugfahrt)
    muster/             Sashas Muster-Designer: Kartenfarben, Muster mit Fassungen, Codes, Bremse,
                        Speicher (plugins/Pfotenhain/muster/<id>.yml), die Leinwand im Browser
                        (MusterWeb: feste Seiten, kleine Formulare, Sicherheits-Header), Druck als
                        Karte, Musterbuch, Prüfung und unsichtbare Rahmen (MusterRahmen)
    melden/             Melden: Meldungen mit Gründen und Grenzen (meldungen.yml, reine Rechnung), Menüs
                        für Spieler und die Übersicht für Admins, Miras Dankesbrief
    wettbewerb/         Riesenkürbis (Wachstum, Form, Rangliste) und Glühwürmchen-Nacht (Stufen,
                        Lichter) als reine Rechnung; Säen, Gießen, Wiegen, Freilassen, Briefe. Die
                        Naturtage: Termin, Art, Punkte und Rangliste (Naturtag, reine Rechnung), die
                        Siegertafel am Lindenplatz, Ansagen, Auswertung und Pokale (NaturtagService)
    club/               der Sternenkeller: Öffnungszeiten und Schildtexte (Clubzeiten, reine Rechnung),
                        Schläge aus dem Takt der Musik und die Muster der Tanzfläche (Discolicht, reine
                        Rechnung), Türen, Lux, Licht, Discokugel, Tanzen und Musikwünsche (ClubService)
    inhalt/             Abgleich der mitgelieferten Dateien bei Updates (inhalte-stand.txt); Lesen und
                        Schreiben der eigenen Stände, ohne dass eine beschädigte Datei verloren geht
                        (Standdatei)
    natur/              Angeln (Fischweg und Drill als reine Rechnung, Fangschau), Fische im Wasser,
                        Insekten (Insektenbahn als reine Rechnung), 3D-Tiere mit Bedrock-Ersatz
                        (Kreaturmodell, Kreaturlage, TierAnzeigen), Fossilien, Verfügbarkeit nach
                        Monat/Uhrzeit/Wetter, Bäume fällen (Baumsturz: Kippen und Landen als reine
                        Rechnung, FaellService)
    obst/               Obstbäume: Sorten und Heimatfrucht, Stufen und Kronen (Obstplan, reine
                        Rechnung), Obstgarten je Stadt, Obstwiese, Pflücken, Pflanzen, Früchte am Baum
    item/               Gegenstands-Katalog (items.yml + kreaturen.yml), Item-Erzeugung und das
                        Auffrischen: Name, Tooltip, Modell und Stapelgröße alter Gegenstände ziehen
                        nach Updates und Sprachwechseln nach (Auffrischer, Beschriftung)
    wirtschaft/         Eicheln, Geldbeutel, Läden (laden.yml)
    museum/             Spenden, Fossilien bestimmen, Ausstellungswände, Sammelbuch
    spieler/            Spielstand pro Spieler (plugins/Pfotenhain/spieler/<uuid>.yml)
    gui/                Truhen-Menüs, die auch auf Bedrock gehen (Menue): was unter einem Gegenstand zu sehen
                        ist (Feldart) und wie eine Liste ihre Plätze verteilt (Liste, rein); die Tafel darunter
                        malt tools/pack/menues.py
  src/main/resources/   config.yml, npcs.yml, bewohner.yml, dialoge/, items.yml, kreaturen.yml, laden.yml,
                        briefe.yml, feste.yml, projekte.yml, moebel.yml, lindengasse.yml, cafe.yml,
                        sprache/en.yml und sprache/en/ (die englischen Texte), stadt/rathaus.yml,
                        portraets/ (die Bilder der Porträts), web/muster/ (Leinwand und Prüfliste:
                        HTML, CSS, JavaScript ohne fremde Bibliotheken),
                        Datapack (Jahreszeiten-Biome und das Inselbiom), geyser/pfotenhain_items.json,
                        pfotenhain_moebel.json und pfotenhain_tapeten.json, moebel-modelle.json, zug-modelle.json,
                        kreatur-modelle.json, hud-layout.json,
                        klang-manifest.json und inhalte-fassungen.txt (alles ab den Geyser-Dateien
                        generiert)
  src/test/             JUnit-Tests, hud-golden.json und brett-golden.json (generiert)
resourcepack/           generiertes Java-Ressourcenpaket (Klänge, Schrift, Skins, HUD und Brettchen,
                        Gegenstände, Menüs, Truhen und Fässer, Tapeten)
tools/music/            Komponist und Klang-Synthese (Python)
tools/pack/             Oberfläche: weiche Formen (formen.py), Schrift (schrift.py), Dialogbox und Menütitel
                        (hud.py, gesetzt in setzer.py), Icons im Text (icons.py), Menüsymbole (knoepfe.py),
                        Gesichter der Nachbarn (gesichter.py), das Bild der Menüs (menuebild.py),
                        das Brettchen (brett.py), Tafeln, Schnellleiste, Truhen und Fässer (menues.py).
                        Welt: Skins (skins.py: Figuren, bewohner_skins.py: Nachbarn), Gegenstände und Obst als
                        3D-Modell (items.py), Möbel (moebel.py: Modelle aus Quadern für Java und Bedrock),
                        der Dampfzug (zug.py, nur Java), Accessoires (accessoires.py), Porträts
                        (portraets.py), Fische und Insekten als 3D-Modelle (kreaturen.py), Laub-Modelle für
                        fallende Bäume (build.py), Tapeten und Böden (tapeten.py), Laternen in 3D (laterne.py),
                        die Discokugel (discokugel.py, nur Java). Dazu das Paket-Icon als Pixelbild
                        (packbild.py) und die Pakete selbst (build.py)
tools/lindengasse.py    schreibt die Baupläne der Lindengasse (lindengasse.yml)
tools/rathaus.py        schreibt den Bauplan des Rathauses (stadt/rathaus.yml, nur im Plugin)
tools/inhalte_fassungen.py  Prüfsummen aller früheren Fassungen der mitgelieferten Dateien (aus Git)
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
| Musik und Klänge | `python -m tools.music.build` | `resourcepack/assets/pfotenhain/sounds/`, `klang-manifest.json`. Mit `--only ausklang` nur Taktraster und Ausklänge aus den fertigen Stücken, mit `--only ambiente` nur Ein- und Ausblenden, Mono-Kanäle für Meer und Fluss und die Unterwasser-Klänge |
| Pakete | `python -m tools.pack.build` | Schrift, Icons, Dialogbox, Brettchen, Menüs, Tapeten, Laternen, Paket-Icon, Skins, Gegenstandsbilder, Möbel-, Accessoire- und Zug-Modelle, Porträts, `moebel-modelle.json`, `zug-modelle.json`, Datapack, Geyser-Zuordnungen, die Bilder in `docs/bilder/` (Möbel, Gegenstände, Accessoires, Porträts, Nachbarn, Zug, Menüs, Tapeten, Laternen), `dist/Pfotenhain-Java.zip`, `dist/Pfotenhain-Bedrock.mcpack`. Mit `--vanilla-menues` bleiben Truhen- und Inventarmenü von Minecraft, mit `--vanilla-schrift` die Schrift in Menüs, Chat und Schildern, mit `--vanilla-hud` Herzen, Hunger und Rüstung |
| Zug-Vorschau | `python -m tools.pack.zug` | nur `docs/bilder/zug.png`, ohne die Pakete neu zu bauen |
| Weitere Vorschauen | `python -m tools.pack.tapeten`, `python -m tools.pack.laterne`, `python -m tools.pack.packbild`, `python -m tools.pack.gesichter`, `python -m tools.pack.menuebild` | nur `docs/bilder/tapeten.png`, `laternen.png`, `packbild.png`, `gesichter.png` oder (aus dem fertigen Paket) `menues.png` |
| Lindengasse | `python tools/lindengasse.py` | `plugin/src/main/resources/lindengasse.yml` (überschreibt Änderungen von Hand) |
| Rathaus | `python tools/rathaus.py` | `plugin/src/main/resources/stadt/rathaus.yml` (überschreibt Änderungen von Hand) |
| Vorschau | `python -m tools.pack.vorschau` | Bilder der Dialogbox und des Brettchens in `dist/vorschau/`, `hud-golden.json`, `brett-golden.json`, `docs/bilder/dialog.png`, `brettchen.png` und `menues.png` |
| Hörseite | `python -m tools.pack.hoerseite` | Webseite mit allen Stücken, Jingles, Ambiente und der Dialogbox zum Ausprobieren in `dist/hoerseite/` |
| Frühere Fassungen | `python tools/inhalte_fassungen.py` | `plugin/src/main/resources/inhalte-fassungen.txt` (vor jedem Release, siehe unten) |
| Plugin | `./gradlew build` | `plugin/build/libs/Pfotenhain-<version>.jar`, Tests |

Die generierten Dateien liegen im Git, damit das Plugin auch ohne Python-Werkzeuge gebaut werden
kann. Wer Schrift, Dialogbox, Brettchen oder Menütitel ändert, baut danach die Pakete und die Vorschau neu
(in dieser Reihenfolge, beide vor Gradle), sonst schlägt der Golden-Test fehl.

## Tests

`./gradlew test` prüft:

- Zeit: Minecraft-Ticks aus der echten Uhr, Spieltag ab 5 Uhr, Tageszeiten und Grüße
- Jahreszeiten, Südhalbkugel und Kirschblüte; Bereich der Jahreszeiten-Farben
- Wetter: gleich für alle, plausibler Regenanteil, Schnee im Winter, nächste Änderung
- Musikauswahl: Reihenfolge Ort → Insel → Ankunft → Schnee → Regen → Stunde
- **Weiche Musikwechsel** (`MusikablaufTest`): Hintergrundmusik spielt zu Ende, die Glocke klingt
  erst danach und nur beim Stundenwechsel; an Orten wird im letzten Tick vor der Taktgrenze
  geschnitten (nie auf dem Schlusstakt, nie ohne Vorlauf), wer umkehrt, hört keinen Wechsel; der
  Ausklang hält das nächste Stück bis `weiter_ms` auf, ein zweiter stoppt den ersten; erzwungene
  Stücke, einmal oder dauerhaft, Weltwechsel und die Reihe `club`. Jedes Stück im Paket hat ein
  Taktraster und einen Ausklang mit Datei.
- **Ambiente** (`AmbienteTest`): Eine Schicht blendet ein, geht nahtlos in die Schleife über, wird
  mit Überlappung wiederholt und blendet aus; wer sie früh wieder stoppt, hört kein Ausblenden.
  Die Wasser-Erkennung findet Küste und Bach, mit Hysterese und Höhengrenzen, und setzt die
  Klanganker links und rechts des nächsten Wasserpunkts. Im Paket hat jede Schleife ihr `_ein` und
  `_aus`, die Mono-Kanäle sind so lang wie die Schleife, `attenuation_distance` stimmt mit der
  Reichweite der Anker überein, und die Unterwasser-Klänge von Minecraft sind durch eigene ersetzt.
- Klang-Katalog: alle 24 Stunden, Jingles, Oberfläche und alle 80 Stimmsilben vorhanden
- **Golden-Test der Dialogbox**: Der Java-Composer muss Zeichen für Zeichen dasselbe bauen wie die
  Python-Vorschau. Das gilt auch für den Zeilenumbruch.
- **Menüs** (`MenueTitelTest`, `MenueTest`, `ListeTest`, `FeldartTest`): Auch den Titel der Menüs samt Feldern
  bauen beide Seiten gleich. Kacheln gibt es nur, wo rundherum Platz ist, sonst bekommt die ganze Reihe
  gewöhnliche Felder. Alle Titel passen auf das Schild, auf Deutsch und Englisch, mit jedem mitgelieferten Namen
  und dem längsten Spielernamen. Reihen stehen spiegelgleich in der Mitte, und in einer Liste hat jeder
  Eintrag seinen eigenen Platz.
- **Paket und Plugin passen zusammen** (`HudLayoutTest`): Der Stand im Paket ist der aus `hud-layout.json`, und
  jede Glyphe steht mit Bild in ihrer Schrift.
- **Brettchen** (`BrettComposerGoldenTest`, `BrettchenTest`): Auch das Brettchen setzt Java Zeichen
  für Zeichen wie `tools/pack/brett.py` (`brett-golden.json`), die Breite immer auf vier Pixel gerundet.
  Die Uhr zappelt nicht, weil alle Ziffern gleich breit sind, und ein Zeichen ohne Glyphe fällt auf.
  Deutsch mit 24 Stunden, Englisch mit AM und PM, das Wetterbild nach Wetter und Tageszeit (nachts
  der Mond), tausend neue Eicheln sind in einer Sekunde hochgezählt, und die schlichte Fassung für
  Bedrock samt Tagesleiste stimmt.
- Zeilenumbruch, Seiten und Schreibmaschinen-Effekt. Lange Seiten blättern am Satzende um
  (`TextLayout.bildschirme`), sonst nach einem Komma, und nie auf mehr Bildschirme als nötig; „Dr.“ und „24.“
  sind kein Satzende.
- Brabbelsilben: identisch mit `tools/music/sfx.py`, Vokale klingen nach ihrem Vokal
- Begrüßungsauswahl: Gewichtung und keine direkte Wiederholung, Feste und Geburtstage haben Vorrang
- **Dialoginhalte**: alle Verweise, Sprecher, Platzhalter, Schriftzeichen, Antwortbreiten,
  Seitenlängen, Klänge, Skins und erreichbare Dialoge. Aktionen wie `laden:kaufen kiko` oder
  `item:netz` müssen auf echte Läden und Gegenstände zeigen. Dialog-IDs im Java-Code
  (`"tamsin.stand"`) müssen existieren. Fang-Meldungen und Fossil-Texte passen in die Box. Jeder
  Charakter der Nachbarn hat alle Gespräche, die das Plugin startet, auch mit dem längsten Wunschtext
  und der längsten Erinnerung, dazu Begrüßungen für jedes Fest und den Geburtstag. Die Wortfrage
  bietet drei Wörter an, die Umzugsfrage alle drei Antworten.
- **Stadt-Layout**: gleicher Seed = gleiche Stadt, alle Bestandteile vorhanden (Brücken, Rampen,
  Teiche, Wasserfälle …), Fluss von der Quelle bis ins Meer, vom Bahnhof zu Fuß zum Haus und an den
  Strand, Grabstellen jeden Tag woanders. In neuen Städten (Fassung 2) stehen die meisten Bäume in
  Hainen, insgesamt weniger als früher und in 150 Städten immer 76 bis 92 im Ort (so bleibt es bei drei
  Pfoten), dazu mindestens 340 Blumen und Wiesen, die nicht kahl sind. Trampelpfade führen vom
  Dorfplatz bis vor die Haustür, zu jedem Grundstück, zum Bahnsteig, über jede Brücke und zu jeder
  Rampe, und auf ihnen steht nichts; alte Städte bekommen keine. Findlinge, Stämme und Sträucher
  versperren den Nachbarn den Weg, liegen aber nie auf reserviertem Grund oder einem Grundstück und
  halten Abstand zu Platz und Haus. Pflanzen dürfen überbaut werden, Steine nicht. Hohe Pflanzen haben
  beide Hälften, Seerosen und Seegras sitzen im Wasser. Schreibt Kartenvorschauen nach
  `plugin/build/stadt/`, dazu `natur-<seed>.png` mit derselben Gegend in Fassung 1 und 2 nebeneinander
  (`natur-1.png` ist `docs/bilder/natur.png`).
- **Parzellen**: Spirale ohne Lücken und Doppelte, keine Zelle teilt einen Chunk, jede Zelle hat
  einen eigenen Seed
- **Baupläne**: Tür und Ankunftspunkt passen zusammen, das Nachbarhäuschen steht mit Tür, Klingel und
  Schild auf seinem Grundstück und ist innen zu, hinter jedem Fenster eine Lichtnische. Das Zimmer
  darunter hat Bett, Hobby-Block, Tür und drei Fenster an den Stellen aus `Nachbarzimmer`, liegt unter
  den eigenen Innenräumen und berührt kein anderes Zimmer. Alle Blöcke gibt es für jedes Dach, jede
  Wand und jede Farbe.
  Gedreht wird im Uhrzeigersinn, samt Treppen, Stämmen, Schildern, Zäunen und Schienen, und jeder
  Block landet in jeder Drehung an der richtigen Stelle.
- **Wege**: In zwölf Städten gibt es mindestens fünf ebene Grundstücke mit Abstand zu Haus, Bäumen
  und einander. Von jeder Haustür erreichen die Nachbarn Platz, Ufer, Strand, Wiese und Bahnsteig.
  Wege machen nur Schritte von höchstens einem Block, sind geglättet und gehen um Hindernisse herum.
- **Nachbarn**: `bewohner.yml` ohne Fehler, 40 Nachbarn mit je fünf für jeden der acht Charaktere,
  keine Tierart doppelt (auch nicht mit den Figuren aus `npcs.yml`), Skins im richtigen Format (schmal oder
  breit), Hobby-Blöcke und Dankeschöns gibt es wirklich, Wachzeiten über Mitternacht, jeder hat einen
  eigenen Geburtstag und ein eigenes Lieblingsmöbel. Die Wörter zum Beibringen sind gültig und gehören
  keinem Nachbarn schon; ein Lieblingsmöbel, das nicht passt, wird gemeldet und gestrichen.
- **Nachbarschaft**: Nur in einer vollen Stadt mit eingelebten Nachbarn möchte jemand weiterziehen,
  nie zwei auf einmal, nie am Geburtstag und nicht, wer gerade bleiben soll. Wer umzieht, nimmt das
  beigebrachte Wort mit. Die Wortfrage schlägt drei neue Wörter vor (das eigene, wenn schon ein
  anderes gilt). Erinnerungen haben immer den bestimmten Artikel und kommen ab dem nächsten Tag zwei
  Wochen lang zur Sprache.
- **Geschmack**: Einordnung von Gegenständen, jeder Name in den Listen ist ein echtes Material,
  Reaktionen je nach Vorlieben und Wert
- **Nachtklingel**: Wer schläft, wacht erst beim zweiten Klingeln kurz nacheinander auf, danach bleibt
  es eine Weile still, und wer zu lange wartet, fängt von vorn an.
- **Geburtstage**: Tage bis zum nächsten Geburtstag (über Silvester, 29. Februar), vom eigenen erzählt
  ein Nachbar erst ab „Bekannte“ (kurz davor immer), über andere tratschen nur Freunde.
- **Freundschaft, Wünsche, Spaziergänge**: Stufen und Herzen, Belohnungen, Wunsch-Gewichte,
  Gehen um Ecken und Blickrichtung
- **Stadt**: Namensvorschläge, gültige Namen, Freunde und Stadttor, Grabstellen pro Tag, freie
  Grundstücke, Ein- und Auszug, Speichern der Nachbarn mit beigebrachtem Wort und Umzugsstand, frühere
  Nachbarn mit Auszugstag und neuer Stadt (kaputte Einträge kosten nicht die ganze Stadt)
- **Läden**: alle Angebote bekannt, Tagesauswahl gleich für alle und abwechslungsreich, kein
  Gegenstand wird teurer angekauft als verkauft
- **Gegenstände**: jedes Item hat Bild, Modell, Item-Definition und einen Geyser-Eintrag, jedes Möbel
  seinen Bedrock-Namen `pfotenhain:moebel_<id>`, jede Laternenfarbe `pfotenhain:laterne_<farbe>`
- **Tapeten** (`TapetenTest`): Jede Tapete und jeder Boden hat einen eigenen gewachsten Kupferblock,
  das Kupferdach (`waxed_oxidized_cut_copper`) bleibt Kupfer. Das Paket malt jeden dieser Blöcke ohne
  Löcher um, Bedrock bekommt jede Tapete als eigenen Block, und kein Bauplan und keine andere
  mitgelieferte Datei benutzt einen Tapetenblock (sonst stünde das Muster plötzlich an einem Dach). Bruno hat
  jede Tapete im Regal zum Vierfachen des Ankaufs und nichts anderes, kaputte Einträge meldet der
  Katalog, und die Nachbarn zählen Tapeten zur Einrichtung.
- **Laternen** (`LaternenTest`): Jede Farbe ist eine 3D-Laterne mit leuchtendem Papier, der
  Laternenstab ist im Inventar und im Rahmen flach und sonst in 3D. Unter den Figuren und den
  Nachbarn kommt jede Farbe vor, Laternen erkennt man am Item-Modell, Mira legt dem Brief zum
  Laternenfest einen Laternenstab bei (Kiko hat ihn auch), und der Schein wandert mit: Wer weitergeht,
  bekommt das alte Licht zurückgesetzt und das neue gesetzt, nur in Sichtweite.
- **Verfügbarkeit**: Zeitfenster über Mitternacht, Südhalbkugel, und zu jeder Stunde jedes Monats
  beißt im Fluss und im Meer etwas an
- **Tiere in 3D**: Jede Art aus `kreaturen.yml` hat ein Modell in `kreatur-modelle.json`, jede Fassung
  eine Item-Definition und ein Modell im Paket, dazu das Modell für die Hand. Fische haben ihre echte
  Länge, fehlende Fassungen fallen auf die erste zurück, kaputte Dateien werden mit Grund abgelehnt, und
  jeder Fisch außer dem Frosch kann schwimmen oder treiben. `Kreaturlage`: Anker, Blickrichtung zu jeder
  Gier, Neigen und Rollen, am Stamm auch die Seitenansichten nach außen, gleichmäßige Größe.
- **Insektenbahn**: Auf einer gedachten Wiese mit Stamm und Teich bleiben Flieger in der Luft und in
  der Nähe ihres Platzes, Falter und Hummeln landen auf der Blüte, Krabbler bleiben am Boden oder auf
  der Blüte, Kletterer auf der Rinde, Hüpfer springen im Bogen, Wasserläufer bleiben auf dem Wasser,
  und Aufgescheuchte sind bald fort, auch unter einem Dach.
- **Angeln**: Wer in Ruhe einholt und beim Ziehen abwartet, verliert keinen Fisch, bei jeder Stärke.
  Wer beim Ziehen weiterkurbelt, dem reißt bei kräftigen Fischen immer die Schnur, kleine verzeihen es
  oft. Vor jedem Zug kommt gleich lang die Warnung, müde Fische ruhen länger und ziehen kürzer, es
  braucht 7 bis 16 Klicks, Klicks zählen nur mit Abstand, und nach 45 Sekunden reißt er sich los. Der
  Fischweg beginnt am Start und endet am Ziel, hält vorher inne, kommt nie zurück und biegt zu beiden
  Seiten aus. Die Zeile über der Schnellleiste zeigt Zustand, Abstand und Schnur; Fische im Wasser
  erschrecken vor Nähe, Wasser und Rennen, aber nicht vor jemandem, der still am Ufer steht.
- **Spielstand**: Speichern und Laden ergibt denselben Stand, auch Freundschaften, Wünsche, Geburtstag
  (29. Februar in anderen Jahren am 28.), der Brief des Tages an einen Nachbarn, Erinnerungen,
  der Tag der letzten Wortfrage und welche Geburtstage man kennt (aus 1.0 die von Freunden)
- **Post**: Ottos Runden (auch sonntags, über Mitternacht und ohne Runden), Briefe überstehen Speichern
  und Laden, ein voller Briefkasten nimmt nichts mehr an, Anlässe werden nur einmal bedient, Admins
  können sofort zustellen. Alle mitgelieferten Briefe haben bekannte Platzhalter, passen mit den
  längsten Werten auf ihre Seiten und legen nur Geschenke bei, die es gibt. Jeder Charakter hat einen
  Abschiedsbrief mit Lieblingsmöbel und eine Postkarte aus der neuen Stadt.
- **Feste**: Neujahr läuft über Mitternacht und gehört zum alten Jahr, die anderen Feste bleiben an
  ihren Tagen, der 29. Februar fällt in anderen Jahren auf den 28., kaputte Einträge werden gemeldet,
  jedes Fest hat einen Ankündigungstext, und jede Fest-Begrüßung und jeder Festbrief gehört zu einem
  Fest aus `feste.yml`
- **Haus**: Stufen werden teurer und verlieren nie ein Zimmer, jede Fassade passt aufs Grundstück und
  hat die Tür in der Mitte, das Häuschen sieht aus wie vor 0.4, jedes Zimmer ist rundum geschlossen,
  Tür, Lagerfässer, Leitern, Luken und Fenster sitzen richtig, beim Wachsen bleibt Eingerichtetes
  stehen, Tapezieren trifft die richtigen Blöcke, die Ausstattung hat Standardwerte und lehnt Unsinn
  ab, die Tür des größten Hauses ist erreichbar. Schreibt die Vorschau `plugin/build/haus/haeuser.png`
  (Fassaden und Grundrisse).
- **Fensterlicht**: Ohne Lampe bleibt es dunkel, eine kleine Lampe gibt einen Schimmer, mehr Lampen
  geben mehr Licht bis zu einer Grenze. Vor jeder Scheibe jeder Fassade (auch des alten Häuschens)
  gibt es draußen genau eine freie Stelle für Licht.
- **Bank**: im ersten Monat keine Zinsen, danach Monat für Monat mit Zinseszins, höchstens zwölf
  Monate nachgeholt und eine Obergrenze pro Monat, Tilgung nie mehr als Kredit, Guthaben und Wunsch,
  kaputte Monatsangaben werden sicher gelesen
- **Hausstand**: Städte aus älteren Versionen behalten ihr altes Häuschen, Bruno baut über Nacht und
  immer nur eine Stufe, Stufe, Ausbau, Innenstufe und Ausstattung überstehen Speichern und Laden;
  Brunos Angebot passt für jede Stufe in die Dialogbox
- **Stadtprojekte**: `projekte.yml` lädt ohne Fehler, jedes Pfoten-Level bringt neue Projekte, alle
  Blöcke gibt es in allen vier Drehungen, und kaputte Einträge fehlen mit Meldung. In acht Städten
  findet jedes der 15 Projekte einen Platz: Brücken mit beiden Enden an Land über dem Fluss, der
  Leuchtturm am Strand, nichts außer Brücken im Wasser. Haus, Grundstücke, Bahnhof, Rampen und die
  Platzmitte sind tabu, und wo schon etwas steht, geht nichts mehr hin. Die Stadttafel findet in 120
  Städten einen Platz und schaut immer zur Platzmitte. Das Geisterbild beim Abstecken zeigt jedes
  Bauwerk in allen vier Drehungen mit höchstens 400 Teilen: nur Blöcke, die man von außen sieht, und
  weder Luft noch Wasser (Treppen und Kessel mit Wasser zählen mit).
- **Spenden und Gemeinde**: Spenden zählen bis zum Preis, wer mehrmals gibt, steht einmal auf der
  Stiftertafel, Bruno baut erst am nächsten Spieltag, Nummern werden nicht wiederverwendet. Eine neue
  Charta-Regel gilt ab dem nächsten Spieltag, gewählt wird einmal am Tag. Bauwerke, Charta, Bericht,
  Treibgut und Tafel überstehen Speichern und Laden über YAML; kaputte Einträge kosten nicht die
  ganze Stadt.
- **Stadtbericht**: Eine frisch gegründete Stadt hat in allen Test-Städten 3 Pfoten (auch wenn ein
  Fünftel der Bäume nicht wächst), das erste Bauwerk bringt die vierte; Punkte, Schwellen und Tipps.
  Treibgut liegt nur auf trockenem Strand und direkt am Fluss, ist am selben Tag für alle gleich, hält
  Abstand und häuft sich nie über die Grenze. Wegweiser-Zeilen passen auf ein Schild, und die
  Blickrichtung beim Abstecken dreht die Vorderseite zur Gründer:in.
- **Möbelkatalog**: 85 Möbel mit lückenlosen Nummern in 15 Sets, Namen, Texte und Preise in den
  Grenzen der Menüs, Ankauf ein Viertel, Sitze nur auf Bodenmöbeln, jede Art kommt vor. Uhren, Globus,
  Bücher, Grammophon, Schlagzeug und Mikroskop gehören zu den richtigen Möbeln, Buchtitel sind kurz
  und einmalig, die Funde unter dem Mikroskop kurz und als Satzende geschrieben. Jede der zwölf Lampen
  hat ein Aus-Modell und eine Lichtzelle ohne Barriere, die beim Schalten wechselt. Jeder
  Träger-Zustand steht genau einmal in der Geyser-Zuordnung, und dort steht nichts zu viel; beim
  Sculk-Sensor nur Zustände, die es in der Welt nicht gibt. Keine Möbel-ID ist schon ein Gegenstand.
  Momos Möbelecke zeigt acht Möbel am Tag, für alle gleich, und nichts aus den Sets anderer Läden. Kaputte Einträge in `moebel.yml` und
  `moebel-modelle.json` werden mit Grund gemeldet. Die Lieblingsmöbel der Nachbarn passen auf ihren
  Platz neben dem Bett (ein Block Grundfläche, höchstens zwei hoch, Kleines auf einem Sockel mit
  Ablage), und was nicht passt, wird erkannt. Jedes der 40 Zimmer lässt sich ganz einrichten (in der
  Reihenfolge aus `bewohner.yml`, nach denselben Regeln wie beim Aufstellen), jeder Charakter hat
  eine Lampe, vor den Fenstern steht nichts, und von der Tür kommt man zum Empfangsplatz, zur Mitte
  und ans Bett.
  Begehbar sind im Zimmer genau die Felder, auf denen laut Plan weder Bett noch Hobby-Block steht.
  Wer schläft, liegt mit den Füßen an der Bettkante und dem Kopf auf dem Kissen, in Blickrichtung
  des Betts und auf Matratzenhöhe.
- **Möbelmusik**: Walzer und Trommelwirbel bleiben im Tonumfang des Notenblocks (zwei Oktaven),
  laufen Tick für Tick vorwärts und dauern höchstens acht Sekunden. Der Walzer hat auf jeder Eins
  einen Basston. Die Stücke nutzen eigene Instrumentnamen, denn die Klänge von Minecraft gibt es in
  den Tests ohne Server nicht; erst beim Abspielen werden daraus Notenblock-Klänge.
- **Raster und Aufstellen**: Blickrichtung und Drehung passen zusammen, Zellen, Punkte und Umrisse
  drehen sich richtig. Bodenmöbel brauchen Boden, Kleines eine Ablage oder Boden, Teppiche liegen
  unter Möbeln, Bilder brauchen eine echte Wand (keine Standuhr), Deckenlampen eine Decke. Belegte
  Blöcke werden erkannt, und was auf einem Möbel steht, hält sich daran fest.
- **Einrichtung**: Nummern werden nie wiederverwendet, Drehen und Schalten behalten die Nummer, alles
  übersteht Speichern und Laden über YAML, kaputte Einträge kosten nicht die ganze Einrichtung. Der
  Möbelkatalog des Spielers übersteht Speichern und Laden. Im Menü stehen die Möbel mittig, und eine
  Bestellung kostet Preis mal Menge plus einmal Porto. Möbel von Nachbarn zählen nicht zur Grenze
  der Stadt und behalten ihren Nachbarn beim Drehen, Schalten und Speichern.
- **Lindengasse**: Jeder Bauplatz hat sein Haus, die Plätze liegen in der Gasse und mit Abstand
  zueinander, jedes Haus passt auf seinen Platz und schaut zur Gasse. Alle Blöcke und Zustände gibt
  es, Angehängtes (Laternen, Schilder) hat Halt, die Figuren stehen frei und sind von der Gasse aus
  erreichbar. Schilder haben ihre Texte, das Schwarze Brett seine Aushänge, der Brunnen fließt, und
  der Fingerabdruck eines Hauses ändert sich mit dem Plan. Schreibt eine Karte, zwei schräge
  Ansichten und jedes Haus einzeln nach `plugin/build/lindengasse/`.
- **Rathaus**: Mira steht frei hinter dem Tresen und schaut zur Tür, ein Gang führt von der Tür zu
  ihr, die Schilder hängen dort, wo das Plugin sie beschriftet, und schauen zur Vorderseite. In 400
  von 400 Test-Städten findet sich ein Platz am Dorfplatz, die Tür zeigt zur Platzmitte, höchstens drei
  Bäume müssen weichen, und Tafel und Rathaus kommen sich nicht in die Quere. Schreibt das Rathaus
  allein und am Platz von vier Städten nach `plugin/build/stadt/`.
- **Bäume fällen**: Ein ganzer Baum fällt mit Ästen (auch über Ecken verbunden) und dem Laub, das
  danach keinen Halt mehr hat. Laub, das ein Nachbarbaum noch erreicht, bleibt, ebenso gesetztes Laub
  und Holz einer anderen Sorte oder eines anderen Stamms (`BaumfaellerTest`). `BaumsturzTest` rechnet
  wie der Client, der die Anzeigen zeichnet: Vor dem Sturz steht jeder Block genau an seinem Platz,
  der Baum kippt vom Spieler weg oder zur Seite, nie auf ihn zu, erst knarzt er, dann kracht er. Auf
  ebenem Boden legt er sich flach und rutscht vom Stumpf, eine Wand fängt ihn auf; flach liegen geht
  vor Anlehnen und freier Platz vor Hindernissen. Verdeckte Blöcke brauchen keine Anzeige.
  `FaellServiceTest`: Jede Jahreszeit hat ihre Laubfarbe, das Ressourcenpaket malt das Laub in diesen
  Farben, Laub gibt den passenden Setzling, Holz gehört zum nächsten Stamm, die Späne verteilen sich
  gleichmäßig, und nach dem Aufprall bleibt der Baum einen Moment liegen.
- **Obstbäume** (`ObstplanTest`, `ObstgartenTest`, `ObstwieseTest`): In fünf Tagen wird aus dem
  Setzling ein Obstbaum, jede Stufe bleibt in ihrem Rahmen, jeder Baum franst ein wenig anders aus,
  aber immer gleich, und die Früchte hängen frei unter dem Laub. Die Heimatfrucht hängt nur an der
  Gegend, und jede Sorte kommt vor. Pflücken, Nachwachsen nach zwei Tagen, aus der Frucht wird ein
  Baum, höchstens 48 Bäume, ein Block Luft zwischen Krone und Rathaus, Tafel oder Bauwerk, Speichern
  und Laden (kaputte Einträge werden gemeldet). In 24 Städten beider Fassungen hat die Obstwiese
  Platz für sechs Bäume: auf Wiese, 10 bis 48 Blöcke vom Haus, mit Abstand zu Bäumen, Grundstücken
  und reserviertem Grund, und Rathaus und Tafel finden trotzdem ihren Platz. `ItemCatalogTest`
  prüft die 3D-Früchte, `StadtLayoutTest`, dass die Obstwiese am Plan alter Städte nichts ändert.
- **Wege legen** (`BelagTest`): höchstens 14 Beläge mit eindeutigen IDs, kurzen Namen und höchstens
  drei Blöcken, die sich alle wieder legen lassen. Jede Stelle behält ihren Stein, die Mischung folgt
  den Gewichten. Wege kommen immer auf natürlichen Boden, sonst nur mit einer Ausnahme (der Boden, mit
  dem die Stadt entstand, Selbstgesetztes, ein Weg, der schon liegt) und nie auf Geschütztes. Blumen
  bleiben stehen, die Breite geht quer zur Blickrichtung. `Wegboden` merkt sich, was vorher lag und
  was gelegt wurde, und vergisst Stellen, an denen inzwischen etwas anderes liegt.
- **Stadtwahl und Fassungen**: Variante 0 ist der alte Seed einer Zelle, jede andere Variante sieht
  anders aus. Städte der Fassung 1 bleiben Block für Block, wie sie waren: `version1TownsNeverChange`
  vergleicht einen Fingerabdruck über alles, was der Generator baut. **Dieser Wert darf sich nie
  ändern**, sonst passen neu erzeugte Chunks alter Städte nicht mehr zu den schon gebauten; Neues
  kommt nur in eine neue Fassung. Neue Städte lassen die Platzmitte für den Gründungsbaum frei, der
  Stadtplan zeigt Haus, Grundstücke und Setzling. Schreibt vier Gegenden einer Zelle nach
  `plugin/build/stadt/stadtwahl.png`.
- **Gründungsbaum**: Die Gießtage führen durch alle Stufen, jede Stufe wächst und lässt rund um den
  Stamm Platz, jede Stadt bekommt ihre eigene Krone. Schreibt eine Seitenansicht nach
  `plugin/build/stadt/gruendungsbaum.png`.
- **Dampfzug** (`ZugTest`): `zug-modelle.json` beschreibt einen ganzen Zug, dessen Räder auf der
  Schiene stehen, und jedes Modell darin liegt im Ressourcenpaket. Kaputte Modelldateien und
  unmögliche Fahrpläne werden mit Grund abgelehnt. Der Zug rollt ein und bremst ohne Ruck, fährt
  wieder bis zum Reisetempo an, Punkte im Zug folgen dem Gleis, und die Räder drehen sich vorwärts. In
  acht Städten beider Fassungen liegen unter der ganzen Fahrt Schienen, und der Ausstieg liegt frei auf
  dem Bahnsteig neben dem Wagen, wo das Bahnhofsdach nicht im Weg ist. Neue Städte halten ihre Bäume
  sechs Blöcke vom Zug fern. In der Lindengasse fährt er am Bahnsteig entlang. Wer nach einem Absturz
  noch auf dem Gleis steht, wird erkannt.
- **Rundflüge**: Die Bahn beginnt und endet genau auf den Wegpunkten, Blickwinkel wie in Minecraft,
  gleichmäßiges Tempo durch jeden Wegpunkt, sanftes Anfahren und Bremsen (`BahnTest`). Über 120 neuen
  und 20 alten Städten und über der Lindengasse bleibt die Kamera mindestens vier Blöcke über Gelände,
  Bäumen, Dächern, Rathaus und Gründungsbaum, innerhalb der Grenze und nie zu hoch; mindestens 90 %
  der Stadtflüge landen von vorn vor der Haustür, die übrigen enden über dem Haus, und der Flug über
  die Lindengasse landet vor Mira (`KamerawegeTest`). Schreibt Karten mit Höhenprofil nach
  `plugin/build/tutorial/`.
- **Erste Schritte**: Jeder Schritt hängt an genau einem Teil der Lage, nichts wird doppelt abgehakt,
  der nächste offene Schritt stimmt, und die Liste steht gleich nach der Titelseite im Tagebuch,
  solange sie läuft, auf Deutsch wie auf Englisch in Seiten, die ins Buch passen.
- **Wolkeninsel**: Die Inseln liegen in einer Reihe mit Abstand, jede hat genug Land, eine Lagune, einen
  Quellteich und einen Steg übers Wasser. Die Ankunftsplätze im Korb und Gretas Platz sind frei, die
  Federn liegen auf trockenem Boden und nicht in Gebautem (eine am Ende des Stegs) und reichen für vier.
  Jeden Block gibt es, und der Generator kennt ihn vorab. Das Wolkenmeer hat Lücken und Bausche. Die
  zwanzig Inseltiere leben nur oben, das ganze Jahr, und zu jeder Stunde gibt es auf beiden Halbkugeln
  welche. Die Aufgabe richtet sich nach der Gruppe, Gretas Aufzählungen und Zeitangaben stimmen.
  `WolkeninselVorschauTest` zeichnet einige Inseln schräg und als Karte (mit Federn, Greta und den
  Plätzen im Korb) nach `plugin/build/wolkeninsel/`.
- **Haus-Bewertung**: Punkte für Menge, Vielfalt, Stil, Licht und Pflanzen je Zimmer, ein leeres Haus,
  ein ganzes Set, leere Zimmer im Schnitt, Lob und Tipp als vollständige Sätze, Lieblingsmöbel und
  Lieblingssets der Gäste (jedes Set gibt es). Die Wege durchs Haus gehen um Möbel herum, schneiden
  keine Ecken und finden den nächsten freien Platz.
- **Tagebuch**: Jede Seite passt ins Buch (Zeilen, Zeichen, höchstens 50 Seiten), auch mit langen
  Namen und 250 Einträgen; dann bleiben die neuesten. Jedes Kapitel passt auf eine Seite, schlägt sich
  bei seinem Ziel auf und nur einmal, Fortschritt und Bedingungen stimmen, Einträge und Kapitel
  überstehen Speichern und Laden.
- **Wettbewerbe**: Wer jeden Tag gießt, bekommt einen Kürbis von rund 800 kg und deutlich mehr als bei
  jedem zweiten Tag; jede Stufe enthält die kleinere, passt aufs 3 × 3-Beet und hat den Stiel oben
  drauf. Rangliste bei Gleichstand nach Uhrzeit, Saat und Wiegetag über den Jahreswechsel, Auswertung
  erst nach dem Nachlauf, die Lichter der Glühwürmchen-Nacht bleiben in Krone, Platz und Gasse.
- **Naturtage** (`NaturtagTest`): Der nächste Naturtag ist heute oder der nächste passende Wochentag,
  Angeltag und Krabbeltag wechseln sich an jedem Wochentag ab, und in Monaten mit zu wenigen Insekten
  wird geangelt (auf der Südhalbkugel im Juli; Insekten der Wolkeninsel zählen nicht). Punkte nach
  Größe und Seltenheit, gewertet werden die drei besten Fischarten und jede Insektenart einmal, der
  beste Fang je Art bleibt. Rangliste nach Punkten, bei Gleichstand zählt, wer zuerst so weit war.
  Die Arten heißen auf Deutsch und Englisch richtig, und jede Zeile der Siegertafel passt aufs Schild,
  in beiden Sprachen und auch mit 16 Zeichen langen Namen.
- **Sternenkeller** (`ClubTest`): Ein Abend über Mitternacht gehört zum Tag, an dem er beginnt, ein
  Abend ohne Mitternacht und ohne Tage geht auch. Tage und Uhrzeiten aus `config.yml` (auch auf
  Englisch, falsche Werte mit Meldung). Die Texte für Dialoge, Türschild und Aushang stimmen auf
  Deutsch und Englisch, und für alle 127 Kombinationen von Wochentagen und mehrere Uhrzeiten passt
  jede Schildzeile auf ein Schild. Die Schläge folgen den Takten im Klang-Manifest (auch vor dem
  ersten Takt und bei wechselnder Taktlänge), ohne Takte gibt es 118 Schläge pro Minute. Die
  Tanzfläche leuchtet auf jedem Schlag, zeigt alle acht Farben, wechselt jeden Schlag ihr Bild und
  wiederholt sich selten. Die Discokugel steht mit Modell und Textur im Paket.
- **Anwesenheit**: Zara kommt an genau zwei Tagen pro Woche, nie an zwei Tagen hintereinander, die
  Tage wechseln, und die Schilder sagen, wann sie wiederkommt. Elio döst von 13 bis halb drei.
- **Imkerei**: Blüten nach Farbe, die Sorte nach der Hauptfarbe, mehr Blüten mehr Kraft, Ertrag nach
  Jahreszeit und Regen, der Kasten füllt sich über Nacht bis drei Gläser, im Winter und ohne Blüten
  ruht er, nach langer Pause holt er höchstens zwei Wochen nach. Wilmas Bestellung gilt die ganze
  Woche, Texte und Lohn passen, jede Sorte gibt es in `items.yml`.
- **Schatzkarten**: kalt bis glühend, wärmer oder kälter, Karte und Stadt liegen übereinander, der
  Pfeil zeigt richtig. Das Kreuz liegt auf ebener Wiese oder am Strand und weicht aus, wenn dort
  gebaut wurde; ein Block daneben trifft auch. Die erste Truhe hat sicher ein Möbel, die Beute
  verteilt sich fair, und wer alles hat, bekommt Eicheln und Fundstücke. Das Kartenbild hat Kreuz,
  Rand und Haus, wird nach dem Ausgraben blass und kommt ohne unbekannte Schriftzeichen aus.
- **Atelier und Café**: Jeder Nachbar hat ein Porträt, der Preis passt zum Dialog. Jedes Getränk aus
  `items.yml` steht auf Elios Karte und umgekehrt, jede Jahreszeit hat etwas, jede Wirkung kommt vor.
  Stempelkarte, das Übliche, Restzeit, Tooltip, die Tafel vor dem Café (auch lange Namen), Elios
  Brief mit `{getraenk}`, und kein Laden verkauft Getränke. Gegenstände, die nicht zu 64 stapeln,
  tragen ihre Stapelgröße in der Geyser-Zuordnung, Getränke sind dort trinkbar.
- **Muster**: Die eingebaute Farbtabelle stimmt mit `MapPalette` überein (jede Farbe trifft sich
  selbst). Namen, Punkte als Hex, die Abbildung 32 × 32 auf 128 × 128, Teilen, Prüfen, neue
  Fassungen und das Musterbuch, Codes (Alphabet, Ablauf, Ersetzen, Binden), die Bremse, Speichern und
  Laden der Muster und wann ein Rahmen verschwindet. `MusterWebTest` startet die Leinwand auf einem
  echten Port: nur feste Pfade, die Sicherheits-Header samt Content-Security-Policy, Grenzen für
  Formulare (Typ, Größe, Felder), Bremse mit `429`, und HTML und JavaScript kommen ohne Inline-Skripte,
  fremde Adressen, `innerHTML` und `eval` aus.
- **Melden**: vier Gründe je Art, niemand meldet sich selbst, nichts doppelt und höchstens fünf
  offene; nach dem Erledigen geht es wieder. Eigene Worte ohne Steuerzeichen und mit Längengrenze (auch
  bei Emojis), neueste zuerst, von den erledigten bleiben 300, Speichern und Laden (auch mit kaputten
  Einträgen), Orte mit Leerzeichen im Weltnamen und der Zeilenumbruch in der Übersicht. Miras
  Dankesbrief gibt es.
- **Wiederaufbau** (`WiederaufbauTest`): Was als verloren gilt (in einem Chunk ist nichts mehr von einem
  Bau da), was nicht (umgebaut, ein einzelner Block über die Chunkgrenze), Holz und Laub eines Baums
  getrennt, und jeder eingebaute Bauplan hat Blöcke, an denen man ihn erkennt.
- **Beschädigte Dateien** (`StanddateiTest`, `NpcRegistryTest`): Ein Tippfehler, eine leere Datei oder eine
  voller Nullen lassen eine Kopie liegen, jede nur einmal, und ältere Kopien bleiben. Ein kaputtes
  `npcs.yml` überschreibt auch `/pfote npc setzen` nicht.
- **Zwei Sprachen** (`SpracheTest`, `EnglischeDialogeTest`, `EnglischeInhalteTest`): Jeder Text im Code
  hat eine englische Fassung mit denselben Platzhaltern, auch wenn ein deutsches Wort als Wert in einen
  anderen Text kommt. Jeder deutsche Dialog hat einen englischen mit
  demselben Aufbau (Sprecher, Ziele, Aktionen, Antworten, Platzhalter), der in die Box passt. In den
  Inhaltsdateien ist jeder Text übersetzt, jede Übersetzung trifft eine Stelle, die es gibt, und Briefe
  passen auch auf Englisch ins Buch. Dazu Musiktitel, Artikel, Zahlen, Daten und Uhrzeiten, und der Satz
  zum Ressourcenpaket kommt in der Sprache des Servers (`PfotenhainConfigTest`).
- **Abgleich bei Updates**: Entscheidungstabelle, unveränderte Dateien werden ersetzt und geänderte
  behalten, frühere Fassungen werden auch ohne `inhalte-stand.txt` erkannt, `config.yml` bekommt
  fehlende Einstellungen mit Kommentaren, ohne dass ein Wert des Admins angefasst wird, und was einer
  geänderten Datei fehlt, kommt aus der `.neu` daneben (Baupläne nur als Ganzes).
  `inhalte-fassungen.txt` ist gültig. Jede Dialogdatei im Plugin steht in der Lieferliste, eigene
  Dialogdateien gelten in beiden Sprachen, und das Prüfsummen-Werkzeug kennt jede Inhaltsdatei.

## Leistung

Was jeden Tick läuft, hat eine Grenze: Dialoge nur für laufende Gespräche, die Jahreszeiten-Farben mit
einer festen Zahl Chunks pro Tick (`jahreszeiten.chunks-pro-tick`), Nachbarn nur in Städten, in denen
gerade jemand ist, Figuren schauen nur zu Spielern in ihrer Welt. Vorschauen von Möbeln und Bauschildern
rechnet das Plugin nur für Spieler mit dem passenden Gegenstand in der Hand. Alles andere läuft seltener
(Post alle 20 Sekunden, Speichern der Spielstände alle zwei Minuten, Aufräumen der Muster-Codes jede
Minute). Muster-Karten malen ihr Bild einmal und dann erst wieder nach einer Änderung; Paper prüft sie
trotzdem regelmäßig, wenn jemand in der Nähe ist, wie bei allen Karten mit eigenem Bild. Die meisten
Kosten machen Möbel (ein Item-Display und eine Klickfläche pro Block), deshalb gibt es
`moebel.hoechstens`. Ein Dampfzug besteht aus neun Displays und fährt nur, solange jemand mitreist;
nach der Abfahrt ist er wieder weg. Ein fallender Baum hat höchstens 400 Displays und ist nach ein paar
Sekunden fort, das Geisterbild beim Abstecken ebenfalls höchstens 400, und das nur für die Person, die
absteckt. Früchte entstehen nur in geladenen Chunks: höchstens drei je Obstbaum und 48 Bäume je Stadt.

Gemessen ist das auf einem echten Paper-26.3-Server mit einem und zwei Testspielern in Stadt und Lindengasse:
Ein Tick des ganzen Servers dauerte im Mittel 1,5 bis 2,4 ms und in 95 von 100 Fällen höchstens 4,4 ms; 50 ms
hat er Zeit. Während eine neue Stadt entsteht, waren es im Mittel 3 bis 4,5 ms, einzelne Ticks brauchten dabei
bis zu 156 ms. Mit vielen Leuten gleichzeitig ist noch nichts gemessen.

## Test auf einem echten Server

Die JUnit-Tests laufen ohne Server. Sie kennen weder Halteregeln noch Nachbar-Updates, die Gruppen (Tags) einer
neuen Minecraft-Version oder die Reihenfolge der Pakete beim Client. Vor einem Release lohnt sich deshalb eine
Runde auf einem echten Server. Wer ihn startet, muss der [EULA](https://aka.ms/MinecraftEULA) selbst
zustimmen; deshalb startet weder der Build noch ein Test einen Server.

1. Neuer, leerer Ordner mit Paper 26.3, `Pfotenhain-<version>.jar` in `plugins/` und dem Java-Paket in
   `plugins/Pfotenhain/`. Beim ersten Start entstehen Lindengasse, Stadtwelt und Wolkeninsel; im Log steht
   keine Warnung vom Plugin.
2. Als neue Person beitreten: Willkommen, Stadtwahl, Gründung, Rundflug, erste Schritte, Haus.
3. Einen Tag spielen: angeln, Insekten und Fossilien, Läden, Bank, Post, Nachbarn, Rathaus, zu Besuch zu zweit.
   Wettbewerbe, Feste und Club lassen sich als Admin probeweise starten (`/pfote wettbewerb`, `/pfote fest test`,
   `/pfote club probe`, `/pfote wolkeninsel probeflug`).
4. Dasselbe mit einer Kopie eines älteren Stands: Alle Städte stehen noch, nichts Selbstgebautes fehlt, eigene
   Werte in `config.yml` bleiben.
5. Server stoppen und neu starten: Spielstände, Möbel und Briefe sind da.

Für 1.1.1 und (mit den neuen Menüs) für 1.2.0 hat das ein kleines Testprogramm gespielt, das sich wie ein
Java-Client anmeldet. Es benutzt Klassen von Mojang und liegt deshalb nicht in diesem Repository.

## Mitgelieferte Dateien und Updates

Beim Start gleicht `inhalt/Inhalte` die Dateien im Datenordner mit denen im Plugin ab
(`config.yml`, `npcs.yml`, `dialoge/**`, `items.yml`, `kreaturen.yml`, `laden.yml`,
`bewohner.yml`, `briefe.yml`, `feste.yml`, `projekte.yml`, `moebel.yml`, `lindengasse.yml`,
`cafe.yml`). Auf Englisch kommen statt der deutschen Dialoge die aus `sprache/en/dialoge/` und die
Texte in `sprache/en/*.yml` dazu. Eine neue Dialogdatei kommt in `DEFAULT_DIALOGS`, jede andere neue
Datei in `INHALTE` (beide in `PfotenhainPlugin`) und in `FESTE` von `tools/inhalte_fassungen.py`;
`MitgelieferteDateienTest` meldet, was fehlt. Das Plugin merkt sich in
`plugins/Pfotenhain/inhalte-stand.txt` die SHA-256-Summe dessen, was es zuletzt hineingelegt hat.
Damit entscheidet es:

| Datei im Datenordner | Was passiert |
|---|---|
| fehlt | wird angelegt |
| gleich der neuen Fassung | nichts (eine alte `.neu` wird gelöscht) |
| gleich der zuletzt mitgelieferten oder einer früheren Fassung | wird ersetzt |
| vom Admin geändert | bleibt; die neue Fassung liegt als `<datei>.neu` daneben |
| `config.yml`, `npcs.yml` vom Admin geändert | fehlende Schlüssel werden mit Kommentaren ergänzt |
| neue Fassung gleich der zuletzt mitgelieferten | bleibt (der Admin hat geändert, das Plugin nicht) |

Damit das auch bei Servern klappt, die noch kein `inhalte-stand.txt` haben (alles vor 0.4), liegt
im Plugin `inhalte-fassungen.txt` mit den Summen aller Fassungen, die je mitgeliefert wurden.
**Vor jedem Release** neu erzeugen, nachdem die Änderungen an den Dateien committet sind:

```bash
python tools/inhalte_fassungen.py
```

Dialoge lädt das Plugin in Schichten: zuerst die Dateien aus dem Plugin, darüber die aus dem
Datenordner. So fehlt kein neuer Dialog, auch wenn eine geänderte Datei alt geblieben ist. Den anderen
Dateien hilft `Inhalte.laden`: Solange die `.neu` daneben liegt, kommt aus ihr, was der geänderten Datei
fehlt (neue Gegenstände, Briefe, Figuren …). Werte und Listen des Admins bleiben dabei, wie sie sind.
In den Bauplänen (`lindengasse.yml`, `projekte.yml`) kommt ein fehlendes Haus nur als Ganzes dazu, damit
sich nie zwei Fassungen eines Hauses mischen.

## Texte in zwei Sprachen

Geschrieben wird auf Deutsch, übersetzt wird ins Englische. Welche Sprache ein Server spricht, steht in
`config.yml` (`sprache`, Standard Englisch) und gilt für alle Spieler.

| Text | Deutsch | Englisch |
|---|---|---|
| Meldungen im Code | `T.t("Hier wohnt {0}.", name)` | `sprache/en.yml`: der deutsche Text ist der Schlüssel, `{0}`, `{1}` … setzt das Plugin ein |
| Texte in Konstanten und Feldern | `T.k("…")`, angezeigt mit `T.t(feld)` | ebenso `sprache/en.yml` |
| Einzelne Wörter ohne Tabelle | `T.de("wieder", "")` | steht gleich daneben (hier: auf Englisch nichts) |
| Titel der Musikstücke | `klang-manifest.json` (aus `tools/music/soundtrack.py`), angezeigt mit `Klang.titel()` | `sprache/en.yml` |
| Untertitel und Beschreibung des Pakets | `SPRACHEN` in `tools/pack/build.py` | ebenda; hier zählt die Sprache des Clients |
| Namen in den Geyser-Zuordnungen | aus den Katalogen (`tools/pack`) | setzt das Plugin ein, wenn es sie in Geysers Ordner kopiert (`plattform/GeyserNamen`) |
| Dialoge | `dialoge/**` | `sprache/en/dialoge/**`: dieselben IDs, Ziele und Aktionen, eigene Texte |
| Gegenstände, Nachbarn, Briefe, Feste, Läden, Möbel, Bauwerke, Häuser der Gasse, Tierarten der Figuren | `<datei>.yml` | `sprache/en/<datei>.yml`: nur die Texte, an derselben Stelle wie in der deutschen Datei; Preise und Regeln stehen nur dort |
| Zahlen, Daten, Uhrzeiten | `Formate` | `Formate` |

- Fehlt eine Übersetzung, erscheint der deutsche Text, und das Log nennt ihn einmal. Die Tests lassen es
  so weit nicht kommen: Sie melden jeden Text ohne englische Fassung.
- Admins überschreiben einzelne Texte mit denselben Dateien im Datenordner (`sprache/en.yml`,
  `sprache/en/…`). Eigene Dialogdateien in `dialoge/`, die das Plugin nicht mitbringt, gelten in beiden
  Sprachen.
- Die Unterbefehle haben je einen deutschen und einen englischen Namen (`PfoteCommand.w`). Paper meldet
  Befehle nur beim Start an, deshalb wechseln sie erst nach einem Neustart.
- Englische Texte sprechen von Figuren und Nachbarn mit „they“, wenn ihr Geschlecht offen ist.
  Kommentare in `sprache/en/` sind englisch, überall sonst deutsch.
- Name und Tooltip stehen fest im Gegenstand, deshalb schreibt `item/Auffrischer` sie nach einem
  Sprachwechsel neu. Für Gegenstände aus dem Katalog geht das von selbst. Hängt der Text von mehr ab als von
  der ID (Schatzkarte, Porträt, Bauschild), meldet der Dienst seine `Beschriftung` mit
  `Auffrischer.eigene` an.
- Wie die Welt heißt, bestimmt `stadt.name`: Dialoge und Briefe schreiben `{stadt}`, der Code nimmt
  `config.townName()`. Fest in einem Text steht „Pfotenhain“ nirgends (`MitgelieferteDateienTest`).

## Update auf Paper 26.4

1. In `gradle.properties` die Zeile `paperApiVersion` auf die 26.4-Version setzen
   (siehe repo.papermc.io).
2. In `tools/pack/build.py` `RESOURCE_FORMAT["max_format"]` und `DATA_FORMAT["max_format"]` auf
   die Formate von 26.4 erhöhen und die Pakete neu bauen.
3. `api-version` in `plugin/src/main/resources/paper-plugin.yml` kann auf `'26.3'` bleiben.

## Technische Notizen

- **Dialogbox**: Die Actionbar zeigt eine Zeile Text. Bitmap-Schriften mit verschiedenen
  `ascent`-Werten verschieben Glyphen nach oben, Leerzeichen-Glyphen setzen den Stift, vor und zurück, auch um
  Viertelpixel. So entstehen Sprechblase, Namensschild, drei Textzeilen und die Antworten. Die Bilder haben vier
  Texel je GUI-Pixel; was die Farbe der Figur trägt, ist weiß gezeichnet und wird über die Textfarbe gefärbt.
  Alle Breiten stehen in `hud-layout.json`, damit Plugin und Vorschau exakt gleich rechnen.
- **Schrift**: `schrift.py` rendert Zen Maru Gothic Bold als Bitmap-Glyphen. Minecraft rückt Bitmap-Glyphen nur um
  ganze Pixel weiter, in den Gesprächen gleicht deshalb eine Leerzeichen-Glyphe nach jedem Buchstaben auf
  Viertelpixel aus. Dieselben Buchstaben liegen auch in `assets/minecraft/font/default.json`, also in Menüs, Chat
  und Schildern, dort mit ganzen Pixeln. Was dort fehlt, nimmt Minecraft aus seiner eigenen Schrift.
- **Paket und Plugin gehören zusammen**: Die Zeichen in `hud-layout.json` (im JAR) und die Bilder im Paket müssen
  aus demselben Bau stammen. `hud.py` schreibt deshalb eine Prüfsumme ins Paket (`hud-stand.txt`), die das Plugin
  beim Start vergleicht. Passt sie nicht, warnt das Log, und Menütitel und Brettchen bleiben schlichter Text.
- **Antworten wählen**: Der Server erfährt vom Mausrad nur, welcher Platz der Schnellleiste gewählt
  ist. Er stellt ihn jedes Mal zurück, und `Mausrad` zählt die Schritte, auch wenn jemand schneller
  dreht, als das Zurückstellen ankommt. Zahlentasten melden genau dasselbe wie das Mausrad, deshalb
  wählen sie keine Antwort. Ein Gespräch endet, wenn jemand die Welt wechselt oder in einem Tick mehr
  als acht Blöcke weit kommt.
- **Große Titel**: Alle gehen durch `anzeige/Titel`, nie direkt durch `showTitle`. `zeigen` ist für
  das, was gerade passiert (Ankunft, Fang, Rundflug), `danach` für Neuigkeiten (Kapitel, Fest, Brunos
  Nachricht): Die warten samt Klang und Nachricht, bis kein Titel mehr steht und weder Gespräch noch
  Fahrt läuft. Die Reihenfolge rechnet `Titelfolge` aus, ohne Server.
- **Brettchen**: der Titel einer weißen Bossbar. Das Paket macht deren Leiste (`white_background`,
  `white_progress`) durchsichtig, sodass nur das Schild aus derselben Art Bitmap-Schrift bleibt
  (`BrettComposer`, Maße im Abschnitt `brett` von `hud-layout.json`). Eine zweite, leere Bossbar hält
  den Platz darunter frei. Andere Leisten des Plugins nehmen deshalb andere Farben als Weiß. Das
  Brettchen wird alle zwei Ticks nur neu gesetzt, wenn sich etwas geändert hat (Minute, Eicheln, Wetter, der
  Doppelpunkt der Uhr).
- **Menüs**: Minecraft zeichnet den Titel eines Menüs über die Kiste, aber unter die Gegenstände (seit 1.21.6,
  [MC-299417](https://mojira.dev/MC-299417)). `MenueTitel` setzt deshalb nicht nur das Namensschild, sondern deckt
  leere Reihen mit der Farbe der Tafel zu und legt nur dort Felder und Kacheln hin, wo ein Gegenstand liegt. Neue
  Menüs brauchen dafür nichts Besonderes: `Menue(reihen, titel, figur)`, dann `set(slot, item, aktion)`. Was
  darunter zu sehen ist, entscheidet `Feldart` (Knöpfe und Überschriften ohne Feld, alles andere mit), große
  Kacheln gibt es mit `set(Feldart.WAHL, …)`, leere Felder zum Hineinlegen mit `frei(von, bis)` und nur fürs Auge
  mit `mulden(von, bis)`. Listen nehmen `Liste.von(anzahl)`: mittig, so viele Reihen wie nötig, Überschrift und
  Blättern an festen Plätzen. Ändert sich, was im Menü liegt, setzt `oeffnen(p)` den Titel neu.
- **Menüsymbole und Gesichter**: Symbole (Gruppe `gui` in `items.yml`) zeichnet `knoepfe.py`, flach und ohne
  Umriss. Was man wirklich besitzt, bleibt ein Pixelbild aus `items.py`. Ein Nachbar bekommt sein Gesicht von
  selbst aus seinem Skin (`gesichter.py`, im Code `ItemFactory.gesicht`).
- **Tafeln, Truhen und Fässer**: Das Paket ersetzt `gui/container/generic_54.png` (alle Truhenmenüs
  von einer bis sechs Reihen), `inventory.png` und `crafting_table.png` (die Werkbank), die Schnellleiste, das
  Feld der zweiten Hand, die Markierung unter dem Mauszeiger und den Rahmen der Hinweise
  (`gui/sprites/…`), die Truhen als Block (`entity/chest/normal*`, auch die Weihnachtsfassung) und die Fässer
  (`block/barrel_*`). Die Plätze der Felder bleiben, wo Minecraft sie erwartet; nur das Bild darum ist neu. Bedrock
  bekommt die Fässer, Truhen und Menüs bleiben dort, wie sie sind.
- **Musik**: Der Client wiederholt Server-Klänge nicht. Der Director kennt deshalb die Länge jedes
  Stücks aus dem Manifest und startet es selbst neu. Die Lautstärke eines laufenden Klangs kann der
  Server nicht ändern, nur den Klang stoppen. Weich wird ein Wechsel deshalb im Klang selbst: Der
  Ausklang ist der Schlussakkord als eigene Datei, die Ambiente-Schichten haben ihre Blenden
  eingebaut (`…_ein`, `…_aus`). `Musikablauf` und `Ambienteablauf` rechnen mit `System.nanoTime()`
  und kennen keinen Server. Der Musik-Director fragt jeden Tick nach, wenn etwas fällig ist, und
  schaut sonst alle zehn Ticks je Person, was passt; das Ambiente läuft alle zwei Ticks und schaut
  jede Sekunde neu. Bei einem Weltwechsel und nach dem Wiederbeleben stoppt der Client die
  Klänge der alten Spielfigur, darum beginnen beide Abläufe dann von vorn.
- **Wasser aus Richtung**: Stereo-Klänge spielt Minecraft ohne Richtung und Entfernung, nur
  Mono-Klänge sind räumlich (die Lautstärke fällt linear bis `attenuation_distance`). Meer und Fluss
  liegen deshalb auch als zwei Mono-Kanäle im Paket (`ambiente.meer_l`/`_r`, `fluss_l`/`_r`). Sie
  hängen an unsichtbaren `ItemDisplay`-Ankern (`playSound(sound, entity)`): Der Client spielt sie,
  wo der Anker gerade ist, auch während er gleitet (`teleportDuration` 2), und hört auf, wenn der
  Anker verschwindet. Jeder Anker ist nur für seine Person sichtbar (`setVisibleByDefault(false)`
  und `showEntity`), wird nicht gespeichert und wartet nach dem Erscheinen kurz, bis der Client ihn
  kennt. Die Höhe des Wassers liest `Wasserlage` aus der Heightmap `MOTION_BLOCKING_NO_LEAVES`
  (Seegras, Tang und Wasser in Blöcken zählen mit), nur in geladenen Chunks. Bedrock bekommt die
  Stereo-Fassung; Mono-Kanäle und Unterwasser-Klänge fehlen im Bedrock-Paket.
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
  Start im Hauptthread, weil der Generator auf Worker-Threads läuft. Jeder Zell-Seed kommt aus dem Seed
  der Welt, deshalb steht der in `staedte.yml` und geht an den `WorldCreator`: Fehlt der Weltordner,
  entsteht dieselbe Landschaft, und der `Wiederaufbau` trifft die alten Plätze.
- **Eigene Stände** liest und schreibt immer `inhalt/Standdatei`, nie `YamlConfiguration` direkt:
  `loadConfiguration` liefert bei einem Fehler einfach eine leere Datei, und das nächste Speichern
  überschriebe alles. Wer aufräumt, was zu keiner Stadt gehört, fragt vorher `StadtService.vollstaendig()`.
- **Welt und Dateien im Gleichschritt**: Den Datenordner schreibt das Plugin sofort, Blöcke stehen aber
  erst nach dem nächsten Speichern der Welt auf der Platte. Nach jedem Bau ruft der Dienst deshalb
  `StadtService.weltSichern()` (sammelt zwei Sekunden lang, dann speichert Paper die Stadtwelt), und die
  Lindengasse sichert ihre Welt, bevor sie sich merkt, welche Häuser stehen. Erst bauen, dann merken:
  Ein Nachbar gilt erst als eingerichtet, wenn sein Häuschen steht.
- **Wiederaufbau**: Geht trotzdem etwas verloren, baut `stadt/Wiederaufbau` es neu. Jeder Dienst, der
  Blöcke in eine Stadt setzt, meldet mit `bauten(Stadt)`, was wo stehen soll und wie es neu entsteht;
  **ein neuer Dienst trägt sich in `PfotenhainPlugin` bei `wiederaufbau.quelle(…)` ein**. Verglichen
  wird einmal pro Serverstart und Stadt. Als verloren gilt ein Bau nur in Chunks, in denen an all seinen
  Stellen nur noch Natur ist. Die Zimmer im Haus entstehen nur in diesen Chunks neu
  (`Innenausbau.flicken`), damit Truhen nebenan ihren Inhalt behalten.
- **Neuladen**: `/pfote neuladen` tauscht alle Dienste aus. Was gerade gebaut, geladen oder gezählt wird,
  gehört noch den alten. Darum wartet `PfotenhainPlugin.neuLaden`, bis kein Dienst mehr `arbeitet()`
  meldet, höchstens 30 Sekunden. Das Ressourcenpaket geht dabei nur an Spieler, die genau diese Fassung
  (SHA-1) noch nicht geladen haben (`ResourcePackService.uebernehmen`), sonst sähen alle einen
  Ladebildschirm.
- **Uhrzeiten in Texten**: Otto und der Sternenkeller richten sich nach der Uhr des Servers. Wer Spielern
  eine solche Zeit sagt, rechnet sie mit `GameClock.versatz(jetzt, zone)` auf deren eigene Uhr um; Schilder
  und Aushänge, die alle sehen, bleiben bei der Serverzeit.
- **Nachbarn**: Jede Stadt bekommt im Layout fünf oder sechs Grundstücke (13 × 13, eingezäunt,
  eben). `Wege` sucht mit A* auf dem Stadtplan (8 Richtungen, keine Ecken abschneiden, höchstens
  ein Block Höhenunterschied, Treppen und Brücken eingerechnet) und glättet den Weg mit
  Sichtlinien. Was Spieler gebaut haben, sieht der Plan nicht: Die Figuren prüfen das nächste Feld in
  der echten Welt und merken sich Hindernisse fünf Minuten lang. Eine Stadt „lebt“ nur, solange
  jemand darin ist; die Mannequins sind nicht persistent und tragen im PDC
  `pfotenhain:bewohner = <Besitzer>/<id>`, damit das Aufräumen der übrigen Figuren sie nicht erwischt.
  Sie bewegen sich per Teleport (ohne Schwerkraft), das ist auf dem Hauptthread billig und bleibt
  genau auf dem Weg.
- **Rathaus**: `Rathaus` rechnet rein auf dem Stadtplan: alle Plätze rund um den Dorfplatz (vier
  Seiten, 15 Abstände, 9 seitliche Versätze), sortiert nach Weg zur Platzmitte plus drei Schritten je
  Baum, der weichen muss. `RathausService` lädt die Chunks asynchron, prüft in der echten Welt, ob
  der Boden fest und darüber frei ist (Holz und Laub der zu fällenden Bäume zählen als frei), fällt
  mit `Baumfaeller` und baut. Mira ist eine zweite Kopie der Figur aus `npcs.yml` (`NpcService`,
  Schlüssel `rathaus:<Besitzer>`); sie entsteht erst, wenn jemand in der Nähe ist. Die Eingabefelder
  sind Dialoge der Paper-API (`gui/Eingabe`) mit einem Rückruf, der einmal gilt und nach zehn Minuten
  verfällt.
- **Rundflüge**: Der Spieler schaut im Zuschauermodus durch ein `ItemDisplay` ohne Gegenstand
  (`setSpectatorTarget`), das jeden Tick auf die Bahn teleportiert wird; `setTeleportDuration(2)`
  lässt den Client dazwischen weich gleiten. `Kamerawege` rechnet die Wege rein auf Stadtplan bzw.
  Gassenplan: eine Höhenkarte aus Gelände, Bäumen (Höhe und Kronenradius je Baumart), Häusern,
  Rathaus und Gründungsbaum, dann werden Wegpunkte so lange angehoben, bis jeder Abschnitt der
  Catmull-Rom-Kurve vier Blöcke Luft hat. `Bahn` misst die Kurve nach Bogenlänge, damit das Tempo
  gleich bleibt. Vor dem Start lädt `Kamerafahrt` die Chunks entlang des Wegs asynchron. Wie es
  vorher war (Ort, Spielmodus, Fliegen), steht während der Fahrt im PDC des Spielers; so landet
  auch nach einem Absturz niemand im Zuschauermodus. Schleichen, ein fremder Teleport oder ein
  anderer Spielmodus beenden die Fahrt.
- **Dampfzug**: Ein unsichtbares `ItemDisplay` am Sitzplatz trägt Lok, Wagen und Achsen als
  mitfahrende Displays und dazu die Spielerin oder den Spieler. Die Modelle baut `tools/pack/zug.py`,
  ihre Lage steht in `zug-modelle.json`. Jeden Tick wird nur das Display am Sitzplatz teleportiert:
  Seit Paper 1.21.10 nimmt ein Teleport die Mitfahrer mit (die alten `TeleportFlag.EntityState` tun
  nichts mehr; Quellen: [Paper 1.21.9 und 1.21.10](https://papermc.io/news/1-21-9-and-10),
  [Javadoc](https://jd.papermc.io/paper/26.2/io/papermc/paper/entity/TeleportFlag.EntityState.html)).
  `setTeleportDuration(2)` lässt den Client weich gleiten, die Räder drehen sich über die Transformation
  der Achsen. `Fahrplan` rechnet Einfahrt (gleichmäßig, dann eine Bremskurve bis zum Halt), Halt und
  Abfahrt rein aus, `Strecke` kennt die Gleise an den Bahnhöfen der Städte und der Lindengasse. Dampf,
  Rauch und die Klänge `zug.*` kommen nach dem gefahrenen Weg. Absteigen wird abgefangen: Schleichen
  springt zum Halt. Wer während der Fahrt geht oder wenn der Server abstürzt, steht beim nächsten
  Betreten auf dem Bahnsteig (Marke `pfotenhain:zug_ausstieg` im PDC). Die Displays sind nicht
  persistent und tragen das Tag `pfotenhain_zug`; ein Rest, auf dem jemand beim Betreten noch sitzt,
  wird entfernt.
- **Schutz draußen**: `Gesetzt` merkt sich im Chunk, was Spieler in den Städten setzen; nur das lässt
  sich abbauen. Das gibt es erst seit 1.1. In Städten der ersten Fassung vergleicht `Altbestand` den Block
  deshalb mit dem Plan aus `StadtLayout`: Was dort nicht vorkommt, hat jemand gesetzt. Ausgenommen sind
  Haus und Bahnhof (`StadtService.hausOderBahnhof`), Obstbäume, Holz an echten Bäumen, gewachsenes Laub
  und die Höhe der Nachbarzimmer. Alles andere, was das Plugin baut, schützt sich selbst.
- **Bäume fällen**: `Baumfaeller` arbeitet auf einer `Sicht` (Holz, Laub, gesetztes Laub, Sonstiges)
  und ist so ohne Server testbar. Holz gehört zum Baum, wenn es über die 26 Nachbarn am Fuß hängt,
  dieselbe Sorte hat und nicht näher an einem anderen Stamm aus dem Stadtplan steht. Laub fällt mit,
  wenn es danach wie im Spiel keinen Stamm mehr in sechs Schritten durchs Laub erreicht. Entfernt wird
  ohne Drops und ohne Blockupdates, Schnee obendrauf gleich mit.
- **Fallender Baum**: Mit der Axt (`natur/FaellService`) wird jeder Block des Baums eine Anzeige, und
  alle stehen am selben Ort: am Drehpunkt, der Vorderkante des Stumpfs. Wo ein Block im Baum sitzt,
  steckt in seiner Transformation, wie weit der Baum gekippt ist, in der Neigung (pitch) der Anzeige;
  so dreht der Client alle Blöcke gemeinsam um die Kante. `Baumsturz` rechnet das rein aus (wohin,
  Winkel je Schritt, Aufprall, Anlehnen). Alle drei Ticks kommt ein Schritt, zwölf bis zum Aufprall,
  und die Teleport-Dauer lässt den Client dazwischen weich gleiten. Verdeckte Blöcke bekommen keine
  Anzeige, und ein Sturz hat höchstens 400: alles Holz, dazu Laub, solange es reicht. Laub, dessen
  Farbe vom Biom kommt, zeigt eine Block-Anzeige immer im Standard-Grün. Wer das Ressourcenpaket hat,
  sieht es deshalb als Item-Anzeige mit dem Modell `pfotenhain:laub/<typ>`, gefärbt mit der
  `foliage_color` des Jahreszeiten-Bioms aus dem Datenpaket. Bedrock sieht keine Anzeigen, nur Späne
  und Blätter als Partikel. Der Stumpf wird als gesetzt gemerkt, damit man ihn abbauen kann.
- **Obstbäume**: `Obstplan` rechnet rein aus, wie ein Baum in jeder Stufe aussieht und wo seine
  Früchte hängen; `StadtLayout.obstwiese()` sucht die Plätze, auf denen Mira bei der Gründung pflanzt
  (alte Städte bekommen ihre Obstwiese bei der nächsten Ankunft). Die Bäume einer Stadt (Lage, Sorte,
  Pflanztag, Stufe und wann gepflückte Früchte nachwachsen) stehen in `staedte.yml` im Abschnitt
  `obst`, die Blöcke in der Welt baut `ObstService` beim Wachsen Stufe für Stufe neu. Früchte sind nicht
  persistente `ItemDisplay`s mit einer kleinen `Interaction` zum Anklicken, die beim Laden eines
  Chunks (`EntitiesLoadEvent`) entstehen. Bedrock kennt die Klickfläche nicht: Dort pflückt ein
  Klick aufs Laub.
- **Wege**: Die Pflasterkelle legt echte Blöcke. Was vorher dort lag, merkt sich `Wegboden` im
  Chunk-PDC (Bereich `pfotenhain:wegboden`, ein Eintrag je Block, Schlüssel wie bei `Gesetzt`), und
  der Eintrag gilt nur, solange dort noch der gelegte Block liegt. Natürlicher Boden lässt sich immer
  überpflastern, anderer nur mit einer Ausnahme (`Belag.ersetzbar`): der Boden, mit dem die Stadt
  entstand (Höhe und Block wie in `StadtLayout.hoehe`/`oben`), Selbstgesetztes oder ein Weg, der
  schon liegt. Bauwerke, Tafel, Rathaus und Gründungsbaum fragt die Kelle bei `ProjektService` und
  `Gruendungsbaum` ab und lässt sie immer in Ruhe.
- **Geisterbild**: Beim Abstecken eines Bauprojekts zeigt `Geisterbild` den Bau als leuchtende
  `BlockDisplay`s, unsichtbar für alle außer der Person, die absteckt (`setVisibleByDefault(false)`,
  `showEntity`). Alle Teile reiten auf einer Wurzel-Anzeige; wandert der Blick, wird nur die Wurzel
  teleportiert. Grün heißt „passt“, Rot „passt nicht“; die Teile sind ein wenig größer als ein Block,
  damit sie nicht mit der Welt flackern. Nur Java: Geyser zeigt keine Displays.
- **Grenzen pro Spieler**: Jeder Spieler bekommt eine eigene `WorldBorder` um die Stadt, in der er
  gerade steht (`Player#setWorldBorder`).
- **Fossilien**: flache `ItemDisplay`s auf dem Gras, nur in Sichtweite und nicht gespeichert. Für
  Bedrock zusätzlich ein falscher Block (`sendBlockChange`) und Partikel.
- **Innenräume**: `Raumplan` rechnet die Zimmer einer Hausstufe rein aus (ohne Bukkit, testbar):
  Anker in der Mitte des Hauptzimmers auf Höhe y = 24, tief im Stein unter dem Haus, alle Zimmer
  in `Raumplan.BEREICH` (33 × 20 × 25 Blöcke). Die Hülle (Boden, Wände, Decke, Fenster mit Ausblick,
  Tür, Lagerfässer, Leitern, Luken) ist geschützt, alles dazwischen frei. Beim Wachsen baut
  `Innenausbau` nur die neue Hülle; was einer neuen Wand im Weg steht, wandert samt Inhalt in die
  Lagerfässer. Unsichtbare Lichtblöcke unter der Decke sorgen für Licht. Die Ausstattung (Tapete,
  Boden, Decke je Zimmer) steht in `staedte.yml`.
- **Tapeten und Böden**: Jedes Muster liegt auf einem eigenen gewachsten Kupferblock
  (`ItemCatalog.TAPETEN_TRAEGER`), dem das Paket über `assets/minecraft/blockstates` ein eigenes
  Modell gibt. Gewachst, damit nichts oxidiert; `HausService` lässt keine Axt das Wachs abschaben
  (`EntityChangeBlockEvent` an der Hülle) und keinen Kupfergolem im Haus entstehen. Das oxidierte
  geschnittene Kupfer bleibt außen vor, weil Dächer es benutzen. Weil das Paket die Blöcke überall
  umbemalt, zeigen auch Vanilla-Welten und Prüfungskammern die Muster. Für Bedrock schreibt das Paket
  die Texturen, und `geyser/pfotenhain_tapeten.json` macht jeden Träger zu einem eigenen Block. Dieses
  Format ist ungeprüft, weil die Geyser-Dokumentation beim Bau nicht erreichbar war.
- **Fassaden**: `Fassade.plan(stufe)` erzeugt einen `Bauplan` (7, 9 oder 11 Blöcke breit plus
  Dachüberstand, ab dem Dachboden zwei Stockwerke). Beim Ausbau rettet `StadtService.fassadeUmbauen`
  Behälterinhalte aus alten Zellen in die Lagerfässer und räumt das Gerüst ab.
- **Ausbau**: Die Bestellung speichert den Spieltag. `HausService` prüft alle zehn Sekunden, ob ein
  Ausbau fällig ist, lädt die Chunks des Hauses mit Plugin-Tickets und baut einen nach dem anderen.
- **Sitzen**: ein unsichtbarer Marker-`ArmorStand` (nicht persistent, PDC `pfotenhain:sitz`) auf der
  Sitzfläche; Absteigen (Schleichen) entfernt ihn im nächsten Tick und setzt den Spieler zurück.
- **Stadtprojekte**: `Bauplatz` prüft nur den Stadtplan (rein, ohne Bukkit, testbar); ob dort in der
  Welt inzwischen etwas steht, prüft `ProjektService` beim Abstecken. Die Lage eines Bauwerks steht
  relativ zur Stadtmitte in `staedte.yml` (Abschnitt `gemeinde`). Alle vier Sekunden schaut der
  Dienst nach fälligen Baustellen, lädt deren Chunks mit Plugin-Tickets und baut. Welche Blöcke zu
  Bauwerken, Tafel und Kasse gehören, rechnet er einmal pro Stadt aus und schützt sie gegen Abbauen,
  Überbauen, Eimer und Kolben. Feuer und Explosionen hält in der Stadtwelt ohnehin `StadtSchutz` ab.
- **Stadtbericht**: Mira zählt aus `ChunkSnapshot`s (acht Chunks pro Tick, damit der Server nicht
  stockt) und rechnet in einem anderen Thread. Ein Stamm zählt als Baum, wenn er auf Erde steht, bei
  2 × 2-Stämmen nur der nordwestliche, und wenn oben echte (nicht gesetzte) Blätter wachsen.
- **Treibgut**: wie die Fossilien flache `ItemDisplay`s (nicht gespeichert) und für Bedrock ein
  falscher Block (vertrockneter Busch). Wo es liegt, steht in `staedte.yml`, damit Mira nachzählen
  kann, was über Nacht liegen geblieben ist.
- **Möbelmodelle**: `tools/pack/moebel.py` baut jedes Möbel aus Quadern in Pixeln (16 je Block, Anker
  unten in der Nordwest-Ecke, Vorderseite bei Drehung 0 nach Süden). Die Stoffe (Holz, Polster,
  Korb, Glas …) sind kleine Pixel-Kacheln, die das Skript selbst malt. Daraus entstehen ein
  Java-Modell am Anker (für die Welt), ein mittiges fürs Inventar, Item-Definitionen (bei Lampen mit
  Aus-Fassung) und für Bedrock je Zelle und Drehung eine Blockgeometrie mit einer Textur pro Möbel.
  Das Skript prüft, dass jedes Teil in seiner Zelle bleibt, Ablagen oben bündig sind, Bilder an der
  Wand anliegen und keine Flächen flackern.
- **Item-Displays drehen das Modell**: Seit Snapshot 23w16a zeichnet der Java-Client das Modell in
  einem `ItemDisplay` um 180° um die Hochachse gedreht, passend zu Rahmen und Köpfen
  ([Minecraft Wiki](https://minecraft.wiki/w/Item_display),
  [MC-261492](https://bugs-legacy.mojang.com/browse/MC-261492)). Wo die Richtung zählt (Möbel, Zug,
  Fische und Insekten), steht deshalb `ItemFactory.wieGezeichnet()` als rechte Drehung in der
  Transformation: Dann liegt ein Modell so in der Welt, wie die Paketwerkzeuge es zeichnen.
  `AnzeigeImClient` (Tests) rechnet wie der Client und prüft das.
- **Fische und Insekten in 3D**: `tools/pack/kreaturen.py` baut aus einem Steckbrief je Art (Körper,
  Farben, Flügel oder Flossen) ein Modell aus Quadern, dazu Fassungen für die Bewegung (Flügel oben und
  unten, Flossen, Schwanzschlag, teils mit animierter Textur), ein Modell für die Hand und
  `kreatur-modelle.json` (Ansicht, Bewegung, Größe, Vorderseite, Länge, Fassungen). `Kreaturmodell`
  liest die Datei, `Kreaturlage` dreht ein Tier frei im Raum oder flach an einen Stamm. Beim Start prüft
  das Plugin, ob das Ressourcenpaket die Modelle hat (`ResourcePackService.ersteFehlende`); sonst
  bleiben die Tiere flache Bilder, die sich zum Betrachter drehen.
- **Insekten**: `Insektenbahn` rechnet die Bewegung rein auf einem `Gelaende` (frei, Boden, Rinde):
  fliegen, landen, sitzen, laufen, springen, fliehen, je nach Bewegungsart. `InsektenService` setzt die
  Tiere an Blüten, Stämme, Wasser, Boden und Licht und schiebt jede Anzeige jeden Tick weiter: die
  Stelle per Teleport mit `setTeleportDuration`, Lage und Größe per Interpolation der Transformation.
- **Tiere auf Bedrock**: Geyser übersetzt keine `ItemDisplay`s. `TierAnzeigen` gibt deshalb jedem Tier
  einen liegenden Gegenstand mit seinem Bild (`dropItem`: ohne Schwerkraft, nicht aufhebbar, nicht
  persistent, nur für Bedrock-Spieler sichtbar, eigene UUID im Stapel gegen Verschmelzen), der
  mitwandert. Gegenstände schickt der Server nur einmal pro Sekunde an die Clients; nach jedem Teleport
  schaltet `setSilent` deshalb einmal um, damit die neue Stelle sofort ankommt.
- **Angeln**: Beim Auswerfen setzt `AngelService` die Wartezeit des Hakens auf eine Million Ticks, so
  beißt in Minecraft selbst nie etwas an. Den Rest steuert eine Runde pro Haken: warten, solange der
  Schwimmer im Wasser treibt; anschwimmen (`Fischweg`, eine quadratische Bézier-Kurve mit Innehalten);
  beißen (der Schwimmer bekommt per `setVelocity` einen Stoß nach unten); drillen (`Drill`, reine
  Rechnung). Wer beim Biss oder im Drill einholt, dessen `PlayerFishEvent` (`REEL_IN`) wird
  abgebrochen: Der Haken bleibt draußen und folgt dem Fisch über seine Geschwindigkeit. Gelandet wird
  von Hand (Gegenstand, Erfahrung, Statistik `FISH_CAUGHT`, Haltbarkeit der Angel), dann zeigt die
  `Fangschau` Sprung und Maßband (ein `TextDisplay`). Liefert Minecraft doch einmal selbst einen Fang
  (`CAUGHT_FISH`), wird er wie früher durch einen Pfotenhain-Fisch ersetzt.
- **Fische im Wasser**: `WasserFische` hält um jede Person ein paar Fische auf offenem Wasser (kein
  fallendes, Wasser ringsum), höchstens 48 auf dem Server, und prüft jeden Weg Punkt für Punkt im
  Wasser. Über `nahe` und `abgeben` holt sich der Angel-Dienst einen von ihnen an den Köder.
- **Möbel auf Java**: pro Möbel ein nicht persistentes `ItemDisplay` mit dem Modell am Ankerblock und
  pro Zelle eine `Interaction` zum Anklicken (PDC `pfotenhain:moebel`: `<Besitzer>/<Nummer>`, bei den
  Klickflächen mit `/<Zelle>` dahinter). In
  festen Zellen stehen Barrieren, in der Lampenzelle ein Lichtblock. Die Entities entstehen beim
  Laden eines Chunks (`EntitiesLoadEvent`) aus der Einrichtung der Stadt und verschwinden beim
  Entladen; die Welt speichert nur Barrieren und Licht. `Belegung` merkt sich für jeden Block, welches
  Möbel dort steht (getrennt nach Teppich- und Raum-Ebene), damit Klicks, Schutz und Aufstellregeln
  nichts in der Welt suchen müssen.
- **Möbel auf Bedrock**: Geyser übersetzt keine `ItemDisplay`s. Bedrock-Spieler (über Floodgate
  erkannt) bekommen deshalb pro Möbelzelle per `sendMultiBlockChange` den Zustand eines Träger-Blocks,
  den es in der Welt so kaum oder gar nicht gibt: zuerst Notenblöcke (Instrument, Note, `powered`,
  512 Zustände), danach kalibrierte Sculk-Sensoren mit Signalstärke 1 bis 15 im Zustand `inactive`
  oder `cooldown` (240 Zustände; in der Welt hat ein Sensor dann immer Stärke 0). Die
  Geyser-Zuordnung `pfotenhain_moebel.json` (`only_override_states: true`) macht daraus eigene
  Bedrock-Blöcke mit der Geometrie dieser Zelle in dieser Drehung, Licht und Kollision. Das sind 580
  von 752 Zuständen für 85 Möbel in vier Drehungen, Lampenzellen doppelt (an und aus). Neue Zustände
  kommen nur hinten an den Vorrat in `moebel.py` (`traeger_vorrat`), damit die Zustände der alten
  Möbel gleich bleiben. Die Blöcke werden geschickt, wenn ein Chunk beim
  Spieler ankommt, nach jeder Änderung und alle zehn Sekunden in der Nähe, falls der Server einen
  Block neu geschickt hat. Die `Interaction`s übersetzt Geyser, darüber klicken Bedrock-Spieler.
- **Lindengasse**: Der `LindengasseGenerator` erzeugt Gelände, Bach, Gasse, Platz, Linden,
  Laternen und Bänke nach dem `LindengasseLayout`, mit demselben Jahreszeiten-Biom wie die Stadtwelt
  (also ohne Spawns). Die Häuser baut der `LindengasseService` danach aus `lindengasse.yml`: Jeder
  Plan wird zur Gasse gedreht, sein Fingerabdruck (Bau-Fassung, Platz, gedrehter Plan, Schilder)
  steht in `lindengasse-stand.yml`, und nur Häuser mit neuem Fingerabdruck werden geräumt und neu
  gebaut, eins nach dem anderen, sobald ihre Chunks geladen sind. Schilder mit den Zeichen `1` bis `5` sind Aushänge, deren Text
  andere Dienste liefern (`aushang(haus, zeichen, text)`); sie werden alle fünf Sekunden in geladenen
  Chunks aufgefrischt. Die Figuren der Gasse haben einen festen Platz aus dem Plan (`@`).
  Ändert sich das `LindengasseLayout` um einen Bauplatz herum, bleibt in älteren Welten stehen, was dort
  gewachsen ist. Für 1.1 räumt `aufraeumen()` das einmal weg (`FRUEHERE_BAEUME`, `FRUEHERE_LINDE`,
  Merker `aufgeraeumt` in `lindengasse-stand.yml`). Pflanzen ohne Halt und Zäune ohne Verbindung aus
  1.1.0 bringt `Halt` einmal in Ordnung (Merker `gelaende`).
  Bauplätze mit `unten` liegen unter der Erde (der Sternenkeller 24 Blöcke unter dem Eingang): Sie
  zählen nicht als Bauplatz der Gasse, und beim Räumen bleibt das Erdreich darüber, wie es ist.
- **Boden**: Was eine Pflanze trägt, steht in `stadt/Halt`, ob etwas Erde ist, sagt `Halt.erde`. `Tag.DIRT`
  ist dafür tabu (`HaltTest` sucht danach): In 26.3 gehören nur noch Erde, grobe Erde und Wurzelerde dazu,
  Grasblöcke nicht mehr.
- **Sternenkeller**: Die Türen von Eingang und Keller bringen hinein und hinaus (`Gassenplan.vorn`
  und `tuer`), offen nur zu den `Clubzeiten`; zum Schluss kommen alle wieder nach oben, außer im
  Baumodus. Lux ist eine Figur aus `npcs.yml`, die nur da ist, solange offen ist. Der Takt kommt aus
  `MusicDirector.takt(p)`: wann das Stück bei dieser Person begonnen hat und seine Taktanfänge aus
  dem Klang-Manifest. Daraus rechnet `Discolicht` Schläge und Muster, und der `ClubService` schickt
  jeder Person ihre eigene Tanzfläche per `sendMultiBlockChange` (in der Welt bleibt schwarzes Glas).
  Die Discokugel ist ein `ItemDisplay` mit dem Modell `pfotenhain:club/discokugel`, nicht persistent,
  hell und langsam drehend; auf Bedrock fehlt sie. Die Lichtreflexe sind Partikel, die jede Person
  im eigenen Takt sieht; Lux und die Noten über den Plattenspielern gehen im Takt des ersten Gasts.
- **Naturtage**: Der `NaturtagService` hängt sich wie die Wolkeninsel an `Fang.danach`, deshalb zählt
  jeder Fang aus Angeln und Insektenfang, egal wo. Teilnahme, Rangliste, die letzte Auswertung und
  offene Briefe stehen in `plugins/Pfotenhain/naturtage.yml`. Tamsin an der Siegertafel ist eine
  Zweitbesetzung der Figur (`naturtag/tamsin`) wie Greta auf der Insel; im Museum fehlt sie am
  Naturtag.
- **Wolkeninsel**: `Inselplan` berechnet jede der 32 Inseln allein aus ihrem Platz (eigenes Rauschen,
  ohne Server): Form, Säulen, Gestein, Bewuchs, Gebautes (Ballon, Steg, Pfad, Laternen, Blütenbaum,
  Palmen, Bambus) und die Stellen für Federn, Greta und die Ankunft. Der `WolkeninselGenerator`
  setzt daraus die Chunks, darunter das Wolkenmeer. Weil niemand dort etwas verändert, bleibt jede
  Insel gleich und wird wiederverwendet; ändert sich der Plan, verlegt `Inselplan.FASSUNG` die Reihe,
  und alle Inseln entstehen neu. Der `WolkeninselService` verwaltet den Abflug, die Ausflüge (einer
  pro Insel), Greta auf der Insel (eine Zweitbesetzung der Figur aus dem `NpcService`), die Federn
  (nicht persistente, leuchtende Items, die man nicht aufhebt; gesammelt wird über die Nähe), die
  Boss-Leiste und das Einfangen. Fische und Insekten zählen über einen Haken in `Fang` (`danach`). Auf
  der Insel wählt die `DialogEngine` die Begrüßung über einen Ort-Anbieter, und das Wetter ist dort
  für Tiere und Musik immer klar. Das Inselbiom im Datenpaket hat keinen Niederschlag und türkises
  Wasser.
- **Schatzkarten und Porträts**: echte Minecraft-Karten (`MapView`) ohne Weltdarstellung, gesperrt
  und mit eigenem `MapRenderer`: die Zeichnung der Stadt (`KartenBild`, nur neu gemalt, wenn das
  Kreuz wandert oder der Schatz gehoben ist) und bei
  Schatzkarten ein Pfeil für die eigene Position. Welche Karten-ID was zeigt, steht in
  `schatzkarten.yml` bzw. `portraets.yml`; beim Start bekommen alle Karten ihre Renderer zurück, auch
  die in Bilderrahmen. Die Porträts sind fertige Bilder aus `portraets/<id>.png`
  (`tools/pack/portraets.py` malt sie aus den Skins der Nachbarn).
- **Accessoires**: auf Java ein Gegenstand mit der Komponente `equippable` (Kopf) und einem
  Item-Modell, das je nach Anzeige wechselt (auf dem Kopf ein 3D-Modell, sonst ein mittiges fürs
  Inventar). Auf Bedrock ein Attachable mit eigener Geometrie und Animation; die Geyser-Zuordnung
  setzt `minecraft:equippable`.
- **Café**: Getränke haben die Komponente `consumable` (Trinken, 1,6 Sekunden, ohne Sättigung).
  Beim Trinken (`PlayerItemConsumeEvent`) merkt sich der `CafeService` Getränk und Ablaufzeit im
  Spielstand; andere Dienste fragen `wirkt(Spieler, Wirkung)` ab. Laufen, Springen und Sehen im
  Dunkeln sind Minecraft-Effekte, als `ambient` markiert, damit der Dienst nur seine eigenen
  wegnimmt. Die Restzeit zeigt eine Boss-Leiste, jede Sekunde aufgefrischt.
- **Laternen**: Die Laterne ist ein Gegenstand mit dem Item-Modell `pfotenhain:laterne/<farbe>`;
  ihre Quader haben `light_emission: 15` und leuchten so auch im Dunkeln. Der Laternenstab nimmt mit
  `minecraft:select` auf `display_context` im Inventar und im Rahmen das flache Bild. Die Farbe einer
  Figur kommt aus einer gemischten Prüfsumme ihrer ID (`Laternen.farbe`). Das Licht drumherum ist
  nur ausgeliehen: `Laternenschein` schickt alle fünf Ticks jedem Spieler in 48 Blöcken einen
  Lichtblock (Stufe 13) auf Augenhöhe des Trägers (sonst an den Füßen), nur wo Luft ist, und gibt
  den echten Block zurück, sobald die Laterne weiterzieht. Die Welt selbst ändert sich nicht, und
  beim Abschalten bekommt jeder die echten Blöcke zurück. Bedrock zeigt die Laterne flach.
