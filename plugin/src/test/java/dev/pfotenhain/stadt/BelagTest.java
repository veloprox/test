package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Beläge der Pflasterkelle und was sich die Kelle unter einem Weg merkt. */
class BelagTest {

    @Test
    void belaegePassenInsMenue() {
        // zwei Reihen zu sieben Knöpfen im Menü der Kelle
        assertTrue(Belag.values().length <= 14, "höchstens 14 Beläge");
        Set<String> ids = new HashSet<>();
        Set<String> namen = new HashSet<>();
        for (Belag b : Belag.values()) {
            assertTrue(b.id().matches("[a-z]+"), b.id());
            assertTrue(ids.add(b.id()), "doppelte ID " + b.id());
            assertTrue(namen.add(b.deutsch()), "doppelter Name " + b.deutsch());
            assertTrue(b.deutsch().length() <= 20, b.id() + ": Name zu lang");
            assertFalse(b.anteile().isEmpty(), b.id());
            assertTrue(b.anteile().size() <= 3, b.id() + ": höchstens drei Blöcke");
            for (Belag.Anteil a : b.anteile()) {
                assertTrue(a.gewicht() > 0, b.id());
                assertTrue(Belag.untergrund(a.block()), b.id() + ": " + a.block() + " lässt sich nicht umlegen");
            }
            assertEquals(Optional.of(b), Belag.von(b.id()));
        }
        assertEquals(Optional.empty(), Belag.von("marmor"));
        assertEquals(Optional.empty(), Belag.von(null));
    }

    @Test
    void jedeStelleBehaeltIhrenStein() {
        for (Belag b : Belag.values()) {
            for (int i = 0; i < 200; i++) {
                int x = i * 7 - 300;
                int z = i * 13 - 900;
                Material m = b.an(x, 64, z);
                assertTrue(b.enthaelt(m), b.id());
                assertEquals(m, b.an(x, 64, z), "gleiche Stelle, gleicher Stein");
            }
        }
    }

    @Test
    void dieMischungFolgtDenGewichten() {
        for (Belag b : Belag.values()) {
            if (b.anteile().size() < 2) continue;
            Map<Material, Integer> zahl = new EnumMap<>(Material.class);
            int n = 0;
            for (int x = -60; x < 60; x++) {
                for (int z = -60; z < 60; z++) {
                    zahl.merge(b.an(x, 70 + (x & 3), z), 1, Integer::sum);
                    n++;
                }
            }
            int summe = b.anteile().stream().mapToInt(Belag.Anteil::gewicht).sum();
            for (Belag.Anteil a : b.anteile()) {
                double soll = (double) a.gewicht() / summe;
                double ist = zahl.getOrDefault(a.block(), 0) / (double) n;
                assertTrue(Math.abs(ist - soll) < 0.03, b.id() + " " + a.block() + ": " + ist + " statt " + soll);
            }
        }
    }

    @Test
    void untergrundUndPlatzDarueber() {
        for (Material m : List.of(Material.GRASS_BLOCK, Material.DIRT, Material.PODZOL, Material.SAND, Material.DIRT_PATH,
                Material.COBBLESTONE, Material.POLISHED_ANDESITE, Material.MUD_BRICKS, Material.BRICKS)) {
            assertTrue(Belag.untergrund(m), m.name());
        }
        // Felsen, Wasser, Holz von Häusern und Erze bleiben, wie sie sind
        for (Material m : List.of(Material.STONE, Material.WATER, Material.OAK_PLANKS, Material.IRON_ORE, Material.AIR,
                Material.BEDROCK, Material.TUFF, Material.GLASS)) {
            assertFalse(Belag.untergrund(m), m.name());
        }
        for (Material m : List.of(Material.AIR, Material.CAVE_AIR, Material.SHORT_GRASS, Material.TALL_GRASS, Material.FERN,
                Material.SNOW, Material.LEAF_LITTER)) {
            assertTrue(Belag.frei(m), m.name());
        }
        // Blumen bleiben stehen: Der Weg lässt ihre Stelle aus
        for (Material m : List.of(Material.POPPY, Material.ROSE_BUSH, Material.OXEYE_DAISY, Material.OAK_SAPLING,
                Material.STONE, Material.TORCH, Material.WATER)) {
            assertFalse(Belag.frei(m), m.name());
        }
        assertTrue(Belag.faellt(Material.GRAVEL));
        assertFalse(Belag.faellt(Material.COBBLESTONE));
        assertTrue(Belag.belagBlock(Material.MOSSY_COBBLESTONE));
        assertFalse(Belag.belagBlock(Material.DIRT));
    }

