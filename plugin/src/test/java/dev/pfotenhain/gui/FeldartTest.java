package dev.pfotenhain.gui;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeldartTest {

    @Test
    void wasOhneAngabeUnterEinemGegenstandLiegt() {
        assertEquals(Feldart.FELD, Feldart.von(null, false), "Tiere, Möbel und Waren");
        assertEquals(Feldart.FELD, Feldart.von(null, true));
        assertEquals(Feldart.FELD, Feldart.von("unbekannt", false), "fehlt noch in der Sammlung");
        assertEquals(Feldart.FELD, Feldart.von("brief", true), "ein Brief zum Herausnehmen");
        assertEquals(Feldart.SYMBOL, Feldart.von("brief", false), "nur die Überschrift");
        for (String knopf : List.of("knopf_ok", "knopf_nein", "pfeil_links", "pfeil_rechts")) {
            assertEquals(Feldart.SYMBOL, Feldart.von(knopf, true), knopf + " ist selbst schon ein Knopf");
        }
    }

    /** Die Knöpfe, die Feldart beim Namen nennt, gibt es wirklich. */
    @Test
    void knoepfeStehenInItemsYml() {
        List<String> probleme = new ArrayList<>();
        ItemCatalog k = ItemCatalog.load(yaml("items.yml"), yaml("kreaturen.yml"), probleme);
        assertEquals(List.of(), probleme);
        for (String id : List.of("knopf_ok", "knopf_nein", "pfeil_links", "pfeil_rechts", "unbekannt")) {
            assertEquals(ItemDef.Gruppe.GUI, k.item(id).orElseThrow().gruppe(), id);
        }
    }

    private static YamlConfiguration yaml(String datei) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/" + datei));
    }
}
