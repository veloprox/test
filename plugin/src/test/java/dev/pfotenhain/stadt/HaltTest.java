package dev.pfotenhain.stadt;

import dev.pfotenhain.gemeinde.Projekt;
import dev.pfotenhain.gemeinde.ProjektKatalog;
import dev.pfotenhain.gemeinde.Rathaus;
import dev.pfotenhain.haus.Fassade;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Was Halt braucht, hat Halt: erst die Regeln selbst, dann jedes Gebäude der Stadt. Der Lageplan der Stadt, die
 * Lindengasse und die Wolkeninseln prüfen das in ihren eigenen Tests mit denselben Regeln.
 */
class HaltTest {

    /** Eine kleine Welt aus einzelnen Blöcken, sonst Luft. */
    private static final class Kiste implements Halt.Sicht {
        private final Map<List<Integer>, String> bloecke = new HashMap<>();

        Kiste setze(int x, int y, int z, String block) {
            bloecke.put(List.of(x, y, z), "minecraft:" + block);
            return this;
        }

        @Override
        public String block(int x, int y, int z) {
            return bloecke.getOrDefault(List.of(x, y, z), "minecraft:air");
        }

        boolean haelt() {
            return Halt.haelt(this, 0, 0, 0);
        }
    }

    private static boolean auf(String unten, String block) {
        return new Kiste().setze(0, 0, 0, block).setze(0, -1, 0, unten).haelt();
    }

    private static boolean unter(String oben, String block) {
        return new Kiste().setze(0, 0, 0, block).setze(0, 1, 0, oben).haelt();
    }

    @Test
    void pflanzenBrauchenIhrenBoden() {
        assertTrue(auf("grass_block", "poppy"));
        assertTrue(auf("podzol", "fern"));
        assertTrue(auf("farmland", "short_grass"));
        assertFalse(auf("gravel", "firefly_bush"), "Kies hält keinen Busch");
        assertFalse(auf("dirt_path", "dandelion"), "auf einem Trampelpfad wächst nichts");
        assertFalse(auf("polished_andesite", "allium"));
        assertFalse(auf("air", "azure_bluet"));
        assertTrue(auf("sand", "dead_bush"));
        assertTrue(auf("clay", "flowering_azalea"));
        assertFalse(auf("sand", "azalea"));
        assertTrue(auf("podzol", "brown_mushroom"));
        assertFalse(auf("grass_block", "red_mushroom"), "im Hellen halten Pilze nur auf Podsol und Myzel");
        assertTrue(auf("gravel", "bamboo[leaves=small]"));
        assertTrue(auf("water", "lily_pad"));
        assertFalse(auf("sand", "lily_pad"));
        assertTrue(auf("stone", "potted_poppy"), "ein Topf steht überall");
    }

