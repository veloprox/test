# Dialoge und Figuren schreiben

Alle Texte liegen nach dem ersten Start in `plugins/Pfotenhain/`. Bei einem Plugin-Update kommen
neue Gespräche von selbst dazu. Eine Datei, die du geändert hast, bleibt dabei, wie sie ist; die neue
Fassung liegt als `<datei>.neu` daneben, und was deiner Datei noch fehlt, nimmt das Plugin so lange
daraus (Details im [README](../README.md#installation-auf-dem-server)).

- `npcs.yml`: die Figuren der Lindengasse; Mira steht außerdem im Rathaus jeder Stadt (Name, Tierart,
  Stimme, Skin, Begrüßung)
- `bewohner.yml`: die Nachbarn in den Städten der Spieler (siehe [STADT.md](STADT.md))
- `dialoge/*.yml`: die Gespräche. Jede `.yml`-Datei im Ordner wird geladen, auch in Unterordnern.
  Die Gespräche der Nachbarn liegen in `dialoge/bewohner/`, eine Datei pro Charakter.
- `briefe.yml`: Briefe von Figuren und Nachbarn (siehe [Briefe](#briefe) weiter unten)
- `feste.yml`: die Feste im Jahr (siehe [STADT.md](STADT.md#briefe-briefeyml-und-feste-festeyml))

Nach Änderungen `/pfote neuladen`. Fehler (fehlende Ziele, kaputtes YAML) stehen in der Konsole.
Mit `/pfote dialog <id>` startest du jeden Dialog direkt zum Testen.

### Englisch und Deutsch

Der Server spricht die Sprache aus `config.yml` (`sprache`), und davon hängt ab, welche Dateien zählen:

| | `sprache: "de"` | `sprache: "en"` (Standard) |
|---|---|---|
| Gespräche | `dialoge/` | `sprache/en/dialoge/`, mit denselben Dateinamen und Dialog-IDs |
| Namen, Beschreibungen, Briefe, Tierarten | `npcs.yml`, `bewohner.yml`, `briefe.yml`, `items.yml` … | dieselben Dateien, darüber die Texte aus `sprache/en/npcs.yml`, `sprache/en/bewohner.yml` … |
| Meldungen und Menüs | im Plugin | im Plugin; ändern mit einer eigenen `sprache/en.yml` |

- **Neue eigene Gespräche** schreibst du am besten in eine eigene Datei in `dialoge/`, z. B.
  `dialoge/eigene.yml`. Sie gilt in beiden Sprachen, und kein Update fasst sie an.
- Preise, Skins, Stimmen und alles andere, was kein Text ist, steht nur in `items.yml`, `npcs.yml` und den
  anderen Dateien direkt im Datenordner. Gespräche dagegen stehen in beiden Ordnern vollständig, samt
  Aktionen und Zielen.
- Auf Englisch heißen die Befehle `/paw reload` und `/paw dialog <id>`.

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

0. **Mittagsschlaf**: Döst die Figur gerade (Elio im Café von 13 bis halb drei), kommt
   `elio.gruss.schlaf` (oder eine Schwester wie `.schlaf.2`), falls es die Variante gibt. Sie hat
   Vorrang vor allem anderen, auch vor dem ersten Treffen. Ohne sie geht es normal weiter.
1. **Besonderer Ort**: Auf der Wolkeninsel und im Rathaus kommen nur Begrüßungen für diesen Ort, also
   `greta.gruss.insel` bzw. `mira.gruss.rathaus` (Gewicht 1) und `….insel.<tageszeit>` bzw.
   `….rathaus.<tageszeit>` (Gewicht 2, z. B. `mira.gruss.rathaus.abend`), jeweils mit Geschwistern wie
   `.rathaus.2`. Gibt es keine davon, geht es normal weiter.
2. **Erstes Treffen**: `erstes-treffen` aus `npcs.yml`, solange der Spieler die Figur noch nie
   gesprochen hat.
3. **Feste Termine** (haben Vorrang): `mira.gruss.samstag.abend`, dann `mira.gruss.samstag`.
   An einem Fest oder am Geburtstag des Spielers gilt das nur, wenn die Figur dafür keine eigene
   Begrüßung hat.
4. **Zufall mit Gewichtung** unter allen vorhandenen Varianten:

| Variante | Gewicht | Wann |
|---|---|---|
| `mira.gruss.fest.<fest>` | 50 | solange ein Fest aus `feste.yml` läuft, z. B. `mira.gruss.fest.laternenfest` |
| `mira.gruss.geburtstag` | 50 | am Geburtstag des Spielers (`/pfote geburtstag`) |
| `tamsin.gruss.naturtag` | 50 | am Naturtag; Tamsin steht dann an der Siegertafel am Lindenplatz |
| `mira.gruss.regen`, `.schnee` | 3 | bei Regen oder Schnee |
| `mira.gruss.kirschbluete` | 3 | 1. bis 10. April |
| `mira.gruss.morgen`, `.tag`, `.abend`, `.nacht` | 2 | 5–10, 10–17, 17–21 und 21–5 Uhr |
| `mira.gruss.fruehling`, `.sommer`, `.herbst`, `.winter` | 1 | je nach Jahreszeit |
| `mira.gruss` | 1 | immer |

Jede Variante darf Geschwister mit Nummern haben (`mira.gruss.tag.2`, `.3` … bis `.9`), die sich das
Gewicht ihrer Gruppe teilen. Dieselbe Begrüßung kommt nie zweimal direkt hintereinander. Am Festtag
wechseln sich deshalb die Festbegrüßung und die anderen ab, bis es mehrere Fassungen gibt
(`mira.gruss.fest.neujahr.2`). Für das Kirschblütenfest reicht `.kirschbluete`, das in dieser Zeit
ohnehin kommt.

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
| `{plan_steuerung}` | erklärt, wie man auf Miras Stadtplan blättert und eine Gegend nimmt (Java und Bedrock) |
| `{eicheln}` | 1.234 (Stand im Geldbeutel) |
| `{meine_stadt}` | Fuchshain (eigene Stadt, sonst „deiner Stadt“) |
| `{diese_stadt}` | Fuchshain (die Stadt, in deren Rathaus man gerade steht, sonst die Stadt ringsum; ohne Stadt „dieser Stadt“) |
| `{gruender}` | Fuchs_42 (wer diese Stadt gegründet hat, sonst „jemand Nettes“) |
| `{porto}`, `{papier_preis}` | 50, 20 (Eicheln, aus `config.yml`: `post`) |
| `{runden}`, `{runden_sonntag}` | „um 9, um 13 und um 18 Uhr“, „um 13 Uhr“ (wann Otto die Post bringt) |
| `{moebel_katalog}` | „12 von 39“ (so viele Möbel stehen im eigenen Möbelkatalog) |
| `{haus_lob}` | „das gemütliche Licht im Westzimmer“ (was dem Gast am besten gefiel, im Akkusativ: nach „Ich mochte …“, „Am schönsten fand ich …“) |
| `{haus_tipp}` | „Im Keller fehlt noch eine Lampe.“ (ein ganzer Satz, was noch fehlt) |
| `{lieblingsgetraenk}` | „einen Kakao mit Sahne“ (Elios „Übliches“ im Akkusativ, sonst „etwas Warmes“) |
| `{stempelkarte}` | 10 (jeder wievielte Becher bei Elio aufs Haus geht, aus `cafe.yml`) |
| `{schatz_preis}`, `{portraet_preis}` | 1.000, 2.500 (Eicheln für eine Schatzkarte bei Zara und ein Porträt bei Sasha) |
| `{schatz_offen}`, `{schatz_funde}` | 2, 12 (Schatzkarten mit ungehobenem Schatz; Truhen, die man schon ausgegraben hat) |
| `{honig_bestellung}`, `{honig_lohn}`, `{honig_gesamt}` | „4 Gläser Fliederhonig“, „1.440“, „3“ (Wilmas Wochenbestellung, ihr Dank in Eicheln und wie oft man schon geliefert hat) |
| `{insel_preis}`, `{insel_minuten}`, `{insel_pro_tag}` | „800“, „25“, „einmal am Tag“ (Gretas Fahrten, aus `config.yml`: `wolkeninsel`) |
| `{sekunden}`, `{mitflieger}` | „30“, „Mia und Jo“ (bis zum Abflug; wer sonst schon im Korb sitzt, sonst „den Sandsäcken“) |
| `{insel_name}`, `{aufgabe_menge}`, `{aufgabe_stand}`, `{insel_rest}` | „Federleicht“, „8 Federn“, „3 von 8“, „12 Minuten“ (der laufende Ausflug) |
| `{wiegetag}`, `{samen_ab}` | „25. Oktober“, „1. September“ (das nächste oder heutige Kürbiswiegen und ab wann es Samen dafür gibt) |
| `{nacht_tag}`, `{nacht_gesamt}` | „24. Juni“, „37“ (die nächste oder laufende Glühwürmchen-Nacht; wie viele Glühwürmchen schon in der alten Linde sind, außerhalb der Nacht 0) |
| `{muster_preis}`, `{muster_hoechstens}`, `{muster_minuten}` | „100“, „12“, „60“ (Sashas Muster, aus `config.yml`: `muster`: Preis einer gedruckten Karte, eigene Muster pro Person, wie lange ein Code nach dem letzten Speichern gilt) |
| `{naturtag_art}`, `{naturtag_tag}` | „Angeltag“ oder „Krabbeltag“, „Samstag, 19. Dezember“ (der heutige oder nächste Naturtag) |
| `{naturtag_punkte}`, `{naturtag_platz}`, `{naturtag_teilnehmer}`, `{naturtag_vorn}` | „1.234“, „2“, „17“, „Lena“ (am Naturtag: eigene Punkte, eigener Platz oder „–“, wie viele schon Punkte haben, wer vorn liegt oder „niemand“) |
| `{club_zeiten}`, `{club_schluss}`, `{club_naechster}` | „freitags und samstags von 20 bis 2 Uhr“, „2 Uhr“, „morgen ab 20 Uhr“ (der Sternenkeller, aus `config.yml`: `club`: wann er offen hat, wann der laufende oder nächste Abend endet, wann er das nächste Mal öffnet) |

Nur in bestimmten Gesprächen, die das Plugin selbst startet oder ansteuert:

| Platzhalter | Wo |
|---|---|
| `{erloes}` | `kiko.verkauft`: Eicheln für den letzten Verkauf |
| `{startgeld}` | `mira.stadt.gegruendet`: Startgeld aus `staedte.umzugsgeschenk` |
| `{fossilien}`, `{fossil_text}` | `tamsin.bestimmen.*`: „einen Ammonit und eine Urvogelfeder“, Beschreibung des ersten Funds |
| `{museum_fische}`, `{museum_insekten}`, `{museum_fossilien}`, `{museum_gesamt}`, `{museum_fehlt}` | `tamsin.stand*`: „12 von 25“, Summen |
| `{neue_nachbarn}` | `mira.stadt.nachbarn`: „Brösel, Flitz und Viola“ |
| `{spruch}` | Nachbarn: Lieblingswort, z. B. „mampf“ oder „voilà“ (oder das Wort, das man dem Nachbarn in dieser Stadt beigebracht hat) |
| `{erinnerung}` | Nachbarn, `….erinnerung.geschenk` und `.wunsch`: „den Hecht“, „die Sonnenblume“ (Akkusativ mit bestimmtem Artikel) |
| `{vorschlag_eins}`, `{vorschlag_zwei}`, `{vorschlag_drei}` | Nachbarn, `….spruch.frage`: drei Lieblingswörter zur Wahl, z. B. „papperlapapp“ |
| `{freundschaft}`, `{herzen}` | Nachbarn: „gute Freunde“, „♥♥♥♡“ |
| `{wunsch}`, `{belohnung}` | Nachbarn: „einen Hecht“ (Akkusativ), „600“ |
| `{nachbar}` | Nachbarn: Name eines anderen Nachbarn in derselben Stadt (sonst „Mira“) |
| `{mein_geburtstag}` | Nachbarn, `….plaudern.geburtstag`: „am 3. Mai“, „morgen“ oder „heute“, also „Ich hab {mein_geburtstag} Geburtstag“ (nie an den Satzanfang) |
| `{geburtstagskind}`, `{geburtstagskind_wann}` | Nachbarn, `….plaudern.tratsch`: ein anderer Nachbar der Stadt und wann er Geburtstag hat (wie `{mein_geburtstag}`) |
| `{ausbau_name}`, `{ausbau_neu}`, `{ausbau_preis}` | `bruno.haus.*` nach `haus:angebot`: „Haus mit Dachboden“, „einen Dachboden über dem großen Zimmer, mit Leiter und Luke“ (Akkusativ), „120.000“ |
| `{haus_name}`, `{haus_stufe}`, `{haus_stufen}` | `bruno.haus.stand*` nach `haus:stand`: „Großes Haus“, „3“, „8“ |
| `{konto}`, `{kredit}`, `{zinsen}`, `{zinssatz}` | `penny.*` nach `bank:stand`: „12.500“, „60.000“, „62“, „0,5 %“ (`{kredit}` auch in `bruno.haus.kredit`) |
| `{otto_kommt}` | `otto.abholen.leer` nach `post:abholen`: „heute um 13 Uhr“, „am Montag um 9 Uhr“ |
| `{pfoten}`, `{baeume}`, `{blumen}`, `{treibgut}`, `{bauwerke}` | `mira.bericht.*` nach `stadt:bericht`: Miras letzter Stadtbericht der eigenen Stadt, z. B. „4“, „183“, „131“, „0“, „2“ |
| `{honig_dabei}` | `wilma.bestellung.zuwenig` nach `imkerei:liefern`: „2 Gläser“ (so viele passende hat man dabei) |
| `{inselgeschenk}` | `greta.insel.geschafft`: „1.500 Eicheln und einen Bambussessel“ (Gretas Dank) |
| `{kuerbis_gewicht}`, `{kuerbis_platz}`, `{kuerbis_teilnehmer}` | `wilma.kuerbis.gewogen*` nach `wettbewerb:wiegen`: „512,3 kg“, „2“, „7“ (bisheriger Platz und wie viele schon gewogen sind) |
| `{kuerbis_erster}`, `{kuerbis_bestwert}` | `wilma.kuerbis.stand` nach `wettbewerb:stand`: wer vorn liegt und mit wie viel, z. B. „Lena“, „612,0 kg“ |
| `{muster_code}` | `sasha.muster.code` nach `muster:neu`: „K7P2QX“ (der Code für Sashas Leinwand im Browser) |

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
| `laden:kaufen <laden>` | Beendet das Gespräch und öffnet einen Laden aus `laden.yml`, z. B. `laden:kaufen kiko`. `laden:kaufen moebelecke` öffnet Momos Möbelecke, die das Plugin selbst aus dem Möbelkatalog zusammenstellt |
| `laden:verkaufen` | Beendet das Gespräch und öffnet Kikos Ankauf |
| `museum:spenden` | Spendenfenster; ohne passende Stücke weiter zu `tamsin.spenden.nichts` |
| `museum:bestimmen` | Bestimmt alle unbestimmten Fossilien; weiter zu `tamsin.bestimmen.eins`, `.viele` oder `.nichts` |
| `museum:stand` | Setzt die `{museum_*}`-Platzhalter; weiter zu `tamsin.stand`, `.leer` oder `.komplett` |
| `museum:sammlung` | Beendet das Gespräch und öffnet das Sammelbuch |
| `stadt:gruenden` / `stadt:heim` / `stadt:lindengasse` / `stadt:reise` | Nach dem Gespräch: Stadt gründen, nach Hause, in die Lindengasse, Fahrplan öffnen |
| `stadt:pruefen` | Weiter zu `mira.stadt.keine`, `mira.stadt.da` oder `mira.stadt.aus` (Städte abgeschaltet) |
| `stadt:angebot` | Weiter zu `mira.stadt.angebot`, aber nur, wer noch keine Stadt hat |
| `stadt:nachbarn` | Weiter zu `mira.stadt.nachbarn`, wenn in der eigenen Stadt schon Nachbarn wohnen |
| `stadt:bericht` | Setzt `{pfoten}`, `{baeume}`, `{blumen}`, `{treibgut}`, `{bauwerke}` aus dem letzten Stadtbericht der eigenen Stadt; weiter zu `mira.bericht.1` bis `.5` (nach Pfoten). Gibt es noch keinen Bericht, gilt das `weiter` der Antwort |
| `stadt:tipp` | Weiter zu `mira.bericht.tipp.baeume`, `.blumen`, `.ordnung` oder `.bauwerke`, je nachdem, wo im Bericht am meisten fehlt. Bei 5 Pfoten springt sie nicht |
| `stadt:mappe` / `stadt:projekte` / `stadt:charta` | Beendet das Gespräch und öffnet für die eigene Stadt die Stadtmappe, den Baukatalog oder die Seite der Stadt-Charta |
| `rathaus:pruefen` | Im Rathaus: weiter zu `mira.rathaus.gruender` (die Gründer:in) oder `mira.rathaus.gast` (alle anderen) |
| `rathaus:menue` | Beendet das Gespräch und öffnet Miras Rathaus-Menü: Name, Tor, Freunde, Nachbarn und Stadtmappe für die Gründer:in, Nachbarn und Stadtmappe für Gäste |
| `rathaus:nachbarn` / `rathaus:mappe` | Beendet das Gespräch und zeigt, wer in der Stadt wohnt, bzw. öffnet ihre Stadtmappe |
| `bewohner:plaudern` | Beim Plaudern: Ab „Bekannte“ erzählt der Nachbar manchmal von seinem Geburtstag (`….plaudern.geburtstag`, in den 14 Tagen davor immer), ab „Freunde“ auch mal von dem eines anderen Nachbarn (`….plaudern.tratsch`). Sonst gilt das `weiter` der Antwort |
| `bewohner:geschenk` | Nimmt das Geschenk aus der Hand; weiter zu `….geschenk.toll`, `.gut`, `.naja`, `.baeh`, `.keins` (Hand leer) oder `.schon` (heute schon beschenkt) |
| `bewohner:wunsch` | Weiter zu `….wunsch` (neuer Wunsch), `.offen`, `.erledigt` oder `.keiner` |
| `bewohner:wunsch-abgeben` | Nimmt den gewünschten Gegenstand und zahlt die Belohnung (in `….wunsch.fertig`) |
| `bewohner:dankeschoen` | Geschenk zur neuen Freundschaftsstufe (in `….freunde`) |
| `bewohner:spruch eins` · `zwei` · `drei` | Übernimmt einen der drei Vorschläge aus `….spruch.frage` als Lieblingswort in dieser Stadt; weiter zu `….spruch.neu` (dort steht `{spruch}` schon für das neue Wort) |
| `bewohner:bleiben` · `umziehen` · `nachdenken` | Antworten der Gründer:in auf `….umzug.frage`: bleibt 30 Tage (`bleiben-tage`), zieht am nächsten Tag aus oder fragt morgen wieder; weiter zu `….umzug.bleiben`, `.gehen` oder `.spaeter` |
| `haus:angebot` | Setzt die `{ausbau_*}`-Platzhalter; weiter zu `bruno.haus.angebot` oder, wenn es gerade kein Angebot gibt, zu `.keinestadt`, `.baustelle`, `.kredit` (Kredit noch offen) oder `.fertig` (letzte Stufe) |
| `haus:ausbauen` | Bestellt die nächste Stufe: Der Preis kommt auf den Kredit, das Gerüst steht, am nächsten Spieltag ist alles fertig. Gibt es kein Angebot (mehr), weiter wie bei `haus:angebot` |
| `haus:stand` | Setzt die `{haus_*}`-Platzhalter; weiter zu `bruno.haus.stand.baustelle`, `.stand.fertig` oder `.keinestadt`, sonst gilt das `weiter` der Antwort |
| `bank:konto` | Beendet das Gespräch und öffnet Pennys Bank (Kisten-Menü) |
| `bank:stand` | Schreibt fällige Zinsen gut, setzt `{konto}`, `{kredit}`, `{zinsen}`, `{zinssatz}`; weiter zu `penny.zinsen` (gerade Zinsen bekommen), `penny.stand.kredit` oder `penny.stand` |
| `post:schreiben` | Buch mit Feder in der Hand: beendet das Gespräch und öffnet Ottos Empfänger-Auswahl. Sonst weiter zu `otto.schreiben.keinbuch` (kein Buch), `.tagebuch` (das Tagebuch in der Hand), `.zulang` (mehr als fünf Seiten) oder `.niemand` (keine Empfänger) |
| `post:abholen` | Beendet das Gespräch und öffnet den eigenen Briefkasten; ist er leer, weiter zu `otto.abholen.leer` |
| `post:papier` | Verkauft Briefpapier (ein Buch mit Feder); weiter zu `otto.papier.danke` oder `otto.papier.pleite` |
| `moebel:katalog` | Beendet das Gespräch und öffnet den eigenen Möbelkatalog zum Nachbestellen |
| `imkerei:bestellung` | Setzt die `{honig_*}`-Platzhalter; hat man diese Woche schon geliefert, weiter zu `wilma.bestellung.schon` |
| `imkerei:liefern` | Nimmt die bestellten Gläser aus dem Inventar und zahlt Wilmas Dank; weiter zu `wilma.bestellung.danke` (beim dritten Mal `.dank`, mit Wabenlampe), `.fehlt` (kein passendes Glas), `.zuwenig` (`{honig_dabei}`) oder `.schon` |
| `schatz:angebot` | Weiter zu `zara.karte.keinestadt` (keine eigene Stadt), `.schon` (heute schon gekauft) oder `.voll` (drei Karten offen); sonst gilt das `weiter` der Antwort |
| `schatz:kaufen` | Zahlt `{schatz_preis}` und gibt die Karte der eigenen Stadt; sonst weiter wie bei `schatz:angebot` oder zu `zara.karte.geld` (zu wenig Eicheln) |
| `schatz:geschichte` | Weiter zu einer von Zaras Reisegeschichten: `zara.reise.berge`, `.meer`, `.wald` oder `.wueste` |
| `atelier:portraet` | Beendet das Gespräch und öffnet Sashas Auswahl der besten Freunde; gibt es niemanden, weiter zu `sasha.portraet.keiner` |
| `muster:neu` | Gibt einen Code für Sashas Leinwand (`{muster_code}`), schreibt den Link in den Chat und springt zu `sasha.muster.code`. Sonst weiter zu `sasha.muster.aus` (Muster abgeschaltet oder der Webserver läuft nicht) oder `.voll` (schon `{muster_hoechstens}` eigene Muster) |
| `muster:meine` | Beendet das Gespräch und öffnet „Meine Muster“ (drucken, bearbeiten, teilen, löschen) |
| `muster:buch` | Beendet das Gespräch und öffnet das Musterbuch |
| `cafe:fragen` | Auf `elio.fragen`: Gibt es heute „das Übliche“, weiter zu `elio.fragen.stammgast` |
| `cafe:karte` | Beendet das Gespräch und öffnet Elios Karte |
| `cafe:ueblich` | Bestellt das Übliche (gibt es keins, öffnet sich die Karte) |
| `cafe:empfehlung` | Weiter zu `elio.empfehlung.fruehling`, `.sommer`, `.herbst` oder `.winter` |
| `insel:start` | Bucht einen Platz im Ballon und zahlt `{insel_preis}`; weiter zu `greta.flug.los` (erste Buchung, Greta wartet `{sekunden}`) oder `.mit` (zu `{mitflieger}` in den Korb). Sonst zu `.aus` (abgeschaltet), `.schon` (schon gebucht oder unterwegs), `.heute` (heute schon geflogen), `.voll` (vier im Korb), `.inseln` (alle Inseln besucht) oder `.geld` |
| `insel:aufgabe` | Auf der Insel: weiter zu `greta.insel.aufgabe.federn`, `.fische` oder `.insekten` (mit `{aufgabe_stand}`), ist sie geschafft, zu `.geschafft` |
| `insel:heim` | Beendet das Gespräch und fliegt heim in die Lindengasse; die anderen der Gruppe bleiben |
| `wettbewerb:samen` | Gibt Riesenkürbis-Samen und, falls nötig, eine Gießkanne; gilt das Gespräch als fertig, steht `weiter` auf `wilma.kuerbis.samen`. Sonst weiter zu `wilma.kuerbis.spaeter` (keine Saatzeit), `.keinfest` (kein Kürbiswiegen in `feste.yml`), `.keinestadt`, `.schon` (Samen oder Kürbis schon da), `.kanne` (neue Gießkanne) oder am Wiegetag zu `wilma.gruss.fest.kuerbiswiegen` |
| `wettbewerb:wiegen` | Am Wiegetag: wiegt den eigenen Kürbis, holt ihn ab und gibt Kuchen; weiter zu `wilma.kuerbis.gewogen` (`.klein` unter 50 kg, `.riesig` ab 400 kg), `.gewogen.schon`, `.keiner`, `.zuspaet` (schon ausgewertet) oder `.spaeter` |
| `wettbewerb:stand` | Weiter zu `wilma.kuerbis.stand` (`{kuerbis_erster}`, `{kuerbis_bestwert}`) oder `.stand.leer` |
| `naturtag:stand` | Weiter zu `tamsin.naturtag.heute` (`.neu` ohne Punkte, `.vorn` auf Platz 1), sonst `.bald` (der nächste Naturtag) oder `.pause` (Naturtage ausgeschaltet) |
| `naturtag:regeln` | Weiter zu `tamsin.naturtag.regeln.angeln` oder `.krabbeln`, je nachdem, was heute oder als Nächstes dran ist |
| `club:wunsch <stück>` | Im Sternenkeller: Lux spielt allen im Keller ein Stück aus der Reihe `club` (oder `club:wunsch zufall`). Höchstens eins pro Minute, sonst weiter zu `lux.wunsch.warte` |
| `item:<id> [anzahl]` | Gibt einen Pfotenhain-Gegenstand, z. B. `item:netz` (auch Möbel: `item:kirsch_stuhl`) |
| `eicheln:<anzahl>` | Gibt Eicheln |

Aktionen, die „weiter zu“ einem Dialog springen, haben Vorrang vor `weiter`. Ein `weiter` an derselben
Antwort gilt nur, falls die Aktion nicht springt. Ist die Post in `config.yml` ausgeschaltet, springen
alle `post:`-Aktionen zu `otto.post.aus`. Döst Elio gerade, springen `cafe:karte` und `cafe:ueblich`
zu `elio.gruss.schlaf`.

## Gespräche der Nachbarn

Die 40 Nachbarn teilen sich die Gespräche nach Charakter (acht Charaktere mit je fünf Nachbarn): Alle
Dialoge in `dialoge/bewohner/gemuetlich.yml` heißen `bewohner.gemuetlich.<name>` und gelten für
Brösel, Bommel, Tümpel, Mümmel und Wonne. Sie haben **keinen** `sprecher`: Das Plugin gibt beim Start mit, wer gerade spricht, und
`{npc}` setzt den Namen ein. Für jeden Charakter braucht es:

| Dialog | Wann |
|---|---|
| `kennenlernen` | Beim allerersten Gespräch |
| `gruss` (mit Varianten wie `gruss.morgen`, `gruss.regen`, `gruss.2`) | Sonst zur Begrüßung |
| `fragen`, `fragen.noch` | Auswahl: plaudern (mit `aktion: bewohner:plaudern`), Geschenk, Wunsch, tschüss |
| `plaudern.1` bis `plaudern.5` | Was der Nachbar beim Plaudern erzählt (das `weiter` der Plauder-Antwort) |
| `plaudern.geburtstag`, `plaudern.tratsch` | Beim Plaudern manchmal: der eigene Geburtstag (`{mein_geburtstag}`) oder der eines anderen Nachbarn (`{geburtstagskind}`, `{geburtstagskind_wann}`). Danach kennt man ihn |
| `tschuess` | Zum Abschied |
| `schlaf` (optional `schlaf.2`, `schlaf.3`) | Wer nachts zu Hause angesprochen wird |
| `klingel.nacht` | Nachts zweimal geklingelt: die verschlafene Antwort durch die Tür (nur wer sich schon kennt) |
| `freunde` | Neue Freundschaftsstufe erreicht (mit `aktion: bewohner:dankeschoen`) |
| `geschenk.toll`, `.gut`, `.naja`, `.baeh`, `.keins`, `.schon` | Antworten auf Geschenke |
| `wunsch`, `wunsch.ja`, `wunsch.vielleicht`, `wunsch.offen`, `wunsch.keiner`, `wunsch.erledigt` | Rund um Wünsche |
| `wunsch.fertig` | Du hast das Gewünschte dabei (mit `aktion: bewohner:wunsch-abgeben`) |
| `gruss.geburtstag` | Begrüßung am Geburtstag des Spielers |
| `gruss.fest.laternenfest`, `gruss.fest.geschenketag`, `gruss.fest.neujahr` | Begrüßungen an den Festen (für ein neues Fest kommt eine neue Variante dazu) |
| `geburtstag` | Der eigene Geburtstag des Nachbarn: beim ersten Gespräch an dem Tag, sobald man sich kennt (danach kennt man den Geburtstag) |
| `erinnerung.geschenk`, `erinnerung.wunsch` | Ein paar Tage nach einem tollen Geschenk oder einem erfüllten Wunsch, oft beim ersten Gespräch des Tages (`{erinnerung}`) |
| `spruch.frage` | Ab „gute Freunde“ ab und zu: drei neue Lieblingswörter zur Wahl (Antworten mit `aktion: bewohner:spruch eins`, `zwei`, `drei` und eine vierte zum Behalten) |
| `spruch.neu`, `spruch.behalten` | Nach der Wahl: das neue Wort oder alles bleibt, wie es ist |
| `umzug.frage` | Nur mit der Gründer:in: Der Nachbar möchte weiterziehen (Antworten mit `bewohner:bleiben`, `bewohner:umziehen` und `bewohner:nachdenken`) |
| `umzug.bleiben`, `umzug.gehen`, `umzug.spaeter` | Was der Nachbar auf die Antwort sagt |
| `umzug.packen` | Der Auszug steht an: Statt der Begrüßung kommt ein Abschied zwischen den Umzugskisten |
| `besuch.ja` | Du hältst eine Einladungskarte in der Hand: Der Nachbar kommt zu Besuch |
| `besuch.nein`, `besuch.spaeter` | … oder (noch) nicht: zu wenig befreundet, oder heute passt es nicht mehr |
| `besuch.urteil.toll`, `.gut`, `.wenig` | Am Ende des Besuchs: 5, 3 bis 4 oder 1 bis 2 Pfoten (`{pfoten}`, `{haus_lob}`, `{haus_tipp}`) |

Schreib die Texte so, dass sie zu allen fünf Nachbarn eines Charakters passen und niemanden auf ein
Geschlecht festlegen. Auch die Tierart bleibt offen: Unter den Schicken sind Pinguin und Pfau, unter
den Sportlichen ein Flamingo, also lieber „Frisur“ als „Fell“. Wer einen neuen Charakter anlegt, braucht alle Gespräche aus dieser Tabelle
(die Tests sagen, was fehlt) und in `briefe.yml` die Briefe dazu.

## Briefe

Briefe stehen in `briefe.yml`, nicht bei den Dialogen: Sie landen als Buch im Briefkasten und können
deshalb keine Icons und keine Auswahl haben. Jeder Anlass hat eine Liste von Fassungen:

```yaml
figuren:
  mira:
    fest.laternenfest:
      - titel: "Laternenfest!"         # höchstens 32 Zeichen, sonst „Brief von Mira“
        geschenk: "LANTERN"            # optional: Material ("COOKIE 6"), "feuerwerk 8", "netz" oder dankeschoen
        seiten:                        # höchstens drei, je etwa 200 Zeichen; \n für neue Zeilen
          - "Hallo {spieler}!\n\nHeute ist Laternenfest! …"
          - "… \n\nDeine Mira"
bewohner:
  gemuetlich:
    antwort:                           # Antwort auf einen Brief des Spielers
      - seiten: ["…"]
```

Die Anlässe und Platzhalter stehen oben in `briefe.yml`. Zum Stadtbericht schreibt Mira
`stadtnote.4` und `stadtnote.5`, wenn die eigene Stadt zum ersten Mal 4 bzw. 5 Pfoten hat. Eine
Bestellung aus dem Möbelkatalog kommt als Paket mit einem Brief `figuren.momo.bestellung`: `{moebel}`
steht dort für das, was beiliegt („Kirschholzstuhl“ oder „4× Kirschholzstuhl“). Das Möbel legt das
Plugin selbst bei, ein `geschenk` braucht diese Vorlage deshalb nicht. Zieht ein Nachbar weiter, bekommt
die Gründer:in den Brief `bewohner.<charakter>.abschied` mit `geschenk: lieblingsmoebel` (das
Lieblingsmöbel liegt bei), und findet sich ein neues Zuhause in einer anderen Stadt, kommt
`bewohner.<charakter>.postkarte` mit `{neue_stadt}`. Merkt sich Elio zum ersten Mal ein
Lieblingsgetränk, kommt der Brief `figuren.elio.stammgast`; `{getraenk}` steht dort für den Namen
(„Lindenblütentee“), und einen Becher davon legt das Plugin selbst bei. Nach dem ersten geschafften
Ausflug zur Wolkeninsel schreibt Greta `figuren.greta.ausflug`; `{insel}` steht dort für den Namen der
Insel („Federleicht“). Zu den Naturtagen lädt Tamsin einmal mit `figuren.tamsin.wettbewerb.naturtag.einladung`
ein und schreibt nach jedem Naturtag `….naturtag.1`, `.2` und `.3` (mit Gold-, Silber- und
Bronzepokal) oder `.dabei` für alle anderen mit Punkten; `{naturtag_bester}` steht dort für den Fang
mit den meisten Punkten („Hecht (84 cm)“, beim Krabbeltag nur der Name). Zu geteilten Mustern schreibt Sasha `figuren.sasha.muster.frei` (steht jetzt im
Musterbuch), `.abgelehnt` (kommt nicht hinein) oder `.entfernt` (von Admins ganz entfernt, die Karten
sind leer); `{muster_name}` steht dort für den Namen des Musters. Hat das Team eine Meldung erledigt
(`/pfote melden`), bedankt sich Mira mit `figuren.mira.meldung.danke`. Wie bei den Dialogen gilt:
Niemanden auf ein Geschlecht festlegen. Grüße wie „Deine Mira“ oder „Liebe Grüße“ sind gut,
„Lieber {spieler}“ nicht.

## Was die Tests prüfen

`./gradlew test` lädt alle mitgelieferten Dialoge und meldet einen Fehler, wenn:

- ein Ziel (`weiter`, `danach`) oder ein Sprecher fehlt,
- ein Platzhalter unbekannt ist oder ein Zeichen nicht in der Dialogschrift existiert,
- eine Antwort breiter als 150 Pixel ist oder eine Seite mehr als drei Bildschirme füllt (umgeblättert
  wird am Satzende, bei langen Sätzen nach einem Komma, darum kümmert sich das Plugin),
- eine Aktion auf einen Klang, ein Musikstück, einen Laden oder einen Gegenstand zeigt, den es nicht gibt,
- ein Dialog nirgends erreichbar ist (Dialoge, die der Java-Code startet, zählen als erreichbar),
- eine Dialog-ID im Java-Code steht, die es in keiner Datei gibt,
- einem Charakter aus `bewohner.yml` eines der Pflicht-Gespräche fehlt,
- der längste mögliche Wunschtext (Fisch, Insekt, Blume, Essen) oder die längste Erinnerung (jeder
  Gegenstand und jedes Möbel mit Artikel) eine Seite zu lang macht,
- eine Dialogdatei im Plugin nicht in der Liste der mitgelieferten Dateien steht,
- ein Brief einen unbekannten Platzhalter hat, mit den längsten Werten zu lang wird (230 Zeichen,
  zwölf Zeilen pro Seite, drei Seiten, 32 Zeichen Titel) oder ein Geschenk beilegt, das es nicht gibt,
- ein Brief in `briefe.yml` beim Laden verloren geht. Das passiert, wenn ein Schlüssel zugleich der Anfang
  eines anderen ist, etwa `wettbewerb.nacht` neben `wettbewerb.nacht.hell`: YAML liest den Punkt als
  Ebene, und einer überschreibt den anderen. Dann lieber `wettbewerb.nacht.danke` nennen,
- einem Abschiedsbrief das Lieblingsmöbel oder einer Postkarte `{neue_stadt}` fehlt,
- eine Begrüßung `….fest.<fest>` oder ein Brief `fest.<fest>` zu einem Fest gehört, das nicht in
  `feste.yml` steht.
