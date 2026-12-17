package dev.pfotenhain.haus;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.bewohner.Geschmack;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tapeten und Böden aus Brunos Tapetenregal (seit 1.1): Jede liegt auf einem eigenen Block aus gewachstem
 * Kupfer, den das Ressourcenpaket umfärbt und Geyser für Bedrock ersetzt. Katalog, Paket, Zuordnung und
 * Laden müssen zusammenpassen, und kein mitgeliefertes Bauwerk darf einen dieser Blöcke benutzen.
 */
class TapetenTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path ASSETS = Path.of("..", "resourcepack", "assets");
    private static ItemCatalog catalog;
    private static List<ItemDef> tapeten;

    @BeforeAll
    static void load() {
        List<String> problems = new ArrayList<>();
        catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), problems);
        assertEquals(List.of(), problems);
        tapeten = catalog.gruppe(ItemDef.Gruppe.TAPETE);
    }

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static String block(ItemDef d) {
        return catalog.tapete(d.id()).orElseThrow(() -> new AssertionError(d.id() + " hat keinen Block"));
    }

    @Test
    void jedeTapeteHatIhrenEigenenBlock() {
        assertTrue(tapeten.size() >= 10, "Tapeten: " + tapeten.size());
        Set<String> bloecke = new HashSet<>();
        for (ItemDef d : tapeten) {
            String b = block(d);
            assertTrue(b.startsWith("minecraft:waxed_"), d.id() + ": " + b);
            assertTrue(ItemCatalog.TAPETEN_TRAEGER.contains(b.substring("minecraft:".length())), b);
            assertNotNull(Material.matchMaterial(b), b);
            assertTrue(bloecke.add(b), "zwei Tapeten auf " + b);
            assertTrue(d.preis() > 0, d.id() + ": Kiko kauft Tapeten an");
            assertTrue(d.text().length() > 10, d.id());
        }
        assertFalse(ItemCatalog.TAPETEN_TRAEGER.contains("waxed_oxidized_cut_copper"), "das Kupferdach bleibt Kupfer");
        assertEquals(Optional.empty(), catalog.tapete("netz"));
    }

    @Test
    void dasPaketMaltDieBloeckeUm() throws IOException {
        for (ItemDef d : tapeten) {
            String b = block(d).substring("minecraft:".length());
            String modell = json(ASSETS.resolve("minecraft/blockstates/" + b + ".json")).getAsJsonObject("variants")
                    .getAsJsonObject("").get("model").getAsString();
            assertEquals("pfotenhain:block/tapete/" + d.id(), modell, b);
            JsonObject m = json(ASSETS.resolve("pfotenhain/models/block/tapete/" + d.id() + ".json"));
            assertEquals("minecraft:block/cube_all", m.get("parent").getAsString(), d.id());
            assertEquals("pfotenhain:block/tapete/" + d.id(), m.getAsJsonObject("textures").get("all").getAsString());
            BufferedImage bild = ImageIO.read(ASSETS.resolve("pfotenhain/textures/block/tapete/" + d.id() + ".png").toFile());
            assertEquals(16, bild.getWidth(), d.id());
            assertEquals(16, bild.getHeight(), d.id());
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    assertEquals(255, bild.getRGB(x, y) >>> 24, d.id() + ": Wände haben keine Löcher");
                }
            }
        }
        assertFalse(Files.exists(ASSETS.resolve("minecraft/blockstates/waxed_oxidized_cut_copper.json")));
    }

    @Test
    void bedrockBekommtJedeTapeteAlsEigenenBlock() throws IOException {
        JsonObject root = json(RES.resolve("geyser/pfotenhain_tapeten.json"));
        assertEquals(1, root.get("format_version").getAsInt());
        JsonObject bloecke = root.getAsJsonObject("blocks");
        assertEquals(tapeten.size(), bloecke.size());
        for (ItemDef d : tapeten) {
            JsonObject b = bloecke.getAsJsonObject(block(d));
            assertNotNull(b, d.id());
            assertEquals("pfotenhain_" + d.id(), b.get("name").getAsString());
            assertFalse(b.get("only_override_states").getAsBoolean(), "der ganze Block wird zur Tapete");
            assertEquals("pfotenhain_" + d.id(), b.getAsJsonObject("material_instances").getAsJsonObject("*")
                    .get("texture").getAsString());
        }
    }

    @Test
    void keinBauwerkBenutztEinenTapetenblock() throws IOException {
        // Sonst stünde das Muster plötzlich an einem Dach oder in einer Gasse
        Pattern traeger = Pattern.compile("minecraft:(" + String.join("|", ItemCatalog.TAPETEN_TRAEGER) + ")(?![a-z_])");
        List<String> treffer = new ArrayList<>();
        try (Stream<Path> alle = Files.walk(RES)) {
            for (Path p : alle.filter(Files::isRegularFile).toList()) {
                String n = p.getFileName().toString();
                if (!(n.endsWith(".yml") || n.endsWith(".json")) || n.equals("pfotenhain_tapeten.json")) continue;
                if (traeger.matcher(Files.readString(p)).find()) treffer.add(p.toString());
            }
        }
        assertEquals(List.of(), treffer);
    }

    @Test
    void brunoHatJedeTapeteImRegal() {
        ConfigurationSection bruno = YamlConfiguration.loadConfiguration(RES.resolve("laden.yml").toFile())
                .getConfigurationSection("laeden.bruno");
        assertNotNull(bruno, "laden.yml: laeden.bruno fehlt");
        List<Map<?, ?>> angebote = new ArrayList<>(bruno.getMapList("immer"));
        angebote.addAll(bruno.getMapList("auswahl"));
        Set<String> imRegal = new HashSet<>();
        for (Map<?, ?> a : angebote) {
            String id = String.valueOf(a.get("item"));
            ItemDef d = catalog.item(id).orElseThrow(() -> new AssertionError("unbekannt: " + id));
            assertEquals(ItemDef.Gruppe.TAPETE, d.gruppe(), id + ": Bruno verkauft nur Tapeten und Böden");
            // Kiko kauft für ein Viertel des Preises an (wie bei Sashas Accessoires)
            assertEquals(4 * d.preis(), ((Number) a.get("preis")).intValue(), id);
            assertTrue(imRegal.add(id), id + " doppelt");
        }
        assertEquals(tapeten.stream().map(ItemDef::id).collect(java.util.stream.Collectors.toSet()), imRegal);
        assertTrue(bruno.getInt("taeglich") > 0 && bruno.getInt("taeglich") <= bruno.getMapList("auswahl").size());
    }

    @Test
    void kaputteTapetenMeldetDerKatalog() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("tapeten.a.name", "Stein");
        y.set("tapeten.a.block", "stone");
        y.set("tapeten.b.name", "Gut");
        y.set("tapeten.b.block", "waxed_cut_copper");
        y.set("tapeten.c.name", "Doppelt");
        y.set("tapeten.c.block", "waxed_cut_copper");
        y.set("tapeten.d.name", "Dach");
        y.set("tapeten.d.block", "waxed_oxidized_cut_copper");
        List<String> probleme = new ArrayList<>();
        ItemCatalog c = ItemCatalog.load(y, new YamlConfiguration(), probleme);
        assertEquals(3, probleme.size(), probleme.toString());
        assertEquals(Optional.of("minecraft:waxed_cut_copper"), c.tapete("b"));
        for (String id : List.of("a", "c", "d")) {
            assertTrue(c.item(id).isEmpty(), id);
            assertTrue(c.tapete(id).isEmpty(), id);
        }
    }

    @Test
    void nachbarnZaehlenTapetenZurEinrichtung() {
        for (ItemDef d : tapeten) assertEquals(Geschmack.Art.MOEBEL, Geschmack.art(d), d.id());
    }
}