    @Test
    void wieseGiltAlsErde() {
        for (Material m : List.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.PODZOL,
                Material.MYCELIUM, Material.MOSS_BLOCK, Material.PALE_MOSS_BLOCK, Material.MUD, Material.MUDDY_MANGROVE_ROOTS)) {
            assertTrue(Halt.erde(m), m + " ist Erde");
        }
        for (Material m : List.of(Material.DIRT_PATH, Material.FARMLAND, Material.SAND, Material.GRAVEL, Material.STONE, Material.AIR)) {
            assertFalse(Halt.erde(m), m + " ist keine Erde");
        }
    }

    /**
     * In 26.3 gehören Grasblöcke nicht mehr zum Tag „dirt“. Auf dem echten Server ließ sich deshalb kein Riesenkürbis
     * säen, und über Wiesen flog kaum ein Insekt. Wer Erde meint, fragt {@link Halt#erde}.
     */
    @Test
    void niemandFragtDenTagDirt() throws IOException {
        try (var dateien = Files.walk(Path.of("src/main/java"))) {
            for (Path d : dateien.filter(p -> p.toString().endsWith(".java")).toList()) {
                assertFalse(Files.readString(d).contains("Tag.DIRT"), d + ": Halt.erde(…) statt Tag.DIRT");
            }
        }
    }

    @Test
    void hohePflanzenBrauchenBeideHaelften() {
        Kiste ganz = new Kiste().setze(0, -1, 0, "grass_block").setze(0, 0, 0, "peony[half=lower]").setze(0, 1, 0, "peony[half=upper]");
        assertTrue(ganz.haelt());
        assertTrue(Halt.haelt(ganz, 0, 1, 0));
        assertFalse(auf("grass_block", "peony[half=lower]"));
        assertFalse(auf("lilac[half=lower]", "peony[half=upper]"));
    }

    @Test
    void schilfBrauchtWasserNebenSeinemBoden() {
        assertFalse(auf("sand", "sugar_cane"));
        assertTrue(new Kiste().setze(0, -1, 0, "sand").setze(1, -1, 0, "water").setze(0, 0, 0, "sugar_cane").haelt());
        assertFalse(new Kiste().setze(0, -1, 0, "sand").setze(1, -2, 0, "water").setze(0, 0, 0, "sugar_cane").haelt(),
                "das Wasser liegt einen Block tiefer");
        assertFalse(new Kiste().setze(0, -1, 0, "gravel").setze(1, -1, 0, "water").setze(0, 0, 0, "sugar_cane").haelt(),
                "auf Kies wächst kein Schilf");
        assertTrue(auf("sugar_cane", "sugar_cane"));
    }

    @Test
    void haengendesBrauchtEtwasFestesDarueber() {
        for (String b : List.of("lantern[hanging=true]", "bell[attachment=ceiling,facing=south]", "oak_hanging_sign[attached=false,rotation=0]")) {
            assertTrue(unter("oak_planks", b), b);
            assertTrue(unter("oak_slab[type=bottom]", b), b);
            assertTrue(unter("oak_stairs[facing=north,half=bottom]", b), b);
            assertTrue(unter("oak_fence", b), b);
            assertTrue(unter("iron_chain", b), b);
            assertFalse(unter("oak_slab[type=top]", b), b + " unter einer oberen Stufe");
            assertFalse(unter("oak_leaves[persistent=true]", b), b + " unter Laub");
            assertFalse(unter("air", b), b);
        }
        assertTrue(auf("oak_fence", "lantern[hanging=false]"));
        assertFalse(auf("dirt_path", "oak_door[half=lower]"));
        assertTrue(new Kiste().setze(0, 0, 0, "spruce_wall_sign[facing=south]").setze(0, 0, -1, "stone").haelt());
        assertFalse(new Kiste().setze(0, 0, 0, "spruce_wall_sign[facing=south]").setze(0, 0, 1, "stone").haelt());
    }

    @Test
    void unterFestemWirdPfadZuErde() {
        assertFalse(unter("oak_planks", "dirt_path"));
        assertFalse(unter("oak_fence", "dirt_path"));
        assertTrue(unter("oak_fence_gate[facing=north]", "dirt_path"));
        assertTrue(unter("oak_carpet", "dirt_path"));
        assertTrue(unter("air", "dirt_path"));
        assertFalse(auf("air", "gravel"), "Kies fällt");
        assertFalse(new Kiste().setze(0, 0, 0, "azalea_leaves[distance=7,persistent=false]").haelt());
        assertTrue(new Kiste().setze(0, 0, 0, "azalea_leaves[distance=7,persistent=true]").haelt());
    }

    /** Alle Gebäude, die das Plugin in eine Stadt stellt, auf der Wiese, am Strand oder über dem Fluss. */
    @Test
    void inDerStadtSchwebtNichts() {
        List<String> probleme = new ArrayList<>();
        ProjektKatalog projekte = ProjektKatalog.laden(YamlConfiguration.loadConfiguration(new File("src/main/resources/projekte.yml")), probleme);
        assertEquals(List.of(), probleme);
        Map<String, Bauplan> plaene = new LinkedHashMap<>();
        Map<String, Projekt.Platz> wohin = new HashMap<>();
        for (int v = 0; v < 4; v++) {
            for (Projekt p : projekte.alle()) {
                plaene.put(p.id() + " " + v, p.plan().gedreht(v));
                wohin.put(p.id() + " " + v, p.platz());
            }
            plaene.put("Stadttafel " + v, Bauplan.tafel().gedreht(v));
            plaene.put("Rathaus " + v, Rathaus.plan(v));
        }
        for (Bauplan f : Fassade.alle()) plaene.put("Fassade " + plaene.size(), f);
        plaene.put("Nachbarhaus", Bauplan.bewohnerHaus());
        plaene.put("Bahnhof", Bauplan.bahnhof());
        plaene.put("Nachbarzimmer", Bauplan.nachbarZimmer());
        Map<String, String> werte = Map.of("dach", "mangrove", "wand", "birch", "farbe", "red", "hobby", "minecraft:jukebox");
        List<String> fehler = new ArrayList<>();
        plaene.forEach((name, plan) -> pruefen(name, plan, werte, wohin.getOrDefault(name, Projekt.Platz.LAND), fehler));
        assertEquals(List.of(), fehler);
        assertTrue(plaene.size() > 60, plaene.size() + " Pläne");
        assertEquals(java.util.Set.of(Projekt.Platz.values()), java.util.Set.copyOf(wohin.values()));
    }

    private static void pruefen(String name, Bauplan plan, Map<String, String> werte, Projekt.Platz wo, List<String> fehler) {
        Map<List<Integer>, String> gebaut = new HashMap<>();
        for (int[] c : plan.zellen()) gebaut.put(List.of(c[0], c[1], c[2]), plan.block(plan.zeichen(c), werte));
        Halt.Sicht sicht = (x, y, z) -> {
            String b = gebaut.get(List.of(x, y, z));
            if (b != null) return b;
            if (y > 0) return "minecraft:air";
            if (wo == Projekt.Platz.STRAND) return "minecraft:sand";
            boolean nass = wo == Projekt.Platz.BRUECKE && x >= 2 && z >= 2 && x < plan.breite() - 2 && z < plan.tiefe() - 2;
            return y < 0 ? "minecraft:dirt" : nass ? "minecraft:water" : "minecraft:grass_block";
        };
        gebaut.forEach((o, b) -> {
            if (!Halt.haelt(sicht, o.get(0), o.get(1), o.get(2))) fehler.add(name + ": " + b + " bei " + o);
        });
    }
}
