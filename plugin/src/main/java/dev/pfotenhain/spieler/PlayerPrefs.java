package dev.pfotenhain.spieler;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Optional;

/** Einstellungen und Fortschritt pro Spieler, direkt am Spieler gespeichert (PersistentDataContainer). */
public final class PlayerPrefs {

    private final NamespacedKey music;
    private final NamespacedKey ambience;
    private final NamespacedKey zone;
    private final NamespacedKey firstVisit;
    private final Plugin plugin;

    public PlayerPrefs(Plugin plugin) {
        this.plugin = plugin;
        this.music = new NamespacedKey(plugin, "musik");
        this.ambience = new NamespacedKey(plugin, "ambiente");
        this.zone = new NamespacedKey(plugin, "zeitzone");
        this.firstVisit = new NamespacedKey(plugin, "erster_besuch");
    }

    public boolean music(Player p) {
        return p.getPersistentDataContainer().getOrDefault(music, PersistentDataType.BOOLEAN, true);
    }

    public void music(Player p, boolean on) {
        p.getPersistentDataContainer().set(music, PersistentDataType.BOOLEAN, on);
    }

    public boolean ambience(Player p) {
        return p.getPersistentDataContainer().getOrDefault(ambience, PersistentDataType.BOOLEAN, true);
    }

    public void ambience(Player p, boolean on) {
        p.getPersistentDataContainer().set(ambience, PersistentDataType.BOOLEAN, on);
    }

    public Optional<ZoneId> zone(Player p) {
        String s = p.getPersistentDataContainer().get(zone, PersistentDataType.STRING);
        if (s == null) return Optional.empty();
        try {
            return Optional.of(ZoneId.of(s));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    public void zone(Player p, ZoneId id) {
        if (id == null) {
            p.getPersistentDataContainer().remove(zone);
        } else {
            p.getPersistentDataContainer().set(zone, PersistentDataType.STRING, id.getId());
        }
    }

    /** Zeitpunkt (Epoch-Millis) des allerersten Besuchs; wird beim ersten Aufruf gesetzt. */
    public long firstVisit(Player p, long nowMillis) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        Long t = pdc.get(firstVisit, PersistentDataType.LONG);
        if (t == null) {
            pdc.set(firstVisit, PersistentDataType.LONG, nowMillis);
            return nowMillis;
        }
        return t;
    }

    public boolean flag(Player p, String name) {
        return p.getPersistentDataContainer().has(flagKey(name));
    }

    public void flag(Player p, String name, boolean set) {
        if (set) {
            p.getPersistentDataContainer().set(flagKey(name), PersistentDataType.BOOLEAN, true);
        } else {
            p.getPersistentDataContainer().remove(flagKey(name));
        }
    }

    private NamespacedKey flagKey(String name) {
        return new NamespacedKey(plugin, "flag." + name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
    }
}
