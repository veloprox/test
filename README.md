# Pfotenhain

Ein gemütliches Stadt- und Lebens-Spiel mit Furry-Figuren als Minecraft-Server-Plugin.
Es läuft auf Paper 26.3 (bereit für 26.4) und unterstützt Java- und Bedrock-Spieler (Bedrock über Geyser).
Alle Figuren, Texte, Musikstücke und Grafiken sind eigene Werke.

- Gesamtplan: [docs/PLAN.md](docs/PLAN.md)
- Eigene Stadt, Nachbarn, Läden und Museum: [docs/STADT.md](docs/STADT.md)
- Dialoge und Figuren selbst schreiben: [docs/DIALOGE.md](docs/DIALOGE.md)
- Soundtrack: [docs/MUSIK.md](docs/MUSIK.md)
- Entwicklung, Build und Tests: [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md)

## Was schon drin ist

### Version 0.3: Nachbarn ziehen ein

| Bereich | Was es kann |
|---|---|
| **Nachbarn** | Zwölf eigene Furry-Nachbarn mit sechs Charakteren: gemütlich, sportlich, grummelig, schick, fröhlich und fürsorglich. Drei ziehen gleich bei der Gründung ein, danach alle paar Tage jemand Neues, bis die fünf oder sechs Grundstücke belegt sind. |
| **Häuschen** | Jeder Nachbar bekommt ein eigenes Häuschen auf einem eingezäunten Grundstück: mit Dach- und Wandfarbe, Bett, Teppich, Lieblingsblock und Namensschild. |
| **Tagesablauf** | Die Nachbarn spazieren auf echten Wegen durch die Stadt (über Brücken und Rampen, um alles herum, was du gebaut hast), besuchen Platz, Ufer, Strand, Bahnsteig, einander und dich. Bei Regen bleiben manche lieber daheim, nachts schlafen alle. Ab und zu denken sie laut nach. |
| **Gespräche** | Über 200 Dialoge: Begrüßungen je nach Tageszeit, Jahreszeit und Wetter, Plaudereien, Kennenlernen, Gute-Nacht-Sätze. Jeder Charakter klingt anders. |
| **Geschenke und Wünsche** | Einmal am Tag ein Geschenk: Jeder Charakter mag anderes. Manchmal wünscht sich jemand einen Fisch, ein Insekt, eine Blume oder etwas zu essen und zahlt dafür Eicheln. |
| **Freundschaft** | Fünf Stufen von „Fremde“ bis „beste Freunde“. Bei jeder neuen Stufe gibt es ein Dankeschön. `/pfote bewohner` zeigt die Herzen. |

Die Nachbarn:

| | Nachbar | Charakter |
|---|---|---|
| ![](docs/bilder/broesel.png) | **Brösel**, Bär | gemütlich, mag Essen und Fisch |
| ![](docs/bilder/bommel.png) | **Bommel**, Meerschweinchen | gemütlich, immer am Knuspern |
| ![](docs/bilder/flitz.png) | **Flitz**, Hase | sportlich, trägt die Nummer 7 |
| ![](docs/bilder/kora.png) | **Kora**, Känguru | sportlich, läuft am liebsten am Strand |
| ![](docs/bilder/knorz.png) | **Knorz**, Nashorn | grummelig, liest viel und gibt es nicht zu |
| ![](docs/bilder/hedda.png) | **Hedda**, Igel | grummelig, mit Stacheln und Strickjacke |
| ![](docs/bilder/viola.png) | **Viola**, Katze | schick, mit Perlenkette |
| ![](docs/bilder/odette.png) | **Odette**, Pudeldame | schick, sagt gern „voilà“ |
| ![](docs/bilder/funkel.png) | **Funkel**, Eichhörnchen | fröhlich, mit riesigem Buschschwanz |
| ![](docs/bilder/wuschel.png) | **Wuschel**, Alpaka | fröhlich, im Regenbogen-Poncho |
| ![](docs/bilder/mathilda.png) | **Mathilda**, Schaf | fürsorglich, strickt für alle |
| ![](docs/bilder/linus.png) | **Linus**, Otter | fürsorglich, mit rotem Halstuch |

### Version 0.2: Die eigene Stadt

![Drei zufällige Städte mit den Grundstücken der Nachbarn (orange)](docs/bilder/staedte.png)

