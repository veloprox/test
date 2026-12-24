package dev.pfotenhain.dialog.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plugin und Ressourcenpaket gehören zusammen: gleicher Stand, und jede Glyphe gibt es auch als Bild. */
class HudLayoutTest {

    private static final Path PAKET = Path.of("../resourcepack");
    private static final Path FONTS = PAKET.resolve("assets/pfotenhain/font");

    @Test
    void paketUndPluginHabenDenselbenStand() throws Exception {
        HudLayout l = FrameComposerGoldenTest.layout();
        assertTrue(l.passtZu(Files.readString(PAKET.resolve(HudLayout.STAND_IM_PAKET))),
                "Das Paket ist älter oder neuer als hud-layout.json: python3 -m tools.pack.build");
        assertFalse(l.passtZu(null), "ein Paket ohne Stand ist zu alt");
        assertFalse(l.passtZu("0000"));
    }

    @Test
    void jedeGlypheStehtInIhrerSchrift() throws Exception {
        HudLayout l = FrameComposerGoldenTest.layout();
        assertGlyphen(l.glyphs, l.hudFont);
        assertGlyphen(l.menue.glyphs(), l.menue.schild());
        assertGlyphen(l.brett.glyphs(), l.brett.font());
    }

    private static void assertGlyphen(Map<String, HudLayout.Glyph> glyphs, String font) throws IOException {
        assertFalse(glyphs.isEmpty(), font);
        Set<String> da = new TreeSet<>();
        String datei = font.substring(font.indexOf(':') + 1) + ".json";
        for (JsonElement e : JsonParser.parseString(Files.readString(FONTS.resolve(datei))).getAsJsonObject().getAsJsonArray("providers")) {
            JsonObject p = e.getAsJsonObject();
            if (!p.get("type").getAsString().equals("bitmap")) continue;
            p.getAsJsonArray("chars").forEach(z -> z.getAsString().codePoints().forEach(cp -> da.add(Character.toString(cp))));
            Path bild = PAKET.resolve("assets/pfotenhain/textures").resolve(p.get("file").getAsString().substring("pfotenhain:".length()));
            assertTrue(Files.exists(bild), bild + " fehlt");
            assertTrue(p.get("ascent").getAsInt() <= p.get("height").getAsInt(), font + ": ascent über height nimmt Minecraft nicht an");
        }
        Set<String> fehlen = new TreeSet<>();
        glyphs.forEach((name, g) -> {
            if (!da.contains(g.ch())) fehlen.add(name);
        });
        assertEquals(Set.of(), fehlen, font);
    }
}
