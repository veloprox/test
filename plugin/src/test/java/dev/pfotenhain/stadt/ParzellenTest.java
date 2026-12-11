package dev.pfotenhain.stadt;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParzellenTest {

    @Test
    void spiralVisitsEveryCellOnceAndStaysCompact() {
        Set<Long> gesehen = new HashSet<>();
        Parzellen.Zelle vorher = null;
        for (int n = 0; n < 25 * 25; n++) {
            Parzellen.Zelle z = Parzellen.spirale(n);
            assertTrue(gesehen.add(z.key()), "doppelt: " + z + " bei " + n);
            if (vorher != null) {
                assertEquals(1, Math.abs(z.x() - vorher.x()) + Math.abs(z.z() - vorher.z()), "Sprung bei " + n);
            }
            vorher = z;
        }
        // Die ersten (2k+1)² Zellen füllen genau das Quadrat mit Radius k: Städte liegen dicht beieinander.
        for (int k = 0; k <= 12; k++) {
            int n = (2 * k + 1) * (2 * k + 1);
            for (int i = 0; i < n; i++) {
                Parzellen.Zelle z = Parzellen.spirale(i);
                assertTrue(Math.max(Math.abs(z.x()), Math.abs(z.z())) <= k, z + " liegt außerhalb von Ring " + k);
            }
        }
        assertEquals(new Parzellen.Zelle(0, 0), Parzellen.spirale(0));
    }

    @Test
    void cellsFollowTheirCentersAndNeverSplitAChunk() {
        assertEquals(new Parzellen.Zelle(0, 0), Parzellen.zelleBei(511, -512));
        assertEquals(new Parzellen.Zelle(1, -1), Parzellen.zelleBei(512, -513));
        for (int n = 0; n < 200; n++) {
            Parzellen.Zelle z = Parzellen.spirale(n);
            assertEquals(z, Parzellen.zelleBei(z.mitteX(), z.mitteZ()));
            assertEquals(z, Parzellen.zelleBei(z.mitteX() + Parzellen.ZELLE / 2 - 1, z.mitteZ() - Parzellen.ZELLE / 2));
        }
        for (int cx = -200; cx <= 200; cx++) {
            assertEquals(Parzellen.zelleBei(cx * 16, 0), Parzellen.zelleBei(cx * 16 + 15, 0), "Chunk " + cx);
        }
    }

    @Test
    void everyCellHasItsOwnKeyAndSeed() {
        Set<Long> keys = new HashSet<>();
        Set<Long> seeds = new HashSet<>();
        for (int x = -40; x <= 40; x++) {
            for (int z = -40; z <= 40; z++) {
                Parzellen.Zelle c = new Parzellen.Zelle(x, z);
                assertTrue(keys.add(c.key()));
                seeds.add(Parzellen.seed(42, c));
            }
        }
        assertEquals(keys.size(), seeds.size());
        Parzellen.Zelle c = new Parzellen.Zelle(3, -7);
        assertEquals(Parzellen.seed(42, c), Parzellen.seed(42, c));
        assertNotEquals(Parzellen.seed(42, c), Parzellen.seed(43, c));
    }

    @Test
    void variantZeroIsTheOldSeedAndEveryVariantDiffers() {
        for (long welt : new long[]{0L, 2026L, -99L}) {
            for (int n = 0; n < 40; n++) {
                Parzellen.Zelle z = Parzellen.spirale(n);
                assertEquals(Parzellen.seed(welt, z), Parzellen.seed(welt, z, 0), "Variante 0 = Städte von vor 1.1");
                Set<Long> seeds = new HashSet<>();
                for (int v = 0; v < 25; v++) seeds.add(Parzellen.seed(welt, z, v));
                assertEquals(25, seeds.size(), "jede Variante ist eine eigene Gegend");
            }
        }
    }
}
