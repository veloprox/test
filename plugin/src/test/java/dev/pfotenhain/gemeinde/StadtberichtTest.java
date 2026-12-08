package dev.pfotenhain.gemeinde;

import dev.pfotenhain.gemeinde.Stadtbericht.Kategorie;
import dev.pfotenhain.stadt.StadtLayout;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StadtberichtTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 8);
    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L};

    /** Was Mira in einer frisch gegründeten Stadt zählt: Bäume und Blumen laut Stadtplan, im Zählgebiet. */
    private static Stadtbericht frisch(StadtLayout l, int baeumeProzent) {
        long baeume = l.baeume().stream().filter(b -> b.x() >= BerichtService.X1 && b.x() <= BerichtService.X2
                && b.z() >= BerichtService.Z1 && b.z() <= BerichtService.Z2).count();
        return new Stadtbericht(TAG, (int) (baeume * baeumeProzent / 100), l.blumen(), 0, 0);
    }

    @Test
    void aFreshTownHasThreePawsAndTheFirstBuildingBringsTheFourth() {
        for (long seed : SEEDS) {
            Stadtbericht b = frisch(StadtLayout.erzeugen(seed), 100);
            String s = "Seed " + seed + ": " + b;
            assertEquals(3, b.pfoten(), s);
            assertEquals(Kategorie.BAUWERKE, b.schwaechste(), s);
            assertEquals(4, new Stadtbericht(TAG, b.baeume(), b.blumen(), 0, 1).pfoten(), s);
            // auch wenn beim Bauen der Welt ein paar Bäume nicht wachsen
            assertEquals(3, frisch(StadtLayout.erzeugen(seed), 80).pfoten(), s);
            // und ein paar Stück Treibgut liegen bleiben
            assertEquals(3, new Stadtbericht(TAG, b.baeume(), b.blumen(), 3, 0).pfoten(), s);
        }
    }

    @Test
    void pawsRunFromOneToFive() {
        assertEquals(1, new Stadtbericht(TAG, 0, 0, 50, 0).pfoten());
        assertEquals(0, new Stadtbericht(TAG, 0, 0, 50, 0).summe());
        assertEquals(5, new Stadtbericht(TAG, 1000, 1000, 0, 100).pfoten());
        assertEquals(20, new Stadtbericht(TAG, 1000, 1000, 0, 100).summe());
        int vorher = 0;
        for (int s = 0; s <= 20; s++) {
            int p = new Stadtbericht(TAG, s * 10, s * 15, 0, s).pfoten();
            assertTrue(p >= vorher, "mehr von allem, nie weniger Pfoten");
            vorher = p;
        }
    }

    @Test
    void pointsPerCategory() {
        Stadtbericht b = new Stadtbericht(TAG, 129, 180, 2, 6);
        assertEquals(3, b.punkte(Kategorie.BAEUME));
        assertEquals(3, b.punkte(Kategorie.BLUMEN));
        assertEquals(3, b.punkte(Kategorie.ORDNUNG));
        assertEquals(4, b.punkte(Kategorie.BAUWERKE));
        assertEquals(13, b.summe());
        assertEquals(4, b.pfoten());
        assertEquals(1, b.bisNaechsterPunkt(Kategorie.BAEUME));
        assertEquals(60, b.bisNaechsterPunkt(Kategorie.BLUMEN));
        assertEquals(3, b.bisNaechsterPunkt(Kategorie.BAUWERKE));
        assertEquals(0, b.bisNaechsterPunkt(Kategorie.ORDNUNG), "Ordnung zählt nicht hoch");

        int[] ordnung = {5, 4, 3, 2, 1, 1, 0, 0};
        for (int t = 0; t < ordnung.length; t++) {
            assertEquals(ordnung[t], new Stadtbericht(TAG, 0, 0, t, 0).punkte(Kategorie.ORDNUNG), t + " Stück Treibgut");
        }
        Stadtbericht voll = new Stadtbericht(TAG, 500, 500, 0, 50);
        for (Kategorie k : Kategorie.values()) assertEquals(0, voll.bisNaechsterPunkt(k), k.id());
    }

    @Test
    void weakestCategoryPrefersBuildingsThenFlowersThenOrderThenTrees() {
        assertEquals(Kategorie.BAUWERKE, new Stadtbericht(TAG, 0, 0, 9, 0).schwaechste(), "alles gleich schwach");
        assertEquals(Kategorie.BLUMEN, new Stadtbericht(TAG, 0, 0, 9, 9).schwaechste());
        assertEquals(Kategorie.ORDNUNG, new Stadtbericht(TAG, 0, 300, 9, 9).schwaechste());
        assertEquals(Kategorie.BAEUME, new Stadtbericht(TAG, 0, 300, 0, 9).schwaechste());
        assertEquals(Kategorie.BLUMEN, new Stadtbericht(TAG, 180, 120, 0, 9).schwaechste());
    }

    @Test
    void pawTextAndSaving() {
        assertEquals("✿✿✿··", Stadtbericht.pfotenText(3));
        assertEquals("·····", Stadtbericht.pfotenText(0));
        assertEquals("✿✿✿✿✿", Stadtbericht.pfotenText(5));
        Stadtbericht b = new Stadtbericht(TAG, 181, 122, 1, 2);
        assertEquals(b, Stadtbericht.ausMap(b.alsMap()));
        assertNull(Stadtbericht.ausMap(null));
        assertNull(Stadtbericht.ausMap(Map.of("baeume", 3)));
        assertNull(Stadtbericht.ausMap(Map.of("tag", "gestern")));
        assertEquals(new Stadtbericht(TAG, 0, 0, 0, 0), Stadtbericht.ausMap(Map.of("tag", "2026-12-08", "baeume", -5, "blumen", "viele")));
    }
}
