package dev.pfotenhain.post;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Briefe, Postfach, Zustellrunden und die Briefvorlagen: ohne Server. */
class PostTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Zustellung RUNDEN = new Zustellung(List.of(18, 9, 13), List.of(13));

    private static Brief brief(String id, Instant ankunft) {
        return new Brief(id, "Lena", UUID.randomUUID(), "", List.of("Hallo!"), null, ankunft.minusSeconds(60), ankunft, false);
    }

    @Test
    void postComesWithTheNextRound() {
        ZonedDateTime mo = ZonedDateTime.of(2026, 12, 7, 8, 30, 0, 0, BERLIN); // Montag
        assertEquals(mo.withHour(9).withMinute(0), RUNDEN.naechste(mo));
        assertEquals(mo.withHour(13).withMinute(0), RUNDEN.naechste(mo.withHour(9).withMinute(0)), "genau zur Runde: die nächste");
        assertEquals(mo.plusDays(1).withHour(9).withMinute(0), RUNDEN.naechste(mo.withHour(18).withMinute(1)));
        ZonedDateTime sa = ZonedDateTime.of(2026, 12, 12, 19, 0, 0, 0, BERLIN);
        assertEquals(ZonedDateTime.of(2026, 12, 13, 13, 0, 0, 0, BERLIN), RUNDEN.naechste(sa), "sonntags nur mittags");
        ZonedDateTime so = ZonedDateTime.of(2026, 12, 13, 14, 0, 0, 0, BERLIN);
        assertEquals(ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, BERLIN), RUNDEN.naechste(so));
        assertEquals(mo.withHour(13).withMinute(0), RUNDEN.ankunft(mo, true), "verspätet: eine Runde später");
        assertEquals(mo, new Zustellung(List.of(), List.of()).naechste(mo), "ohne Runden sofort");
        Zustellung keinSonntag = new Zustellung(List.of(9), List.of());
        assertEquals(ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, BERLIN), keinSonntag.naechste(sa));
        assertEquals(List.of(9, 13, 18), new Zustellung(List.of(18, 9, 13, 9, 99, -1), List.of()).runden());
    }

    @Test
    void mailboxHoldsTwentyLettersAndHandsOutOnlyWhatArrived() {
        Instant jetzt = Instant.parse("2026-12-07T12:00:00Z");
        Postfach f = new Postfach();
        for (int i = 0; i < Postfach.GROESSE; i++) {
            assertTrue(f.einwerfen(brief("b" + i, jetzt.plusSeconds(i % 2 == 0 ? -3600 : 3600))));
        }
        assertTrue(f.voll());
        assertFalse(f.einwerfen(brief("zuviel", jetzt)));
        assertEquals(10, f.angekommen(jetzt).size());
        assertEquals(10, f.unterwegs(jetzt).size());
        assertTrue(f.nehmen("b1", jetzt).isEmpty(), "noch unterwegs");
        assertTrue(f.nehmen("b0", jetzt).isPresent());
        assertFalse(f.voll());
        assertTrue(f.geaendert());
    }

    @Test
    void newLettersAreAnnouncedOnce() {
        Instant t = Instant.parse("2026-12-07T12:00:00Z");
        Postfach f = new Postfach();
        f.einwerfen(brief("a", t.minusSeconds(10)));
        f.einwerfen(brief("b", t.plusSeconds(3600)));
        assertEquals(1, f.neuMelden(t).size());
        assertEquals(0, f.neuMelden(t.plusSeconds(60)).size());
        assertEquals(List.of("b"), f.neuMelden(t.plusSeconds(4000)).stream().map(Brief::id).toList());
        f.gespeichert();
        f.neuMelden(t.plusSeconds(5000));
        assertFalse(f.geaendert(), "ohne neue Briefe muss nichts gespeichert werden");
    }

    @Test
    void occasionsAreRememberedAndAdminsCanDeliverAtOnce() {
        Instant t = Instant.parse("2026-12-07T12:00:00Z");
        Postfach f = new Postfach();
        assertTrue(f.merken("fest.neujahr.2026"));
        assertFalse(f.merken("fest.neujahr.2026"), "nur einmal pro Fest und Jahr");
        assertTrue(f.erledigt("fest.neujahr.2026"));
        f.aufraeumen(a -> a.endsWith(".2026"));
        assertFalse(f.erledigt("fest.neujahr.2026"));
        f.einwerfen(brief("a", t.plusSeconds(3600)));
        f.einwerfen(brief("b", t.minusSeconds(60)));
        assertEquals(1, f.sofort(t));
        assertEquals(2, f.angekommen(t).size());
    }

    @Test
    void lettersSurviveSavingAndLoading() {
        UUID von = UUID.randomUUID();
        Brief b = new Brief("abc", "Lena", von, "Hallo du!", List.of("Seite 1", "Seite\n2"), "QUJD",
                Instant.parse("2026-12-07T08:00:00Z"), Instant.parse("2026-12-07T09:00:00Z"), true);
        assertEquals(b, Brief.ausMap(b.alsMap()));
        Brief figur = new Brief("m", "Mira", null, "", List.of("x"), null, null, Instant.EPOCH, false);
        assertEquals(figur, Brief.ausMap(figur.alsMap()));
        assertTrue(Brief.ausMap(figur.alsMap()).vonFigur());
        try {
            Brief.ausMap(Map.of("von", "Lena"));
            throw new AssertionError("ohne id und ankunft darf kein Brief entstehen");
        } catch (IllegalArgumentException erwartet) {
            // gut so
        }
    }

    @Test
    void ottoNamesTheRounds() {
        assertEquals("um 9, um 13 und um 18 Uhr", PostService.stunden(List.of(9, 13, 18), 0));
        assertEquals("um 13 Uhr", PostService.stunden(List.of(13), 0));
        assertEquals("sofort", PostService.stunden(List.of(), 0));
        assertEquals("um 0, um 4 und um 9 Uhr", PostService.stunden(List.of(9, 13, 18), -9 * 60), "auf der Uhr in Los Angeles");
        assertEquals("um 2, um 17 und um 21 Uhr", PostService.stunden(List.of(9, 13, 18), 8 * 60), "auf der Uhr in Tokio");
    }

    @Test
    void titlesFitIntoABook() {
        Brief b = new Brief("x", "Mira", null, "Willkommen in Allerschönstes Wiesental!", List.of("x"), null, null,
                Instant.EPOCH, false);
        assertTrue(b.titel().length() <= Brief.TITEL_MAX);
        assertTrue(b.titel().endsWith("…"));
        assertEquals("Brief von Mira", new Brief("y", "Mira", null, null, List.of(), "", null, Instant.EPOCH, false).titel());
        assertFalse(new Brief("y", "Mira", null, null, List.of(), "", null, Instant.EPOCH, false).mitGeschenk());
    }

    @Test
    void shippedLettersUseKnownPlaceholdersAndFitOnTheirPages() throws Exception {
        List<String> probleme = new ArrayList<>();
        BriefVorlagen v = BriefVorlagen.laden(yaml("briefe.yml"), probleme);
        assertEquals(List.of(), probleme);
        Map<String, String> laengste = new HashMap<>();
        laengste.put("spieler", "Abcdefghijklmnop");
        laengste.put("npc", "Dr. Tamsin");
        laengste.put("meine_stadt", "Allerschönstes Wies");
        laengste.put("stadt", "Pfotenhain");
        laengste.put("jahr", "2026");
        laengste.put("datum", "30. September");
        laengste.put("spruch", "papperlapapp"); // so lang darf ein beigebrachtes Wort werden
        laengste.put("neue_stadt", "Allerschönstes Wiese");
        laengste.put("nachbar", "Mathilda");
        laengste.put("runden", "um 7, um 9, um 11, um 13, um 16 und um 18 Uhr");
        laengste.put("runden_sonntag", "um 11 und um 13 Uhr");
        laengste.put("moebel", "16× Kirschholzkommode");
        laengste.put("wiegetag", "30. September");
        laengste.put("kuerbis_gewicht", "1.234,5 kg");
        laengste.put("kuerbis_platz", "123");
        laengste.put("kuerbis_teilnehmer", "123");
        laengste.put("nacht_tag", "30. September");
        laengste.put("nacht_anzahl", "1234");
        laengste.put("nacht_gesamt", "12345");
        laengste.put("muster_name", "Wwwwwwwwwwwwwwwwwwwwwwww"); // höchstens 24 Zeichen
        laengste.put("naturtag_art", "Krabbeltag");
        laengste.put("naturtag_tag", "Donnerstag, 30. September");
        laengste.put("naturtag_punkte", "1.234");
        laengste.put("naturtag_platz", "123");
        laengste.put("naturtag_teilnehmer", "123");
        laengste.put("naturtag_bester", "Helikopterlibelle (123 cm)");
        for (Map.Entry<String, List<BriefVorlagen.Vorlage>> e : v.alle().entrySet()) {
            for (BriefVorlagen.Vorlage f : e.getValue()) {
                assertFalse(f.seiten().isEmpty(), e.getKey());
                assertTrue(f.seiten().size() <= 3, e.getKey() + ": höchstens drei Seiten");
                for (String seite : f.seiten()) {
                    for (String p : BriefVorlagen.platzhalter(seite)) {
                        assertTrue(BriefVorlagen.PLATZHALTER.contains(p), e.getKey() + ": unbekannter Platzhalter {" + p + "}");
                    }
                }
                BriefVorlagen.Vorlage voll = f.fuellen(laengste);
                for (String seite : voll.seiten()) {
                    assertTrue(seite.length() <= 230, e.getKey() + ": Seite zu lang (" + seite.length() + "): " + seite);
                    assertTrue(seite.split("\n", -1).length <= 12, e.getKey() + ": zu viele Zeilen");
                }
                assertTrue(voll.titel().length() <= Brief.TITEL_MAX, e.getKey() + ": Titel zu lang: " + voll.titel());
            }
        }
        for (String c : Set.of("gemuetlich", "sportlich", "grummelig", "schick", "froehlich", "fuersorglich",
                "vertraeumt", "neugierig")) {
            for (String anlass : List.of("dank", "antwort", "geburtstag", "fest.geschenketag", "abschied", "postkarte")) {
                assertTrue(v.hatBewohner(c, anlass), c + " braucht einen Brief für " + anlass);
            }
            for (BriefVorlagen.Vorlage f : v.alle().get("bewohner." + c + ".abschied")) {
                assertEquals(BriefVorlagen.LIEBLINGSMOEBEL, f.geschenk(), c + ": Zum Abschied gibt es das Lieblingsmöbel");
            }
            for (BriefVorlagen.Vorlage f : v.alle().get("bewohner." + c + ".postkarte")) {
                assertTrue((f.titel() + String.join(" ", f.seiten())).contains("{neue_stadt}"), c + ": Postkarte ohne {neue_stadt}");
            }
        }
        for (String anlass : List.of("willkommen", "geburtstag", "fest.neujahr", "fest.laternenfest",
                dev.pfotenhain.melden.MeldeService.DANKE)) {
            assertTrue(v.hatFigur("mira", anlass), "mira." + anlass);
        }
        // Einladungen und Ergebnisse der Wettbewerbe
        for (String anlass : List.of("samen", "1", "2", "3", "dabei")) {
            assertTrue(v.hatFigur("wilma", "wettbewerb.kuerbis." + anlass), "Riesenkürbis: " + anlass);
        }
        for (String anlass : List.of("einladung", "danke", "hell")) {
            assertTrue(v.hatFigur("elio", "wettbewerb.nacht." + anlass), "Glühwürmchen-Nacht: " + anlass);
        }
        for (String anlass : List.of("einladung", "1", "2", "3", "dabei")) {
            assertTrue(v.hatFigur("tamsin", "wettbewerb.naturtag." + anlass), "Naturtag: " + anlass);
        }
        // Momos Pakete aus dem Möbelkatalog: das Möbel legt das Plugin bei, nicht die Vorlage
        assertTrue(v.hatFigur("momo", "bestellung"));
        for (BriefVorlagen.Vorlage f : v.alle().get("figuren.momo.bestellung")) {
            assertTrue(f.geschenk().isEmpty());
            assertTrue(String.join(" ", f.seiten()).contains("{moebel}"));
        }
        // Geschenke: ein Minecraft-Gegenstand (mit Anzahl), Raketen, ein Pfotenhain-Gegenstand oder Möbel
        // (items.yml, kreaturen.yml, moebel.yml) oder etwas aus der Dankeschön-Liste
        Set<String> eigene = new java.util.HashSet<>();
        for (String datei : List.of("items.yml", "kreaturen.yml")) {
            YamlConfiguration y = yaml(datei);
            for (String gruppe : y.getKeys(false)) {
                var g = y.getConfigurationSection(gruppe);
                if (g != null) eigene.addAll(g.getKeys(false));
            }
        }
        var moebel = yaml("moebel.yml").getConfigurationSection("moebel");
        if (moebel != null) eigene.addAll(moebel.getKeys(false));
        for (Map.Entry<String, List<BriefVorlagen.Vorlage>> e : v.alle().entrySet()) {
            for (BriefVorlagen.Vorlage f : e.getValue()) {
                String g = f.geschenk();
                if (g.isEmpty()) continue;
                if (g.equals(BriefVorlagen.DANKESCHOEN)) {
                    assertTrue(e.getKey().startsWith("bewohner."), e.getKey() + ": dankeschoen gibt es nur bei Nachbarn");
                    continue;
                }
                if (g.equals(BriefVorlagen.LIEBLINGSMOEBEL)) {
                    assertTrue(e.getKey().startsWith("bewohner.") && e.getKey().endsWith(".abschied"),
                            e.getKey() + ": das Lieblingsmöbel kommt nur mit dem Abschiedsbrief");
                    continue;
                }
                String[] t = g.split("\\s+");
                assertTrue(t.length <= 2 && (t.length == 1 || t[1].matches("[1-9][0-9]?")), e.getKey() + ": " + g);
                assertTrue(t[0].equals("feuerwerk") || Material.matchMaterial(t[0]) != null
                        || eigene.contains(t[0]),
                        e.getKey() + ": kein Gegenstand " + g);
            }
        }
        assertEquals(List.of("mira"), v.figurenMit("fest.neujahr"));
        assertEquals(List.of("juniper"), v.figurenMit("fest.kirschbluetenfest"));
        assertEquals("CAKE", v.figur("mira", "geburtstag", new SplittableRandom(1)).orElseThrow().geschenk());
        BriefVorlagen.Vorlage w = v.figur("mira", "willkommen", new SplittableRandom(1)).orElseThrow()
                .fuellen(Map.of("spieler", "Lena", "meine_stadt", "Lenahain"));
        assertTrue(w.seiten().getFirst().startsWith("Hallo Lena!"));
        assertTrue(w.seiten().getLast().contains("Lenahain"));
    }

    /**
     * Punkte in Schlüsseln trennen beim Laden Unterabschnitte. Steht „wettbewerb.nacht“ neben „wettbewerb.nacht.hell“,
     * überschreiben sich die beiden, und ein Brief kommt nie an. Jede Fassung aus der Datei muss deshalb ankommen.
     */
    @Test
    void everyLetterInTheFileIsLoaded() throws Exception {
        for (String datei : List.of("briefe.yml", "sprache/en/briefe.yml")) {
            long imText;
            try (var in = PostTest.class.getClassLoader().getResourceAsStream(datei)) {
                assertTrue(in != null, datei + " fehlt");
                imText = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                        .filter(z -> z.matches(" +- (titel|geschenk|seiten): ?.*")).count();
            }
            int geladen = BriefVorlagen.laden(yaml(datei), new ArrayList<>()).alle().values().stream().mapToInt(List::size).sum();
            assertTrue(geladen > 50, datei + ": " + geladen);
            assertEquals(imText, geladen, datei + ": Beim Laden gehen Briefe verloren");
        }
    }

    @Test
    void brokenLetterFilesAreReported() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                figuren:
                  mira:
                    willkommen:
                      - titel: "ohne Seiten"
                    leer: []
                  bruno: "kein Abschnitt"
                """);
        List<String> probleme = new ArrayList<>();
        BriefVorlagen v = BriefVorlagen.laden(y, probleme);
        assertEquals(3, probleme.size(), probleme.toString());
        assertTrue(v.alle().isEmpty());
        assertEquals("Hallo {wer}!", BriefVorlagen.ersetzen("Hallo {wer}!", Map.of()));
        assertEquals("Hallo $1!", BriefVorlagen.ersetzen("Hallo {wer}!", Map.of("wer", "$1")));
    }

    static YamlConfiguration yaml(String res) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        try (var in = PostTest.class.getClassLoader().getResourceAsStream(res)) {
            assertTrue(in != null, res + " fehlt");
            y.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return y;
    }
}
