# Eigene Stadt, Nachbarn, Zuhause, Läden, Museum, Post, Feste, Stadtprojekte, Möbel, die Lindengasse, die Wolkeninsel, Wettbewerbe und der Sternenkeller (Version 0.2 bis 1.1)

Mit Version 0.2 wird Pfotenhain zum Spiel: Jeder bekommt seine eigene kleine Stadt, sammelt Fische,
Insekten und Fossilien, verdient damit Eicheln und füllt gemeinsam mit den anderen das Museum.
Mit Version 0.3 ziehen Nachbarn ein, die in der Stadt leben, plaudern, sich über Geschenke freuen
und mit der Zeit gute Freunde werden. Mit Version 0.4 wird das eigene Haus zum Zuhause: Man kann es
betreten, einrichten und tapezieren, Bruno baut es in sieben Schritten aus, und bei Penny gibt es
ein Sparkonto und den Kredit dafür. Mit Version 0.5 kommt Post: Vor jedem Haus steht ein
Briefkasten, Otto bringt Briefe von Freunden, Figuren und Nachbarn, und übers Jahr wird gefeiert,
an Festen und an Geburtstagen. Mit Version 0.6 gestaltet die Gründer:in die Stadt: An der Stadttafel
steckt sie Bauprojekte ab, alle spenden Eicheln dafür, und am nächsten Tag steht die Brücke, der
Brunnen oder die Laterne. Eine Stadt-Charta gibt der Stadt eine Regel, und Mira zählt jeden Morgen
nach, wie schön die Stadt geworden ist. Mit Version 0.7 kommen eigene Möbel: 39 Stücke in acht Sets
mit eigenen 3D-Modellen, die man aufstellt, dreht, an- und ausschaltet und auf die man sich setzt.
Was man einmal hatte oder bei anderen gesehen hat, steht in Momos Möbelkatalog und lässt sich
nachbestellen. Mit Version 0.8 werden es 24 Nachbarn mit zwei neuen Charakteren, verträumt und
neugierig. Jeder bringt ein Lieblingsmöbel mit, erinnert sich an schöne Geschenke und lässt sich von
guten Freunden ein neues Lieblingswort beibringen. Manchmal möchte auch jemand weiterziehen, aber nur,
wenn die Gründer:in einverstanden ist. Mit Version 0.9 öffnet die Lindengasse, eine Einkaufsstraße für
alle: Wilma bringt Bienenkästen für die eigene Stadt, Zara verkauft an zwei Tagen pro Woche
Schatzkarten, Sasha hat Hüte, Brillen und Porträts, und im Café Gemächlich macht Elio Getränke, die
eine Weile lang etwas Schönes bewirken. Mit Version 1.0 hebt Gretas Heißluftballon ab: Bis zu vier
Spieler fliegen zusammen zur Wolkeninsel, lösen dort eine gemeinsame Aufgabe und finden zwanzig Tiere,
die es nur über den Wolken gibt. Dazu ziehen 16 neue Nachbarn herum, fünf gibt es jetzt von jedem
Charakter, und Momo verkauft die Möbelsets Hobbyzimmer und Flohmarkt, aus denen ihre Lieblingsmöbel
stammen. Wer mag, macht bei zwei Wettbewerben mit: Im Herbst zieht man für Wilmas Kürbiswiegen einen
Riesenkürbis groß, und in der Glühwürmchen-Nacht bringen alle zusammen die Lindengasse zum Leuchten.
Mit Version 1.1 ist jede Woche Naturtag, abwechselnd zum Angeln und zum Insektenfangen, mit einer
Siegertafel am Lindenplatz und Pokalen von Dr. Tamsin, und freitags und samstags abends öffnet unter
der Lindengasse der Sternenkeller, in dem DJ Lux auflegt.

![Drei Städte aus verschiedenen Seeds](bilder/staedte.png)

