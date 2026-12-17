package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.sprache.Sprache;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Naturtage: Termine, Wechsel von Angel- und Krabbeltag, Punkte, Rangliste und die Texte der Siegertafel. */
class NaturtagTest {

    private static final Path RES = Path.of("src", "main", "resources");
    private static final int GANZES_JAHR = 0b1_1111_1111_1110;
    private static ItemCatalog katalog;

    @BeforeAll
    static void laden() {
        katalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());
    }

    private static Kreatur fisch(String id, int minCm, int maxCm, int seltenheit) {
        return new Kreatur(id, id, Genus.M, Kreatur.Art.FISCH, Kreatur.Ort.FLUSS, GANZES_JAHR, List.of(),
                Kreatur.Wetter.ALLE, minCm, maxCm, 100, seltenheit, "", false);
    }

    private static Kreatur insekt(String id, int seltenheit) {
        return new Kreatur(id, id, Genus.M, Kreatur.Art.INSEKT, Kreatur.Ort.BLUMEN, GANZES_JAHR, List.of(),
                Kreatur.Wetter.ALLE, 1, 3, 100, seltenheit, "", true);
    }

    private static List<Kreatur> alle() {
        List<Kreatur> out = new ArrayList<>(katalog.kreaturen(Kreatur.Art.FISCH));
        out.addAll(katalog.kreaturen(Kreatur.Art.INSEKT));
        return out;
    }

    @Test
    void naechsterNaturtagIstHeuteOderDerNaechsteWochentag() {
        LocalDate samstag = LocalDate.of(2026, 12, 19);
        assertEquals(DayOfWeek.SATURDAY, samstag.getDayOfWeek());
        assertEquals(samstag, Naturtag.naechster(samstag, DayOfWeek.SATURDAY));
        assertEquals(samstag, Naturtag.naechster(LocalDate.of(2026, 12, 14), DayOfWeek.SATURDAY));
        assertEquals(samstag.plusDays(7), Naturtag.naechster(samstag.plusDays(1), DayOfWeek.SATURDAY));
        assertEquals(LocalDate.of(2026, 12, 20), Naturtag.naechster(samstag, DayOfWeek.SUNDAY));
    }

    /** Im Sommer wechseln sich Angeln und Krabbeln Woche für Woche ab, im Winter wird nur geangelt. */
    @Test
    void wechselUndWinter() {
        List<Kreatur> alle = alle();
        LocalDate juli = Naturtag.naechster(LocalDate.of(2026, 7, 1), DayOfWeek.SATURDAY);
        Naturtag.Art erste = Naturtag.art(juli, alle, false);
        Naturtag.Art zweite = Naturtag.art(juli.plusDays(7), alle, false);
        assertTrue(erste != zweite, "im Sommer abwechselnd");
        assertEquals(erste, Naturtag.art(juli.plusDays(14), alle, false));
        // eine Woche später ist es die andere Art, egal an welchem Wochentag die Naturtage sind
        for (DayOfWeek d : DayOfWeek.values()) {
            LocalDate a = Naturtag.naechster(LocalDate.of(2026, 8, 3), d);
            LocalDate b = Naturtag.naechster(LocalDate.of(2026, 8, 10), d);
            assertTrue(Naturtag.art(a, alle, false) != Naturtag.art(b, alle, false), d.toString());
        }
        // Dezember bis Februar sind zu wenige Insekten unterwegs, von März bis November genug
        for (int monat : new int[] {12, 1, 2}) {
            assertTrue(Naturtag.insektenImMonat(alle, monat, false) < Naturtag.MIN_INSEKTEN, "Monat " + monat);
            LocalDate tag = Naturtag.naechster(LocalDate.of(monat == 12 ? 2026 : 2027, monat, 1), DayOfWeek.SATURDAY);
            assertEquals(Naturtag.Art.ANGELN, Naturtag.art(tag, alle, false));
            assertEquals(Naturtag.Art.ANGELN, Naturtag.art(tag.plusDays(7), alle, false));
        }
        for (int monat = 3; monat <= 11; monat++) {
            assertTrue(Naturtag.insektenImMonat(alle, monat, false) >= Naturtag.MIN_INSEKTEN, "Monat " + monat);
        }
        // auf der Südhalbkugel ist im Juli Winter
        assertEquals(Naturtag.Art.ANGELN, Naturtag.art(juli, alle, true));
        assertEquals(Naturtag.Art.ANGELN, Naturtag.art(juli.plusDays(7), alle, true));
        // Wolkeninsel-Insekten zählen nicht mit
        Kreatur inselKaefer = new Kreatur("x", "x", Genus.M, Kreatur.Art.INSEKT, Kreatur.Ort.BODEN, GANZES_JAHR, List.of(),
                Kreatur.Wetter.ALLE, 1, 2, 10, 50, "", false, true);
        assertEquals(0, Naturtag.insektenImMonat(List.of(inselKaefer), 7, false));
    }

    @Test
    void punkteFuerGroesseUndSeltenheit() {
        Kreatur alltag = fisch("a", 10, 30, 70);
        assertEquals(50, Naturtag.fischPunkte(alltag, 10));
        assertEquals(75, Naturtag.fischPunkte(alltag, 20));
        assertEquals(100, Naturtag.fischPunkte(alltag, 30));
        assertEquals(100, Naturtag.fischPunkte(alltag, 99), "größer als das Maß zählt wie das Maß");
        assertEquals(50, Naturtag.fischPunkte(alltag, 1));
        // die seltensten Arten zählen fast doppelt
        Kreatur selten = fisch("s", 10, 30, 1);
        assertEquals(198, Naturtag.fischPunkte(selten, 30));
        assertTrue(Naturtag.fischPunkte(fisch("m", 10, 30, 30), 30) > 100);
        // ohne Spanne: Mitte
        assertEquals(75, Naturtag.fischPunkte(fisch("f", 20, 20, 70), 20));
        assertEquals(10, Naturtag.insektPunkte(insekt("i", 90)));
        assertEquals(20, Naturtag.insektPunkte(insekt("j", 1)));
        // was heute nicht zählt, bringt nichts
        assertEquals(0, Naturtag.punkte(Naturtag.Art.ANGELN, insekt("i", 10), 2));
        assertEquals(0, Naturtag.punkte(Naturtag.Art.KRABBELN, alltag, 20));
        // mit echten Daten: jeder Fisch bringt 50 bis 200, jedes Insekt 10 bis 20 Punkte
        for (Kreatur k : alle()) {
            if (k.art() == Kreatur.Art.FISCH) {
                int klein = Naturtag.fischPunkte(k, k.minCm());
                int gross = Naturtag.fischPunkte(k, k.maxCm());
                assertTrue(klein >= 50 && gross <= 200 && klein <= gross, k.id());
            } else {
                int p = Naturtag.insektPunkte(k);
                assertTrue(p >= 10 && p <= 20, k.id());
            }
        }
    }

    @Test
    void wertungZaehltDieDreiBestenFischeUndAlleInsekten() {
        Map<String, Integer> beste = new LinkedHashMap<>();
        beste.put("a", 60);
        beste.put("b", 90);
        beste.put("c", 70);
        beste.put("d", 80);
        assertEquals(240, Naturtag.wertung(Naturtag.Art.ANGELN, beste));
        assertEquals(300, Naturtag.wertung(Naturtag.Art.KRABBELN, beste));
        assertEquals(0, Naturtag.wertung(Naturtag.Art.ANGELN, Map.of()));
    }

    @Test
    void teilnahmeMerktSichDenBestenFangJeArt() {
        Kreatur a = fisch("a", 10, 30, 70);
        Kreatur b = fisch("b", 10, 30, 70);
        Naturtag.Teilnahme t = new Naturtag.Teilnahme("Lena");
        assertNull(t.bester());
        assertTrue(t.fang(Naturtag.Art.ANGELN, a, 20, 100));
        assertEquals(75, t.punkte);
        assertEquals(100, t.seit);
        // kleinerer Fisch derselben Art: nichts Neues
        assertFalse(t.fang(Naturtag.Art.ANGELN, a, 12, 200));
        assertEquals(100, t.seit);
        // größerer: zählt, die Zeit rückt nach
        assertTrue(t.fang(Naturtag.Art.ANGELN, a, 30, 300));
        assertEquals(100, t.punkte);
        assertEquals(30, t.cm.get("a"));
        assertTrue(t.fang(Naturtag.Art.ANGELN, b, 10, 400));
        assertEquals(150, t.punkte);
        assertEquals("a", t.bester());
        // ein Insekt zählt am Angeltag nicht
        assertFalse(t.fang(Naturtag.Art.ANGELN, insekt("i", 10), 2, 500));
        assertEquals(400, t.seit);
        // drei Arten sind voll: ein vierter, schwächerer Fisch hebt die Wertung nicht
        assertTrue(t.fang(Naturtag.Art.ANGELN, fisch("c", 10, 30, 70), 30, 600));
        assertEquals(250, t.punkte);
        assertFalse(t.fang(Naturtag.Art.ANGELN, fisch("d", 10, 30, 70), 10, 700));
        assertEquals(250, t.punkte);
        assertEquals(600, t.seit);

        Naturtag.Teilnahme k = new Naturtag.Teilnahme("Ole");
        assertTrue(k.fang(Naturtag.Art.KRABBELN, insekt("x", 90), 1, 10));
        assertFalse(k.fang(Naturtag.Art.KRABBELN, insekt("x", 90), 3, 20), "dieselbe Art zählt nur einmal");
        assertTrue(k.fang(Naturtag.Art.KRABBELN, insekt("y", 1), 1, 30));
        assertEquals(30, k.punkte);
        assertTrue(k.cm.isEmpty());
        assertEquals("y", k.bester());
    }

    @Test
    void ranglisteNachPunktenDannNachZeit() {
        Map<UUID, Naturtag.Teilnahme> alle = new HashMap<>();
        UUID lena = UUID.randomUUID();
        UUID ole = UUID.randomUUID();
        UUID mia = UUID.randomUUID();
        UUID ohne = UUID.randomUUID();
        alle.put(lena, teilnahme("Lena", 120, 500));
        alle.put(ole, teilnahme("Ole", 150, 900));
        alle.put(mia, teilnahme("Mia", 120, 300));
        alle.put(ohne, teilnahme("Ohne", 0, 0));
        List<Naturtag.Platz> liste = Naturtag.rangliste(alle);
        assertEquals(List.of("Ole", "Mia", "Lena"), liste.stream().map(Naturtag.Platz::name).toList());
        assertEquals(1, Naturtag.platz(liste, ole));
        assertEquals(2, Naturtag.platz(liste, mia));
        assertEquals(3, Naturtag.platz(liste, lena));
        assertEquals(0, Naturtag.platz(liste, ohne), "ohne Punkte nicht auf der Liste");
    }

    private static Naturtag.Teilnahme teilnahme(String name, int punkte, long seit) {
        Naturtag.Teilnahme t = new Naturtag.Teilnahme(name);
        t.punkte = punkte;
        t.seit = seit;
        return t;
    }

    @Test
    void artenHeissenAufDeutschUndEnglisch() {
        assertEquals(Naturtag.Art.ANGELN, Naturtag.Art.von("angeln"));
        assertEquals(Naturtag.Art.KRABBELN, Naturtag.Art.von(" Krabbeln "));
        assertEquals(Naturtag.Art.ANGELN, Naturtag.Art.von("fishing"));
        assertEquals(Naturtag.Art.KRABBELN, Naturtag.Art.von("bugs"));
        assertNull(Naturtag.Art.von("tanzen"));
        assertNull(Naturtag.Art.von(null));
        assertEquals("krabbeln", Naturtag.Art.KRABBELN.wort());
    }

    /** Jede Zeile auf der Tafel passt aufs Schild, auf Deutsch und auf Englisch. */
    @Test
    void tafelZeilenPassenAufsSchild() throws Exception {
        pruefeTafel();
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"), StandardCharsets.UTF_8)) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        try {
            assertEquals("bugs", Naturtag.Art.KRABBELN.wort());
            assertEquals("Fishing Day", Naturtag.Art.ANGELN.anzeige());
            pruefeTafel();
        } finally {
            Sprache.setzen(Sprache.Code.DE, Map.of());
        }
    }

    private static void pruefeTafel() {
        List<List<String>> schilder = new ArrayList<>();
        LocalDate lang = LocalDate.of(2026, 9, 30);
        for (Naturtag.Art a : Naturtag.Art.values()) {
            schilder.add(Siegertafel.heute(a, 123));
            schilder.add(Siegertafel.heute(a, 0));
            for (int i = 0; i < 7; i++) schilder.add(Siegertafel.naechster(a, lang.plusDays(i)));
            schilder.add(Siegertafel.zuletzt(a, lang, 123));
        }
        schilder.add(Siegertafel.zuletzt(null, null, 0));
        List<Naturtag.Platz> liste = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            liste.add(new Naturtag.Platz(UUID.randomUUID(), "Wwwwwwwwwwwwwwww", 1234 - i, i));
            schilder.add(Siegertafel.weitere(liste));
        }
        for (int platz = 1; platz <= 3; platz++) {
            schilder.add(Siegertafel.treppchen(platz, null, null));
            schilder.add(Siegertafel.treppchen(platz, liste.get(platz - 1), "Helikopterlibelle"));
            schilder.add(Siegertafel.treppchen(platz, new Naturtag.Platz(UUID.randomUUID(), "Bo", 1, 0), ""));
        }
        for (List<String> s : schilder) {
            assertEquals(4, s.size(), s.toString());
            for (String zeile : s) {
                assertTrue(zeile.length() <= Siegertafel.BREITE, "zu lang (" + zeile.length() + "): " + zeile);
            }
        }
        assertEquals("Ww…", Siegertafel.kurz("Wwwwww", 3));
        assertEquals("Ww", Siegertafel.kurz("Ww", 3));
    }
}
