package dev.pfotenhain.bewohner;

import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Freundschaftsstufen, Wünsche, Spaziergänge, Umzüge, Lieblingswörter und Erinnerungen. */
class BewohnerRegelnTest {

    private static Charakter wuenscht(Map<String, Integer> wuensche) {
        return new Charakter("test", "Test", 8, 22, Map.of("platz", 1), Set.of(), Set.of(), wuensche,
                "minecraft:flower_pot", List.of(), List.of());
    }

    // ---- Freundschaft -------------------------------------------------------------------------------

    @Test
    void friendshipLevelsGrowWithPoints() {
        assertEquals(0, Freundschaft.stufe(0));
        assertEquals(0, Freundschaft.stufe(9));
        assertEquals(1, Freundschaft.stufe(10));
        assertEquals(1, Freundschaft.stufe(29));
        assertEquals(2, Freundschaft.stufe(30));
        assertEquals(3, Freundschaft.stufe(60));
        assertEquals(4, Freundschaft.stufe(100));
        assertEquals(4, Freundschaft.stufe(5000));
        assertEquals("Fremde", Freundschaft.name(0));
        assertEquals("gute Freunde", Freundschaft.name(75));
        assertEquals("beste Freunde", Freundschaft.name(100));
    }

    @Test
    void heartsAndMissingPoints() {
        assertEquals("♡♡♡♡", Freundschaft.herzen(0));
        assertEquals("♥♥♡♡", Freundschaft.herzen(30));
        assertEquals("♥♥♥♥", Freundschaft.herzen(250));
        assertEquals(10, Freundschaft.fehlend(0));
        assertEquals(5, Freundschaft.fehlend(25));
        assertEquals(0, Freundschaft.fehlend(100));
        for (int p = 0; p < 120; p++) {
            assertEquals(Freundschaft.MAX, Freundschaft.herzen(p).length());
            if (Freundschaft.stufe(p) < Freundschaft.MAX) {
                assertEquals(Freundschaft.stufe(p) + 1, Freundschaft.stufe(p + Freundschaft.fehlend(p)));
            }
        }
    }

    // ---- Wünsche ------------------------------------------------------------------------------------

    @Test
    void rewardsAreRoundAndNeverTiny() {
        assertEquals(300, Wunsch.belohnung(0));
        assertEquals(300, Wunsch.belohnung(150));
        assertEquals(500, Wunsch.belohnung(333));
        assertEquals(1500, Wunsch.belohnung(1000));
        assertEquals(22500, Wunsch.belohnung(15000));
        for (int preis = 0; preis < 20000; preis += 37) {
            assertEquals(0, Wunsch.belohnung(preis) % 10);
        }
    }

    @Test
    void everydayWishesAreRealItemsWithGermanArticles() {
        Set<String> keys = new java.util.HashSet<>();
        for (Wunsch w : Wunsch.ALLTAG) {
            assertTrue(w.key().startsWith("minecraft:"), w.key());
            assertNotNull(Material.matchMaterial(w.key()), w.key());
            assertTrue(keys.add(w.key()), "doppelt: " + w.key());
            assertTrue(w.text().matches("(ein|eine|einen|ein paar) .+"), w.text());
            assertTrue(Charakter.WUNSCH_ARTEN.contains(w.art()), w.art());
            assertEquals(w.art(), Geschmack.art(w.key()).name().toLowerCase(java.util.Locale.ROOT), w.key());
            assertTrue(w.belohnung() >= 300);
        }
    }

