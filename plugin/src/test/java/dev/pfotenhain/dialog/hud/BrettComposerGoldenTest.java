package dev.pfotenhain.dialog.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Das HUD-Brettchen wird im Plugin und in der Vorschau (tools/pack/brett.py) mit demselben Algorithmus
 * gebaut. Die Vorschau schreibt brett-golden.json, dieser Test vergleicht Zeichen für Zeichen.
 */
class BrettComposerGoldenTest {

    @Test
    void javaSetztDasBrettchenWieDieVorschau() throws Exception {
        HudLayout layout = FrameComposerGoldenTest.layout();
        assertTrue(layout.hatBrett(), "hud-layout.json ohne Brettchen");
        BrettComposer composer = new BrettComposer(layout);
        JsonObject golden;
        try (InputStream in = getClass().getResourceAsStream("/brett-golden.json")) {
            golden = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        JsonArray bretter = golden.getAsJsonArray("bretter");
        assertFalse(bretter.isEmpty());
        for (JsonElement e : bretter) {
            JsonObject b = e.getAsJsonObject();
            String id = b.get("id").getAsString();
            BrettComposer.Inhalt inhalt = new BrettComposer.Inhalt(b.get("wetter").getAsString(),
                    b.get("zeit").getAsString(), b.get("ampm").getAsString(), b.get("tag").getAsString(),
                    b.get("eicheln").getAsString(), b.get("phase").getAsInt(), b.get("himmel").getAsString());
            List<FrameComposer.Segment> segs = composer.compose(inhalt);
            JsonArray erwartet = b.getAsJsonArray("segments");
            assertEquals(erwartet.size(), segs.size(), id + ": Anzahl Segmente");
            for (int i = 0; i < segs.size(); i++) {
                JsonArray x = erwartet.get(i).getAsJsonArray();
                FrameComposer.Segment s = segs.get(i);
                assertEquals(x.get(0).getAsString(), s.font(), id + " #" + i + " Schrift");
                assertEquals(x.get(1).getAsString(), s.text(), id + " #" + i + " Text");
                assertEquals(x.get(2).getAsString(), s.color(), id + " #" + i + " Farbe");
            }
            // der Stift endet am rechten Rand des Schilds, sonst stünde es nicht mittig
            assertEquals(composer.breite(inhalt)[0], composer.pen(), id + ": Breite");
            assertEquals(0, composer.pen() % layout.brett.raster(), id + ": Raster");
        }
    }

    @Test
    void dieUhrZappeltNicht() throws Exception {
        BrettComposer composer = new BrettComposer(FrameComposerGoldenTest.layout());
        // gleiche Breite für jede Uhrzeit mit vier Ziffern: die Ziffern sind gleich breit
        int w = -1;
        for (String zeit : List.of("00:00", "11:11", "14:30", "23:59", "07:48")) {
            composer.compose(new BrettComposer.Inhalt("sonne", zeit, "", "Mo. 1. Jan.", "1", 0, "tag"));
            if (w < 0) w = composer.pen();
            assertEquals(w, composer.pen(), zeit);
        }
    }

    @Test
    void unbekannteZeichenInDerUhrFallenAuf() throws Exception {
        BrettComposer composer = new BrettComposer(FrameComposerGoldenTest.layout());
        assertThrows(IllegalArgumentException.class,
                () -> composer.compose(new BrettComposer.Inhalt("sonne", "14.30", "", "Mo.", "1", 0, "tag")));
    }
}