*Drei zufällige Städte, wie sie bis Version 1.0 entstanden (Kartenvorschau aus den Tests): Wald ringsum,
oben die Anhöhe mit Quelle und Bahnhof, ein Fluss mit zwei Wasserfällen und Brücken, Teiche, der
Dorfplatz mit dem großen Baum, das eigene Haus (rot), die eingezäunten Grundstücke der Nachbarn
(orange), Strand und Meer. Die weiße Linie ist die Stadtgrenze. Wie neue Städte aussehen, zeigt
[Natur in neuen Städten](#natur-in-neuen-städten-version-11).*

## So spielt sich das

1. **Ankommen.** Beim ersten Besuch fliegt die Kamera einmal über die Lindengasse (siehe
   [Rundflüge](#rundflüge-und-erste-schritte-version-11)), dann begrüßt dich Mira am Bahnhof. Am Ende
   fragt sie, ob sie dich für eine eigene Stadt eintragen soll. Später geht das bei ihr über „Meine
   eigene Stadt“ oder mit `/pfote stadt gruenden`.
2. **Eine Gegend aussuchen.** Mira gibt dir einen [Stadtplan](#die-stadtwahl-version-11) in die Hand.
   Darauf blätterst du durch Gegenden, bis dir eine gefällt, und gibst deiner Stadt einen Namen.
3. **Umziehen.** Der [Zug](#mit-dem-zug-reisen-version-11) bringt dich in deine neue Stadt, und die
   Kamera fliegt einmal über alles bis vor deine Haustür. Mira ist heimlich mitgefahren und erzählt dir
   den Rest. In deinem Haus stehen schon ein Bett und eine Werkbank, und im Fass neben der Tür liegt ein
   Umzugsgeschenk: Angel, Netz, Schaufel, etwas Brot und zwei Möbel, ein Baumstammhocker und eine
   Sturmlaterne. Dazu kommen 1.000 Eicheln Startgeld. Alles lässt sich in der `config.yml` einstellen.
   Auf dem Dorfplatz hat Mira einen [Gründungsbaum](#der-gründungsbaum-version-11) gepflanzt, die
   Gießkanne dafür hast du dabei. Nicht weit vom Haus wartet eine kleine
   [Obstwiese](#obstbäume-version-11) mit der Heimatfrucht deiner Stadt, und im Tagebuch stehen deine
   ersten Schritte.
4. **Sammeln.**
   - **Obst** hängt an den Bäumen der Obstwiese. Ein Rechtsklick auf einen Baum pflückt eine Frucht,
     und nach zwei Tagen ist sie nachgewachsen. Aus einer Frucht wird in fünf Tagen ein neuer Baum.
   - **Angeln** mit der Angel in Fluss, Teich oder Meer. Was anbeißt, hängt vom Gewässer, vom Monat,
     von der Uhrzeit und vom Wetter ab. Der Fisch schwimmt sichtbar heran, und hat er angebissen, wird
     er [gedrillt](#angeln): einholen, solange er ruht, locker lassen, wenn er zieht. Manchmal hängt
     auch nur ein alter Stiefel am Haken.
   - **Insekten** krabbeln und flattern in deiner Nähe herum, an Blumen, Bäumen, am Wasser und nachts
     an Laternen, jedes auf [seine Art](#insekten). Mit dem Netz in der Hand fängst du sie per Links-
     oder Rechtsklick. Wer rennt, verscheucht sie!
   - **Fossilien** liegen jeden Tag an anderen Stellen in deiner Stadt unter kleinen Erdhügeln.
     Ausgraben kannst du sie mit der Schaufel (Rechts- oder Linksklick).
5. **Verkaufen und einkaufen.** Kiko kauft dir Fische, Insekten, Fossilien, Obst und mehr ab. Bei ihm
   gibt es Werkzeug, Laternen, Baustoffe und Kleinkram, bei Momo nebenan Möbel, bei Juniper
   Setzlinge, Blumen, Samen, Obst aus anderen Gegenden und Möbel für den Garten. Netz, Angel,
   Schaufel, Axt und Pflasterkelle sind immer im Angebot, der Rest wechselt jeden Tag.
6. **Das Museum füllen.** Dr. Tamsin bestimmt deine Fossilien und nimmt Spenden an. Jede Art wird
   einmal ausgestellt, mit dem Namen der Person, die sie gespendet hat. Das Museum gehört allen auf
   dem Server.
7. **Nachbarn kennenlernen.** Drei Nachbarn ziehen gleich mit dir ein, danach alle paar Tage noch
   jemand. Sprich jeden Tag mit ihnen, mach ihnen ein Geschenk und erfülle ihre kleinen Wünsche. Gute
   Freunde fragen dich irgendwann nach einem neuen Lieblingswort.
8. **Einrichten und ausbauen.** Durch die Haustür geht es hinein. Dort stellst du Möbel auf und
   tapezierst. Was du einmal hattest, bestellst du in Momos Möbelkatalog nach. Wird es zu eng, baut
   Bruno an, und den Kredit zahlst du ganz in Ruhe bei Penny ab.
9. **Briefe schreiben und feiern.** Brennt die Kerze auf dem Briefkasten, ist Post da. Antworten
   schreibst du in ein Buch mit Feder und gibst sie bei Otto ab. An Festen und an deinem Geburtstag
   ist in der Lindengasse und in der Stadt etwas los.
10. **Die Stadt gestalten.** An der Stadttafel am Dorfplatz suchst du ein Bauwerk aus und steckst die
    Baustelle ab. Spenden können alle, auch Freunde und Gäste. Miras Stadtbericht zeigt jeden Morgen,
    wo es noch fehlt, und mehr Pfoten bringen größere Bauprojekte. Im Rathaus am selben Platz stempelt
    Mira dir einen neuen Stadtnamen, stellt das Stadttor und trägt deine Freunde ein. Dazwischen
    legst du mit der [Pflasterkelle](#wege-legen-version-11) Wege, [fällst mit der
    Axt](#bäume-fällen-version-11) Bäume, die im Weg stehen, und stellst Junipers Gartenmöbel auf.
11. **In der Lindengasse bummeln.** Über den Fahrplan oder mit `/pfote lindengasse` bringt dich der Zug
    in die Einkaufsstraße. Dort holst du dir einen Bienenkasten, eine Schatzkarte, einen neuen Hut oder
    einen Becher Tee, und am Schwarzen Brett steht, was diese Woche los ist.

Dein Sammelbuch öffnest du mit `/pfote sammlung`, deinen Geldbeutel mit `/pfote geldbeutel`, den
Stand von Haus, Konto und Kredit mit `/pfote haus`, den Möbelkatalog mit `/pfote katalog` und dein
Tagebuch, das alles Schöne von selbst mitschreibt, mit `/pfote tagebuch`.

## Gespräche, Brettchen, Menüs und Packbild

![Ein Gespräch mit Mira, daneben eine Antwortauswahl bei Kiko](bilder/dialog.png)

*Links spricht Mira, rechts wählt man bei Kiko eine Antwort (Vorschau aus `python -m tools.pack.vorschau`,
GUI-Größe 4).*

- **Gespräche:** Unten öffnet sich eine helle Sprechblase. Der Streifen darunter und das Schild mit dem Namen
  haben die Farbe der Figur. Ist der Text zu Ende, wippt unten rechts ein kleiner Pfeil. Antworten stehen in
  einer eigenen Blase darüber, die gewählte liegt auf einem gelben Band.

![Das Brettchen am Nachmittag, in der Nacht, bei Regen am Morgen und bei Schnee am Abend](bilder/brettchen.png)

- **Das Brettchen:** Oben in der Mitte hängt ein kleines Schild mit Uhrzeit, Tag und Wetter, darunter eins mit
  deinen Eicheln. Tagsüber steht eine Sonne neben der Uhr, nachts ein Mond, bei Regen und Schnee eine Wolke, und
  der Streifen unter dem Schild wechselt mit der Tageszeit die Farbe. Bekommst oder zahlst du Eicheln, zählt die
  Zahl zum neuen Stand hin. Mit `/pfote hud aus` blendest du es aus, mit `/pfote hud an` wieder ein. Das
  Brettchen ist der Titel einer Bossbar, deren Leiste das Ressourcenpaket durchsichtig macht. Andere Leisten
  (Elios Getränke, die Wolkeninsel) erscheinen darunter. Auf Bedrock und ohne Ressourcenpaket stehen dieselben
  Angaben als schlichter Text in der Bossbar. Für alle ausschalten lässt es sich mit
  `anzeige.brettchen: false`.

![Stadtmappe, Nachbarn, Rathaus, Briefkasten, Bank und Musterheft, darunter Inventar, Werkbank und Schnellleiste](bilder/menues.png)

*Oben sechs Menüs des Plugins, unten Inventar, Werkbank und Schnellleiste (Vorschau aus
`python -m tools.pack.menuebild`). Gegenstände, die Minecraft selbst mitbringt, fehlen darauf.*

- **Menüs:** Oben sitzt das Namensschild in der Farbe der Figur, zu der das Menü gehört. Darunter sind nur die
  Felder zu sehen, die auch benutzt werden: große Kacheln für die Auswahl, gewöhnliche Felder für Waren und zum
  Hineinlegen, runde Knöpfe für Ja, Nein und Blättern. Nachbarn erkennt man an ihrem Gesicht mit einem Streifen in
  ihrer Farbe.
- **Schnellleiste, Inventar, Truhen und Fässer:** Schnellleiste, zweite Hand, Inventar, Werkbank, Truhen, Fässer
  und die Hinweise zu Gegenständen haben denselben hellen, weichen Stil. Fässer und Truhen in der Welt sind aus
  warmem Holz mit Messing. Wer lieber die Menüs von Minecraft behält, baut das Paket mit
  `python -m tools.pack.build --vanilla-menues` (Fass und Truhe sehen trotzdem neu aus). Bedrock zeichnet seine
  Menüs selbst und bekommt nur das neue Fass, die Symbole und die Gesichter.
- **Runde Schrift:** Menüs, Hinweise, Chat und Schilder nutzen auf Java dieselbe runde Schrift wie die Gespräche.
  Zeichen, die sie nicht kennt, kommen weiter aus der Schrift von Minecraft. Wer die überall behalten möchte,
  löscht im fertigen `Pfotenhain-Java.zip` die Datei `assets/minecraft/font/default.json`, legt das ZIP wieder nach
  `plugins/Pfotenhain/` und gibt `/pfote neuladen` ein (oder baut das Paket mit `--vanilla-schrift`). Gespräche,
  Brettchen und Namensschilder bleiben rund.
- **Packbild:** In der Paketliste zeigt Pfotenhain ein kleines Haus mit Baum auf dem Hügel am Abend, in
  Pixel-Art (`tools/pack/packbild.py`).

## Die eigene Stadt

Alle Städte liegen nebeneinander in der Welt `pfotenhain_staedte`, jede in einem eigenen Feld von
1024 × 1024 Blöcken. Die ersten Städte liegen in der Mitte, neue kommen spiralförmig außen dazu.
Spielbar ist der innere Bereich von 176 × 176 Blöcken. Jede Stadt sieht anders aus, denn die
Landschaft entsteht aus einem eigenen Seed, und bei der [Stadtwahl](#die-stadtwahl-version-11) sucht
man sich unter mehreren Gegenden eine aus.

- **Zu Hause aufwachen:** Wer eine Stadt hat, wacht beim Betreten des Servers vor seiner Haustür auf
  (abschaltbar mit `staedte.heim-beim-beitreten`). Für die Stadt zählt das wie eine Ankunft: Was sich
  „bei der nächsten Ankunft“ tut, geschieht auch dann, etwa Brunos Nachricht über das fertige Haus.
- **Reisen:** Am Bahnhof jeder Stadt hängt eine Glocke. Läuten öffnet den Fahrplan: nach Hause, in
  die Lindengasse oder zu jeder Stadt, die du besuchen darfst. Dazu kommen die Befehle `/pfote heim`,
  `/pfote lindengasse` und `/pfote besuchen <Name>`. Du kommst mit dem
  [Dampfzug](#mit-dem-zug-reisen-version-11) am Bahnsteig des Ziels an, auch zu Hause.
- **Freunde und Gäste:** Bauen, graben und Truhen öffnen dürfen nur du und deine Freunde. Eingetragen
  werden sie bei Mira im [Rathaus](#das-rathaus-version-11), und dort stellst du auch das Stadttor:
  offen für alle, nur für Freunde oder zu. Gäste können sich umsehen, angeln, Insekten fangen, Türen
  öffnen und die Bahnhofsglocke läuten. Graben und bauen dürfen nur die Bewohner.
- **Landschaft:** Draußen bleibt die Stadt, wie sie ist. Abbauen kann man nur, was man selbst gesetzt
  hat, dazu Blumen, Gras und Setzlinge (`staedte.freies-bauen: true` erlaubt wieder alles). Bäume
  [fällt man mit der Axt](#bäume-fällen-version-11), und Wege legt man mit der
  [Pflasterkelle](#wege-legen-version-11), die sie auch wieder aufnimmt. Wasser friert in den
  Pfotenhain-Welten nicht zu. Was jemand vor Version 1.1 gebaut hat, lässt sich weiter abbauen: Das
  Plugin erkennt es daran, dass es im Stadtplan nicht vorkommt.
- **Name:** Den Namen gibst du deiner Stadt bei der Gründung (vorgeschlagen ist der Name auf dem
  Stadtplan). Einen neuen stempelt Mira im Rathaus (3 bis 20 Buchstaben, Leerzeichen und
  Bindestriche). Städte aus der Zeit vor Version 1.1 heißen zuerst nach der Gründer:in (aus
  „Fuchs_42“ wurde „Fuchshain“).
- **Gemütlich:** In den Pfotenhain-Welten gibt es keinen Hunger und keinen Schaden, und in den Städten
  spawnen keine Monster. Wer zu weit hinausschwimmt oder ins Leere fällt, landet sanft am Bahnhof.
- **Jahreszeiten:** Die ganze Stadtwelt färbt sich mit den Jahreszeiten, vom Kirschblüten-Rosa im
  April bis zum Schnee im Winter.

### Die Stadtwahl (Version 1.1)

![Vier Gegenden auf Miras Stadtplan, jede mit Namensvorschlag](bilder/stadtwahl.png)

*Vier Gegenden aus der Vorschau der Tests, so wie sie auf Miras Stadtplan erscheinen: der Fluss mit
seinen Brücken, Teiche, Strand und Meer im Süden, oben die Anhöhe mit dem Bahnhof, in der Mitte der
Dorfplatz, dein Haus und die abgesteckten Grundstücke der Nachbarn.*

Wer eine Stadt gründet, bekommt von Mira einen Stadtplan in die Hand (eine Karte in der
Schnellleiste). Er zeigt eine Gegend, wie sie wirklich entstehen würde, mit einem Namensvorschlag.

- **Blättern:** Rechtsklick zeigt die nächste Gegend, Linksklick die vorige. Auf Java gibt es dazu
  Knöpfe im Chat, auf Bedrock blättert „Benutzen“ weiter.
- **Nehmen:** Schleichen und Rechtsklick (Bedrock: Schleichen und Benutzen) nimmt die Gegend. Dann
  fragt ein Fenster nach dem Namen, vorgeschlagen ist der vom Plan: zwei Wortteile aus der Natur wie
  „Kleebach“ oder „Otterbucht“ (auf Englisch „Mossbrook“ oder „Pebblecove“). Die Stadt entsteht genau
  in dieser Gegend.
- **Abbrechen:** Den Plan wegwerfen (Q bzw. fallen lassen). Er verschwindet auch von selbst nach der
  Gründung, beim Ausloggen, beim Weltwechsel oder nach zehn Minuten.
- Solange man blättert, entsteht noch nichts in der Welt: Die Gegenden sind nur gerechnet, und die
  Zelle bleibt für die Dauer der Wahl vorgemerkt.

### Natur in neuen Städten (Version 1.1)

![Dieselbe Gegend als Stadt aus Version 1.0 (links) und mit der neuen Natur (rechts)](bilder/natur.png)

*Dieselbe Gegend aus der Vorschau der Tests: links, wie sie bis Version 1.0 entstand, rechts mit der
Natur neuer Städte. Haine aus Eichen, Birken, Kirschen (rosa) und Dunkeleichen, Wiesen mit Blumen
und Erdflecken, Trampelpfade (hellbraun) vom Dorfplatz zu Haus, Grundstücken, Brücken und Bahnhof,
Seegras im Meer.*

Städte, die ab Version 1.1 gegründet werden, bekommen eine eigene Natur:

- **Haine:** Die meisten Bäume wachsen in kleinen Wäldchen aus Eichen, Birken, Kirschen oder
  Dunkeleichen oder gemischt, jedes mit eigenem Waldboden aus Podsol, Moos, grober Erde oder
  Wurzelerde. Dazwischen stehen ein paar Einzelbäume auf der Wiese. Im Ort sind es immer 76 bis 92
  Bäume, deshalb hat eine neue Stadt im Stadtbericht wie bisher drei Pfoten.
- **Wiesen:** Gras, hohes Gras, Farn, Laubstreu, Pilze, Wildblumen, Rosablüten und Flieder, dazu
  Erdflecken. Am Ufer liegen Kies und Sand, am Wasser stehen Glühwürmchenbüsche, am Strand
  Strandgras, und in Teichen und Meer wachsen Seerosen und Seegras.
- **Findlinge und Totholz:** Moosige Steine, umgestürzte Stämme und Sträucher liegen draußen in der
  Landschaft, nie auf Wegen, Grundstücken oder nah am Haus. Die Nachbarn laufen um sie herum.
- **Trampelpfade:** Vom Dorfplatz führen ausgetretene Pfade bis vor die Haustür, zu jedem Grundstück,
  über die Brücken, zu den Rampen und zum Bahnhof. Miras Stadtplan und Zaras Schatzkarten zeigen sie.
- **Bauen:** Rathaus und Bauprojekte dürfen über Gras, Laub und Blumen gebaut werden; hohe Pflanzen
  verschwinden dabei ganz. Entlang des Gleises bleiben sechs Blöcke frei von Bäumen, damit der Zug
  nicht durch Kronen fährt.
- **Grüneres Gras:** Überall, wo die Jahreszeiten färben, also auch in alten Städten und in der
  Lindengasse, ist das Gras jetzt satter grün, im Herbst goldgrün und im Winter kühl statt graugrün.

Städte aus der Zeit vor Version 1.1 bleiben Block für Block, wie sie sind. Das Plugin merkt sich zu
jeder Stadt ihre Fassung, damit neu erzeugte Chunks zu den schon gebauten passen.

### Der Gründungsbaum (Version 1.1)

![Die sechs Stufen des Gründungsbaums vom Setzling bis zur prächtigen Linde](bilder/gruendungsbaum.png)

*Die sechs Stufen aus der Vorschau der Tests, von der Seite gesehen.*

Mitten auf den Dorfplatz pflanzt Mira bei der Gründung einen Ableger der alten Linde aus der
Lindengasse. Gegossen wird er mit der Gießkanne, die es dazu gibt: ein Rechtsklick auf den Baum oder
den Boden direkt daneben, einmal am Tag. Die Gründer:in und Freunde dürfen gießen. Ist die Kanne
abhandengekommen, gibt es am Baum eine neue: einfach mit leerer Hand anklicken.

| Stufe | ab so vielen Tagen mit Gießen |
|---|---|
| Setzling | gleich bei der Gründung |
| Bäumchen | 1 |
| junger Baum | 3 |
| Baum | 6 |
| großer Baum | 10 |
| prächtige Linde | 15 |

Nach dem Gießen steht über der Schnellleiste, wie viele Tage es noch bis zur nächsten Stufe sind. Jede
Stufe ist ein fester Bauplan, je Stadt ein wenig anders, und rund um den Stamm bleibt bis zur Höhe der
Laternen Platz. Der Baum lässt sich nicht abbauen, nicht mit Knochenmehl beschleunigen und wächst nie
zu einer gewöhnlichen Eiche heran. Städte aus der Zeit vor Version 1.1 haben keinen Gründungsbaum,
damit dort nichts Gebautes im Weg steht.

### Rundflüge und erste Schritte (Version 1.1)

![Drei Rundflüge über neue Städte von oben, darunter ihr Höhenprofil über Bäumen und Dächern](bilder/kamerafahrt-stadt.png)

*Rundflüge über drei Städte aus der Vorschau der Tests. Oben die Route von der Küste über Dorfplatz
und Bahnhof bis vor die Haustür, unten ihr Höhenprofil: Die Kamera bleibt immer ein paar Blöcke über
Bäumen, Dächern und dem Rathaus.*

- **Rundflüge:** Beim ersten Besuch der Lindengasse und nach der Gründung, sobald der Zug in der neuen
  Stadt angekommen ist, fliegt die Kamera einmal über alles. Über die Lindengasse geht es am
  Lindenplatz und am Museum vorbei bis zu Mira am Bahnhof, über die neue Stadt vom Meer über Dorfplatz
  und Bahnhof bis vor die eigene Haustür. Untertitel sagen, was man gerade sieht. Die Fahrt gleitet
  weich an und bremst sanft ab, dauert je nach Weg 10 bis 32 Sekunden und endet genau dort, wo man
  danach steht. **Schleichen** überspringt sie. Wer mitten im Flug den Server verlässt (oder wenn der
  Server abstürzt), steht beim nächsten Betreten dort, wo der Flug geendet hätte, im gewohnten
  Spielmodus. Bedrock-Spieler sehen statt des Flugs nur den Titel, und mit
  `tutorial.kamerafahrt: false` gilt das für alle.
- **Erste Schritte:** Nach dem Rundflug und Miras Begrüßung steht eine kleine Liste im Chat und auf
  einer eigenen Seite im Tagebuch:

  1. den Gründungsbaum gießen,
  2. eine Frucht auf der Obstwiese pflücken,
  3. jemandem aus der Nachbarschaft Hallo sagen,
  4. einen Fisch fangen,
  5. ein Insekt fangen,
  6. einen Fund ausgraben und von Dr. Tamsin bestimmen lassen,
  7. bei Mira im Rathaus vorbeischauen.

  Die Reihenfolge ist egal. Jeder geschaffte Schritt wird abgehakt und bringt 100 Eicheln, alle sieben
  zusammen noch einmal 300 obendrauf, einen Titel und einen Tagebucheintrag. Was man schon vorher
  geschafft hat, zählt gleich mit. Die Liste gibt es nur in Städten mit Gründungsbaum, und nur einmal
  je Spieler:in.

![Der Rundflug über die Lindengasse von oben, darunter sein Höhenprofil](bilder/kamerafahrt-lindengasse.png)

*Der Rundflug über die Lindengasse: vom Ostende über den Lindenplatz und das Museum bis zu Mira am
Bahnhof im Westen.*

### Mit dem Zug reisen (Version 1.1)

![Der Dampfzug schräg von vorn, von der anderen Seite und von der Seite, dazu Lok-Rad und Wagenrad](bilder/zug.png)

*Der kleine Dampfzug aus dem Paketbau: eine grüne Lok mit Messingbändern und Dampfdom und ein offener
Wagen mit gestreiftem Sonnendach und zwei Holzbänken. Jedes Teil ist ein eigenes 3D-Modell, und die
Räder drehen sich beim Fahren mit.*

Wer verreist, sitzt im Wagen eines kleinen Dampfzugs, ein Stück vor dem Ziel auf dem Gleis:

1. **Einfahren:** Der Zug rollt mit Dampfstößen und Schienenstoß heran, die Lok schnauft weiße
   Wolken, und kurz vor dem Bahnsteig quietscht die Bremse. Über der Schnellleiste steht der nächste
   Halt.
2. **Aussteigen:** Am Bahnsteig zischt Dampf aus den Zylindern, und du stehst neben dem Wagen auf dem
   Bahnsteig. Wer nicht warten mag, **schleicht**: Dann ist der Zug sofort am Bahnsteig.
3. **Abfahren:** Die Lok pfeift, fährt wieder an und verschwindet am Ende des Gleises in einer
   Dampfwolke.

Mit dem Zug geht es nach Hause (Fahrplan und `/pfote heim`), zu Besuch in andere Städte, in die
Lindengasse und beim Umzug in die eigene, neue Stadt. Vor der Haustür wacht man weiterhin auf, wenn
man den Server betritt oder aus einer Stadt hinausgeworfen wird. Wer während der Fahrt geht (oder wenn
der Server abstürzt), landet beim nächsten Betreten nicht auf dem Gleis, sondern auf dem Bahnsteig
oder wie gewohnt vor der eigenen Haustür.

Der Zug braucht das Ressourcenpaket. Wer es nicht geladen hat und wer auf Bedrock spielt, reist wie
bisher direkt an den Bahnhof, nach der Gründung vor die Haustür; mit `staedte.zug: false` gilt das für
alle. In Städten aus der Zeit vor Version 1.1 können Baumkronen über das Gleis ragen. Dann fährt der
Zug durch die Blätter hindurch.

### Das Rathaus (Version 1.1)

![Das Rathaus von vorn, von der Seite, von hinten und aufgeschnitten mit Miras Platz (orange)](bilder/rathaus.png)

*Das Rathaus aus der Vorschau der Tests: Fachwerk, Schieferdach und ein Glockenturm mit grüner
Kupferhaube. Aufgeschnitten sieht man den Tresen, hinter dem Mira steht (orange).*

Am Rand des Dorfplatzes steht in jeder Stadt ein kleines Rathaus, die Tür zur Platzmitte. Mira
arbeitet dort hinter dem Tresen. Ein Gespräch mit ihr oder ein Rechtsklick auf eines der Schilder
öffnet das Rathaus-Menü.

- **Für die Gründer:in:**
  - **Stadt umbenennen:** Mira zückt ihren Stempel, und in ein Eingabefeld kommt der neue Name
    (3 bis 20 Buchstaben, Leerzeichen und Bindestriche). Tafel und Rathausschild ziehen gleich nach.
  - **Stadttor:** Jeder Klick schaltet weiter: offen für alle, nur für Freunde, zu.
  - **Freundesliste:** Eingetragene Freunde stehen oben, ein Klick trägt sie aus. Darunter alle, die
    gerade online sind; ein Klick trägt sie ein. Wer gerade nicht da ist, kommt über „Mit Namen
    eintragen“ auf die Liste, wenn die Person schon einmal auf dem Server war.
  - **Nachbarn:** Wer hier wohnt, mit Freundschaftsherzen und ob jemand gerade packt oder etwas
    besprechen möchte. Ein Klick auf einen Nachbarn lässt Mira einen Umzug anregen: Sie legt ein paar
    Wohnungsanzeigen in den Briefkasten, und beim nächsten Plausch fragt der Nachbar, wie beim
    [Weiterziehen](#weiterziehen-version-08). Ohne Ja der Gründer:in zieht niemand aus.
  - **Stadtmappe:** Bericht, Bauprojekte, Charta und Bauwerke wie an der Stadttafel.
- **Für Gäste:** Wer hier wohnt und die Stadtmappe zum Hineinschauen.
- **Schilder:** Über der Tür steht der Name der Stadt. Drinnen hängen ein Aushang mit Nachbarn,
  Freunden und Tor und ein Schild für die Gründer:in mit Gründungsdatum und den Pfoten aus dem
  letzten Stadtbericht.
- **Drinnen** spielt ein eigenes Stück, und Mira begrüßt dort mit eigenen Sätzen
  (`mira.gruss.rathaus`). Das Rathaus lässt sich nicht abbauen, auch nicht von Freunden.
- **Wo es steht:** Das Plugin sucht den Platz möglichst dicht an der Platzmitte. Bäume, die zu nah
  stehen, fällt Bruno vorher samt Ästen und dem Laub, das danach keinen Halt mehr hat; jeder Baum
  zählt dabei wie ein paar Schritte mehr Weg. In den Tests findet sich in 400 von 400 Städten ein
  Platz, im Schnitt fällt weniger als ein Baum.
- **Ältere Städte** bekommen ihr Rathaus bei der nächsten Ankunft, noch vor der Stadttafel. Wer gerade
  auf dem Bauplatz steht, steht danach vor der Tür. Findet sich wirklich kein Platz, gibt es Name, Tor,
  Freunde und Nachbarn in der Stadtmappe unter „Stadtverwaltung“.

### Obstbäume (Version 1.1)

Jede Stadt hat eine Heimatfrucht: Apfel, Birne, Pflaume, Aprikose oder Quitte. Welche, hängt an der
Gegend; bei der [Stadtwahl](#die-stadtwahl-version-11) steht sie schon über der Schnellleiste.

- **Die Obstwiese:** Bei der Gründung pflanzt Mira nicht weit vom Haus sechs Obstbäume der
  Heimatfrucht, voller Früchte. Auf Miras Stadtplan ist die Wiese schon eingezeichnet. Städte aus der
  Zeit vor Version 1.1 bekommen ihre Obstwiese bei der nächsten Ankunft der Gründer:in, nach Rathaus
  und Stadttafel.
- **Pflücken:** An jedem Obstbaum hängen drei Früchte als kleine 3D-Modelle unter dem Laub. Ein
  Klick auf eine Frucht pflückt genau diese, ein Rechtsklick auf den Baum die nächste. Eine gepflückte
  Frucht wächst in zwei Tagen nach. Gründer:in und Freunde pflücken, so viel sie mögen, Gäste eine
  Frucht am Tag als Andenken.
- **Pflanzen:** Mit einer Frucht in der Hand pflanzt ein Rechtsklick auf Gras, Erde, Podsol oder
  Moos einen neuen Obstbaum, in der eigenen Stadt und bei Freunden, die einen eingetragen haben.
  Gießen muss man ihn nicht, und Knochenmehl hilft nicht: Am nächsten Tag
  ist er ein Bäumchen, nach drei Tagen ein junger Baum, und nach fünf Tagen trägt er. Er braucht
  ringsum zwei Blöcke Luft, vier Blöcke Abstand zum nächsten Obstbaum, und seine Krone darf nicht
  über ein Grundstück der Nachbarn wachsen. In eine Stadt passen 48 Obstbäume. Einen frischen
  Setzling kann man wieder ausgraben, dann gibt es die Frucht zurück.
- **Andere Sorten** bringen Freunde mit, oder Juniper hat sie an manchen Tagen in ihrer Gärtnerei
  (450 Eicheln). Kiko kauft jede Frucht für 100 Eicheln, ob aus der eigenen Stadt oder nicht.
- **Fällen:** Wer einen Obstbaum loswerden will, braucht zwei Schläge mit der Axt (siehe unten). Die
  reifen Früchte und eine Frucht zum Neupflanzen bleiben liegen.

### Bäume fällen (Version 1.1)

Draußen bleibt die Landschaft, wie sie ist, nur Bäume darf man fällen: in der eigenen Stadt und bei
Freunden, die einen eingetragen haben. Mit einer Axt in der Hand (Kiko hat immer eine Steinaxt für
400 Eicheln) fällt ein Schlag auf den Stamm den ganzen Baum:

1. Der Baum knarrt und kippt vom Spieler weg, oder etwas zur Seite, wenn dort mehr Platz ist.
2. Er schlägt auf, federt nach und bleibt einen Moment liegen. Lehnt er an einer Wand oder einem
   Hang, bleibt er dort angelehnt liegen.
3. Dann zerfällt er in Splitter und Blätter. Entlang des Stamms liegen Holz, ein paar Setzlinge
   seiner Art und ein, zwei Stöcke.

Der Stumpf bleibt stehen und lässt sich danach wie alles Selbstgesetzte abbauen. Mit fällt das Laub,
das danach keinen Halt mehr hat; Laub, das ein Nachbarbaum noch erreicht, bleibt. Mit dem
Ressourcenpaket fällt das Laub in der Farbe der Jahreszeit, ohne Paket im Standard-Grün.
Bedrock-Spieler sehen statt des Falls Splitter und Blätter stieben. Ein Obstbaum fällt erst nach
einem zweiten Schlag innerhalb von zehn Sekunden. Der Gründungsbaum und die Bäume auf den
Grundstücken der Nachbarn bleiben stehen. Gebautes Holz ist kein Baum: Es fällt nicht um, sondern
lässt sich wie gewohnt Block für Block abbauen, wenn man es selbst gesetzt hat. Bäume aus selbst
gepflanzten Setzlingen fallen dagegen wie alle anderen.
Ohne Axt gibt es nur den Hinweis, dass Kiko eine hat.

### Wege legen (Version 1.1)

Mit der Pflasterkelle aus Kikos Laden (1.200 Eicheln) legt man Wege, in der eigenen Stadt und bei
Freunden, die einen eingetragen haben:

- **Legen:** Rechtsklick auf den Boden legt ein Stück Weg. Wer die Taste gedrückt hält und losläuft,
  zieht einen ganzen Weg hinter sich her. Gras, Farn, Laubstreu und Schnee weichen dem Weg, Blumen
  bleiben stehen.
- **Aufnehmen:** Linksklick nimmt den Weg wieder auf, und darunter liegt, was vorher da war, auch
  das Gras. Von Hand lässt sich ein Weg nicht abbauen, sonst gäbe es die Steine umsonst.
- **Belag und Breite:** Schleichen und Rechtsklick öffnet das Menü der Kelle. Es gibt 14 Beläge:
  Trampelpfad, Kiesweg, Erdweg, Waldweg, Kopfsteinpflaster, Steinplatten, Andesitplatten, Klinker,
  Lehmziegel, Sandsteinplatten, Schieferplatten, Holzbohlen, Moospolster und Rasen. Die meisten
  mischen zwei oder drei Steine, etwa Kopfstein mit ein paar bemoosten, und jede Stelle behält ihren
  Stein, auch wenn man noch einmal darüberlegt. Breit
  ist der Weg ein, zwei oder drei Blöcke, quer zur Blickrichtung, an Hängen auch eine Stufe höher
  oder tiefer. Belag und Breite stehen in der Kelle selbst; mit zwei Kellen hat man zwei Wege zur Hand.
- **Wohin:** Wege kommen auf Wiese, Erde, Sand, Kies und Moos, auf den Dorfplatz, den Bahnsteig und
  die Pfade, mit denen die Stadt entstanden ist, auf Pflaster, Ziegel und Platten, die man selbst
  gesetzt hat, und auf Wege, die schon liegen. Bauwerke, Stadttafel, Rathaus und Gründungsbaum
  überpflastert die Kelle nie, ebenso Haus, Bahnhofsgebäude, Brücken und die Grundstücke der
  Nachbarn. Im Haus gibt es dafür Teppiche.

## Angeln, Fische und Insekten (Version 1.1)

Fische und Insekten sind kleine 3D-Modelle. Fische haben ihre echte Länge, ein großer Hecht misst
also über einen Meter. Insekten sind so klein, dass man sie gerade noch gut sieht: ein Marienkäfer
etwa ein Zehntel Block, ein großer Falter ein Drittel. Falter schlagen mit den Flügeln, Fische bewegen
Flossen und Schwanz. Ohne das neue Ressourcenpaket erscheinen sie wie früher als flache Bilder; wie es
auf Bedrock aussieht, steht [unten](#bedrock).

### Angeln

1. **Auswerfen und warten.** Nach 4 bis 18 Sekunden kommt etwas. Mit der Verzauberung Köder, bei
   Regen oder Schnee, mit der Charta „Anglerglück“ und nach Elios Geduldstee geht es schneller.
2. **Ein Fisch schwimmt heran.** Man sieht ihn kommen: Er zieht im Bogen durchs Wasser, hält kurz vor
   dem Köder inne und beißt dann zu. Schwimmt in der Nähe schon ein Fisch umher (siehe
   [Fische im Wasser](#fische-im-wasser)), ist es oft genau der. Welche Art kommt, hängt wie bisher
   vom Gewässer, vom Monat, von der Uhrzeit und vom Wetter ab.
3. **Anbeißen.** Taucht der Schwimmer weg und spritzt es, ist der Moment da: jetzt einholen
   (Rechtsklick). Wer zu früh einholt, verschreckt den Fisch. Wer zu lange wartet, dem schwimmt er
   davon, und mit etwas Geduld kommt der nächste.
4. **Drillen.** Über der Schnellleiste steht, was der Fisch gerade tut, wie weit er noch draußen ist
   (■□) und wie straff die Schnur ist (▮▯):
   - **Ruhig – jetzt einholen!** Jeder Rechtsklick holt ihn ein Stück heran, mit dem Maul voran.
     Kleine, häufige Fische sind nach 7 Klicks da, große, seltene erst nach 16.
   - **Achtung, gleich zieht er!** Der Fisch zuckt und dreht sich vom Ufer weg.
   - **Er zieht – locker lassen!** Jetzt nicht kurbeln: Jeder Klick strafft die Schnur, und erst eine
     überspannte Schnur reißt. Wer abwartet, verliert nur ein Stück Abstand. Mit jedem Zug wird der
     Fisch müder und ruht länger.

   Wer in Ruhe einholt und beim Ziehen abwartet, verliert keinen Fisch. Holt man ihn 45 Sekunden lang
   nicht heran, reißt er sich los; wer mittendrin verreist, lässt ihn ziehen.
5. **Die Fangschau.** Ist er heran, springt er in hohem Bogen aus dem Wasser und schraubt sich dabei
   einmal um sich selbst. Dann zeigt er sich quer vor dir, und ein Maßband misst ihn aus; bei einem
   neuen Rekord leuchtet „Neuer Rekord!“ in Gold. Danach ist er in der Tasche und im Sammelbuch.

Wie beim Angeln in Minecraft gibt es etwas Erfahrung, die Statistik zählt mit, und die Angel nutzt
sich ein wenig ab. Kram (ein alter Stiefel, eine Dose, Seetang) kommt nicht angeschwommen, da zuckt
nur der Schwimmer. Wer den Drill nicht mag, stellt `angeln.drill: false` ein: Dann hat man den Fisch,
sobald man beim Anbeißen einholt.

### Fische im Wasser

Um jede Gründer:in schwimmen ein paar Fische (drei, einstellbar mit `angeln.fische-im-wasser`), in
Teichen, Flüssen und im Meer, und zwar genau die Arten, die dort gerade anbeißen könnten. Sie tauchen
aus der Tiefe auf, bummeln umher, halten mal inne und tauchen nach ein bis anderthalb Minuten wieder
ab. Quallen, Seepferdchen und Tintenfische treiben langsam und wiegen sich. Die Fische sind scheu: Wer
auf gut zwei Blöcke herankommt, ins Wasser steigt oder am Ufer entlangrennt, vor dem flitzen sie davon,
und ein Schwimmer, der direkt neben ihnen ins Wasser plumpst, verscheucht sie auch. Wer still am Ufer
steht und angelt, stört sie nicht.

### Insekten

Jedes Insekt bewegt sich auf seine Art:

| Wie | Wer |
|---|---|
| gaukeln umher und setzen sich auf Blüten; ohne Blumen in der Nähe fliegen sie über die Wiese | Kohlweißling, Zitronenfalter, Tagpfauenauge, Admiral, Schwalbenschwanz |
| brummen von Blüte zu Blüte | Hummel |
| krabbeln über Blüten oder den Boden | Marienkäfer, Rosenkäfer, Ameise; die Weinbergschnecke kriecht |
| klettern am Baumstamm | Maikäfer, Hirschkäfer, Nashornkäfer, Zikade, Kreuzspinne |
| lauern reglos auf Blüten | Gottesanbeterin |
| springen im Bogen | Grashüpfer, Grille, Schneefloh |
| flitzen über das Wasser | Wasserläufer |
| stehen über dem Wasser in der Luft | Libelle, Prachtlibelle |
| umkreisen nachts Laternen | Nachtpfauenauge, Frostspanner |
| glimmen in der Dämmerung | Glühwürmchen; Wintermücken tanzen in der Luft |

Die Insekten der Wolkeninsel machen es ihren Verwandten nach. Wer rennt, verscheucht sie: Was fliegt,
fliegt davon, der Rest huscht weg. Ein gefangenes Insekt fliegt sichtbar ins Netz.

Um jede Person leben bis zu vier Insekten, höchstens zwei davon von derselben Art. Welche es sind,
hängt davon ab, was es ringsum gibt (Blüten, Stämme, Wasser, Wiese, nachts Lampen); seltene kommen
seltener.

## Nachbarn (Version 0.3, 0.8 und 1.0)

![Die 40 Nachbarn von vorn und von hinten](bilder/nachbarn.png)

*Alle 40 Nachbarn von vorn und von hinten, nach Charakter sortiert (Vorschau aus dem Paketbau).*

In jeder Stadt gibt es fünf oder sechs eingezäunte Grundstücke mit Laternen an den Ecken. Dort ziehen
die Nachbarn ein. 40 gibt es, je fünf pro Charakter:

| Charakter | Nachbarn | wach | mag | Lieblingsorte |
|---|---|---|---|---|
| gemütlich | Brösel (Bär), Bommel (Meerschweinchen), Tümpel (Wasserschwein), Mümmel (Murmeltier), Wonne (Manati) | 9 bis 23 Uhr | Essen, Fisch, Pflanzen | Ufer, Wiese, zu Hause |
| sportlich | Flitz (Hase), Kora (Känguru), Kraxl (Steinbock), Spurt (Gepard), Stelze (Flamingo) | 6 bis 22 Uhr | Werkzeug, Fisch, Insekten, Essen | Strand, Wiese |
| grummelig | Knorz (Nashorn), Hedda (Igel), Scholle (Walross), Muffel (Uhu), Granit (Bison) | 8 bis 2 Uhr | Fossilien, Werkzeug, Baumaterial | zu Hause, Ufer |
| schick | Viola (Katze), Odette (Pudel), Fabrice (Pinguin), Saphir (Pfau), Samt (Hermelin) | 9 bis 24 Uhr | Schmuck, Stoff, Blumen, Musik | Dorfplatz, bei den Nachbarn |
| fröhlich | Funkel (Eichhörnchen), Wuschel (Alpaka), Quirl (Quokka), Konfetti (Kakadu), Flummi (Waschbär) | 7 bis 22 Uhr | Musik, Blumen, Insekten, Essen | Dorfplatz, Wiese, bei den Nachbarn |
| fürsorglich | Mathilda (Schaf), Linus (Otter), Salbei (Koala), Lavendel (Elefant), Malve (Rind) | 6 bis 22 Uhr | Blumen, Pflanzen, Essen, Stoff | Wiese, bei den Nachbarn, bei dir |
| verträumt | Wolke (Okapi), Tau (Axolotl), Schnuppe (Fledermaus), Flaum (Motte), Tupfer (Giraffe) | 10 bis 2 Uhr | Musik, Pflanzen, Insekten, Schmuck | Wiese, Ufer, Strand, Bahnsteig |
| neugierig | Linse (Erdmännchen), Fibel (Schnabeltier), Knobel (Biber), Schnüffel (Ameisenbär), Kringel (Chamäleon) | 7 bis 23 Uhr | Fossilien, Insekten, Krempel | überall ein bisschen, am liebsten Wiese und Strand |

**Verträumte** (seit Version 0.8) schauen in die Wolken, fragen sich, ob Fische träumen, und bleiben bis tief in die
Nacht wach. Werkzeug und Baumaterial finden sie langweilig; über Glühbeeren, Kerzen und alles, was
glitzert, freuen sie sich. **Neugierige** (auch seit 0.8) wollen wissen, wie alles funktioniert, schlagen nach,
stellen Theorien auf und freuen sich sogar über Krempel aus dem Fluss. Nur Schmuck und Stoff lassen
sie kalt. Wenn sie nachdenken, erscheint über dem Kopf ein kleines Zeichen: Glitzer bei Verträumten,
Buchstaben bei Neugierigen.

- **Einzug:** Bei der Gründung ziehen drei Nachbarn ein, danach kommt alle zwei Tage jemand dazu
  (nur wenn du in deiner Stadt bist), bis alle Grundstücke belegt sind. Es wird möglichst jeder
  Charakter nur einmal gewählt. Jeder bekommt ein Häuschen in seinen Lieblingsfarben, mit Vorhängen,
  Klingel und einem Namensschild an der Tür. Drinnen ist es viel größer, als es von außen aussieht:
  ein eigenes Zimmer mit Bett, Lieblingsblock (Fass, Zielscheibe, Lesepult, Amethyst, Plattenspieler,
  Webstuhl, Kerzen oder Kartentisch), Möbeln passend zum Charakter und dem Lieblingsmöbel (siehe
  „Zu Besuch bei den Nachbarn“). Städte, die vor Version 0.3 gegründet wurden, bekommen ihre ersten
  Nachbarn beim nächsten Besuch.
- **Tagesablauf:** Tagsüber spazieren die Nachbarn zu ihren Lieblingsorten: Dorfplatz, Ufer, Strand,
  Wiese, Bahnsteig, zu anderen Nachbarn oder vor dein Haus. Sie gehen auf richtigen Wegen, über
  Brücken und Rampen, und laufen um alles herum, was du gebaut hast. Wer mag, macht zwischendurch
  eine Pause zu Hause. Bei Regen bleiben Gemütliche und Schicke gern daheim, und nachts schlafen alle
  in ihren Zimmern („Zzz …“). Ab und zu steht ein Gedanke unter ihrem Namen.
- **Reden:** Rechtsklick startet ein Gespräch. Die Begrüßung passt zu Tageszeit, Jahreszeit und
  Wetter. Danach kannst du plaudern, ein Geschenk machen oder nach einem Wunsch fragen. Wer schläft,
  murmelt nur im Traum.
- **Geschenke:** Halte etwas in der Hand und wähle „Ich hab ein Geschenk!“. Einmal am Tag pro Nachbar.
  Wie sehr sich jemand freut, hängt vom Charakter ab (Lieblingsarten, Abneigungen) und vom Wert:
  Diamanten, goldene Äpfel und seltene Fische kommen fast immer gut an, Müll eher nicht. Was du noch
  brauchst, nimmt niemand an: das Tagebuch, die Gießkanne und anderes Werkzeug, das es nicht zu kaufen
  gibt.
- **Wünsche:** Einmal am Tag kannst du fragen, ob jemand einen Wunsch hat: einen Fisch oder ein
  Insekt, das es gerade gibt, eine Blume oder etwas zu essen. Bringst du es noch am selben Tag
  vorbei, gibt es Eicheln (anderthalbmal so viel, wie Kiko dafür zahlt) und Freundschaftspunkte.
- **Freundschaft:** Fürs erste Gespräch des Tages gibt es einen Punkt, für Geschenke bis zu drei und
  für erfüllte Wünsche drei. Die Stufen heißen Fremde, Bekannte (10), Freunde (30), gute Freunde (60)
  und beste Freunde (100). Bei jeder neuen Stufe bedankt sich der Nachbar mit einem Geschenk und
  Eicheln. `/pfote bewohner` zeigt alle Nachbarn mit euren Herzen.
- **Grundstücke:** Auf den Grundstücken der Nachbarn baut niemand, auch du nicht. Zu Besuch kommen
  darfst du aber gern, wenn jemand daheim ist.

Die Freundschaft gehört zum Nachbarn, nicht zur Stadt: Wohnt Brösel auch in der Stadt von jemand
anderem, kennt Brösel dich dort schon. Eine Stadt „lebt“ nur, solange jemand darin ist. Die Figuren
werden nicht in der Welt gespeichert, sondern beim Betreten neu aufgestellt.

### Zu Besuch bei den Nachbarn (Version 1.1)

Von außen ist das Häuschen eines Nachbarn klein, drinnen wohnt man in einem Zimmer von 7 × 7 Blöcken
mit drei Fenstern, Bett, Lieblingsblock und Möbeln, die zum Charakter passen: Gemütliche haben eine
Küchenecke mit Kaminofen, Sportliche eine Werkbank und Liegestuhl, Grummelige einen Schreibtisch mit
Bücherregal, Schicke Sofa und Schaukelstuhl, Fröhliche Hängematte und Palme, Fürsorgliche viel
Geschirr und Blumen, Verträumte Seekiste und Fernrohr, Neugierige Staffelei, Schach und Weltkarte.
Neben dem Kopfende des Betts steht das Lieblingsmöbel.

- **Hinein:** Ein Rechtsklick auf die Haustür bringt dich ins Zimmer, wenn jemand daheim und wach ist.
  Wird drinnen schon geschlafen oder ist niemand da, klopfst du vergeblich. Die Tür im Zimmer führt
  wieder hinaus vors Häuschen.
- **Türschild:** Neben der Tür steht, wer hier wohnt und ob er gerade daheim ist, schläft oder
  unterwegs ist.
- **Klingeln:** Neben der Tür hängt eine Klingel. Ist jemand daheim und wach, heißt es „Komm rein!“,
  kurz darauf stehst du drinnen, und der Nachbar kommt dir zur Begrüßung entgegen. Wird schon
  geschlafen, bleibt es still. Wer gleich noch mal klingelt, sieht drinnen ein Licht angehen und
  bekommt eine verschlafene Antwort durch die Tür (bei Fremden nur ein „Wer ist da …?“). Danach
  bleibt es ein paar Minuten still, egal wie oft es klingelt. Klingeln darf jeder, auch Gäste aus
  anderen Städten; drinnen hört man die Klingel auch.
- **Daheim:** Drinnen geht man ein paar Schritte hin und her und schaut nach, wer zu Besuch ist. Zur
  Schlafenszeit geht es ins Bett, und dort wird wirklich geschlafen („Zzz …“), bei ausgeschalteten
  Lampen. Ein Klick aufs Bett, und es wird im Traum gemurmelt. Zur Wachzeit wird aufgestanden.
- **Licht:** Solange ein Nachbar wach ist, brennen die Lampen im Zimmer, und die Fenster des Häuschens
  leuchten draußen so hell wie die Lampen drinnen: abends sind die Häuschen erleuchtet, und eins nach
  dem anderen wird dunkel, wenn die Nachbarn ins Bett gehen. Nachteulen haben am längsten Licht.
- **Durch die Tür:** Wer aus dem Haus geht, geht zur Zimmertür; draußen geht die Haustür auf, und man
  tritt heraus. Wer heimkommt, bleibt kurz vor der Tür stehen, die Tür geht auf, und hinein geht es.
- **Besuch hält daheim:** Solange du im Zimmer bist, geht niemand aus dem Haus. Schlafen gegangen
  wird trotzdem, wenn es Zeit ist.
- **Alles gehört dem Nachbarn:** Im Zimmer baust und räumst du nichts um. Auf Stühlen und Sesseln
  darfst du sitzen, Uhren, Globus, Bücher, Grammophon, Schlagzeug und Mikroskop ausprobieren, und
  was du noch nicht kennst, guckst du dir per Rechtsklick für deinen Möbelkatalog ab.
- **Häuschen von früher:** Nachbarn, die vor Version 1.1 eingezogen sind, bekommen ihr Zimmer,
  sobald das nächste Mal jemand in der Stadt ist: Das Häuschen wird dabei neu gebaut, das
  Lieblingsmöbel zieht mit nach unten.
- **Das Zimmer selbst einrichten:** Welche Möbel wo stehen, steht je Charakter unter `zimmer` in
  `bewohner.yml` (siehe die Erklärung oben in der Datei). Geänderte Zimmer werden beim nächsten
  Besuch in der Stadt umgeräumt.

### Lieblingsmöbel (Version 0.8)

Jeder Nachbar bringt ein Möbel mit, an dem das Herz hängt: Brösel einen Ohrensessel, Flitz eine
Standuhr, Scholle ein Buddelschiff auf der Kirschholzkommode, Schnuppe einen Globus auf dem
Kirschholztisch. Es steht im Zimmer neben dem Kopfende des Betts. Kleines steht auf
einem Tisch, einer Kommode, dem Küchenschrank oder dem Herd, manches auch einfach auf dem Boden wie
Heddas Kaktus. Die Neuen aus Version 1.0 bringen Stücke aus den Sets Hobbyzimmer und Flohmarkt mit:
Mümmel einen Sitzsack, Spurt einen Hantelständer, Samt ein Grammophon auf der Kirschholzkommode,
Konfetti ein Schlagzeug und Schnüffel ein Mikroskop auf dem Kirschholztisch.

- **Anschauen und abgucken:** Ein Rechtsklick auf ein Lieblingsmöbel, das du noch nicht kennst, und es
  steht in deinem Möbelkatalog. Auf Sesseln und Stühlen darfst du Platz nehmen, die Standuhr zeigt die
  Zeit, und der Globus dreht sich wie jeder andere. Auch Grammophon und Schlagzeug spielen für dich,
  und durchs Mikroskop darfst du schauen.
- **Es bleibt, wo es ist:** Einpacken und drehen geht nicht, auch nicht für die Gründer:in. Lampen,
  Laternen und der Kaminofen sind aus, solange der Nachbar daheim schläft, sonst brennen sie.
- **Zählt nicht mit:** Lieblingsmöbel gehören dem Nachbarn und zählen nicht zu den 400 Möbeln der
  Stadt.
- **Häuschen von früher:** Nachbarn, die vor Version 0.8 eingezogen sind, stellen ihr Lieblingsmöbel
  auf, sobald das nächste Mal jemand in der Stadt ist.

### Erinnerungen (Version 0.8)

Nachbarn merken sich, worüber sie sich bei dir besonders gefreut haben: ein Geschenk, das ihnen
richtig gut gefallen hat, oder einen erfüllten Wunsch. Ab dem nächsten Tag und bis zu zwei Wochen lang
erzählen sie oft beim ersten Gespräch des Tages davon („Ich muss immer noch an den Hecht von neulich
denken.“). Jede Erinnerung kommt nur einmal zur Sprache, und eine neue ersetzt die alte. Wie die
Freundschaft gehören Erinnerungen zu dir und dem Nachbarn, andere Spieler haben ihre eigenen. Geschenke aus
Pfotenhain erkennen sie beim Namen, bei Minecraft-Dingen sagen sie „die Sonnenblume“, „den Kuchen“ oder,
wenn es nichts Bekanntes ist, „das Funkelding“ oder „den Krempel“.

### Lieblingswörter beibringen (Version 0.8)

Jeder Nachbar hat ein Lieblingswort, das in Gesprächen, Gedanken und Briefen vorkommt: Brösel sagt
„mampf“, Fabrice „tadellos“. Ab „gute Freunde“ fragt ein Nachbar die Gründer:in und ihre Freunde ab und
zu, ob ihnen ein neues Wort einfällt. Drei Wörter stehen zur Wahl, oder man lässt alles, wie es ist.

- Das neue Wort gilt in dieser Stadt für alle, auch für Gäste. Hat ein Nachbar schon ein beigebrachtes
  Wort, ist bei der nächsten Frage das eigene wieder unter den Vorschlägen.
- Gefragt wird frühestens zehn Tage nach dem letzten Mal. Wer weiterzieht, nimmt das Wort mit in die
  neue Stadt.
- Die Wörter stehen unter `sprueche` in `bewohner.yml`. Freitext gibt es absichtlich nicht.

### Weiterziehen (Version 0.8)

Ist die Stadt voll, möchte nach einer Weile jemand weiterziehen, damit auch einmal Neue kommen
können. Ohne Zustimmung der Gründer:in zieht niemand aus.

1. **Die Frage:** Höchstens einmal am Tag, frühestens 14 Tage nach dem Einzug und zehn Tage nach dem
   letzten Ein- oder Auszug, wird vielleicht jemand nachdenklich (Chance 25 % am Tag). Im Chat steht
   „… möchte etwas mit dir besprechen“, und beim nächsten Gespräch mit der Gründer:in kommt die Frage.
   Wer Geburtstag hat, fragt an dem Tag nicht.
2. **Die Antwort:**
   - „Bleib bitte hier!“: Der Nachbar bleibt, freut sich und fragt 30 Tage lang nicht wieder.
   - Zustimmen: Am nächsten Tag ist Auszug. Bis dahin packt der Nachbar („Kisten packen …“) und
     verabschiedet sich, wenn man vorbeischaut.
   - „Ich muss nachdenken.“: Heute wird nicht mehr gefragt, morgen wieder.
3. **Der Abschied:** Am nächsten Tag, sobald die Gründer:in in der Stadt ist, wird das Häuschen
   abgerissen, und das Grundstück ist frei für jemand Neues. Mit der nächsten Post bekommt die
   Gründer:in einen Abschiedsbrief, und das Lieblingsmöbel liegt bei.
4. **Das neue Zuhause:** Zwei Wochen lang sucht der Nachbar eine neue Stadt. Klappt es bei jemand
   anderem, kommt eine Postkarte aus der neuen Stadt, und ein hier beigebrachtes Lieblingswort zieht mit
   um. In die alte Stadt kommt der Nachbar frühestens nach 60 Tagen zurück (es sei denn, sonst ist
   niemand mehr frei).

`/pfote bewohner` und die Nachbarliste im Rathaus zeigen, wer etwas besprechen möchte und wer gerade
packt. Dort kann die Gründer:in auch selbst einen Umzug anregen: Mira legt dem Nachbarn ein paar
Wohnungsanzeigen in den Briefkasten, und beim nächsten Plausch kommt die Frage wie oben. Alles lässt
sich in `config.yml` unter `bewohner.umzug` einstellen oder abschalten.

## Zuhause (Version 0.4)

![Die acht Hausstufen von vorn und ihre Grundrisse](bilder/haeuser.png)

*Die acht Hausstufen (Vorschau aus den Tests, mit Mangrovendach und Birkenwänden): oben das Haus von
vorn, darunter der Grundriss innen. Unten in der Mitte liegt die Tür mit den zwei Lagerfässern,
blau sind die Fenster. Die helle Ecke rechts oben ist die Leiter zum Dachboden, die dunkle links
oben (Stufe 8) die Luke in den Keller.*

| Stufe | Name | Was dazukommt | Preis |
|---|---|---|---|
| 1 | Häuschen | ein gemütliches Zimmer (7 × 7) | zum Start |
| 2 | Haus | ein größeres Zimmer (9 × 9), Laternen an der Tür | 25.000 |
| 3 | Großes Haus | ein großes Zimmer (11 × 11), Hecken vor dem Haus | 60.000 |
| 4 | Haus mit Dachboden | ein Dachboden mit Leiter und Luke, außen ein zweites Stockwerk | 120.000 |
| 5 | Haus mit Hinterzimmer | ein Zimmer (7 × 7) hinter dem großen Zimmer, ein Vordach | 200.000 |
| 6 | Haus mit Westzimmer | ein Zimmer links vom großen Zimmer, Blumenkästen | 300.000 |
| 7 | Haus mit Ostzimmer | ein Zimmer rechts vom großen Zimmer, Fensterläden | 420.000 |
| 8 | Haus mit Keller | ein Keller unter dem großen Zimmer, Steinsockel und Blitzableiter | 560.000 |

- **Hinein und hinaus:** Die Haustür führt in die Innenräume. Sie liegen tief unter dem Haus im
  Stein, von außen ist das Haus nur eine Hülle mit Vorhängen hinter den Fenstern. Hinter den
  Fenstern drinnen sieht man Himmel und Hecke. Die Tür drinnen bringt dich wieder vor das Haus.
  Gäste dürfen auch hinein (wer in die Stadt darf, darf ins Haus) und sehen „Zu Besuch bei …“.
- **Einrichten:** Zwischen Boden, Wänden und Decke ist alles frei: Pfotenhain-Möbel (siehe
  [Möbel](#möbel-version-07)), Truhen, Blöcke, was du magst. Bauen dürfen drinnen dieselben wie
  draußen, also du und deine Freunde.
- **Tapezieren:** Wände, Boden und Decke gehören zum Haus und lassen sich nicht abbauen. Stattdessen
  gestaltest du sie neu: einen ganzen, festen Block in die Hand nehmen (Holz, Stein, Wolle, Ziegel,
  Beton …), schleichen und auf die Wand, den Boden oder die Decke rechtsklicken. Dann bekommt die
  ganze Wand, der ganze Boden oder die ganze Decke dieses Zimmers den neuen Block, und das kostet nur
  einen einzigen Block. Nicht geht alles, was herunterfällt, sich öffnen lässt oder etwas aufbewahrt
  (Sand, Truhen, Öfen …). Bruno erklärt das auch im Gespräch („Tipps zum Einrichten“).
- **Tapeten und Böden (Version 1.1):** In Brunos Tapetenregal (im Gespräch mit Bruno: „Tipps zum
  Einrichten“) gibt es acht Tapeten und drei Böden mit eigenen Mustern: Blümchen, Salbeistreifen,
  Tupfen, Wolken, Rauten, Sternennacht, Ranken und Pilze an die Wand, Fischgrätparkett,
  Terrakotta und Schachbrett auf den Boden. Jeden Tag schneidet er ein paar andere Rollen zu, Blümchen,
  Salbeistreifen und Fischgrät hat er immer. Tapeziert wird wie mit einem Block: Rolle in die Hand,
  schleichen und auf Wand, Boden oder Decke rechtsklicken. Jedes Muster ist ein umgemalter Block aus
  gewachstem Kupfer (`waxed_copper_block` und zehn weitere, siehe `tapeten` in `items.yml`). Wer solche
  Blöcke früher selbst verbaut hat, sieht dort jetzt ein Muster. Damit das Muster bleibt, lässt sich
  Tapete drinnen nicht mit der Axt abschaben, und im Haus entstehen keine Kupfergolems.

![Die Tapeten und Böden aus Brunos Tapetenregal](bilder/tapeten.png)
- **Lagerfässer:** Links und rechts neben der Tür stehen zwei Fässer. Was beim Ausbau einer neuen
  Wand, Leiter oder Luke im Weg steht, packt Bruno dort hinein (samt Truheninhalt). Das gilt auch für
  Möbel, die danach nicht mehr stehen können, etwa ein Bild an einer Wand, die es nicht mehr gibt.
  Was nicht mehr passt, liegt drinnen vor der Tür auf dem Boden und verschwindet nicht.
- **Ausbauen mit Bruno:** Bruno (im Bauamt der Lindengasse) bietet immer die nächste Stufe an und sagt, was sie kostet.
  Sagst du ja, stellt er ein Gerüst ums Haus und baut über Nacht: Ab 5 Uhr am nächsten Spieltag ist
  alles fertig. Bist du dann nicht in der Stadt, erfährst du es bei der nächsten Ankunft. Was drinnen
  steht, bleibt stehen. Das Hauptzimmer wächst nach allen Seiten, neue Zimmer kommen dazu. Der Preis
  wird zum Kredit. Solange noch etwas offen ist, baut Bruno nicht weiter.
- **Pennys Bank:** Penny (in der Bank der Lindengasse) öffnet dein Konto als Kisten-Menü. Dort zahlst du ein und hebst
  ab (100, 1.000, 10.000 oder alles) und zahlst den Kredit ab, aus dem Geldbeutel oder direkt vom
  Konto. Der Kredit kostet keine Zinsen und hat keine Frist. Das Konto dagegen bringt Zinsen: am
  Monatsanfang 0,5 %, höchstens 10.000 Eicheln im Monat. Gutgeschrieben wird beim nächsten Besuch bei
  Penny; wer lange weg war, bekommt bis zu zwölf Monate nachgezahlt. Im ersten Monat gibt es noch
  nichts.
- **Hinsetzen:** Mit leerer Hand auf eine untere Treppe oder Stufe rechtsklicken, schon sitzt du,
  auf Treppen mit Blick nach vorn. Schleichen lässt dich wieder aufstehen. Das geht überall in den
  Pfotenhain-Welten, auch auf den Bänken der Lindengasse.
- **Drinnen ist es ruhig:** Im Haus knistert nur der Kamin, Vögel, Wind und Regen bleiben draußen.
  Die Musik läuft weiter.
- **Licht in den Fenstern (Version 1.1):** Die Fenster leuchten draußen so hell, wie drinnen die
  Lampen aus dem Möbelkatalog brennen: Ein Aquarium gibt einen Schimmer, eine Leselampe ein warmes
  Licht, drei helle Lampen ein ganz erleuchtetes Haus. Ohne Lampe (oder mit allen ausgeschaltet)
  bleibt es draußen dunkel. Laternen, Kerzen, Fackeln und andere Lichter aus Minecraft zählen mit,
  Lampen im Garten nicht. Nach dem Schalten einer Lampe ist das Licht gleich da; Lichter aus
  Minecraft werden alle 20 Sekunden gezählt, solange jemand in der Stadt ist.
- **Städte aus 0.2 und 0.3:** Beim ersten Betreten bekommt das alte Häuschen seine neue Fassade, und
  die Innenräume entstehen. Möbel und Truheninhalt aus dem alten Häuschen räumt Bruno in die
  Lagerfässer drinnen. Was dort nicht mehr hineinpasst, liegt drinnen vor der Tür.

### Nachbarn zu Besuch (Version 1.0)

Mit einer **Einladungskarte** in der Hand sprichst du Nachbarn an, mit denen du befreundet bist (ab
„Freunde“, zwei Herzen). Die Karten gibt es bei Kiko, drei Stück für 150 Eicheln. Einladen kann, wer
in der Stadt mit bauen darf, und zwar ins Haus der Stadt.

- **Zusage:** Der Gast nimmt die Karte, spaziert gleich zu deinem Haus, klopft und wartet drinnen an der
  Tür. Bist du schon drinnen oder kommst du dazu, beginnt der Rundgang: Zimmer für Zimmer, auf Wegen um
  die Möbel herum, über die Leiter auch auf dem Dachboden und im Keller. Was dem Gast dabei durch
  den Kopf geht, steht unter dem Namen („Schön hell hier.“, „Mein Lieblingsstück!“).
- **Absage:** Wer noch nicht befreundet genug ist, sagt freundlich nein. Kurz vor dem Schlafengehen,
  wenn schon jemand zu Besuch ist oder heute schon jemand da war, heißt es „morgen wieder“. Es gibt
  einen Besuch am Tag. Kommst du drei Minuten lang nicht ins Haus, geht der Gast wieder heim und du
  bekommst die Karte zurück.
- **Das Urteil:** Am Ende sagt der Gast im großen Zimmer, wie es gefallen hat, was am schönsten
  war und was noch fehlt, und vergibt 1 bis 5 Pfoten. Dafür gibt es zwei Freundschaftspunkte, bei
  4 oder 5 Pfoten drei.

So wird gezählt, für jedes Zimmer (0 bis 5 Punkte je Kategorie):

| Kategorie | Wofür |
|---|---|
| Menge | Möbel im Verhältnis zur Größe: ein Stück 1 Punkt, dann 0,6 / 1 / 1,5 / 2 Möbel pro zehn Felder Boden (größere Zimmer zählen wie 9 × 9) |
| Vielfalt | verschiedene Möbel: 1 / 3 / 5 / 7 / 9 |
| Stil | Möbel aus demselben Set: 2 / 3 / 4 / 5 Stück, das ganze Set im Zimmer 5 Punkte; umgestaltete Wände, Böden oder Decken einen Punkt dazu. Grünzeug, Teppiche sowie Wand und Decke passen zu allem und zählen hier nicht. |
| Licht | Möbel-Lampen und leuchtende Blöcke (Laternen, angezündete Kerzen …): eins 3, zwei 4, drei 5 Punkte |
| Pflanzen | Grünzeug, Blütenvase, Topfpalme und Pflanzen aus Minecraft (Blumentöpfe, Blumen, Setzlinge, Farne …): eins 3, zwei 4, drei 5 Punkte |

Der Schnitt aller Zimmer (bis 25 Punkte) ergibt die Pfoten: ab 5, 10, 15 und 20 Punkten zwei, drei,
vier und fünf. Leere Zimmer zählen mit, ein großes Haus will also ganz eingerichtet sein. Steht das
Lieblingsmöbel des Gastes irgendwo im Haus oder stehen drei Stücke aus einem Lieblingsset des Gastes
in einem Zimmer, gibt es eine Pfote dazu (höchstens fünf). Die Lieblingssets hängen am Charakter, etwa
Landküche und Waldhütte für die Gemütlichen. Die letzte und die beste Bewertung, die Zahl der Besuche
und den letzten Gast merkt sich der Spielstand (`notizen.hausbesuch`).

## Post und Feste (Version 0.5)

### Der Briefkasten

Gleich nach der Gründung steht vor dem Haus ein Briefkasten: ein Fass auf einem Zaunpfahl, zwei
Blöcke neben dem Weg zur Haustür. Bei Städten aus älteren Versionen stellt das Plugin ihn bei der
nächsten Ankunft auf, sofern dort Platz ist. Darin ist Platz für 20 Briefe. Wer noch keine Stadt
hat, holt die Post bei Otto in der Lindengasse ab („Post abholen“); das geht auch mit Stadt.

- **Post da?** Dann brennt obendrauf eine rote Kerze. Beim Einloggen und sobald neue Post ankommt,
  gibt es eine kurze Nachricht mit den Absendern und dem Klang der Post.
- **Öffnen:** Rechtsklick (auf Bedrock antippen). Jeder Brief ist ein Umschlag; ein Klick nimmt ihn
  heraus. Er wird zum Buch mit Titel und Absender, und ein beigelegtes Geschenk kommt gleich mit.
  „Alle herausnehmen“ leert den Kasten, solange im Inventar Platz ist.
- Fremde Briefkästen kann man nicht öffnen und nicht abbauen.

### Briefe schreiben bei Otto

1. Ein Buch mit Feder beschreiben (bis zu fünf Seiten). Briefpapier gibt es bei Otto für 20 Eicheln,
   jedes andere Buch mit Feder geht auch.
2. Das Buch in die Hand nehmen, mit Otto in der Post der Lindengasse reden und „Brief verschicken“
   wählen.
3. Empfänger wählen: deine Nachbarn, deine Freunde, Spieler, die dich als Freund eingetragen haben,
   und alle, die gerade online sind.
4. An Spieler kann ein Geschenk beiliegen: einfach ins freie Feld legen. Dann „Abschicken“; das
   Porto kostet 50 Eicheln.

Otto bringt die Post um 9, 13 und 18 Uhr, sonntags nur um 13 Uhr (Serverzeit, einstellbar; wer eine
eigene Zeitzone hat, bekommt die Zeiten auf der eigenen Uhr gesagt). Ein Brief, der vor einer Runde
abgegeben wird, ist mit ihr da. In jedem zehnten Fall kommt er eine Runde später: Otto musste unterwegs
etwas Glänzendes anschauen.

**Briefe an Nachbarn:** Der erste Brief am Tag an einen Nachbarn bringt einen Freundschaftspunkt,
und der Nachbar antwortet mit der übernächsten Runde. Nach einem tollen oder guten Geschenk schreibt
ein Nachbar manchmal von selbst (in drei von zehn Fällen), oft mit etwas aus seiner Dankeschön-Liste
als Beilage.

### Feste

| Fest | Wann | Was passiert |
|---|---|---|
| Kirschblütenfest | 1. bis 10. April | Rosa Blüten wehen durch die Luft, Juniper schickt einen Kirschbaum |
| Glühwürmchen-Nacht | 24. Juni, 21 bis 3 Uhr | Alle lassen Glühwürmchen an der alten Linde frei, die Lindengasse leuchtet (siehe [Wettbewerbe](#wettbewerbe-version-10)) |
| Kürbiswiegen | 25. Oktober, 9 bis 20 Uhr | Wilma wiegt die Riesenkürbisse (siehe [Wettbewerbe](#wettbewerbe-version-10)) |
| Laternenfest | 11. November ab 16 Uhr | Figuren und Nachbarn tragen leuchtende Laternen, die Nachbarn treffen sich auf dem Platz, Mira schickt einen Laternenstab |
| Winter-Geschenketag | 24. Dezember | Päckchen von allen Nachbarn ab „Bekannte“ und Kekse von Mira |
| Neujahrsfeuerwerk | 31. Dezember ab 18 Uhr | Raketen am Himmel, Countdown um Mitternacht, acht Raketen von Mira zum Selberzünden |

Zum Beginn eines Festes gibt es einen Titel mit kurzer Ankündigung. Die Briefe kommen sofort und
nur einmal pro Fest und Jahr. Figuren und Nachbarn begrüßen dich am Festtag mit eigenen Sätzen.
Feste richten sich nach der eigenen Zeitzone (`/pfote zeitzone`), die Laternen der Figuren nach
der Serverzeit, weil alle sie gleichzeitig sehen.

**Laternen (Version 1.1):** Am Laternenfest tragen Figuren und Nachbarn runde Papierlaternen auf
einem Stab, in 3D und in fünf Farben (jede Figur immer dieselbe). Auf den Seiten sind Sonne, Mond und
Sterne ausgeschnitten, das Papier leuchtet auch nachts, und ringsum wird es hell. Gründer:innen
bekommen von Mira einen Laternenstab, an manchen Tagen gibt es ihn auch bei Kiko. In der Hand (oder in
der zweiten Hand) leuchtet er das ganze Jahr. Das Licht ist ein Lichtblock nur zum Schein: Das Plugin
schickt ihn an alle in der Nähe (bis 48 Blöcke), in der Welt bleibt dort Luft. Bedrock zeigt die
Laternen flach, das Licht ringsum gibt es dort auch.

![Die Laternen in fünf Farben von beiden Seiten, darunter das Bild im Inventar](bilder/laternen.png)

### Geburtstage

Mit `/pfote geburtstag 24.12.` trägt jeder einmal seinen Geburtstag ein (ändern können ihn danach nur
Admins). An dem Tag gibt es einen Glückwunsch auf dem Bildschirm, Mira schickt einen Kuchen,
Nachbarn ab „Bekannte“ schreiben, und die Figuren in der Lindengasse gratulieren. Wer am 29. Februar Geburtstag hat,
feiert in anderen Jahren am 28.

Auch alle Nachbarn haben Geburtstag. Beim ersten Gespräch an dem Tag erzählen sie davon, und ein
Geschenk (außer einem ungeliebten) bringt zwei Freundschaftspunkte extra.

**Geburtstage herausfinden (Version 1.1).** Wann ein Nachbar Geburtstag hat, muss man erst erfahren:

- **Beim Plaudern** („Lass uns plaudern!“) erzählt ein Nachbar ab „Bekannte“ ab und zu von seinem
  Geburtstag (in drei von zehn Plaudereien, in den 14 Tagen davor immer).
- **Unter Freunden** wird auch getratscht: Ab „Freunde“ verrät ein Nachbar manchmal (in einer von vier
  Plaudereien), wann ein anderer Nachbar der Stadt Geburtstag hat, und zwar der, dessen Geburtstag als
  Nächstes kommt.
- **Am Geburtstag selbst** erzählt der Nachbar sowieso davon.

Was man erfahren hat, steht im Chat („Gemerkt: …“), in `/pfote bewohner` und in Miras
Nachbarliste im Rathaus; alles andere ist dort „noch ein Geheimnis“. Für bekannte Geburtstage kommt
einmal am Tag eine Erinnerung, wenn man in der Stadt ist: am Tag davor („Morgen hat … Geburtstag“) und
am Geburtstag selbst. Spielstände aus 1.0 kennen die Geburtstage der Nachbarn, mit denen man da schon
„Freunde“ war.

## Stadtprojekte (Version 0.6)

### Die Stadttafel und die Stadtmappe

Am Rand des Dorfplatzes steht in jeder Stadt eine Stadttafel aus Fichtenholz mit drei Schildern:
links Stadtname und Gründer:in, in der Mitte Miras letzter Stadtbericht (`✿✿✿··` heißt 3 von 5
Pfoten), rechts die Charta und was gerade gebaut wird. Ein Rechtsklick auf die Tafel öffnet die
**Stadtmappe** mit vier Seiten: Stadtbericht, Bauprojekte, Stadt-Charta und Bauwerke.
Hineinschauen und spenden dürfen alle, die die Stadt besuchen. Abstecken, abreißen und die Charta
wählen darf nur die Gründer:in. Ohne Tafel geht es mit `/pfote stadt mappe` (die Stadt, in der du
stehst, sonst deine) oder bei Mira im Rathaus. Städte von vor 0.6 bekommen ihre Tafel beim nächsten
Besuch, und zwar so, dass sie dem Rathaus Platz lässt.

### Bauprojekte

1. **Aussuchen.** Auf der Seite „Bauprojekte“ stehen 15 Bauwerke: Laterne, Parkbank, Vogelhaus,
   Wegweiser, Blumenbeet, Blumenbogen, Picknickplatz, Ziehbrunnen und Holzbrücke von Anfang an, dazu
   Springbrunnen (ab 2 Pfoten), Musikpavillon und Steinbrücke (ab 3), Windmühle und Leuchtturm (ab 4)
   und das Pfotendenkmal (bei 5 Pfoten). Sie kosten von 2.000 bis 150.000 Eicheln.
2. **Abstecken.** Ein Klick auf ein Bauwerk, und Bruno gibt dir ein Bauschild. Nimm es in die Hand
   und zeig auf den Boden: Grüne Funken zeigen, wo das Bauwerk stehen würde, rote, dass es dort
   nicht passt. Über der Schnellleiste steht dann, warum (Wasser, Hang, Grundstück eines Nachbarn,
   Bahnhof, schon belegt …). Seit Version 1.1 steht auf Java dazu das ganze Bauwerk als Geisterbild an
   der Stelle, grün umrandet, wenn es passt, sonst rot. Nur du siehst es, und es gleitet mit, wenn du
   auf eine andere Stelle zeigst. Die Vorderseite zeigt immer zu dir. Ein Rechtsklick steckt die
   Baustelle ab, und Bruno stellt einen Bauzaun und eine Spendenkasse auf. Brücken steckst du vom
   Ufer aus ab, quer über den Fluss. Der Leuchtturm steht nur am Strand. Wer das Bauschild
   wegwirft, gibt es Bruno zurück.
3. **Spenden.** An der Spendenkasse (Rechtsklick) geben alle, die die Stadt besuchen dürfen, Eicheln
   dazu, in Schritten von 100 bis 10.000. Das Schild auf der Kasse zeigt den Stand.
4. **Bauen.** Ist alles bezahlt, baut Bruno über Nacht: Ab 5 Uhr am nächsten Spieltag steht es.
   Eine Stiftertafel nennt die größten Spender:innen, und Wegweiser zeigen mit Pfeil und Entfernung
   zu Bahnhof, Platz, Strand und Haus.

Es gibt immer nur eine Baustelle zur Zeit und höchstens 40 Bauwerke pro Stadt
(`stadtprojekte.hoechstens`). Die Gründer:in kann eine Baustelle abbrechen, dann bekommen alle ihre
Spende zurück. Ein fertiges Bauwerk lässt sie auf der Seite „Bauwerke“ abreißen; der Boden wird
wieder wie vorher, Eicheln gibt es dafür nicht zurück. Bauwerke, Tafel und Kasse lassen sich nicht
abbauen, auch nicht von Freunden.

### Die Stadt-Charta

Jede Stadt kann sich eine Regel geben, immer genau eine. Die Gründer:in wählt sie auf der Seite
„Stadt-Charta“ oder im Gespräch mit Mira. Mira stempelt die Akte über Nacht, also gilt die Regel ab
dem nächsten Spieltag. Wechseln geht einmal am Tag. Die Regeln wirken nur in der eigenen Stadt:

| Regel | Wirkung |
|---|---|
| **Fundgrube** | Jeden Tag zwei Erdhügel mit Fossilien mehr |
| **Anglerglück** | Fische beißen schneller an (Wartezeit 60 %) |
| **Gute Nachbarschaft** | Der erste Plausch am Tag bringt einen Freundschaftspunkt mehr |
| **Fleißige Hände** | Neue Bauprojekte kosten 10 % weniger (es zählt der Preis beim Abstecken) |
| **Wildblumen** | Jeden Tag säen sich bis zu acht Blumen neben schon vorhandenen aus |

### Miras Stadtbericht

Jeden Morgen, sobald jemand in der Stadt ist, zählt Mira nach: Bäume, Blumen, liegen gebliebenes
Treibgut und fertige Bauwerke. Jede Kategorie bringt bis zu fünf Punkte:

| Punkte | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| Bäume (ab) | 40 | 70 | 100 | 130 | 160 |
| Blumen (ab) | 60 | 120 | 180 | 240 | 300 |
| Bauwerke (ab) | 1 | 2 | 4 | 6 | 9 |
| Ordnung (Treibgut seit gestern) | 4 oder 5 Stück | 3 | 2 | 1 | keins |

Ab 5 Punkten gibt es 2 Pfoten, ab 9 drei, ab 13 vier und ab 17 fünf. Eine frisch gegründete Stadt
hat 3 Pfoten (viel Wald, ein paar Blumen, noch nichts gebaut), und das erste Bauwerk bringt die
vierte. Als Baum zählt ein Stamm, der auf dem Boden steht und echte Blätter trägt; Setzlinge zählen
auch. Mira zählt in der ganzen Stadt bis zum Strand.

Ist Mira fertig, bekommt die Gründer:in eine kurze Nachricht, mit den Bauprojekten, die neu
dazugekommen sind. Im Gespräch mit Mira in der Stadt („Wie steht meine Stadt?“) liest sie vor, was
sie gezählt hat, und gibt einen Tipp für die schwächste Kategorie. Erreicht die Stadt zum ersten
Mal 4 oder 5 Pfoten, schreibt sie einen Brief mit Geschenk.

### Treibgut

Jeden Tag spülen Fluss und Meer ein bis drei Stück Treibgut an Strand und Ufer: Seetang, alte
Stiefel und leere Dosen. Ein Klick darauf sammelt es ein (das dürfen die Gründer:in und Freunde),
und es landet im Inventar. Was über Nacht liegen bleibt, drückt im Stadtbericht die Ordnung. Mehr
als acht Stück liegen nie herum (`stadtprojekte.treibgut-hoechstens`; 0 schaltet Treibgut ab).

## Möbel (Version 0.7)

![Die 85 Möbel in 15 Sets](bilder/moebel.png)

*Alle 85 Möbel in ihren 15 Sets, so wie das Ressourcenpaket sie zeigt (Vorschau aus dem Paketbau).
Die Sets Imkerei und Fernweh kamen mit Version 0.9 dazu und gibt es nur in der Lindengasse, das Set
Wolkeninsel nur bei Greta. Hobbyzimmer und Flohmarkt kamen mit Version 1.0 zu Momo, mit Version 1.1
das Garten-Set in Junipers Gärtnerei und die drei Pokale der Naturtage, die es nur als Preis gibt.*

Eingerichtet wird mit eigenen Möbeln: 85 Stücke in 15 Sets, vom Kirschholzstuhl bis zum
Gartenzwerg, jedes mit eigenem 3D-Modell. Sie stehen auf dem Blockraster, drinnen im Haus und draußen
in der Stadt. Normale Minecraft-Blöcke gehen weiterhin.

### Aufstellen, drehen, einpacken

- **Aufstellen:** Das Möbel in die Hand nehmen und hinschauen. Ein Umriss zeigt, wohin es käme: grün,
  wenn es passt, rot, wenn nicht, und die Aktionsleiste sagt, warum. Ein Rechtsklick stellt es auf,
  mit der Vorderseite zu dir. Bilder hängen sich an die Wand, auf die du klickst.
- **Drehen:** Schleichen und rechtsklicken dreht es um eine Vierteldrehung, wenn dafür Platz ist.
- **Einpacken:** Ein Linksklick packt es wieder ein, samt allem, was darauf steht.
- **Benutzen:** Ein Rechtsklick. Auf Stühlen, Sesseln, Sofa, Bett, Hocker, Liegestuhl, Hängematte,
  Sitzsack und Schaukelstuhl sitzt du dann (mit leerer Hand; Schleichen zum Aufstehen). Lampen,
  Laternen, Aquarium und Kaminofen gehen an und aus, die Uhren sagen die Zeit, im Bücherregal und im
  Bücherstapel blätterst du in einem Buch, und der Globus dreht sich und zeigt auf eine Stadt, in die
  du gleich reisen kannst. Das Grammophon spielt einen kleinen Walzer, das Schlagzeug einen
  Trommelwirbel (beides hören alle in der Nähe), und unter dem Mikroskop liegt jedes Mal etwas
  anderes. An der Werkbank bastelst du auf dem Handwerksfeld von Minecraft (3 × 3).
- **Wer darf:** Aufstellen, drehen, einpacken und das Licht schalten dürfen die Gründer:in und ihre
  Freunde. Gäste dürfen sich setzen, auf die Uhr schauen, blättern, den Globus drehen, Musik machen
  und mikroskopieren.

| Art | Wohin | Möbel |
|---|---|---|
| Bodenmöbel (36) | auf festen Boden, auch auf einen Teppich | Stühle, Sessel, Sofa, Bett, Tische, Kommode, Bücherregal, Herd, Schrank, Kaminofen, Leselampe, Standuhr, Fensterblatt, Bienenkasten, Kofferstapel, Fernrohr, Seekiste, Hängematte, Bambussessel, Topfpalme, Staffelei, Werkbank, Schachtisch, Hantelständer, Pokalvitrine, Sitzsack, Schaukelstuhl, Frisierkommode, Schlagzeug, Kaugummiautomat |
| Kleines (18) | auf den Boden oder auf Tische, Kommode, Bücherregal, Herd und Küchenschrank | Blütenvase, Teekanne, Brotkorb, Globus, Bücherstapel, Buddelschiff, Sturmlaterne, Muschellampe, Kaktus, Tulpentopf, Bienentränke, Korallenlampe, Nähmaschine, Wollkorb, Mikroskop, Grammophon, Mondlampe, Aquarium |
| Teppiche (5) | flach auf den Boden; Möbel passen obendrauf | Flickenteppich, Pfotenteppich, Kompassteppich und Wolkenteppich (2 × 2), Läufer (3 × 1) |
| Wandschmuck (6) | an eine feste Wand | Landschaftsbild, Pfotenbild, Wanduhr, Rettungsring, Lichterkette, Weltkarte |
| Deckenlampen (5) | an die Decke | Hängelampe, Blumenampel, Wabenlampe, Lampion, Ballon-Mobile |

- **Raster:** Jedes Möbel belegt ganze Blöcke. Sofa, Hüttentisch, Schreibtisch, Hängematte,
  Landschaftsbild, Lichterkette und Weltkarte sind zwei Blöcke breit, Bett und Liegestuhl zwei lang,
  Bücherregal, Kaminofen, Leselampe, Standuhr, Fensterblatt, Fernrohr, Topfpalme, Staffelei,
  Werkbank, Pokalvitrine, Schaukelstuhl, Frisierkommode und Kaugummiautomat zwei hoch. Bodenmöbel
  sind fest, durch sie läuft man nicht hindurch. Kleines, Teppiche, Wandschmuck und Deckenlampen sind
  es nicht, ebenso der Schirm der Leselampe und die Blätter des Fensterblatts.
- **Licht:** Elf Möbel leuchten richtig, vom Aquarium (Stufe 6) bis zu Leselampe und Hängelampe
  (14). Ausgeschaltet zeigen sie eine dunkle Fassung ihres Modells.
- **Geschützt:** Möbel lassen sich nicht abbauen, wegsprengen oder mit Kolben verschieben, und Wasser
  läuft nicht hinein. Auch der Boden darunter und die Wand dahinter bleiben, solange etwas darauf
  steht oder daran hängt. Wer die Möbel anfassen darf, packt sie mit einem Linksklick ein.
- **Draußen:** Auf einer abgesteckten Baustelle stellt man keine Möbel auf, und wo Möbel stehen,
  lässt sich kein Bauprojekt abstecken.
- **Höchstens 400 Möbel pro Stadt** (einstellbar, siehe unten).

### Momos Möbelecke und der Möbelkatalog

- **Momos Möbelecke:** Momo hat in Kikos Laden in der Lindengasse jeden Tag acht Möbel aus zehn Sets im Angebot; die Auswahl
  wechselt um Mitternacht. Die Sets Imkerei und Fernweh gibt es nur in der Lindengasse, das Set
  Wolkeninsel nur bei Greta, das Garten-Set nur in Junipers Gärtnerei, die Pokale nur als Preis am
  Naturtag. Ansprechen und „Zeig mir die Möbel!“ wählen. Kiko kauft Möbel für ein Viertel des Preises
  wieder an.
- **Der Katalog:** Jedes Möbel, das du kaufst, aufstellst oder einpackst, kommt in deinen
  Möbelkatalog. Möbel aus anderen Städten auch: Ein Rechtsklick auf ein Stück, das du noch nicht
  kennst, und schon hast du es dir „abgeguckt“. Im Chat steht dann, wie viele der 85 du schon hast.
  Nur die Pokale der Naturtage lassen sich nicht abgucken: Die muss man gewinnen.
- **Nachbestellen:** `/pfote katalog` oder bei Momo „Mein Möbelkatalog“. Jedes Set hat eine Seite,
  unbekannte Möbel sind Fragezeichen. Ein Klick auf ein Möbel bestellt 1, 2 oder 4 Stück zum
  Ladenpreis, dazu kommt einmal Porto. Momo baut es nach, und Otto bringt das Paket mit der nächsten
  Postrunde in den Briefkasten, zusammen mit einem Brief von Momo. Ist die Post ausgeschaltet, reicht
  Momo es dir sofort. Gewonnene Pokale stehen im Katalog, aber Momo baut sie nicht nach.

## Die Lindengasse (Version 0.9)

![Die Lindengasse von Süden](bilder/lindengasse.png)

*Die Lindengasse von Süden (Vorschau aus den Tests): links der Bahnhof am Bach, in der Mitte der
Lindenplatz mit der alten Linde, rechts Gretas Ballonwiese. Rund um die Gasse liegen Kikos Laden,
Junipers Gärtnerei mit dem Gewächshaus, das Museum mit dem grünen Kupferdach, die Post, Bank und
Bauamt, Rowans Laube, Sashas Atelier, das Café Gemächlich, Wilmas Imkerei, Zaras Wagen, das
Schwarze Brett, die Siegertafel der Naturtage und, dunkel am Bach, der Eingang zum Sternenkeller.*

Die Lindengasse ist die Einkaufsstraße für alle auf dem Server. Sie liegt in einer eigenen Welt
(`pfotenhain_lindengasse`), die das Plugin selbst anlegt und bebaut: eine gepflasterte Gasse mit
Linden, Laternen, Blumenkästen und Bänken, ringsum Wald und ein Bach.

- **Hinkommen:** Jeder Fahrplan hat einen Eintrag „Lindengasse“, dazu gibt es `/pfote lindengasse`.
  Zurück geht es mit der Glocke am Bahnhof der Gasse.
- **Alles an einem Ort (Version 1.1):** Die Lindengasse ist das ganze Zentrum. Mira wartet am
  Bahnhof, Kiko und Momo haben ihren Laden, Juniper die Gärtnerei, Dr. Tamsin das Museum, Otto die
  Post, Penny und Bruno teilen sich Bank und Bauamt, und samstagabends brennt Rowans Lagerfeuer in
  der Laube. Das alte Dorf gibt es nicht mehr; Mira hat in jeder Stadt ihr eigenes Rathaus.
- **Gemütlich wie in den Städten:** kein Hunger, kein Schaden, keine Monster. Die Gasse färbt sich mit
  den Jahreszeiten, und es regnet und schneit wie überall. Tagsüber läuft das Stück „Lindengasse“, im
  Café knistert der Kamin.
- **Für alle gleich:** Die Gasse gehört allen. Bauen und abbauen darf dort niemand außer der
  Verwaltung (`pfotenhain.admin`), Türen und Glocke gehen aber.
- **Wer wann da ist:** Die Figuren stehen von selbst an ihren Plätzen. Zara kommt an zwei Tagen pro
  Woche, nie an zwei Tagen hintereinander; welche das sind, wechselt jede Woche und ist für alle
  gleich. Elio hält jeden Tag von 13 bis halb drei Mittagsschlaf und döst dann hinter der Theke. Beides
  richtet sich nach der Uhr des Servers.
- **Schilder:** Am Schwarzen Brett hängen Wilmas Wochenbestellung, Zaras Tage und die Zeiten des
  Sternenkellers. Am Wagen steht, ob Zara heute da ist oder wann sie wiederkommt, auf der Tafel vor dem
  Café das Getränk der Jahreszeit (mittags: „Pssst! Mittagsschlaf“) und an der Siegertafel der Stand
  des Naturtags.
- **Greta** wartet mit dem Heißluftballon auf der Wiese im Osten und fliegt zur
  [Wolkeninsel](#die-wolkeninsel-version-10).

### Wilmas Imkerei

Bei Wilma gibt es den **Bienenkasten** (3.000 Eicheln), die Bienentränke und jeden Tag ein paar
Blumen. Der Kasten ist ein Möbel für draußen und kommt in die eigene Stadt.

- **Honig sammeln:** Über Nacht sammeln die Bienen den Honig des Vortags. In einen Kasten passen drei
  Gläser; ein Rechtsklick erntet sie, und Bienen summen um den Kasten. Mit zwölf oder mehr Blüten im
  Umkreis (sechs Blöcke zur Seite, drei nach oben und unten) gibt es im Frühling etwa ein Glas am Tag,
  im Sommer etwas mehr, im Herbst gut die Hälfte. Im Winter ruhen die Bienen. Regnet es in den
  Flugstunden (6 bis 20 Uhr), wird es weniger, bei Dauerregen halb so viel. Topfblumen zählen auch.
- **Sechs Sorten:** Die Sorte richtet sich nach der Blütenfarbe, die ringsum überwiegt: gelb
  (Löwenzahn, Sonnenblume) gibt Löwenzahnhonig, rot und rosa Rosenhonig, lila und blau Fliederhonig,
  weiß und bunt gemischt Wiesenhonig. Kirschblütenhonig gibt es nur im Frühling unter blühenden
  Kirschbäumen. Fast ohne Blüten, aber mit viel Laub ringsum, machen die Bienen Waldhonig.
- **Wilmas Wochenbestellung:** Jede Woche sucht Wilma zwei bis vier Gläser einer Sorte (im Winter
  irgendeine). Wer liefert, bekommt das Anderthalbfache von Kikos Preis, einmal pro Woche. Nach der
  dritten Lieferung bedankt sich Wilma mit einer Wabenlampe.
- **Und sonst:** Kiko kauft Honig an, und Nachbarn freuen sich über Honig als Geschenk.

### Zaras Schatzkarten

An ihren beiden Tagen verkauft Zara **Schatzkarten** der eigenen Stadt (1.000 Eicheln, eine pro Tag,
höchstens drei mit ungehobenem Schatz). Die Karte ist eine Zeichnung der Stadt von oben mit einem
Kreuz und einem Pfeil für die eigene Position.

- **Suchen:** Mit der Karte in der Hand verrät die Anzeige über der Leiste „Eiskalt … Lauwarm … Heiß!“
  und ob man näher kommt. Bei „Glühend heiß!“ gräbt man mit der Schaufel (ein Block daneben geht auch).
  Ist auf dem Kreuz inzwischen gebaut, rückt der Schatz zur nächsten freien Stelle, und die Zeichnung
  zieht mit.
- **Die Truhe:** Kurz taucht eine Truhe auf, und der Fund schwebt heraus: meist ein Stück aus dem
  Möbelset **Fernweh** (Kofferstapel, Fernrohr, Weltkarte, Seekiste, Kompassteppich, Lampion), das es
  nur so gibt, sonst ein Beutel mit 800 bis 2.000 Eicheln oder etwas „fast Echtes“: eine Krone aus
  Goldpapier, ein Drachenei, das ein bemalter Kiesel ist, ein Meteorit, der verdächtig nach Kartoffel
  aussieht, und mehr. Spätestens jede dritte Truhe hat ein Möbel, bis das Set komplett ist.
  Verträumte und neugierige Nachbarn lieben die Fundstücke, grummelige können damit nichts anfangen.
- **Zaras Geschichten:** Wer fragt, hört von ihren Reisen in die Berge, ans Meer, in den Wald und in die
  Wüste.

### Sashas Atelier

![Die zwölf Accessoires aus Sashas Atelier](bilder/accessoires.png)

- **Accessoires:** Zwölf Stücke für den Kopf mit eigenen 3D-Modellen: Strohhut, Bommelmütze, Zylinder,
  Barett, Regenhut, Kapitänsmütze, Blumenkranz, Rund- und Herzbrille und Ohrenreifen (Katze, Fuchs,
  Hase). Barett und Rundbrille gibt es immer, von den anderen jeden Tag vier. Aufgesetzt wird wie ein
  Helm: Rechtsklick mit dem Accessoire in der Hand oder in den Kopf-Platz legen. Schicke und fröhliche
  Nachbarn freuen sich, wenn man ihnen eins schenkt.

![Sashas Porträts von allen 40 Nachbarn](bilder/portraets.png)

- **Porträts:** Sasha malt Nachbarn, mit denen man beste Freunde ist, auch wenn sie inzwischen
  woanders wohnen (2.500 Eicheln). Otto bringt das Bild mit der nächsten Post, zusammen mit einem
  Brief von Sasha (ist die Post ausgeschaltet, reicht Sasha es gleich). Es ist eine Karte für den
  Bilderrahmen.

### Café Gemächlich

Im Café arbeitet **Elio**, ein Faultier, das sich für alles Zeit nimmt. Elio macht Getränke zum
Mitnehmen; getrunken wird mit gedrückter rechter Maustaste. Danach wirkt das Getränk eine Weile, und
eine Leiste oben am Bildschirm zeigt, wie lange noch. Es wirkt immer nur ein Getränk; ein neues löst
das alte ab. `/pfote zeit` zeigt die Restzeit auch.

| Getränk | Wann | Wirkung | Dauer | Eicheln |
|---|---|---|---|---|
| Espresso | immer | Flinke Pfoten: schneller laufen | 10 Min. | 120 |
| Lindenblütentee | immer | Plauderlaune: Das erste Gespräch des Tages mit einem Nachbarn bringt einen Freundschaftspunkt mehr | 30 Min. | 150 |
| Honigmilch | immer | Süßer Duft: mehr Insekten in der Nähe | 20 Min. | 140 |
| Geduldstee | immer | Anglerruhe: Fische beißen schneller an | 20 Min. | 140 |
| Kirschblütenlimo | Frühling | Frühlingshüpfer: höher springen | 20 Min. | 160 |
| Pfirsich-Eistee | Sommer | Spürnase: Erdhügel und Treibgut funkeln, die Schatzkarte zählt die Schritte | 20 Min. | 160 |
| Kürbis-Chai | Herbst | Zimtduft: Kiko zahlt beim Ankauf 10 % mehr | 15 Min. | 180 |
| Kakao mit Sahne | Winter | Winterlicht: im Dunkeln gut sehen | 30 Min. | 160 |

- **Bestellen:** Ansprechen, „Die Karte, bitte.“ wählen und ein Getränk anklicken. Elio lässt sich ein
  paar Sekunden Zeit (es dampft und zischt), dann landet der Becher im Inventar. Was Elio empfiehlt,
  hängt von der Jahreszeit ab.
- **Stempelkarte:** Jeder zehnte Becher geht aufs Haus.
- **Das Übliche:** Elio merkt sich, was man bestellt. Ab drei Bechern derselben Sorte fragt Elio „Wie
  immer?“, und ein Klick genügt. Beim ersten Mal kommt ein Brief mit einem Becher davon.
- **Mittagsschlaf:** Von 13 bis halb drei döst Elio, dann gibt es nichts. Wer während der Zubereitung
  geht, bekommt den Becher beim nächsten Betreten des Servers.
- **Verschenken:** Nachbarn freuen sich über Getränke und Honig wie über eine Leckerei.

### Der Sternenkeller (Version 1.1)

![Der Sternenkeller: der Eingang in der Lindengasse und der Club darunter](bilder/sternenkeller.png)

*Links der Eingang in der Gasse mit Vordach, Laternen und dem Schild mit den Öffnungszeiten, rechts der
Club darunter, aufgeschnitten: Saftbar, Tanzfläche, Bühne mit Pult und Boxen, Lounge mit Sofa
(Vorschau aus den Tests).*

Gegenüber vom Haus am Bach steht ein kleines dunkles Haus mit lila Vordach. Seine Tür führt tief
hinunter in den **Sternenkeller**, einen Club für alle auf dem Server. Dort legt **Lux** auf, ein Luchs
mit Kopfhörern und Bomberjacke.

- **Wann:** Standard ist freitags und samstags von 20 bis 2 Uhr nach der Uhr des Servers (`club` in
  `config.yml`). Wer eine eigene Zeitzone eingestellt hat, liest und hört die Zeiten so, wie sie auf der
  eigenen Uhr stehen; nur Schild und Aushang, die alle sehen, bleiben bei der Uhr des Servers. Öffnet
  der Club, sagt der Server allen Bescheid, egal wo sie gerade sind. Fünf Minuten vor Schluss sagt es
  Lux im Keller an, dann geht es für alle hinaus in die Gasse. Ist zu, bleibt die Tür zu, und es kommt
  eine Meldung mit den Zeiten und dem nächsten Abend. Das Schild neben der Tür und der Aushang am
  Schwarzen Brett zeigen, wann offen ist; `/pfote club` sagt es auch, und wenn offen ist, wie viele
  gerade da sind.
- **Hinein und hinaus:** Die Tür in der Gasse bringt einen hinunter, die Tür im Keller wieder hinauf.
  Einen Befehl dafür gibt es nicht, man geht hin.
- **Musik:** Im Keller laufen die drei Disco-Stücke „Glitzerkugel“, „Mondscheintanz“ und
  „Sternenfunk“ (die Reihe `club`), ohne Umgebungsgeräusche.
- **Licht im Takt:** Die Tanzfläche aus 7 × 7 Glasplatten leuchtet bunt im Takt genau der Musik, die
  man selbst hört: Weil jedes Stück bei jedem zu einer anderen Zeit beginnt, rechnet das Plugin für jeden
  Gast aus dessen Stück und den Taktanfängen den Schlag und färbt die Fläche nur für ihn. Alle vier
  Takte wechselt das Muster: Schachbrett, Ringe von der Mitte nach außen, eine schräge Welle, ein
  laufendes Kreuz und Funkeln. Unter der Decke dreht sich die Discokugel und wirft auf jedem Schlag
  bunte Lichtpunkte an Wände und Decke; über den Plattenspielern tanzen Noten, und Lux schwingt die
  Pfoten im Takt.
- **Tanzen:** Wer auf der Fläche im Takt springt oder sich duckt, lässt sie unter den Füßen funkeln,
  für alle zu sehen. Die Leiste über dem Inventar zählt mit („♪ Im Takt! ×5“), und alle sechzehn
  Schritte im Takt gibt es einen Tanzstern mit Glitzern und Klang. Wer aus dem Takt kommt, fängt
  einfach neu an.
- **Lieder wünschen:** Lux spielt auf Wunsch eins der drei Stücke oder ein zufälliges, für alle im
  Keller. Danach ist eine Minute Pause, bis der nächste Wunsch geht.
- **Und sonst:** Eine Saftbar mit Hockern (Kakao, Limo und Sternenpunsch stehen auf der Tafel), eine
  Lounge mit Sofa und Tischchen und eine Bühne mit Pult, Boxen und Amethyst. Lux ist nur da, solange
  der Club offen hat.

## Die Wolkeninsel (Version 1.0)

![Zwei Wolkeninseln](bilder/wolkeninsel.png)

*Zwei der 32 Wolkeninseln (Vorschau aus den Tests): ein Ring aus Strand und Wiese um eine türkise
Lagune mit Steg, dazu Palmen, Bambus, der Blütenbaum auf dem Hügel, ein Quellteich und Gretas
gelandeter Ballon mit dem Korb.*

Greta fliegt mit dem Heißluftballon von der Lindengasse zur Wolkeninsel. Die Inseln liegen in einer
eigenen Welt über einem Wolkenmeer (`pfotenhain_wolkeninsel`), die das Plugin selbst anlegt. Jede
Fahrt landet auf einer von 32 Inseln, jede mit eigenem Namen und eigener Form: ein Ring aus Strand
und Wiese, innen eine türkise Lagune mit Korallen und einem Steg, auf dem Ring Palmen mit
Kokosnüssen, Bambus, ein Hügel mit Blütenbaum und ein Quellteich. Gleichzeitig können so 32 Gruppen
unterwegs sein, jede auf ihrer eigenen Insel.

- **Buchen:** Greta ansprechen und „Ab in die Wolken!“ wählen. Eine Fahrt kostet 800 Eicheln, einmal
  pro Spieltag. Nach der ersten Buchung wartet Greta 30 Sekunden auf Mitflieger; bis zu vier passen in
  den Korb. Die Anzeige über der Leiste zählt herunter. Wer sich bis dahin mehr als 24 Blöcke vom
  Ballon entfernt oder den Server verlässt, bekommt die Eicheln zurück.
- **Der Flug:** Der Ballon steigt auf, und kurz darauf steht die Gruppe im Korb auf der Insel. Greta
  ist mitgeflogen und wartet neben dem Ballon. Auf der Insel regnet es nie, und es läuft das Stück
  „Wolkeninsel“. Die Tageszeit ist dieselbe wie überall.
- **Die Aufgabe:** Jede Fahrt hat eine gemeinsame Aufgabe, die Greta bei der Landung erklärt:
  - **Gretas Federn** einsammeln, die beim Landen davongeweht sind. Sie leuchten und liegen überall
    auf der Insel, auch am Ende des Stegs. Aufgesammelt werden sie im Vorbeigehen.
  - **Fische fürs Logbuch** angeln oder
  - **Insekten zählen**, also mit dem Kescher fangen.

  Es zählen nur Tiere der Insel. Wie viel es braucht, hängt von der Gruppe ab: allein 8 Federn oder
  5 Tiere, jede weitere Person bringt 2 dazu (zu viert 14 Federn oder 11 Tiere). Die Leiste oben am
  Bildschirm zeigt den Stand und die Restzeit, und alle sehen, wer gerade etwas beigetragen hat.
  „Wie weit sind wir?“ fragt Greta nach dem Stand.
- **Gretas Dank:** Ist die Aufgabe geschafft, bekommt jeder in der Gruppe 1.500 Eicheln und ein Stück
  aus dem Möbelset **Wolkeninsel**, das es nur so gibt: Hängematte, Bambussessel, Korallenlampe,
  Topfpalme, Wolkenteppich und Ballon-Mobile. Es ist immer ein Stück, das im eigenen Möbelkatalog
  noch fehlt. Wer das Set schon ganz hat, bekommt stattdessen die Hälfte mehr Eicheln (mindestens
  500 extra). Nach dem ersten geschafften Ausflug schreibt Greta einen Brief.
- **Heimflug:** Ein Ausflug dauert 25 Minuten. Fünf Minuten und eine Minute vorher ruft Greta, dann
  landen alle wieder am Ballon in der Lindengasse. Wer früher heim möchte, sagt es Greta; die anderen
  bleiben, bis die Zeit um ist.
- **Sicher oben:** Wer von der Insel fällt oder zu weit hinausläuft, fängt Greta mit dem Ballonseil
  wieder ein, zurück in den Korb. Wer sich auf der Insel abmeldet, wacht beim nächsten Mal in der
  Lindengasse auf. Bauen und abbauen darf auf der Insel niemand außer der Verwaltung, so bleibt jede
  Insel für den nächsten Ausflug, wie sie ist.

### Die Tiere der Wolkeninsel

Zehn Fische und zehn Insekten leben nur auf der Wolkeninsel, dafür das ganze Jahr und auf Nord- und
Südhalbkugel gleich. Umgekehrt gibt es dort oben keine Tiere aus den Städten. Wie alle anderen kommen
sie ins Sammelbuch und ins Museum, mit dem Fundort „Wolkeninsel“.

| Wo | Tiere |
|---|---|
| Lagune | Anemonenfisch, Kofferfisch (immer), Doktorfisch, Falterfisch, Papageifisch (tagsüber), Feuerfisch (abends und nachts), Mantarochen (nachmittags bis abends) |
| Quellteich | Neonsalmler (immer), Skalar (tagsüber), Arowana (abends und nachts) |
| Blumen | Glasflügelfalter, Vogelfalter, Orchideenmantis (tagsüber) |
| Luft und Licht | Morphofalter (tagsüber), Atlasspinner (nachts an den Laternen) |
| Bäume | Wandelndes Blatt (immer), Goliathkäfer (tagsüber), Laternenträger (abends) |
| Boden und Wasser | Herkuleskäfer (abends und nachts), Helikopterlibelle (tagsüber am Wasser) |

## Das Tagebuch (Version 1.0)

Jede Gründer:in bekommt gleich bei der Gründung ein Tagebuch, wer schon eine Stadt hat, beim nächsten
Betreten des Servers. Es schreibt sich selbst: Was man erlebt, steht als kurzer Eintrag mit Datum
darin.

| Was passiert | Eintrag |
|---|---|
| Ein neuer Fisch oder ein neues Insekt | „Zum ersten Mal einen Hecht gefangen (87 cm).“ |
| Ein neuer Größenrekord | „Neuer Rekord: Hecht mit 102 cm.“ |
| Nachbarn ziehen ein | „Neu in der Nachbarschaft: Brösel.“ |
| Eine neue Freundschaftsstufe (beim Dankeschön) | „Brösel und ich sind jetzt befreundet.“ |
| Ein Hausbesuch | „Brösel war zu Besuch: 4 Pfoten für mein Haus.“ |
| Eine Ballonfahrt | „Mit Greta im Ballon zur Wolkeninsel geflogen.“ |
| Ein Fest | „„Laternenfest“ mitgefeiert.“ |
| Der eigene Geburtstag | „Heute hatte ich Geburtstag! Alle haben an mich gedacht.“ |
| Ein Brief bei Otto | „Einen Brief an Brösel geschrieben.“ |
| Wettbewerbe: säen, wiegen, Glühwürmchen freilassen | „Beim Kürbiswiegen: 512,3 kg!“ |

**Kapitel.** Zwölf Kapitel schlagen sich nach und nach auf. Ein neues kommt mit Titel, Klang und
einem Eintrag („Neues Kapitel: Angelglück“) und erzählt im Buch eine kleine Geschichte aus Sicht der
Gründer:in.

| Kapitel | Schlägt sich auf, wenn … |
|---|---|
| Ein neues Zuhause | die Stadt gegründet ist |
| Angelglück | zehn verschiedene Fische gefangen sind |
| Krabbelkunde | zehn verschiedene Insekten gefangen sind |
| Der ganz große Fang | ein Fisch mindestens 100 cm lang war |
| Gute Nachbarschaft | man mit drei Nachbarn mindestens „Freunde“ ist |
| Beste Freunde | man mit jemandem „beste Freunde“ ist |
| Fünf Pfoten | ein Gast das Haus mit fünf Pfoten bewertet hat |
| Offene Tür | fünfmal Nachbarn zu Besuch waren |
| Über den Wolken | man mit Greta zur Wolkeninsel geflogen ist |
| Festtage | drei Feste mitgefeiert sind |
| Post für alle | fünf Briefe geschrieben sind |
| Eingerichtet | zwanzig Möbel im Möbelkatalog stehen |

Was schon vor dem Tagebuch geschafft war, zählt mit: Sammlung, Rekorde, Freundschaften, Möbelkatalog
und Ballonfahrten. Solche Kapitel stehen beim ersten Aufschlagen schon darin, ohne Fanfare.

**Das Buch.** Vorn stehen Titelseite und Inhaltsverzeichnis mit Häkchen und Fortschritt
(„○ Angelglück 7/10“), dann je eine Seite für jedes aufgeschlagene Kapitel, dann „Noch verschlossen“
mit dem, was jeweils fehlt, und zuletzt die Einträge nach Tagen. Das Buch hat höchstens 50 Seiten;
werden es mehr, stehen die neuesten Einträge darin. Der Spielstand merkt sich die letzten 250.

**Lesen.** Auf Java schlägt ein Rechtsklick immer den neuesten Stand auf. Auf Bedrock wird das Buch
frisch beschrieben, sobald man es in die Hand nimmt, und lässt sich dann wie jedes Buch lesen. Ist
es verloren gegangen, gibt `/pfote tagebuch` ein neues. Wer das Tagebuch von jemand anderem in die
Hand bekommt, liest den Stand, den es beim Weitergeben hatte.

## Wettbewerbe (Version 1.0)

Zwei Feste im Jahr sind Wettbewerbe zum Mitmachen. Beide stehen in `feste.yml` (Effekt `kuerbis`
bzw. `gluehwuermchen`) und lassen sich dort verschieben; Saat und Einladung wandern mit.
`/pfote wettbewerb` zeigt den Stand von beiden.

### Riesenkürbis

| Wann | Was |
|---|---|
| ab 1. September | Wilma gibt Samen aus („Ich hab Fragen.“, dann „Riesenkürbisse?“), dazu eine Gießkanne, wenn man keine hat. Wer eine Stadt hat, bekommt außerdem einen Brief von Wilma. |
| bis 25. Oktober, 9 Uhr | säen und gießen |
| 25. Oktober, 9 bis 20 Uhr | Kürbiswiegen bei Wilma in der Lindengasse |
| zwölf Stunden danach | Auswertung; die Briefe kommen mit der nächsten Post |

**Säen.** Mit dem Samen in der Hand oben auf einen Block klicken. Das Beet braucht 3 × 3 Blöcke Wiese,
Erde oder Acker draußen in der eigenen Stadt und darüber vier Blöcke Platz; Gras und Blumen dürfen
dort stehen. Pro Jahr wächst ein Kürbis. Ist der Samen verloren gegangen, gibt Wilma einen neuen, und
eine verlorene Gießkanne ersetzt sie auch.

**Gießen.** Mit der Gießkanne auf den Kürbis klicken, einmal am Spieltag. Freunde und Gäste dürfen
mitgießen, es zählt aber auch dann nur einmal am Tag. Ohne Gießkanne zeigt ein Klick, wie schwer er
ist und ob er heute schon Wasser hatte.

**Wachsen.** Der Kürbis legt an jedem gegossenen Tag zu, erst langsam, dann immer schneller und über
900 kg kaum noch. Wer jeden Tag gießt, bekommt einen Bonus, der bis zum siebten Tag am Stück steigt.
Ein bisschen Glück ist auch dabei.

| Stufe | ab | So sieht er aus |
|---|---|---|
| 1 | dem Säen | ein einzelner Kürbis mit Stiel |
| 2 | 25 kg | ein Kreuz aus fünf Kürbissen, darauf einer |
| 3 | 120 kg | 3 × 3 Kürbisse, darauf ein Kreuz |
| 4 | 350 kg | zwei volle Lagen und oben ein Kreuz: 3 × 3 × 3 Blöcke |

Über die ganze Saison (54 Tage) wird ein Kürbis, der jeden Tag Wasser bekommt, rund 800 kg schwer;
bei jedem zweiten Tag sind es etwa 150 kg, bei jedem dritten 70 kg. Solange er wächst, lässt er sich
nicht abbauen, verschieben, sprengen oder anzünden.

**Wiegen.** Am Wiegetag begrüßt Wilma mit „Kürbiswiegen!“, und „Wieg meinen Kürbis!“ wiegt ihn. Ihre
Helfer holen ihn dafür aus der Stadt ab, und es gibt Kürbiskuchen: ein Stück pro 50 kg, mindestens
eins, höchstens 16. „Wer liegt vorn?“ nennt den bisher schwersten. Bei gleichem Gewicht liegt vorn,
wer zuerst gewogen hat. Ein Kürbis, der nicht gewogen wurde, bleibt nach der Auswertung als Deko
stehen und lässt sich abbauen.

**Preise** (per Brief von Wilma): Platz 1 eine Pokalvitrine, Platz 2 drei Kürbis-Chai, Platz 3
sechs Kürbiskuchen, alle anderen zwei Kürbiskuchen.

### Glühwürmchen-Nacht

Am 24. Juni von 21 bis 3 Uhr. Zwei Wochen vorher lädt Elio per Brief ein; Glühwürmchen gibt es im
Juni von 19 bis 4 Uhr. In der Nacht nimmt man an der alten Linde (bis zehn Blöcke vom Stamm) ein
Glühwürmchen in die Hand und klickt: Es fliegt als Lichtspur hinauf unter das Blätterdach. Wer dabei schleicht,
lässt alle aus der Hand auf einmal fliegen.

Gezählt wird für alle zusammen:

| Glühwürmchen | Es leuchtet … |
|---|---|
| unter 5 | ein paar Lichter unter dem Blätterdach |
| ab 5 | „Die alte Linde funkelt.“ |
| ab 15 | „Der ganze Lindenplatz leuchtet.“ |
| ab 30 | „Bis in die Gasse hinein glitzert es.“ |
| ab 50 | „Die Lindengasse strahlt wie ein Sternenhimmel!“ |

Jede neue Stufe kündigt sich bei allen in der Gasse mit Titel und Klang an, und Elio nennt in seiner
Begrüßung den Stand. Nach der Nacht bedankt sich Elio bei allen, die mitgemacht haben, mit zwei
Bechern Lindenblütentee, bei 50 oder mehr mit zwei Glühwürmchenbüschen.

Ausgewertet wird jeweils zwölf Stunden nach dem Ende (Serverzeit), damit auch Spieler mit einer
anderen Zeitzone ihr Fest ganz haben. Der Stand liegt in `plugins/Pfotenhain/wettbewerbe.yml`.

### Naturtage (Version 1.1)

Jede Woche ist Naturtag, für alle auf dem Server zusammen: Standard ist samstags
(`naturtage.wochentag`), von 5 Uhr früh bis 5 Uhr am nächsten Morgen nach der Uhr des Servers. Im
Wechsel ist Angeltag und Krabbeltag. In Monaten, in denen kaum Insekten unterwegs sind (im Winter),
wird auch am Krabbeltag geangelt.

- **Mitmachen:** Anmelden muss sich niemand. Jeder Fisch bzw. jedes Insekt, das man an dem Tag fängt,
  zählt, ganz gleich, in welcher Stadt oder auf der Wolkeninsel. Nach jedem Fang, der Punkte bringt,
  steht im Chat, wie viele es sind und auf welchem Platz man liegt; wer neu vorn liegt, erfahren alle
  (höchstens alle anderthalb Minuten).
- **Angeltag:** Ein Fisch bringt 50 bis 100 Punkte, je nachdem, wo seine Größe zwischen dem kleinsten
  und dem größten Maß seiner Art liegt, mal seine Seltenheit (1 bis knapp 2). Es zählen die drei
  besten verschiedenen Arten, jede mit dem besten Fang.
- **Krabbeltag:** Jede verschiedene Insektenart bringt einmal 10 Punkte mal Seltenheit. Vielfalt
  gewinnt, nicht Masse.
- **Gleichstand:** Vorn liegt, wer die Punkte zuerst hatte.
- **Siegertafel:** Am Lindenplatz steht die Siegertafel mit einem kleinen Treppchen. Am Naturtag zeigt
  sie den Stand, danach die ersten drei bis zum nächsten Mal. Dr. Tamsin steht den Tag über dort statt
  im Museum, erklärt die Regeln und sagt, wer vorn liegt.
- **Preise:** Nach dem Tag schreibt Dr. Tamsin allen, die mitgemacht haben: Gold-, Silber- und
  Bronzepokal (Möbel aus dem Set „Naturtag“) für die ersten drei, ein Becher Lindenblütentee für alle
  anderen, mit Punkten, Platz und dem besten Fang. Dazu kommt ein Eintrag ins Tagebuch.
- **Einladung:** Wer eine eigene Stadt hat, bekommt einmal einen Brief von Dr. Tamsin, was es mit den
  Naturtagen auf sich hat und wann der nächste ist. `/pfote wettbewerb` zeigt den nächsten Naturtag,
  am Tag selbst auch die eigenen Punkte und den Platz.

Der Stand liegt in `plugins/Pfotenhain/naturtage.yml`.

## Der Muster-Designer (Version 1.0)

![Sashas Muster-Leinwand im Browser mit einem Kirschblütenzweig](bilder/muster.png)

Bei Sasha in der Lindengasse lassen sich eigene Muster entwerfen: 32 × 32 Punkte in den Farben, die
Minecraft auf Karten kennt. Gezeichnet wird im Browser, am Handy oder am Rechner. Ins Spiel kommt ein
Muster als Karte für einen Rahmen, an der Wand oder auf dem Boden.

**Ein neues Muster.** Bei Sasha „Bilder und Muster!“ und dann „Neues Muster!“ wählen, oder von
überall mit `/pfote muster` das eigene Musterheft öffnen und dort „Neues Muster“ anklicken. Sasha nennt
einen Code aus sechs Zeichen und schreibt die Adresse der Leinwand in den Chat; ein Klick darauf öffnet
sie mit dem Code schon eingetragen. Wer den Link nicht anklicken kann, etwa auf Bedrock, gibt die
Adresse im Browser ein und tippt den Code ab. Ein Code gilt 60 Minuten, gezählt ab dem letzten Öffnen
oder Speichern, und ein neuer Code ersetzt den vorigen.

**Zeichnen.** Stift, Füllen, Radierer und Pipette, dazu Spiegeln (was links entsteht, erscheint auch
rechts), ein Raster, Zurück und Vor (bis zu 100 Schritte) und Leeren. Die Farbleiste hat die 61
Grundfarben der Karten und „durchsichtig“; jede Grundfarbe gibt es in vier Helligkeiten. Mit der
Tastatur: B Stift, F Füllen, E Radierer, I Pipette, M Spiegeln, G Raster, Strg+Z zurück, Strg+Y vor,
Strg+S speichern. Geht die Seite vor dem Speichern zu, merkt sich der Browser einen Entwurf und bietet
ihn beim nächsten Öffnen wieder an.

**Speichern.** Ein Muster braucht einen Namen mit 1 bis 24 Zeichen: Buchstaben, Ziffern, Leerzeichen
und `. , ! ? ' & ( ) + : -`. Gespeichert werden kann beliebig oft, danach liegt das Muster im eigenen
Musterheft. Darin ist Platz für 12 Muster.

**Meine Muster** (`/pfote muster` oder bei Sasha „Meine Muster“), ein Klick auf ein Muster:

| Knopf | Was passiert |
|---|---|
| Drucken | Eine Karte für 100 Eicheln. Sie zeigt immer die aktuelle Fassung: Wird das Muster später bearbeitet, ändern sich alle gedruckten Karten mit. |
| Bearbeiten | Ein neuer Code, der zu diesem Muster gehört; die Leinwand öffnet es zum Weitermalen. |
| Teilen | Das Muster wartet auf die Prüfung und steht danach im Musterbuch. Nach dem Bearbeiten heißt der Knopf „Neue Fassung teilen“. |
| Nicht mehr teilen | Das Muster verschwindet aus dem Musterbuch. Schon gedruckte Karten bleiben, wie sie sind. |
| Löschen | Mit Rückfrage. Alle gedruckten Karten davon werden leer, auch die aus dem Musterbuch. |

**In den Rahmen.** Eine gedruckte Karte kommt in einen Rahmen (auch einen leuchtenden), an der Wand
oder auf dem Boden. Dabei wird der Rahmen unsichtbar: Das Muster liegt wie aufgemalt da, und
durchsichtige Punkte zeigen die Wand oder den Boden dahinter. Wer beim Einsetzen schleicht, behält den
Rahmen. Kommt die Karte wieder heraus, ist auch der Rahmen wieder zu sehen. Rahmen, die vorher schon
unsichtbar waren, bleiben es. Auf der Karte ist jeder Musterpunkt 4 × 4 Kartenpunkte groß.

**Das Musterbuch** zeigt die geteilten und freigegebenen Muster aller, die neuesten zuerst, und wie oft
jedes schon gedruckt wurde. Ein Klick druckt eine Karte für 100 Eicheln. Solche Karten zeigen die
geprüfte Fassung: Bearbeitet jemand ein geteiltes Muster, bleibt im Buch die alte Fassung, bis die neue
geteilt und freigegeben ist.

**Prüfen.** Teilt jemand ein Muster, bekommen Admins, die gerade spielen, einen Hinweis im Chat.
`/pfote muster pruefen` gibt einen Link zur Prüfliste im Browser, mit einem eigenen Code aus zehn
Zeichen. Dort stehen die wartenden Muster als Bild mit „Freigeben“ und „Ablehnen“, darunter das ganze
Musterbuch mit „Entfernen“. Im Spiel geht dasselbe mit `/pfote muster liste`, `ansehen`, `freigeben`,
`ablehnen` und `entfernen` (siehe [Admin-Befehle](#admin-befehle)). Sasha schreibt der Person jedes Mal
einen Brief. „Entfernen“ löscht ein Muster ganz, auch aus dem Musterbuch, und alle Karten davon werden
leer.

**Die Leinwand im Netz.** Sie läuft auf dem eingebauten Webserver des Plugins, auf demselben Port wie
das Ressourcenpaket (`ressourcenpaket.webserver`, Standard 8163), auch wenn das Paket über eine feste
URL kommt. Damit die Links im Chat stimmen, muss dort die `oeffentliche-adresse` eingetragen sein; sonst
zeigen sie auf `server-ip` aus `server.properties` oder auf 127.0.0.1. Ausgeliefert werden nur die
eigenen Seiten der Leinwand, und ohne gültigen Code passiert nichts. Nach 20 falschen Codes in zehn
Minuten muss eine Adresse warten, und mehr als 240 Anfragen in der Minute nimmt die Leinwand von einer
Adresse nicht an. Steht ein Reverse-Proxy davor, etwa für HTTPS, sieht sie nur dessen Adresse; die
Grenzen gelten dann für alle zusammen. Mit `muster.aktiv: false` gibt es keine neuen Muster und keine
Leinwand, gedruckte Karten und „Meine Muster“ bleiben. Gespeichert sind die Muster in
`plugins/Pfotenhain/muster/`, eine Datei pro Muster.

## Melden (Version 1.0)

Wer etwas Unschönes sieht, sagt dem Team Bescheid, über eine Person oder ein Muster. Was gemeldet wird,
sieht nur das Team.

**Melden.** `/pfote melden` öffnet ein Menü mit allen, die gerade da sind. Ein Klick auf einen Kopf, dann
auf einen Grund: „Beleidigt oder bedrängt andere“, „Stört oder macht etwas kaputt“, „Unpassender Name
oder Skin“ oder „Etwas anderes“. „Ein Muster“ nimmt das Muster im Rahmen, auf den man beim Befehl schaut
(bis sechs Blöcke weit), sonst die Muster-Karte in der Hand, sonst geht es zur Auswahl im Musterbuch. Im
Musterbuch selbst meldet ein Rechtsklick. Die Gründe für Muster: „Passt nicht nach Pfotenhain“,
„Beleidigend oder gemein“, „Von jemand anderem abgemalt“ oder „Etwas anderes“. Mit
`/pfote melden <Name> <was los ist>` geht es direkt und mit eigenen Worten (bis 200 Zeichen), auch über
jemanden, der gerade nicht da ist.

Jede Person hat höchstens fünf offene Meldungen. Dieselbe Person oder dasselbe Muster meldet man erst
wieder, wenn die erste Meldung erledigt ist, und niemand meldet sich selbst oder das eigene Muster.
Gespeichert wird auch, wo gemeldet wurde.

**Für das Team.** Admins, die gerade spielen, bekommen bei jeder Meldung einen Hinweis im Chat, und beim
Einloggen steht dort, wie viele offen sind. `/pfote meldungen` zeigt die offenen Meldungen, die neuesten
zuerst, und auf Wunsch die erledigten. Ein Klick auf eine Meldung bietet an: dorthin reisen, wo gemeldet
wurde; zur gemeldeten Person reisen, wenn sie online ist; bei Mustern eine Vorschau-Karte nehmen oder das
Muster entfernen (dann sind alle Meldungen dazu erledigt). „Erledigt“ schließt die Meldung, und Mira
bedankt sich per Brief bei der Person, die gemeldet hat. Ist die Post aus, sagt es ein Satz im Chat, falls
die Person gerade spielt. Wer gemeldet wurde, erfährt davon nichts. Strafen wie Stummschalten oder
Bannen bleiben Sache des Servers oder anderer Plugins.

Die Meldungen liegen in `plugins/Pfotenhain/meldungen.yml`; von den erledigten bleiben die letzten 300.
Mit `melden.aktiv: false` ist `/pfote melden` aus, etwa wenn ein anderes Plugin das übernimmt. Die
Übersicht für Admins bleibt.

## Für Admins

### Einrichten

1. Plugin installieren wie im [README](../README.md) beschrieben. Die Stadtwelt legt das Plugin beim
   ersten Start selbst an. **Diese Welt nicht mit Multiverse oder ähnlichen Plugins laden**, sonst
   fehlt ihr der Stadtgenerator und neue Chunks entstehen falsch.
2. Die **Lindengasse** legt das Plugin beim ersten Start ebenfalls selbst an (Welt
   `pfotenhain_lindengasse`) und baut alle Häuser aus `lindengasse.yml`: Bahnhof, Kikos Laden,
   Gärtnerei, Museum, Post, Bank und Bauamt, Café und die anderen. Auch diese Welt nicht mit Multiverse
   laden. Alle Figuren stellt das Plugin dort selbst auf, und das Museum hängt seine Stücke an die
   Wände aus dem Bauplan; `/pfote npc setzen` und `/pfote museum wand` braucht es dafür nicht. Genauso
   entsteht die **Wolkeninsel** (Welt `pfotenhain_wolkeninsel`, ebenfalls nicht mit Multiverse laden).
   Neue Inseln wachsen erst beim ersten Ausflug dorthin. Das Rathaus mit Mira baut das Plugin in jeder
   Stadt selbst.
3. **Nur ohne Lindengasse** (`lindengasse.aktiv: false`): die Figuren mit `/pfote npc setzen <id>`
   an ihre Plätze stellen und die Museumswände einrichten. Dafür vor die Wand stellen, an der die
   Ausstellung beginnen soll (unten links), und `/pfote museum wand fische` eingeben, ebenso
   `insekten` und `fossilien`. Die Stücke hängen in Reihen zu 8, die Reihen stapeln sich nach oben.
   Für 36 Insekten (mit denen der Wolkeninsel) braucht die Wand also etwa 11 Blöcke Breite und 8
   Blöcke Höhe. Noch fehlende Stücke erscheinen als Fragezeichen.
4. **Nach einem Update das neue Ressourcenpaket kopieren** (`Pfotenhain-Java.zip` nach
   `plugins/Pfotenhain/`). Fehlen dem Paket dort die Modelle des Dampfzugs, etwa weil noch das Paket
   aus Version 1.0 liegt, steht beim Start ein Hinweis im Log, und bis zum Austausch reisen alle direkt
   an den Bahnhof.

### Wenn in der Welt etwas fehlt

Nach jedem Bau speichert das Plugin die Stadtwelt gleich mit. Fehlt nach einem Absturz trotzdem etwas,
oder wurde die Welt gelöscht, baut es wieder auf, was nach seinen Dateien stehen soll: einmal pro
Serverstart, sobald jemand in die Stadt kommt.

- **Kommt wieder:** Haus und Zimmer, Bahnhof, Rathaus, Stadttafel, Briefkasten, die Häuschen der
  Nachbarn samt Einrichtung, Gründungsbaum, Obstbäume, Bauwerke und aufgestellte Möbel. Im Log steht,
  was gefehlt hat.
- **Bleibt, wie es ist:** alles, was noch steht, auch wenn es jemand umgebaut hat. Neu entsteht nur, wo
  in einem ganzen Chunk (16 × 16 Blöcke) nichts mehr von einem Bau da ist.
- **Kommt nicht wieder:** was Spieler selbst gesetzt haben (Blumen, Wege, Truhen) und was in Truhen lag.
  Dafür braucht es eine Sicherung der Welt.

Fehlt die Welt der Lindengasse, entstehen beim nächsten Start alle ihre Häuser neu.

Damit alles wieder an seinem alten Platz steht, merkt sich `staedte.yml` den Seed der Stadtwelt: Ohne den
Weltordner entsteht dieselbe Landschaft noch einmal. Liegt dort eine andere Welt, als zu den Städten
gehört, steht das beim Start im Log. Welten und `plugins/Pfotenhain/` gehören also zusammen: immer beide
sichern und beide zurückspielen.

### Wenn eine Datei beschädigt ist

Ein Absturz mitten im Speichern schadet nicht: Das Plugin schreibt seine Stände erst daneben und tauscht
sie dann aus. Lässt sich eine Datei trotzdem nicht lesen, etwa nach einem Tippfehler von Hand, steht das im
Log, und eine Kopie bleibt als `<datei>.kaputt` daneben liegen.

- **`staedte.yml`:** Alle Städte bleiben aus, niemand gründet eine neue, und die Datei bleibt, wie sie ist.
  Berichtigen oder aus einer Sicherung holen, dann `/pfote neuladen`. Ist nur der Eintrag einer Stadt
  kaputt, bleibt nur diese aus. Ihr Eintrag bleibt in der Datei, bis ihn jemand bei gestopptem Server
  berichtigt.
- **Spielstände, Post, Museum, Wettbewerbe und die anderen:** Das Plugin fängt mit dieser Datei neu an.
  Zum Zurückholen den Server stoppen, die Kopie berichtigen und wieder ohne `.kaputt` benennen.

### Einstellungen (`config.yml`)

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `sprache` | `"en"` | Sprache aller Texte und Befehle, für den ganzen Server: `"en"` (Befehle `/paw …`) oder `"de"` (`/pfote …`). Texte wechseln mit `/pfote neuladen`, Befehle erst nach einem Neustart |
| `stadt.name` | `"Pfotenhain"` | So heißt eure Welt in Gesprächen, Briefen und Menüs. Ihre eigene Stadt benennen die Gründer:innen selbst |
| `staedte.aktiv` | `true` | Eigene Städte an oder aus |
| `staedte.heim-beim-beitreten` | `true` | Beim Betreten zu Hause aufwachen |
| `staedte.tor` | `freunde` | Wer neue Städte besuchen darf: `offen`, `freunde`, `zu` |
| `staedte.fossilien-pro-tag` | `4` | Erdhügel pro Stadt und Tag (0 bis 8) |
| `staedte.vorlage-versatz` | `0` | Höhenversatz für ein eigenes Haus (siehe unten) |
| `staedte.umzugsgeschenk` | Bett und Werkbank; Angel, Netz, Schaufel, 8 Brot, Baumstammhocker, Sturmlaterne; 1.000 Eicheln | `moebel`: was im neuen Haus schon steht (Lage wie bei den Zimmern in `bewohner.yml`), `gegenstaende`: was im Lagerfass liegt, `eicheln`: Startgeld |
| `staedte.freies-bauen` | `false` | `true`: Besitzer und Freunde bauen draußen alles ab wie in Minecraft (sonst nur Selbstgesetztes, Blumen, Gras, Setzlinge, Bäume mit der Axt); die Pflasterkelle legt dann auf jeden Boden, und Wege lassen sich auch von Hand abbauen |
| `staedte.zug` | `true` | Reisen mit dem Dampfzug (`false`: alle reisen direkt an den Bahnhof; ohne Ressourcenpaket und auf Bedrock geht es immer direkt) |
| `tutorial.kamerafahrt` | `true` | Rundflüge beim ersten Besuch der Lindengasse und nach der Gründung (`false`: nur der Titel; Bedrock sieht immer nur den Titel) |
| `bewohner.aktiv` | `true` | Nachbarn an oder aus |
| `bewohner.start` | `3` | So viele ziehen gleich bei der Gründung ein |
| `bewohner.einzug-alle-tage` | `2` | Danach alle so viele Tage jemand Neues (1 = täglich, 0 = alle sofort) |
| `bewohner.hoechstens` | `6` | Höchstens so viele Nachbarn pro Stadt (0 bis 6) |
| `bewohner.umzug.aktiv` | `true` | Ob Nachbarn weiterziehen möchten (immer nur mit Zustimmung) |
| `bewohner.umzug.ab-tagen` | `14` | Frühestens so viele Tage nach dem Einzug |
| `bewohner.umzug.pause-tage` | `10` | So viele Tage Ruhe nach jedem Ein- oder Auszug |
| `bewohner.umzug.chance` | `25` | Danach die Chance pro Tag in Prozent, dass jemand fragen möchte |
| `bewohner.umzug.bleiben-tage` | `30` | So lange fragt niemand erneut, den man gebeten hat zu bleiben |
| `haus.preise` | `[0, 25000, 60000, 120000, 200000, 300000, 420000, 560000]` | Preis jeder Hausstufe (die erste ist immer gratis) |
| `bank.zinsen-prozent` | `0.5` | Zinsen pro Monat in Prozent (0 = keine) |
| `bank.zinsen-hoechstens` | `10000` | Höchstens so viele Eicheln Zinsen pro Monat (0 = ohne Grenze) |
| `post.aktiv` | `true` | Briefkästen, Otto und alle Briefe an oder aus |
| `post.runden` | `[9, 13, 18]` | Wann Otto die Post bringt (Stunden, Serverzeit); `[]` = Briefe kommen sofort |
| `post.runden-sonntag` | `[13]` | Die Runden am Sonntag |
| `post.porto` | `50` | Porto pro Brief in Eicheln |
| `post.papier-preis` | `20` | Briefpapier (ein Buch mit Feder) bei Otto |
| `post.verspaetung-prozent` | `10` | So oft kommt ein Brief eine Runde später |
| `post.dankesbrief-prozent` | `30` | So oft schreibt ein Nachbar nach einem tollen oder guten Geschenk |
| `feste.aktiv` | `true` | Feste und Geburtstage feiern |
| `feste.feuerwerk` | `true` | Raketen in der Neujahrsnacht (der Countdown kommt immer) |
| `stadtprojekte.hoechstens` | `40` | Höchstens so viele Bauwerke pro Stadt |
| `stadtprojekte.treibgut-hoechstens` | `8` | Höchstens so viel Treibgut liegt gleichzeitig herum (0 = kein Treibgut) |
| `sitzen.aktiv` | `true` | Auf Treppen, Stufen und Sitzmöbeln sitzen |
| `angeln.drill` | `true` | Fische drillen; `false`: wer beim Anbeißen einholt, hat den Fisch sofort |
| `angeln.fische-im-wasser` | `3` | So viele Fische schwimmen sichtbar um jede Gründer:in (0 = keine, höchstens 8) |
| `moebel.hoechstens` | `400` | Höchstens so viele Möbel pro Stadt (Display-Entities kosten Leistung) |
| `lindengasse.aktiv` | `true` | Die Lindengasse an oder aus |
| `lindengasse.automatisch-bauen` | `true` | Häuser beim Start neu bauen, wenn sich ihr Plan in `lindengasse.yml` geändert hat |
| `naturtage.aktiv` | `true` | Die Naturtage an oder aus |
| `naturtage.wochentag` | `samstag` | An diesem Wochentag ist Naturtag (`montag` … `sonntag`, auch englisch) |
| `club.aktiv` | `true` | Der Sternenkeller hat zu seinen Zeiten offen (`false`: „macht gerade Pause“, Proben gehen trotzdem) |
| `club.tage` | `[freitag, samstag]` | An diesen Tagen beginnt abends ein Clubabend |
| `club.von` · `club.bis` | `20` · `2` | Von wann bis wann (volle Stunden, Serverzeit); ist `bis` kleiner als `von`, geht der Abend über Mitternacht |
| `wolkeninsel.aktiv` | `true` | Gretas Ausflüge zur Wolkeninsel an oder aus (braucht die Lindengasse) |
| `wolkeninsel.preis` | `800` | Preis einer Fahrt in Eicheln, pro Person |
| `wolkeninsel.minuten` | `25` | So lange dauert ein Ausflug (3 bis 120); heim geht es jederzeit über Greta |
| `wolkeninsel.einsteigen-sekunden` | `30` | So lange wartet Greta nach der ersten Buchung auf Mitflieger (5 bis 120) |
| `wolkeninsel.fahrten-pro-tag` | `1` | Fahrten pro Spieltag und Person (0 = beliebig viele) |
| `wolkeninsel.belohnung` | `1500` | Eicheln für eine geschaffte Aufgabe, dazu ein fehlendes Stück aus dem Set „Wolkeninsel“ |
| `muster.aktiv` | `true` | Sashas Muster-Designer; aus: keine neuen Muster und keine Leinwand im Browser |
| `muster.hoechstens` | `12` | So viele eigene Muster hat jede Person höchstens (1 bis 28) |
| `muster.code-minuten` | `60` | So lange gilt ein Code für die Leinwand nach dem letzten Öffnen oder Speichern (5 bis 1.440) |
| `muster.druckpreis` | `100` | Eicheln für eine gedruckte Karte, ob eigenes Muster oder aus dem Musterbuch |
| `melden.aktiv` | `true` | `/pfote melden` an oder aus; die Übersicht für Admins bleibt |
| `ressourcenpaket.webserver.port` | `8163` | Port des eingebauten Webservers für das Ressourcenpaket und Sashas Leinwand |
| `ressourcenpaket.webserver.oeffentliche-adresse` | leer | Wie Spieler den Webserver erreichen, z. B. `http://mein-server.de:8163`; daraus entstehen die Links |
| `gemuetlich.kein-hunger` | `true` | Kein Hunger in den Pfotenhain-Welten |
| `gemuetlich.kein-schaden` | `true` | Kein Schaden (außer durch die Leere) |
| `anzeige.brettchen` | `true` | Das Brettchen mit Uhrzeit, Tag und Eicheln oben in der Mitte (`false`: für alle aus; jede:r kann es mit `/pfote hud aus` für sich ausblenden) |

**Eigenes Haus:** Wer andere Häuser möchte, baut sie im Spiel, speichert sie mit einem
Strukturblock und legt die Dateien nach `plugins/Pfotenhain/vorlagen/`: `haus.nbt` für das
Häuschen, `haus-2.nbt` bis `haus-8.nbt` für die Ausbaustufen (höchstens 13 × 13 Blöcke, Tür nach
Süden). Für eine Stufe ohne eigene Datei nimmt das Plugin seine eingebaute Fassade. Eine Vorlage wird
mittig auf das Grundstück gesetzt. Hat sie ein Fundament unter dem Boden, verschiebt
`vorlage-versatz: -1` sie um einen Block nach unten. Bei einer Vorlage führt jede Tür auf dem
Hausgrundstück in die Innenräume, und auch dort warten Bett, Werkbank und Umzugsgeschenk.

### Nachbarn (`bewohner.yml`)

Die Datei hat zwei Teile. Unter `charaktere` steht, wie jemand tickt: Wachzeiten (auch über
Mitternacht, z. B. `[8, 2]`), Gewichte für Spaziergänge (`platz`, `ufer`, `strand`, `wiese`,
`bahnsteig`, `nachbarn`, `besuch`, `zuhause`), Lieblings- und ungeliebte Geschenkarten (`fisch`,
`insekt`, `fossil`, `blume`, `essen`, `schmuck`, `musik`, `stoff`, `pflanze`, `werkzeug`, `bau`,
`muell`, `sonstiges`), Gewichte für Wünsche (`fisch`, `insekt`, `blume`, `essen`), der Block im
Häuschen, die Dankeschön-Geschenke (`"MATERIAL"` oder `"MATERIAL menge"`), kurze Gedanken und die
Lieblingssets aus `moebel.yml` für Hausbesuche (`einrichtung`).

Unter `bewohner` stehen die Nachbarn selbst: Name, Tierart, Charakter, Farbe des Namensschilds,
Stimme (`piepsig`, `hell`, `mittel`, `tief`, `rau`), Tonhöhe und Tempo der Brabbelstimme, schmale
Arme (`schmal`), Lieblingswort (`spruch`), Dach-, Wand- und Teppichfarbe des Häuschens, Geburtstag
und das Lieblingsmöbel (`moebel`, eine ID aus `moebel.yml`). Passt nur, was auf einem Block Grundfläche
steht und höchstens zwei Blöcke hoch ist; Kleines braucht einen `sockel`, ein Bodenmöbel aus einem
Block mit Ablage (z. B. `kirsch_tisch`). Ein Lieblingsmöbel, das nicht passt, meldet der Start im Log,
und der Nachbar zieht ohne ein. Was von früher noch im Häuschen steht, wird dann weggeräumt. Der Skin
liegt im Ressourcenpaket unter `pfotenhain:entity/npc/<id>`.
Die Gespräche stehen nach Charakter in `dialoge/bewohner/<charakter>.yml`. Wer einen neuen Charakter
anlegt, braucht dort alle Gespräche, die das Plugin startet (siehe [DIALOGE.md](DIALOGE.md)), und in
`briefe.yml` die Briefe dazu. Fehler in der Datei stehen beim Start im Log.

Ganz unten steht unter `sprueche` die Liste der Lieblingswörter, die man Nachbarn beibringen kann
(Buchstaben, auch mit Leerzeichen oder Bindestrich, höchstens 12 Zeichen). Mit weniger als fünf
Wörtern fragt niemand.

In `staedte.yml` stehen bei jedem Nachbarn auch das beigebrachte Wort (`spruch`) und der Stand eines
Umzugs (`umzug`, `auszug`, `bleibt`). Unter `umzuege` merkt sich jede Stadt, wer wann ausgezogen ist
und wohin. Lieblingsmöbel stehen in der `einrichtung` mit `nachbar: <id>`.

### Briefe (`briefe.yml`) und Feste (`feste.yml`)

In `briefe.yml` stehen die Briefe der Figuren (`figuren.<figur>.<anlass>`) und der Nachbarn
(`bewohner.<charakter>.<anlass>`), jeweils als Liste von Fassungen, aus der eine zufällig gewählt
wird. Eine Fassung hat bis zu drei `seiten`, optional einen `titel` und optional ein `geschenk`:
ein Minecraft-Material (`"CAKE"`, `"COOKIE 6"`), `"feuerwerk 8"`, einen Pfotenhain-Gegenstand
(`"netz"`, `"kuerbis_chai 3"`), ein Möbel (`"pokalvitrine"`) oder `dankeschoen` (etwas aus der
Dankeschön-Liste des Charakters). Welche Anlässe es
gibt und welche Platzhalter gehen, steht oben in der Datei.

In `feste.yml` steht jedes Fest mit `name`, `von` und `bis` (`"MM-TT"` oder `"MM-TT HH:MM"`, auch
über den Jahreswechsel), `effekt` (`blueten`, `laternen`, `feuerwerk`, `kuerbis`, `gluehwuermchen`
oder leer) und dem `text` der Ankündigung. Die beiden Wettbewerbe finden ihr Fest über den Effekt,
deshalb gibt es `kuerbis` und `gluehwuermchen` je nur einmal. Ein neues Fest braucht nur einen Eintrag; Briefe dazu heißen `fest.<id>`, Begrüßungen
`<figur>.gruss.fest.<id>` (siehe [DIALOGE.md](DIALOGE.md)). `/pfote fest test <id>` lässt ein Fest
zehn Minuten lang laufen. Die Briefe dazu kommen auch beim Ausprobieren nur einmal im Jahr.

### Stadtprojekte (`projekte.yml`)

Jedes Projekt hat einen `name` (bis 24 Zeichen), `genus` (`m`, `f`, `n` für „ein Brunnen“, „eine
Laterne“), `preis` in Eicheln, `note` (ab wie vielen Pfoten es angeboten wird), `platz` (`land`,
`strand` oder `bruecke`), ein Menü-`symbol` (Minecraft-Material), einen kurzen `text` und den
Bauplan: `zeichen` ordnet Buchstaben Blöcken zu (`"minecraft:spruce_fence"`, mit Zuständen wie
`[facing=north]`), `schichten` stapelt die Ebenen von unten nach oben. Die erste Schicht liegt auf
Bodenhöhe, jede Reihe läuft von Westen nach Osten, die Reihen von Norden nach Süden. Leerzeichen
lässt den Block, wie er ist, ein Punkt macht Luft. Vorne ist Süden; beim Abstecken dreht das Plugin
den Plan samt Treppen, Türen, Zäunen und Schildern. `Y` ist die Stiftertafel, andere Schilder
werden Wegweiser. Höchstens 15 × 15 × 24 Blöcke. Ein Projekt mit einem Fehler fehlt im Katalog, und
der Grund steht beim Start im Log. Blöcke, die Minecraft nicht kennt, prüft das Plugin beim Start.

### Möbel (`moebel.yml`)

Unter `sets` stehen die 15 Sets mit `name` und `text` (eine Seite im Katalog), unter `moebel` jedes
Möbel mit `nr` (Reihenfolge im Katalog), `name` (bis 20 Zeichen), `genus` (`m`, `f`, `n`), `set`,
`preis` in Eicheln, einem `text` (bis 60 Zeichen) und optional `aktion` (`uhr`, `globus`, `buch`,
`bienen`, `walzer`, `trommeln`, `mikroskop`, `werkbank`). Ein Set mit `laden: <id>` gibt es nicht bei Momo, sondern nur in diesem Laden aus
`laden.yml` (`laden: schatz` heißt: nur aus Zaras Schatztruhen, `laden: insel` nur als Gretas Dank
auf der Wolkeninsel, `laden: naturtag` nur als Pokal von Dr. Tamsin). Was man einmal hatte, lässt
sich trotzdem bei Momo nachbestellen, außer bei einem Set mit `nachbestellen: false` wie den Pokalen:
Das gibt es nur zu gewinnen, und in anderen Städten lässt es sich auch nicht abgucken.
Unter `buecher` stehen die Buchtitel, in denen man im Regal blättert, unter `mikroskop` die Funde
unter dem Mikroskop (bis 45 Zeichen, klein begonnen, mit Satzzeichen am Ende). Name, Preis, Text,
Bücher und Funde lassen sich hier ändern. Neue Möbel dagegen brauchen ein Modell: Form, Sitze, Ablagen und Licht
stehen in `tools/pack/moebel.py`, und der Paketbau schreibt daraus `moebel-modelle.json` ins Plugin
(siehe [ENTWICKLUNG.md](ENTWICKLUNG.md)). Ein Möbel mit einem Fehler fehlt, und der Grund steht beim
Start im Log.

Die Möbel einer Stadt stehen in `staedte.yml` unter `einrichtung` (Nummer, Möbel, Ort, Drehung, Licht
an oder aus), die Kataloge der Spieler in `spieler/<uuid>.yml`. Die Modelle in der Welt entstehen
beim Laden eines Chunks neu aus diesen Daten; in den Welt-Dateien selbst stehen nur Barrieren und
Lichtblöcke.

### Läden (`laden.yml`)

Jeder Laden hat ein festes Angebot (`immer`) und eine Auswahl, aus der er jeden Tag `taeglich`
Angebote zeigt. Die Auswahl des Tages ist für alle gleich und wechselt um Mitternacht (Serverzeit). Ein Angebot ist
entweder ein Pfotenhain-Gegenstand (`item: netz`) oder ein Minecraft-Material
(`material: LANTERN`), dazu `preis` in Eicheln und optional `menge`. Unter `ankauf` stehen die
Minecraft-Materialien, die Kiko ankauft, mit Stückpreis. Pfotenhain-Gegenstände kauft er zu dem Preis
aus `items.yml` bzw. `kreaturen.yml`. Ein Test stellt sicher, dass nichts teurer angekauft wird, als
es im Laden kostet.

Geöffnet wird ein Laden aus einem Dialog mit der Aktion `laden:kaufen <id>`, verkauft wird mit
`laden:verkaufen` (siehe [DIALOGE.md](DIALOGE.md)). Brunos Tapetenregal (`bruno`, seit 1.1) öffnet
Bruno in „Tipps zum Einrichten“. Momos Möbelecke (`moebelecke`) stellt das Plugin
selbst aus dem Möbelkatalog zusammen: acht Möbel am Tag zum Preis aus `moebel.yml`. Wer sie anders
haben möchte, legt in `laden.yml` einen eigenen Laden `moebelecke` an; der hat dann Vorrang.

### Die Lindengasse (`lindengasse.yml`)

Die Häuser der Gasse sind Baupläne im selben Format wie die Stadtprojekte: `name`, `zeichen` und
`schichten`, dazu `figur` (wer dort arbeitet; steht auf dem Zeichen `@` und schaut nach vorn),
`schilder` (Text der Schilder, je höchstens 15 Zeichen pro Zeile) und `wie` (übernimmt den Plan eines
anderen Hauses, mit eigenen `werte`). Jedes Haus hat einen festen Bauplatz mit Höchstmaßen; die stehen
oben in der Datei. Das Plugin dreht jedes Haus zur Gasse. Schilder mit den Zeichen `1` bis `5`
beschreibt es selbst (Aushänge, Siegertafel, Tageskarte, Zaras Wagen, Zeiten des Sternenkellers). Der
Bauplatz `keller` liegt 24 Blöcke unter der Gasse, unter dem Sternenkeller; dort sind Leerzeichen im Plan
Stein, und alles, was Raum sein soll, steht als Punkt. Die Tür des Sternenkellers führt in den Keller,
dessen Tür wieder hinaus, und die Tanzfläche sind die Blöcke aus schwarzem Glas. Wer einen Plan ändert, baut mit
`/pfote lindengasse bauen [haus]` neu. Beim Start baut das Plugin nur Häuser, deren Plan sich geändert
hat; was es zuletzt gebaut hat, steht in `lindengasse-stand.yml`. Von Hand Gebautes an einem Haus geht
beim Neubau verloren. Die mitgelieferten Pläne entstehen aus `tools/lindengasse.py`, eine Vorschau
zeichnet der Test `LindengasseVorschauTest` nach `plugin/build/lindengasse/`.

### Elios Karte (`cafe.yml`)

Unter `getraenke` steht jedes Getränk mit `preis` in Eicheln, `wirkung` (`flink`, `plaudern`,
`locken`, `geduld`, `leicht`, `spuernase`, `zimt`, `winterlicht`), `minuten` (1 bis 120) und `zeit`
(`immer` oder eine Jahreszeit). Name, Bild und Beschreibung stehen in `items.yml` unter `getraenke`; ein
neues Getränk braucht dort einen Eintrag und ein Bild. Dazu kommen `stempelkarte` (jeder wievielte
Becher aufs Haus geht, 0 = keine Stempel) und `stammgast` (ab wie vielen Bechern einer Sorte Elio sie
sich als „das Übliche“ merkt). Laufende Wirkungen, Stempel und Bestellungen stehen im Spielstand
(`spieler/<uuid>.yml`, Einträge `cafe.*`) und überstehen einen Neustart.

### Weitere Dateien der Lindengasse

| Datei | Inhalt |
|---|---|
| `imkerei.yml` | Jeder Bienenkasten mit Gläsern, Sorte und der letzten Blütenzählung |
| `schatzkarten.yml` | Jede Schatzkarte mit Stadt, Kreuz, Fund und ob sie schon gehoben ist |
| `portraets.yml` | Welche Karte welchen Nachbarn zeigt (die Bilder selbst sind im Plugin) |
| `lindengasse-stand.yml` | Mit welchem Plan jedes Haus der Gasse zuletzt gebaut wurde |
| `naturtage.yml` | Der laufende Naturtag mit allen Fängen und Punkten, das letzte Treppchen |

Die Karten der Schatzsuche und die Porträts bekommen ihr Bild beim Start zurück, auch die in
Bilderrahmen. Wilmas Bienenkästen zählen die Blüten, wenn jemand sie anklickt und jeden Morgen, falls
ihr Chunk gerade geladen ist; sonst gilt die letzte Zählung.

### Admin-Befehle

| Befehl | Was |
|---|---|
| `/pfote baumodus` | Schutz für dich aus- oder wieder einschalten: Im Baumodus veränderst du alles, auch Nachbarhäuser, Rathaus und Lindengasse |
| `/pfote museum wand fische\|insekten\|fossilien` | Ausstellungswand einrichten (nur ohne Lindengasse) |
| `/pfote eicheln <Spieler> <Anzahl>` | Eicheln geben (negativ: abziehen) |
| `/pfote item <id> [Anzahl]` | Pfotenhain-Gegenstand nehmen, z. B. `netz` oder `ammonit` |
| `/pfote laden <id>` | Laden öffnen, ohne mit der Figur zu reden |
| `/pfote verkaufen` | Verkaufsfenster öffnen |
| `/pfote bewohner liste` | Alle Nachbarn aus `bewohner.yml` |
| `/pfote bewohner einziehen [id]` | Jemanden (Zufall oder bestimmt) in die Stadt ziehen lassen, in der du stehst |
| `/pfote bewohner ausziehen <id>` | Ausziehen lassen; das Häuschen wird abgerissen, das Grundstück wieder Wiese |
| `/pfote bewohner umzug <id>` | Der Nachbar möchte gleich mit der Gründer:in über einen Umzug sprechen (ausziehen nur mit Ja) |
| `/pfote haus stufe <1–8>` | Das Haus der Stadt, in der du stehst (sonst deins), sofort auf eine Stufe bringen, ohne Kredit. Zurückbauen geht nur außen, die Zimmer bleiben. |
| `/pfote haus fertig` | Brunos Baustelle sofort fertig bauen |
| `/pfote haus rein` | In die Innenräume der Stadt, in der du stehst |
| `/pfote post zustellen` | Alle Briefe, die gerade unterwegs sind, sofort zustellen |
| `/pfote post briefkasten` | Den eigenen Briefkasten von überall öffnen |
| `/pfote fest test <id>` | Ein Fest zehn Minuten lang ausprobieren |
| `/pfote geburtstag TT.MM. <Spieler>` | Den Geburtstag von jemandem setzen oder ändern |
| `/pfote stadt bauen` | Die Baustelle der Stadt, in der du stehst, sofort fertig bauen (auch unbezahlt) |
| `/pfote stadt zaehlen` | Mira sofort nachzählen lassen; zeigt alle Zahlen des Berichts |
| `/pfote stadt treibgut` | Sofort Treibgut anspülen lassen |
| `/pfote stadt tafel` | Die Stadttafel aufstellen (falls sie fehlt) |
| `/pfote stadt regel <id>` | Eine Charta-Regel sofort gelten lassen: `fundgrube`, `anglerglueck`, `nachbarschaft`, `fleiss`, `wildblumen` |
| `/pfote moebel geben <id> [Anzahl]` | Ein Möbel nehmen (bis 16 Stück), z. B. `kirsch_stuhl` |
| `/pfote moebel alle` | Von jedem Möbel eines nehmen; alle kommen in den eigenen Katalog |
| `/pfote moebel zaehlen` | Wie viele Möbel in der Stadt stehen, in der du stehst, und welche |
| `/pfote moebel pruefen` | Möbel, die nicht mehr richtig stehen, in die Lagerfässer räumen |
| `/pfote lindengasse liste` | Die Häuser der Lindengasse mit ihrem Stand |
| `/pfote lindengasse bauen [haus]` | Ein Haus der Gasse (oder alle) nach `lindengasse.yml` neu bauen |
| `/pfote wettbewerb naturtag [angeln\|krabbeln]` | Einen Naturtag 20 Minuten lang zur Probe (ohne Art ein Angeltag); `/pfote wettbewerb auswerten` beendet ihn gleich, die Briefe kommen wie echt |
| `/pfote club probe` | Den Sternenkeller 30 Minuten lang öffnen, auch außerhalb der Zeiten und bei `club.aktiv: false` |
| `/pfote club zu` | Den Sternenkeller jetzt zumachen; ein regulärer Abend ist damit für heute vorbei |
| `/pfote wolkeninsel` | Wer gerade auf welcher Insel ist, mit Aufgabe, Stand und Restzeit |
| `/pfote wolkeninsel probeflug` | Sofort allein zur Wolkeninsel fliegen, ohne Preis und Tagesgrenze |
| `/pfote wettbewerb probe` | Ein Probe-Samen, der auch außerhalb der Saat aufgeht; der Kürbis zählt nur für den Probelauf |
| `/pfote wettbewerb wachsen <tage>` | Den eigenen Riesenkürbis um so viele gegossene Tage wachsen lassen |
| `/pfote muster pruefen` | Link zur Prüfliste im Browser; der Code darin gilt wie die Codes der Spieler (`muster.code-minuten`) |
| `/pfote muster liste` | Wartende Muster im Chat, mit Knöpfen zum Ansehen, Freigeben und Ablehnen |
| `/pfote muster ansehen <id>` | Eine Vorschau-Karte ins Inventar (die wartende Fassung); nach einem Neustart ist sie leer |
| `/pfote muster freigeben <id>` | Ein geteiltes Muster ins Musterbuch stellen; Sasha schreibt der Person |
| `/pfote muster ablehnen <id>` | Ein geteiltes Muster nicht ins Musterbuch stellen; Sasha schreibt der Person |
| `/pfote muster entfernen <id>` | Ein Muster ganz löschen, auch aus dem Musterbuch; alle Karten davon werden leer |
| `/pfote meldungen` | Offene und erledigte Meldungen als Menü, in der Konsole als Liste |
| `/pfote meldungen liste` | Die offenen Meldungen als Text im Chat |
| `/pfote meldungen erledigt <Nummer>` | Eine Meldung erledigen; Mira bedankt sich per Brief |
| `/pfote wettbewerb auswerten` | Probeläufe und Wettbewerbe, die schon begonnen haben, sofort auswerten (mit Briefen). Achtung: Ein echter Wettbewerb, der gerade läuft, ist damit für alle vorbei. |

**Wettbewerbe ausprobieren.** `/pfote wettbewerb probe`, den Samen in der eigenen Stadt säen,
`/pfote wettbewerb wachsen 54`, dann `/pfote fest test kuerbiswiegen` und bei Wilma wiegen lassen.
Für die Nacht: `/pfote fest test gluehwuermchennacht`, `/pfote item gluehwuermchen 10` und an der
alten Linde freilassen. `/pfote wettbewerb auswerten` schickt danach die Briefe. Probeläufe zählen nie
für den echten Wettbewerb und kommen nicht ins Tagebuch.

Admins (`pfotenhain.admin`) dürfen in jeder Stadt bauen und jede Stadt betreten.

## Bedrock

- Läden, Spendenfenster, Sammelbuch, Fahrplan und Pennys Bank sind Truhen-Menüs, die Geyser direkt
  übersetzt.
- Tapezieren (schleichen und mit dem Block tippen bzw. rechtsklicken) und Hinsetzen laufen über
  dieselben Ereignisse wie auf Java und sollten deshalb auch auf Bedrock gehen. Mit echten
  Bedrock-Spielern ausprobiert ist das noch nicht.
- Die Gegenstände haben eigene Bilder im Bedrock-Paket. Die Zuordnung `pfotenhain_items.json`
  kopiert das Plugin beim Start selbst in den Geyser-Ordner `custom_mappings/` (nach dem ersten
  Kopieren Geyser bzw. den Server einmal neu starten).
- Die Nachbarn sind Figuren wie die in der Lindengasse. Bedrock-Spieler sehen sie mit Standard-Skin, und
  die Gespräche erscheinen als Formulare (mit Floodgate). Die Wahl eines neuen Lieblingsworts und die
  Antwort auf eine Umzugsfrage sind dort ganz normale Formular-Knöpfe.
- Briefkasten und Otto funktionieren mit denselben Truhen-Menüs. Briefe werden als Bücher mit Feder
  geschrieben, die es auf Bedrock auch gibt; mit echten Bedrock-Spielern ausprobiert ist das noch nicht.
- Bedrock zeigt keine flachen Item-Anzeigen auf dem Boden. Erdhügel mit Fossilien erscheinen dort
  deshalb als Wurzelerde und werfen zusätzlich Erdkrümel. Treibgut sieht auf Bedrock aus wie ein
  vertrockneter Busch.
- **Fische und Insekten:** Geyser übersetzt keine Item-Anzeigen, also auch nicht die 3D-Tiere. An ihrer
  Stelle sehen Bedrock-Spieler einen schwebenden Gegenstand mit dem Bild des Tiers, der mitwandert,
  und nur sie sehen ihn. Beim Angeln kommen Biss, Drill und die Zeile über der Schnellleiste genauso;
  statt der Fangschau zeigt ein Titel Namen und Länge. Mit echten Bedrock-Spielern ausprobiert ist das
  noch nicht.
- Stadtmappe, Baukatalog, Spendenkasse und Charta sind Truhen-Menüs. Die Vorschau beim Abstecken
  besteht aus farbigen Funken; ob Geyser sie auf Bedrock genauso zeigt, ist noch nicht ausprobiert.
  Das Geisterbild des Bauwerks besteht aus Block-Anzeigen und fehlt deshalb auf Bedrock.
- **Möbel:** Bedrock kann die Modelle der Java-Seite (Item-Anzeigen) nicht darstellen. Deshalb schickt
  das Plugin Bedrock-Spielern an jeder Möbelstelle einen seltenen Zustand eines Notenblocks oder
  kalibrierten Sculk-Sensors, den es in der Welt so nicht gibt. Geyser zeigt dafür einen eigenen
  Bedrock-Block mit demselben Modell, derselben Textur und demselben Licht. Die Zuordnung
  `pfotenhain_moebel.json` kopiert das Plugin wie die Gegenstände nach `custom_mappings/`,
  die Modelle liegen im Bedrock-Paket. Angeklickt wird über dieselben unsichtbaren Klickflächen wie
  auf Java. Dafür muss das Plugin Bedrock-Spieler erkennen, also braucht es **Floodgate**. Ohne
  Floodgate sehen Bedrock-Spieler die Möbel nicht, stoßen aber an die Barrieren. Die Vorschau beim
  Aufstellen sind dort grüne oder rote Funken. Mit echten Bedrock-Spielern ausprobiert ist das alles
  noch nicht.
- **Lindengasse:** Die Gasse ist eine normale Welt mit normalen Blöcken; die Figuren erscheinen dort
  mit Standard-Skin. Elios Karte, Wilmas und Sashas Laden und die Auswahl der Porträts sind
  Truhen-Menüs.
- **Dampfzug:** Geyser übersetzt keine Item-Displays, deshalb gibt es auf Bedrock keinen Zug.
  Bedrock-Spieler reisen direkt an den Bahnsteig, nach der Gründung vor die Haustür.
- **Obstbäume:** Die Früchte am Baum sind Item-Anzeigen, die Bedrock nicht zeigt. Gepflückt wird dort
  mit einem Klick auf Laub oder Stamm, und über der Schnellleiste steht, wie viele noch hängen.
  Gepflückte Früchte haben eigene Bilder im Bedrock-Paket.
- **Bäume fällen:** Den kippenden Baum aus Block-Anzeigen sieht Bedrock nicht. Bedrock-Spieler sehen
  Splitter und Blätter stieben; Holz, Setzlinge und Stöcke liegen genauso da.
- **Pflasterkelle:** Legen und Aufnehmen sind gewöhnliche Klicks, das Menü für Belag und Breite ist
  ein Truhen-Menü. Mit echten Bedrock-Spielern ausprobiert ist das noch nicht, auch nicht, ob
  Gedrückthalten dort einen ganzen Weg zieht.
- **Rathaus:** Miras Menüs sind Truhen-Menüs. Das Eingabefeld für einen neuen Stadtnamen oder einen
  Freund ist ein Dialog von Paper; Geyser zeigt solche Dialoge auf Bedrock als Formular
  ([GeyserMC/Geyser#5603](https://github.com/GeyserMC/Geyser/pull/5603)). Mit echten Bedrock-Spielern
  ausprobiert ist das noch nicht.
- **Tagebuch:** Es ist ein normales signiertes Buch. Weil Bedrock Bücher selbst aufschlägt, schreibt
  das Plugin es frisch, sobald man es in die Hand nimmt (oder nach `/pfote tagebuch`). Mit echten
  Bedrock-Spielern ausprobiert ist das noch nicht.
- **Wettbewerbe:** Der Riesenkürbis besteht aus normalen Kürbissen mit einem Fichtenzaun als Stiel,
  die Lichter der Glühwürmchen-Nacht sind normale Partikel, und Säen, Gießen und Freilassen sind
  normale Klicks. Mit echten Bedrock-Spielern ausprobiert ist das noch nicht.
- **Wolkeninsel:** Auch die Inseln sind eine normale Welt mit normalen Blöcken. Buchen geht über das
  Gesprächsformular, Stand und Restzeit stehen in einer normalen Boss-Leiste, und Gretas Federn sind
  leuchtende, liegende Gegenstände mit eigenem Bild. Die Farben des Inselbioms (türkises Wasser, helle
  Wiese) kommen aus dem Datenpaket; ob Bedrock sie genauso zeigt, ist noch nicht ausprobiert.
- **Accessoires:** Das Bedrock-Paket enthält jedes Accessoire als eigenes 3D-Modell, das auf dem Kopf
  sitzt (Aufbau wie bei [java2bedrock.sh](https://github.com/Kas-tle/java2bedrock.sh)). Die Zuordnung
  macht sie mit der Komponente `minecraft:equippable` aufsetzbar.
- **Getränke:** Sie sind in der Zuordnung mit `minecraft:consumable` als trinkbar eingetragen (gleiche
  Trinkdauer wie auf Java). Die Leiste mit der Restzeit ist eine normale Boss-Leiste.
- **Stapelgrößen:** Gegenstände, die auf Java nicht zu 64 stapeln (Möbel, Fische, Insekten, Getränke
  und mehr: meist 16), tragen in der Zuordnung `minecraft:max_stack_size`, damit sie auf Bedrock
  genauso stapeln. Format der Zuordnung nach
  [Geyser: Custom Items](https://geysermc.org/wiki/geyser/custom-items) (Format 2, `components`).
- **Karten:** Schatzkarten und Porträts sind Minecraft-Karten mit eigenem Bild. Ob Geyser sie auf
  Bedrock genauso zeigt, ist noch nicht ausprobiert, ebenso Accessoires und Getränke mit echten
  Bedrock-Spielern.
- **Brettchen:** Bedrock bekommt das Bild nicht (die Schrift aus dem Java-Paket fehlt dort).
  Stattdessen stehen Uhrzeit, Tag und Eicheln als Text in der Bossbar, und die Leiste füllt sich über
  den Tag.
- **Menüs und Truhen:** Bedrock zeichnet seine Menüs selbst; Tafeln, Namensschilder, Kacheln und die runde
  Schrift aus dem Java-Paket gelten dort nicht. Menüsymbole und die Gesichter der Nachbarn sind auch auf Bedrock
  die neuen. Das neue Fass gibt es auch im Bedrock-Paket, die neue Truhe noch nicht.
- **Tapeten:** Für Bedrock gibt es eine eigene Zuordnung `pfotenhain_tapeten.json` (Geyser: eigene
  Blöcke, Format 1), die jeden der elf Kupferblöcke mit seinem Muster als ganzen Block zeigt. Das
  Plugin kopiert sie wie die anderen nach `custom_mappings/`. Mit echten Bedrock-Spielern ausprobiert
  ist das noch nicht, und die Geyser-Seite zu eigenen Blöcken war beim Schreiben nicht erreichbar:
  Aufgebaut ist die Zuordnung wie die der Möbel.
- **Laternen:** Bedrock zeigt die Laternen in der Hand flach, mit eigenem Bild. Das Licht ringsum ist
  ein Lichtblock, den Geyser übersetzt. Mit echten Bedrock-Spielern ausprobiert ist das noch nicht.