    @Test
    void wishesFollowTheCharactersWeights() {
        List<Wunsch> kandidaten = new ArrayList<>(Wunsch.ALLTAG);
        kandidaten.add(new Wunsch("pfotenhain:hecht", "einen Hecht", "fisch", 900));
        SplittableRandom r = new SplittableRandom(7);

        Charakter blumen = wuenscht(Map.of("blume", 1));
        for (int i = 0; i < 200; i++) assertEquals("blume", Wunsch.waehlen(blumen, kandidaten, r).orElseThrow().art());

        Map<String, Integer> zaehler = new HashMap<>();
        Charakter gemischt = wuenscht(new java.util.LinkedHashMap<>(Map.of("essen", 3, "fisch", 1)));
        for (int i = 0; i < 4000; i++) zaehler.merge(Wunsch.waehlen(gemischt, kandidaten, r).orElseThrow().art(), 1, Integer::sum);
        assertEquals(Set.of("essen", "fisch"), zaehler.keySet());
        assertTrue(Math.abs(zaehler.get("essen") / 4000.0 - 0.75) < 0.04, "Essen: " + zaehler);
    }

    @Test
    void wishesFallBackWhenNothingMatches() {
        SplittableRandom r = new SplittableRandom(3);
        Charakter fischfan = wuenscht(Map.of("fisch", 5));
        // Gibt es diesen Monat keinen Fisch, wünscht man sich eben etwas anderes
        assertTrue(Wunsch.waehlen(fischfan, Wunsch.ALLTAG, r).isPresent());
        assertTrue(Wunsch.waehlen(fischfan, List.of(), r).isEmpty());
    }

    // ---- Spaziergänge -------------------------------------------------------------------------------

    @Test
    void walksFollowThePathAroundCorners() {
        Gang g = new Gang(List.of(new Punkt(0, 0), new Punkt(3, 0), new Punkt(3, 4)));
        assertEquals(0.5, g.x(), 1e-9);
        assertEquals(0.5, g.z(), 1e-9);
        assertEquals(-90f, g.blick(), 1e-3f, "zuerst nach Osten");
        g.schritt(1);
        assertEquals(1.5, g.x(), 1e-9);
        assertArrayEquals(new double[]{3.5, 0.5}, g.voraus(5), 1e-9);
        g.schritt(5); // 2 bis zur Ecke, dann 3 nach Süden
        assertEquals(3.5, g.x(), 1e-9);
        assertEquals(3.5, g.z(), 1e-9);
        assertEquals(0f, g.blick(), 1e-3f, "jetzt nach Süden");
        assertFalse(g.fertig());
        g.schritt(10);
        assertTrue(g.fertig());
        assertEquals(4.5, g.z(), 1e-9);
        assertArrayEquals(new double[]{3.5, 4.5}, g.voraus(2), 1e-9);
    }

    @Test
    void yawMatchesMinecraft() {
        assertEquals(0f, Gang.yaw(0, 1), 1e-3f);    // Süden
        assertEquals(90f, Gang.yaw(-1, 0), 1e-3f);  // Westen
        assertEquals(-90f, Gang.yaw(1, 0), 1e-3f);  // Osten
        assertEquals(180f, Math.abs(Gang.yaw(0, -1)), 1e-3f); // Norden
    }

    @Test
    void tinyPathsAreDoneAtOnce() {
        assertTrue(new Gang(List.of()).fertig());
        Gang eins = new Gang(List.of(new Punkt(4, 7)));
        assertTrue(eins.fertig());
        assertEquals(4.5, eins.x(), 1e-9);
        assertEquals(7.5, eins.z(), 1e-9);
    }

    // ---- Umzüge ----------------------------------------------------------------------------------

    private static final LocalDate HEUTE = LocalDate.of(2027, 3, 1);

    /** Drei Nachbarn, die seit {@code tage} Tagen da sind. */
    private static List<Stadt.Nachbar> drei(int tage) {
        return List.of(new Stadt.Nachbar("a", 0, HEUTE.minusDays(tage)), new Stadt.Nachbar("b", 1, HEUTE.minusDays(tage)),
                new Stadt.Nachbar("c", 2, HEUTE.minusDays(tage)));
    }

