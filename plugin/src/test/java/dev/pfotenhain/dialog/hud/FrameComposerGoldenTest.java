package dev.pfotenhain.dialog.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Die Dialogbox wird im Plugin (Java) und in der Vorschau (tools/pack/vorschau.py) mit demselben
 * Algorithmus gebaut. Die Vorschau schreibt hud-golden.json, dieser Test vergleicht Zeichen für Zeichen.
 */
class FrameComposerGoldenTest {

    static HudLayout layout() throws Exception {
        try (InputStream in = FrameComposerGoldenTest.class.getResourceAsStream("/hud-layout.json")) {
            return HudLayout.load(in);
        }
    }

    @Test
    void javaComposerMatchesPythonPreview() throws Exception {
        HudLayout layout = layout();
        FrameComposer composer = new FrameComposer(layout);
        JsonObject golden;
        try (InputStream in = getClass().getResourceAsStream("/hud-golden.json")) {
            golden = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        JsonArray frames = golden.getAsJsonArray("frames");
        assertFalse(frames.isEmpty());
        for (JsonElement e : frames) {
            JsonObject f = e.getAsJsonObject();
            String id = f.get("id").getAsString();
            List<String> lines = strings(f.getAsJsonArray("lines"));
            if (!f.get("text").isJsonNull()) {
                assertEquals(lines, TextLayout.wrap(layout, f.get("text").getAsString(), layout.textWidth()),
                        id + ": Zeilenumbruch");
            }
            List<String> choices = f.get("choices").isJsonNull() ? null : strings(f.getAsJsonArray("choices"));
            Integer arrow = f.get("arrow").isJsonNull() ? null : f.get("arrow").getAsInt();
            List<FrameComposer.Segment> segs = composer.compose(new FrameComposer.Frame(
                    f.get("name").isJsonNull() ? null : f.get("name").getAsString(),
                    f.get("name_color").isJsonNull() ? null : f.get("name_color").getAsString(),
                    lines, choices, f.get("selected").getAsInt(), arrow));
            JsonArray expected = f.getAsJsonArray("segments");
            assertEquals(expected.size(), segs.size(), id + ": Anzahl Segmente");
            for (int i = 0; i < segs.size(); i++) {
                JsonArray x = expected.get(i).getAsJsonArray();
                FrameComposer.Segment s = segs.get(i);
                assertEquals(x.get(0).getAsString(), s.font(), id + " #" + i + " Schrift");
                assertEquals(x.get(1).getAsString(), s.text(), id + " #" + i + " Text");
                assertEquals(x.get(2).getAsString(), s.color(), id + " #" + i + " Farbe");
            }
        }
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(x -> out.add(x.getAsString()));
        return out;
    }
}
