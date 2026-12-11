package dev.pfotenhain.zeit;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.PfotenhainConfig;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Färbt die Stadt passend zur Jahreszeit: Die Biome im eingestellten Bereich werden auf
 * {@code pfotenhain:stadt_<jahreszeit>} gesetzt (Gras, Laub, Wasser, Himmel; im Winter fällt Schnee
 * statt Regen). Jeder Chunk merkt sich, welche Jahreszeit er schon trägt. Gemalt wird nach und nach,
 * ein paar Chunks pro Tick: im Bereich, den der Admin gesetzt hat, und in der ganzen Stadtwelt.
 */
public final class SeasonPainter implements Listener, Runnable {

    private record ChunkRef(String world, int x, int z) {
    }

    private final PfotenhainConfig.Seasons settings;
    private final boolean south;
    private final GameClock clock;
    private final Logger log;
    private final NamespacedKey marker;
    private final Predicate<String> ganzeWelt;
    private final Consumer<String> beiWechsel;
    private final ArrayDeque<ChunkRef> queue = new ArrayDeque<>();
    private final Set<ChunkRef> queued = new HashSet<>();
    private String current;
    private Biome biome;
    private long ticks;

    /**
     * @param ganzeWelt  Welten, die vollständig gefärbt werden (die Stadtwelt)
     * @param beiWechsel wird mit der Biom-ID aufgerufen, sobald eine neue Jahreszeit beginnt
     */
    public SeasonPainter(Plugin plugin, PfotenhainConfig config, GameClock clock, Predicate<String> ganzeWelt,
                         Consumer<String> beiWechsel) {
        this.ganzeWelt = ganzeWelt;
        this.beiWechsel = beiWechsel;
        this.settings = config.seasons();
        this.south = config.southernHemisphere();
        this.clock = clock;
        this.log = plugin.getLogger();
        this.marker = new NamespacedKey(plugin, "jahreszeit");
    }

    public void start() {
        if (!settings.active()) {
            log.info(T.t("Jahreszeiten-Farben in der Hauptwelt: kein Bereich gesetzt (/pfote jahreszeiten bereich <radius>)."));
        }
        switchTo(target());
    }

    /** Biom für heute (Kirschblüte hat Vorrang vor der Jahreszeit). */
    public String target() {
        return Season.biomeFor(clock.now().toLocalDate(), south);
    }

    public String current() {
        return current;
    }

    public int pending() {
        return queue.size();
    }

    private void switchTo(String id) {
        current = id;
        biome = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(Key.key("pfotenhain", id));
        if (biome == null) {
            log.warning(T.t("Biom pfotenhain:{0} fehlt. Ist das Datapack \"jahreszeiten\" aktiv? (/datapack list)", id));
            return;
        }
        beiWechsel.accept(id);
        if (settings.active() && Bukkit.getWorld(settings.world()) == null) {
            log.warning(T.t("Jahreszeiten-Farben: Welt {0} nicht gefunden", settings.world()));
        }
        for (World w : Bukkit.getWorlds()) {
            if (!ganzeWelt.test(w.getName()) && !(settings.active() && w.getName().equals(settings.world()))) continue;
            for (Chunk c : w.getLoadedChunks()) {
                consider(c);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (biome != null) consider(e.getChunk());
    }

    private void consider(Chunk c) {
        String world = c.getWorld().getName();
        boolean ganz = ganzeWelt.test(world);
        if (!ganz && !settings.touchesChunk(world, c.getX(), c.getZ())) return;
        if (current.equals(c.getPersistentDataContainer().get(marker, PersistentDataType.STRING))) return;
        if (ganz && biome.equals(c.getWorld().getBiome((c.getX() << 4) + 8, 64, (c.getZ() << 4) + 8))) {
            // frisch erzeugt, schon im richtigen Biom
            c.getPersistentDataContainer().set(marker, PersistentDataType.STRING, current);
            return;
        }
        ChunkRef ref = new ChunkRef(world, c.getX(), c.getZ());
        if (queued.add(ref)) queue.add(ref);
    }

    @Override
    public void run() {
        if (++ticks % 1200 == 0) { // jede Minute: neuer Tag, neue Jahreszeit?
            String t = target();
            if (!t.equals(current)) {
                log.info(T.t("Neue Jahreszeit: {0}", t));
                switchTo(t);
            }
        }
        if (biome == null) return;
        for (int i = 0; i < settings.chunksPerTick() && !queue.isEmpty(); i++) {
            ChunkRef r = queue.poll();
            queued.remove(r);
            paint(r);
        }
    }

    private void paint(ChunkRef r) {
        World w = Bukkit.getWorld(r.world());
        if (w == null || !w.isChunkLoaded(r.x(), r.z())) return;
        Chunk c = w.getChunkAt(r.x(), r.z());
        if (current.equals(c.getPersistentDataContainer().get(marker, PersistentDataType.STRING))) return;
        int bx = r.x() << 4;
        int bz = r.z() << 4;
        boolean ganz = ganzeWelt.test(r.world());
        for (int x = 0; x < 16; x += 4) {
            for (int z = 0; z < 16; z += 4) {
                if (!ganz && !settings.contains(r.world(), bx + x + 2, bz + z + 2)) continue;
                for (int y = w.getMinHeight(); y < w.getMaxHeight(); y += 4) {
                    w.setBiome(bx + x, y, bz + z, biome);
                }
            }
        }
        c.getPersistentDataContainer().set(marker, PersistentDataType.STRING, current);
        w.refreshChunk(r.x(), r.z());
    }

    public void stop() {
        queue.clear();
        queued.clear();
    }
}