    /** Wege kommen auf Natur, auf den Boden, mit dem die Stadt entstand, und auf Selbstgesetztes; nie auf Geschütztes. */
    @Test
    void wegeKommenNurAufDenRichtigenBoden() {
        BooleanSupplier ja = () -> true;
        BooleanSupplier nein = () -> false;
        BooleanSupplier nieFragen = () -> {
            throw new AssertionError("natürlicher Boden braucht keine Ausnahme");
        };
        for (Material m : List.of(Material.GRASS_BLOCK, Material.DIRT, Material.SAND, Material.GRAVEL, Material.DIRT_PATH,
                Material.PACKED_MUD, Material.MOSS_BLOCK)) {
            assertTrue(Belag.natur(m), m.name());
            assertTrue(Belag.ersetzbar(m, false, nieFragen), m.name());
            assertFalse(Belag.ersetzbar(m, true, ja), m + ": Bauwerk, Tafel, Rathaus und Gründungsbaum bleiben");
        }
        // Pflaster, Ziegel und Bretter nur mit einer Ausnahme (Boden der Stadt, selbst gesetzt, schon ein Weg)
        for (Material m : List.of(Material.COBBLESTONE, Material.MUD_BRICKS, Material.BRICKS, Material.POLISHED_ANDESITE,
                Material.SPRUCE_PLANKS, Material.STONE_BRICKS)) {
            assertFalse(Belag.natur(m), m.name());
            assertFalse(Belag.ersetzbar(m, false), m + ": Brücken, Dächer und Treppen der Stadt bleiben");
            assertFalse(Belag.ersetzbar(m, false, nein, nein, nein), m.name());
            assertTrue(Belag.ersetzbar(m, false, nein, ja), m.name());
            assertFalse(Belag.ersetzbar(m, true, ja, ja), m.name());
        }
        // Was gar kein Boden für Wege ist, wird es auch mit Ausnahme nicht
        for (Material m : List.of(Material.OAK_PLANKS, Material.STONE, Material.GLASS, Material.WATER)) {
            assertFalse(Belag.ersetzbar(m, false, ja), m.name());
        }
        // Den Boden des Stadtplans kennt Minecraft, und Dorfplatz, Bahnsteig und Pfade lassen sich umpflastern
        for (StadtLayout.Boden b : StadtLayout.Boden.values()) {
            assertNotNull(Material.matchMaterial(b.id), b.id);
        }
        for (StadtLayout.Boden b : List.of(StadtLayout.Boden.LEHMZIEGEL, StadtLayout.Boden.STAMPFLEHM,
                StadtLayout.Boden.ZIEGEL, StadtLayout.Boden.PFAD, StadtLayout.Boden.ANDESIT, StadtLayout.Boden.KOPFSTEIN)) {
            assertTrue(Belag.untergrund(Material.matchMaterial(b.id)), b.id);
        }
    }

    @Test
    void breiteQuerZurBlickrichtung() {
        assertEquals(1, Belag.quer(BlockFace.NORTH, 1).size());
        assertArrayEquals(new int[]{0, 0}, Belag.quer(BlockFace.NORTH, 1).getFirst());
        // rechts vom Blick nach Norden liegt Osten, rechts vom Blick nach Osten Süden …
        assertArrayEquals(new int[]{1, 0}, Belag.quer(BlockFace.NORTH, 2).get(1));
        assertArrayEquals(new int[]{0, 1}, Belag.quer(BlockFace.EAST, 2).get(1));
        assertArrayEquals(new int[]{-1, 0}, Belag.quer(BlockFace.SOUTH, 2).get(1));
        assertArrayEquals(new int[]{0, -1}, Belag.quer(BlockFace.WEST, 2).get(1));
        for (BlockFace f : List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST)) {
            List<int[]> drei = Belag.quer(f, 3);
            assertEquals(3, drei.size());
            assertArrayEquals(new int[]{0, 0}, drei.getFirst(), "die Mitte zuerst");
            assertEquals(0, drei.get(1)[0] + drei.get(2)[0]);
            assertEquals(0, drei.get(1)[1] + drei.get(2)[1]);
            // quer heißt: senkrecht zur Blickrichtung
            assertEquals(0, drei.get(1)[0] * f.getModX() + drei.get(1)[1] * f.getModZ());
        }
        assertEquals(3, Belag.quer(BlockFace.NORTH, 9).size(), "höchstens drei breit");
        assertEquals(1, Belag.quer(BlockFace.NORTH, 0).size());
    }

    @Test
    void wegbodenMerktSichVorherUndGelegt() {
        Wegboden.Eintrag e = new Wegboden.Eintrag("minecraft:grass_block[snowy=false]", Material.MOSSY_COBBLESTONE);
        String text = Wegboden.text(e);
        assertEquals("minecraft:grass_block[snowy=false]|mossy_cobblestone", text);
        assertEquals(Optional.of(e), Wegboden.lesen(text));
        for (String kaputt : new String[]{null, "", "|", "minecraft:dirt", "minecraft:dirt|", "|cobblestone",
                "minecraft:dirt|gibtsnicht"}) {
            assertEquals(Optional.empty(), Wegboden.lesen(kaputt), String.valueOf(kaputt));
        }
        assertEquals(Material.GRASS_BLOCK, Wegboden.material("minecraft:grass_block[snowy=false]"));
        assertEquals(Material.PODZOL, Wegboden.material("minecraft:podzol"));
        assertEquals(null, Wegboden.material("minecraft:gibtsnicht"));
        // Ein Eintrag gilt, solange dort liegt, was gelegt wurde; ein Trampelpfad darf zu Erde werden.
        assertTrue(e.passt(Material.MOSSY_COBBLESTONE));
        assertFalse(e.passt(Material.OAK_PLANKS), "ein Bauprojekt hat den Weg überbaut");
        Wegboden.Eintrag pfad = new Wegboden.Eintrag("minecraft:grass_block[snowy=false]", Material.DIRT_PATH);
        assertTrue(pfad.passt(Material.DIRT));
        assertFalse(e.passt(Material.DIRT));
    }
}