| Bereich | Was es kann |
|---|---|
| **Eigene Stadt** | Jeder bekommt seine eigene Stadt mit Wald, Anhöhe, Quelle, Fluss mit zwei Wasserfällen und Brücken, Teichen, Dorfplatz, Strand und Meer. Jede sieht anders aus. Dazu ein Häuschen (zufällige Dach- und Wandfarben) und ein Bahnhof. Beim Betreten des Servers wacht man zu Hause auf. |
| **Reisen und Besuche** | Die Glocke am Bahnhof öffnet den Fahrplan: nach Hause, ins Dorf oder zu Freunden. Jeder bestimmt selbst, wer bauen darf (Freunde) und wer zu Besuch kommen darf (Stadttor). |
| **Sammeln** | 25 Fische, 26 Insekten und 10 Fossilien, je nach Monat, Uhrzeit, Wetter und Ort. Angeln im Fluss, im Teich und im Meer, Insekten mit dem Kescher fangen, jeden Tag neue Erdhügel zum Ausgraben. Mit Sammelbuch und Größenrekorden. |
| **Eicheln und Läden** | Eigene Währung. Kiko kauft alles an, was man fängt und findet, und verkauft Werkzeug und Möbel. Juniper hat Blumen und Setzlinge. Die Angebote wechseln täglich. |
| **Museum** | Dr. Tamsin bestimmt Fossilien und nimmt Spenden an. Jede Art wird einmal ausgestellt, mit dem Namen der Person, die sie gespendet hat. |
| **Gemütlich** | Kein Hunger, kein Schaden, keine Monster in den Städten. Ein Umzugsgeschenk zum Start. |
| **Bedrock** | Eigene Gegenstandsbilder über Geyser, alle Menüs als Truhen-Fenster. |

### Version 0.1: Atmosphäre und Figuren

| Bereich | Was es kann |
|---|---|
| **Echtzeit** | Die Spielzeit folgt der echten Uhr. Jeder Spieler kann seine eigene Zeitzone setzen. Der neue Tag beginnt um 5 Uhr. |
| **Jahreszeiten** | Frühling, Sommer, Herbst und Winter, dazu die Kirschblüte vom 1. bis 10. April. Auf Wunsch für die Südhalbkugel gespiegelt. Im Stadtbereich färben sich Gras, Laub, Wasser und Himmel passend (Datapack-Biome), und im Winter fällt Schnee statt Regen. Dort spawnen außerdem keine Monster (und auch keine wilden Tiere). |
| **Wetter** | Deterministische Vorhersage: Alle Spieler sehen dasselbe Wetter. Im Winter schneit es. |
| **Cozy-Musik** | 24 eigene Stundenstücke von „Mitternachtstee“ bis „Gute Nacht, Pfotenhain“, eine Glocke zur vollen Stunde, ruhige Nachtmusik sowie Stücke für Regen und Schnee, für Orte (Laden, Museum, Rathaus, Lagerfeuer …) und für die Ankunft. Zusammen 35 Stücke, gut 62 Minuten. Die Vanilla-Musik ist stumm geschaltet. |
| **Ambiente** | Vögel am Morgen und am Tag, Abendstimmung, Grillen in der Nacht, Regen, Wind, Meer und Fluss (erkennt Wasser in der Nähe), Kaminknistern an Orten. |
| **Dialoge** | Eigene Dialogbox in der Actionbar: Holzrahmen, Namensschild, Schreibmaschinen-Text, Brabbelstimmen in fünf Stimmlagen und Antwortauswahl. Auf Bedrock erscheinen die Dialoge als Formulare. |
| **Figuren** | 13 Figuren mit eigenen Skins und über 150 Dialogen. Jede Figur begrüßt passend zu Tageszeit, Jahreszeit, Wetter und Wochentag. Rowan spielt samstagabends am Lagerfeuer. |
| **Ressourcenpaket** | Wird vom eingebauten Webserver ausgeliefert. Es enthält eine eigene Schrift mit Icons, eine aufgeräumte HUD-Anzeige (ohne Herzen, Hunger und Rüstung) und alle Klänge. |

Die Figuren:

| | Figur | Rolle |
|---|---|---|
| ![](docs/bilder/mira.png) | **Mira**, Fennek-Füchsin | Rathaus und Begrüßung neuer Spieler, verliert ständig Akten |
| ![](docs/bilder/kiko.png) | **Kiko**, Roter Panda | Laden: kauft an und verkauft (zusammen mit seiner Schwester) |
| ![](docs/bilder/momo.png) | **Momo**, Roter Panda | Sortiert die Regale nach Farben |
| ![](docs/bilder/otto.png) | **Otto**, Krähe | Post, sammelt alles, was glänzt |
| ![](docs/bilder/rowan.png) | **Rowan**, Hirsch | Barde am Lagerfeuer |
| ![](docs/bilder/juniper.png) | **Juniper**, Schildkrötenfrosch | Gärtnerei mit Blumen und Setzlingen, spricht sehr langsam |
| ![](docs/bilder/bruno.png) | **Bruno**, Dachs | Handwerker, Bau |
| ![](docs/bilder/tamsin.png) | **Dr. Tamsin**, Gürteltier | Museum: bestimmt Fossilien, nimmt Spenden an, hat Angst vor Käfern |
| ![](docs/bilder/sasha.png) | **Sasha**, Schneeleopardin | Mode und Muster |
| ![](docs/bilder/penny.png) | **Penny**, Hamster | Bank, hortet Sonnenblumenkerne |
| ![](docs/bilder/wilma.png) | **Wilma**, Honigdachs | Honighandel am Sonntag |
| ![](docs/bilder/greta.png) | **Greta**, Gans | Heißluftballon zur Wolkeninsel |
| ![](docs/bilder/zara.png) | **Zara**, Hyäne | Reisende Händlerin für „fast echte“ Schätze |

Häuser zum Einrichten und Ausbauen, Post und die Wolkeninsel folgen in den nächsten Phasen
(siehe [docs/PLAN.md](docs/PLAN.md)).

## Installation auf dem Server

1. **Paper 26.3** mit Java 25 installieren.
2. Die Datei `Pfotenhain-<version>.jar` nach `plugins/` legen und den Server einmal starten.
   Dabei entsteht `plugins/Pfotenhain/` mit `config.yml`, `npcs.yml` und `dialoge/`.
3. **Ressourcenpaket**: `Pfotenhain-Java.zip` nach `plugins/Pfotenhain/` kopieren.
   - In `config.yml` unter `ressourcenpaket.webserver.oeffentliche-adresse` eintragen, wie
     Spieler den Server erreichen, z. B. `http://mein-server.de:8163`. Den Port 8163 in der
     Firewall öffnen.
   - Alternativ das Paket selbst hochladen (z. B. auf ein CDN) und unter `ressourcenpaket.url`
     eintragen.
4. **Bedrock (optional)**: Geyser installieren und `Pfotenhain-Bedrock.mcpack` nach
   `plugins/Geyser-Spigot/packs/` legen. Mit **Floodgate** erscheinen die Dialoge als Formulare;
   ohne Floodgate gibt es eine Textfassung im Chat. Die Zuordnung der Gegenstandsbilder kopiert
   das Plugin selbst nach `custom_mappings/`; danach den Server einmal neu starten.
5. Im Spiel an die gewünschten Stellen gehen und die Figuren setzen:
   `/pfote npc setzen mira`, `/pfote npc setzen kiko` … (`/pfote npc liste` zeigt alle).
6. Orte mit eigener Musik anlegen, z. B. ein Lagerfeuer mit 12 Blöcken Radius:
   `/pfote ort setzen lagerfeuer 12 lagerfeuer`. Uhrzeit, Wochentag und Ambiente stellst du
   danach in `config.yml` ein und lädst mit `/pfote neuladen` neu.
7. Jahreszeiten-Farben für die Stadt einschalten, z. B. 200 Blöcke um die Mitte:
   `/pfote jahreszeiten bereich 200`. Dabei werden die Biome in diesem Bereich **dauerhaft**
   ersetzt. Nimm deshalb nur den Stadtbereich und nicht eine ganze Survival-Welt.
8. Für die eigenen Städte: das Dorf mit `/pfote dorf setzen` festlegen und die Museumswände
   einrichten. Die Stadtwelt legt das Plugin selbst an; sie darf nicht von Multiverse geladen
   werden. Details: [docs/STADT.md](docs/STADT.md).

Neue Spieler werden beim ersten Betreten automatisch von Mira begrüßt. Sie bietet ihnen auch gleich
eine eigene Stadt an.

## Befehle

