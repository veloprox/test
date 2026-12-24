# Pfotenhain – Gesamtplan

> Arbeitstitel: **Pfotenhain** (EN: *Pawhaven*). Der Name ist nur ein Platzhalter.
> Ein gemütliches Stadtaufbau- und Lebenssimulations-Spiel mit Furry-Figuren für Minecraft
> (Paper 26.3, später 26.4), spielbar mit Java und mit Bedrock (über Geyser).

---

## 0. Rechtliches vorweg (wichtig!)

Spielmechaniken sind nicht urheberrechtlich geschützt: Echtzeit-Uhr, Stadt aufbauen, Bewohner,
Fische und Insekten sammeln, Museum, Möbel. Geschützt sind dagegen **Namen, Figuren, Grafiken,
Musik, Sounds, Texte, Logos und der unverwechselbare Look**. Furry-Figuren allein machen das Spiel
noch nicht eigenständig. Entscheidend ist, dass **nichts übernommen wird**.

**Verbindliche Regeln für das ganze Projekt:**

| Nicht erlaubt | Stattdessen |
|---|---|
| Namen wie „Animal Crossing“, „Crossing“, „New Leaf“, „Nook“, „Melinda/Isabelle“, „Sternis/Bells“ usw. | Eigene Namen (siehe Figuren und Währung unten) |
| Figuren, die nur umbenannt sind: Waschbär-Makler, Shih-Tzu-Sekretärin, Eulen-Museum, Igel-Schneiderei, Hund mit Gitarre, Schildkröten-Bürgermeister, Fuchs-Kunsthändler, Pelikan-Post, Kappa-Bootsfahrer | Eigene Tierarten **und** eigene Persönlichkeiten und Rollen |
| Gerippte Texturen, Modelle, Musik, Sounds, Schriftarten, UI-Grafiken | Alles selbst erstellt oder mit klarer Lizenz (CC0/CC-BY, gekauft) |
| UI, die die Vorlage 1:1 nachbaut (Sprechblasen-Form, Icons, Farbschema) | Eigenes UI-Design (z. B. Holz-/Papier-Look, eigene Icons) |
| Wort für Wort übernommene Features: „Rübenbörse“, „Traumsuite“, „Insekten-Turnier“ | Eigene Abwandlungen mit eigenem Twist (siehe Abschnitt 3) |

Außerdem gilt die **Minecraft-EULA bzw. die Usage Guidelines**: Verkauft werden dürfen nur
kosmetische Dinge. Kein Pay-to-Win, keine bezahlten Spielvorteile.

*(Das ist keine Rechtsberatung. Vor einem großen öffentlichen Launch lohnt sich ein kurzer
Blick von jemandem mit Ahnung.)*

---

## 1. Vision

> „Du kommst mit einem Rucksack und einem Zelt in einer leeren Waldlichtung an. Aus der
> Lichtung wird mit der Zeit dein eigenes kleines Dorf voller flauschiger Nachbarn. Jeden Tag
> gibt es etwas Neues, und deine Freunde können dich jederzeit besuchen.“

**Säulen des Designs**

1. **Gemütlich statt stressig**: kein PvP, kein Sterben, keine Monster in der Stadt.
2. **Jeden Tag ein bisschen**: Die Echtzeit-Uhr bringt tägliche Aufgaben, Jahreszeiten und Feiertage.
3. **Deine Stadt, dein Ausdruck**: Häuser, Möbel, Kleidung, Muster und Stadtgestaltung.
4. **Nachbarn mit Herz**: Furry-Bewohner mit Persönlichkeit, Erinnerungen und Freundschaft.
5. **Gemeinsam**: Besuche, Geschenke, Briefe, gemeinsame Events. Jeder Spieler bleibt Herr
   seiner eigenen Stadt.
6. **Java und Bedrock gleichwertig**: Jedes Feature muss auf beiden Plattformen spielbar sein.

---

## 2. Gameplay-Loop

### Täglicher Loop (15–45 Minuten)
1. Einloggen, deine Stadt lädt, Begrüßung, Briefkasten prüfen.
2. **Tagesneuigkeiten** am Rathaus-Brett: Wer ist zu Besuch, welche Angebote gibt es, welches Event?
3. Sammeln: Früchte, Muscheln, Fossilien ausgraben (4 pro Tag), Fische, Insekten, Steine schlagen.
4. Verkaufen, Geld verdienen, Kredit abzahlen und Möbel kaufen.
5. Mit Nachbarn reden, Gefallen erfüllen und Geschenke geben.
6. Stadt verschönern: Blumen, Bäume, Wege, Stadtprojekte.
7. Freunde besuchen und tauschen.

### Mittelfristiger Loop (Wochen)
- Haus ausbauen (Kredite, Räume, Stockwerke).
- Museum füllen (Fische, Insekten, Fossilien, Kunst, Meerestiere).
- Neue Bewohner gewinnen und Freundschaften vertiefen.
- Stadtprojekte freischalten und die Stadt-Bewertung erhöhen.
- Läden der Einkaufsstraße ausbauen (die Läden werden besser).

### Langfristiger Loop (Monate)
- Jahreszeiten und Feiertage, saisonale Fische und Insekten.
- Komplette Kataloge (Möbel, Kleidung).
- „Perfekte Stadt“-Status, Sammelalben, Errungenschaften.

---

## 3. Inhalte und Systeme

### 3.1 Die Stadt (pro Spieler)
- Jeder Spieler hat eine **eigene Stadt-Welt**, ca. **5×4 Acre**. Ein Acre entspricht 32×32 Blöcken,
  das ergibt etwa 160×128 nutzbare Blöcke plus Rand.
- Generiert wird die Stadt aus **Templates**: mehrere handgebaute Grundlayouts (Fluss, Klippen,
  Strand, Wasserfall), zufällig kombiniert und variiert.
- Zu Beginn: Fluss, Strand, Klippen, Bäume, ein **Bahnhof** (Ankunft und Abreise, Besuche).
  Rathaus und Einkaufsstraße schaltet man frei.
- **Stadtgrenze**: unsichtbare Barrieren und Meer/Klippen, damit kein Spieler aus der Karte fällt.
- **Rolle**: Der Spieler ist **„Gründer:in“** der Siedlung (eigene Rolle, kein kopierter
  „Bürgermeister-Amtsantritt“).

### 3.2 Haus
- Start mit **Zelt**, dann kleines Haus, dann Ausbau: Räume links, rechts, hinten, Obergeschoss, Keller.
- Jeder Ausbau kostet einen **Baukredit**. Der wird ohne Zinsen und ohne Druck abbezahlt.
- Innenräume liegen in einem **separaten Innenbereich** derselben Welt (z. B. unter Y=0 oder weit
  außerhalb). Die Tür teleportiert hinein. Das ist einfacher als echte Innenräume und erlaubt
  feste Raumgrößen.
- **Raster-Möbelsystem**: Möbel stehen auf einem Raster, lassen sich drehen und stapeln,
  Wandobjekte und Teppiche inklusive.
- **Haus-Bewertung** (eigener Name, z. B. „Gemütlichkeits-Punkte“): Punkte für Sets, Themen und Farben.

> **Umgesetzt in Version 0.4:** Statt mit einem Zelt startet man gleich im Häuschen. Bruno baut in
> sieben Stufen aus: Hauptzimmer 7 → 9 → 11 Blöcke, dann Dachboden, Hinterzimmer, West- und
> Ostzimmer und Keller, außen mit wachsender Fassade (bis zu zwei Stockwerke). Der Preis wird zum
> zinslosen Kredit bei Penny, gebaut wird über Nacht. Die Innenräume liegen tief unter dem Haus im
> Stein derselben Stadtzelle, die Haustür teleportiert hinein. Wände, Boden und Decke sind geschützt
> und werden mit einem Block tapeziert. Eingerichtet wird vorerst mit normalen Minecraft-Blöcken,
> dazu kommt Sitzen auf Treppen und Stufen.
>
> **Umgesetzt in Version 0.7:** das Raster-Möbelsystem mit eigenen Möbeln (siehe 3.3). Möbel stehen
> auf dem Blockraster, drehen sich in Vierteln, Kleines steht auf den Ablagen von Tischen und Regalen,
> Teppiche liegen unter den Möbeln, Bilder hängen an Wänden und Lampen an Decken. Noch offen: die
> Haus-Bewertung.

### 3.3 Möbel und Items
- **Katalog-System**: Jedes einmal besessene Item landet im Katalog und kann später nachbestellt werden.
- Möbel sind **Display-Entities** mit eigenem Modell, dazu Interaction-Entity oder Barrier als Hitbox
  (Details in Abschnitt 6).
- Kategorien: Möbel, Wand-Deko, Tapeten, Böden, Teppiche, Kleidung, Werkzeuge, Pflanzen, Sammelobjekte.
- **Werkzeuge** (eigene Modelle): Angel, Netz, Schaufel, Axt, Gießkanne, Schleuder, Mal-Set.
  Die Werkzeuge nutzen sich ab, es gibt sie aber auch als stabile Versionen.

