package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Stellt wieder hin, was in einer Stadt stehen soll, in der Welt aber fehlt: nach einem Absturz, bevor die
 * Welt gespeichert war, oder wenn jemand die Stadtwelt gelöscht oder aus einer älteren Sicherung geholt hat.
 * Jede Stadt wird einmal je Serverstart geprüft, sobald jemand sie betritt.
 *
 * <p>Ein Bau fehlt nur, wenn in einem ganzen Chunk nichts mehr von ihm da ist, nur Natur. Was Admins
 * umgebaut haben, bleibt also, wie es ist.
 */
public final class Wiederaufbau implements Runnable {

    /** Ein Block, den ein Bau setzt: Ort in der Welt und Material. */
    public record Stelle(int x, int y, int z, Material soll) {

        long chunk() {
            return Chunk.getChunkKey(x >> 4, z >> 4);
        }
    }

    /**
     * Etwas, das in der Stadt stehen soll.
     *
     * @param name    fürs Protokoll, schon übersetzt
     * @param stellen seine Blöcke
     * @param bauen   baut ihn wieder auf (im Hauptthread mit geladenen Chunks) und bekommt dafür die
     *                Schlüssel der Chunks, in denen er fehlt
     */
    public record Bau(String name, List<Stelle> stellen, Consumer<Set<Long>> bauen) {
    }

    /** So viele Blöcke eines Baus müssen in einem Chunk liegen, damit der Chunk für sich zählt. */
    static final int GENUG = 3;

