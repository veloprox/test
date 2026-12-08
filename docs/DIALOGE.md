# Dialoge und Figuren schreiben

Alle Texte liegen nach dem ersten Start in `plugins/Pfotenhain/`. Bei einem Plugin-Update kommen
neue Gespräche von selbst dazu. Eine Datei, die du geändert hast, bleibt dabei, wie sie ist; die neue
Fassung liegt als `<datei>.neu` daneben (Details im [README](../README.md#installation-auf-dem-server)).

- `npcs.yml`: die Figuren im Dorf (Name, Tierart, Stimme, Skin, Begrüßung)
- `bewohner.yml`: die Nachbarn in den Städten der Spieler (siehe [STADT.md](STADT.md))
- `dialoge/*.yml`: die Gespräche. Jede `.yml`-Datei im Ordner wird geladen, auch in Unterordnern.
  Die Gespräche der Nachbarn liegen in `dialoge/bewohner/`, eine Datei pro Charakter.

Nach Änderungen `/pfote neuladen`. Fehler (fehlende Ziele, kaputtes YAML) stehen in der Konsole.
Mit `/pfote dialog <id>` startest du jeden Dialog direkt zum Testen.

## Eine Figur anlegen

```yaml
# npcs.yml
mira:
  name: Mira
  art: Fennek-Füchsin       # steht klein unter dem Namen
  farbe: "#e07b39"          # Namensschild in der Dialogbox
  stimme: hell              # piepsig, hell, mittel, tief, rau
  tonhoehe: 1.15            # 1.0 = normal
  tempo: 1.0                # Sprechtempo: 0.5 = sehr gemütlich, 1.25 = flott
  skin: pfotenhain:entity/npc/mira   # = assets/pfotenhain/textures/entity/npc/mira.png im Paket
  schmal: true              # schmale Arme
  dialog: mira.gruss        # Begrüßung (Varianten siehe unten)
  erstes-treffen: mira.willkommen    # nur beim allerersten Gespräch
```

Die Position setzt du im Spiel mit `/pfote npc setzen <id>`. Die Figur schaut dann Spieler in der Nähe
an, kann nicht verletzt werden und spricht nach einem Rechtsklick.

## Ein Dialog

```yaml
mira.fragen:
  sprecher: mira
  seiten:
    - "Eine einfache Seite. Lange Texte werden automatisch umgebrochen und aufgeteilt."
    - text: "Eine Seite mit Antworten?"
      aktion: ["klang:ui.muenze"]          # passiert, sobald die Seite erscheint
      auswahl:                              # höchstens 4 Antworten, kurz halten
        - text: "Ja!"
          weiter: mira.ja                   # springt zu einem anderen Dialog
        - text: "Erzähl was!"
          weiter: [mira.witz.1, mira.witz.2]   # Liste = zufällig einer davon
        - text: "Tschüss!"
          aktion: ["jingle:schade"]
  danach: mira.tschuess        # nach der letzten Seite (auch als Liste möglich)
  aktion: ["flag:mira_gefragt"]   # nach der letzten Seite
```

Der `sprecher` bestimmt Namensschild, Farbe und Stimme. Wechselt der Sprecher mitten im Gespräch
(Kiko gibt an Momo ab), ändert sich das Namensschild automatisch.

## Begrüßungen mit Varianten

Steht bei einer Figur `dialog: mira.gruss`, sucht das Plugin in dieser Reihenfolge:

1. **Erstes Treffen**: `erstes-treffen` aus `npcs.yml`, solange der Spieler die Figur noch nie
   gesprochen hat.
2. **Feste Termine** (haben Vorrang): `mira.gruss.samstag.abend`, dann `mira.gruss.samstag`.
3. **Zufall mit Gewichtung** unter allen vorhandenen Varianten:

| Variante | Gewicht | Wann |
|---|---|---|
| `mira.gruss.regen`, `.schnee` | 3 | bei Regen oder Schnee |
| `mira.gruss.kirschbluete` | 3 | 1. bis 10. April |
| `mira.gruss.morgen`, `.tag`, `.abend`, `.nacht` | 2 | 5–10, 10–17, 17–21 und 21–5 Uhr |
| `mira.gruss.fruehling`, `.sommer`, `.herbst`, `.winter` | 1 | je nach Jahreszeit |
| `mira.gruss` | 1 | immer |

Jede Variante darf Geschwister mit Nummern haben (`mira.gruss.tag.2`, `.3` … bis `.9`), die sich das
Gewicht ihrer Gruppe teilen. Dieselbe Begrüßung kommt nie zweimal direkt hintereinander.

## Platzhalter

| Platzhalter | Beispiel |
|---|---|
| `{spieler}` | Lena |
| `{stadt}` | Pfotenhain |
| `{npc}` | Mira |
| `{gruss}` | Guten Morgen / Hallo / Guten Abend |
| `{abschied}` | Einen schönen Tag noch / Bis später / Schönen Abend noch / Schlaf gut |
| `{uhrzeit}` | 21:30 |
| `{wochentag}` | Donnerstag |
| `{datum}` | 10. Dezember |
| `{jahreszeit}` | Winter |
| `{wetter}` | sonnig / sternenklar / regnerisch / verschneit |
| `{vorhersage}` | Gegen 14 Uhr soll es anfangen zu schneien! |
| `{steuerung}` | erklärt die Steuerung (auf Java und Bedrock jeweils passend) |
| `{eicheln}` | 1.234 (Stand im Geldbeutel) |
| `{meine_stadt}` | Fuchshain (eigene Stadt, sonst „deiner Stadt“) |

Nur in bestimmten Gesprächen, die das Plugin selbst startet oder ansteuert:

| Platzhalter | Wo |
|---|---|
| `{erloes}` | `kiko.verkauft`: Eicheln für den letzten Verkauf |
| `{startgeld}` | `mira.stadt.gegruendet`: Startgeld aus `staedte.umzugsgeschenk` |
| `{fossilien}`, `{fossil_text}` | `tamsin.bestimmen.*`: „einen Ammonit und eine Urvogelfeder“, Beschreibung des ersten Funds |
| `{museum_fische}`, `{museum_insekten}`, `{museum_fossilien}`, `{museum_gesamt}`, `{museum_fehlt}` | `tamsin.stand*`: „12 von 25“, Summen |
| `{neue_nachbarn}` | `mira.stadt.nachbarn`: „Brösel, Flitz und Viola“ |
| `{spruch}` | Nachbarn: Lieblingswort, z. B. „mampf“ oder „voilà“ |
| `{freundschaft}`, `{herzen}` | Nachbarn: „gute Freunde“, „♥♥♥♡“ |
| `{wunsch}`, `{belohnung}` | Nachbarn: „einen Hecht“ (Akkusativ), „600“ |
| `{nachbar}` | Nachbarn: Name eines anderen Nachbarn in derselben Stadt (sonst „Mira“) |
| `{ausbau_name}`, `{ausbau_neu}`, `{ausbau_preis}` | `bruno.haus.*` nach `haus:angebot`: „Haus mit Dachboden“, „einen Dachboden über dem großen Zimmer, mit Leiter und Luke“ (Akkusativ), „120.000“ |
| `{haus_name}`, `{haus_stufe}`, `{haus_stufen}` | `bruno.haus.stand*` nach `haus:stand`: „Großes Haus“, „3“, „8“ |
| `{konto}`, `{kredit}`, `{zinsen}`, `{zinssatz}` | `penny.*` nach `bank:stand`: „12.500“, „60.000“, „62“, „0,5 %“ (`{kredit}` auch in `bruno.haus.kredit`) |

**Icons** in der Dialogschrift: `{eichel}` `{pfote}` `{herz}` `{stern}` `{note}` `{sonne}` `{wolke}`
`{regen}` `{schnee}` `{blatt}` `{blume}` `{fisch}` `{kaefer}` `{muschel}` `{geschenk}` `{brief}`
`{haus}` `{mond}` `{stempel}` `{uhr}`. Bedrock bekommt passende Zeichen (♥ ★ ☀ …) oder Wörter
(`{eichel}` → „Eicheln“). Schreib deshalb „für 100 {eichel}“ und nicht „für 100 {eichel} Eicheln“.

## Aktionen

| Aktion | Wirkung |
|---|---|
| `jingle:<name>` | Kurzes Musikstück, z. B. `jingle:willkommen`, `jingle:erfolg`, `jingle:schade` |
| `klang:<id>` | Beliebiger Klang aus dem Paket, z. B. `klang:ui.muenze` |
| `musik:<stück>` | Spielt ein Stück einmal ganz, danach geht die normale Musik weiter (z. B. `musik:lagerfeuer`) |
| `musik:<stück> dauerhaft` | Bleibt, bis `musik:auto` kommt |
| `musik:auto` | Zurück zur automatischen Musik |
| `flag:<name>` / `flag:-<name>` | Merkt sich etwas pro Spieler bzw. vergisst es wieder |
| `nachricht:<text>` | Chatnachricht an den Spieler |
| `befehl:<befehl>` | Konsolenbefehl, `{spieler}` wird ersetzt (z. B. `befehl:give {spieler} cookie 3`) |
| `ende` | Gespräch sofort beenden |
| `laden:kaufen <laden>` | Beendet das Gespräch und öffnet einen Laden aus `laden.yml`, z. B. `laden:kaufen kiko` |
| `laden:verkaufen` | Beendet das Gespräch und öffnet Kikos Ankauf |
| `museum:spenden` | Spendenfenster; ohne passende Stücke weiter zu `tamsin.spenden.nichts` |
| `museum:bestimmen` | Bestimmt alle unbestimmten Fossilien; weiter zu `tamsin.bestimmen.eins`, `.viele` oder `.nichts` |
| `museum:stand` | Setzt die `{museum_*}`-Platzhalter; weiter zu `tamsin.stand`, `.leer` oder `.komplett` |
| `museum:sammlung` | Beendet das Gespräch und öffnet das Sammelbuch |
| `stadt:gruenden` / `stadt:heim` / `stadt:dorf` / `stadt:reise` | Nach dem Gespräch: Stadt gründen, nach Hause, ins Dorf, Fahrplan öffnen |
| `stadt:pruefen` | Weiter zu `mira.stadt.keine`, `mira.stadt.da` oder `mira.stadt.aus` (Städte abgeschaltet) |
| `stadt:angebot` | Weiter zu `mira.stadt.angebot`, aber nur, wer noch keine Stadt hat |
| `stadt:nachbarn` | Weiter zu `mira.stadt.nachbarn`, wenn in der eigenen Stadt schon Nachbarn wohnen |
| `bewohner:geschenk` | Nimmt das Geschenk aus der Hand; weiter zu `….geschenk.toll`, `.gut`, `.naja`, `.baeh`, `.keins` (Hand leer) oder `.schon` (heute schon beschenkt) |
| `bewohner:wunsch` | Weiter zu `….wunsch` (neuer Wunsch), `.offen`, `.erledigt` oder `.keiner` |
| `bewohner:wunsch-abgeben` | Nimmt den gewünschten Gegenstand und zahlt die Belohnung (in `….wunsch.fertig`) |
| `bewohner:dankeschoen` | Geschenk zur neuen Freundschaftsstufe (in `….freunde`) |
| `haus:angebot` | Setzt die `{ausbau_*}`-Platzhalter; weiter zu `bruno.haus.angebot` oder, wenn es gerade kein Angebot gibt, zu `.keinestadt`, `.baustelle`, `.kredit` (Kredit noch offen) oder `.fertig` (letzte Stufe) |
| `haus:ausbauen` | Bestellt die nächste Stufe: Der Preis kommt auf den Kredit, das Gerüst steht, am nächsten Spieltag ist alles fertig. Gibt es kein Angebot (mehr), weiter wie bei `haus:angebot` |
| `haus:stand` | Setzt die `{haus_*}`-Platzhalter; weiter zu `bruno.haus.stand.baustelle`, `.stand.fertig` oder `.keinestadt`, sonst gilt das `weiter` der Antwort |
| `bank:konto` | Beendet das Gespräch und öffnet Pennys Bank (Kisten-Menü) |
| `bank:stand` | Schreibt fällige Zinsen gut, setzt `{konto}`, `{kredit}`, `{zinsen}`, `{zinssatz}`; weiter zu `penny.zinsen` (gerade Zinsen bekommen), `penny.stand.kredit` oder `penny.stand` |
| `item:<id> [anzahl]` | Gibt einen Pfotenhain-Gegenstand, z. B. `item:netz` |
| `eicheln:<anzahl>` | Gibt Eicheln |

Aktionen, die „weiter zu“ einem Dialog springen, haben Vorrang vor `weiter`. Ein `weiter` an derselben
Antwort gilt nur, falls die Aktion nicht springt.

## Gespräche der Nachbarn

Die zwölf Nachbarn teilen sich die Gespräche nach Charakter: Alle Dialoge in
`dialoge/bewohner/gemuetlich.yml` heißen `bewohner.gemuetlich.<name>` und gelten für Brösel und
Bommel. Sie haben **keinen** `sprecher`: Das Plugin gibt beim Start mit, wer gerade spricht, und
`{npc}` setzt den Namen ein. Für jeden Charakter braucht es:

| Dialog | Wann |
|---|---|
| `kennenlernen` | Beim allerersten Gespräch |
| `gruss` (mit Varianten wie `gruss.morgen`, `gruss.regen`, `gruss.2`) | Sonst zur Begrüßung |
| `fragen`, `fragen.noch` | Auswahl: plaudern, Geschenk, Wunsch, tschüss |
| `tschuess` | Zum Abschied |
| `schlaf` (optional `schlaf.2`, `schlaf.3`) | Wer nachts zu Hause angesprochen wird |
| `freunde` | Neue Freundschaftsstufe erreicht (mit `aktion: bewohner:dankeschoen`) |
| `geschenk.toll`, `.gut`, `.naja`, `.baeh`, `.keins`, `.schon` | Antworten auf Geschenke |
| `wunsch`, `wunsch.ja`, `wunsch.vielleicht`, `wunsch.offen`, `wunsch.keiner`, `wunsch.erledigt` | Rund um Wünsche |
| `wunsch.fertig` | Du hast das Gewünschte dabei (mit `aktion: bewohner:wunsch-abgeben`) |

Schreib die Texte so, dass sie zu beiden Nachbarn eines Charakters passen und niemanden auf ein
Geschlecht festlegen.

## Was die Tests prüfen

`./gradlew test` lädt alle mitgelieferten Dialoge und meldet einen Fehler, wenn:

- ein Ziel (`weiter`, `danach`) oder ein Sprecher fehlt,
- ein Platzhalter unbekannt ist oder ein Zeichen nicht in der Dialogschrift existiert,
- eine Antwort breiter als 150 Pixel ist oder eine Seite mehr als drei Bildschirme füllt,
- eine Aktion auf einen Klang, ein Musikstück, einen Laden oder einen Gegenstand zeigt, den es nicht gibt,
- ein Dialog nirgends erreichbar ist (Dialoge, die der Java-Code startet, zählen als erreichbar),
- eine Dialog-ID im Java-Code steht, die es in keiner Datei gibt,
- einem Charakter aus `bewohner.yml` eines der Pflicht-Gespräche fehlt,
- der längste mögliche Wunschtext (Fisch, Insekt, Blume, Essen) eine Seite zu lang macht.