    private static Optional<Stadt.Nachbar> umzug(List<Stadt.Nachbar> alle, int platz, LocalDate einzug, LocalDate auszug,
                                                 int chance, java.util.function.Predicate<String> ausgenommen) {
        return Nachbarschaft.umzugWaehlen(alle, platz, einzug, auszug, HEUTE, 14, 10, chance, ausgenommen, new SplittableRandom(3));
    }

    @Test
    void onlyAFullTownWithSettledNeighboursHasSomeoneMoving() {
        assertTrue(umzug(drei(14), 3, null, null, 100, id -> false).isPresent());
        assertTrue(umzug(drei(14), 4, null, null, 100, id -> false).isEmpty(), "noch Platz frei");
        assertTrue(umzug(List.of(), 0, null, null, 100, id -> false).isEmpty(), "gar kein Platz");
        assertTrue(umzug(drei(13), 3, null, null, 100, id -> false).isEmpty(), "alle noch zu frisch da");
        assertTrue(umzug(drei(14), 3, null, null, 0, id -> false).isEmpty(), "ohne Glück fragt niemand");
        assertTrue(umzug(drei(14), 3, null, null, 100, id -> true).isEmpty(), "alle ausgenommen");
        // Pause nach dem letzten Ein- oder Auszug
        assertTrue(umzug(drei(30), 3, HEUTE.minusDays(9), null, 100, id -> false).isEmpty());
        assertTrue(umzug(drei(30), 3, null, HEUTE.minusDays(9), 100, id -> false).isEmpty());
        assertTrue(umzug(drei(30), 3, HEUTE.minusDays(10), HEUTE.minusDays(10), 100, id -> false).isPresent());
        // Immer nur einer auf einmal: Wer schon fragt oder packt, hält alle anderen auf
        List<Stadt.Nachbar> fragt = new ArrayList<>(drei(30));
        fragt.set(0, fragt.getFirst().fragtNachUmzug(HEUTE.minusDays(1)));
        assertTrue(umzug(fragt, 3, null, null, 100, id -> false).isEmpty());
        List<Stadt.Nachbar> packt = new ArrayList<>(drei(30));
        packt.set(0, packt.getFirst().ziehtAus(HEUTE.plusDays(1)));
        assertTrue(umzug(packt, 3, null, null, 100, id -> false).isEmpty());
    }

    @Test
    void whoWasAskedToStayStaysAndExceptionsAreKept() {
        List<Stadt.Nachbar> l = new ArrayList<>(drei(30));
        l.set(0, l.get(0).bleibtBis(HEUTE));            // bleibt bis heute: noch nicht wieder dran
        l.set(1, l.get(1).bleibtBis(HEUTE.minusDays(1))); // vorbei: darf wieder fragen
        for (int i = 0; i < 40; i++) {
            Optional<Stadt.Nachbar> n = Nachbarschaft.umzugWaehlen(l, 3, null, null, HEUTE, 14, 10, 100,
                    id -> id.equals("c"), new SplittableRandom(i));
            assertEquals("b", n.orElseThrow().id());
        }
    }

    @Test
    void movingNeighboursKeepTheirWord() {
        Stadt.Nachbar n = new Stadt.Nachbar("a", 0, HEUTE).mitSpruch("famos");
        assertTrue(n.fragtNachUmzug(HEUTE).fragt());
        assertEquals("famos", n.fragtNachUmzug(HEUTE).ziehtAus(HEUTE.plusDays(1)).spruch());
        assertFalse(n.fragtNachUmzug(HEUTE).ziehtAus(HEUTE.plusDays(1)).fragt());
        assertFalse(n.fragtNachUmzug(HEUTE).bleibtBis(HEUTE.plusDays(30)).fragt());
        assertFalse(n.fragt());
    }

    // ---- Lieblingswörter -------------------------------------------------------------------------