> **Umgesetzt in Version 0.7:** 39 Möbel in acht Sets (Kirschgarten, Waldhütte, Strandhaus,
> Bücherstube, Landküche, Grünzeug, Teppiche, Wand und Decke), alle prozedural aus Quadern gebaut
> und mit selbst gemalten Pixel-Stoffen. Man kann sitzen, Lampen schalten (echtes Licht), die Uhr
> fragen, in Büchern blättern und am Globus eine Stadt zum Besuchen auslosen. Momos Möbelecke
> (heute in der Lindengasse) verkauft acht Möbel am Tag. Der Katalog nimmt alles auf, was man gekauft, aufgestellt, eingepackt
> oder in einer anderen Stadt gesehen hat; Momo baut es nach, und Otto bringt das Paket mit der
> nächsten Postrunde samt Brief. Kleidung, Tapeten als Gegenstände, Werkzeug-Modelle und weitere
> Sets kommen später (Muster-Designer, Lindengasse).

> **Umgesetzt in Version 1.1:** Tapeten und Böden gibt es als Gegenstände in Brunos Tapetenregal
> (elf eigene Muster). Sie liegen auf gewachstem Kupfer, das das Ressourcenpaket umbemalt.

### 3.4 Sammeln und Museum
- **Fische** (~60), **Insekten** (~60), **Meerestiere** (~25), **Fossilien** (~50 Teile),
  **Kunst** (~30, mit echten und gefälschten Werken).
- Jedes Tier hat Monate, Uhrzeiten, Orte (Fluss, Teich, Meer, Bäume, Blumen) und Wetterbedingungen.
- Fische zeigen sich als **Schatten** im Wasser (Display-Entity). Angeln ist ein Minigame mit Timing.
- Insekten sitzen als Display-Entities auf Blumen und Bäumen und fliehen bei Sprint oder Lärm.

