package dev.pfotenhain.klang;

import dev.pfotenhain.sprache.T;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Alle Klänge des Resourcepacks mit Länge, Kategorie und Titel. */
public final class SoundCatalog {

    private final Map<String, Klang> sounds;

    private SoundCatalog(Map<String, Klang> sounds) {
        this.sounds = Collections.unmodifiableMap(sounds);
    }

    public static SoundCatalog load(InputStream in) throws IOException {
        if (in == null) {
            throw new IOException(T.t("klang-manifest.json fehlt im Plugin"));
        }
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            Map<String, Klang> map = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("sounds").entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                map.put(e.getKey(), new Klang(
                        e.getKey(),
                        o.get("file").getAsString(),
                        o.has("category") ? o.get("category").getAsString() : "master",
                        o.has("stream") && o.get("stream").getAsBoolean(),
                        o.has("duration_ms") ? o.get("duration_ms").getAsLong() : 1000L,
                        o.has("title") ? o.get("title").getAsString() : e.getKey(),
                        takte(o),
                        o.has("weiter_ms") ? Math.max(0L, o.get("weiter_ms").getAsLong()) : 0L));
            }
            return new SoundCatalog(map);
        }
    }

    /** Taktanfänge in Millisekunden (aufsteigend); fehlen sie, ein leeres Feld. */
    private static int[] takte(JsonObject o) {
        if (!o.has("takte_ms") || !o.get("takte_ms").isJsonArray()) return new int[0];
        var a = o.getAsJsonArray("takte_ms");
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsInt();
            if (i > 0 && out[i] <= out[i - 1]) return new int[0]; // kaputt: lieber ohne Takt wechseln
        }
        return out;
    }

    public Optional<Klang> find(String id) {
        return Optional.ofNullable(sounds.get(id));
    }

    public Klang get(String id) {
        Klang k = sounds.get(id);
        if (k == null) {
            throw new IllegalArgumentException(T.t("Unbekannter Klang: {0}", id));
        }
        return k;
    }

    public boolean has(String id) {
        return sounds.containsKey(id);
    }

    public Map<String, Klang> all() {
        return sounds;
    }

    /** IDs aller Musikstücke ohne Präfix, z. B. "stunde_08". */
    public List<String> musicIds() {
        return sounds.keySet().stream().filter(k -> k.startsWith("musik.")).map(k -> k.substring(6)).sorted().toList();
    }
}
