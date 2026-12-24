package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Miras täglicher Rundgang: Ist am Morgen jemand in einer Stadt, zählt Mira Bäume und Blumen im
 * Stadtkern, schaut nach liegen gebliebenem Treibgut und nach fertigen Bauwerken und schreibt den
 * Stadtbericht. Außerdem spülen Fluss und Meer jeden Tag Treibgut an, und mit der Regel
 * „Wildblumen“ säen sich über Nacht ein paar Blumen aus.
 */
public final class BerichtService implements Runnable, Listener {

    /** Gezählt wird der Stadtkern zwischen Bahnhof und Strand (relativ zur Stadtmitte). */
    static final int X1 = -StadtLayout.HALB;
    static final int X2 = StadtLayout.HALB;
    static final int Z1 = StadtLayout.NORD;
    static final int Z2 = 60;
    private static final int Y1 = StadtLayout.WASSER - 4;
    private static final int Y2 = StadtLayout.OBEN + 16;
    /** So viele Blumen säen sich mit der Regel „Wildblumen“ jede Nacht aus. */
    static final int WILDBLUMEN = 8;
    private static final BlockData BEDROCK_TREIBGUT = Material.DEAD_BUSH.createBlockData();

    private final Plugin plugin;
    private final StadtService staedte;
    private final ProjektService projekte;
    private final ItemFactory items;
    private final Platform platform;
    private final Geldbeutel beutel;
    private final Supplier<LocalDate> spieltag;
    private final int treibgutHoechstens;
    private final org.bukkit.NamespacedKey marke;
    private final Set<Material> stamm = EnumSet.noneOf(Material.class);
    private final Set<Material> boden = EnumSet.noneOf(Material.class);
    private final Set<Material> setzling = EnumSet.noneOf(Material.class);
    private final Set<Material> blume = EnumSet.noneOf(Material.class);
    private final Set<Material> kleineBlume = EnumSet.noneOf(Material.class);
    private final Map<String, UUID> anzeigen = new HashMap<>();
    private final Map<UUID, List<StadtLayout.Punkt>> stellen = new HashMap<>();
    private final Set<UUID> zaehlt = ConcurrentHashMap.newKeySet();
    private BiConsumer<Stadt, Integer> bestnote = (s, p) -> { };
    private Consumer<Stadt> neu = s -> { };
    private long ticks;
    /** Wer gerade eine Spürnase hat (Pfirsich-Eistee aus dem Café): Treibgut funkelt für diese Person. */
    private java.util.function.Predicate<Player> spuernase = p -> false;

