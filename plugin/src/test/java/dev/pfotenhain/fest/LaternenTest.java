package dev.pfotenhain.fest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.post.BriefVorlagen;
import net.kyori.adventure.key.Key;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die leuchtenden 3D-Laternen vom Laternenfest: Paket, Farben, Laternenstab und der Schein ringsum. */
class LaternenTest {

    static final Path ASSETS = Path.of("..", "resourcepack", "assets", "pfotenhain");

    private static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static YamlConfiguration yaml(String res) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        try (var in = LaternenTest.class.getClassLoader().getResourceAsStream(res)) {
            assertTrue(in != null, res + " fehlt");
            y.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return y;
    }

    @Test
    void jedeFarbeIstEineLeuchtende3dLaterne() throws Exception {
        Set<String> da;
        try (Stream<Path> s = Files.list(ASSETS.resolve("items/laterne"))) {
            da = s.map(p -> p.getFileName().toString().replace(".json", "")).collect(Collectors.toSet());
        }
        assertEquals(Set.copyOf(Laternen.FARBEN), da, "tools/pack/laterne.py und Laternen.FARBEN passen nicht zusammen");
        for (String farbe : Laternen.FARBEN) {
            JsonObject def = json(ASSETS.resolve("items/laterne/" + farbe + ".json")).getAsJsonObject("model");
            assertEquals("pfotenhain:item/laterne/" + farbe, def.get("model").getAsString());
            JsonObject modell = json(ASSETS.resolve("models/item/laterne/" + farbe + ".json"));
            assertEquals("pfotenhain:item/laterne/" + farbe, modell.getAsJsonObject("textures").get("0").getAsString());
            BufferedImage bild = ImageIO.read(ASSETS.resolve("textures/item/laterne/" + farbe + ".png").toFile());
            assertEquals(16, bild.getWidth(), farbe);
            assertEquals(16, bild.getHeight(), farbe);
            // Das Papier leuchtet: auch nachts in voller Farbe
            int leuchtend = 0;
            for (JsonElement el : modell.getAsJsonArray("elements")) {
                JsonObject o = el.getAsJsonObject();
                if (o.has("light_emission")) {
                    assertEquals(15, o.get("light_emission").getAsInt(), farbe);
                    leuchtend++;
                }
            }
            assertTrue(leuchtend >= 5, farbe + ": nur " + leuchtend + " leuchtende Teile");
            // Figuren tragen sie in der Hand
            JsonObject anzeige = modell.getAsJsonObject("display");
            assertTrue(anzeige.has("thirdperson_righthand") && anzeige.has("thirdperson_lefthand"), farbe);
        }
    }

    @Test
    void derLaternenstabIstImInventarFlachUndSonst3d() throws Exception {
        JsonObject def = json(ASSETS.resolve("items/" + Laternen.STAB + ".json")).getAsJsonObject("model");
        assertEquals("minecraft:display_context", def.get("property").getAsString());
        JsonObject fall = def.getAsJsonArray("cases").get(0).getAsJsonObject();
        assertEquals("[\"gui\",\"fixed\"]", fall.get("when").toString());
        assertEquals("pfotenhain:item/laternenstab", fall.getAsJsonObject("model").get("model").getAsString());
        assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/laternenstab.json")));
        String hand = def.getAsJsonObject("fallback").get("model").getAsString();
        assertTrue(hand.startsWith("pfotenhain:item/laterne/"), hand);
        assertTrue(Laternen.FARBEN.contains(hand.substring("pfotenhain:item/laterne/".length())), hand);
        // Werkzeug, eins pro Platz
        assertEquals(1, yaml("items.yml").getInt("werkzeug." + Laternen.STAB + ".stapel"));
    }

