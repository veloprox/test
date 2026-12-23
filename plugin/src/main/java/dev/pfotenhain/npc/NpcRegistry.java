package dev.pfotenhain.npc;

import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Alle NPC-Definitionen aus npcs.yml (inklusive gespeicherter Positionen). Auf Englisch liegen die
 * Tierarten aus sprache/en/npcs.yml darüber; gespeichert wird immer nur in npcs.yml selbst.
 */
public final class NpcRegistry {

    private final File file;
    /** Legt die Texte der eingestellten Sprache über die gelesene Datei. */
    private final UnaryOperator<YamlConfiguration> sprache;
    private final Map<String, NpcDefinition> npcs = new LinkedHashMap<>();
    /** Feste Plätze, z. B. in den Häusern der Lindengasse: Sie gelten vor der Position aus npcs.yml. */
    private final Map<String, NpcDefinition.NpcPosition> fest = new LinkedHashMap<>();

    public NpcRegistry(File file) {
        this(file, UnaryOperator.identity());
    }

    public NpcRegistry(File file, UnaryOperator<YamlConfiguration> sprache) {
        this.file = file;
        this.sprache = sprache;
    }

    public void load() {
        npcs.clear();
        YamlConfiguration y = sprache.apply(YamlConfiguration.loadConfiguration(file));
        for (String id : y.getKeys(false)) {
            ConfigurationSection s = y.getConfigurationSection(id);
            if (s == null) continue;
            NpcDefinition.NpcPosition pos = null;
            ConfigurationSection p = s.getConfigurationSection("position");
            if (p != null) {
                pos = new NpcDefinition.NpcPosition(p.getString("welt", "world"), p.getDouble("x"), p.getDouble("y"),
                        p.getDouble("z"), (float) p.getDouble("yaw"));
            }
            npcs.put(id, new NpcDefinition(id, s.getString("name", id), s.getString("art", ""),
                    s.getString("farbe", "#e07b39"), s.getString("stimme", "mittel"), (float) s.getDouble("tonhoehe", 1.0),
                    (float) s.getDouble("tempo", 1.0),
                    s.getString("skin", ""), s.getBoolean("schmal", false), s.getString("dialog", id + ".gruss"),
                    s.getString("erstes-treffen", ""), fest.getOrDefault(id, pos)));
        }
    }

    /** Gibt einer Figur einen festen Platz (nur im Speicher, npcs.yml bleibt, wie sie ist). */
    public void festerPlatz(String id, NpcDefinition.NpcPosition pos) {
        fest.put(id, pos);
        npcs.computeIfPresent(id, (k, d) -> d.withPosition(pos));
    }

    /** Hat die Figur einen festen Platz (dann ändert /pfote npc setzen nichts)? */
    public boolean hatFestenPlatz(String id) {
        return fest.containsKey(id);
    }

    public Optional<NpcDefinition> get(String id) {
        return Optional.ofNullable(npcs.get(id));
    }

    public Collection<NpcDefinition> all() {
        return npcs.values();
    }

    /** Speichert eine neue Position (Rest der Datei bleibt erhalten). */
    public void savePosition(String id, NpcDefinition.NpcPosition pos) throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(file);
        } catch (InvalidConfigurationException e) {
            // sonst bliebe von der Datei nur diese eine Position
            throw new IOException(T.t("{0} lässt sich nicht lesen: {1}", file.getName(), e.getMessage()), e);
        }
        String base = id + ".position.";
        y.set(base + "welt", pos.world());
        y.set(base + "x", round(pos.x()));
        y.set(base + "y", round(pos.y()));
        y.set(base + "z", round(pos.z()));
        y.set(base + "yaw", round(pos.yaw()));
        Standdatei.schreiben(file, y);
        npcs.computeIfPresent(id, (k, d) -> d.withPosition(pos));
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
