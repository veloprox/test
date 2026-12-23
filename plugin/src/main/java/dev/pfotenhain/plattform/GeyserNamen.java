package dev.pfotenhain.plattform;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Die Geyser-Zuordnungen im Plugin nennen jeden Gegenstand, jedes Möbel und jede Tapete auf Deutsch
 * ({@code display_name}: So heißt etwas auf Bedrock, solange es selbst keinen Namen mitbringt). Spricht der
 * Server Englisch, setzt das Plugin beim Kopieren die englischen Namen ein.
 */
public final class GeyserNamen {

    private static final Pattern NAME = Pattern.compile("(\"display_name\"\\s*:\\s*)(\"(?:[^\"\\\\]|\\\\.)*\")");

    private GeyserNamen() {
    }

    /** Merkt sich zu jedem deutschen Namen den englischen: Beide stehen in ihren Dateien an derselben Stelle. */
    public static void paare(ConfigurationSection deutsch, ConfigurationSection englisch, Map<String, String> paare) {
        for (String k : deutsch.getKeys(true)) {
            if (k.endsWith(".name") && deutsch.isString(k) && englisch.isString(k)) {
                paare.putIfAbsent(deutsch.getString(k), englisch.getString(k));
            }
        }
    }

    /** Tauscht die Namen in einer Zuordnung aus. Was nicht in {@code paare} steht, bleibt, wie es ist. */
    public static String einsetzen(String json, Map<String, String> paare) {
        return NAME.matcher(json).replaceAll(m -> {
            String name = JsonParser.parseString(m.group(2)).getAsString();
            return Matcher.quoteReplacement(m.group(1) + new JsonPrimitive(paare.getOrDefault(name, name)));
        });
    }
}