    private static final Set<Material> LUFT = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);
    /** Boden und Findlinge, wie sie der Stadtplan legt (Luft, Wasser, Pflanzen und Bäume erkennen die Tags). */
    private static final Set<Material> BODEN = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.ROOTED_DIRT, Material.PODZOL, Material.MOSS_BLOCK, Material.CLAY, Material.SAND, Material.SANDSTONE,
            Material.GRAVEL, Material.DIRT_PATH, Material.STONE, Material.BEDROCK, Material.ANDESITE, Material.TUFF,
            Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.MOSSY_COBBLESTONE_STAIRS);
    private static final Set<Material> PFLANZEN = EnumSet.of(Material.SNOW, Material.BUSH, Material.FIREFLY_BUSH,
            Material.LEAF_LITTER, Material.MOSS_CARPET, Material.AZALEA, Material.FLOWERING_AZALEA, Material.LILY_PAD,
            Material.BROWN_MUSHROOM, Material.RED_MUSHROOM, Material.SHORT_DRY_GRASS, Material.TALL_DRY_GRASS,
            Material.PINK_PETALS, Material.WILDFLOWERS);

    private static final Map<String, Material> MATERIAL = new HashMap<>();

    private final Plugin plugin;
    private final StadtService staedte;
    private final List<Function<Stadt, List<Bau>>> quellen = new ArrayList<>();
    private final Set<UUID> geprueft = new HashSet<>();
    private int laufend;

    public Wiederaufbau(Plugin plugin, StadtService staedte) {
        this.plugin = plugin;
        this.staedte = staedte;
    }

    /** Wer Bauten beisteuert. Gebaut wird in dieser Reihenfolge, das Haus also vor den Möbeln darin. */
    public Wiederaufbau quelle(Function<Stadt, List<Bau>> q) {
        quellen.add(q);
        return this;
    }

    /** Wird gerade eine Stadt geprüft? */
    public boolean arbeitet() {
        return laufend > 0;
    }

    // ---- Bauten beschreiben -------------------------------------------------------------------------

    /** Die Blöcke eines Plans mit der Nordwest-Ecke bei (x0, y0, z0), ohne Luft und gewöhnlichen Boden. */
    public static List<Stelle> stellen(Bauplan plan, int x0, int y0, int z0, Map<String, String> werte) {
        List<Stelle> out = new ArrayList<>();
        for (int[] c : plan.zellen()) {
            Material m = material(plan.block(plan.zeichen(c), werte));
            if (zaehlt(m)) out.add(new Stelle(x0 + c[0], y0 + c[1], z0 + c[2], m));
        }
        return out;
    }

    /**
     * Ein Baum, den das Plugin gesetzt hat. Holz und Laub zählen getrennt: Laub derselben Sorte kann auch von
     * einem Baum daneben kommen und verrät nicht, dass der Stamm fehlt.
     */
    public static List<Bau> baum(String name, List<Stelle> bloecke, Consumer<Set<Long>> bauen) {
        Map<Boolean, List<Stelle>> teile = bloecke.stream().collect(Collectors.partitioningBy(st -> st.soll().name().endsWith("_LEAVES")));
        return teile.values().stream().filter(l -> !l.isEmpty()).map(l -> new Bau(name, l, bauen)).toList();
    }

    /** Ist ein solcher Block ein Zeichen dafür, dass der Bau steht? */
    public static boolean zaehlt(Material m) {
        return m != null && !LUFT.contains(m) && !BODEN.contains(m);
    }

    /** Das Material eines Block-Texts ("minecraft:oak_stairs[facing=north]"), null, wenn es keins ist. */
    public static Material material(String block) {
        return MATERIAL.computeIfAbsent(block, b -> {
            int k = b.indexOf('[');
            return Material.matchMaterial(k < 0 ? b : b.substring(0, k));
        });
    }

    /** Gehört dieses Material zur Natur einer Stadt? */
    static boolean natur(Material m) {
        return LUFT.contains(m) || BODEN.contains(m) || PFLANZEN.contains(m) || Tag.REPLACEABLE.isTagged(m)
                || Tag.FLOWERS.isTagged(m) || Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m);
    }

    /** Ist an dieser Stelle etwas gebaut? */
    private static boolean steht(World w, Stelle st) {
        Material ist = w.getBlockAt(st.x(), st.y(), st.z()).getType();
        return ist == st.soll() || !natur(ist);
    }

    /** Ist von alldem gar nichts mehr da? (Chunks müssen geladen sein, nur im Hauptthread.) */
    public static boolean weg(World w, List<Stelle> stellen) {
        return !stellen.isEmpty() && stellen.stream().noneMatch(st -> steht(w, st));
    }

    // ---- Prüfen und bauen ---------------------------------------------------------------------------

    /** Jede Sekunde: Wer ist gerade in welcher Stadt? */
    @Override
    public void run() {
        World w = staedte.welt();
        if (w == null) return;
        for (Player p : w.getPlayers()) {
            staedte.stadtBei(p.getLocation()).filter(Stadt::gebaut).filter(s -> geprueft.add(s.besitzer())).ifPresent(this::pruefen);
        }
    }

    private List<Bau> bauten(Stadt s) {
        List<Bau> out = new ArrayList<>();
        for (Function<Stadt, List<Bau>> q : quellen) out.addAll(q.apply(s));
        return out;
    }

    private void pruefen(Stadt s) {
        World w = staedte.welt();
        Set<Long> chunks = new HashSet<>();
        for (Bau b : bauten(s)) b.stellen().forEach(st -> chunks.add(st.chunk()));
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(w.getChunkAtAsync((int) k, (int) (k >> 32), true));
        laufend++;
        CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenRunAsync(() -> {
            // Nur eigene Tickets wieder abgeben: Vielleicht baut gerade noch jemand anderes in diesem Chunk
            List<Chunk> gehalten = laden.stream().map(CompletableFuture::join).filter(c -> c.addPluginChunkTicket(plugin)).toList();
            try {
                reparieren(s, w, chunks);
            } finally {
                gehalten.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin)).whenComplete((v, fehler) -> {
            laufend--;
            if (fehler != null) plugin.getLogger().log(Level.WARNING, T.t("Stadt {0}: Ob alles steht, ließ sich nicht prüfen", s.name()), fehler);
        });
    }

    private void reparieren(Stadt s, World w, Set<Long> geladen) {
        Set<String> neu = new LinkedHashSet<>();
        // Noch einmal nachsehen: Während die Chunks luden, kann etwas dazugekommen oder weggefallen sein
        for (Bau b : bauten(s)) {
            if (!b.stellen().stream().allMatch(st -> geladen.contains(st.chunk()))) continue;
            Set<Long> fehlt = fehlend(b.stellen(), st -> steht(w, st));
            if (fehlt.isEmpty()) continue;
            try {
                b.bauen().accept(fehlt);
                neu.add(b.name());
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, T.t("Stadt {0}: {1} ließ sich nicht wieder aufbauen", s.name(), b.name()), e);
            }
        }
        if (neu.isEmpty()) return;
        staedte.speichern();
        staedte.weltSichern();
        plugin.getLogger().info(T.t("Stadt {0}: Das fehlte in der Welt und steht jetzt wieder: {1}", s.name(), String.join(", ", neu)));
    }

    /**
     * Die Chunks, in denen ein Bau fehlt: wo keine einzige seiner Stellen steht. Liegen nur ein, zwei Blöcke
     * in einem Chunk (die Ecke eines Dachs), zählt er nur mit, wenn auch sonst nichts mehr steht.
     */
    static Set<Long> fehlend(List<Stelle> stellen, Predicate<Stelle> steht) {
        Map<Long, int[]> je = new HashMap<>(); // Chunk → {Stellen, davon stehen}
        for (Stelle st : stellen) {
            int[] n = je.computeIfAbsent(st.chunk(), k -> new int[2]);
            n[0]++;
            if (steht.test(st)) n[1]++;
        }
        boolean alles = je.values().stream().allMatch(n -> n[1] == 0);
        Set<Long> out = new HashSet<>();
        je.forEach((k, n) -> {
            if (n[1] == 0 && (alles || n[0] >= GENUG)) out.add(k);
        });
        return out;
    }
}
