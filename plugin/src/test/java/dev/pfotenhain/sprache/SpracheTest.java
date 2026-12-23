package dev.pfotenhain.sprache;

import dev.pfotenhain.item.Genus;
import dev.pfotenhain.klang.SoundCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Englisch und Deutsch: die Tabelle sprache/en.yml, das Überlagern der Inhaltsdateien und die Formate. */
class SpracheTest {

    static final Path RES = Path.of("src", "main", "resources");
    private static final Pattern LITERAL = Pattern.compile("\\bT\\.(?:t|k)\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern ZAHL = Pattern.compile("\\{\\d+}");
    /** Hausbewertung: Auf Deutsch steht der Ort vorn ({0}: „Im Keller“), auf Englisch der Raum ({1}: „The cellar“). */
    private static final Set<String> ANDERE_PLATZHALTER = Set.of("{0} fehlt noch eine Lampe.",
            "{0} dürfte es noch etwas heller sein.", "{0} fehlt noch etwas Grünes.", "{0} hätten noch ein paar Pflanzen Platz.",
            "{0} steht noch viel Gleiches. Etwas Abwechslung täte gut.",
            "{0} würden ein paar Möbel aus demselben Set schön zusammenpassen.");

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    static Map<String, String> tabelle() throws IOException {
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"), StandardCharsets.UTF_8)) {
            return Sprache.tabelle(r);
        }
    }

    private static SoundCatalog klaenge() throws IOException {
        try (InputStream in = Files.newInputStream(RES.resolve("klang-manifest.json"))) {
            return SoundCatalog.load(in);
        }
    }