> **Entschieden in Version 1.1:** Statt Schatten schwimmen die Fische als 3D-Modelle in ihrer echten
> Länge sichtbar im Wasser und sind scheu; an den Köder kommt oft einer von ihnen, im Bogen und mit
> kurzem Innehalten. Das Minigame ist ein Drill statt eines Zeitfensters: einholen, solange der Fisch
> ruht, locker lassen, wenn er zieht (er kündigt es mit einem Zucken an), sonst reißt die Schnur.
> Danach springt er aus dem Wasser und wird mit dem Maßband gemessen. Insekten sind ebenfalls
> 3D-Modelle und bewegen sich je nach Art (gaukeln, klettern, springen, flitzen …). Siehe
> [STADT.md](STADT.md#angeln-fische-und-insekten-version-11).

- **Museum** mit einer eigenen Kuratorin, z. B. **Dr. Tamsin, ein Gürteltier**. Die Ausstellung
  füllt sich sichtbar.
- Datengetrieben: Alle Arten stehen in `content/creatures/*.yml`.

### 3.5 Wirtschaft
- Währung: **Eicheln** (Symbol: eigenes Eichel-Icon in der Schrift).
- Zweitwährung für Engagement: **Pfotenstempel**. Man verdient sie für tägliche Ziele und gibt sie
  für Spezial-Items aus. Es gibt **kein** Echtgeld.
- Verkaufen am Laden oder in der Verkaufsbox (Erlös am nächsten Morgen).
- **Bank/Sparbuch** mit kleinen Zinsen. *(Umgesetzt in 0.4: Pennys Konto mit 0,5 % im Monat,
  höchstens 10.000 Eicheln Zinsen pro Monat, einstellbar.)*
- **Eigene Börsen-Variante: „Honighandel“**. Sonntags kauft man Waben bei einer Imkerin, z. B.
  **Wilma, ein Honigdachs**. Der Preis folgt Wochenmustern, die von **Wetter und Blumen in deiner
  Stadt** beeinflusst werden. So bekommt die Mechanik einen eigenen Twist. *(Geändert in 0.9: Eine
  Börse mit Wochenkursen lag zu nah an bekannten Spielen. Stattdessen stellt man Wilmas Bienenkästen
  in die eigene Stadt; Blumen und Wetter bestimmen Menge und Sorte, und Wilma bestellt jede Woche.)*
- **Inflationskontrolle**: Preise werden zentral konfiguriert, es gibt Tageslimits für bestimmte
  Verkäufe und Senken (Kredite, Projekte, Spenden).

### 3.6 Bewohner (Furry-NPCs)
- Pro Stadt **max. 10 Bewohner**. Sie ziehen ein, wohnen in eigenen Häusern und ziehen manchmal
  aus (mit Vorwarnung, und man kann sie überreden zu bleiben).
- **Persönlichkeiten** (eigene Archetypen, ~8): z. B. *Gemütlich, Sportlich, Verträumt, Grummelig,
  Schick, Nerdig, Abenteuerlustig, Schüchtern*. Jede Persönlichkeit hat eigene Dialog-Sets.
- **Pool** von zunächst ~40 Bewohnern, später 100+. Tierarten: Wolf, Fuchs, Hase, Katze, Drache,
  Hyäne, Otter, Luchs, Waschbär… Als *Bewohner* ist jede Art in Ordnung. Nur die Spezial-NPCs
  dürfen keine Kopien sein.
- **Freundschafts-System** (0–255 Punkte, versteckt) mit Stufen. Beste Freunde schenken Fotos
  bzw. Porträts.
- **Tagesablauf**: Bewohner laufen herum, gehen schlafen, sitzen auf Bänken, gehen bei Regen mit
  Schirm. Gesteuert wird das über einfache Zustandsmaschinen und Pfade, keine Vanilla-KI.
- **Gefallen und Quests**: „Bring mir einen Fisch“, „Liefere dieses Paket“, „Spiel Verstecken“.
- **Erinnerungen**: Bewohner merken sich Geschenke und Gespräche („Danke nochmal für die Lampe!“).
- **Gerüchte und Catchphrases**: Spieler können Bewohnern Spitznamen und Sprüche beibringen (mit Filter!).

> **Umgesetzt in Version 0.3:** 12 Nachbarn mit 6 Charakteren (gemütlich, sportlich, grummelig,
> schick, fröhlich, fürsorglich), bis zu 6 pro Stadt auf eingezäunten Grundstücken mit eigenem
> Häuschen. Einzug bei der Gründung und danach alle paar Tage. Tagesablauf mit Wegesuche (A*) und
> Schlafenszeiten, Gespräche nach Tageszeit, Jahreszeit und Wetter, Geschenke nach Geschmack, tägliche
> Wünsche (Fisch, Insekt, Blume, Essen) und Freundschaft in 5 Stufen mit Dankeschön.
>
> **Umgesetzt in Version 0.8:** 24 Nachbarn mit 8 Charakteren (neu: verträumt und neugierig, je
> drei Nachbarn pro Charakter). Jeder bringt ein Lieblingsmöbel ins Häuschen mit, das man sich
> abgucken kann. Erinnerungen an tolle Geschenke und erfüllte Wünsche, die Tage später zur Sprache
> kommen. Ab „gute Freunde“ kann man ein neues Lieblingswort beibringen, aus einer festen Liste
> (kein Freitext, also nichts zu filtern). Umzüge mit Vorwarnung: In einer vollen Stadt fragt ab
> und zu jemand die Gründer:in, ob es in Ordnung wäre; „Bleib bitte hier!“ genügt. Wer geht,
> schickt einen Abschiedsbrief mit dem Lieblingsmöbel und eine Postkarte aus dem neuen Zuhause.
> Noch offen: ein Pool von 40 Nachbarn, mehr als sechs pro Stadt, Spitznamen, Gerüchte, Quests wie
> „Liefere dieses Paket“, Schirme bei Regen und Porträts von besten Freunden.

### 3.7 Spezial-NPCs (Vorschläge, alle original)

| Rolle | Figur | Anmerkung |
|---|---|---|
| Tutorial und Rathaus | **Mira**, Fennek-Füchsin | Fröhlich und übereifrig, verliert ständig Akten |
| Bau und Kredite | **Bruno**, Dachs | Gemütlicher Handwerker, kein Geschäftsmann-Klischee |
| Gemischtwarenladen | **Kiko & Momo**, Rote-Panda-Geschwister | Der Laden wächst mit der Stadt |
| Museum | **Dr. Tamsin**, Gürteltier | Rollt sich bei Insekten ängstlich ein |
| Kleidung und Muster | **Sasha**, Schneeleopardin | Mode-Atelier, Muster-Ausstellung |
| Post und Briefe | **Otto**, Krähe | Sammelt glänzende Dinge, Briefe kommen manchmal zu spät |
| Bank | **Penny**, Hamster | Hortet alles |
| Honighandel | **Wilma**, Honigdachs | Sonntags unterwegs |
| Musik (Samstagabend) | **Rowan**, Hirsch-Barde | Lagerfeuer-Konzerte, man bekommt Musik-Items |
| Ausflüge zur Insel | **Greta**, Gans | Fährt den Heißluftballon zur Wolkeninsel |
| Gärtnerei | **Juniper**, Schildkrötenfrosch | Pflanzen, Saatgut, redet sehr langsam |
| Wandernder Händler | **Zara**, Hyäne | Seltene Waren, manchmal gefälscht |
| Café (seit 0.9) | **Elio**, Faultier | Nimmt sich für alles Zeit und hält mittags ein Schläfchen |

> Vor dem Festlegen prüfen: Gibt es die Tierart **in derselben Rolle** schon in bekannten Spielen?
> Wenn ja, ändern.

### 3.8 Einkaufsstraße („Lindengasse“)
- Ein **gemeinsamer Hub**, getrennt von den Spieler-Städten. Alle Spieler treffen sich hier.
  Er ist das soziale Zentrum.
- Läden: Kleidung, Möbel-Spezialist, Gärtnerei, Friseur oder Fell-Stylist (Fellfarbe, Ohren,
  Schweif als Cosmetics!), Café, Fotostudio.
- Läden werden **serverweit oder pro Spieler** freigeschaltet. Empfehlung: pro Spieler, über den
  Fortschritt.
- **Umgesetzt in 0.9** (Details in [STADT.md](STADT.md#die-lindengasse-version-09)): eine eigene Welt,
  die das Plugin selbst erzeugt und mit 15 Bauplänen aus `lindengasse.yml` bebaut. Alle Läden sind
  von Anfang an offen: Wilmas Imkerei, Zaras Wagen (zwei Tage pro Woche), Sashas Atelier mit
  Accessoires und Porträts und Elios Café Gemächlich. Dazu Bahnhof, Schwarzes Brett, Brunnen und
  Gretas Ballonwiese. Friseur und Fotostudio sind noch offen.

### 3.9 Stadtprojekte und Stadt-Charta
- **Stadtprojekte**: Brücken, Bänke, Laternen, Brunnen, Leuchtturm, Windmühle… Man platziert eine
  Baustelle, spendet Eicheln (auch Freunde können spenden!), und am nächsten Tag steht das Objekt.
  Die Bauwerke liegen als **Schematics** vor.
- **Stadt-Charta**: genau eine aktive Regel, z. B. „Frühaufsteher“ (Läden öffnen früher),
  „Nachteulen“, „Wohlstand“ (bessere Preise), „Blütenpracht“ (Blumen verwelken nicht).
- **Stadt-Bewertung**: Bäume, Blumen, Müll, Projekte. Wird von Mira täglich kommentiert.
- **Umgesetzt in 0.6** (Details in [STADT.md](STADT.md)): 15 Bauwerke als Baupläne in
  `projekte.yml` statt Schematics (drehbar, von Admins erweiterbar), abgesteckt mit Brunos Bauschild
  und bezahlt an einer Spendenkasse. Die Charta hat fünf Regeln, die an vorhandene Systeme
  anknüpfen: Fundgrube, Anglerglück, Gute Nachbarschaft, Fleißige Hände und Wildblumen. Statt Müll
  zählt angespültes Treibgut, und die Bewertung sind 1 bis 5 Pfoten im Stadtbericht. Mehr Pfoten
  schalten größere Projekte frei.

### 3.10 Zeit, Wetter und Jahreszeiten
- **Echtzeit-Uhr** pro Spieler in seiner Zeitzone (Abfrage beim Onboarding, Default Europe/Berlin).
  Da jede Stadt eine eigene Welt ist, kann die **Weltzeit an die Uhr des Besitzers gekoppelt**
  werden. Besucher sehen die Zeit des Gastgebers.
- **Tageswechsel um 5:00 Uhr** (Reset von Fossilien, Steinen, Angeboten und Bewohner-Aktionen).
- **Jahreszeiten**: Gras- und Laubfarben über **Biome aus dem Datapack** (siehe 7.3), Schnee im Winter,
  Kirschblüten im Frühling, buntes Laub im Herbst.
- **Wetter** pro Stadt deterministisch aus Seed und Datum, damit es reproduzierbar ist.
- **Feiertage und Events** (eigene!): Neujahrsfeuerwerk, Frühlingsfest (Blütenblätter),
  Sommer-Sternschnuppen, Herbst-Erntefest, Laternenfest, Winter-Geschenketag, Geburtstage von
  Spieler und Bewohnern.

> **Umgesetzt in Version 1.1:** Beim Laternenfest tragen Figuren und Nachbarn bunte Papierlaternen
> in 3D, die leuchten und ihren Schein mitnehmen. Mira schickt allen einen Laternenstab.

- **Wettbewerbe** (eigene Formate): „Großer Angelpokal“, „Glühwürmchen-Nacht“, „Kürbis-Wettrennen“.

> **Umgesetzt in Version 1.1:** Aus dem Angelpokal wurden die **Naturtage**: jede Woche ein Tag für
> alle Städte, im Wechsel Angeltag und Krabbeltag, mit Rangliste an der Siegertafel am Lindenplatz
> und Gold-, Silber- und Bronzepokal von Dr. Tamsin. Die Pokale gibt es nur zu gewinnen.

### 3.11 Wolkeninsel (Endgame-Ausflüge)
- Mit Greta im Heißluftballon zu einer kleinen Insel mit tropischen Fischen und Insekten,
  Minispielen und Koop-Aufgaben für 1–4 Spieler.
- Eigener, temporärer Welten-Typ (Instanzen).

### 3.12 Muster-Designer
- 32×32-Pixelmuster für Kleidung, Schilder, Böden und Flaggen.
- **Umsetzung**: Map-Items oder dynamisch generierte Texturen sind schwer. Empfehlung:
  Muster werden als **Map-Art** angezeigt. Maps rendern bei Java und Bedrock (Geyser übersetzt Maps).
  Auf dem Boden liegen sie über Item-Frames bzw. Glow-Item-Frames mit Map.
  Für Kleidung als Phase-2-Feature: begrenzte Palette über einen Shader. Das ist nur auf Java
  möglich und damit **optional**.
- Editor: Java über In-Game-Leinwand (Blöcke anklicken) oder **Web-Editor** (Link per Chat,
  Code eingeben). Der Web-Editor funktioniert auch für Bedrock und ist deshalb die Empfehlung.
- **Moderation**: Muster, die geteilt werden, kommen in eine Prüf-Warteschlange.

### 3.13 Mehrspieler und Soziales
- **Besuche**: Am Bahnhof „Tore öffnen“ (für Freunde, für alle oder geschlossen). Besucher reisen in
  die Stadt-Welt des Gastgebers.
- **Gastrechte**: Besucher dürfen nicht graben, fällen oder Blumen pflücken, außer der Gastgeber
  erlaubt es („Bestfreund-Rechte“).
- **Freundesliste**, **Briefe** (mit Anhang-Geschenken), **Geschenke**, **Spenden** für Stadtprojekte.
- **„Postkarten-Besuche“** (eigene Variante der Traumbesuche): Ein Spieler kann eine **Kopie**
  seiner Stadt veröffentlichen. Andere können sie offline besuchen, ohne dass etwas verändert
  wird. Technisch ist das einfach eine schreibgeschützte Kopie der Welt.
- **Hub-Events**: gemeinsame Feiertage in der Lindengasse.

> **Umgesetzt in Version 1.1:** Neben den Naturtagen öffnet freitags und samstags abends der
> **Sternenkeller** unter der Lindengasse: ein Club für alle mit DJ Lux, einer Tanzfläche, die im
> Takt der Musik leuchtet, Discokugel und Musikwünschen. Hinein geht es zu Fuß durch die Tür.

- Chat-Filter und Report-System (wichtig bei einer Furry-Community mit jungen Spielern).

### 3.14 Spieler-Charakter
- Minecraft-Skin bleibt die Basis. Dazu kommen **Furry-Cosmetics** als Display-Entities oder
  Kleidungs-Items: Ohren, Schweife, Hüte, Brillen, Rucksäcke.
- Für Bedrock: Cosmetics als Rüstungs-/Kopf-Items mit Geyser-Custom-Items (Schweife sind schwierig,
  siehe Risiken).
- Optional: eigener „Spezies-Pass“ im Onboarding (rein kosmetisch).

### 3.15 Fortschritt und Belohnungen
- **Tagebuch/Errungenschaften** (z. B. über Advancements aus dem Datapack, siehe 7.3) mit Titeln
  („Angelprofi“, „Fossilienjäger“).
- **Pfotenstempel-Aufgaben**: tägliche und wöchentliche Ziele.
- Saisonale Sammelalben.

---

## 4. Dialog-System

Das Herz des Spiels. Es muss **datengetrieben**, **plattformunabhängig** und **lokalisierbar** sein.

### 4.1 Datenformat (`content/dialogs/*.yml`)
```yaml
id: mira.morning_greeting
speaker: mira
conditions:
  - time_between: [05:00, 11:00]
  - flag_not_set: tutorial.done
nodes:
  start:
    text: "dialog.mira.morning.1"          # Lokalisierungs-Key
    emotion: happy                          # steuert Portrait und Sound
    next: ask
  ask:
    text: "dialog.mira.morning.2"
    choices:
      - label: "dialog.choice.yes"
        actions: [ { give_item: "tool.shovel" }, { set_flag: "got_shovel" } ]
        next: thanks
      - label: "dialog.choice.later"
        next: end
  thanks:
    text: "dialog.mira.morning.3"
    next: end
```
- **Bedingungen**: Uhrzeit, Datum, Flags, Freundschaft, Inventar, Wetter, Persönlichkeit, Zufall.
- **Aktionen**: Items geben und nehmen, Geld, Flags, Freundschaft ±, Quest starten, Sound,
  Kamera, Teleport.
- **Platzhalter**: `{player}`, `{town}`, `{nickname}`, `{catchphrase}`, `{item}`.
- **Persönlichkeits-Varianten**: Derselbe Dialog-Key wird pro Persönlichkeit anders formuliert.
- Hot-Reload per `/pfote reload dialogs`.

### 4.2 Darstellung Java
- **Dialogbox unten** als helle Sprechblase (bis 1.1 im Holz-/Papier-Look) über eine **Resourcepack-Schrift** (Bitmap-Glyphen für den
  Rahmen plus Negative-Space-Font). Angezeigt wird sie als Title/Subtitle oder Actionbar,
  zusätzlich ein Portrait-Glyph des Sprechers.
- **Schreibmaschinen-Effekt**: Text wird Zeichen für Zeichen jeden Tick neu gesendet.
  Mit Klick oder Shift geht es weiter bzw. wird übersprungen.
- **Brabbel-Stimmen**: eigene, **selbst erzeugte** Silben-Sounds pro Figur (Tonhöhe je Figur),
  pro Buchstabe abgespielt.
- **Auswahlmöglichkeiten**: Paper **Dialog API** (seit 1.21.6 vorhanden) für Auswahlbuttons, oder
  eine Hotbar-Auswahl (Scrollen und Klicken). Beides wird getestet, das bessere Gefühl gewinnt.
- Während des Dialogs: Spieler einfrieren, Kamera leicht auf den NPC ausrichten, NPC schaut den Spieler an.

### 4.3 Darstellung Bedrock
- Bedrock kann die Java-Font-Tricks und die Java-Dialog-API nicht zuverlässig darstellen.
- Lösung: **Floodgate Forms (Cumulus)**: `SimpleForm` mit Text und Buttons für Auswahl,
  `ModalForm` für Ja/Nein.
- Text kommt zusätzlich in Abschnitten in die Actionbar, damit es sich lebendiger anfühlt.
- Später optional: Bedrock-Resourcepack mit eigenem Form-Styling (JSON-UI) für den gleichen Look.

### 4.4 Architektur
```
DialogEngine (Logik, plattformunabhängig)
   └── DialogRenderer (Interface)
         ├── JavaDialogRenderer    (Font-UI + Dialog API)
         └── BedrockDialogRenderer (Floodgate Cumulus Forms)
```
Welche Implementierung greift, entscheidet `FloodgateApi.isFloodgatePlayer(uuid)`.

### 4.5 Lokalisierung
- Sprachdateien `lang/de_de.yml` und `lang/en_us.yml`. Deutsch zuerst, Englisch gleich mitdenken.
- Die Sprache kommt aus dem Client-Locale, mit Override per Befehl.

> **Umgesetzt in Version 1.1, etwas anders:** Der ganze Server spricht eine Sprache (`sprache` in
> `config.yml`, Standard Englisch). Schilder, Gegenstände, Briefe und Tagebücher stehen fest in der Welt
> und können nicht für jede Person anders aussehen. Wie die Texte aufgebaut sind, steht in
> [ENTWICKLUNG.md](ENTWICKLUNG.md#texte-in-zwei-sprachen).

---

## 5. Technische Architektur

### 5.1 Plattform
| Komponente | Wahl |
|---|---|
| Server | **Paper 26.3**, Upgrade auf 26.4. Nur Paper-API nutzen, NMS vermeiden, damit Updates leicht bleiben |
| Java | **Java 25** (Pflicht ab Minecraft/Paper 26.1) |
| Build | Gradle (Kotlin DSL), Multi-Modul, `paperweight-userdev` nur falls zwingend nötig |
| Proxy | **Velocity**, von Anfang an. Spätere Skalierung auf mehrere Backends wird dadurch einfach |
| Bedrock | **Geyser + Floodgate** auf Velocity, Floodgate zusätzlich auf Paper (für die API) |
| Datenbank | **PostgreSQL** oder MariaDB über HikariCP. Für lokale Entwicklung SQLite |
| Cache / Sync | Redis (erst nötig bei mehreren Backends) |
| Welten | Siehe 5.3 |
| NPCs | Eigenes Packet-basiertes NPC-System oder **FancyNpcs**. Spieler-Skins im Furry-Look funktionieren auch auf Bedrock |
| Modelle | Blockbench. Für animierte Modelle evtl. **BetterModel** (Bedrock-Kompatibilität prüfen!) |
| Schematics | **FastAsyncWorldEdit** API (Templates, Stadtprojekte, Häuser) |
| Plugin-Format | Paper-Plugin (`paper-plugin.yml`) mit Bootstrapper. Datapack-Registrierung über die Lifecycle-API |

### 5.2 Modul-Struktur (Gradle)
```
pfotenhain/
├── api/            # öffentliche Interfaces, Events (für spätere Addons)
├── core/           # Plugin-Hauptklasse, DI, Config, Scheduler, Zeit-System
├── data/           # DB-Zugriff, Repositories, Migrationen (Flyway)
├── world/          # Stadt-Welten: Laden, Speichern, Templates, Besuche
├── npc/            # NPC-Rendering, Pfade, Tagesablauf, Bewohner-Logik
├── dialog/         # Dialog-Engine + Java/Bedrock-Renderer
├── items/          # Custom Items, Möbel, Katalog, Werkzeuge
├── gameplay/       # Angeln, Insekten, Graben, Bäume, Blumen, Museum, Wirtschaft
├── social/         # Freunde, Besuche, Briefe, Moderation
├── events/         # Feiertage, Wettbewerbe, Saisons
├── bedrock/        # Floodgate-Integration, Fallbacks
├── content/        # YAML-Daten (Items, Kreaturen, Dialoge, NPCs, Preise)
├── resourcepack/   # Quell-Assets + Build-Skripte (Java- und Bedrock-Pack)
├── datapack/       # Biome (Jahreszeiten), Advancements, Dimension-Types
└── web/             # eingebauter Webserver (Ressourcenpaket, Muster-Leinwand); später Stadt-Karte
```

### 5.3 Welten-System (deine Frage zur „Schematic beim Joinen“)

**Kurz gesagt:** Eine Schematic **bei jedem Join** neu einzufügen wäre langsam und würde Änderungen
verlieren. Besser ist: **Jede Stadt ist eine eigene kleine, persistente Welt**, die beim Join aus
der Datenbank bzw. vom Speicher geladen und beim Verlassen entladen wird.
Schematics dienen nur zum **Erzeugen** (Templates) und für Bauwerke.

**Option A (Empfehlung, falls verfügbar): Slime-Welten über Advanced Slime Paper (ASP)**
- ASP ist ein Paper-Fork mit Hypixels Slime-Format. Kleine Welten werden als eine Datei bzw. ein
  DB-Eintrag gespeichert und laden in Millisekunden. Das ist ideal für „eine Welt pro Spieler“.
- **Risiko:** ASP ist ein **Fork** und hinkt Paper-Updates hinterher. Ein offizieller Build für die
  26er-Versionen ist **nicht bestätigt**, das muss vor Projektstart auf GitHub (InfernalSuite)
  geprüft werden.

**Option B (Fallback, nur Paper): normale Welten pro Spieler**
- `WorldCreator` mit leerem Generator (Void), Stadt aus Template einfügen, danach normal gespeichert.
- Laden und Entladen beim Join/Quit. Das ist langsamer (Weltladen ist teilweise synchron), daher
  **Ladebildschirm-Raum**: Der Spieler wartet kurz im Bahnhof-Interieur im Hub, eine Animation läuft,
  dann folgt der Teleport.
- Welten so klein wie möglich halten (WorldBorder, nur nötige Chunks).

**Option C (Fallback, skaliert am einfachsten): eine große „Städte-Welt“ mit Plot-Raster**
- Jede Stadt ist ein fester Bereich (z. B. 256×256 mit 512 Blöcken Abstand) in einer gemeinsamen Welt.
- Nichts muss geladen werden. Nachteil: keine eigene Zeit und kein eigenes Wetter pro Stadt
  (Workaround: `player.setPlayerTime()` / `setPlayerWeather()`, funktioniert pro Spieler!).

**Entscheidung in Phase 0**: Zuerst wird ASP für 26.3 geprüft. Gibt es keinen Build, wird
**Option C** gewählt (stabil, reines Paper, Zeit und Wetter pro Spieler sind trotzdem möglich).
Der `world`-Code wird hinter ein Interface `TownWorldProvider` gelegt, damit ein Wechsel später
möglich bleibt.

> **Umgesetzt in Version 0.2: Option C.** Alle Städte liegen in der Welt `pfotenhain_staedte`, jede
> in einer eigenen Zelle von 1024 × 1024 Blöcken. Statt Schematics erzeugt ein eigener
> Chunk-Generator jede Stadt aus ihrem Seed (Fluss, Wasserfälle, Teiche, Strand, Platz, Bahnhof).
> Nur Haus und Bahnhof werden beim Gründen gebaut; ein eigenes Haus geht als Strukturblock-Datei.
> Beim Join wacht der Spieler direkt vor seiner Haustür auf. Details: [STADT.md](STADT.md).

**Ablauf beim Join (unabhängig von der Option):**
1. Spieler joint über den Velocity-Proxy auf den Server und landet im **Bahnhof-Raum** (Hub).
2. Das Plugin lädt Spielerdaten aus der DB (asynchron).
3. Neuer Spieler: **Onboarding** (Name, Zeitzone, Stadtname, Auswahl aus 4 Stadt-Layouts als
   Vorschau). Danach wird die Stadt aus dem Template erzeugt.
4. Bekannter Spieler: Stadt laden bzw. Bereich vorbereiten, Tageswechsel-Logik ausführen
   (verpasste Tage simulieren: Unkraut, Bewohner-Umzüge, Blumen).
5. Teleport in die Stadt, Begrüßungs-Dialog.

**Speichern**: Blöcke speichert die Welt selbst. Spiel-Zustand (Inventar, Möbel-Metadaten,
Bewohner, Flags) liegt in der DB und wird bei Änderungen plus alle 5 Minuten und beim Quit gesichert.
**Backups** täglich.

### 5.4 Datenmodell (Auszug)
```
player(uuid, name, locale, timezone, platform, created_at, last_seen, currency, stamps, flags jsonb)
town(id, owner_uuid, name, template_id, seed, rating, charter, gate_mode, created_at)
town_villager(town_id, villager_id, house_pos, moved_in_at, friendship jsonb, memory jsonb)
town_project(town_id, project_id, pos, rotation, funded, completed_at)
house(owner_uuid, size_level, rooms jsonb, loan_remaining)
placed_furniture(id, town_id, item_id, world, x, y, z, rotation, room, data jsonb)
inventory(player_uuid, slot, item_id, amount, data jsonb)   # eigenes Inventar, nicht Vanilla
catalog(player_uuid, item_id, first_obtained)
museum(town_id, entry_id, donor_uuid, donated_at)
encyclopedia(player_uuid, creature_id, caught_count, best_size)
mail(id, to_uuid, from_uuid, subject, body, attachment jsonb, read, sent_at)
friend(player_a, player_b, best_friend, since)
pattern(id, owner_uuid, pixels bytea, palette, status, created_at)
quest_state(player_uuid, quest_id, state jsonb)
```

### 5.5 Eigenes Inventar?
Das Vanilla-Inventar ist für dieses Spiel ungeeignet (Stacks, Crafting, Rüstungsslots).
**Empfehlung:** Das Vanilla-Inventar wird zur **Taschen-Ansicht** umgebaut:
- Hotbar: Werkzeuge plus Schnellzugriff.
- Das Hauptinventar ist ein GUI (Chest-Menü mit Resourcepack-Hintergrund). Auf Bedrock bleibt es
  ein Chest-Menü, das funktioniert über Geyser.
- Crafting, Rüstungsslots und Offhand werden gesperrt. Kein Hunger, kein Schaden, kein Abbauen von
  Vanilla-Blöcken (alles läuft über eigene Logik).

> **Entschieden in Version 1.1:** Das Vanilla-Inventar bleibt, bekommt aber wie alle Truhenmenüs
> einen eigenen Hintergrund; Truhen und Fässer sehen ebenfalls anders aus. Oben in der Mitte zeigt ein
> Brettchen in der Bossbar Uhrzeit, Tag, Eicheln und Wetter. Seit Version 1.2 sind Dialogbox, Brettchen, Menüs
> und Schnellleiste hell, weich und ohne Rahmen, und Menüs zeigen nur die Felder, die man braucht.

### 5.6 Vanilla deaktivieren
- Gamerules: kein Mob-Spawning, kein Feuer, kein Mob-Griefing, kein Tageslichtzyklus
  (wir setzen die Zeit selbst), kein Wetterzyklus.
- Kein Hunger, kein Fallschaden. Blöcke sind nur über Werkzeug-Logik veränderbar (Adventure Mode +
  eigene Interaktionen).

---

## 6. Resourcepack-Pipeline (Java und Bedrock aus einer Quelle)

### 6.1 Quelle
```
resourcepack/src/
├── models/        # Blockbench-Projekte (.bbmodel)
├── textures/
├── fonts/         # Dialogbox, Icons, Portraits, Negative-Space
├── sounds/        # Brabbel-Silben, Musik, SFX (alles selbst gemacht/lizenziert)
├── lang/
└── items.yml      # Item-Definitionen: id, Modell, Material, Bedrock-Mapping
```

### 6.2 Build (Gradle-Task oder Skript)
1. **Java-Pack**: Modelle exportieren, Item-Definitionen über die `item_model`-Komponente
   (moderner Weg ohne CustomModelData), `assets/pfotenhain/items/*.json`, Fonts, Sounds.
   Ergebnis: ZIP und SHA-1.
2. **Bedrock-Pack**: Konvertierung (z. B. mit java2bedrock-Konverter bzw. eigenem Skript),
   Bedrock-Geometrie, Attachables, Texturen, Sounds.
3. **Geyser-Mappings**: `custom_mappings/pfotenhain.json` (Custom Items, Custom Blocks, falls genutzt).
4. Die Packs werden **automatisch ausgeliefert**:
   - Java: Das Plugin startet einen kleinen HTTP-Server oder nutzt CDN-Upload und sendet
     `player.setResourcePack(url, hash, required=true)` mit eigenem Prompt-Text.
   - Bedrock: Das Pack liegt im `packs/`-Ordner von Geyser.
5. CI (GitHub Actions) baut beide Packs bei jedem Push und prüft sie (z. B. fehlende Texturen).

### 6.3 Möbel technisch
- **Java**: `ItemDisplay`-Entity mit Custom-Modell plus `Interaction`-Entity (Klick/Hitbox) und
  optional Barrier-Blöcke für Kollision.
- **Bedrock**: Die Unterstützung für Display-Entities in Geyser ist **eingeschränkt**. Das ist ein
  **Tech-Spike in Phase 0!** Mögliche Fallbacks:
  1. Möbel als **Custom Blocks** (Geyser kann eigene Block-Mappings, Java nutzt dafür ungenutzte
     Blockstates wie Note-Block- oder Pilz-Block-Zustände).
  2. Möbel über Rüstungsständer mit Kopf-Item (alt, aber Bedrock-freundlich).
  Ergebnis des Spikes legt fest, welcher Weg **für beide Plattformen** genommen wird.

> **Entschieden in Version 0.7:** Java bekommt ein `ItemDisplay` mit dem 3D-Modell, je Block eine
> `Interaction` zum Klicken, Barrieren für feste Teile und Lichtblöcke für Lampen. Bedrock bekommt
> denselben Inhalt als eigene Blöcke (Fallback 1): Das Plugin schickt Bedrock-Spielern pro Möbelblock
> einen seltenen Notenblock-Zustand (seit 1.1 auch Zustände kalibrierter Sculk-Sensoren, die es in
> der Welt nicht gibt), und Geyser zeigt dafür einen eigenen Block mit der Geometrie dieses Blocks in
> dieser Drehung (`only_override_states`, damit echte Notenblöcke bleiben, wie sie sind). Die Welt selbst enthält nur Barrieren und Licht; beide Ansichten entstehen aus der
> gespeicherten Einrichtung der Stadt. Beide Pakete baut `tools/pack/moebel.py` aus derselben
> Beschreibung.

### 6.4 NPC-Modelle
- **Phase 1**: NPCs als **Spieler-Entities mit Furry-Skins** (64×64-Skins im anthro Stil). Das ist
  extrem kompatibel (Java und Bedrock), Skins sind leicht zu erstellen, Animationen bleiben einfach.
- **Phase 3 (optional)**: Echte 3D-Modelle (z. B. BetterModel) mit Ohren, Schweif und Animationen.
  Für Bedrock dann Skin-Fallback.

### 6.5 Asset-Mengen (grobe Schätzung bis Release 1.0)
| Asset | Anzahl |
|---|---|
| Möbel-Modelle | 200–300 (Sets à 8–12 Teile) |
| Kleidung / Cosmetics | 100+ |
| Kreaturen (Fische, Insekten, Meerestiere) als Modelle/Icons | ~145 |
| Fossilien / Kunst | ~80 |
| NPC-Skins | 12 Spezial + 40 Bewohner |
| UI-Glyphen (Fonts, Icons, Portraits mit Emotionen) | ~300 |
| Musik-Tracks (stündlich wechselnd, eigene!) | 24 + Event-Tracks |
| Brabbel-Stimmen-Silben | ~30 Grundsilben, per Pitch variiert |

> Das ist der **größte Aufwand** des Projekts, nicht der Code. Künstler:innen aus der
> Furry-Community gewinnen (Credits, Bezahlung oder Revenue-Share für Cosmetics).

---

## 7. Datapacks

### 7.1 Wozu?
Datapacks erledigen, was Daten statt Code ist, und werden über die **Paper Lifecycle-API**
(Datapack-Discovery im Plugin-Bootstrap) direkt mit dem Plugin ausgeliefert. Ein manuelles
Kopieren entfällt.

### 7.2 Inhalte
- **Jahreszeiten-Biome**: `pfotenhain:town_spring`, `..._summer`, `..._autumn`, `..._winter`
  (plus Strand- und Fluss-Varianten) mit eigenen **Gras-, Laub-, Wasser-, Himmels- und Nebelfarben**,
  eigenen Partikeln (Blütenblätter im Frühling, Schnee im Winter) und Hintergrund-Musik.
  Beim Saisonwechsel setzt das Plugin das Biom der Stadt (`setBiome`) und sendet die Chunks neu.
- **Advancements** für Errungenschaften und Tagebuch (eigener Reiter mit Icons).
- **Dimension-Type** für Städte (kein Bett-Explodieren, feste Umgebungslicht-Werte für Innenräume).
- **Tags** und Loot-Tables, wo sinnvoll.

### 7.3 Bedrock-Hinweis
Geyser stellt eigene Biome auf Bedrock nur eingeschränkt dar (Farben können abweichen).
Jahreszeiten auf Bedrock zusätzlich über **Blöcke** sichtbar machen (Schnee-Layer, Laub-Varianten).
Gameplay hängt nie nur an Biom-Farben.

---

## 8. Bedrock-Support: Checkliste pro Feature

Jedes Feature braucht vor dem Merge ein Häkchen bei:
- [ ] Funktioniert mit Touch-Steuerung (kein Shift+Rechtsklick-Zwang, keine Pixel-genauen Klicks)
- [ ] UI hat einen Forms- oder Chest-Menü-Fallback
- [ ] Modelle und Texturen sind im Bedrock-Pack und den Geyser-Mappings
- [ ] Sounds funktionieren (Sound-Namen in beiden Packs)
- [ ] Getestet mit einem echten Bedrock-Client (Handy + Konsole/PC)

Bekannte Problemzonen: Display-Entities, Java-Font-Tricks (negative Spaces), Dialog-API, Shader,
Biom-Farben, Inventar-Titel-Grafiken.

---

## 9. Server und Betrieb
- **Hosting**: Für den Anfang ein Root-Server/VPS mit 8–16 GB RAM. Velocity plus ein Paper-Backend
  reicht für ~50–100 gleichzeitige Spieler (abhängig vom Welten-Modell).
- **Skalierung später**: mehrere Paper-Backends. Jede Stadt „wohnt“ auf einem Backend, der Proxy
  leitet Besucher dorthin. Das funktioniert nur sauber mit Slime-Welten bzw. Option C mit Sharding.
  Daher DB von Anfang an zentral und Redis für Cross-Server-Nachrichten (Briefe, Freundesstatus).
- **Monitoring**: Spark-Profiler, Prometheus und Grafana (TPS, Speicher, Ladezeit der Städte).
- **Backups**: DB-Dumps und Welt-Snapshots täglich, 14 Tage aufbewahrt.
- **Moderation**: Chat-Filter, Report-Befehl, Admin-Panel (später web), Muster-Prüfung.
- **Update-Strategie Paper 26.3 → 26.4**: Nur Paper-API und keine NMS-Abhängigkeiten. Bei Updates
  zuerst einen Test-Server mit Welt-Kopie aufsetzen (Paper warnt: Welten lassen sich nach einem
  Upgrade **nicht** downgraden!).

---

## 10. Roadmap

> **Stand (Dezember 2026):** Version 0.1 (Echtzeit, Jahreszeiten, Wetter, Musik, Ambiente, Dialoge,
> 13 Figuren), Version 0.2 (eigene Städte, Angeln, Insekten, Fossilien, Eicheln, zwei Läden,
> Museum), Version 0.3 (12 Nachbarn mit Häuschen, Tagesablauf, Geschenken, Wünschen und
> Freundschaft) und Version 0.4 (Innenräume zum Einrichten und Tapezieren, Hausausbau in acht
> Stufen mit Kredit, Pennys Bank mit Zinsen, Sitzen, Abgleich der Dateien bei Updates) und
> Version 0.5 (Briefkasten, Ottos Post mit Briefen an Spieler und Nachbarn, Kirschblütenfest,
> Laternenfest, Geschenketag, Neujahrsfeuerwerk, Geburtstage), Version 0.6 (Stadtprojekte mit
> Spenden und Bauschild, Stadttafel, Stadt-Charta, Miras täglicher Stadtbericht, Treibgut) und
> Version 0.7 (39 eigene Möbel in acht Sets für Java und Bedrock, Momos Möbelecke, Möbelkatalog mit
> Bestellung per Post), Version 0.8 (24 Nachbarn mit acht Charakteren, Lieblingsmöbel,
> Erinnerungen, Lieblingswörter zum Beibringen, Umzüge mit Zustimmung, Abschiedsbrief und Postkarte)
> und Version 0.9 (die Lindengasse mit Wilmas Imkerei, Zaras Schatzkarten, Sashas Atelier und Elios
> Café Gemächlich, 48 Möbel in zehn Sets) sind umgesetzt, ebenso Version 1.0: die Wolkeninsel mit
> Greta, die Möbelsets Hobbyzimmer und Flohmarkt, 16 neue Nachbarn (zusammen 40), Hausbesuche mit
> Haus-Bewertung, das Tagebuch, die Wettbewerbe (Riesenkürbis, Glühwürmchen-Nacht), der
> Muster-Designer mit Musterbuch und das Melden mit Übersicht für Admins. Version 1.1 setzt um, was nach
> dem ersten Spielen auf einem echten Server aufgefallen ist (siehe [Version 1.1](#version-11)), und
> Version 1.1.1 behebt, was der Test von 1.1 auf einem echten Paper-Server gezeigt hat. Version 1.2 zeichnet
> Gespräche, Brettchen, Menüs und Symbole neu (siehe [Version 1.2](#version-12)). Was noch fehlt, ist das Spielen
> mit mehreren Leuten und mit Bedrock.

### Der Weg zu 1.0

Die Phasen unten waren die erste Schätzung. Gebaut wird in Versionen, und die letzten beiden sehen
so aus. Drei Ideen aus Abschnitt 3 ändern sich dabei bewusst, weil sie zu nah an bekannten Spielen
lagen: Statt einer Honig-Börse mit Wochenkursen gibt es eine Imkerei, statt gefälschter Kunst
Schatzkarten, und Porträts verschenken die Nachbarn nicht selbst, sondern Sasha malt sie.

**Version 0.9 „Lindengasse“**: die gemeinsame Einkaufsstraße für alle.
- **Die Gasse.** Eine eigene Welt (`pfotenhain_lindengasse`), die das Plugin selbst erzeugt und
  bebaut: eine gepflasterte Gasse mit Linden, Laternen, Blumenkästen und Bänken, in der Mitte der
  Lindenplatz mit der alten Linde, im Westen der Bahnhof, im Osten Gretas Ballonwiese, ringsum Wald
  und ein Bach. Die Häuser sind Baupläne in `lindengasse.yml` (Format wie `projekte.yml`), Admins
  können sie ändern und neu bauen lassen. Die Figuren der Gasse stehen von selbst an ihren Plätzen.
  Reisen über den Fahrplan und `/pfote lindengasse`. Es gelten dieselben gemütlichen Regeln wie in den
  Städten, dazu Jahreszeiten, Wetter und das Stück „Lindengasse“.
- **Wilmas Imkerei.** Bienenkästen für die eigene Stadt (ein Möbel für draußen). Sie füllen sich
  täglich mit Honig, mehr bei vielen Blumen ringsum, weniger bei Regen, im Winter ruhen die Bienen.
  Die Sorte richtet sich nach den Blüten in der Nähe (sechs Sorten). Jede Woche hat Wilma eine
  Bestellung („vier Gläser Fliederhonig für …“), die man mit eigenem Honig erfüllt. Kiko kauft Honig
  an, und die Nachbarn freuen sich darüber.
- **Zaras Schatzkarten.** Zara kommt an zwei Tagen pro Woche (für alle dieselben). Ihre Karten zeigen
  eine Skizze der eigenen Stadt mit einem Kreuz; mit der Karte in der Hand verrät die Anzeige
  „kalt … warm … heiß“, gegraben wird mit der Schaufel. In der Truhe liegt ein Stück des Möbelsets
  „Fernweh“, das es nur so gibt, ein Beutel Eicheln oder etwas „fast Echtes“ mit Augenzwinkern.
- **Sashas Atelier.** Accessoires für den Kopf mit eigenen 3D-Modellen (Hüte, Mützen, Brillen,
  Ohrenreifen), angezogen wie ein Helm. Dazu Porträts: Sasha malt Nachbarn, mit denen man beste
  Freunde ist, als Bild für die Wand; es kommt mit der Post.
- **Café Gemächlich** mit einer neuen Figur, Elio (Faultier). Getränke mit sanfter Wirkung für eine
  Weile, die an vorhandene Spielsysteme anknüpfen (z. B. schneller laufen, Fische beißen schneller,
  Nachbarn plaudern lieber), dazu eine Karte je nach Jahreszeit. Elio merkt sich das Lieblingsgetränk.
- **Greta** wartet mit dem Ballon auf der Wiese; geflogen wird ab 1.0.

> **Umgesetzt in Version 0.9**, wie oben beschrieben. Dazu kam beim Bauen: Zaras Tage und Elios
> Mittagsschlaf (13 bis halb drei) stehen auf Schildern in der Gasse; am Schwarzen Brett hängen
> Wilmas Bestellung und Zaras Tage, auf der Tafel vor dem Café das Getränk der Jahreszeit. Nach drei
> Lieferungen schenkt Wilma eine Wabenlampe. Die Truhen bringen sechs Fernweh-Möbel und acht „fast
> echte“ Fundstücke. Sasha hat zwölf Accessoires und malt alle 24 Nachbarn. Elio hat acht Getränke
> (vier immer, eins je Jahreszeit) mit Wirkungen auf Laufen, Springen, Sehen im Dunkeln, Angeln,
> Insekten, Freundschaft, Grabstellen, Treibgut, Schatzkarten und Kikos Ankauf, dazu eine Stempelkarte
> und „das Übliche“. Für Bedrock tragen alle Gegenstände ihre Stapelgröße in der Geyser-Zuordnung.

**Version 1.0**: Abschluss der Roadmap.
- **Wolkeninsel mit Greta**: Ausflüge für 1 bis 4 Spieler in eine eigene Inselwelt, mit neuen
  tropischen Fischen und Insekten und einer gemeinsamen Aufgabe pro Ausflug.
- **Muster-Designer** bei Sasha: Web-Editor auf dem eingebauten Webserver (Einmal-Code), Muster
  32 × 32 als Kartenbild im Rahmen, geteilte Muster gehen durch eine Prüfliste der Admins.
- **Wettbewerbe** in eigenen Formaten, z. B. ein Riesenkürbis im Herbst und eine Glühwürmchen-Nacht,
  in der alle zusammen die Lindengasse erleuchten.
- **Tagebuch**: Es schreibt die schönsten Momente selbst mit; Kapitel dienen als Errungenschaften.
- **40 Nachbarn** (16 neue) und eine **Haus-Bewertung**, bei der Nachbarn zu Besuch kommen und sagen,
  was ihnen gefällt.
- **Feinschliff**: Moderation (Melden, Übersicht für Admins), Leistung, Doku.

So wird 1.0 gebaut (Stand der Planung, Dezember 2026):

1. **Wolkeninsel.** Eine eigene Welt (`pfotenhain_wolkeninsel`), die das Plugin selbst anlegt. Ein
   eigener Generator erzeugt dort viele kleine Atolle über einem Wolkenmeer, jedes aus seiner Nummer
   und damit immer gleich: ein Ring aus Strand und Wiese mit Palmen, in der Mitte eine türkise Lagune,
   dazu ein Quellteich, ein Steg und Gretas Landeplatz. Spieler können dort nichts abbauen, also
   bleiben die Inseln unverändert und werden einfach wiederverwendet; ändert sich der Generator, zieht
   er auf neue Plätze weiter. Über den Wolken ist immer schönes Wetter, es gelten die gemütlichen
   Regeln, es läuft das Stück „Wolkeninsel“.
   - **Abflug:** Greta in der Lindengasse verkauft die Fahrt (Preis einstellbar, einmal pro Spieltag).
     Wer zuerst bucht, eröffnet eine Fahrgemeinschaft; 30 Sekunden lang können bis zu drei weitere
     Spieler mitbuchen, dann hebt der Ballon ab.
   - **Auf der Insel** wartet Greta neben dem gelandeten Ballon. 20 neue Tiere leben nur hier (zehn
     Fische in Lagune und Teich, zehn Insekten), ganzjährig, aber mit Tag und Nacht.
   - **Gemeinsame Aufgabe**, je Fahrt eine von dreien: Gretas verlorene Federn einsammeln, zusammen
     Inselfische fangen oder Inselinsekten zählen. Die Menge richtet sich nach der Gruppengröße, der
     Stand steht in einer Leiste oben. Geschafft: Eicheln für alle und ein Stück aus dem neuen
     Möbelset „Wolkeninsel“, das es nur so gibt.
   - **Heimflug** jederzeit bei Greta oder spätestens nach der Flugzeit (einstellbar). Wer abstürzt,
     den Server verlässt oder von der Insel fällt, landet sicher wieder bei Greta.
   - **Stand:** umgesetzt, mit 32 Inseln, Gretas Federn als dritter Aufgabe neben Fischen und
     Insekten und sechs Möbeln im Set „Wolkeninsel“ (siehe [STADT.md](STADT.md#die-wolkeninsel-version-10)).
2. **16 neue Nachbarn** (zwei je Charakter, also 40), mit Skins, Lieblingsmöbeln, Geburtstagen und
   Lieblingswörtern. **Haus-Bewertung:** Nachbarn, mit denen man befreundet ist, kann man zu sich
   einladen. Sie schauen sich die Einrichtung an (Menge, Vielfalt, ganze Sets, Licht, Pflanzen,
   Lieblingsmöbel) und sagen in ihrem eigenen Ton, was ihnen gefällt; dazu gibt es Pfoten wie beim
   Stadtbericht.
   - **Stand:** Die Lieblingsmöbel der Neuen sind fertig: 16 Möbel in den Sets Hobbyzimmer und
     Flohmarkt bei Momo (zusammen 70 Möbel in 13 Sets). Das Grammophon spielt einen eigenen
     kleinen Walzer, das Schlagzeug einen Trommelwirbel, und unter dem Mikroskop liegt jedes Mal
     etwas anderes. Die 16 Nachbarn sind eingezogen, mit eigenen Skins, Porträts bei Sasha,
     Geburtstagen und Lieblingswörtern. Die Haus-Bewertung ist umgesetzt: Einladungskarte bei Kiko,
     der Gast geht zum Haus, macht einen Rundgang durch alle Zimmer (Wege um die Möbel herum,
     Dachboden und Keller über die Leiter) und vergibt Pfoten nach Menge, Vielfalt, Stil, Licht und
     Pflanzen je Zimmer, mit einer Pfote mehr für Lieblingsmöbel und Lieblingssets (siehe
     [STADT.md](STADT.md#nachbarn-zu-besuch-version-10)).
3. **Tagebuch.** Ein Buch, das jede Gründer:in bekommt und das sich selbst schreibt: erste Fänge,
   Rekorde, Feste, Freundschaften, Ballonfahrten. Kapitel wie „Angelglück“ oder „Gute Nachbarschaft“
   schalten sich frei, wenn man genug erlebt hat. Lesbar als echtes Buch, auch auf Bedrock.
   - **Stand:** Umgesetzt. Neue Arten, Rekorde, Einzüge, Freundschaften, Hausbesuche, Ballonfahrten,
     Feste, Geburtstage und Briefe kommen als Einträge hinein; zwölf Kapitel schlagen sich auf, frühere
     Erfolge zählen mit. Das Buch hat Titel, Inhaltsverzeichnis mit Fortschritt, eine Seite je Kapitel
     und die Einträge nach Tagen (siehe [STADT.md](STADT.md#das-tagebuch-version-10)). Statt
     Advancements ist es ein signiertes Buch, weil das auf beiden Plattformen gleich aussieht.
4. **Wettbewerbe.** Im Herbst der **Riesenkürbis**: Samen bei Wilma, täglich gießen, am Wiegetag in
   der Lindengasse wiegen, Plätze mit Preisen und Briefen. Im Sommer die **Glühwürmchen-Nacht**: Alle
   lassen gefangene Glühwürmchen an der alten Linde frei, und mit jedem Zwischenziel leuchtet die Gasse
   heller.
   - **Stand:** Umgesetzt als zwei Feste in `feste.yml` (Kürbiswiegen am 25. Oktober, Glühwürmchen-Nacht
     am 24. Juni). Samen gibt es 54 Tage vorher, Wilma und Elio laden per Brief ein. Der Kürbis wächst
     aus echten Kürbisblöcken in vier Stufen bis 3 × 3 × 3, mit Bonus für tägliches Gießen; wer nicht
     täglich gießt, bleibt deutlich kleiner. Ausgewertet wird zwölf Stunden nach dem Fest, damit andere
     Zeitzonen mitfeiern können. Die Glühwürmchen-Nacht leuchtet in vier Stufen von der Krone bis über
     die ganze Gasse. Für Admins gibt es einen Probelauf, der nie für den echten Wettbewerb zählt (siehe
     [STADT.md](STADT.md#wettbewerbe-version-10)). Aus dem „Großen Angelpokal“ aus Abschnitt 3.10
     wurden in Version 1.1 die wöchentlichen Naturtage (siehe [STADT.md](STADT.md#naturtage-version-11)).
5. **Muster-Designer** bei Sasha: Einmal-Code, Editor im Browser (eingebauter Webserver), Muster als
   Kartenbild für Rahmen; geteilte Muster erst nach Freigabe durch Admins im Musterbuch.
   - **Stand:** Umgesetzt. Sasha gibt einen Code aus sechs Zeichen und schickt den Link in den Chat.
     Die Leinwand (`/muster/` auf dem Webserver des Ressourcenpakets) hat Stift, Füllen, Radierer,
     Pipette, Spiegeln, Raster, Zurück und Vor und malt mit den 244 Kartenfarben plus „durchsichtig“.
     Gedruckt wird eine Karte (32 × 32 Punkte, jeder 4 × 4 Kartenpunkte groß), die immer die aktuelle
     Fassung zeigt. Steckt sie in einem Rahmen, wird der Rahmen unsichtbar, außer man schleicht.
     Geteilte Muster prüfen Admins auf einer eigenen Seite im Browser oder mit Befehlen. Das Musterbuch
     zeigt die geprüfte Fassung, und Sasha schreibt zu jeder Entscheidung einen Brief. Die Leinwand
     liefert nur feste Seiten aus und nimmt nur kleine Formulare mit gültigem Code an. Falsche Codes
     und zu viele Anfragen bremst sie pro Adresse (siehe [STADT.md](STADT.md#der-muster-designer-version-10)).
     Kleidung und Flaggen mit Mustern bleiben eine Idee für später.
6. **Feinschliff:** Melden (Spieler und Muster) mit Übersicht für Admins, Leistung prüfen, Doku,
   Release 1.0.
   - **Stand:** Umgesetzt. `/pfote melden` (Menü mit Köpfen und Mustern, Gründe zum Anklicken, auch
     direkt mit eigenen Worten), höchstens fünf offene Meldungen pro Person, nichts doppelt.
     Admins bekommen Hinweise und haben die Übersicht `/pfote meldungen` mit Hinreisen, Vorschau,
     „Muster entfernen“ und „Erledigt“; danach bedankt sich Mira per Brief (siehe
     [STADT.md](STADT.md#melden-version-10)). Die Leistung ist im Code geprüft und seit 1.1.1 auf einem
     echten Server gemessen (siehe [ENTWICKLUNG.md](ENTWICKLUNG.md#leistung)). Ein Chat-Filter bleibt eine
     Idee für später.

### Version 1.1

Version 1.0 wurde auf einem echten Server gespielt. Aus der Rückmeldung wurden diese Schritte, alle
umgesetzt (was sie im Spiel bedeuten, steht im [README](../README.md) und in [STADT.md](STADT.md)):

1. **Schutz und Fehler:** Draußen baut man nur Eigenes ab, Admins bauen im Baumodus, Schilder sind lesbar,
   Wasser friert nicht zu, das Tagebuch lässt sich nicht verlieren, Tiere stapeln sich nicht.
2. **Zwei Sprachen:** Englisch als Standard, Deutsch einstellbar.
3. **Ein Zentrum statt zwei:** Die Lindengasse nimmt Laden, Museum, Post und Bank auf, das alte Dorf fällt
   weg. Jede Stadt bekommt ein Rathaus, das die meisten Befehle ersetzt.
4. **Ankommen:** Stadtwahl mit Miras Stadtplan, eigener Stadtname, Gründungsbaum, Rundflüge mit der Kamera
   und die ersten Schritte.
5. **Schönere Städte:** Haine, Wiesen, Findlinge, Trampelpfade, grüneres Gras und der Dampfzug.
6. **Garten:** Obstbäume mit Heimatfrucht, Bäume fällen, Wege legen, Garten-Set, Geisterbild beim Abstecken.
7. **Nachbarn:** eigene Zimmer hinter jeder Tür, Schlafen, Klingel und Türschild, Licht in den Fenstern,
   Geburtstage zum Herausfinden.
8. **Tiere:** Fische und Insekten als 3D-Modelle, die sich bewegen, und Angeln mit Drill.
9. **Oberfläche:** Brettchen mit Uhrzeit und Eicheln, eigene Menüs, Truhen und Fässer, Tapeten, leuchtende
   Laternen, neues Packbild.
10. **Musik:** weiche Wechsel, Meer und Fluss aus Richtung des Wassers, drei Disco-Stücke.
11. **Gemeinsam:** Naturtage mit Siegertafel und Pokalen, der Sternenkeller am Wochenende.

**Version 1.1.1** kam nach dem Test auf einem echten Paper-26.3-Server (frisch und als Update von 1.0.0 und
1.1.0): 41 Funde, fast alle behoben, von schwebendem Schilf über verlorene Briefe bis zu Gesprächen, die
mitten im Satz umblätterten. Die Liste steht im [README](../README.md), wie so ein Test abläuft, in
[ENTWICKLUNG.md](ENTWICKLUNG.md#test-auf-einem-echten-server).

### Version 1.2

Die Oberfläche von 1.1 sah mit Holzrahmen, Papierlinien und Pfoten nach Baukasten aus. 1.2 zeichnet sie neu:

1. **Gespräche:** Sprechblase statt Rahmen, Namensschild und Streifen in der Farbe der Figur, eine runde Schrift,
   Antworten auf einem gelben Band, keine Pfoten mehr.
2. **Brettchen:** ein helles Schild, dessen Streifen mit der Tageszeit die Farbe wechselt.
3. **Menüs:** Namensschild, nur noch benutzte Felder, große Kacheln, 44 neue Symbole und die Gesichter der
   Nachbarn. Truhen, Inventar, Werkbank, Schnellleiste und Hinweise passen dazu.
4. **Schrift:** dieselben Buchstaben auch in Menüs, Chat und Schildern (abschaltbar).

Ideen für später: eine Sprache je Person (bei Schildern und Gegenständen schwierig), Kleidung und Flaggen
mit Mustern, ein Chat-Filter, eine Stadt abgeben oder umziehen.

### Phase 0: Tech-Spikes (2–4 Wochen) ⚠️ Zuerst!
Ziel: die riskanten Fragen klären, **bevor** Inhalte gebaut werden.
1. ASP für 26.3 verfügbar? Wenn nicht: Option C (Plot-Raster) prototypen. Ladezeiten messen.
2. Möbel-Darstellung auf Bedrock: Display-Entity vs. Custom-Block vs. Rüstungsständer.
3. Dialogbox auf Java (Font-UI + Schreibmaschine + Sounds) und Bedrock (Cumulus Forms).
4. Resourcepack-Pipeline: **ein** Möbelstück und **ein** Werkzeug automatisch für beide Plattformen bauen.
5. NPC mit Furry-Skin, der läuft, schaut und auf Klick einen Dialog startet, auf beiden Plattformen.
6. Saison-Biom aus dem Datapack, zur Laufzeit wechselbar.

**Ergebnis:** Entscheidungsdokument plus lauffähiger Prototyp.

### Phase 1: Vertical Slice / MVP (2–3 Monate)
- Onboarding, eigene Stadt aus **1 Template**, Zelt, dann Haus Stufe 1.
- Mira (Tutorial), Kiko & Momo (Laden), 3 Bewohner.
- Eicheln, Verkaufen, Kaufen, Kredit.
- Angeln (10 Fische), Insekten (10), Graben (Fossilien, 5).
- Möbel platzieren (20 Möbel), Katalog.
- Echtzeit-Uhr und Tageswechsel.
- Besuche bei Freunden (Gast-Modus).
- Java **und** Bedrock spielbar.
- **Geschlossene Alpha** mit 10–20 Testern.

### Phase 2: Inhalt und Tiefe (3–4 Monate)
- Museum, 4 Templates, Bewohner-Pool 20, Freundschaft, Gefallen, Umzüge.
- Lindengasse-Hub mit 3 Läden, Post/Briefe, Bank.
- Jahreszeiten und Wetter, die ersten 3 Feiertage.
- Stadtprojekte (10) und Charta.
- Haus-Ausbau komplett, Haus-Bewertung.
- **Offene Beta**.

### Phase 3: Release 1.0 (2–3 Monate)
- Volle Kreaturen-Liste, 40 Bewohner, alle Spezial-NPCs.
- Wolkeninsel, Honighandel, Wettbewerbe.
- Muster-Designer (Web-Editor + Map-Anzeige).
- Postkarten-Besuche.
- Polishing, Balancing, Performance, Moderations-Tools.

### Phase 4: Live-Betrieb
- Saisonale Events, neue Möbel-Sets und Bewohner.
- Optional: 3D-NPC-Modelle, Cosmetic-Shop (EULA-konform), Web-Stadtkarte.

> Zeiten gelten für ein kleines Team (1–2 Devs, 2–3 Artists). Alleine dauert es entsprechend länger.
> Am wichtigsten ist **Phase 0 nicht zu überspringen**.

---

## 11. Team und Rollen (ideal)
- **Plugin-Dev (Java)**: Kernsysteme.
- **Technical Artist**: Resourcepack-Pipeline, Bedrock-Konvertierung, Fonts/UI.
- **3D-Artist / Pixel-Artist**: Blockbench-Modelle, Texturen, Skins.
- **Builder**: Stadt-Templates, Lindengasse, Stadtprojekte (Schematics).
- **Writer**: Dialoge, Persönlichkeiten, Lokalisierung.
- **Sound/Musik**: Brabbel-Stimmen, Musik.
- **Community/Moderation**.

---

## 12. Risiken

| Risiko | Wahrscheinlichkeit | Gegenmaßnahme |
|---|---|---|
| ASP nicht für 26.x verfügbar | mittel | Option C (Plot-Raster, reines Paper) |
| Display-Entities auf Bedrock unzureichend | hoch | Spike in Phase 0, Custom-Blocks als Fallback |
| Asset-Menge überfordert das Team | hoch | MVP klein halten, Möbel in Sets, Community-Artists |
| Minecraft-Update bricht Resourcepack-Format | mittel | Pipeline generiert Packs, Formatversion zentral pflegen |
| IP-Probleme | niedrig, wenn Abschnitt 0 befolgt wird | Namen, Figuren und Assets regelmäßig gegenprüfen |
| Wirtschaft inflationiert | mittel | Zentrale Preis-Config, Senken, Telemetrie |
| Moderation (junge Community, Muster, Chat) | mittel | Filter, Reports, Prüf-Queue von Anfang an |
| Performance bei vielen Städten | mittel | Welten entladen, Entities sparsam, Spark-Profiling |

---

## 13. Offene Entscheidungen (für dich)
1. **Name des Spiels**: „Pfotenhain“ behalten oder etwas anderes? (Seit 1.1 trägt jeder Server seinen
   eigenen Namen bei `stadt.name` ein; so heißen nur noch Plugin, Pakete und Ordner.)
2. **Welten-Modell**: Erst nach dem Phase-0-Spike entscheiden (siehe 5.3).
3. ~~**Sprache**: nur Deutsch, oder von Anfang an Deutsch und Englisch?~~ Beide, seit Version 1.1.
4. **Server-Größe**: privater Freundeskreis oder öffentlicher Server? Davon hängen Skalierung,
   Moderation und Monetarisierung ab.
5. **Altersfreigabe / Zielgruppe**: SFW-only (dringende Empfehlung, auch wegen Minecraft-Richtlinien).
6. **Team**: Wer macht Art, Builds und Musik?
7. **Open Source oder closed?**

---

## 14. Nächste konkrete Schritte
1. Gradle-Projekt mit Modul-Skelett anlegen (Paper 26.3 API, Java 25).
2. Lokale Testumgebung: Velocity, Paper, Geyser, Floodgate per Docker Compose.
3. Phase-0-Spikes 1–6 abarbeiten, Ergebnisse in `docs/spikes/` dokumentieren.
4. Figuren-Steckbriefe (Abschnitt 3.7) ausarbeiten und erste Skins in Auftrag geben.
5. Stil-Guide für Art (Farbpalette, Proportionen, UI-Look) festlegen. Bewusst **eigener** Stil!
