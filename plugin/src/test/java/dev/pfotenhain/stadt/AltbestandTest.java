package dev.pfotenhain.stadt;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Städte von vor 1.1: Was jemand früher gebaut hat, lässt sich abbauen, die Landschaft nicht. */
class AltbestandTest {

    private static final long[] SEEDS = {7919L, 20261207L, 4711L};

    @Test
    void theLandscapeItselfIsNeverForeign() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG);
            int stuecke = 0;
            for (int x = -StadtLayout.GRENZE; x <= StadtLayout.GRENZE; x++) {
                for (int z = -StadtLayout.GRENZE; z <= StadtLayout.GRENZE; z++) {
                    int h = l.hoehe(x, z);
                    String wo = seed + ": " + x + ", " + z;
                    assertFalse(Altbestand.fremd(l, x, h, z, Altbestand.material(l.oben(x, z).id)), wo);
                    assertFalse(Altbestand.fremd(l, x, h - 2, z, Altbestand.material(l.unter(x, z).id)), wo);
                    assertFalse(Altbestand.fremd(l, x, h - 9, z, Material.STONE), wo);
                    for (StadtLayout.Stueck s : l.stuecke(x, z)) {
                        stuecke++;
                        assertFalse(Altbestand.fremd(l, x, s.y(), z, Altbestand.material(s.block())), wo + " " + s);
                    }
                }
            }
            assertTrue(stuecke > 300, "Laternen, Zäune, Blumen und Treppen gehören zum Plan");
        }
    }

    @Test
    void whatSomeoneBuiltIsForeign() {
        StadtLayout l = StadtLayout.erzeugen(SEEDS[0], StadtLayout.ALTE_FASSUNG);
        int[] w = wiese(l);
        int h = l.hoehe(w[0], w[1]);
        for (Material m : List.of(Material.OAK_FENCE, Material.LANTERN, Material.COBBLESTONE, Material.DIRT, Material.STONE)) {
            assertTrue(Altbestand.fremd(l, w[0], h + 1, w[1], m), "auf der Wiese: " + m);
        }
        assertTrue(Altbestand.fremd(l, w[0], h, w[1], Material.COBBLESTONE), "ein alter Weg im Boden");
        assertTrue(Altbestand.fremd(l, w[0], h, w[1], Material.STONE), "Steinplatten statt Gras");
        assertTrue(Altbestand.fremd(l, w[0], h - 2, w[1], Material.TORCH), "eine Fackel im Keller");
        for (Material m : List.of(Material.DIRT, Material.DIRT_PATH, Material.FARMLAND, Material.SAND)) {
            assertFalse(Altbestand.fremd(l, w[0], h, w[1], m), "Boden bleibt Boden: " + m);
        }
        assertFalse(Altbestand.fremd(l, w[0], h + 1, w[1], Material.AIR));
        assertEquals(Material.OAK_STAIRS, Altbestand.material("minecraft:oak_stairs[facing=north,half=bottom]"));
    }

    @Test
    void onlyInOldTownsAndNeverWhatThePluginBuilt() {
        StadtLayout alt = StadtLayout.erzeugen(SEEDS[0], StadtLayout.ALTE_FASSUNG);
        int[] w = wiese(alt);
        int y = alt.hoehe(w[0], w[1]) + 1;
        Set<Integer> haus = Set.of(y + 5);
        Set<Integer> obst = Set.of(y + 6);
        Set<Integer> baum = Set.of(y + 7);
        Altbestand a = bestand(alt, true, haus, obst, baum);
        assertTrue(a.enthaelt(block(y, Material.OAK_FENCE, null)), "ein Zaun von früher");
        assertTrue(a.enthaelt(block(y, Material.OAK_LOG, null)), "eine Wand aus Holz");
        assertFalse(a.enthaelt(block(y + 5, Material.OAK_PLANKS, null)), "das Haus");
        assertFalse(a.enthaelt(block(y + 6, Material.OAK_LEAVES, laub(true))), "ein Obstbaum");
        assertFalse(a.enthaelt(block(y + 7, Material.OAK_LOG, null)), "ein Baum");
        assertTrue(a.enthaelt(block(y, Material.OAK_LEAVES, laub(true))), "eine gesetzte Hecke");
        assertFalse(a.enthaelt(block(y, Material.OAK_LEAVES, laub(false))), "gewachsenes Laub");
        assertFalse(a.enthaelt(block(Nachbarzimmer.Y + 1, Material.OAK_PLANKS, null)), "das Zimmer eines Nachbarn");

        StadtLayout neu = StadtLayout.erzeugen(SEEDS[0], StadtLayout.FASSUNG);
        assertFalse(bestand(neu, true, haus, obst, baum).enthaelt(block(y + 20, Material.OAK_FENCE, null)),
                "in neuen Städten merkt sich das Plugin, was gesetzt wird");
        assertFalse(bestand(alt, false, haus, obst, baum).enthaelt(block(y, Material.OAK_FENCE, null)), "hier steht keine Stadt");
    }

    /** Eine Stelle auf der Wiese, an der der Plan nichts vorsieht. */
    private static int[] wiese(StadtLayout l) {
        for (int x = -60; x <= 60; x++) {
            for (int z = -60; z <= 60; z++) {
                if (l.feld(x, z) == StadtLayout.Feld.GRAS && l.oben(x, z) == StadtLayout.Boden.GRAS && l.stuecke(x, z).isEmpty()) {
                    return new int[]{x, z};
                }
            }
        }
        throw new AssertionError("keine Wiese");
    }

    private static Altbestand bestand(StadtLayout l, boolean stadt, Set<Integer> haus, Set<Integer> obst, Set<Integer> baum) {
        Parzellen.Zelle zelle = Parzellen.zelleBei(0, 0);
        int[] w = wiese(l);
        Stadt s = stadt ? new Stadt(new UUID(0, 1), "Mika", "Kleebach", zelle, LocalDate.of(2026, 12, 7),
                Stadt.Tor.OFFEN, "oak", "spruce") : null;
        return new Altbestand(ort -> Optional.of(new StadtService.Lage(zelle, l, w[0], w[1], s)),
                (st, b) -> haus.contains(b.getY()), b -> obst.contains(b.getY()), b -> baum.contains(b.getY()));
    }

    private static Block block(int y, Material m, BlockData daten) {
        return (Block) Proxy.newProxyInstance(AltbestandTest.class.getClassLoader(), new Class<?>[]{Block.class}, (p, methode, args) ->
                switch (methode.getName()) {
                    case "getLocation" -> new Location(null, 0, y, 0);
                    case "getY" -> y;
                    case "getType" -> m;
                    case "getBlockData" -> daten;
                    default -> throw new UnsupportedOperationException(methode.getName());
                });
    }

    private static Leaves laub(boolean gesetzt) {
        return (Leaves) Proxy.newProxyInstance(AltbestandTest.class.getClassLoader(), new Class<?>[]{Leaves.class}, (p, methode, args) -> {
            if (methode.getName().equals("isPersistent")) return gesetzt;
            throw new UnsupportedOperationException(methode.getName());
        });
    }
}
