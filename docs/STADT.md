# Eigene Stadt, Nachbarn, Läden und Museum (Version 0.2 und 0.3)

Mit Version 0.2 wird Pfotenhain zum Spiel: Jeder bekommt seine eigene kleine Stadt, sammelt Fische,
Insekten und Fossilien, verdient damit Eicheln und füllt gemeinsam mit den anderen das Museum.
Mit Version 0.3 ziehen Nachbarn ein, die in der Stadt leben, plaudern, sich über Geschenke freuen
und mit der Zeit gute Freunde werden.

![Drei Städte aus verschiedenen Seeds](bilder/staedte.png)

*Drei zufällige Städte (Kartenvorschau aus den Tests): Wald ringsum, oben die Anhöhe mit Quelle und
Bahnhof, ein Fluss mit zwei Wasserfällen und Brücken, Teiche, der Dorfplatz mit dem großen Baum,
das eigene Haus (rot), die eingezäunten Grundstücke der Nachbarn (orange), Strand und Meer. Die
weiße Linie ist die Stadtgrenze.*

## So spielt sich das

1. **Ankommen.** Beim ersten Besuch begrüßt dich Mira im Dorf. Am Ende fragt sie, ob sie dich für eine
   eigene Stadt eintragen soll. Später geht das über „Meine eigene Stadt“ im Rathaus oder mit
   `/pfote stadt gruenden`.
2. **Umziehen.** Der Zug bringt dich in deine neue Stadt. Mira ist heimlich mitgefahren und zeigt dir
   alles. In der Truhe in deinem Haus liegt ein Umzugsgeschenk: Angel, Netz, Schaufel und etwas Brot.
   Dazu kommen 1.000 Eicheln Startgeld. Beides lässt sich in der `config.yml` einstellen.
3. **Sammeln.**
   - **Angeln** mit der Angel in Fluss, Teich oder Meer. Was anbeißt, hängt vom Gewässer, vom Monat,
     von der Uhrzeit und vom Wetter ab. Manchmal hängt auch nur ein alter Stiefel am Haken.
   - **Insekten** krabbeln und flattern in deiner Nähe herum, an Blumen, Bäumen, am Wasser und nachts
     an Laternen. Mit dem Netz in der Hand fängst du sie per Links- oder Rechtsklick. Wer rennt,
     verscheucht sie!
   - **Fossilien** liegen jeden Tag an anderen Stellen in deiner Stadt unter kleinen Erdhügeln.
     Ausgraben kannst du sie mit der Schaufel (Rechts- oder Linksklick).
4. **Verkaufen und einkaufen.** Kiko kauft dir Fische, Insekten, Fossilien, Obst und mehr ab. Bei ihm
   gibt es Werkzeug, Laternen, Möbel und Kleinkram, bei Juniper Setzlinge, Blumen und Samen. Netz,
   Angel und Schaufel sind immer im Angebot, der Rest wechselt jeden Tag.
5. **Das Museum füllen.** Dr. Tamsin bestimmt deine Fossilien und nimmt Spenden an. Jede Art wird
   einmal ausgestellt, mit dem Namen der Person, die sie gespendet hat. Das Museum gehört allen auf
   dem Server.
6. **Nachbarn kennenlernen.** Drei Nachbarn ziehen gleich mit dir ein, danach alle paar Tage noch
   jemand. Sprich jeden Tag mit ihnen, mach ihnen ein Geschenk und erfülle ihre kleinen Wünsche.

Dein Sammelbuch öffnest du mit `/pfote sammlung`, deinen Geldbeutel mit `/pfote geldbeutel`.

## Die eigene Stadt

Alle Städte liegen nebeneinander in der Welt `pfotenhain_staedte`, jede in einem eigenen Feld von
1024 × 1024 Blöcken. Die ersten Städte liegen in der Mitte, neue kommen spiralförmig außen dazu.
Spielbar ist der innere Bereich von 176 × 176 Blöcken. Jede Stadt sieht anders aus, denn die
Landschaft entsteht aus einem eigenen Seed.

- **Zu Hause aufwachen:** Wer eine Stadt hat, wacht beim Betreten des Servers vor seiner Haustür auf
  (abschaltbar mit `staedte.heim-beim-beitreten`).
- **Reisen:** Am Bahnhof jeder Stadt hängt eine Glocke. Läuten öffnet den Fahrplan: nach Hause, ins
  Dorf oder zu jeder Stadt, die du besuchen darfst. Dazu kommen die Befehle `/pfote heim`,
  `/pfote dorf` und `/pfote besuchen <Name>`.