    @Test
    void figurenTragenBunteLaternen() throws Exception {
        Set<String> figuren = yaml("npcs.yml").getKeys(false);
        assertTrue(figuren.size() >= 10);
        Set<String> farben = new HashSet<>();
        for (String id : figuren) {
            String f = Laternen.farbe(id);
            assertTrue(Laternen.FARBEN.contains(f), id);
            assertEquals(f, Laternen.farbe(id), "jede Figur trägt immer dieselbe Farbe");
            farben.add(f);
        }
        assertEquals(Set.copyOf(Laternen.FARBEN), farben, "in der Lindengasse soll jede Farbe vorkommen");
        Set<String> nachbarn = new HashSet<>();
        for (String id : yaml("bewohner.yml").getConfigurationSection("bewohner").getKeys(false)) {
            nachbarn.add(Laternen.farbe(id));
        }
        assertEquals(Set.copyOf(Laternen.FARBEN), nachbarn);
    }

    @Test
    void erkenntLaternenAmItemModell() {
        assertTrue(Laternen.istModell(Key.key("pfotenhain", "laternenstab")));
        for (String f : Laternen.FARBEN) assertTrue(Laternen.istModell(Key.key("pfotenhain", "laterne/" + f)), f);
        assertFalse(Laternen.istModell(Key.key("pfotenhain", "laterne/lila")));
        assertFalse(Laternen.istModell(Key.key("pfotenhain", "netz")));
        assertFalse(Laternen.istModell(Key.key("minecraft", "lantern")));
        assertFalse(Laternen.istModell(Key.key("minecraft", "flint")));
        assertFalse(Laternen.istModell(null));
    }

    @Test
    void miraSchicktZumLaternenfestEinenLaternenstab() throws Exception {
        List<String> probleme = new ArrayList<>();
        BriefVorlagen v = BriefVorlagen.laden(yaml("briefe.yml"), probleme);
        assertEquals(List.of(), probleme);
        assertEquals(Laternen.STAB, v.figur("mira", "fest.laternenfest", new SplittableRandom(1)).orElseThrow().geschenk());
        // Und bei Kiko gibt es ihn auch (an manchen Tagen)
        boolean bei = false;
        for (var m : yaml("laden.yml").getMapList("laeden.kiko.auswahl")) bei |= Laternen.STAB.equals(m.get("item"));
        assertTrue(bei, "Kiko verkauft keinen Laternenstab");
    }

    @Test
    void derScheinWandertMitDerLaterne() {
        var a = new Laternenschein.Punkt(0, 64, 0);
        var b = new Laternenschein.Punkt(1, 64, 0);
        var c = new Laternenschein.Punkt(5, 65, 5);
        // Die Laterne geht weiter: Am alten Platz kommt der echte Block zurück, am neuen leuchtet es
        var plan = Laternenschein.Plan.von(Set.of(a, b), Set.of(b, c), false);
        assertEquals(Set.of(a), plan.zurueck());
        assertEquals(Set.of(c), plan.setzen());
        // Beim Auffrischen wird jedes Licht noch einmal geschickt
        var frisch = Laternenschein.Plan.von(Set.of(a, b), Set.of(b, c), true);
        assertEquals(Set.of(a), frisch.zurueck());
        assertEquals(Set.of(b, c), frisch.setzen());
        // Keiner trägt mehr eine Laterne: Alles wird wieder wie vorher
        var aus = Laternenschein.Plan.von(Set.of(a, c), Set.of(), false);
        assertEquals(Set.of(a, c), aus.zurueck());
        assertEquals(Set.of(), aus.setzen());
        // Nur wer in der Nähe ist, bekommt das Licht geschickt
        assertTrue(new Laternenschein.Punkt(40, 64, 0).nah(0.5, 0.5, Laternenschein.SICHT));
        assertFalse(new Laternenschein.Punkt(60, 64, 0).nah(0.5, 0.5, Laternenschein.SICHT));
        assertTrue(Laternenschein.STUFE >= 10 && Laternenschein.STUFE <= 15);
    }
}
