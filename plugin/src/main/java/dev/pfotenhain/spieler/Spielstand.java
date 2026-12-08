package dev.pfotenhain.spieler;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Was ein Spieler in Pfotenhain besitzt und gesammelt hat: Eicheln, Sammlung (wie oft gefangen
 * oder gefunden) und Rekordgrößen. Gespeichert in plugins/Pfotenhain/spieler/&lt;uuid&gt;.yml.
 */
public final class Spielstand {

    private final UUID uuid;
    private String name;
    private long eicheln;
    private final Map<String, Integer> sammlung = new TreeMap<>();
    private final Map<String, Integer> rekord = new TreeMap<>();
    private boolean dirty;

    public Spielstand(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        if (!name.equals(this.name)) {
            this.name = name;
            dirty = true;
        }
    }

    public long eicheln() {
        return eicheln;
    }

    public void eicheln(long wert) {
        this.eicheln = Math.max(0, wert);
        dirty = true;
    }

    /** Zählt einen Fang oder Fund. @return true, wenn es das erste Mal war */
    public boolean sammeln(String id) {
        int vorher = sammlung.getOrDefault(id, 0);
        sammlung.put(id, vorher + 1);
        dirty = true;
        return vorher == 0;
    }

    public int anzahl(String id) {
        return sammlung.getOrDefault(id, 0);
    }

    public boolean kennt(String id) {
        return sammlung.containsKey(id);
    }

    public Map<String, Integer> sammlung() {
        return Collections.unmodifiableMap(sammlung);
    }

    /** Trägt eine Größe ein. @return true bei neuem Rekord (nicht beim allerersten Fang) */
    public boolean rekord(String id, int cm) {
        Integer alt = rekord.get(id);
        if (alt == null || cm > alt) {
            rekord.put(id, cm);
            dirty = true;
            return alt != null;
        }
        return false;
    }

    public int rekord(String id) {
        return rekord.getOrDefault(id, 0);
    }

    public boolean dirty() {
        return dirty;
    }

    public void saved() {
        dirty = false;
    }

    public YamlConfiguration toYaml() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(java.util.List.of("Spielstand von " + name + " (Pfotenhain)"));
        y.set("name", name);
        y.set("eicheln", eicheln);
        sammlung.forEach((k, v) -> y.set("sammlung." + k, v));
        rekord.forEach((k, v) -> y.set("rekord." + k, v));
        return y;
    }

    public static Spielstand from(UUID uuid, YamlConfiguration y) {
        Spielstand s = new Spielstand(uuid, y.getString("name", "?"));
        s.eicheln = Math.max(0, y.getLong("eicheln", 0));
        ConfigurationSection sm = y.getConfigurationSection("sammlung");
        if (sm != null) {
            for (String k : sm.getKeys(false)) s.sammlung.put(k, sm.getInt(k));
        }
        ConfigurationSection r = y.getConfigurationSection("rekord");
        if (r != null) {
            for (String k : r.getKeys(false)) s.rekord.put(k, r.getInt(k));
        }
        return s;
    }
}
