# Pfotenhain

Ein gemütliches Stadt- und Lebens-Spiel mit Furry-Figuren als Minecraft-Server-Plugin.
Es läuft auf Paper 26.3 (bereit für 26.4) und unterstützt Java- und Bedrock-Spieler (Bedrock über Geyser).
Alle Figuren, Texte, Musikstücke und Grafiken sind eigene Werke.

- Gesamtplan: [docs/PLAN.md](docs/PLAN.md)
- Eigene Stadt, Rathaus, Nachbarn, Zuhause, Läden, Museum, Post, Feste, Stadtprojekte, Möbel, Lindengasse und Sternenkeller, Wolkeninsel, Tagebuch, Wettbewerbe und Naturtage, Muster und Melden: [docs/STADT.md](docs/STADT.md)
- Dialoge und Figuren selbst schreiben: [docs/DIALOGE.md](docs/DIALOGE.md)
- Soundtrack: [docs/MUSIK.md](docs/MUSIK.md)
- Entwicklung, Build und Tests: [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md)

## Was schon drin ist

### Version 1.2: Gespräche und Menüs in neuem Gewand

![Ein Gespräch mit Mira und eine Antwortauswahl bei Kiko](docs/bilder/dialog.png)

| Bereich | Was neu ist |
|---|---|
| **Gespräche** | Statt Holzrahmen und Papier steht der Text in einer weichen, hellen Sprechblase, unter der ein Streifen in der Farbe der Figur hervorschaut. Der Name sitzt auf einem farbigen Schild, die Schrift ist größer und rund, und die gewählte Antwort liegt auf einem gelben Band. Die kleinen Pfoten im Text sind weg. |
| **Brettchen** | Uhrzeit, Tag und Wetter stehen auf einem hellen Schild, dessen Streifen sich mit der Tageszeit färbt, die Eicheln auf einem gelben darunter. |
| **Menüs** | Jedes Menü des Plugins trägt oben ein Namensschild in der Farbe der Figur, zu der es gehört. Zu sehen sind nur noch die Felder, die auch benutzt werden: große Kacheln für die Auswahl, runde Knöpfe für Ja, Nein und Blättern, und bei wenigen Einträgen bleibt keine leere Fläche. Bank, Rathaus, Stadtmappe, Fahrplan und alle Listen sind dafür neu geordnet. |
| **Symbole und Gesichter** | Alle 44 Menüsymbole sind neu gezeichnet. Die 40 Nachbarn schauen im Rathaus, bei Otto und in Sashas Atelier mit ihrem eigenen Gesicht aus dem Menü. |
| **Truhen, Inventar und Schnellleiste** | Heller, weicher und ohne Rahmen. Neu im gleichen Stil sind die Schnellleiste, das Feld für die zweite Hand und die Hinweise zu Gegenständen. |
| **Runde Schrift im ganzen Spiel** | Auch Menüs, Hinweise, Chat und Schilder nutzen auf Java die runde Schrift. Wer lieber die von Minecraft behält, liest [in STADT.md](docs/STADT.md#gespräche-brettchen-menüs-und-packbild), wie das geht. |
| **Behoben** | Ein Shift-Klick im Fenster für Ottos Briefe legt das Geschenk jetzt immer ins freie Feld. Vorher konnte es auf einem Feld ohne Funktion landen und verloren gehen. Und passen Paket und Plugin nicht zusammen, steht das beim Start im Log. |

![Stadtmappe, Nachbarn, Rathaus, Briefkasten, Bank und Musterheft, darunter Inventar, Werkbank und Schnellleiste](docs/bilder/menues.png)

Wer schon 1.1.0 oder 1.1.1 hat, stoppt den Server und tauscht die JAR **und beide Pakete** gegen die neuen.
Diesmal gehören sie fest zusammen: Mit dem alten Paket sind die Gespräche nicht lesbar, und den Menüs fehlen
Symbole. An der `config.yml` ist nichts zu tun.

### Version 1.1.1: Nach dem Test auf einem echten Server

Version 1.1 ist auf einem echten Paper-26.3-Server durchgespielt worden, frisch gestartet und als Update
von 1.0.0 und 1.1.0. Gespielt hat ein Testprogramm, das sich wie ein Java-Spieler anmeldet, aber weder
Bild noch Ton hat. Dabei sind 41 Kleinigkeiten und Fehler aufgefallen. Das Wichtigste, was jetzt besser ist:

| Bereich | Was besser ist |
|---|---|
| **Gespräche** | Sie blättern am Satzende um statt mitten im Satz. Das Mausrad zählt jede Raste, auch bei schnellem Drehen. Zahlentasten wählen keine Antwort mehr, weil Minecraft sie genauso meldet wie das Mausrad: Es bleiben Mausrad und W/S. Wer mitten im Gespräch woanders hinkommt, beendet es. |
| **Haus** | Im neuen Haus stehen Bett und Werkbank, wie Mira es verspricht. Mit dem Tagebuch in der Hand gehen Türen, Fässer und Betten normal auf. Eingeladene Nachbarn kommen sofort mit, statt erst ihren Spaziergang zu beenden. |
| **Insekten** | Sie kommen auch auf Wiesen ohne Blumen, und höchstens zwei derselben Art leben beieinander, damit nicht überall nur Ameisen laufen. |
| **Riesenkürbis** | Er lässt sich auf jeder Wiese säen. Minecraft 26.3 zählt Grasblöcke nicht mehr zur Erde, deshalb ging das nirgends; dasselbe hat Insekten ferngehalten. |
| **Post** | Elios Einladung und Dank zur Glühwürmchen-Nacht kommen jetzt an. |
| **Welt** | Schilf, Farne und Uferpflanzen stehen nur dort, wo sie auch halten, Laternen und Schilder hängen an festen Balken, und Zäune sind verbunden. Eine Lindengasse aus 1.1.0 richtet das Plugin beim ersten Start einmal her; eure Städte bleiben Block für Block, wie sie sind. |
| **Klang** | Wind und Vögel gehen nicht mehr an und aus, wenn man unter Bäumen läuft, springt oder sitzt. Auf Zugfahrten und Rundflügen spielt gleich die Musik des Ziels. |
| **Hinweise und Titel** | Große Titel kommen nacheinander statt übereinander. „Hier bleibt alles, wie es ist“ steht nur noch da, wenn wirklich etwas verändert würde. |
| **Werkzeug** | Gießkanne und Tagebuch lassen sich nicht mehr verschenken, und eine verlorene Gießkanne gibt es am Gründungsbaum neu. |
| **Zeiten** | Wer eine eigene Zeitzone gewählt hat, bekommt Ottos Postrunden und die Öffnungszeiten des Sternenkellers auf der eigenen Uhr gesagt. |
| **Für Admins** | `/pfote neuladen` schickt das Ressourcenpaket nur noch, wenn es sich geändert hat. |

Wer schon 1.1.0 hat, stoppt den Server und tauscht die JAR und beide Pakete gegen die neuen; an der
`config.yml` ist nichts zu tun.

### Version 1.1: Zwei Sprachen, Stadtwahl, Rathaus, Dampfzug, lebendige Nachbarn, Tiere in 3D, Naturtage und der Sternenkeller

Wer schon Version 1.0 hat, liest zuerst [Update von 1.0 auf 1.1 oder neuer](#update-von-10-auf-11-oder-neuer).

![Das Rathaus mit Glockenturm, von vorn, von der Seite, von hinten und aufgeschnitten](docs/bilder/rathaus.png)

| Bereich | Was es kann |
|---|---|
| **Englisch und Deutsch** | Englisch ist jetzt Standard, `sprache: "de"` in `config.yml` schaltet auf Deutsch. Alle Meldungen, Dialoge, Gegenstände, Nachbarn, Briefe, Feste, Möbel, Musiktitel und die Tierarten der Figuren gibt es in beiden Sprachen, die Befehle heißen `/paw …` bzw. `/pfote …`. Nach einem Wechsel ziehen auch Gegenstände und Schilder nach, die es schon gibt. Eigene englische Texte kommen nach `sprache/en.yml` und `sprache/en/`. |
| **Stadtwahl mit Stadtplan** | Vor der Gründung gibt Mira einen Stadtplan in die Hand. Darauf blättert man durch Gegenden mit Fluss, Teichen, Strand, dem eigenen Haus und den Grundstücken der Nachbarn, nimmt die schönste und gibt der Stadt einen eigenen Namen; vorgeschlagen ist einer wie „Kleebach“ oder „Otterbucht“. Gebaut wird erst die gewählte Gegend. |
| **Gründungsbaum** | Mitten auf dem Dorfplatz pflanzt Mira einen Ableger der alten Linde. Wer ihn jeden Tag mit der Gießkanne gießt, sieht ihn in sechs Stufen zur prächtigen Linde wachsen. |
| **Natur in neuen Städten** | Neue Städte wachsen mit Hainen aus Eichen, Birken, Kirschen oder Dunkeleichen statt verstreuter Einzelbäume, mit Wiesen voller Gras, Farn, Wildblumen und Flieder, Erdflecken, Findlingen und Totholz, Glühwürmchenbüschen am Wasser und Seegras im Meer. Trampelpfade führen vom Dorfplatz zum Haus, zu den Nachbarn, über die Brücken und zum Bahnhof. Das Gras ist in jeder Jahreszeit satter grün. Städte aus Version 1.0 bleiben Block für Block, wie sie sind. |
| **Mit dem Dampfzug reisen** | Wer verreist, sitzt im Wagen eines kleinen Dampfzugs: Er rollt mit Dampfstößen und Schienenstoß am Bahnsteig ein, bremst, man steigt aus, und er pfeift und dampft wieder davon. So geht es nach Hause, zu Besuch, in die Lindengasse und beim Umzug in die neue Stadt; Schleichen springt gleich zum Halt. Lok, Wagen und Räder sind eigene 3D-Modelle, die Klänge eigene Geräusche. Bedrock-Spieler und alle ohne Ressourcenpaket reisen wie bisher direkt. |
| **Rundflüge und erste Schritte** | Beim ersten Besuch der Lindengasse und nach der Gründung fliegt die Kamera einmal über alles, weich, mit Untertiteln und immer über Dächern und Bäumen; Schleichen überspringt den Flug. Danach führt eine kleine Liste durch die ersten Schritte (Baum gießen, Obst pflücken, Nachbarn begrüßen, Fisch und Insekt fangen, einen Fund bestimmen lassen, das Rathaus besuchen), mit Eicheln für jeden Schritt und einer eigenen Seite im Tagebuch. |
| **Obstbäume** | Jede Stadt hat eine Heimatfrucht (Apfel, Birne, Pflaume, Aprikose oder Quitte) und bei der Gründung eine kleine Obstwiese mit sechs Bäumen; ältere Städte bekommen sie bei der nächsten Ankunft. Die Früchte hängen als 3D-Modelle unter dem Laub, ein Klick pflückt, in zwei Tagen wachsen sie nach. Aus einer gepflanzten Frucht wird in fünf Tagen ein neuer Obstbaum. Andere Sorten gibt es bei Freunden und an manchen Tagen bei Juniper. |
| **Bäume fällen** | Mit einer Axt (bei Kiko) fällt ein Schlag auf den Stamm den ganzen Baum, in der eigenen Stadt und bei Freunden. Er knarrt, kippt vom Spieler weg, schlägt auf, federt nach und zerfällt in Holz, Setzlinge und Stöcke; das Laub fällt in der Farbe der Jahreszeit. Der Stumpf bleibt stehen. Obstbäume fallen erst beim zweiten Schlag und lassen eine Frucht zum Neupflanzen liegen. |
| **Wege legen** | Die Pflasterkelle aus Kikos Laden legt Wege mit Rechtsklick und nimmt sie mit Linksklick wieder auf, darunter liegt dann wieder das Gras. Gedrückt halten und loslaufen zieht einen ganzen Weg. 14 Beläge vom Trampelpfad über Kopfsteinpflaster bis zu Holzbohlen, ein bis drei Blöcke breit, gewählt im Menü der Kelle. Bauwerke, Rathaus, Haus und Bahnhof überpflastert sie nicht. |
| **Garten-Set und mehr Möbel** | Juniper hat jetzt ein ganzes Garten-Set für draußen: Zum Blumenbeet kommen Blumenkasten, Buchskugel, Rosenbogen, Gartenbank, Bistrotisch und -stuhl, Vogeltränke, Gartenlaterne, Hochbeet, Zinkgießkanne und Gartenzwerg (mit den Pokalen der Naturtage zusammen 85 Möbel in 15 Sets). Für Bedrock trägt ein zweiter Träger-Block, damit noch viele Möbel dazukommen können. |
| **Geisterbild beim Abstecken** | Wer ein Bauschild hält, sieht auf Java das ganze Bauwerk dort, wo Bruno es bauen würde, grün umrandet, wenn es passt, sonst rot. Nur man selbst sieht es, und es gleitet mit. |
| **Zu Besuch bei den Nachbarn** | Hinter jeder Nachbartür liegt jetzt ein ganzes Zimmer, eingerichtet nach Charakter: eine Küchenecke mit Kaminofen bei den Gemütlichen, Staffelei, Schach und Weltkarte bei den Neugierigen, Hängematte und Palme bei den Fröhlichen, dazu das Lieblingsmöbel am Bett. Wer daheim und wach ist, lässt dich herein und kommt dir zur Begrüßung entgegen. Drinnen laufen die Nachbarn umher, abends gehen sie ins Bett und schlafen dort wirklich; ein Klick aufs Bett, und es wird im Traum gemurmelt. Wer ausgeht, öffnet die Tür und tritt heraus. |
| **Klingel und Türschild** | Neben jeder Tür hängen eine Klingel und ein Schild, das zeigt, ob jemand daheim ist, schläft oder unterwegs ist. Nachts bleibt es beim ersten Klingeln still; wer gleich noch mal klingelt, sieht drinnen ein Licht angehen und bekommt eine verschlafene Antwort durch die Tür. |
| **Licht in den Fenstern** | Die Fenster leuchten draußen so hell, wie drinnen Licht brennt: Abends sind die Häuschen erleuchtet und werden eins nach dem anderen dunkel, wenn die Nachbarn schlafen gehen. Auch das eigene Haus leuchtet nach außen; eine kleine Lampe gibt nur einen Schimmer, viele Lampen ein helles Fenster. |
| **Geburtstage herausfinden** | Wann ein Nachbar Geburtstag hat, erfährt man jetzt erst beim Plaudern: Bekannte erzählen von ihrem eigenen, Freunde tratschen auch über andere. Was man weiß, steht in `/pfote bewohner` und im Rathaus, und am Tag davor und am Tag selbst kommt eine Erinnerung. |
| **Fische und Insekten in 3D** | Alle 71 Tiere sind kleine 3D-Modelle: Falter schlagen mit den Flügeln, Fische bewegen Flossen und Schwanz, und Fische haben ihre echte Länge. Jedes Insekt bewegt sich auf seine Art: Falter gaukeln umher und setzen sich auf Blüten, Hummeln brummen von Blüte zu Blüte, Käfer krabbeln oder klettern am Stamm, Grashüpfer springen im Bogen, Wasserläufer flitzen übers Wasser, Libellen stehen in der Luft. Ein gefangenes Insekt fliegt sichtbar ins Netz. Bedrock sieht schwebende Bilder, ohne neues Ressourcenpaket gibt es die flachen Bilder wie bisher. |
| **Angeln mit Drill** | Man sieht den Fisch kommen: Er schwimmt im Bogen heran, hält kurz inne und beißt, der Schwimmer taucht weg. Wer jetzt einholt, hat ihn am Haken und drillt ihn: einholen, solange er ruht, locker lassen, wenn er zieht (vorher zuckt er und dreht sich weg), sonst reißt die Schnur. Zum Schluss springt er aus dem Wasser, ein Maßband misst ihn aus, und ein neuer Rekord leuchtet in Gold. `angeln.drill: false` lässt den Drill weg. |
| **Fische im Wasser** | Um jede Gründer:in schwimmen ein paar Fische, genau die Arten, die dort gerade anbeißen könnten; Quallen und Seepferdchen treiben. Sie sind scheu und flitzen davon, wer zu nah kommt, ins Wasser steigt oder rennt. Wer still am Ufer angelt, an dessen Köder kommt oft einer von ihnen. |
| **Brettchen** | Oben in der Mitte hängt ein kleines Schild mit Uhrzeit, Tag und Eicheln, tagsüber mit Sonne, nachts mit Mond. Neue Eicheln zählen sichtbar hoch. `/pfote hud aus` blendet es aus; Bedrock sieht dieselben Angaben als Text. |
| **Menüs, Truhen und Fässer** | Truhen-, Fass- und Inventarmenü im eigenen Stil (seit 1.2 neu gezeichnet). Fässer und Truhen in der Welt sind aus warmem Holz mit Messing. Wer die Menüs von Minecraft lieber mag, baut das Paket mit `--vanilla-menues`. |
| **Tapeten und Böden** | In Brunos Tapetenregal gibt es acht Tapeten und drei Böden mit eigenen Mustern, von Blümchen und Sternennacht bis Fischgrätparkett; jeden Tag schneidet er ein paar andere Rollen zu. Tapeziert wird wie bisher: schleichen, rechtsklicken, und die ganze Wand ist neu. |
| **Leuchtende Laternen** | Am Laternenfest tragen Figuren und Nachbarn runde Papierlaternen auf einem Stab, in 3D, in fünf Farben und mit Sonne, Mond und Sternen. Das Papier leuchtet, und ringsum wird es hell. Mira schickt einen Laternenstab, der das ganze Jahr in der Hand leuchtet; manchmal hat Kiko ihn auch. |
| **Weiche Musikwechsel** | Die Musik bricht nicht mehr mitten im Satz ab: Stundenstücke, Regen- und Schneemusik spielen zu Ende, erst dann klingt zur neuen Stunde die Glocke. Wer einen Laden, das Museum oder einen anderen Ort mit eigener Musik betritt oder verlässt, hört das Stück bis zum nächsten Takt; dort verklingt sein Schlussakkord, und das neue Stück beginnt. Wer vorher umkehrt, hört gar keinen Wechsel. Umgebungsgeräusche blenden über drei Sekunden ein und aus. |
| **Meer und Fluss aus Richtung des Wassers** | Auf Java kommt das Rauschen von dort, wo das Wasser ist: Es wird lauter, je näher man kommt, kommt von der Seite, wenn man sich wegdreht, und wandert mit, wenn man am Ufer entlanggeht. Von Land zu Wasser geht es leise und weich über, und unter Wasser klingt es gedämpft statt laut. |
| **Disco** | Drei eigene Disco-Stücke, „Glitzerkugel“, „Mondscheintanz“ und „Sternenfunk“, mit Kick auf jedem Schlag, Klatschen, Funkbass, Streichern und Saxofon. Als Reihe `club` spielen sie eins nach dem anderen, als Musik eines Orts oder mit `/pfote musik spiele club`. |
| **Naturtage** | Jede Woche ist ein Naturtag für alle Städte, Standard samstags (`naturtage.wochentag`), im Wechsel Angeltag und Krabbeltag; im Winter wird auch am Krabbeltag geangelt. Es zählt jeder Fang an dem Tag, ganz ohne Anmeldung: am Angeltag Größe und Seltenheit der drei besten Fischarten, am Krabbeltag jede Insektenart einmal, also Vielfalt statt Masse. Die Siegertafel am Lindenplatz zeigt den Stand und danach das Treppchen, Dr. Tamsin steht den Tag über davor und erklärt alles. Hinterher schreibt sie allen, die mitgemacht haben: Gold-, Silber- und Bronzepokal für die ersten drei, Lindenblütentee für alle anderen. Die Pokale gibt es nur so: Momo baut sie nicht nach, und abgucken lassen sie sich auch nicht. |
| **Der Sternenkeller** | In der Lindengasse, gegenüber vom Haus am Bach, führt eine Tür hinunter in einen Club für alle. Freitags und samstags von 20 bis 2 Uhr (`club` in `config.yml`) legt DJ Lux auf, ein Luchs mit Kopfhörern, und spielt die Disco-Stücke. Die Tanzfläche leuchtet im Takt der Musik, die jede:r gerade hört, in fünf Mustern, die alle vier Takte wechseln; die Discokugel dreht sich und wirft bunte Lichtpunkte an Wände und Decke. Wer auf der Fläche im Takt springt oder sich duckt, lässt sie funkeln, und alle sechzehn Schritte im Takt gibt es einen Tanzstern. Bei Lux darf man sich ein Lied wünschen (eins pro Minute, für alle im Keller). Dazu gibt es eine Saftbar, eine Lounge mit Sofa und die Bühne. Öffnet der Club, sagt der Server allen Bescheid, fünf Minuten vor Schluss sagt es Lux; dann geht es hinaus. Schild an der Tür und Schwarzes Brett zeigen, wann offen ist. |
| **Ein Rathaus in jeder Stadt** | Am Dorfplatz steht ein kleines Rathaus mit Glockenturm, Mira arbeitet hinter dem Tresen. Bei ihr benennt die Gründer:in die Stadt um (Eingabefeld, auf Bedrock ein Formular), stellt das Stadttor, führt die Freundesliste (auch für Leute, die gerade nicht da sind) und sieht, wer hier wohnt; einen Umzug kann Mira sanft anregen. Schilder zeigen Name, Nachbarn, Freunde, Tor und Gründer:in. Das Plugin sucht den Platz selbst, dicht an der Platzmitte; Bäume im Weg fällt Bruno. |
| **Die Lindengasse ist das Zentrum** | Kikos Laden mit Momos Möbelecke, Junipers Gärtnerei, das Museum, Ottos Post, Bank und Bauamt und Rowans Lagerfeuer-Laube stehen jetzt in der Gasse, Mira wartet am Bahnhof. Das alte Dorf und `/pfote dorf` gibt es nicht mehr, und Figuren und Museumswände muss niemand mehr von Hand aufstellen. |
| **Weniger Befehle** | Name, Tor und Freunde gibt es nur noch bei Mira im Rathaus statt über `/pfote stadt name`, `freund` und `tor`. |
| **Eigener Name für eure Welt** | Wem „Pfotenhain“ nicht gefällt, der trägt bei `stadt.name` in `config.yml` einen anderen Namen ein: Gespräche, Briefe, Menüs und die Abfrage zum Ressourcenpaket nennen dann diesen. |
| **Schutz** | Draußen in der Stadt baut man nur ab, was man selbst gesetzt hat, dazu Blumen, Gras und Setzlinge (`staedte.freies-bauen`); Bäume fällt man mit der Axt, Wege legt man mit der Pflasterkelle. Was in Version 1.0 gebaut wurde, lässt sich weiter abbauen. Auch Admins verändern Nachbarhäuser, Rathaus und Lindengasse nur im `/pfote baumodus`. Wasser friert nicht mehr zu, das Tagebuch lässt sich nicht fallen lassen, und Fische und Insekten stapeln sich nicht. |
| **Kleinigkeiten** | Der Kamin knistert nur, wenn ein Kaminofen brennt, und bei Regen prasselt es leise aufs Dach. Alle Schilder des Plugins leuchten mit hellem Rand. Die Weltgrenze um die Städte ist unsichtbar. Das Packbild ist jetzt ein kleines Haus mit Baum am Abend, in Pixel-Art. |

![Vier Gegenden auf Miras Stadtplan, jede mit Namensvorschlag](docs/bilder/stadtwahl.png)

![Dieselbe Gegend als Stadt aus Version 1.0 (links) und mit der neuen Natur (rechts)](docs/bilder/natur.png)

![Der kleine Dampfzug mit Lok und offenem Wagen](docs/bilder/zug.png)

![Alle 35 Fische und 36 Insekten als 3D-Modelle](docs/bilder/kreaturen.png)

![Das Brettchen am Tag und in der Nacht](docs/bilder/brettchen.png)

![Die Tapeten und Böden aus Brunos Tapetenregal](docs/bilder/tapeten.png)

![Die Laternen vom Laternenfest in fünf Farben, darunter das Bild im Inventar](docs/bilder/laternen.png)

![Der Sternenkeller: der Eingang in der Lindengasse und der Club darunter, aufgeschnitten (Saftbar, Tanzfläche, Bühne, Lounge)](docs/bilder/sternenkeller.png)

Die neue Figur:

| | Figur | Rolle |
|---|---|---|
| ![](docs/bilder/lux.png) | **Lux**, Luchs | DJ im Sternenkeller: legt freitags und samstags abends auf und spielt Lieder auf Wunsch |

### Version 1.0: Wolkeninsel, neue Nachbarn, Hausbesuche, Tagebuch, Wettbewerbe, Muster und Melden

![Zwei Wolkeninseln: Strand, Palmen, Blütenbaum, türkise Lagune mit Steg und Gretas Ballon](docs/bilder/wolkeninsel.png)

| Bereich | Was es kann |
|---|---|
| **Gretas Ballonfahrten** | Bis zu vier Spieler fliegen mit Greta im Heißluftballon von der Lindengasse zur Wolkeninsel: eine von 32 Inseln über einem Wolkenmeer, mit Strand, Palmen, Bambus, einem Blütenbaum, einem Quellteich und einer türkisen Lagune mit Korallen und Steg. Eine Fahrt kostet 800 Eicheln, geht einmal am Tag und dauert 25 Minuten. Oben regnet es nie, und wer herunterfällt, den fängt Greta mit dem Ballonseil wieder ein. |
| **Gemeinsame Aufgabe** | Jede Fahrt hat eine: Gretas verwehte Federn suchen, Fische fürs Logbuch angeln oder Insekten zählen. Je größer die Gruppe, desto mehr braucht es. Als Dank gibt es Eicheln und ein Stück aus dem Möbelset Wolkeninsel, das es nur so gibt: Hängematte, Bambussessel, Korallenlampe, Topfpalme, Wolkenteppich und Ballon-Mobile. |
| **Inseltiere** | Zehn Fische und zehn Insekten leben nur auf der Wolkeninsel, dafür das ganze Jahr: vom Anemonenfisch bis zum Mantarochen, vom Morphofalter bis zum Herkuleskäfer. Sie kommen ins Sammelbuch und ins Museum. |
| **Zwei neue Möbelsets bei Momo** | Hobbyzimmer (Staffelei, Nähmaschine, Wollkorb, Werkbank, Mikroskop, Schachtisch, Hantelständer, Pokalvitrine) und Flohmarkt (Sitzsack, Schaukelstuhl, Grammophon, Frisierkommode, Mondlampe, Aquarium, Schlagzeug, Kaugummiautomat). Das Grammophon spielt einen kleinen Walzer, das Schlagzeug einen Trommelwirbel, und unter dem Mikroskop liegt jedes Mal etwas anderes. Zusammen sind es jetzt 70 Möbel in 13 Sets. |
| **Hausbesuche** | Mit einer Einladungskarte (drei Stück für 150 Eicheln bei Kiko) lädst du Nachbarn ein, mit denen du befreundet bist. Sie spazieren zu deinem Haus, klopfen an und schauen sich drinnen jedes Zimmer an, über die Leiter auch Dachboden und Keller. Dann sagen sie in ihrem eigenen Ton, was ihnen am besten gefallen hat und was noch fehlt, und geben 1 bis 5 Pfoten. Bewertet werden Menge, Vielfalt, Stil (Möbel aus einem Set, umgestaltete Wände), Licht und Pflanzen in jedem Zimmer; leere Zimmer zählen mit. Steht das Lieblingsmöbel des Gastes im Haus oder viel aus einem Lieblingsset des Gastes, gibt es eine Pfote mehr. Ein Besuch am Tag, und jeder bringt Freundschaftspunkte. |
| **Tagebuch** | Jede Gründer:in bekommt ein Tagebuch, das sich selbst schreibt: neue Fische und Insekten, Rekorde, neue Nachbarn und Freundschaften, Hausbesuche, Ballonfahrten, Feste, der eigene Geburtstag und geschriebene Briefe, jeweils mit Datum. Zwölf Kapitel wie „Angelglück“, „Gute Nachbarschaft“ oder „Über den Wolken“ schlagen sich auf, wenn man genug erlebt hat, und erzählen dann eine kleine Geschichte. Das Inhaltsverzeichnis zeigt, wie weit man bei den übrigen ist. Es ist ein echtes Buch, das bei jeder Neuigkeit frisch beschrieben wird; `/pfote tagebuch` schlägt es auf. |
| **Riesenkürbis** | Ab dem 1. September gibt Wilma Riesenkürbis-Samen und eine Gießkanne aus. Gesät wird auf 3 × 3 Blöcken Wiese in der eigenen Stadt, gegossen einmal am Tag, auch von Freunden. Wer keinen Tag auslässt, bekommt einen Bonus. Der Kürbis wächst sichtbar in vier Stufen bis auf 3 × 3 × 3 Blöcke und wird so rund 800 kg schwer, bei jedem zweiten Tag etwa 150 kg. Am 25. Oktober ist Kürbiswiegen bei Wilma; danach kommen Briefe mit Platz und Preis (Pokalvitrine, Kürbis-Chai oder Kürbiskuchen). |
| **Glühwürmchen-Nacht** | Am 24. Juni lassen alle zusammen ihre gefangenen Glühwürmchen an der alten Linde in der Lindengasse frei. Bei 5, 15, 30 und 50 Glühwürmchen leuchtet es jeweils heller: erst rings um die Linde, dann der Platz, dann die ganze Gasse wie ein Sternenhimmel. Elio lädt zwei Wochen vorher per Brief ein und bedankt sich danach mit Tee, bei einer strahlenden Nacht mit Glühwürmchenbüschen. `/pfote wettbewerb` zeigt bei beiden den Stand. |
| **Muster-Designer** | Bei Sasha eigene Muster entwerfen: 32 × 32 Punkte in den Farben der Karten, gezeichnet im Browser, am Handy oder am Rechner. Sasha gibt einen Code und schickt den Link in den Chat; die Leinwand hat Stift, Füllen, Radierer, Pipette, Spiegeln, Raster und Zurück. Bis zu 12 Muster passen ins eigene Musterheft. Gedruckt (100 Eicheln) wird ein Muster eine Karte für einen Rahmen an der Wand oder auf dem Boden. Der Rahmen verschwindet dabei, damit das Muster wie aufgemalt aussieht; wer schleicht, behält ihn. Bearbeitet man ein Muster, ändern sich alle gedruckten Karten mit. `/pfote muster` öffnet das Musterheft von überall. |
| **Musterbuch** | Geteilte Muster kommen nach einer kurzen Prüfung durch Admins ins Musterbuch, und alle können sie dort nachdrucken. Geprüft wird bequem im Browser oder mit Befehlen im Spiel; Sasha schreibt jedes Mal einen Brief. |
| **Melden** | Mit `/pfote melden` sagen Spieler dem Team Bescheid, über eine Person oder ein Muster: Kopf oder Muster anklicken, Grund wählen, fertig. Admins bekommen einen Hinweis und sehen unter `/pfote meldungen` alles auf einen Blick, mit Hinreisen, Vorschau-Karte und „Muster entfernen“. Ist eine Meldung erledigt, bedankt sich Mira per Brief. |
| **16 neue Nachbarn** | Zwei mehr für jeden der acht Charaktere, zusammen 40: vom Murmeltier Mümmel, das im Schlafanzug durch die Stadt schlurft, bis zum Chamäleon Kringel, dessen Augen in zwei Richtungen schauen. Ihre Lieblingsmöbel stammen aus den neuen Sets, etwa Samts Grammophon, Konfettis Schlagzeug oder Schnüffels Mikroskop, und auch dort darf jeder Musik machen und durchs Mikroskop schauen. Sasha malt die Neuen genauso gern. |

![Die 40 Nachbarn nach Charakter, von vorn und von hinten](docs/bilder/nachbarn.png)

Die neuen Nachbarn:

| | Nachbar | Charakter |
|---|---|---|
| ![](docs/bilder/muemmel.png) | **Mümmel**, Murmeltier | gemütlich, im Schlafanzug mit Zipfelmütze und Wollsocken |
| ![](docs/bilder/wonne.png) | **Wonne**, Manati | gemütlich, im Bademantel mit Handtuch-Turban und Plüschpantoffeln |
| ![](docs/bilder/spurt.png) | **Spurt**, Gepard | sportlich, mit Startnummer, Stoppuhr und Spikes |
| ![](docs/bilder/stelze.png) | **Stelze**, Flamingo | sportlich, im Glitzertrikot mit Goldmedaille und Stulpen |
| ![](docs/bilder/muffel.png) | **Muffel**, Uhu | grummelig, in der Hausjacke mit Samtkragen, spielt Schach |
| ![](docs/bilder/granit.png) | **Granit**, Bison | grummelig, mit Lederschürze, Bleistift und Karohemd |
| ![](docs/bilder/saphir.png) | **Saphir**, Pfau | schick, im smaragdgrünen Anzug mit goldener Fliege und Pfauenschleppe |
| ![](docs/bilder/samt.png) | **Samt**, Hermelin | schick, mit Samtschleife, Perlenkette und langen Handschuhen |
| ![](docs/bilder/konfetti.png) | **Konfetti**, Kakadu | fröhlich, im Konfettihemd mit Trommelstöcken in der Tasche |
| ![](docs/bilder/flummi.png) | **Flummi**, Waschbär | fröhlich, mit verkehrt herum aufgesetzter Kappe und Kaugummiblase |
| ![](docs/bilder/lavendel.png) | **Lavendel**, Elefant | fürsorglich, mit Maßband, Nadelkissen und Lavendelzweig |
| ![](docs/bilder/malve.png) | **Malve**, Rind | fürsorglich, im Blümchenkleid mit Schal und Holzschuhen |
| ![](docs/bilder/flaum.png) | **Flaum**, Motte | verträumt, mit Fühlern wie Federn und flauschigem Kragen |
| ![](docs/bilder/tupfer.png) | **Tupfer**, Giraffe | verträumt, im Malerkittel voller Farbkleckse, mit Pinsel hinterm Ohr |
| ![](docs/bilder/schnueffel.png) | **Schnüffel**, Ameisenbär | neugierig, im Laborkittel mit Kopflupe |
| ![](docs/bilder/kringel.png) | **Kringel**, Chamäleon | neugierig, mit Kamera und Ringelschwanz |

![Sashas Muster-Leinwand im Browser: ein Kirschblütenzweig, 32 × 32 Punkte in Kartenfarben](docs/bilder/muster.png)

### Version 0.9: Lindengasse

![Die Lindengasse von Süden: Bahnhof am Bach, Lindenplatz mit der alten Linde, Gretas Ballonwiese](docs/bilder/lindengasse.png)

| Bereich | Was es kann |
|---|---|
| **Die Gasse** | Eine Einkaufsstraße für alle in einer eigenen Welt, die das Plugin selbst anlegt und bebaut: eine gepflasterte Gasse mit Linden, Laternen, Blumenkästen und Bänken, der Lindenplatz mit der alten Linde und einem Brunnen, Bahnhof, Bach, Wald und Gretas Ballonwiese. Hin geht es über jeden Fahrplan oder mit `/pfote lindengasse`. Die Häuser sind Baupläne in `lindengasse.yml`. |
| **Wer wann da ist** | Zara kommt an zwei Tagen pro Woche, für alle dieselben. Elio hält von 13 bis halb drei Mittagsschlaf. Was los ist, steht am Schwarzen Brett, am Wagen und auf der Tafel vor dem Café. |
| **Wilmas Imkerei** | Bienenkästen für die eigene Stadt. Sie füllen sich über Nacht mit Honig: mehr bei vielen Blüten, weniger bei Regen, und im Winter ruhen die Bienen. Sechs Sorten je nach Blütenfarbe ringsum, von Löwenzahn- bis Waldhonig. Jede Woche bestellt Wilma ein paar Gläser einer Sorte und zahlt gut dafür. |
| **Zaras Schatzkarten** | Eine Karte der eigenen Stadt mit einem Kreuz. In der Hand verrät sie „kalt … warm … heiß“, gegraben wird mit der Schaufel. In der Truhe liegt ein Stück aus dem Möbelset Fernweh, das es nur so gibt, ein Beutel Eicheln oder etwas „fast Echtes“, etwa ein Drachenei, das ein bemalter Kiesel ist. |
| **Sashas Atelier** | Zwölf Accessoires für den Kopf mit eigenen 3D-Modellen: Hüte, Mützen, Brillen, Ohrenreifen und ein Blumenkranz, aufgesetzt wie ein Helm. Dazu Porträts von Nachbarn, mit denen man beste Freunde ist, als Bild für die Wand. |
| **Café Gemächlich** | Elio, ein Faultier, macht acht Getränke, die eine Weile lang sanft wirken: schneller laufen, Fische beißen schneller, Nachbarn plaudern lieber, im Dunkeln sehen und mehr. Vier gibt es immer, eins je Jahreszeit. Jeder zehnte Becher geht aufs Haus, und Elio merkt sich „das Übliche“. |
| **Neue Möbel** | Zwei Sets, die es nur in der Gasse gibt: Imkerei (Bienenkasten, Bienentränke, Wabenlampe) und Fernweh (Kofferstapel, Fernrohr, Weltkarte, Seekiste, Kompassteppich, Lampion). Zusammen 48 Möbel in zehn Sets. |

![Die zwölf Accessoires aus Sashas Atelier](docs/bilder/accessoires.png)

Die neue Figur:

| | Figur | Rolle |
|---|---|---|
| ![](docs/bilder/elio.png) | **Elio**, Faultier | Café Gemächlich: Getränke zum Mitnehmen, ganz in Ruhe, mittags ein Schläfchen |

### Version 0.8: Mehr Nachbarn

| Bereich | Was es kann |
|---|---|
| **Neue Nachbarn** | Zwölf neue Furry-Nachbarn, zusammen 24. Jeder der sechs bisherigen Charaktere bekommt Zuwachs, und zwei Charaktere sind neu: **verträumt** (schaut in die Wolken, bleibt bis tief in die Nacht wach, freut sich über Musik, Glitzer und Kerzen) und **neugierig** (will wissen, wie alles funktioniert, und freut sich sogar über Krempel aus dem Fluss). Über ihren Köpfen glitzert es oder fliegen Buchstaben, wenn sie nachdenken. |
| **Lieblingsmöbel** | Jeder Nachbar bringt ein Möbelstück mit, das im Häuschen steht: Brösel einen Ohrensessel, Flitz eine Standuhr, Schnuppe einen Globus auf dem Tisch. Ein Rechtsklick, und es steht im eigenen Möbelkatalog. Lampen gehen aus, solange der Nachbar schläft. |
| **Erinnerungen** | Nachbarn erzählen noch Tage später von einem Geschenk, über das sie sich sehr gefreut haben, oder von einem erfüllten Wunsch („Ich muss immer noch an den Hecht von neulich denken.“). |
| **Lieblingswörter** | Ab „gute Freunde“ fragt ein Nachbar ab und zu nach einem neuen Lieblingswort: drei Vorschläge aus einer Liste von 40, oder alles bleibt, wie es ist. Das Wort taucht danach in Gesprächen, Gedanken und Briefen auf. |
| **Weiterziehen** | Ist die Stadt voll, möchte manchmal jemand weiterziehen. Die Gründer:in entscheidet: bleiben lassen, ziehen lassen oder erst nachdenken. Zum Abschied kommt ein Brief mit dem Lieblingsmöbel, und wer bei jemand anderem ein neues Zuhause findet, schickt eine Postkarte. Das Grundstück wird frei für jemand Neues. |

Die neuen Nachbarn:

| | Nachbar | Charakter |
|---|---|---|
| ![](docs/bilder/tuempel.png) | **Tümpel**, Wasserschwein | gemütlich, mit Mandarine auf dem Kopf und Badelatschen |
| ![](docs/bilder/kraxl.png) | **Kraxl**, Steinbock | sportlich, klettert mit Seil, Gurt und Kreidebeutel |
| ![](docs/bilder/scholle.png) | **Scholle**, Walross | grummelig, mit Schiffermütze und Gummistiefeln |
| ![](docs/bilder/fabrice.png) | **Fabrice**, Pinguin | schick, mit Baskenmütze und roter Fliege |
| ![](docs/bilder/quirl.png) | **Quirl**, Quokka | fröhlich, lacht immer, mit Hibiskusblüte |
| ![](docs/bilder/salbei.png) | **Salbei**, Koala | fürsorglich, mit Kräuterzweig und Zopfmuster-Strickjacke |
| ![](docs/bilder/wolke.png) | **Wolke**, Okapi | verträumt, im Wolkenpulli, sagt gern „irgendwann“ |
| ![](docs/bilder/tau.png) | **Tau**, Axolotl | verträumt, mit rosa Kiemen und Minzpulli |
| ![](docs/bilder/schnuppe.png) | **Schnuppe**, Fledermaus | verträumt, mit Mond und Sternen auf dem Pulli |
| ![](docs/bilder/linse.png) | **Linse**, Erdmännchen | neugierig, mit Fernglas und Lupe |
| ![](docs/bilder/fibel.png) | **Fibel**, Schnabeltier | neugierig, mit Goldbrille und Bleistift |
| ![](docs/bilder/knobel.png) | **Knobel**, Biber | neugierig, mit Zollstock und Fragezeichen-Pulli |

### Version 0.7: Eigene Möbel

![Alle Möbel in ihren Sets (seit Version 0.9 sind es 48 in zehn Sets)](docs/bilder/moebel.png)

| Bereich | Was es kann |
|---|---|
| **Möbel** | 39 eigene Möbel mit 3D-Modellen in acht Sets: Kirschgarten, Waldhütte, Strandhaus, Bücherstube, Landküche, Grünzeug, Teppiche sowie Wand und Decke. Stühle, Sofa, Bett, Tische, Regale, Herd, Pflanzen, Bilder, Uhren und Lampen. |
| **Einrichten** | Möbel in die Hand nehmen, hinschauen, rechtsklicken: Sie stehen auf dem Blockraster, drinnen und draußen. Ein grüner oder roter Umriss zeigt vorher, ob es passt. Kleines kommt auf Tische und Regale, Teppiche liegen unter den Möbeln, Bilder hängen an der Wand und Lampen an der Decke. Schleichen und rechtsklicken dreht, ein Linksklick packt ein. |
| **Benutzen** | Auf Stühle, Sessel, Sofa, Bett und Liegestuhl setzen, Lampen, Laternen und den Kaminofen an- und ausschalten (mit echtem Licht), an der Standuhr die Uhrzeit ablesen, im Bücherregal blättern und den Globus drehen, bis er auf eine Stadt zum Besuchen zeigt. |
| **Momos Möbelecke** | Momo verkauft in ihrer Möbelecke jeden Tag acht Möbel. Zum Start liegen ein Baumstammhocker und eine Sturmlaterne im Umzugsgeschenk. |
| **Möbelkatalog** | Was man einmal gekauft, aufgestellt oder eingepackt hat, steht im Katalog, dazu alles, was man sich in anderen Städten abgeguckt hat. Mit `/pfote katalog` bestellt man nach: Momo baut es, und Otto bringt das Paket mit der nächsten Post. |
| **Bedrock** | Dieselben Modelle als eigene Bedrock-Blöcke über Geyser (mit Floodgate). |

### Version 0.6: Stadtprojekte als Gründer:in

| Bereich | Was es kann |
|---|---|
| **Stadttafel** | Am Dorfplatz jeder Stadt steht eine Tafel mit Stadtname, Pfoten, Charta und Baustelle. Ein Rechtsklick öffnet die Stadtmappe mit Stadtbericht, Bauprojekten, Charta und allen Bauwerken. |
| **Bauprojekte** | 15 Bauwerke von der Laterne über Parkbank, Ziehbrunnen und Holzbrücke bis zu Springbrunnen, Musikpavillon, Steinbrücke, Windmühle, Leuchtturm und Pfotendenkmal. Die Gründer:in holt sich bei Bruno ein Bauschild und steckt die Baustelle ab; grüne Funken zeigen, wo es passt, und die Vorderseite zeigt zur Gründer:in. |
| **Spenden** | An der Spendenkasse geben alle Eicheln dazu, Freunde und Gäste auch. Ist alles bezahlt, baut Bruno über Nacht, und am nächsten Morgen steht das Bauwerk mit einer Stiftertafel. Wegweiser zeigen Bahnhof, Platz, Strand und Haus. |
| **Stadt-Charta** | Eine Regel für die ganze Stadt, immer genau eine: Fundgrube (mehr Erdhügel), Anglerglück (Fische beißen schneller), Gute Nachbarschaft (mehr Freundschaft), Fleißige Hände (Bauprojekte 10 % billiger) oder Wildblumen (Blumen säen sich aus). Sie gilt ab dem nächsten Tag. |
| **Stadtbericht** | Jeden Morgen zählt Mira Bäume, Blumen, liegen gebliebenes Treibgut und Bauwerke und vergibt 1 bis 5 Pfoten. Im Gespräch kommentiert sie den Bericht und gibt einen Tipp. Mehr Pfoten schalten größere Projekte frei, und bei 4 und 5 Pfoten schreibt sie einen Brief. |
| **Treibgut** | Fluss und Meer spülen jeden Tag Seetang, alte Stiefel und Dosen an. Wer aufräumt, hält die Stadt ordentlich. |

### Version 0.5: Post und Feste

| Bereich | Was es kann |
|---|---|
| **Briefkasten** | Vor jedem Haus steht ein Briefkasten. Wartet Post darin, brennt obendrauf eine rote Kerze. Ein Rechtsklick öffnet ihn: Briefe kommen als Bücher heraus, und was beiliegt, gleich mit. |
| **Otto und die Post** | Briefe schreibst du in ein Buch mit Feder und gibst sie bei Otto in der Post ab: an Freunde, an andere Spieler oder an deine Nachbarn. Ein Geschenk kann beiliegen. Otto fliegt dreimal am Tag, sonntags einmal. Manchmal kommt er eine Runde später, weil er unterwegs etwas Glänzendes anschauen musste. |
| **Briefe der Nachbarn** | Nachbarn antworten auf deine Briefe, und ein Brief am Tag bringt einen Freundschaftspunkt. Nach einem schönen Geschenk schreibt manchmal jemand zurück und legt ein kleines Dankeschön bei. |
| **Feste** | Das Kirschblütenfest (rosa Blüten in der Luft), das Laternenfest am 11. November (alle tragen Laternen, die Nachbarn treffen sich auf dem Platz), der Winter-Geschenketag am 24. Dezember und das Neujahrsfeuerwerk mit Countdown. Zu jedem Fest gibt es eine Ankündigung, Briefe mit Geschenken und eigene Begrüßungen. Die Termine stehen in `feste.yml`. |
| **Geburtstage** | Mit `/pfote geburtstag 24.12.` trägst du deinen Geburtstag ein. An dem Tag gratulieren die Figuren, Mira schickt einen Kuchen, und Nachbarn, die dich kennen, schreiben dir. Auch die Nachbarn haben Geburtstag, und ein Geschenk bringt dann zwei Freundschaftspunkte extra. |

### Version 0.4: Zuhause

![Die acht Hausstufen von vorn und ihre Grundrisse innen](docs/bilder/haeuser.png)

| Bereich | Was es kann |
|---|---|
| **Innenräume** | Die Haustür führt hinein, in ein Zuhause zum Einrichten mit Fenstern, Licht und zwei Lagerfässern. Wände, Boden und Decke sind geschützt. Neu tapezieren geht mit einem einzigen Block (schleichen und rechtsklicken), und schon hat die ganze Wand, der Boden oder die Decke des Zimmers den neuen Look. |
| **Ausbau** | Bruno baut das Haus in sieben Schritten aus: vom Häuschen (7 × 7) übers große Zimmer (11 × 11) bis zu Dachboden, Hinterzimmer, West- und Ostzimmer und Keller. Außen wächst es mit: zweites Stockwerk, Hecken, Vordach, Blumenkästen, Fensterläden. Er baut über Nacht hinter einem Gerüst, und was drinnen steht, bleibt stehen. |
| **Bank** | Penny führt dein Konto: einzahlen, abheben und jeden Monat Zinsen. Den Kredit für den Ausbau zahlst du ohne Zinsen und ohne Frist ab. |
| **Hinsetzen** | Mit leerer Hand auf Treppen und Stufen rechtsklicken; Schleichen zum Aufstehen. |
| **Drinnen** | Im Haus knistert der Kamin statt Vogelgezwitscher und Regen. |
| **Updates** | Neue Dialoge, Figuren und Inhalte kommen bei einem Plugin-Update von selbst dazu. Selbst geänderte Dateien bleiben, wie sie sind, die neue Fassung liegt als `.neu` daneben. Neue Einstellungen werden in `config.yml` ergänzt. |
| **Nach einem Absturz** | Fehlt in der Welt ein Haus, ein Bauwerk oder ein Obstbaum, baut das Plugin es wieder auf. Eine beschädigte Datei überschreibt es nie, ohne vorher eine Kopie aufzuheben. Details: [docs/STADT.md](docs/STADT.md#wenn-in-der-welt-etwas-fehlt). |

Städte aus 0.2 und 0.3 ziehen beim ersten Betreten des Hauses um: Das Häuschen bekommt seine neue
Fassade, und Möbel und Truheninhalt kommen in die Lagerfässer drinnen.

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
| ![](docs/bilder/odette.png) | **Odette**, Pudel | schick, sagt gern „voilà“ |
| ![](docs/bilder/funkel.png) | **Funkel**, Eichhörnchen | fröhlich, mit riesigem Buschschwanz |
| ![](docs/bilder/wuschel.png) | **Wuschel**, Alpaka | fröhlich, im Regenbogen-Poncho |
| ![](docs/bilder/mathilda.png) | **Mathilda**, Schaf | fürsorglich, strickt für alle |
| ![](docs/bilder/linus.png) | **Linus**, Otter | fürsorglich, mit rotem Halstuch |

### Version 0.2: Die eigene Stadt

![Drei zufällige Städte mit den Grundstücken der Nachbarn (orange)](docs/bilder/staedte.png)

| Bereich | Was es kann |
|---|---|
| **Eigene Stadt** | Jeder bekommt seine eigene Stadt mit Wald, Anhöhe, Quelle, Fluss mit zwei Wasserfällen und Brücken, Teichen, Dorfplatz, Strand und Meer. Jede sieht anders aus. Dazu ein Häuschen (zufällige Dach- und Wandfarben) und ein Bahnhof. Beim Betreten des Servers wacht man zu Hause auf. |
| **Reisen und Besuche** | Die Glocke am Bahnhof öffnet den Fahrplan: nach Hause, in die Lindengasse oder zu Freunden. Jeder bestimmt selbst, wer bauen darf (Freunde) und wer zu Besuch kommen darf (Stadttor), beides bei Mira im Rathaus. |
| **Sammeln** | 25 Fische, 26 Insekten und 10 Fossilien, je nach Monat, Uhrzeit, Wetter und Ort. Angeln im Fluss, im Teich und im Meer, Insekten mit dem Kescher fangen, jeden Tag neue Erdhügel zum Ausgraben. Mit Sammelbuch und Größenrekorden. |
| **Eicheln und Läden** | Eigene Währung. Kiko kauft alles an, was man fängt und findet, und verkauft Werkzeug, Laternen und Kleinkram. Juniper hat Blumen und Setzlinge. Die Angebote wechseln täglich. |
| **Museum** | Dr. Tamsin bestimmt Fossilien und nimmt Spenden an. Jede Art wird einmal ausgestellt, mit dem Namen der Person, die sie gespendet hat. |
| **Gemütlich** | Kein Hunger, kein Schaden, keine Monster in den Städten. Ein Umzugsgeschenk zum Start. |
| **Bedrock** | Eigene Gegenstandsbilder über Geyser, alle Menüs als Truhen-Fenster. |

### Version 0.1: Atmosphäre und Figuren

| Bereich | Was es kann |
|---|---|
| **Echtzeit** | Die Spielzeit folgt der echten Uhr. Jeder Spieler kann seine eigene Zeitzone setzen. Der neue Tag beginnt um 5 Uhr. |
| **Jahreszeiten** | Frühling, Sommer, Herbst und Winter, dazu die Kirschblüte vom 1. bis 10. April. Auf Wunsch für die Südhalbkugel gespiegelt. Im Stadtbereich färben sich Gras, Laub, Wasser und Himmel passend (Datapack-Biome), und im Winter fällt Schnee statt Regen. Dort spawnen außerdem keine Monster (und auch keine wilden Tiere). |
| **Wetter** | Deterministische Vorhersage: Alle Spieler sehen dasselbe Wetter. Im Winter schneit es. |
| **Cozy-Musik** | 24 eigene Stundenstücke von „Mitternachtstee“ bis „Gute Nacht, kleine Stadt“, eine Glocke zur vollen Stunde, ruhige Nachtmusik sowie Stücke für Regen und Schnee, für Orte (Laden, Museum, Rathaus, Lagerfeuer …) und für die Ankunft. Zusammen 35 Stücke, gut 62 Minuten. Die Vanilla-Musik ist stumm geschaltet. |
| **Ambiente** | Vögel am Morgen und am Tag, Abendstimmung, Grillen in der Nacht, Regen, Wind, Meer und Fluss (erkennt Wasser in der Nähe), Kaminknistern an Orten. |
| **Dialoge** | Eigene Dialogbox in der Actionbar: Sprechblase, Namensschild, Schreibmaschinen-Text, Brabbelstimmen in fünf Stimmlagen und Antwortauswahl. Auf Bedrock erscheinen die Dialoge als Formulare. |
| **Figuren** | 13 Figuren mit eigenen Skins und über 150 Dialogen. Jede Figur begrüßt passend zu Tageszeit, Jahreszeit, Wetter und Wochentag. Rowan spielt samstagabends am Lagerfeuer. |
| **Ressourcenpaket** | Wird vom eingebauten Webserver ausgeliefert. Es enthält eine eigene Schrift mit Icons, eine aufgeräumte HUD-Anzeige (ohne Herzen, Hunger und Rüstung) und alle Klänge. |

Die Figuren:

| | Figur | Rolle |
|---|---|---|
| ![](docs/bilder/mira.png) | **Mira**, Fennek-Füchsin | Rathaus und Begrüßung neuer Spieler, verliert ständig Akten |
| ![](docs/bilder/kiko.png) | **Kiko**, Roter Panda | Laden: kauft an und verkauft (zusammen mit seiner Schwester) |
| ![](docs/bilder/momo.png) | **Momo**, Roter Panda | Möbelecke: baut Möbel nach dem Katalog, sortiert alles nach Farben |
| ![](docs/bilder/otto.png) | **Otto**, Krähe | Post, sammelt alles, was glänzt |
| ![](docs/bilder/rowan.png) | **Rowan**, Hirsch | Barde am Lagerfeuer |
| ![](docs/bilder/juniper.png) | **Juniper**, Schildkrötenfrosch | Gärtnerei mit Blumen und Setzlingen, spricht sehr langsam |
| ![](docs/bilder/bruno.png) | **Bruno**, Dachs | Handwerker: baut dein Haus aus und gibt Tipps zum Einrichten |
| ![](docs/bilder/tamsin.png) | **Dr. Tamsin**, Gürteltier | Museum: bestimmt Fossilien, nimmt Spenden an, hat Angst vor Käfern |
| ![](docs/bilder/sasha.png) | **Sasha**, Schneeleopardin | Atelier in der Lindengasse: Accessoires, Porträts und Muster |
| ![](docs/bilder/penny.png) | **Penny**, Hamster | Bank: Konto, Zinsen und der Kredit fürs Haus, hortet Sonnenblumenkerne |
| ![](docs/bilder/wilma.png) | **Wilma**, Honigdachs | Imkerei in der Lindengasse: Bienenkästen und die Wochenbestellung |
| ![](docs/bilder/greta.png) | **Greta**, Gans | Fliegt mit dem Heißluftballon von der Lindengasse zur Wolkeninsel |
| ![](docs/bilder/zara.png) | **Zara**, Hyäne | Reisende Händlerin mit Schatzkarten, zwei Tage pro Woche in der Lindengasse |

## Installation auf dem Server

1. **Paper 26.3** mit Java 25 installieren.
2. Die Datei `Pfotenhain-<version>.jar` nach `plugins/` legen und den Server einmal starten.
   Dabei entsteht `plugins/Pfotenhain/` mit `config.yml`, `npcs.yml`, `dialoge/` und den
   Inhaltsdateien (`items.yml`, `kreaturen.yml`, `laden.yml`, `bewohner.yml`, `briefe.yml`,
   `feste.yml`, `projekte.yml`, `moebel.yml`, `lindengasse.yml`, `cafe.yml`).
   - **Sprache:** Englisch ist Standard (Befehle `/paw …`). Für Deutsch in `config.yml`
     `sprache: "de"` eintragen und den Server neu starten. Auf Englisch kommen die englischen Texte
     nach `sprache/en/` dazu.
   - **Update:** Die alte `.jar` durch die neue ersetzen (nicht beide liegen lassen), dazu beide
     Pakete (Schritt 3 und 4). Beim Start bringt das Plugin seine Dateien selbst auf den neuen Stand.
     Was du nicht verändert hast, wird ersetzt. Hast du eine Datei geändert, bleibt sie, wie sie ist,
     und die neue Fassung liegt als `<datei>.neu` daneben. Übernimm daraus, was du brauchst, und lösch
     die `.neu`-Datei. Bis dahin nimmt das Plugin Dialoge und Einträge, die deiner Datei fehlen, aus
     der neuen Fassung. In `config.yml` und `npcs.yml` ergänzt es neue Einstellungen und Figuren
     direkt, deine Werte bleiben. Was es zuletzt mitgeliefert hat, merkt es sich in
     `inhalte-stand.txt`. Fehlt einem alten Ressourcenpaket etwas Neues wie der Dampfzug, steht das
     beim Start im Log. Von 1.0 kommend:
     [Update von 1.0 auf 1.1 oder neuer](#update-von-10-auf-11-oder-neuer).
3. **Ressourcenpaket**: `Pfotenhain-Java.zip` nach `plugins/Pfotenhain/` kopieren.
   - In `config.yml` unter `ressourcenpaket.webserver.oeffentliche-adresse` eintragen, wie
     Spieler den Server erreichen, z. B. `http://mein-server.de:8163`. Den Port 8163 in der
     Firewall öffnen.
   - Alternativ das Paket selbst hochladen (z. B. auf ein CDN) und unter `ressourcenpaket.url`
     eintragen.
   - Der Webserver trägt auch Sashas Muster-Leinwand im Browser. Dafür braucht es die öffentliche
     Adresse und den offenen Port auch dann, wenn das Paket über eine feste URL kommt. Wer keine
     Leinwand möchte, stellt `muster.aktiv: false` ein.
4. **Bedrock (optional)**: Geyser installieren und `Pfotenhain-Bedrock.mcpack` nach
   `plugins/Geyser-Spigot/packs/` legen. Mit **Floodgate** erscheinen die Dialoge als Formulare;
   ohne Floodgate gibt es eine Textfassung im Chat, und die Möbel bleiben unsichtbar. Die
   Zuordnungen für Gegenstände und Möbel kopiert das Plugin selbst nach `custom_mappings/`; danach
   den Server einmal neu starten.
5. Die Figuren stehen von selbst in der Lindengasse, und Mira hat in jeder Stadt ihr Rathaus. Nur wer
   die Lindengasse abschaltet (`lindengasse.aktiv: false`), stellt sie mit `/pfote npc setzen <id>`
   auf (`/pfote npc liste` zeigt alle).
6. Orte mit eigener Musik anlegen, z. B. ein Lagerfeuer mit 12 Blöcken Radius:
   `/pfote ort setzen lagerfeuer 12 lagerfeuer`. Uhrzeit, Wochentag und Ambiente stellst du
   danach in `config.yml` ein und lädst mit `/pfote neuladen` neu.
7. Jahreszeiten-Farben für die Stadt einschalten, z. B. 200 Blöcke um die Mitte:
   `/pfote jahreszeiten bereich 200`. Dabei werden die Biome in diesem Bereich **dauerhaft**
   ersetzt. Nimm deshalb nur den Stadtbereich und nicht eine ganze Survival-Welt.
8. Die Stadtwelt, die Lindengasse und die Wolkeninsel legt das Plugin selbst an; diese Welten dürfen
   nicht von Multiverse geladen werden. Das Museum in der Lindengasse hat seine Ausstellungswände
   schon. Details: [docs/STADT.md](docs/STADT.md).

Neue Spieler werden beim ersten Betreten automatisch von Mira begrüßt. Sie bietet ihnen auch gleich
eine eigene Stadt an.

### Update von 1.0 auf 1.1 oder neuer

1. **Sichern.** Server stoppen und den ganzen Serverordner kopieren, mindestens die Welten samt
   `plugins/Pfotenhain/`. Zurück auf 1.0 geht es nur mit dieser Sicherung.
2. **Dateien tauschen.** `Pfotenhain-1.0.0.jar` löschen und `Pfotenhain-1.2.0.jar` einlegen. Dazu gehören
   die neuen Pakete: `Pfotenhain-Java.zip` nach `plugins/Pfotenhain/`, `Pfotenhain-Bedrock.mcpack` nach
   `plugins/Geyser-Spigot/packs/`. Mit dem alten Java-Paket sind die Gespräche nicht lesbar, und
   Menüsymbole, Dampfzug, 3D-Tiere, Tapeten und Laternen fehlen.
3. **Sprache wählen.** Ab 1.1 ist Englisch der Standard, auch nach einem Update. Wer bei Deutsch bleiben
   möchte, schreibt vor dem ersten Start `sprache: "de"` in `config.yml`; die Befehle heißen dann weiter
   `/pfote …`. Später geht es auch, dann aber mit einem Neustart.
4. **Starten.** Mit Geyser danach einmal neu starten, damit Bedrock die neuen Zuordnungen sieht.

Das ändert sich in der Welt:

- **Die Lindengasse wird zum Zentrum.** Alle Figuren ziehen dorthin um und bringen Laden, Post, Bank und
  Museum mit; was ihr schon gespendet habt, hängt dort gleich an der Wand. Dafür entstehen beim ersten
  Start neue Häuser, und ein paar alte Bäume verschwinden. Was jemand an den Häusern der Gasse von Hand
  geändert hat, geht dabei verloren. Euer altes Dorf bleibt stehen, samt seinen Musik-Orten in
  `config.yml`, ist aber kein Reiseziel mehr, und die Museumswände dort bleiben leer.
- **Eure Städte behalten ihre Landschaft** und alles, was ihr gebaut habt. Bei der nächsten Ankunft kommt
  das Rathaus dazu, die Häuschen der Nachbarn werden neu gebaut (mit Zimmer, Klingel und Schild), und
  sobald die Gründer:in selbst da ist, auch die Obstwiese. Haine, Wiesen, Trampelpfade und der
  Gründungsbaum gehören zu neuen Städten; nur das grünere Gras sehen alle. Auch die Stadtwahl mit Karte
  und die ersten Schritte erlebt nur, wer noch keine Stadt hat. Alles von Anfang an sehen alle auf einem
  neuen, leeren Server: Paper, die drei Dateien und eure `config.yml` genügen.
- **Draußen baut man nur noch Eigenes ab**, auch alles, was ihr in 1.0 gebaut habt. Den Boden und die
  Landschaft gräbt niemand mehr um (`staedte.freies-bauen: true` erlaubt es wieder).
- **Gegenstände und Schilder** ziehen in der eingestellten Sprache nach: Gegenstände beim Betreten des
  Servers, beim Aufheben und sobald man ihre Truhe öffnet, Schilder nach dem Start. Briefe und alte
  Tagebucheinträge bleiben, wie sie geschrieben wurden. Fische und Insekten stapeln sich nicht mehr; alte
  Stapel bleiben, bis man sie verkauft, spendet oder teilt.
- **Name, Stadttor und Freunde** stellt die Gründer:in jetzt bei Mira im Rathaus ein statt mit Befehlen.
- **Geänderte Dateien:** Wer `lindengasse.yml` angepasst hat, übernimmt mindestens den `bahnhof` aus
  `lindengasse.yml.neu`, sonst fehlt Mira dort.

## Befehle

| Befehl | Wer | Was |
|---|---|---|
| `/pfote zeit` | alle | Uhrzeit, Wochentag, Jahreszeit, Wetter, nächste Wetteränderung und was aus Elios Café gerade wirkt |
| `/pfote musik` · `an` · `aus` | alle | Zeigt, was gerade läuft; Musik an- oder ausschalten |
| `/pfote ambiente an` · `aus` | alle | Umgebungsgeräusche an- oder ausschalten |
| `/pfote hud an` · `aus` | alle | Das Brettchen mit Uhrzeit, Tag und Eicheln oben in der Mitte ein- oder ausblenden |
| `/pfote zeitzone <Zone>` · `zuruecksetzen` | alle | Eigene Zeitzone, z. B. `Europe/Vienna` |
| `/pfote pack` | alle | Ressourcenpaket erneut senden |
| `/pfote stadt` · `gruenden` | alle | Infos zur eigenen Stadt; Stadt gründen |
| `/pfote heim` · `/pfote lindengasse` · `/pfote besuchen <Name>` | alle | Reisen (mit dem Dampfzug an den Bahnhof des Ziels) |
| `/pfote geldbeutel` · `/pfote sammlung` | alle | Eicheln (mit Konto und Kredit); Sammelbuch mit Fischen, Insekten und Fossilien |
| `/pfote haus` | alle | Dein Haus (Stufe, Zimmer, nächster Ausbau), dein Konto und der Kredit |
| `/pfote bewohner` | alle | Die Nachbarn der Stadt, in der du stehst (sonst deiner), mit euren Freundschaftsherzen |
| `/pfote post` | alle | Wie viele Briefe warten und wann Otto das nächste Mal kommt |
| `/pfote fest` | alle | Die Feste im Jahr und welches gerade läuft |
| `/pfote geburtstag TT.MM.` | alle | Deinen Geburtstag eintragen (einmal; ohne Datum: zeigt ihn) |
| `/pfote katalog` | alle | Dein Möbelkatalog: alles nachbestellen, was du schon kennst |
| `/pfote tagebuch` | alle | Dein Tagebuch aufschlagen (ist es weg, gibt es ein neues) |
| `/pfote wettbewerb` | alle | Riesenkürbis, Glühwürmchen-Nacht und Naturtag: Termine, dein Kürbis, deine Punkte und wer vorn liegt |
| `/pfote club` | alle | Der Sternenkeller: wann er offen hat, und wenn er offen ist, bis wann und wer gerade tanzt |
| `/pfote melden` · `melden <Name> [was los ist]` | alle | Dem Team Bescheid sagen, über eine Person oder ein Muster (Menü oder direkt mit eigenen Worten) |
| `/pfote muster` | alle | Dein Musterheft: neue Muster, drucken, bearbeiten, teilen, löschen; von dort ins Musterbuch |
| `/pfote stadt mappe` · `projekte` · `charta` · `bericht` · `bauwerke` | alle | Stadtmappe, Baukatalog, Stadt-Charta, Stadtbericht oder die fertigen Bauwerke der Stadt, in der du stehst (sonst deiner) |
| `/pfote musik liste` · `spiele <stück>` · `auto` | Admin | Stücke anhören (`spiele club` spielt die Disco-Reihe), zurück zur Automatik |
| `/pfote dialog <id>` | Admin | Dialog zum Testen starten |
| `/pfote npc liste` · `setzen <id>` | Admin | Figuren anzeigen und platzieren (nur ohne Lindengasse nötig) |
| `/pfote baumodus` | Admin | Schutz für dich aus und wieder an: Im Baumodus veränderst du alles, auch Nachbarhäuser, Rathaus und Lindengasse |
| `/pfote ort setzen <id> <radius> <musik>` | Admin | Ort mit eigener Musik anlegen (ein Stück oder die Reihe `club`) |
| `/pfote jahreszeiten` · `bereich <radius>` | Admin | Stand der Jahreszeiten-Farben; Bereich um dich herum festlegen |
| `/pfote museum wand <art>` | Admin | Ausstellungswand fürs Museum einrichten (nur ohne Lindengasse) |
| `/pfote bewohner liste` · `einziehen [id]` · `ausziehen <id>` · `umzug <id>` | Admin | Alle Nachbarn; jemanden (bestimmten) in die Stadt ziehen lassen, in der du stehst; ausziehen lassen (das Häuschen wird abgerissen, ohne Abschiedsbrief); jemanden die Gründer:in gleich nach einem Umzug fragen lassen (ohne ihr Ja zieht niemand aus) |
| `/pfote post zustellen` · `briefkasten` | Admin | Alle Briefe, die unterwegs sind, sofort zustellen; den eigenen Briefkasten von überall öffnen |
| `/pfote fest test <id>` | Admin | Ein Fest zehn Minuten lang ausprobieren (Briefe dazu einmal im Jahr) |
| `/pfote wettbewerb probe` · `wachsen <tage>` · `auswerten` | Admin | Probelauf: ein Samen, der auch außerhalb der Saat aufgeht; den eigenen Kürbis um so viele gegossene Tage wachsen lassen; Wettbewerbe und Probeläufe gleich auswerten (mit Briefen). Wiegen und Freilassen gehen in der Probe mit `/pfote fest test kuerbiswiegen` bzw. `gluehwuermchennacht`; nichts davon zählt für den echten Wettbewerb |
| `/pfote wettbewerb naturtag [angeln\|krabbeln]` | Admin | Einen Naturtag 20 Minuten lang zur Probe laufen lassen (ohne Art ein Angeltag): Fänge zählen, die Siegertafel zeigt den Stand. `/pfote wettbewerb auswerten` beendet ihn gleich; die Briefe mit den Pokalen kommen wie echt |
| `/pfote club probe` · `zu` | Admin | Den Sternenkeller 30 Minuten zur Probe öffnen; ihn jetzt zumachen (ein regulärer Abend ist dann für heute vorbei) |
| `/pfote geburtstag TT.MM. <Spieler>` | Admin | Den Geburtstag von jemandem setzen oder ändern |
| `/pfote haus stufe <1–8>` · `fertig` · `rein` | Admin | Das Haus der Stadt, in der du stehst, sofort auf eine Stufe bringen; Brunos Baustelle fertig bauen; hineingehen |
| `/pfote stadt bauen` · `zaehlen` · `treibgut` · `tafel` · `regel <id>` | Admin | In der Stadt, in der du stehst: Baustelle sofort fertig bauen; Mira nachzählen lassen; Treibgut anspülen; Stadttafel aufstellen; eine Charta-Regel sofort gelten lassen |
| `/pfote lindengasse liste` · `bauen [haus]` | Admin | Die Häuser der Lindengasse; ein Haus (oder alle) nach `lindengasse.yml` neu bauen |
| `/pfote wolkeninsel` · `probeflug` | Admin | Wer gerade auf welcher Wolkeninsel ist; sofort allein hinfliegen, ohne Preis und Tagesgrenze |
| `/pfote meldungen` · `liste` · `erledigt <Nummer>` | Admin | Offene und erledigte Meldungen (Menü, in der Konsole als Liste); eine Meldung erledigen, Mira bedankt sich per Brief |
| `/pfote muster pruefen` · `liste` · `ansehen <id>` · `freigeben <id>` · `ablehnen <id>` · `entfernen <id>` | Admin | Geteilte Muster prüfen: Link zur Prüfliste im Browser; wartende Muster im Chat; eine Vorschau-Karte nehmen; ins Musterbuch lassen oder nicht (Sasha schreibt der Person); ein Muster ganz löschen, alle Karten davon werden leer |
| `/pfote moebel geben <id> [Anzahl]` · `alle` · `zaehlen` · `pruefen` | Admin | Ein Möbel nehmen; von jedem eines (alle kommen in den Katalog); die Möbel der Stadt zählen, in der du stehst; Möbel, die nicht mehr stehen können, in die Lagerfässer räumen |
| `/pfote eicheln <Spieler> <Anzahl>` · `item <id>` · `laden <id>` · `verkaufen` | Admin | Zum Testen: Eicheln, Gegenstände, Läden |
| `/pfote neuladen` | Admin | Konfiguration, Figuren, Dialoge und Texte neu laden. Wird irgendwo gerade noch gebaut oder gezählt, wartet der Befehl, bis das fertig ist |

Die Kurzform `/pf` funktioniert auch. Admin heißt: Berechtigung `pfotenhain.admin` (standardmäßig OPs).
Auf Englisch (Standard) heißen die Befehle `/paw …` mit englischen Wörtern, etwa `/paw home`,
`/paw lane` oder `/paw town folder`; `/paw` allein zeigt die wichtigsten.

**Rathaus:** Mit Mira im Rathaus am Dorfplatz reden oder ein Schild darin rechtsklicken. Die
Gründer:in benennt dort die Stadt um, stellt das Stadttor, trägt Freunde ein oder aus und sieht nach
den Nachbarn; Gäste sehen, wer hier wohnt, und blättern in der Stadtmappe.

**Post:** Rechtsklick auf den Briefkasten vor deinem Haus öffnet ihn. Zum Schreiben ein Buch mit
Feder beschreiben (bis zu fünf Seiten), in die Hand nehmen und mit Otto reden.

**Stadtprojekte:** Rechtsklick auf die Stadttafel am Dorfplatz öffnet die Stadtmappe. Unter
„Bauprojekte“ gibt Bruno dir ein Bauschild; damit in der Hand auf den Boden zeigen und
rechtsklicken. Gespendet wird mit Rechtsklick auf die Spendenkasse an der Baustelle.

**Im Haus:** Mit einem Block oder einer Tapete aus Brunos Tapetenregal in der Hand schleichen und auf
Wand, Boden oder Decke rechtsklicken, schon ist neu tapeziert. Mit leerer Hand auf eine Treppe oder Stufe rechtsklicken, um dich zu setzen.

**Möbel:** Ein Möbel in die Hand nehmen und hinschauen: Der Umriss zeigt, wo es hinkommt (grün heißt,
es passt). Rechtsklick stellt es auf, Schleichen und Rechtsklick dreht es, ein Linksklick packt es
ein. Ein Rechtsklick auf ein aufgestelltes Möbel setzt dich hin, schaltet das Licht oder zeigt Uhr,
Buch oder Globus.

**Muster:** Eine gedruckte Muster-Karte in einen Rahmen setzen; der Rahmen wird dabei unsichtbar.
Wer beim Einsetzen schleicht, behält ihn.

**Lindengasse:** Ein Rechtsklick auf den eigenen Bienenkasten erntet den Honig (sonst zeigt er, was
die Bienen gerade sammeln). Die Schatzkarte in die Hand nehmen und auf die Anzeige über der Leiste
achten; bei „Glühend heiß!“ mit der Schaufel graben. Ein Accessoire setzt du mit Rechtsklick auf, ein
Getränk trinkst du mit gedrückter rechter Maustaste.

**Steuerung im Gespräch (Java):** Rechtsklick auf eine Figur oder einen Nachbarn startet das Gespräch.
Ein Geschenk hältst du dabei einfach in der Hand.
Leertaste, Linksklick oder Schleichen blättern weiter, W/S oder das Mausrad wählen eine Antwort.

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
- Die Sprache gilt für den ganzen Server, nicht für einzelne Spieler. Briefe, die schon im Briefkasten
  liegen, und alte Tagebucheinträge bleiben in der Sprache, in der sie geschrieben wurden.
- Version 1.0 haben Menschen auf einem echten Server gespielt. Version 1.1.1 ist auf einem echten
  Paper-26.3-Server geprüft, mit bis zu zwei Testspielern gleichzeitig: Gründen, Reisen, Gespräche, Läden,
  Post, Angeln, Insekten, Haus, Nachbarn, Stadtprojekte, Feste, Wettbewerbe, Sternenkeller, Wolkeninsel,
  Muster, Melden, Schutz und das Update von 1.0.0 und 1.1.0. Für 1.2.0 kamen dort die neuen Menüs, Gespräche und
  das Brettchen dazu und das Update von 1.1.1. Außerdem laufen 694 automatische Tests (was sie
  prüfen, steht in [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md#tests)). Der Testspieler ist ein Programm ohne
  Bild und Ton: Wie alles aussieht, klingt und sich anfühlt, muss sich beim Spielen zeigen. Mit vielen
  Leuten gleichzeitig, bei hohem Ping und mit Bedrock sind 1.1 und 1.2 noch nicht gespielt worden.
- Meer und Fluss aus der Richtung des Wassers gibt es nur auf Java; Bedrock hört das Rauschen in
  Stereo. Einen laufenden Klang kann der Server nicht leiser drehen, nur stoppen. Die Musik wechselt
  deshalb auf einer Taktgrenze mit Ausklang statt mit einer Überblendung.
- Stürzt der Server ab, baut das Plugin beim nächsten Besuch wieder auf, was einer Stadt an Häusern,
  Bauwerken und Obstbäumen fehlt. Was jemand selbst gesetzt oder in Truhen gelegt hat, kommt nur mit
  einer Sicherung der Welt zurück.
- Das Haus ist von außen eine Hülle: Durch die Fenster sieht man Vorhänge, nicht die eingerichteten
  Zimmer. Die liegen tief darunter, und die Haustür bringt einen hinein. Bei den Häuschen der Nachbarn
  ist es genauso; dafür leuchten die Fenster so hell, wie drinnen Licht brennt.
- Hinsetzen, Tapezieren, Briefe schreiben, das Abstecken von Bauprojekten und das Aufstellen von
  Möbeln (die Vorschau sind dort farbige Funken) sind mit Bedrock-Spielern noch nicht ausprobiert.
  Bedrock kennt Bücher mit Feder auch; ob Geyser den Text sauber herüberreicht, ist noch nicht geprüft.
- Möbel auf Bedrock: Ohne Floodgate erkennt das Plugin Bedrock-Spieler nicht, und sie sehen die Möbel
  nicht (stoßen aber an sie). Steht ein Möbel auf einem Teppich, fehlt auf Bedrock das Stück Teppich
  darunter. Echte Notenblöcke mit einem Kopf darauf oder mit Trompetenklang können für
  Bedrock-Spieler wie ein Möbelstück aussehen, wenn sie zufällig dieselbe Tonhöhe haben.
- Möbel gehen nur in den Städten, nicht in der Lindengasse. Jedes Möbel braucht ein Item-Display und eine
  Klickfläche pro Block, deshalb stehen höchstens 400 in einer Stadt (`moebel.hoechstens`).
- Die Freundschaft gilt pro Nachbar, nicht pro Stadt: Wohnt Brösel auch in einer befreundeten Stadt,
  kennt Brösel dich dort schon. Für Erinnerungen und bekannte Geburtstage gilt dasselbe. Ein beigebrachtes Lieblingswort gilt
  dagegen nur in der Stadt, in der man es beigebracht hat, und zieht bei einem Umzug mit.
- Umzüge laufen nur, während die Gründer:in in der eigenen Stadt ist: Die Frage kommt beim nächsten
  Gespräch, der Auszug am Tag nach dem Ja beim nächsten Besuch. Eine Postkarte kommt nur, wenn der
  Nachbar innerhalb von zwei Wochen in einer anderen Stadt auf demselben Server einzieht; auf Servern
  mit wenigen Städten bleibt sie deshalb oft aus.
- Die Lindengasse gibt es einmal für alle. Zaras Tage und Elios Mittagsschlaf richten sich nach der
  Uhr des Servers, nicht nach der eigenen Zeitzone. Von Hand Gebautes an einem Haus der Gasse geht
  verloren, sobald das Haus nach einer Änderung an `lindengasse.yml` neu gebaut wird.
- Bienenkästen zählen die Blüten ringsum nur, wenn jemand sie anklickt oder ihr Chunk am Morgen
  geladen ist. Neue Blumen wirken deshalb manchmal erst nach dem nächsten Besuch.
- Die Wirkung eines Getränks läuft nach der Uhr ab, auch während man offline ist. Accessoires,
  Getränke, Schatzkarten und Porträts sind mit Bedrock-Spielern noch nicht ausprobiert.
- Ein Ausflug zur Wolkeninsel überdauert keinen Neustart: Beim Herunterfahren landen alle wieder in
  der Lindengasse, und wer noch auf den Abflug wartet, bekommt die Eicheln zurück. Die Wolkeninsel
  braucht die Lindengasse, denn dort steht Gretas Ballon. Auf Bedrock sind der Flug und die Farben des
  Inselbioms noch nicht ausprobiert.
- Hausbesuche: Gäste gehen um Möbel herum, die einen Block belegen, aber über Teppiche und kleine Dinge
  ohne Barriere hinweg. Ist ein Zimmer ganz zugestellt, lassen sie es aus; ohne Weg in ein anderes
  Zimmer springen sie hinüber wie auf der Leiter. Ein Besuch überdauert keinen Neustart und endet,
  wenn die Stadt einschläft (niemand mehr da); die Einladung für den Tag ist dann verbraucht.
- Tagebuch: Was vor Version 1.0 passiert ist, steht nicht als Eintrag darin. Für die Kapitel zählen
  Sammlung, Rekorde, Freundschaften, Möbelkatalog und Ballonfahrten aber rückwirkend, Feste und Briefe
  erst ab 1.0. Ins Buch passen 50 Seiten; werden es mehr, stehen die neuesten Einträge darin (der
  Spielstand merkt sich 250). Auf Bedrock wird das Buch frisch beschrieben, sobald man es in die Hand
  nimmt; mit Bedrock-Spielern ist das noch nicht ausprobiert.
- Wettbewerbe: Ausgewertet wird zwölf Stunden nach dem Ende des Fests (Serverzeit), damit auch
  Spieler in anderen Zeitzonen ihr Fest haben; wer erst danach zur Waage kommt, ist zu spät. Ein
  Riesenkürbis, der nicht gewogen wurde, bleibt als Deko stehen. Die Lichter der Glühwürmchen-Nacht
  sind Partikel, die Glühwürmchen fliegen nicht als Tiere herum.
- Naturtage: Der Tag gilt nach der Uhr des Servers von 5 Uhr früh bis 5 Uhr am nächsten Morgen, für
  alle gleich. Es zählt jeder Fang in dieser Zeit, ganz gleich, in welcher Stadt oder auf der
  Wolkeninsel. Wer beim Auswerten nicht online ist, findet Brief und Tagebucheintrag beim nächsten
  Besuch.
- Sternenkeller: Die Öffnungszeiten richten sich nach der Uhr des Servers. Das Licht folgt dem Stück,
  das der Server jedem Gast gestartet hat; wie genau es bei hoher Latenz und auf Bedrock im Takt
  bleibt, ist noch nicht ausprobiert. Die Discokugel ist ein ItemDisplay und nur auf Java zu sehen,
  Tanzfläche und Lichtpunkte gibt es auch auf Bedrock. Wer bei Schluss noch drin ist, steht wieder in
  der Gasse (außer im Baumodus).
- Muster: Die Leinwand braucht den offenen Port des Webservers und die öffentliche Adresse in
  `config.yml`. Sie spricht nur HTTP; für HTTPS gehört ein Reverse-Proxy davor. Wer auf Bedrock spielt,
  tippt Adresse und Code im Browser ab, und ob Bedrock den Rahmen dann auch unsichtbar zeigt, ist offen.
  Muster gibt es nur für Rahmen, nicht für Kleidung oder Flaggen.
- Melden: Das Team sieht, wer was wann und wo gemeldet hat, aber keinen Chatverlauf. Einen Chat-Filter
  und Strafen wie Stummschalten bringt Pfotenhain nicht mit.
- Rundflüge: Die Kamera kennt nur, was der Stadtplan bzw. der Plan der Lindengasse kennt. Was dort
  jemand hoch hinaus gebaut hat, sieht sie nicht; über einer frisch gegründeten Stadt steht aber noch
  nichts Eigenes. Bedrock-Spieler sehen nur den Titel; ob das Mitfliegen über Geyser klappt, ist nicht
  geprüft.
- Dampfzug: Er fährt nur für Java-Spieler mit geladenem Ressourcenpaket, und wer ihn ohne Paket
  vorbeifahren sieht, sieht nur Platzhalter. In Städten aus Version 1.0 können Baumkronen über das
  Gleis ragen; der Zug fährt dann durch die Blätter. Am Ende des Gleises verschwindet er in einer
  Dampfwolke statt in einem Tunnel. Wie weich die Fahrt bei hohem Ping wirkt, ist noch nicht ausprobiert.
- Obstbäume: Die Früchte sind Item-Anzeigen mit Klickflächen, deshalb passen höchstens 48 Obstbäume
  in eine Stadt. Auf Bedrock fehlen die Früchte am Baum; gepflückt wird dort über das Laub.
- Bäume fällen: Ein fallender Baum besteht aus höchstens 400 Anzeigen. Bei sehr großen Bäumen fällt
  alles Holz und so viel Laub, wie noch hineinpasst; das übrige Laub verschwindet einfach. Wie der
  Fall bei hohem Ping aussieht, ist noch nicht ausprobiert.
- Wege: Was unter einem Weg lag, merkt sich die Kelle im Chunk. Baut jemand im Baumodus darüber oder
  baut Bruno dort ein Bauwerk, gilt der alte Boden nicht mehr, und die Kelle nimmt dort nichts mehr
  auf. Auf Bedrock ist die Kelle noch nicht ausprobiert.
- Geisterbild: Es gibt es nur auf Java. Bedrock-Spieler sehen beim Abstecken weiter die Funken.
- Natur: Die neue Natur gibt es nur in Städten, die ab Version 1.1 gegründet werden. Alte Städte
  behalten ihre Landschaft, damit neue Chunks zu den schon gebauten passen; nur das grünere Gras
  sehen alle.
- Brettchen: Es ist der Titel einer Bossbar, andere Bossbars stehen darunter. Wer das Ressourcenpaket
  abgelehnt hat, sieht es nicht; Bedrock sieht schlichten Text. Wie es neben den Bossbars anderer
  Plugins aussieht, ist noch nicht ausprobiert.
- Neues Aussehen (1.2): Sprechblase, Menüs, Symbole und Schrift sind aus dem fertigen Paket nachgezeichnet,
  und auf dem Testserver ist geprüft, was der Client geschickt bekommt. In einem echten Minecraft-Fenster hat
  sie noch niemand angesehen. Bedrock zeichnet Menüs und Gespräche selbst und bekommt davon nur die neuen
  Symbole und Gesichter.
- Tapeten: Jedes Muster bemalt einen der elf gewachsten Kupferblöcke für das ganze Paket. Wer auf
  demselben Server auch normale Welten spielt, sieht dort an gewachstem Kupfer (etwa in den
  Prüfungskammern) die Muster. Für Bedrock gibt es eine eigene Geyser-Zuordnung; ausprobiert ist sie
  noch nicht.
- Laternen: Das Licht ringsum ist ein Lichtblock nur zum Schein, der alle Viertelsekunde mitwandert;
  in Wasser und in Blöcken leuchtet nur das Papier. Auf Bedrock ist das noch nicht ausprobiert.
- Wer eine Stadt hat, kann sie noch nicht abgeben oder umziehen. Admins können eine Stadt bisher nur
  in `plugins/Pfotenhain/staedte.yml` löschen (bei gestopptem Server).

## Quellen und Lizenzen

- Schrift in Gesprächen und Menüs: gerendert aus **Zen Maru Gothic Bold** und, für Buchstaben anderer
  europäischer Sprachen, **Rounded M+ 1c Bold** (beide SIL Open Font License 1.1,
  `tools/pack/vendor/OFL-ZenMaruGothic.txt` und `OFL-MPlusRounded1c.txt`).
- Instrumentenklänge der Musik: **MuseScore_General** SoundFont (MIT, Teile gemeinfrei/CC0).
- Alles andere (Kompositionen, Klänge, Stimmen, Icons, Skins, Texte) ist für dieses Projekt
  entstanden. Die Hinweise liegen auch in beiden Paketen unter `LIZENZEN/`.
