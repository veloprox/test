package dev.pfotenhain.bewohner;

import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Freundschaftsstufen, Wünsche und Spaziergänge. */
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
}