    /**
     * Alle Texte, die im Code mit T.t("…") oder T.k("…") stehen (ohne das Paket sprache selbst), dazu die
     * Titel der Musikstücke aus dem Klang-Manifest (Klang.titel).
     */
    static Set<String> texteImCode() throws IOException {
        Set<String> out = new TreeSet<>();
        SoundCatalog klaenge = klaenge();
        for (String id : klaenge.musicIds()) out.add(klaenge.get("musik." + id).title());
        Path java = Path.of("src", "main", "java");
        try (Stream<Path> s = Files.walk(java)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".java")).toList()) {
                if (f.getParent().getFileName().toString().equals("sprache")) continue;
                Matcher m = LITERAL.matcher(Files.readString(f));
                while (m.find()) out.add(java(m.group(1)));
            }
        }
        return out;
    }

    /** Ein Java-String-Literal ohne Anführungszeichen → sein Text. */
    private static String java(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            switch (n) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    while (s.charAt(i) == 'u') i++;
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 3;
                }
                default -> sb.append(n);
            }
        }
        return sb.toString();
    }

    @Test
    void everyTextInTheCodeHasAnEnglishVersion() throws IOException {
        Map<String, String> en = tabelle();
        List<String> fehlt = texteImCode().stream().filter(t -> !en.containsKey(t)).toList();
        assertEquals(List.of(), fehlt, "Diese Texte brauchen einen Eintrag in sprache/en.yml:\n" + String.join("\n", fehlt));
        Set<String> imCode = texteImCode();
        List<String> veraltet = en.keySet().stream().filter(k -> !imCode.contains(k)).sorted().toList();
        assertEquals(List.of(), veraltet, "Diese Einträge in sprache/en.yml braucht der Code nicht mehr");
    }

    @Test
    void musicTitlesFollowTheLanguage() throws IOException {
        var stueck = klaenge().get("musik.stunde_07");
        assertEquals("Frühstück im Grünen", stueck.titel());
        Sprache.setzen(Sprache.Code.EN, tabelle());
        assertEquals("Breakfast on the Grass", stueck.titel());
    }

    private static Set<String> zahlen(String s) {
        Set<String> out = new TreeSet<>();
        Matcher m = ZAHL.matcher(s);
        while (m.find()) out.add(m.group());
        return out;
    }

    @Test
    void englishTextsKeepTheirPlaceholdersAndAreEnglish() throws IOException {
        List<String> fehler = new ArrayList<>();
        for (Map.Entry<String, String> e : tabelle().entrySet()) {
            String de = e.getKey();
            String en = e.getValue();
            if (!ANDERE_PLATZHALTER.contains(de) && !zahlen(de).equals(zahlen(en))) fehler.add("Platzhalter: " + de + " → " + en);
            if (en.matches("(?s).*[äöüÄÖÜß].*")) fehler.add("Umlaut: " + en);
            if (en.isBlank() != de.isBlank()) fehler.add("leer: " + de);
            if (en.matches("(?s).*\\bDear\\b.*")) fehler.add("Anrede „Dear“: " + en);
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    @Test
    void textsFollowTheLanguage() {
        assertEquals("Hallo Mira!", T.t("Hallo {0}!", "Mira"));
        Sprache.setzen(Sprache.Code.EN, Map.of("Hallo {0}!", "Hi {0}!"));
        assertEquals("Hi Mira!", T.t("Hallo {0}!", "Mira"));
        List<String> gemeldet = new ArrayList<>();
        Sprache.beiFehlendem(gemeldet::add);
        try {
            assertEquals("Neu {spieler}", T.t("Neu {spieler}"), "ohne Übersetzung bleibt es deutsch, {spieler} bleibt stehen");
            T.t("Neu {spieler}");
            assertEquals(List.of("Neu {spieler}"), gemeldet, "einmal melden reicht");
        } finally {
            Sprache.beiFehlendem(null);
        }
        assertEquals("{0} und {1}", T.t("{0} und {1}"), "ohne Werte bleibt alles stehen");
        assertEquals("b", T.de("a", "b"));
    }

    @Test
    void languageCodes() {
        assertEquals(Sprache.Code.EN, Sprache.Code.von(null));
        assertEquals(Sprache.Code.EN, Sprache.Code.von("en"));
        assertEquals(Sprache.Code.EN, Sprache.Code.von("fr"));
        assertEquals(Sprache.Code.DE, Sprache.Code.von(" DE "));
        assertEquals(Sprache.Code.DE, Sprache.Code.von("deutsch"));
        assertEquals(Sprache.Code.DE, Sprache.Code.von("German"));
    }

    @Test
    void englishArticlesAndNamesInSentences() {
        assertEquals("Seebarsch", Genus.satz("Seebarsch"), "auf Deutsch bleibt alles");
        Sprache.setzen(Sprache.Code.EN, Map.of());
        assertEquals("an eel", T.mitA("eel"));
        assertEquals("a pike", T.mitA("pike"));
        assertEquals("a unicorn", T.mitA("unicorn"));
        assertEquals("an hour", T.mitA("hour"));
        assertEquals("a one-way ticket", T.mitA("one-way ticket"));
        assertEquals("sea bass", Genus.satz("Sea bass"));
        assertEquals("Otto's lamp", Genus.satz("Otto's lamp"));
        assertEquals("UFO lamp", Genus.satz("UFO lamp"));
        assertEquals("an almost-real crown", Genus.M.ein("Almost-real crown"));
        assertEquals("the walking leaf", Genus.N.der("Walking leaf"));
        assertEquals("The lantern", T.gross("the lantern"));
    }

    @Test
    void numbersDatesAndTimes() {
        LocalDate d = LocalDate.of(2026, 9, 30);
        assertEquals("1.234.567", Formate.zahl(1_234_567));
        assertEquals("30. September", Formate.tagMonat(d));
        assertEquals("13", Formate.stunde(13));
        assertEquals("Mittwoch", Formate.wochentag(DayOfWeek.WEDNESDAY));
        assertEquals("a, b und c", Formate.aufzaehlung(List.of("a", "b", "c")));
        Sprache.setzen(Sprache.Code.EN, Map.of());
        assertEquals("1,234,567", Formate.zahl(1_234_567));
        assertEquals("September 30", Formate.tagMonat(d));
        assertEquals("1 PM", Formate.stunde(13));
        assertEquals("12 AM", Formate.stunde(0));
        assertEquals("9:30 AM", Formate.stunde(9, 30));
        assertEquals("Wednesday", Formate.wochentag(DayOfWeek.WEDNESDAY));
        assertEquals("a and b", Formate.aufzaehlung(List.of("a", "b")));
    }

    @Test
    void overlayReplacesOnlyTextsThatExist() {
        Map<String, Object> unten = new HashMap<>();
        unten.put("name", "Hecht");
        unten.put("preis", 120);
        unten.put("orte", List.of("fluss", "see"));
        unten.put("briefe", List.of(Map.of("titel", "Hallo", "geschenk", "CAKE"), Map.of("titel", "Tschüss")));
        unten.put("kurz", List.of(Map.of("titel", "Eins")));
        Map<String, Object> oben = new HashMap<>();
        oben.put("name", "Pike");
        oben.put("preis", "viel");                                        // kein Text unten: bleibt
        oben.put("neu", "gibt es unten nicht");                           // fehlt unten: bleibt weg
        oben.put("orte", List.of("river", "lake"));
        oben.put("briefe", List.of(Map.of("titel", "Hi"), Map.of("titel", "Bye")));
        oben.put("kurz", List.of(Map.of("titel", "One"), Map.of("titel", "Two"))); // andere Länge: bleibt deutsch
        Map<String, Object> m = Sprache.ueberlagern(unten, oben);
        assertEquals("Pike", m.get("name"));
        assertEquals(120, m.get("preis"));
        assertTrue(!m.containsKey("neu"));
        assertEquals(List.of("river", "lake"), m.get("orte"));
        assertEquals(List.of(Map.of("titel", "Hi", "geschenk", "CAKE"), Map.of("titel", "Bye")), m.get("briefe"));
        assertEquals(List.of(Map.of("titel", "Eins")), m.get("kurz"));
    }
}