- **Freunde und Gäste:** Bauen, graben und Truhen öffnen dürfen nur du und deine Freunde
  (`/pfote stadt freund <Spieler>` trägt sie ein oder aus). Mit `/pfote stadt tor offen|freunde|zu`
  bestimmst du, wer zu Besuch kommen darf. Gäste können sich umsehen, angeln, Insekten fangen,
  Türen öffnen und die Bahnhofsglocke läuten. Graben und bauen dürfen nur die Bewohner.
- **Name:** Die Stadt heißt zuerst nach dir (aus „Fuchs_42“ wird „Fuchshain“). Umbenennen geht mit
  `/pfote stadt name <Name>` (3 bis 20 Buchstaben, Leerzeichen und Bindestriche).
- **Gemütlich:** In den Pfotenhain-Welten gibt es keinen Hunger und keinen Schaden, und in den Städten
  spawnen keine Monster. Wer zu weit hinausschwimmt oder ins Leere fällt, landet sanft am Bahnhof.
- **Jahreszeiten:** Die ganze Stadtwelt färbt sich mit den Jahreszeiten, vom Kirschblüten-Rosa im
  April bis zum Schnee im Winter.

## Nachbarn (Version 0.3)

In jeder Stadt gibt es fünf oder sechs eingezäunte Grundstücke mit Laternen an den Ecken. Dort ziehen
die Nachbarn ein. Zwölf gibt es, je zwei pro Charakter:

| Charakter | Nachbarn | wach | mag | Lieblingsorte |
|---|---|---|---|---|
| gemütlich | Brösel (Bär), Bommel (Meerschweinchen) | 9 bis 23 Uhr | Essen, Fisch, Pflanzen | Ufer, Wiese, zu Hause |
| sportlich | Flitz (Hase), Kora (Känguru) | 6 bis 22 Uhr | Werkzeug, Fisch, Insekten, Essen | Strand, Wiese |
| grummelig | Knorz (Nashorn), Hedda (Igel) | 8 bis 2 Uhr | Fossilien, Werkzeug, Baumaterial | zu Hause, Ufer |
| schick | Viola (Katze), Odette (Pudeldame) | 9 bis 24 Uhr | Schmuck, Stoff, Blumen, Musik | Dorfplatz, bei den Nachbarn |
| fröhlich | Funkel (Eichhörnchen), Wuschel (Alpaka) | 7 bis 22 Uhr | Musik, Blumen, Insekten, Essen | Dorfplatz, Wiese, bei den Nachbarn |
| fürsorglich | Mathilda (Schaf), Linus (Otter) | 6 bis 22 Uhr | Blumen, Pflanzen, Essen, Stoff | Wiese, bei den Nachbarn, bei dir |

- **Einzug:** Bei der Gründung ziehen drei Nachbarn ein, danach kommt alle zwei Tage jemand dazu
  (nur wenn du in deiner Stadt bist), bis alle Grundstücke belegt sind. Es wird möglichst jeder
  Charakter nur einmal gewählt. Jeder bekommt ein Häuschen in seinen Lieblingsfarben, mit Bett,
  Teppich, Lieblingsblock (Fass, Zielscheibe, Lesepult, Amethyst, Plattenspieler oder Webstuhl) und
  einem Namensschild an der Tür. Städte, die vor Version 0.3 gegründet wurden, bekommen ihre ersten
  Nachbarn beim nächsten Besuch.
- **Tagesablauf:** Tagsüber spazieren die Nachbarn zu ihren Lieblingsorten: Dorfplatz, Ufer, Strand,
  Wiese, Bahnsteig, zu anderen Nachbarn oder vor dein Haus. Sie gehen auf richtigen Wegen, über
  Brücken und Rampen, und laufen um alles herum, was du gebaut hast. Wer mag, macht zwischendurch
  eine Pause zu Hause. Bei Regen bleiben Gemütliche und Schicke gern daheim, und nachts schlafen alle
  in ihren Häuschen („Zzz …“). Ab und zu steht ein Gedanke unter ihrem Namen.
- **Reden:** Rechtsklick startet ein Gespräch. Die Begrüßung passt zu Tageszeit, Jahreszeit und
  Wetter. Danach kannst du plaudern, ein Geschenk machen oder nach einem Wunsch fragen. Wer schläft,
  murmelt nur im Traum.
- **Geschenke:** Halte etwas in der Hand und wähle „Ich hab ein Geschenk!“. Einmal am Tag pro Nachbar.
  Wie sehr sich jemand freut, hängt vom Charakter ab (Lieblingsarten, Abneigungen) und vom Wert:
  Diamanten, goldene Äpfel und seltene Fische kommen fast immer gut an, Müll eher nicht.
