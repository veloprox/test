package dev.pfotenhain.bewohner;

import dev.pfotenhain.bewohner.Geschmack.Art;
import dev.pfotenhain.bewohner.Geschmack.Reaktion;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wie Nachbarn Geschenke einordnen und wie sehr sie sich freuen. */
class GeschmackTest {

    private static Charakter charakter(Set<Art> mag, Set<Art> magNicht) {
        return new Charakter("test", "Test", 8, 22, Map.of("platz", 1), mag, magNicht, Map.of("blume", 1),
                "minecraft:flower_pot", List.of(), List.of());
    }

    @Test
    void vanillaItemsAreSorted() {
        assertEquals(Art.BLUME, Geschmack.art("poppy"));
        assertEquals(Art.BLUME, Geschmack.art("minecraft:cornflower"));
        assertEquals(Art.FISCH, Geschmack.art("minecraft:cod"));
        assertEquals(Art.ESSEN, Geschmack.art("COOKIE"));
        assertEquals(Art.MUELL, Geschmack.art("rotten_flesh"));
        assertEquals(Art.MUELL, Geschmack.art("poisonous_potato"));
        assertEquals(Art.SCHMUCK, Geschmack.art("diamond"));
        assertEquals(Art.MUSIK, Geschmack.art("music_disc_cat"));
        assertEquals(Art.STOFF, Geschmack.art("red_wool"));
        assertEquals(Art.PFLANZE, Geschmack.art("cherry_sapling"));
        assertEquals(Art.WERKZEUG, Geschmack.art("iron_pickaxe"));
        assertEquals(Art.WERKZEUG, Geschmack.art("golden_axe"));
        assertEquals(Art.BAU, Geschmack.art("oak_planks"));
        assertEquals(Art.BAU, Geschmack.art("iron_chain"));
        assertEquals(Art.SONSTIGES, Geschmack.art("ender_pearl"));
    }

    /** Gießkanne, Bauschild und Wilmas Samen gibt es nirgends zu kaufen: Die bleiben bei der Gründer:in. */
    @Test
    void ownToolsAreNoGifts() {
        List<String> probleme = new ArrayList<>();
        ItemCatalog katalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(
                Path.of("src", "main", "resources", "items.yml").toFile()),
                YamlConfiguration.loadConfiguration(Path.of("src", "main", "resources", "kreaturen.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        for (String id : List.of("giesskanne", "bauschild", "riesenkuerbis_samen")) {
            assertTrue(Geschmack.unverschenkbar(katalog.item(id).orElseThrow()), id);
        }
        // Kescher und Pflasterkelle gibt es im Laden, Getränke aus dem Café kosten nichts beim Verkauf
        for (String id : List.of("netz", "pflasterkelle", "laternenstab", "kakao", "fossil_unbestimmt", "einladungskarte")) {
            assertFalse(Geschmack.unverschenkbar(katalog.item(id).orElseThrow()), id);
        }
    }

    /** Jeder Name in den Listen von Geschmack muss ein echter Gegenstand sein (Tippfehler fallen sonst nie auf). */
    @Test
    void everyListedNameIsARealItem() throws Exception {
        List<String> fehler = new ArrayList<>();
        int namen = 0;
        for (Field f : Geschmack.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            Object wert = f.get(null);
            Collection<?> liste = wert instanceof Map<?, ?> m ? m.keySet() : wert instanceof Set<?> s ? s : List.of();
            for (Object o : liste) {
                namen++;
                if (Material.matchMaterial(o.toString()) == null) fehler.add(f.getName() + ": " + o);
            }
        }
        assertTrue(namen > 150, "nur " + namen + " Namen gefunden");
        assertEquals(List.of(), fehler);
    }

    @Test
    void everyMaterialCanBeJudged() {
        for (Material m : Material.values()) {
            if (m.isLegacy()) continue;
            String name = "minecraft:" + m.name().toLowerCase(java.util.Locale.ROOT);
            Geschmack.art(name);
            int w = Geschmack.wert(name);
            assertTrue(w >= 0 && w <= 2, m + ": Wert " + w);
        }
    }

    @Test
    void valuableThingsBringExtraJoy() {
        assertEquals(2, Geschmack.wert("diamond"));
        assertEquals(2, Geschmack.wert("minecraft:golden_apple"));
        assertEquals(2, Geschmack.wert("music_disc_13"));
        assertEquals(1, Geschmack.wert("iron_ingot"));
        assertEquals(1, Geschmack.wert("cake"));
        assertEquals(0, Geschmack.wert("dirt"));
        assertEquals(0, Geschmack.wert("poppy"));
    }

    @Test
    void reactionsFollowTheCharactersTaste() {
        Charakter c = charakter(Set.of(Art.BLUME), Set.of(Art.WERKZEUG));
        assertEquals(Reaktion.GUT, Geschmack.bewerten(c, Art.BLUME, 0));
        assertEquals(Reaktion.TOLL, Geschmack.bewerten(c, Art.BLUME, 1));
        assertEquals(Reaktion.NAJA, Geschmack.bewerten(c, Art.ESSEN, 0));
        assertEquals(Reaktion.GUT, Geschmack.bewerten(c, Art.ESSEN, 2));
        assertEquals(Reaktion.BAEH, Geschmack.bewerten(c, Art.WERKZEUG, 0));
        assertEquals(Reaktion.NAJA, Geschmack.bewerten(c, Art.WERKZEUG, 2));
        assertEquals(Reaktion.BAEH, Geschmack.bewerten(c, Art.MUELL, 0));
        // Wer Kram mag (z. B. Grummelige mit Sammelleidenschaft), freut sich auch darüber
        assertEquals(Reaktion.GUT, Geschmack.bewerten(charakter(Set.of(Art.MUELL), Set.of()), Art.MUELL, 0));
        assertEquals(3, Reaktion.TOLL.punkte);
        assertEquals("baeh", Reaktion.BAEH.id());
    }

    @Test
    void pfotenhainItemsHaveTheirOwnKind() {
        Path res = Path.of("src", "main", "resources");
        List<String> probleme = new ArrayList<>();
        ItemCatalog catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(res.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(res.resolve("kreaturen.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        for (ItemDef d : catalog.items().values()) {
            Art a = Geschmack.art(d);
            switch (d.gruppe()) {
                case FISCH -> assertEquals(Art.FISCH, a, d.id());
                case INSEKT -> assertEquals(Art.INSEKT, a, d.id());
                case FOSSIL -> assertEquals(Art.FOSSIL, a, d.id());
                case GUI -> assertEquals(Art.SONSTIGES, a, d.id());
                default -> assertNotEquals(Art.SONSTIGES, a, d.id());
            }
            int w = Geschmack.wert(d);
            assertTrue(w >= 0 && w <= 2);
        }
    }
}
