package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Maße und Glyphen der Dialogbox aus hud-layout.json (erzeugt von tools/pack/hud.py).
 * Die Breiten stimmen exakt mit dem überein, was der Java-Client für die Bitmap-Schrift berechnet.
 */
public final class HudLayout {

    public record Glyph(String ch, int advance, int width) {
    }

    final String hudFont;
    final List<String> lineFonts;
    final String nameFont;
    final List<String> choiceFonts;
    final TreeMap<Integer, String> spaces = new TreeMap<>();
    final Map<Integer, Integer> advances = new HashMap<>();
    final Set<Integer> colored = new HashSet<>();
    final Map<String, String> icons = new HashMap<>();
    final Map<String, Glyph> glyphs = new HashMap<>();
    final List<Integer> strips;
    final int panelWidth;
    final List<String> panelPieces;
    final int textX;
    final int textWidth;
    final int lines;
    final int plateX;
    final int platePad;
    final int cap;
    final int arrowX;
    final List<String> arrowFrames;
    final int choiceRight;
    final int choiceMax;
    final int choicePadLeft;
    final int choicePadRight;
    final String cursor;
    final int cursorGap;
    final Map<String, String> colors = new HashMap<>();

    private HudLayout(JsonObject o) {
        JsonObject fonts = o.getAsJsonObject("fonts");
        hudFont = fonts.get("hud").getAsString();
        lineFonts = strings(fonts.getAsJsonArray("lines"));
        nameFont = fonts.get("name").getAsString();
        choiceFonts = strings(fonts.getAsJsonArray("choices"));
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("spaces").entrySet()) {
            spaces.put(Integer.parseInt(e.getKey()), e.getValue().getAsString());
        }
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("advances").entrySet()) {
            advances.put(e.getKey().codePointAt(0), e.getValue().getAsInt());
        }
        for (JsonElement e : o.getAsJsonArray("colored")) {
            colored.add(e.getAsString().codePointAt(0));
        }
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("icons").entrySet()) {
            icons.put(e.getKey(), e.getValue().getAsString());
        }
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("glyphs").entrySet()) {
            JsonObject g = e.getValue().getAsJsonObject();
            glyphs.put(e.getKey(), new Glyph(g.get("char").getAsString(), g.get("adv").getAsInt(), g.get("width").getAsInt()));
        }
        strips = new ArrayList<>();
        o.getAsJsonArray("strips").forEach(e -> strips.add(e.getAsInt()));
        strips.sort((a, b) -> b - a);
        JsonObject panel = o.getAsJsonObject("panel");
        panelWidth = panel.get("width").getAsInt();
        panelPieces = strings(panel.getAsJsonArray("pieces"));
        JsonObject text = o.getAsJsonObject("text");
        textX = text.get("x").getAsInt();
        textWidth = text.get("width").getAsInt();
        lines = text.get("lines").getAsInt();
        JsonObject plate = o.getAsJsonObject("plate");
        plateX = plate.get("x").getAsInt();
        platePad = plate.get("pad").getAsInt();
        cap = plate.get("cap").getAsInt();
        JsonObject arrow = o.getAsJsonObject("arrow");
        arrowX = arrow.get("x").getAsInt();
        arrowFrames = strings(arrow.getAsJsonArray("frames"));
        JsonObject c = o.getAsJsonObject("choices");
        choiceRight = c.get("right").getAsInt();
        choiceMax = c.get("max").getAsInt();
        choicePadLeft = c.get("pad_left").getAsInt();
        choicePadRight = c.get("pad_right").getAsInt();
        cursor = c.get("cursor").getAsString();
        cursorGap = c.get("cursor_gap").getAsInt();
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("colors").entrySet()) {
            colors.put(e.getKey(), e.getValue().getAsString());
        }
    }

    public static HudLayout load(InputStream in) throws IOException {
        if (in == null) {
            throw new IOException(T.t("hud-layout.json fehlt im Plugin"));
        }
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new HudLayout(JsonParser.parseReader(r).getAsJsonObject());
        }
    }

    private static List<String> strings(com.google.gson.JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsString()));
        return out;
    }

    /** Breite eines Zeichens in der Textschrift; unbekannte Zeichen zählen wie '?'. */
    public int advance(int codePoint) {
        Integer a = advances.get(codePoint);
        return a != null ? a : advances.get((int) '?');
    }

    public boolean supports(int codePoint) {
        return advances.containsKey(codePoint);
    }

    public int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            w += advance(cp);
            i += Character.charCount(cp);
        }
        return w;
    }

    public boolean colored(int codePoint) {
        return colored.contains(codePoint);
    }

    /** Icon-Zeichen nach Name (eichel, pfote, herz …) oder null. */
    public String icon(String name) {
        return icons.get(name);
    }

    public Map<String, String> icons() {
        return icons;
    }

    public int textWidth() {
        return textWidth;
    }

    public int lines() {
        return lines;
    }

    public int choiceMax() {
        return choiceMax;
    }

    public String color(String key) {
        return colors.getOrDefault(key, "#ffffff");
    }

    Glyph glyph(String key) {
        Glyph g = glyphs.get(key);
        if (g == null) {
            throw new IllegalStateException(T.t("HUD-Glyphe fehlt: {0}", key));
        }
        return g;
    }
}