- **Wünsche:** Einmal am Tag kannst du fragen, ob jemand einen Wunsch hat: einen Fisch oder ein
  Insekt, das es gerade gibt, eine Blume oder etwas zu essen. Bringst du es noch am selben Tag
  vorbei, gibt es Eicheln (anderthalbmal so viel, wie Kiko dafür zahlt) und Freundschaftspunkte.
- **Freundschaft:** Fürs erste Gespräch des Tages gibt es einen Punkt, für Geschenke bis zu drei und
  für erfüllte Wünsche drei. Die Stufen heißen Fremde, Bekannte (10), Freunde (30), gute Freunde (60)
  und beste Freunde (100). Bei jeder neuen Stufe bedankt sich der Nachbar mit einem Geschenk und
  Eicheln. `/pfote bewohner` zeigt alle Nachbarn mit euren Herzen.
- **Grundstücke:** Auf den Grundstücken der Nachbarn baut niemand, auch du nicht. Türen gehen auf,
  du darfst also gern zu Besuch kommen.

Die Freundschaft gehört zum Nachbarn, nicht zur Stadt: Wohnt Brösel auch bei einer Freundin, kennt er
dich dort schon. Eine Stadt „lebt“ nur, solange jemand darin ist. Die Figuren werden nicht in der Welt
gespeichert, sondern beim Betreten neu aufgestellt.

## Für Admins

### Einrichten

1. Plugin installieren wie im [README](../README.md) beschrieben. Die Stadtwelt legt das Plugin beim
   ersten Start selbst an. **Diese Welt nicht mit Multiverse oder ähnlichen Plugins laden**, sonst
   fehlt ihr der Stadtgenerator und neue Chunks entstehen falsch.
2. Das **Dorf** festlegen, also den Ort mit Rathaus, Laden und Museum: Dort hinstellen und
   `/pfote dorf setzen` eingeben. Ohne diesen Schritt gilt der Spawn der Hauptwelt. Eine Glocke in
   der Nähe (bis 8 Blöcke) öffnet beim Läuten den Fahrplan.
3. Die Figuren im Dorf aufstellen: `/pfote npc setzen kiko`, `… juniper`, `… tamsin` und so weiter.
4. Die **Museumswände** einrichten: Vor die Wand stellen, an der die Ausstellung beginnen soll
   (unten links), und `/pfote museum wand fische` eingeben, ebenso `insekten` und `fossilien`.
   Die Stücke hängen in Reihen zu 8, die Reihen stapeln sich nach oben. Für 26 Insekten braucht
   die Wand also etwa 11 Blöcke Breite und 6 Blöcke Höhe. Noch fehlende Stücke erscheinen als
   Fragezeichen.

### Einstellungen (`config.yml`)

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `staedte.aktiv` | `true` | Eigene Städte an oder aus |
| `staedte.heim-beim-beitreten` | `true` | Beim Betreten zu Hause aufwachen |
| `staedte.tor` | `freunde` | Wer neue Städte besuchen darf: `offen`, `freunde`, `zu` |
| `staedte.fossilien-pro-tag` | `4` | Erdhügel pro Stadt und Tag (0 bis 8) |
| `staedte.vorlage-versatz` | `0` | Höhenversatz für ein eigenes Haus (siehe unten) |
| `staedte.umzugsgeschenk` | Angel, Netz, Schaufel, 8 Brot, 1.000 Eicheln | Inhalt der Truhe im neuen Haus und Startgeld |
| `staedte.dorf` | Spawn | Wird von `/pfote dorf setzen` geschrieben |
| `bewohner.aktiv` | `true` | Nachbarn an oder aus |
| `bewohner.start` | `3` | So viele ziehen gleich bei der Gründung ein |
| `bewohner.einzug-alle-tage` | `2` | Danach alle so viele Tage jemand Neues (1 = täglich, 0 = alle sofort) |
| `bewohner.hoechstens` | `6` | Höchstens so viele Nachbarn pro Stadt (0 bis 6) |
| `gemuetlich.kein-hunger` | `true` | Kein Hunger in den Pfotenhain-Welten |
| `gemuetlich.kein-schaden` | `true` | Kein Schaden (außer durch die Leere) |

**Eigenes Haus:** Wer ein anderes Starthaus möchte, baut es im Spiel, speichert es mit einem
Strukturblock und legt die Datei als `plugins/Pfotenhain/vorlagen/haus.nbt` ab (höchstens
13 × 13 Blöcke, Tür nach Süden). Es wird beim Gründen mittig auf das Grundstück gesetzt. Hat die
Vorlage ein Fundament unter dem Boden, verschiebt `vorlage-versatz: -1` sie um einen Block nach
unten. Die erste Truhe im Haus bekommt das Umzugsgeschenk.

### Nachbarn (`bewohner.yml`)

