package dev.pfotenhain.stadt;

import dev.pfotenhain.musik.AmbienceDirector;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Draußen in der Stadt: was man selbst gesetzt hat, Pflanzen und der Rest der Landschaft. */
class SchutzTest {

    @Test
    void positionenImChunkSindEindeutig() {
        int a = Gesetzt.packen(0, 64, 0);
        assertNotEquals(a, Gesetzt.packen(1, 64, 0));
        assertNotEquals(a, Gesetzt.packen(0, 65, 0));
        assertNotEquals(a, Gesetzt.packen(0, 64, 1));
        assertEquals(a, Gesetzt.packen(16, 64, -16), "nur die Lage im Chunk zählt");
        assertTrue(Gesetzt.packen(15, -64, 15) > 0, "auch ganz unten positiv");
        assertTrue(Gesetzt.packen(0, 319, 0) > Gesetzt.packen(15, 318, 15), "nach Höhe sortiert");
    }

    @Test
    void listeBleibtSortiertUndOhneDoppelte() {
        int[] l = new int[0];
        for (int v : new int[]{50, 10, 30, 10, 70}) l = Gesetzt.einfuegen(l, v);
        assertArrayEquals(new int[]{10, 30, 50, 70}, l);
        assertSame(l, Gesetzt.einfuegen(l, 30), "schon drin: dasselbe Feld");
        l = Gesetzt.entfernen(l, 30);
        assertArrayEquals(new int[]{10, 50, 70}, l);
        assertSame(l, Gesetzt.entfernen(l, 99), "nicht drin: dasselbe Feld");
        l = Gesetzt.entfernen(Gesetzt.entfernen(Gesetzt.entfernen(l, 10), 50), 70);
        assertEquals(0, l.length);
        assertTrue(Arrays.binarySearch(Gesetzt.einfuegen(l, 5), 5) >= 0);
    }

    @Test
    void blumenUndGrasDarfManPfluecken() {
        assertTrue(StadtSchutz.pflanze(Material.POPPY));
        assertTrue(StadtSchutz.pflanze(Material.SUNFLOWER));
        assertTrue(StadtSchutz.pflanze(Material.SHORT_GRASS));
        assertTrue(StadtSchutz.pflanze(Material.OAK_SAPLING));
        assertFalse(StadtSchutz.pflanze(Material.GRASS_BLOCK), "die Wiese selbst nicht");
        assertFalse(StadtSchutz.pflanze(Material.OAK_LOG), "Bäume nicht mit der Hand");
        assertFalse(StadtSchutz.pflanze(Material.CHERRY_LEAVES));
    }

    @Test
    void regenDrinnenIstDerselbeKlang() {
        assertEquals("regen", AmbienceDirector.klang("regen_drinnen"));
        assertEquals("kamin", AmbienceDirector.klang("kamin"));
    }
}
