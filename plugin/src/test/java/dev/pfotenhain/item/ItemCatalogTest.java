package dev.pfotenhain.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.natur.Kreatur;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Jeder Gegenstand braucht Grafik, Item-Definition, Modell und einen Geyser-Eintrag für Bedrock. */
class ItemCatalogTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path ASSETS = Path.of("..", "resourcepack", "assets", "pfotenhain");
    private static ItemCatalog catalog;

    @BeforeAll
    static void load() {
        List<String> problems = new ArrayList<>();
        catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), problems);
        assertEquals(List.of(), problems);
    }

    @Test
    void thereIsEnoughToCollect() {
        assertTrue(catalog.kreaturen(Kreatur.Art.FISCH).size() >= 20);
        assertTrue(catalog.kreaturen(Kreatur.Art.INSEKT).size() >= 20);
        assertTrue(catalog.gruppe(ItemDef.Gruppe.FOSSIL).size() >= 8);
        // Was das Museum ausstellt, muss Tamsin auch beschreiben können.
        for (ItemDef d : catalog.items().values()) {
            if (d.gruppe().museal()) assertTrue(d.text() != null && d.text().length() > 10, d.id());
        }
    }

    @Test
    void everyItemHasArtModelAndDefinition() {
        List<String> fehlt = new ArrayList<>();
        for (ItemDef d : catalog.items().values()) {
            String id = d.id();
            // Accessoires sind 3D-Modelle (tools/pack/accessoires.py): eins für den Kopf, eins fürs Inventar
            List<Path> dateien = d.gruppe() == ItemDef.Gruppe.ACCESSOIRE
                    ? List.of(ASSETS.resolve("items/accessoire/" + id + ".json"),
                    ASSETS.resolve("models/accessoire/" + id + "_kopf.json"),
                    ASSETS.resolve("models/accessoire/" + id + "_inv.json"))
                    : List.of(ASSETS.resolve("textures/item/" + id + ".png"), ASSETS.resolve("items/" + id + ".json"),
                    ASSETS.resolve("models/item/" + id + ".json"));
            for (Path p : dateien) {
                if (!Files.isRegularFile(p)) fehlt.add(p.toString());
            }
        }
        assertEquals(List.of(), fehlt);
    }

    @Test
    void accessoiresSitzenAufDemKopfUndStapelnSichNicht() throws Exception {
        List<ItemDef> acc = catalog.gruppe(ItemDef.Gruppe.ACCESSOIRE);
        assertTrue(acc.size() >= 10, "Accessoires: " + acc.size());
        for (ItemDef d : acc) {
            assertEquals(1, d.stapel(), d.id());
            assertEquals("accessoire/" + d.id(), d.modell());
            assertTrue(d.text().length() > 10, d.id());
            // Auf dem Kopf zeichnet der Client das Modell in der Anzeige "head"
            JsonObject def = JsonParser.parseString(Files.readString(ASSETS.resolve("items/accessoire/" + d.id() + ".json")))
                    .getAsJsonObject().getAsJsonObject("model");
            assertEquals("minecraft:display_context", def.get("property").getAsString(), d.id());
            JsonObject fall = def.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("head", fall.get("when").getAsString(), d.id());
            assertEquals("pfotenhain:accessoire/" + d.id() + "_kopf", fall.getAsJsonObject("model").get("model").getAsString());
        }
    }

    @Test
    void obstHaengtIn3DAmBaumUndLiegtIn3DAmBoden() throws Exception {
        List<ItemDef> obst = catalog.gruppe(ItemDef.Gruppe.OBST);
        assertEquals(5, obst.size());
        for (ItemDef d : obst) {
            JsonObject def = JsonParser.parseString(Files.readString(ASSETS.resolve("items/" + d.id() + ".json")))
                    .getAsJsonObject().getAsJsonObject("model");
            assertEquals("minecraft:display_context", def.get("property").getAsString(), d.id());
            JsonObject fall = def.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("[\"fixed\",\"ground\"]", fall.get("when").toString(), d.id());
            assertEquals("pfotenhain:item/obst/" + d.id(), fall.getAsJsonObject("model").get("model").getAsString());
            assertEquals("pfotenhain:item/" + d.id(), def.getAsJsonObject("fallback").get("model").getAsString());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/obst/" + d.id() + ".json")), d.id());
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/obst/" + d.id() + ".png")), d.id());
            assertTrue(dev.pfotenhain.obst.Sorte.von(d.id()).isPresent(), "jede Frucht wächst auch an einem Baum: " + d.id());
        }
    }

    @Test
    void geyserKnowsEveryItem() throws Exception {
        JsonObject root = JsonParser.parseString(Files.readString(RES.resolve("geyser/pfotenhain_items.json"))).getAsJsonObject();
        Set<String> gemappt = new HashSet<>();
        Set<String> moebel = new HashSet<>();
        Set<String> laternen = new HashSet<>();
        Set<String> gesichter = new HashSet<>();
        for (var e : root.getAsJsonObject("items").entrySet()) {
            JsonArray liste = e.getValue().getAsJsonArray();
            for (JsonElement el : liste) {
                JsonObject o = el.getAsJsonObject();
                String model = o.get("model").getAsString();
                assertTrue(model.startsWith("pfotenhain:"), model);
                String id = model.substring("pfotenhain:".length());
                if (id.startsWith("moebel/")) {
                    // Bedrock-Namen haben keinen Schrägstrich: pfotenhain:moebel_kirsch_stuhl
                    assertEquals("pfotenhain:" + id.replace('/', '_'), o.get("bedrock_identifier").getAsString());
                    // wie PfotenhainPlugin.ladeMoebel: 16 auf einem Stapel
                    assertEquals(16, o.getAsJsonObject("components").get("minecraft:max_stack_size").getAsInt(), id);
                    moebel.add(id.substring("moebel/".length()));
                    continue;
                }
                if (id.startsWith("laterne/")) {
                    // Die Laternen in der Hand der Figuren am Laternenfest (tools/pack/laterne.py)
                    assertEquals("pfotenhain:" + id.replace('/', '_'), o.get("bedrock_identifier").getAsString());
                    assertEquals(1, o.getAsJsonObject("components").get("minecraft:max_stack_size").getAsInt(), id);
                    laternen.add(id.substring("laterne/".length()));
                    continue;
                }
                if (id.startsWith("gesicht/")) {
                    // Die Gesichter der Nachbarn in den Menüs (tools/pack/gesichter.py, ItemFactory.gesicht)
                    assertEquals("pfotenhain:" + id.replace('/', '_'), o.get("bedrock_identifier").getAsString());
                    assertTrue(Files.exists(Path.of("../resourcepack/assets/pfotenhain/items", id + ".json")), id + " fehlt im Paket");
                    gesichter.add(id.substring("gesicht/".length()));
                    continue;
                }
                if (id.startsWith("accessoire/")) {
                    assertEquals("pfotenhain:" + id.replace('/', '_'), o.get("bedrock_identifier").getAsString());
                    // Bedrock-Spieler setzen es auf wie einen Helm; Kleidung darf dort nicht stapelbar sein
                    JsonObject komp = o.getAsJsonObject("components");
                    assertEquals("head", komp.getAsJsonObject("minecraft:equippable").get("slot").getAsString(), id);
                    assertEquals(1, komp.get("minecraft:max_stack_size").getAsInt(), id);
                    gemappt.add(id.substring("accessoire/".length()));
                    continue;
                }
                assertEquals(model, o.get("bedrock_identifier").getAsString());
                // Weicht die Stapelgröße vom Feuerstein (64) ab, muss Bedrock sie kennen, sonst stapelt der Client falsch
                ItemDef d = catalog.item(id).orElseThrow(() -> new AssertionError("unbekannt: " + id));
                JsonObject komp = o.has("components") ? o.getAsJsonObject("components") : new JsonObject();
                if (d.gruppe() != ItemDef.Gruppe.GUI && d.stapel() != 64) {
                    assertTrue(komp.has("minecraft:max_stack_size"), id + ": Stapelgröße fehlt");
                    assertEquals(d.stapel(), komp.get("minecraft:max_stack_size").getAsInt(), id);
                }
                // Getränke trinkt man auch auf Bedrock, so lange wie auf Java
                assertEquals(d.gruppe() == ItemDef.Gruppe.GETRAENK, komp.has("minecraft:consumable"), id);
                if (d.gruppe() == ItemDef.Gruppe.GETRAENK) {
                    JsonObject trinken = komp.getAsJsonObject("minecraft:consumable");
                    assertEquals("drink", trinken.get("animation").getAsString(), id);
                    assertEquals(ItemFactory.TRINKEN_SEKUNDEN, trinken.get("consume_seconds").getAsFloat(), 1e-6, id);
                }
                gemappt.add(id);
            }
        }
        assertEquals(catalog.items().keySet(), gemappt);
        assertEquals(Set.copyOf(dev.pfotenhain.fest.Laternen.FARBEN), laternen);
        // Jeder Nachbar hat ein Gesicht, und genau die mit Porträt bekommen es in den Menüs zu sehen
        Set<String> nachbarn = YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile())
                .getConfigurationSection("bewohner").getKeys(false);
        assertEquals(nachbarn, gesichter);
        for (String n : nachbarn) assertTrue(Files.exists(RES.resolve("portraets/" + n + ".png")), n);
        // Jedes Möbel aus moebel.yml hat ein Bild im Bedrock-Inventar
        assertEquals(YamlConfiguration.loadConfiguration(RES.resolve("moebel.yml").toFile())
                .getConfigurationSection("moebel").getKeys(false), moebel);
    }
}