Die Datei hat zwei Teile. Unter `charaktere` steht, wie jemand tickt: Wachzeiten (auch über
Mitternacht, z. B. `[8, 2]`), Gewichte für Spaziergänge (`platz`, `ufer`, `strand`, `wiese`,
`bahnsteig`, `nachbarn`, `besuch`, `zuhause`), Lieblings- und ungeliebte Geschenkarten (`fisch`,
`insekt`, `fossil`, `blume`, `essen`, `schmuck`, `musik`, `stoff`, `pflanze`, `werkzeug`, `bau`,
`muell`, `sonstiges`), Gewichte für Wünsche (`fisch`, `insekt`, `blume`, `essen`), der Block im
Häuschen, die Dankeschön-Geschenke (`"MATERIAL"` oder `"MATERIAL menge"`) und kurze Gedanken.

Unter `bewohner` stehen die Nachbarn selbst: Name, Tierart, Charakter, Farbe des Namensschilds,
Stimme (`piepsig`, `hell`, `mittel`, `tief`, `rau`), Tonhöhe und Tempo der Brabbelstimme, schmale
Arme (`schmal`), Lieblingswort (`spruch`) sowie Dach-, Wand- und Teppichfarbe des Häuschens. Der Skin
liegt im Ressourcenpaket unter `pfotenhain:entity/npc/<id>`. Die Gespräche stehen nach Charakter in
`dialoge/bewohner/<charakter>.yml`. Wer einen neuen Charakter anlegt, braucht dort alle Gespräche,
die das Plugin startet (siehe [DIALOGE.md](DIALOGE.md)). Fehler in der Datei stehen beim Start im Log.

### Läden (`laden.yml`)

Jeder Laden hat ein festes Angebot (`immer`) und eine Auswahl, aus der er jeden Tag `taeglich`
Angebote zeigt. Die Auswahl des Tages ist für alle gleich und wechselt um Mitternacht (Serverzeit). Ein Angebot ist
entweder ein Pfotenhain-Gegenstand (`item: netz`) oder ein Minecraft-Material
(`material: LANTERN`), dazu `preis` in Eicheln und optional `menge`. Unter `ankauf` stehen die
Minecraft-Materialien, die Kiko ankauft, mit Stückpreis. Pfotenhain-Gegenstände kauft er zu dem Preis
aus `items.yml` bzw. `kreaturen.yml`. Ein Test stellt sicher, dass nichts teurer angekauft wird, als
es im Laden kostet.

Geöffnet wird ein Laden aus einem Dialog mit der Aktion `laden:kaufen <id>`, verkauft wird mit
`laden:verkaufen` (siehe [DIALOGE.md](DIALOGE.md)).

### Admin-Befehle

| Befehl | Was |
|---|---|
| `/pfote dorf setzen` | Dorf (Ziel von `/pfote dorf` und dem Fahrplan) an die eigene Position legen |
| `/pfote museum wand fische\|insekten\|fossilien` | Ausstellungswand einrichten |
| `/pfote eicheln <Spieler> <Anzahl>` | Eicheln geben (negativ: abziehen) |
| `/pfote item <id> [Anzahl]` | Pfotenhain-Gegenstand nehmen, z. B. `netz` oder `ammonit` |
| `/pfote laden <id>` | Laden öffnen, ohne mit der Figur zu reden |
| `/pfote verkaufen` | Verkaufsfenster öffnen |
| `/pfote bewohner liste` | Alle Nachbarn aus `bewohner.yml` |
| `/pfote bewohner einziehen [id]` | Jemanden (Zufall oder bestimmt) in die Stadt ziehen lassen, in der du stehst |
| `/pfote bewohner ausziehen <id>` | Ausziehen lassen; das Häuschen wird abgerissen, das Grundstück wieder Wiese |

Admins (`pfotenhain.admin`) dürfen in jeder Stadt bauen und jede Stadt betreten.

## Bedrock

- Läden, Spendenfenster, Sammelbuch und Fahrplan sind Truhen-Menüs, die Geyser direkt übersetzt.
- Die Gegenstände haben eigene Bilder im Bedrock-Paket. Die Zuordnung `pfotenhain_items.json`
  kopiert das Plugin beim Start selbst in den Geyser-Ordner `custom_mappings/` (nach dem ersten
  Kopieren Geyser bzw. den Server einmal neu starten).
- Die Nachbarn sind dieselben Figuren wie im Dorf. Bedrock-Spieler sehen sie mit Standard-Skin, und
  die Gespräche erscheinen als Formulare (mit Floodgate).
- Bedrock zeigt keine flachen Item-Anzeigen auf dem Boden. Erdhügel mit Fossilien erscheinen dort
  deshalb als Wurzelerde und werfen zusätzlich Erdkrümel. Insekten glitzern grün.
