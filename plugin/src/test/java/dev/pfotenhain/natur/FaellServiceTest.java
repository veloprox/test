package dev.pfotenhain.natur;

import dev.pfotenhain.stadt.Baumfaeller.Pos;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bäume fällen: was ohne Server zu prüfen ist (Laubfarben, Setzlinge, Zuordnung, Ressourcenpaket). */
class FaellServiceTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path PACK = Path.of("..", "resourcepack");

    @Test
    void everySeasonHasItsLeafColour() throws IOException {
        Path ordner = RES.resolve("datapack/data/pfotenhain/worldgen/biome");
        List<Path> biome;
        try (Stream<Path> dateien = Files.list(ordner)) {
            biome = dateien.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertFalse(biome.isEmpty());
        for (Path p : biome) {
            assertNotEquals(FaellService.STANDARD, FaellService.laubfarbe(Files.readString(p)), p.getFileName().toString());
        }
        assertEquals(0xE08A35, FaellService.laubfarbe("{\"effects\": {\"foliage_color\": \"#e08a35\"}}"));
        assertEquals(0x123456, FaellService.laubfarbe("{\"effects\": {\"foliage_color\": 1193046}}"));
        assertEquals(FaellService.STANDARD, FaellService.laubfarbe("{\"effects\": {}}"));
    }

    @Test
    void leavesGiveTheMatchingSapling() {
        assertEquals(Material.OAK_SAPLING, FaellService.setzling(Material.OAK_LEAVES));
        assertEquals(Material.BIRCH_SAPLING, FaellService.setzling(Material.BIRCH_LEAVES));
        assertEquals(Material.SPRUCE_SAPLING, FaellService.setzling(Material.SPRUCE_LEAVES));
        assertEquals(Material.CHERRY_SAPLING, FaellService.setzling(Material.CHERRY_LEAVES));
        assertEquals(Material.DARK_OAK_SAPLING, FaellService.setzling(Material.DARK_OAK_LEAVES));
        assertEquals(Material.PALE_OAK_SAPLING, FaellService.setzling(Material.PALE_OAK_LEAVES));
        assertEquals(Material.AZALEA, FaellService.setzling(Material.AZALEA_LEAVES));
        assertEquals(Material.FLOWERING_AZALEA, FaellService.setzling(Material.FLOWERING_AZALEA_LEAVES));
        assertEquals(Material.MANGROVE_PROPAGULE, FaellService.setzling(Material.MANGROVE_LEAVES));
        assertEquals(Material.POPLAR_SAPLING, FaellService.setzling(Material.ORANGE_POPLAR_LEAVES));
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.name().endsWith("_LEAVES")) continue;
            assertNotNull(FaellService.setzling(m), "Setzling zu " + m);
        }
    }

    @Test
    void thePackDrawsLeavesInTheSeasonsColour() throws IOException {
        for (Material m : FaellService.GEFAERBT) {
            String typ = m.name().toLowerCase(Locale.ROOT).replace("_leaves", "");
            Path p = PACK.resolve("assets/pfotenhain/items/laub/" + typ + ".json");
            assertTrue(Files.isRegularFile(p), "fehlt (python3 -m tools.pack.build): " + p);
            String json = Files.readString(p);
            assertTrue(json.contains("\"minecraft:block/" + typ + "_leaves\""), p.toString());
            assertTrue(json.contains("\"minecraft:dye\""), "Farbe aus dyed_color: " + p);
        }
        assertTrue(Files.isRegularFile(PACK.resolve(FaellService.PAKET_PFAD)));
        assertTrue(FaellService.PAKET_PFAD.startsWith("assets/" + FaellService.LAUB_MODELL.replace(":", "/items/")));
    }

    @Test
    void woodBelongsToTheNearestTrunk() {
        List<Pos> fuesse = List.of(new Pos(0, 1, 0), new Pos(6, 1, 0));
        BiPredicate<Pos, Pos> eigen = FaellService.naechsterStamm(fuesse, q -> true);
        assertTrue(eigen.test(fuesse.get(0), new Pos(2, 6, 0)));
        assertFalse(eigen.test(fuesse.get(0), new Pos(4, 6, 0)), "näher am Nachbarn");
        assertTrue(eigen.test(fuesse.get(0), new Pos(3, 6, 0)), "genau dazwischen: gehört beiden");
        assertTrue(eigen.test(fuesse.get(1), new Pos(3, 6, 0)));
        assertFalse(FaellService.naechsterStamm(fuesse, q -> false).test(fuesse.get(0), new Pos(0, 2, 0)), "passt nicht");
        assertEquals(fuesse.get(1), FaellService.naechster(fuesse, new Pos(5, 9, 2)));
    }

    @Test
    void splintersAreSpreadEvenly() {
        List<Integer> l = IntStream.range(0, 100).boxed().toList();
        List<Integer> a = FaellService.auswahl(l, 10);
        assertEquals(10, a.size());
        assertEquals(0, a.get(0));
        assertEquals(90, a.get(9));
        assertSame(l, FaellService.auswahl(l, 200));
    }

    @Test
    void theTreeLiesForAMomentAfterTheImpact() {
        assertEquals((Baumsturz.SCHRITTE + 1) * Baumsturz.SCHRITT, FaellService.AUFPRALL);
        assertTrue(FaellService.LIEGEN >= 20, "etwa eine Sekunde und mehr");
    }
}
