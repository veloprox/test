package dev.pfotenhain.item;

import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.Uebersetzung;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Alte Gegenstände ziehen nach (Sprachwechsel, neue Stapelgröße), damit sie heißen und stapeln wie neue. */
class BeschriftungTest {

    private static final Path RES = ItemCatalogTest.RES;

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    @Test
    void everyItemFollowsTheLanguage() throws Exception {
        ItemFactory deutsch = fabrik(false);
        ItemFactory englisch = fabrik(true);
        Map<String, ItemMeta> alte = new HashMap<>();
        for (ItemDef d : deutsch.catalog().items().values()) {
            ItemMeta meta = gegenstand();
            deutsch.beschriftung(d).schreiben(meta);
            assertTrue(deutsch.beschriftung(d).passt(meta), d.id() + ": eben beschriftet und schon veraltet");
            alte.put(d.id(), meta);
        }
        try (Reader r = Files.newBufferedReader(RES.resolve(Uebersetzung.ORDNER).resolveSibling("en.yml"))) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        for (ItemDef d : englisch.catalog().items().values()) {
            ItemMeta meta = alte.get(d.id());
            Beschriftung heute = englisch.beschriftung(d);
            // Symbole aus den Menüs besitzt niemand, sie haben auch keinen Tooltip
            if (d.gruppe() != ItemDef.Gruppe.GUI) assertFalse(heute.passt(meta), d.id() + " merkt den Sprachwechsel nicht");
            heute.schreiben(meta);
            assertTrue(heute.passt(meta), d.id());
            assertEquals(Component.text(d.name()), meta.itemName());
        }
    }

    @Test
    void sizeAndModelFollowTheFiles() {
        ItemFactory items = fabrik(false);
        ItemDef hecht = items.catalog().item("hecht").orElseThrow();
        assertEquals(1, hecht.stapel(), "Fische stapeln nicht");
        ItemMeta einzeln = gegenstand();
        einzeln.setMaxStackSize(16);
        assertTrue(items.form(einzeln, hecht, 1));
        assertEquals(1, einzeln.getMaxStackSize());
        assertEquals("pfotenhain:hecht", einzeln.getItemModel().toString());
        assertFalse(items.form(einzeln, hecht, 1), "beim zweiten Mal ist nichts mehr zu tun");
        // Ein Stapel aus 1.0 passt nicht mehr hinein: Er bleibt, statt sich über das Inventar zu verteilen
        assertEquals(16, ItemFactory.stapelgroesse(10, 16, 1));
        assertEquals(1, ItemFactory.stapelgroesse(1, 16, 1));
        assertEquals(64, ItemFactory.stapelgroesse(16, 16, 64));
    }

    @Test
    void renamedThingsAndCompositionDoNotMatter() {
        Component a = Component.text("Hecht", NamedTextColor.GOLD);
        Component b = Component.text().append(Component.text("Hecht", NamedTextColor.GOLD)).build();
        assertTrue(Beschriftung.gleich(a, b));
        assertFalse(Beschriftung.gleich(a, Component.text("Hecht")));
        assertFalse(Beschriftung.gleich(a, null));
        assertTrue(Beschriftung.gleich((List<Component>) null, List.of()), "kein Tooltip ist wie ein leerer");
        // Der Name vom Amboss bleibt, wenn sich nur der Gegenstandsname ändert
        ItemMeta meta = gegenstand();
        meta.displayName(Component.text("Mein Lieblingshecht"));
        new Beschriftung(Component.text("Pike"), List.of()).schreiben(meta);
        assertEquals(Component.text("Mein Lieblingshecht"), meta.displayName());
        assertEquals(Component.text("Pike"), meta.itemName());
    }

    // ---- Hilfen --------------------------------------------------------------------------------------

    private static ItemFactory fabrik(boolean englisch) {
        List<String> probleme = new ArrayList<>();
        ItemCatalog katalog = ItemCatalog.load(datei("items.yml", englisch), datei("kreaturen.yml", englisch), probleme);
        assertEquals(List.of(), probleme);
        Plugin plugin = (Plugin) Proxy.newProxyInstance(BeschriftungTest.class.getClassLoader(), new Class<?>[]{Plugin.class},
                (p, m, args) -> switch (m.getName()) {
                    case "getName", "namespace" -> "pfotenhain";
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        return new ItemFactory(plugin, katalog);
    }

    private static YamlConfiguration datei(String name, boolean englisch) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(RES.resolve(name).toFile());
        return englisch ? Uebersetzung.ueberlagern(y,
                YamlConfiguration.loadConfiguration(RES.resolve(Uebersetzung.ORDNER + name).toFile())) : y;
    }

    /** Merkt sich, was hineingeschrieben wird, wie ein echter Gegenstand (den es ohne Server nicht gibt). */
    private static ItemMeta gegenstand() {
        Map<String, Object> werte = new HashMap<>();
        return (ItemMeta) Proxy.newProxyInstance(BeschriftungTest.class.getClassLoader(), new Class<?>[]{ItemMeta.class},
                (p, m, args) -> {
                    String name = m.getName();
                    String feld = switch (name) {
                        case "hasItemName", "itemName" -> "itemName";
                        case "hasDisplayName", "displayName" -> "displayName";
                        case "lore" -> "lore";
                        case "hasItemModel", "getItemModel", "setItemModel" -> "itemModel";
                        case "hasMaxStackSize", "getMaxStackSize", "setMaxStackSize" -> "maxStackSize";
                        default -> throw new UnsupportedOperationException(name);
                    };
                    if (name.startsWith("has")) return werte.containsKey(feld);
                    if (args == null || args.length == 0) return werte.get(feld);
                    werte.put(feld, args[0]);
                    return null;
                });
    }
}
