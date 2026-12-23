package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjektKatalogTest {

    private static final Path RES = Path.of("src", "main", "resources");

    private static ProjektKatalog mitgeliefert(List<String> probleme) {
        return ProjektKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("projekte.yml").toFile()), probleme);
    }

    /** Das Geisterbild beim Abstecken zeigt jedes Bauwerk ganz, in jeder Drehung, ohne Luft und Wasser. */
    @Test
    void geisterbilderZeigenDieAussenseite() {
        List<String> probleme = new ArrayList<>();
        ProjektKatalog k = mitgeliefert(probleme);
        for (Projekt pr : k.alle()) {
            for (int drehung = 0; drehung < 4; drehung++) {
                Bauplan g = pr.plan().gedreht(drehung);
                List<int[]> sichtbar = Geisterbild.sichtbar(g);
                assertFalse(sichtbar.isEmpty(), pr.id());
                assertTrue(sichtbar.size() <= Geisterbild.HOECHSTENS, pr.id() + ": " + sichtbar.size() + " Teile");
                for (int[] c : sichtbar) {
                    String id = g.block(g.zeichen(c), java.util.Map.of());
                    assertFalse(Geisterbild.durchsichtig(id), pr.id() + ": " + id);
                }
            }
        }
        assertTrue(Geisterbild.durchsichtig("minecraft:water[level=0]"));
        assertTrue(Geisterbild.durchsichtig("minecraft:air"));
        assertFalse(Geisterbild.durchsichtig("minecraft:spruce_stairs[facing=north]"), "Treppen sind keine Luft");
        assertFalse(Geisterbild.durchsichtig("minecraft:water_cauldron[level=3]"));
        // ein Würfel aus 3 × 3 × 3: Nur der Kern ist von außen nicht zu sehen
        Bauplan wuerfel = new Bauplan("wuerfel", java.util.Map.of('S', "minecraft:stone"),
                List.of(List.of("SSS", "SSS", "SSS"), List.of("SSS", "SSS", "SSS"), List.of("SSS", "SSS", "SSS")));
        assertEquals(26, Geisterbild.sichtbar(wuerfel).size());
        Bauplan becken = new Bauplan("becken", java.util.Map.of('S', "minecraft:stone", 'W', "minecraft:water"),
                List.of(List.of("SSS", "SSS", "SSS"), List.of("SSS", "SWS", "SSS"), List.of("SSS", "SSS", "SSS")));
        assertEquals(26, Geisterbild.sichtbar(becken).size(), "Wasser zählt nicht, und durch Wasser sieht man");
    }

    @Test
    void shippedCatalogLoadsCleanlyAndGrowsWithThePaws() {
        List<String> probleme = new ArrayList<>();
        ProjektKatalog k = mitgeliefert(probleme);
        assertEquals(List.of(), probleme);
        for (String id : List.of("laterne", "bank", "brunnen", "holzbruecke", "steinbruecke", "leuchtturm", "denkmal")) {
            assertTrue(k.projekt(id).isPresent(), id);
        }
        for (Projekt.Platz platz : Projekt.Platz.values()) {
            assertTrue(k.alle().stream().anyMatch(p -> p.platz() == platz), platz.id());
        }
        int vorher = 0;
        for (int note = 1; note <= Stadtbericht.MAX_PFOTEN; note++) {
            int angebot = k.angebot(note).size();
            assertTrue(angebot > vorher, "mit " + note + " Pfoten kommt Neues dazu");
            vorher = angebot;
        }
        assertTrue(k.angebot(1).size() >= 5, "genug Auswahl für den Anfang");
        assertEquals(k.alle().size(), k.angebot(Stadtbericht.MAX_PFOTEN).size());
        assertTrue(k.angebot(1).stream().anyMatch(p -> p.platz() == Projekt.Platz.BRUECKE), "eine Brücke von Anfang an");
    }

    @Test
    void everyProjectIsCompleteAndYouPointAtIt() {
        for (Projekt p : mitgeliefert(new ArrayList<>()).alle()) {
            String s = p.id();
            assertFalse(p.text().isBlank(), s + ": Text fürs Menü");
            assertTrue(p.text().length() <= 80, s + ": Text kurz halten");
            assertNotNull(Material.matchMaterial(p.symbol()), s + ": Symbol " + p.symbol());
            assertTrue(p.mitArtikelAkk().startsWith("ein"), s + ": " + p.mitArtikelAkk());
            assertEquals(p.bestimmt().startsWith("der "), p.mitArtikelAkk().startsWith("einen "), s + ": für " + p.mitArtikelAkk());
            assertEquals(p.bestimmt().startsWith("der "), p.bestimmtAkk().startsWith("den "), s + ": für " + p.bestimmtAkk());
            int[] a = p.anker();
            boolean belegt = false;
            for (int y = 0; y < p.plan().hoehe(); y++) belegt |= p.plan().zeichen(a[0], y, a[1]) != ' ';
            assertTrue(belegt, s + ": Man zeigt beim Abstecken auf das Bauwerk selbst");
            if (p.platz() == Projekt.Platz.BRUECKE) {
                assertTrue(p.vorne(), s + ": Brücken steckt man vom Ufer aus ab");
                assertEquals(p.plan().tiefe() - 1, a[1], s);
            }
            // Wer Schilder hat, wird nach einem Sprachwechsel neu beschriftet
            boolean tafel = p.plan().zellen().stream().anyMatch(c -> p.plan().zeichen(c) == ProjektKatalog.STIFTERTAFEL);
            assertEquals(tafel || s.equals("wegweiser"), p.hatSchilder(), s + ": Schilder");
        }
    }

    @Test
    void everyBlockExistsInEveryRotation() {
        ProjektKatalog k = mitgeliefert(new ArrayList<>());
        List<String> fehler = new ArrayList<>();
        for (String id : k.alleBloecke()) {
            String name = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
            if (Material.matchMaterial(name) == null) fehler.add(id);
            if (id.contains("[") && !id.matches("minecraft:[a-z_]+\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*]")) fehler.add(id);
        }
        assertEquals(List.of(), fehler);
        assertTrue(k.alleBloecke().contains("minecraft:spruce_fence[east=true,west=true]"), "Brückengeländer quer gedreht");
    }

    @Test
    void rotatedPlansKeepEveryBlockInPlace() {
        for (Projekt p : mitgeliefert(new ArrayList<>()).alle()) {
            Bauplan plan = p.plan();
            for (int v = 0; v < 4; v++) {
                Bauplan g = plan.gedreht(v);
                assertEquals(v % 2 == 0 ? plan.breite() : plan.tiefe(), g.breite(), p.id());
                for (int[] zelle : plan.zellen()) {
                    int[] d = Bauplan.drehen(zelle[0], zelle[2], plan.breite(), plan.tiefe(), v);
                    assertEquals(plan.zeichen(zelle), g.zeichen(d[0], zelle[1], d[1]), p.id() + " Drehung " + v);
                }
            }
        }
    }

    @Test
    void brokenEntriesAreSkippedAndReported() throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                projekte:
                  gut:
                    name: "Gut"
                    preis: 100
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [[" "], ["F"]]
                  ohnepreis:
                    name: "Ohne Preis"
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [[" "], ["F"]]
                  falscherplatz:
                    name: "Falscher Platz"
                    preis: 100
                    platz: berg
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [[" "], ["F"]]
                  falschesschild:
                    name: "Falsches Schild"
                    preis: 100
                    zeichen: {"Y": "minecraft:oak_fence"}
                    schichten: [[" "], ["Y"]]
                  zweischilder:
                    name: "Zwei Schilder"
                    preis: 100
                    zeichen: {"Y": "minecraft:oak_sign"}
                    schichten: [["  "], ["YY"]]
                  kurzebruecke:
                    name: "Kurze Brücke"
                    preis: 100
                    platz: bruecke
                    zeichen: {"P": "minecraft:oak_planks"}
                    schichten: [["P", "P", "P"], [" ", " ", " "]]
                  ohnenamespace:
                    name: "Ohne Namensraum"
                    preis: 100
                    zeichen: {"F": "oak_fence"}
                    schichten: [[" "], ["F"]]
                  zuhoch:
                    name: "Zu hoch"
                    preis: 100
                    note: 6
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [[" "], ["F"]]
                  eineschicht:
                    name: "Eine Schicht"
                    preis: 100
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [["F"]]
                  Grossbuchstaben:
                    name: "Großbuchstaben"
                    preis: 100
                    zeichen: {"F": "minecraft:oak_fence"}
                    schichten: [[" "], ["F"]]
                """);
        List<String> probleme = new ArrayList<>();
        ProjektKatalog k = ProjektKatalog.laden(y, probleme);
        assertEquals(Set.of("gut"), Set.copyOf(k.alle().stream().map(Projekt::id).toList()));
        assertEquals(9, probleme.size(), probleme.toString());
        Projekt gut = k.projekt("gut").orElseThrow();
        assertEquals(Projekt.Platz.LAND, gut.platz());
        assertEquals(1, gut.note());
        assertEquals("BRICKS", gut.symbol());
        assertFalse(gut.vorne());

        List<String> leer = new ArrayList<>();
        assertTrue(ProjektKatalog.laden(new YamlConfiguration(), leer).alle().isEmpty());
        assertEquals(1, leer.size(), "Abschnitt fehlt");
        assertTrue(k.ohne(Set.of("gut")).alle().isEmpty());
    }
}
