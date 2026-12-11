package dev.pfotenhain.spieler;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/** Lädt Spielstände beim Betreten, speichert sie beim Verlassen und regelmäßig zwischendurch. */
public final class SpielstandService implements Listener, Runnable {

    private final Plugin plugin;
    private final Path dir;
    private final Logger log;
    private final Map<UUID, Spielstand> geladen = new HashMap<>();

    public SpielstandService(Plugin plugin, Path dir) {
        this.plugin = plugin;
        this.dir = dir;
        this.log = plugin.getLogger();
    }

    public Spielstand get(Player p) {
        Spielstand s = geladen.computeIfAbsent(p.getUniqueId(), id -> load(id, p.getName()));
        s.name(p.getName());
        return s;
    }

    /** Spielstand eines Spielers, der gerade nicht online ist (wird nicht zwischengespeichert). */
    public Optional<Spielstand> offline(UUID id) {
        Spielstand s = geladen.get(id);
        if (s != null) return Optional.of(s);
        Path f = file(id);
        return Files.exists(f) ? Optional.of(load(id, "?")) : Optional.empty();
    }

    private Spielstand load(UUID id, String name) {
        Path f = file(id);
        if (!Files.exists(f)) return new Spielstand(id, name);
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(f.toFile());
            return Spielstand.from(id, y);
        } catch (IOException | InvalidConfigurationException e) {
            log.severe(T.t("Spielstand {0} ist beschädigt: {1}", f.getFileName(), e.getMessage()));
            try {
                Files.copy(f, f.resolveSibling(f.getFileName() + ".kaputt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // nur eine Sicherung
            }
            return new Spielstand(id, name);
        }
    }

    public void save(Spielstand s) {
        if (!s.dirty()) return;
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve(s.uuid() + ".yml.tmp");
            s.toYaml().save(tmp.toFile());
            Files.move(tmp, file(s.uuid()), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            s.saved();
        } catch (IOException e) {
            log.severe(T.t("Konnte Spielstand von {0} nicht speichern: {1}", s.name(), e.getMessage()));
        }
    }

    public void saveAll() {
        geladen.values().forEach(this::save);
    }

    private Path file(UUID id) {
        return dir.resolve(id + ".yml");
    }

    /** Alle paar Minuten: geänderte Spielstände sichern. */
    @Override
    public void run() {
        saveAll();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        get(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Spielstand s = geladen.get(id);
        if (s != null) {
            save(s);
            // erst nach den anderen Quit-Handlern vergessen
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (Bukkit.getPlayer(id) == null) geladen.remove(id);
            });
        }
    }
}