| Befehl | Wer | Was |
|---|---|---|
| `/pfote zeit` | alle | Uhrzeit, Wochentag, Jahreszeit, Wetter und nächste Wetteränderung |
| `/pfote musik` · `an` · `aus` | alle | Zeigt, was gerade läuft; Musik an- oder ausschalten |
| `/pfote ambiente an` · `aus` | alle | Umgebungsgeräusche an- oder ausschalten |
| `/pfote zeitzone <Zone>` · `zuruecksetzen` | alle | Eigene Zeitzone, z. B. `Europe/Vienna` |
| `/pfote pack` | alle | Ressourcenpaket erneut senden |
| `/pfote stadt` · `gruenden` | alle | Infos zur eigenen Stadt; Stadt gründen |
| `/pfote stadt name <Name>` | alle | Stadt umbenennen |
| `/pfote stadt freund <Spieler>` | alle | Freund eintragen oder austragen (darf bauen und immer besuchen) |
| `/pfote stadt tor offen` · `freunde` · `zu` | alle | Wer zu Besuch kommen darf |
| `/pfote heim` · `/pfote dorf` · `/pfote besuchen <Name>` | alle | Reisen |
| `/pfote geldbeutel` · `/pfote sammlung` | alle | Eicheln; Sammelbuch mit Fischen, Insekten und Fossilien |
| `/pfote bewohner` | alle | Die Nachbarn der Stadt, in der du stehst (sonst deiner), mit euren Freundschaftsherzen |
| `/pfote musik liste` · `spiele <stück>` · `auto` | Admin | Stücke anhören, zurück zur Automatik |
| `/pfote dialog <id>` | Admin | Dialog zum Testen starten |
| `/pfote npc liste` · `setzen <id>` | Admin | Figuren anzeigen und platzieren |
| `/pfote ort setzen <id> <radius> <musik>` | Admin | Ort mit eigener Musik anlegen |
| `/pfote jahreszeiten` · `bereich <radius>` | Admin | Stand der Jahreszeiten-Farben; Bereich um dich herum festlegen |
| `/pfote dorf setzen` · `museum wand <art>` | Admin | Dorf festlegen; Ausstellungswand fürs Museum einrichten |
| `/pfote bewohner liste` · `einziehen [id]` · `ausziehen <id>` | Admin | Alle Nachbarn; jemanden (bestimmten) in die Stadt ziehen lassen, in der du stehst; ausziehen lassen (das Häuschen wird abgerissen) |
| `/pfote eicheln <Spieler> <Anzahl>` · `item <id>` · `laden <id>` · `verkaufen` | Admin | Zum Testen: Eicheln, Gegenstände, Läden |
| `/pfote neuladen` | Admin | Konfiguration, Figuren und Dialoge neu laden |

Die Kurzform `/pf` funktioniert auch. Admin heißt: Berechtigung `pfotenhain.admin` (standardmäßig OPs).

**Steuerung im Gespräch (Java):** Rechtsklick auf eine Figur oder einen Nachbarn startet das Gespräch.
Ein Geschenk hältst du dabei einfach in der Hand.
Leertaste, Linksklick oder Schleichen blättern weiter. W/S, das Mausrad oder die Tasten 1–4
wählen eine Antwort.

## Selbst bauen

```bash
./gradlew build
```

```bash
python -m tools.pack.build
```

Der erste Befehl baut das Plugin nach `plugin/build/libs/` und führt die Tests aus. Der zweite baut
die Pakete nach `dist/`. Musik neu komponieren und alle Details: siehe
[docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md).

## Bekannte Grenzen

- Die Figuren-Skins kommen aus dem Java-Ressourcenpaket. Bedrock-Spieler sehen die Figuren
  deshalb mit Standard-Skin.
- Geyser übersetzt eigene Klänge nach Namen. Das Bedrock-Paket enthält jeden Klang daher unter
  zwei Namen; im echten Zusammenspiel ist das noch nicht getestet.
- Ein Test mit echtem Server und Client steht noch aus. Automatisch geprüft sind Logik, Dialoginhalte,
  Dialogbox, Stadtgenerator, Wege der Nachbarn, Freundschaft, Geschenke, Läden und Gegenstände (96 Tests).
- Die Freundschaft gilt pro Nachbar, nicht pro Stadt: Wohnt Brösel auch bei einer Freundin, kennt er
  dich dort schon.
- Wer eine Stadt hat, kann sie noch nicht abgeben oder umziehen. Admins können eine Stadt bisher nur
  in `plugins/Pfotenhain/staedte.yml` löschen (bei gestopptem Server).

## Quellen und Lizenzen

- Schrift der Dialogbox: gerendert aus **Varela Round** (SIL Open Font License 1.1,
  `tools/pack/vendor/OFL-VarelaRound.txt`).
- Instrumentenklänge der Musik: **MuseScore_General** SoundFont (MIT, Teile gemeinfrei/CC0).
- Alles andere (Kompositionen, Klänge, Stimmen, Icons, Skins, Texte) ist für dieses Projekt
  entstanden. Die Hinweise liegen auch in beiden Paketen unter `LIZENZEN/`.
