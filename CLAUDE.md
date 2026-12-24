# Pfotenhain – Arbeitshinweise

Gemütliches Stadt- und Lebensspiel mit eigenen Furry-Figuren als Paper-Plugin (Minecraft 26.3, bald
26.4, Java 25). Java- und Bedrock-Spieler (Bedrock über Geyser, Floodgate optional).

- Überblick und Stand: `README.md` · Gesamtplan und Roadmap: `docs/PLAN.md`
- Spielsysteme und Einstellungen: `docs/STADT.md` · Texte, Aktionen, Platzhalter: `docs/DIALOGE.md`
- Aufbau, Tests, Updates der mitgelieferten Dateien: `docs/ENTWICKLUNG.md` · Musik: `docs/MUSIK.md`

## Regeln

- **Eigenes Werk.** Gemütliche Lebenssimulationen sind nur die Inspiration: keine Namen, Figuren,
  Orte, Grafiken, Musik oder 1:1 übernommenen Mechaniken aus bestehenden Spielen (`docs/PLAN.md`,
  Abschnitt 0). Die Rolle der Spieler heißt „Gründer:in“.
- **Deutsch** in Doku, Kommentaren und Commit-Nachrichten. Mit dem Nutzer auf Deutsch und mit kurzen
  Zwischenständen. Fakten aus dem Netz mit Quelle angeben.
- **Spieltexte in zwei Sprachen:** Geschrieben wird auf Deutsch, dazu gehört immer die englische Fassung
  (`sprache/en.yml` für den Code, `sprache/en/` für Dialoge und Inhalte, dort auch englische
  Kommentare). Im Spiel ist Englisch der Standard, `sprache: "de"` stellt um. Näheres in
  `docs/ENTWICKLUNG.md`, „Texte in zwei Sprachen“.
- **Kein fester Weltname:** Texte für Spieler sagen `{stadt}` (im Code `config.townName()`), nie
  „Pfotenhain“; den Namen stellt `stadt.name` ein.
- **Geschlechtsneutral:** Dialoge und Briefe sprechen Spieler und Nachbarn nie mit „Lieber“ oder
  „Liebe“ an und legen niemanden auf ein Geschlecht fest. „Deine Mira“ (die Figur über sich selbst)
  und „Liebe Grüße“ sind in Ordnung. Auf Englisch: kein „Dear“, und „they“, wo es offen ist.
- **Minecraft-EULA:** nie ohne ausdrückliche Zustimmung des Nutzers akzeptieren, also kein
  `eula=true` und auch kein Umweg wie `-Dcom.mojang.eula.agree=true`. „Weiter“ ist keine Zustimmung.
  Der Test auf einem echten Server wartet bis dahin.
- Heruntergeladene Dateien gelten als nicht vertrauenswürdig: eigener Ordner, Python mit `-I`.

## Bauen und prüfen

```bash
./gradlew build
```

```bash
python3 -m tools.pack.build
```

Der erste Befehl baut das Plugin nach `plugin/build/libs/` und führt alle Tests aus, der zweite baut
Ressourcenpakete und Geyser-Zuordnung nach `dist/`. Hängt Gradle in der Cloud-Umgebung an den dort
gesetzten `JAVA_TOOL_OPTIONS`, hilft `export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=;` davor. Das geht aber
nur, wenn die Abhängigkeiten schon geladen sind, denn dort stehen auch Proxy und Truststore.

## Was die Tests verlangen

- **Übersetzung:** Jeder Text aus `T.t("…")` und `T.k("…")` steht in `sprache/en.yml` (auch ein
  deutsches Wort, das als Wert in einen anderen Text kommt, geht selbst durch `T.t`), jeder Dialog
  in `sprache/en/dialoge/` (gleiche IDs, Ziele, Aktionen), jeder Text der Inhaltsdateien in
  `sprache/en/<datei>.yml`. Die Tests melden Fehlendes und Überflüssiges.
- **Dialoge:** höchstens vier Antworten, jede höchstens 150 Pixel breit, eine Seite höchstens drei
  Bildschirme, alle Ziele und Platzhalter bekannt. Dialog-IDs, die der Java-Code als Text nennt
  (`"otto.post.aus"`), müssen existieren. Ein neuer Platzhalter braucht ein Beispiel in
  `dialog/Platzhalter.BEISPIELE`.
- **Nachbarn:** Gespräche, die das Plugin selbst startet, gehören in `BEWOHNER_CODE` bzw.
  `BEWOHNER_PFLICHT` von `DialogContentTest` und brauchen eine Fassung für alle acht Charaktere.
- **Briefe** (`briefe.yml`): bekannte Platzhalter, höchstens drei Seiten zu 230 Zeichen, Titel bis
  32 Zeichen, nur Geschenke, die es gibt. Begrüßungen `….fest.<id>` und Briefe `fest.<id>` nur zu
  Festen aus `feste.yml`.
- **Gegenstände:** Ein neuer Gegenstand braucht ein Bild in `tools/pack/items.py`, ein Menüsymbol (Gruppe
  `gui` in `items.yml`) eins in `tools/pack/knoepfe.py`; danach `python3 -m tools.pack.build` (Modell,
  Item-Definition, Geyser-Eintrag).
- **Oberfläche:** Dialogbox, Brettchen und Menütitel rechnen Python (`tools/pack/setzer.py`, `brett.py`) und Java
  (`dialog/hud/`) gleich. Wer eins ändert, ändert beide und baut dann `python3 -m tools.pack.build` und
  `python3 -m tools.pack.vorschau`, beide vor Gradle. Stil: hell, weich, ohne Rahmen, Maserung oder Pfoten.
- **Mitgelieferte Dateien:** Eine neue Datei für den Datenordner kommt in `PfotenhainPlugin.INHALTE`
  und in `FESTE` von `tools/inhalte_fassungen.py`, eine neue Dialogdatei in
  `PfotenhainPlugin.DEFAULT_DIALOGS` (`MitgelieferteDateienTest` meldet, was fehlt). Vor einem
  Release erst committen, dann `python3 tools/inhalte_fassungen.py` laufen lassen und das Ergebnis
  mit committen.
- **Release:** `pluginVersion` in `gradle.properties` hochzählen, README („Was schon drin ist“,
  Befehle, Bekannte Grenzen) und die Doku in `docs/` nachziehen.
