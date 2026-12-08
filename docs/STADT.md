# Eigene Stadt, Läden und Museum (Version 0.2)

Mit Version 0.2 wird Pfotenhain zum Spiel: Jeder bekommt seine eigene kleine Stadt, sammelt Fische,
Insekten und Fossilien, verdient damit Eicheln und füllt gemeinsam mit den anderen das Museum.

![Drei Städte aus verschiedenen Seeds](bilder/staedte.png)

*Drei zufällige Städte (Kartenvorschau aus den Tests): Wald ringsum, oben die Anhöhe mit Quelle und
Bahnhof, ein Fluss mit zwei Wasserfällen und Brücken, Teiche, der Dorfplatz mit dem großen Baum,
das eigene Haus (rot), Strand und Meer. Die weiße Linie ist die Stadtgrenze.*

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
| `gemuetlich.kein-hunger` | `true` | Kein Hunger in den Pfotenhain-Welten |
| `gemuetlich.kein-schaden` | `true` | Kein Schaden (außer durch die Leere) |

**Eigenes Haus:** Wer ein anderes Starthaus möchte, baut es im Spiel, speichert es mit einem
Strukturblock und legt die Datei als `plugins/Pfotenhain/vorlagen/haus.nbt` ab (höchstens
13 × 13 Blöcke, Tür nach Süden). Es wird beim Gründen mittig auf das Grundstück gesetzt. Hat die
Vorlage ein Fundament unter dem Boden, verschiebt `vorlage-versatz: -1` sie um einen Block nach
unten. Die erste Truhe im Haus bekommt das Umzugsgeschenk.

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

Admins (`pfotenhain.admin`) dürfen in jeder Stadt bauen und jede Stadt betreten.

## Bedrock

- Läden, Spendenfenster, Sammelbuch und Fahrplan sind Truhen-Menüs, die Geyser direkt übersetzt.
- Die Gegenstände haben eigene Bilder im Bedrock-Paket. Die Zuordnung `pfotenhain_items.json`
  kopiert das Plugin beim Start selbst in den Geyser-Ordner `custom_mappings/` (nach dem ersten
  Kopieren Geyser bzw. den Server einmal neu starten).
- Bedrock zeigt keine flachen Item-Anzeigen auf dem Boden. Erdhügel mit Fossilien erscheinen dort
  deshalb als Wurzelerde und werfen zusätzlich Erdkrümel. Insekten glitzern grün.
