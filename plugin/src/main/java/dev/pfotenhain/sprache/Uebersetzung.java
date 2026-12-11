package dev.pfotenhain.sprache;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Die englischen Texte einer Inhaltsdatei (items.yml, briefe.yml …) stehen in sprache/en/&lt;datei&gt;
 * und werden über die deutsche Datei gelegt: erst die Fassung aus dem Plugin, dann eine eigene aus dem
 * Datenordner. Zahlen, Preise und alles andere kommen weiter aus der deutschen Datei.
 */
public final class Uebersetzung {

    /** Wo die englischen Inhaltsdateien liegen (im Plugin und im Datenordner). */
    public static final String ORDNER = "sprache/en/";

    private Uebersetzung() {
    }

    /** Die Datei in der eingestellten Sprache (bei Deutsch unverändert). */
    public static YamlConfiguration anwenden(Plugin plugin, String datei, YamlConfiguration deutsch) {
        if (!Sprache.englisch()) return deutsch;
        YamlConfiguration y = deutsch;
        try (InputStream in = plugin.getResource(ORDNER + datei)) {
            if (in != null) {
                y = ueberlagern(y, YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            plugin.getLogger().warning(ORDNER + datei + ": " + e.getMessage());
        }
        File eigene = new File(plugin.getDataFolder(), ORDNER + datei);
        if (eigene.isFile()) y = ueberlagern(y, YamlConfiguration.loadConfiguration(eigene));
        return y;
    }

    /** Legt die Texte aus {@code oben} über {@code unten} (siehe {@link Sprache#ueberlagern}). */
    public static YamlConfiguration ueberlagern(ConfigurationSection unten, ConfigurationSection oben) {
        Map<String, Object> m = Sprache.ueberlagern(alsMap(unten), alsMap(oben));
        YamlConfiguration neu = new YamlConfiguration();
        fuellen(neu, m);
        return neu;
    }

    static Map<String, Object> alsMap(ConfigurationSection s) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : s.getKeys(false)) {
            Object v = s.get(k);
            m.put(k, v instanceof ConfigurationSection c ? alsMap(c) : v);
        }
        return m;
    }

    private static void fuellen(ConfigurationSection s, Map<?, ?> m) {
        m.forEach((k, v) -> {
            String key = String.valueOf(k);
            if (v instanceof Map<?, ?> mm) {
                fuellen(s.createSection(key), mm);
            } else {
                s.set(key, v);
            }
        });
    }
}