    public BerichtService(Plugin plugin, StadtService staedte, ProjektService projekte, ItemFactory items, Platform platform,
                          Geldbeutel beutel, Supplier<LocalDate> spieltag, int treibgutHoechstens) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.projekte = projekte;
        this.items = items;
        this.platform = platform;
        this.beutel = beutel;
        this.spieltag = spieltag;
        this.treibgutHoechstens = Math.max(0, treibgutHoechstens);
        this.marke = new org.bukkit.NamespacedKey(plugin, "treibgut");
        // Tags nur im Hauptthread lesen; gezählt wird später in einem anderen Thread
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.isBlock()) continue;
            if (Tag.LOGS.isTagged(m)) stamm.add(m);
            if (Halt.erde(m)) boden.add(m);
            if (Tag.SAPLINGS.isTagged(m) && m != Material.FLOWERING_AZALEA) setzling.add(m);
            if (Tag.FLOWERS.isTagged(m) && !Tag.LEAVES.isTagged(m) && m != Material.MANGROVE_PROPAGULE
                    && m != Material.CHORUS_FLOWER && m != Material.SPORE_BLOSSOM && m != Material.WITHER_ROSE) {
                blume.add(m);
            }
            if (Tag.SMALL_FLOWERS.isTagged(m) && m != Material.WITHER_ROSE) kleineBlume.add(m);
        }
    }

    /** Wird aufgerufen, wenn eine Stadt so gut ist wie nie (4 oder 5 Pfoten): Mira schreibt. */
    public void beiBestnote(BiConsumer<Stadt, Integer> r) {
        this.bestnote = r;
    }

    /** Wird nach jedem neuen Bericht aufgerufen (z. B. für die Stadttafel). */
    public void beiNeuemBericht(Consumer<Stadt> r) {
        this.neu = r;
    }

    public void spuernase(java.util.function.Predicate<Player> p) {
        this.spuernase = p == null ? x -> false : p;
    }

    /** Jede Sekunde: Treibgut, Wildblumen und Bericht für Städte, in denen gerade jemand ist. */
    @Override
    public void run() {
        World w = staedte.welt();
        if (w == null || !staedte.aktiv()) return;
        ticks += 20;
        LocalDate heute = spieltag.get();
        Map<UUID, Stadt> da = new HashMap<>();
        for (Player p : w.getPlayers()) {
            staedte.stadtBei(p.getLocation()).filter(Stadt::gebaut).ifPresent(s -> da.putIfAbsent(s.besitzer(), s));
        }
        for (Stadt s : da.values()) {
            Gemeinde g = s.gemeinde();
            if (!heute.equals(g.treibgutTag())) anspuelen(s, heute);
            if (g.regel(heute) == Charta.WILDBLUMEN && !heute.equals(g.blumenTag())) aussaeen(s, heute);
            if (!g.berichtVon(heute) && zaehlt.add(s.besitzer())) zaehlen(s, heute);
        }
        anzeigen(w);
    }

    // ---- Treibgut -----------------------------------------------------------------------------------

    private List<StadtLayout.Punkt> stellen(Stadt s) {
        return stellen.computeIfAbsent(s.besitzer(), k -> Treibgut.stellen(staedte.layout(s)));
    }

    private void anspuelen(Stadt s, LocalDate heute) {
        Gemeinde g = s.gemeinde();
        StadtLayout l = staedte.layout(s);
        World w = staedte.welt();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        List<Treibgut> neuesTreibgut = Treibgut.anspuelen(stellen(s), l.seed(), heute, g.treibgut(), treibgutHoechstens, (x, z) -> {
            int wx = mx + x;
            int wz = mz + z;
            if (!w.isChunkLoaded(wx >> 4, wz >> 4)) return false;
            Block b = w.getBlockAt(wx, l.hoehe(x, z), wz);
            return (b.getType() == Material.SAND || b.getType() == Material.GRASS_BLOCK)
                    && b.getRelative(BlockFace.UP).getType().isAir();
        });
        g.anspuelen(heute, neuesTreibgut);
        staedte.speichern();
    }

    private static String schluessel(Stadt s, Treibgut t) {
        return s.besitzer() + ":" + t.x() + ":" + t.z();
    }

    /** Treibgut in der Nähe von Spielern zeigen (Java: liegender Gegenstand, Bedrock: trockener Busch). */
    private void anzeigen(World w) {
        Set<String> sichtbar = new HashSet<>();
        for (Player p : w.getPlayers()) {
            Optional<Stadt> st = staedte.stadtBei(p.getLocation());
            if (st.isEmpty()) continue;
            Stadt s = st.get();
            List<Treibgut> liste = s.gemeinde().treibgut();
            if (liste.isEmpty()) continue;
            StadtLayout l = staedte.layout(s);
            boolean bedrock = platform.isBedrock(p);
            boolean funkeln = spuernase.test(p); // läuft jede Sekunde
            for (Treibgut t : liste) {
                int wx = s.zelle().mitteX() + t.x();
                int wz = s.zelle().mitteZ() + t.z();
                double dx = p.getLocation().getX() - wx;
                double dz = p.getLocation().getZ() - wz;
                if (dx * dx + dz * dz > 48 * 48 || !w.isChunkLoaded(wx >> 4, wz >> 4)) continue;
                Block grund = w.getBlockAt(wx, l.hoehe(t.x(), t.z()), wz);
                Block oben = grund.getRelative(BlockFace.UP);
                if (!ProjektService.frei(oben) || !grund.getType().isSolid()) {
                    // jemand hat darauf gebaut: das Treibgut ist darunter verschwunden
                    s.gemeinde().aufsammeln(t.x(), t.z());
                    staedte.speichern();
                    continue;
                }
                String key = schluessel(s, t);
                sichtbar.add(key);
                anzeigen.computeIfAbsent(key, k -> anzeige(grund, t, k));
                if (bedrock && ticks % 40 == 0 && oben.getType().isAir()) p.sendBlockChange(oben.getLocation(), BEDROCK_TREIBGUT);
                if (funkeln) {
                    p.spawnParticle(org.bukkit.Particle.END_ROD, oben.getLocation().add(0.5, 0.35, 0.5), 3, 0.18, 0.3, 0.18, 0.004,
                            null, true);
                }
            }
        }
        Iterator<Map.Entry<String, UUID>> it = anzeigen.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, UUID> e = it.next();
            if (sichtbar.contains(e.getKey())) continue;
            Entity ent = plugin.getServer().getEntity(e.getValue());
            if (ent != null) ent.remove();
            it.remove();
        }
    }

    private UUID anzeige(Block grund, Treibgut t, String key) {
        Location ort = grund.getLocation().add(0.5, 1.02, 0.5);
        float drehung = (float) Math.toRadians((key.hashCode() & 7) * 45);
        ItemDisplay d = ort.getWorld().spawn(ort, ItemDisplay.class, e -> {
            e.setItemStack(items.icon(t.item(), Component.empty(), List.of()));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(drehung, 0, 1, 0),
                    new Vector3f(0.75f, 0.75f, 0.75f), new AxisAngle4f((float) -Math.PI / 2, 1, 0, 0)));
            e.setViewRange(0.5f);
            e.setPersistent(false);
            e.getPersistentDataContainer().set(marke, PersistentDataType.STRING, key);
        });
        return d.getUniqueId();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSammeln(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || !staedte.istStadtwelt(b.getWorld())) return;
        Optional<StadtService.Lage> lage = staedte.lage(b.getLocation());
        if (lage.isEmpty() || lage.get().stadt() == null || !lage.get().imBereich()) return;
        Stadt s = lage.get().stadt();
        int x = lage.get().x();
        int z = lage.get().z();
        Optional<Treibgut> t = s.gemeinde().treibgut().stream().filter(tg -> tg.x() == x && tg.z() == z).findFirst();
        if (t.isEmpty()) return;
        int y = lage.get().layout().hoehe(x, z);
        if (b.getY() != y && b.getY() != y + 1) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!s.darfBauen(p.getUniqueId()) && !staedte.baumodus(p)) {
            p.sendActionBar(Component.text(T.t("Das Treibgut sammeln {0} und Freunde ein.", s.besitzerName()), ProjektService.SANFT));
            return;
        }
        aufsammeln(p, s, t.get(), b.getWorld().getBlockAt(b.getX(), y, b.getZ()));
    }

    private void aufsammeln(Player p, Stadt s, Treibgut t, Block grund) {
        if (s.gemeinde().aufsammeln(t.x(), t.z()).isEmpty()) return;
        staedte.speichern();
        UUID id = anzeigen.remove(schluessel(s, t));
        if (id != null) {
            Entity ent = plugin.getServer().getEntity(id);
            if (ent != null) ent.remove();
        }
        Block oben = grund.getRelative(BlockFace.UP);
        Location mitte = oben.getLocation().add(0.5, 0.2, 0.5);
        mitte.getWorld().spawnParticle(Particle.SPLASH, mitte, 12, 0.25, 0.1, 0.25, 0);
        mitte.getWorld().playSound(Sound.sound(Key.key("minecraft:entity.item.pickup"), Sound.Source.PLAYER, 0.8f, 1.1f),
                mitte.getX(), mitte.getY(), mitte.getZ());
        for (Player q : mitte.getWorld().getPlayers()) {
            if (platform.isBedrock(q) && q.getLocation().distanceSquared(mitte) < 64 * 64) q.sendBlockChange(oben.getLocation(), oben.getBlockData());
        }
        String name = items.catalog().item(t.item()).map(d -> d.name()).orElse(T.t("Treibgut"));
        if (items.catalog().item(t.item()).isPresent()) {
            ItemStack st = items.create(t.item(), 1);
            p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        }
        p.sendActionBar(Component.text(T.t("✿ Aufgesammelt: {0}. Danke fürs Aufräumen!", name), ProjektService.AKZENT));
    }

    /** Beim Abschalten: alles Angezeigte entfernen. */
    public void entfernenAlle() {
        for (UUID id : anzeigen.values()) {
            Entity ent = plugin.getServer().getEntity(id);
            if (ent != null) ent.remove();
        }
        anzeigen.clear();
    }

    public boolean istTreibgut(Entity e) {
        return e.getPersistentDataContainer().has(marke, PersistentDataType.STRING);
    }

    // ---- Wildblumen ---------------------------------------------------------------------------------

    /** Mit der Regel „Wildblumen“: Neben Blumen auf der Wiese wächst über Nacht dieselbe Sorte nach. */
    private void aussaeen(Stadt s, LocalDate heute) {
        Gemeinde g = s.gemeinde();
        g.blumenTag(heute);
        staedte.speichern();
        World w = staedte.welt();
        StadtLayout l = staedte.layout(s);
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        List<int[]> belegt = projekte.belegt(s);
        SplittableRandom r = new SplittableRandom(l.seed() * 17 + heute.toEpochDay());
        int gesetzt = 0;
        for (int versuch = 0; versuch < 400 && gesetzt < WILDBLUMEN; versuch++) {
            int x = r.nextInt(X1 + 3, X2 - 2);
            int z = r.nextInt(Z1 + 3, Z2 - 2);
            if (l.feld(x, z) != StadtLayout.Feld.GRAS || Bauplatz.lage(l, x, z, false) != Bauplatz.Grund.OK) continue;
            if (belegt.stream().anyMatch(f -> x >= f[0] - 1 && x <= f[2] + 1 && z >= f[1] - 1 && z <= f[3] + 1)) continue;
            int wx = mx + x;
            int wz = mz + z;
            if (!geladen(w, wx - 2, wz - 2) || !geladen(w, wx + 2, wz + 2) || !geladen(w, wx - 2, wz + 2) || !geladen(w, wx + 2, wz - 2)) {
                continue;
            }
            Block grund = w.getBlockAt(wx, l.hoehe(x, z), wz);
            Block platz = grund.getRelative(BlockFace.UP);
            if (grund.getType() != Material.GRASS_BLOCK || !platz.getType().isAir()) continue;
            Material sorte = nachbarBlume(platz);
            if (sorte == null) continue;
            platz.setType(sorte, false);
            gesetzt++;
        }
    }

    private static boolean geladen(World w, int x, int z) {
        return w.isChunkLoaded(x >> 4, z >> 4);
    }

    private Material nachbarBlume(Block platz) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    Material m = platz.getRelative(dx, dy, dz).getType();
                    if (kleineBlume.contains(m)) return m;
                }
            }
        }
        return null;
    }

    // ---- Zählen -------------------------------------------------------------------------------------

    /**
     * Mira zählt nach und schreibt den Bericht für heute. Die Chunks werden nach und nach geladen und
     * kopiert, gezählt wird in einem anderen Thread.
     */
    public CompletableFuture<Stadtbericht> zaehlen(Stadt s, LocalDate heute) {
        zaehlt.add(s.besitzer());
        World w = staedte.welt();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        List<long[]> chunks = new ArrayList<>();
        for (int cx = (mx + X1) >> 4; cx <= (mx + X2) >> 4; cx++) {
            for (int cz = (mz + Z1) >> 4; cz <= (mz + Z2) >> 4; cz++) chunks.add(new long[]{cx, cz});
        }
        Executor nebenher = r -> Bukkit.getScheduler().runTaskAsynchronously(plugin, r);
        Executor haupt = Bukkit.getScheduler().getMainThreadExecutor(plugin);
        return schnappschuesse(w, chunks)
                .thenApplyAsync(m -> zaehlung(m, mx, mz), nebenher)
                .thenApplyAsync(z -> fertig(s, heute, z[0], z[1]), haupt)
                .whenComplete((b, ex) -> {
                    zaehlt.remove(s.besitzer());
                    if (ex != null) plugin.getLogger().log(Level.WARNING, T.t("Stadtbericht für {0} ging schief", s.name()), ex);
                });
    }

    private CompletableFuture<Map<Long, ChunkSnapshot>> schnappschuesse(World w, List<long[]> chunks) {
        CompletableFuture<Map<Long, ChunkSnapshot>> fertig = new CompletableFuture<>();
        Map<Long, ChunkSnapshot> out = new ConcurrentHashMap<>();
        AtomicInteger offen = new AtomicInteger();
        new BukkitRunnable() {
            int i;

            @Override
            public void run() {
                int n = 0;
                while (i < chunks.size() && n < 8 && offen.get() < 12) {
                    int cx = (int) chunks.get(i)[0];
                    int cz = (int) chunks.get(i)[1];
                    i++;
                    n++;
                    if (w.isChunkLoaded(cx, cz)) {
                        out.put(chunkKey(cx, cz), w.getChunkAt(cx, cz).getChunkSnapshot(false, false, false));
                    } else {
                        offen.incrementAndGet();
                        w.getChunkAtAsync(cx, cz, true).whenComplete((c, ex) -> {
                            if (c != null) out.put(chunkKey(cx, cz), c.getChunkSnapshot(false, false, false));
                            offen.decrementAndGet();
                        });
                    }
                }
                if (i >= chunks.size() && offen.get() == 0) {
                    cancel();
                    fertig.complete(out);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return fertig;
    }

    private static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    /** {Bäume, Blumen} im Stadtkern. Läuft außerhalb des Hauptthreads. */
    private int[] zaehlung(Map<Long, ChunkSnapshot> m, int mx, int mz) {
        Welt welt = new Welt(m);
        int baeume = 0;
        int blumen = 0;
        for (int z = mz + Z1; z <= mz + Z2; z++) {
            for (int x = mx + X1; x <= mx + X2; x++) {
                for (int y = Y1; y <= Y2; y++) {
                    Material t = welt.typ(x, y, z);
                    if (t.isAir()) continue;
                    if (blume.contains(t)) {
                        if (!(welt.daten(x, y, z) instanceof Bisected b && b.getHalf() == Bisected.Half.TOP)) blumen++;
                        continue;
                    }
                    if (!boden.contains(welt.typ(x, y - 1, z))) continue;
                    if (setzling.contains(t)) {
                        baeume++;
                    } else if (stamm.contains(t) && !nebenStamm(welt, x, y, z) && hatKrone(welt, x, y, z)) {
                        baeume++;
                    }
                }
            }
        }
        return new int[]{baeume, blumen};
    }

    /** Gehört der Stamm zu einem dicken Baum, der schon gezählt wurde (2 × 2, nordwestlicher Stamm zählt)? */
    private boolean nebenStamm(Welt w, int x, int y, int z) {
        return stammAufBoden(w, x - 1, y, z) || stammAufBoden(w, x, y, z - 1) || stammAufBoden(w, x - 1, y, z - 1);
    }

    private boolean stammAufBoden(Welt w, int x, int y, int z) {
        return stamm.contains(w.typ(x, y, z)) && boden.contains(w.typ(x, y - 1, z));
    }

    /** Ein Baum hat oben natürliches Laub; aufgestellte Stämme und Baumstümpfe zählen nicht. */
    private boolean hatKrone(Welt w, int x, int y, int z) {
        int top = y;
        while (top < y + 32 && stamm.contains(w.typ(x, top + 1, z))) top++;
        for (int dy = -3; dy <= 2; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) {
                    if (w.daten(x + dx, top + dy, z + dz) instanceof Leaves l && !l.isPersistent()) return true;
                }
            }
        }
        return false;
    }

    /** Blöcke aus den Chunk-Kopien; was fehlt, ist Luft. */
    private record Welt(Map<Long, ChunkSnapshot> chunks) {
        Material typ(int x, int y, int z) {
            ChunkSnapshot c = chunks.get(chunkKey(x >> 4, z >> 4));
            return c == null ? Material.AIR : c.getBlockType(x & 15, y, z & 15);
        }

        BlockData daten(int x, int y, int z) {
            ChunkSnapshot c = chunks.get(chunkKey(x >> 4, z >> 4));
            return c == null ? null : c.getBlockData(x & 15, y, z & 15);
        }
    }

    /** Im Hauptthread: Bericht speichern, Bescheid geben, bei Bestnote Mira schreiben lassen. */
    private Stadtbericht fertig(Stadt s, LocalDate heute, int baeume, int blumen) {
        Gemeinde g = s.gemeinde();
        Stadtbericht b = new Stadtbericht(heute, baeume, blumen, g.liegtSeitGestern(heute), g.fertige().size());
        int vorher = g.bestePfoten();
        boolean bestnoteNeu = g.bericht(b);
        staedte.speichern();
        neu.accept(s);
        Player besitzer = Bukkit.getPlayer(s.besitzer());
        if (besitzer != null && !staedte.heuteGegruendet(s)) {
            besitzer.sendMessage(Component.text(T.t("✿ Mira war heute früh in {0} und hat nachgezählt: {1} ({2} von {3} Pfoten).", s.name(), Stadtbericht.pfotenText(b.pfoten()), b.pfoten(), Stadtbericht.MAX_PFOTEN),
                    ProjektService.AKZENT));
            List<String> neueProjekte = projekte.katalog().alle().stream()
                    .filter(pr -> pr.note() > Math.max(1, vorher) && pr.note() <= b.pfoten()).map(Projekt::name).toList();
            if (!neueProjekte.isEmpty()) {
                besitzer.sendMessage(Component.text(T.t("  Neu im Baukatalog: {0}!", String.join(", ", neueProjekte)), ProjektService.GRUEN));
            }
            besitzer.sendMessage(Component.text(T.t("  Mehr steht in der Stadtmappe an der Stadttafel."), ProjektService.SANFT));
            if (bestnoteNeu) beutel.klang(besitzer, "jingle.erfolg");
        }
        if (bestnoteNeu) bestnote.accept(s, b.pfoten());
        return b;
    }

    /** Zählt Mira gerade irgendwo? */
    public boolean arbeitet() {
        return !zaehlt.isEmpty();
    }

    /** Für Admins: sofort neu zählen (auch wenn es heute schon einen Bericht gibt). */
    public CompletableFuture<Stadtbericht> jetztZaehlen(Stadt s) {
        if (!zaehlt.add(s.besitzer())) return CompletableFuture.completedFuture(null);
        return zaehlen(s, spieltag.get());
    }

    /** Für Admins: sofort Treibgut anspülen (zählt wie ein neuer Tag). */
    public int treibgutJetzt(Stadt s) {
        int vorher = s.gemeinde().treibgut().size();
        s.gemeinde().anspuelen(null, List.of());
        anspuelen(s, spieltag.get());
        return s.gemeinde().treibgut().size() - vorher;
    }
}
