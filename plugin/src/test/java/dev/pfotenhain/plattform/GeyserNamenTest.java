package dev.pfotenhain.plattform;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Auf einem englischen Server heißen auch die Gegenstände auf Bedrock englisch. */
class GeyserNamenTest {

    private static final Path RES = Path.of("src", "main", "resources");

    private static Map<String, String> paare() {
        Map<String, String> out = new HashMap<>(Map.of("Laterne", "Lantern"));
        for (String d : List.of("items.yml", "kreaturen.yml", "moebel.yml", "bewohner.yml")) {
            GeyserNamen.paare(YamlConfiguration.loadConfiguration(RES.resolve(d).toFile()),
                    YamlConfiguration.loadConfiguration(RES.resolve("sprache/en/" + d).toFile()), out);
        }
        return out;
    }

    /** Nimmt alle Namen heraus, damit sich der Rest vergleichen lässt. */
    private static JsonElement ohneNamen(JsonElement e, List<String> namen) {
        if (e instanceof JsonObject o) {
            if (o.has("display_name")) namen.add(o.remove("display_name").getAsString());
            o.entrySet().forEach(x -> ohneNamen(x.getValue(), namen));
        } else if (e instanceof JsonArray a) {
            a.forEach(x -> ohneNamen(x, namen));
        }
        return e;
    }

    @Test
    void everyBedrockNameHasAnEnglishVersionAndNothingElseChanges() throws Exception {
        Map<String, String> paare = paare();
        for (String datei : List.of("pfotenhain_items.json", "pfotenhain_moebel.json", "pfotenhain_tapeten.json")) {
            String json = Files.readString(RES.resolve("geyser/" + datei));
            List<String> deutsch = new ArrayList<>();
            List<String> englisch = new ArrayList<>();
            assertEquals(ohneNamen(JsonParser.parseString(json), deutsch),
                    ohneNamen(JsonParser.parseString(GeyserNamen.einsetzen(json, paare)), englisch), datei);
            assertFalse(deutsch.isEmpty(), datei);
            assertEquals(List.of(), deutsch.stream().filter(n -> !paare.containsKey(n)).distinct().toList(), datei + ": ohne englischen Namen");
            assertEquals(deutsch.stream().map(paare::get).toList(), englisch, datei);
        }
    }

    @Test
    void unknownNamesAndQuotesSurvive() {
        String json = "{\"display_name\": \"Aal\", \"x\": {\"display_name\" : \"Ein \\\"Ding\\\"\"}}";
        assertEquals("{\"display_name\": \"Eel's $1\", \"x\": {\"display_name\" : \"Ein \\\"Ding\\\"\"}}",
                GeyserNamen.einsetzen(json, Map.of("Aal", "Eel's $1")));
    }
}