    @Test
    void wordSuggestionsAreThreeNewWords() {
        List<String> liste = List.of("hui", "holla", "juchhu", "tralala", "knorke", "dufte");
        for (int i = 0; i < 60; i++) {
            List<String> neu = Nachbarschaft.vorschlaege(liste, "mampf", "mampf", new SplittableRandom(i));
            assertEquals(3, neu.size());
            assertEquals(3, Set.copyOf(neu).size(), "drei verschiedene: " + neu);
            assertTrue(liste.containsAll(neu), "nur aus der Liste: " + neu);
            // Mit beigebrachtem Wort: das aktuelle fehlt, und das eigene ist als drittes wieder dabei
            List<String> zurueck = Nachbarschaft.vorschlaege(liste, "mampf", "hui", new SplittableRandom(i));
            assertEquals(3, Set.copyOf(zurueck).size(), "drei verschiedene: " + zurueck);
            assertFalse(zurueck.contains("hui"), "das aktuelle Wort braucht man nicht noch einmal");
            assertEquals("mampf", zurueck.get(2));
        }
        // Selbst mit fast leerer Liste gibt es drei Antworten
        assertEquals(3, Nachbarschaft.vorschlaege(List.of("hui"), "mampf", "mampf", new SplittableRandom(1)).size());
        assertEquals(3, Nachbarschaft.vorschlaege(List.of(), "mampf", "mampf", new SplittableRandom(1)).size());
    }

    // ---- Erinnerungen ----------------------------------------------------------------------------

    @Test
    void memoriesAlwaysCarryTheDefiniteArticle() {
        assertEquals("den Hecht", Erinnerungen.bestimmt("einen Hecht"));
        assertEquals("die Mohnblume", Erinnerungen.bestimmt("eine Mohnblume"));
        assertEquals("das Ei", Erinnerungen.bestimmt("ein Ei"));
        assertEquals("die Süßbeeren", Erinnerungen.bestimmt("ein paar Süßbeeren"));
        ItemDef hecht = new ItemDef("hecht", "Hecht", Genus.M, ItemDef.Gruppe.FISCH, 300, 16, "");
        assertEquals("den Hecht", Erinnerungen.geschenk(Optional.of(hecht), "minecraft:cod", Geschmack.Art.FISCH));
        assertEquals("den Diamanten", Erinnerungen.geschenk(Optional.empty(), "minecraft:diamond", Geschmack.Art.SCHMUCK));
        assertEquals("die Wolle", Erinnerungen.geschenk(Optional.empty(), "minecraft:pink_wool", Geschmack.Art.STOFF));
        assertEquals("den Setzling", Erinnerungen.geschenk(Optional.empty(), "minecraft:cherry_sapling", Geschmack.Art.PFLANZE));
        assertEquals("das Funkelding", Erinnerungen.geschenk(Optional.empty(), "minecraft:raw_gold", Geschmack.Art.SCHMUCK));
        // Alles, was als Wunsch vorkommt, und alle festen Texte
        for (Wunsch w : Wunsch.ALLTAG) {
            String t = Erinnerungen.geschenk(Optional.empty(), w.key(), Geschmack.Art.SONSTIGES);
            assertTrue(t.matches("(den|die|das) \\S.*"), w.key() + ": " + t);
        }
        for (String t : Erinnerungen.bekannteTexte()) assertTrue(t.matches("(den|die|das) \\S.*"), t);
    }

    @Test
    void memoriesAreToldFromTheNextDayForTwoWeeks() {
        Spielstand.Erinnerung e = new Spielstand.Erinnerung("geschenk", "den Hecht", HEUTE);
        assertFalse(Erinnerungen.erzaehlbar(e, HEUTE), "nicht schon am selben Tag");
        assertTrue(Erinnerungen.erzaehlbar(e, HEUTE.plusDays(1)));
        assertTrue(Erinnerungen.erzaehlbar(e, HEUTE.plusDays(Erinnerungen.FRISCH_TAGE)));
        assertFalse(Erinnerungen.erzaehlbar(e, HEUTE.plusDays(Erinnerungen.FRISCH_TAGE + 1)));
        assertFalse(Erinnerungen.erzaehlbar(null, HEUTE));
    }
}
