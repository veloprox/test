package dev.pfotenhain.obst;

import dev.pfotenhain.item.ItemFactory;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Die Obstbäume in den Städten: Mira legt bei der Gründung eine kleine Obstwiese mit der Heimatfrucht
 * an (alte Städte bekommen sie bei der nächsten Ankunft), ein Rechtsklick auf einen Baum pflückt eine
 * Frucht, und gepflanztes Obst wächst in ein paar Tagen zu einem neuen Baum heran. Die Früchte hängen
 * als Item-Displays unter dem Laub (nur Java; Bedrock-Spieler pflücken trotzdem, ein Hinweis sagt, wie
 * viele hängen).
 */
public final class ObstService implements Listener, Runnable {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor FEHLER = TextColor.color(0xD0605A);
    /** Worauf Obstbäume wachsen. */
    static final Set<Material> BODEN = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MOSS_BLOCK);
    /** So weit müssen die Stämme zweier Obstbäume mindestens auseinander stehen. */
    static final double ABSTAND = 4;
    /** Breite der Klickfläche um eine Frucht (in Blöcken). */
    private static final double KLICK = 0.4;

    private final Plugin plugin;
    private final StadtService staedte;
    private final ItemFactory items;
    private final Supplier<LocalDate> spieltag;
    private final BiConsumer<Player, String> klang;
    /** Grundflächen von Rathaus, Tafel und Bauwerken einer Stadt [x1, z1, x2, z2] (relativ zur Stadtmitte). */
    private final Function<Stadt, List<int[]>> belegt;
    private final NamespacedKey key;
    /** Eine Frucht in der Welt: was man sieht und (für Java) eine kleine Fläche zum Anklicken. */
    private record Frucht(ItemDisplay bild, Interaction klick) {
        boolean gueltig() {
            return bild.isValid() && klick.isValid();
        }

        void entfernen() {
            bild.remove();
            klick.remove();
        }
    }

    /** Die Früchte in der Welt: "stadt/x/y/z/i" → Anzeige. */
    private final Map<String, Frucht> fruechte = new HashMap<>();
    /** Städte, deren Obstwiese gerade angelegt wird. */
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    /** Gäste: in welcher Stadt sie an welchem Tag schon eine Frucht als Andenken gepflückt haben. */
    private final Map<UUID, Map<UUID, LocalDate>> andenken = new HashMap<>();
    private final Map<String, BlockData> daten = new HashMap<>();
    /** Pläne und Fruchtplätze sind für Sorte, Stufe und Variante immer gleich: einmal rechnen genügt. */
    private final Map<String, Map<Obstplan.Pos, String>> plaene = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Map<Obstplan.Pos, String>> e) {
            return size() > 512;
        }
    };
    private final Map<String, List<Obstplan.Platz>> plaetze = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<Obstplan.Platz>> e) {
            return size() > 512;
        }
    };
    private World welt;
    private boolean ungespeichert;

    /** Ein Obstbaum in einer Stadt. */
    public record Treffer(Stadt stadt, Obstgarten.Baum baum) {
    }

    public ObstService(Plugin plugin, StadtService staedte, ItemFactory items, Supplier<LocalDate> spieltag,
                       BiConsumer<Player, String> klang, Function<Stadt, List<int[]>> belegt) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.items = items;
        this.spieltag = spieltag;
        this.klang = klang;
        this.belegt = belegt;
        this.key = new NamespacedKey(plugin, "obst");
    }

    // ---- Start und Ende -----------------------------------------------------------------------------

    public void start() {
        welt = staedte.welt();
        if (welt == null) return;
        for (Chunk c : welt.getLoadedChunks()) {
            for (Entity e : c.getEntities()) {
                if (istFrucht(e)) e.remove();
            }
        }
        run();
    }

    public void stop() {
        fruechte.values().forEach(Frucht::entfernen);
        fruechte.clear();
        if (ungespeichert) staedte.speichern();
        ungespeichert = false;
    }

    /** Wird gerade irgendwo eine Obstwiese gepflanzt? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    public boolean istFrucht(Entity e) {
        return e.getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    /** Die Heimatfrucht einer Stadt. */
    public Sorte heimat(Stadt s) {
        return Sorte.heimat(staedte.layout(s).seed());
    }

    // ---- Obstwiese anlegen --------------------------------------------------------------------------

    /**
     * Pflanzt die Obstwiese einer Stadt (nur einmal): ausgewachsene Bäume der Heimatfrucht an den
     * ersten freien Plätzen aus {@link StadtLayout#obstwiese()}. Was in der Welt im Weg steht, bleibt,
     * ebenso Rathaus, Tafel und Bauwerke samt dem Platz vor ihrer Tür; dann wird der nächste Platz genommen.
     *
     * @return wie viele Bäume gepflanzt wurden (−1: nichts zu tun)
     */
    public CompletableFuture<Integer> anlegen(Stadt s) {
        World w = staedte.welt();
        if (w == null || s.obstgarten().angelegt() || !s.gebaut() || !imBau.add(s.besitzer())) {
            return CompletableFuture.completedFuture(-1);
        }
        StadtLayout l = staedte.layout(s);
        List<StadtLayout.Punkt> plaetze = l.obstwiese();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Set<Long> chunks = new HashSet<>();
        for (StadtLayout.Punkt p : plaetze) {
            for (int dx = -Obstplan.RADIUS; dx <= Obstplan.RADIUS; dx += 2 * Obstplan.RADIUS) {
                for (int dz = -Obstplan.RADIUS; dz <= Obstplan.RADIUS; dz += 2 * Obstplan.RADIUS) {
                    chunks.add(Chunk.getChunkKey((mx + p.x() + dx) >> 4, (mz + p.z() + dz) >> 4));
                }
            }
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(w.getChunkAtAsync((int) k, (int) (k >> 32), true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenApplyAsync(v -> {
            List<Chunk> geladen = laden.stream().map(CompletableFuture::join).toList();
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                Sorte sorte = Sorte.heimat(l.seed());
                LocalDate heute = spieltag.get();
                List<int[]> bauten = belegt.apply(s);
                int n = 0;
                for (StadtLayout.Punkt p : plaetze) {
                    if (n >= StadtLayout.OBSTBAEUME) break;
                    if (bauten.stream().anyMatch(f -> ueberlappt(p, f))) continue;
                    int x = mx + p.x();
                    int z = mz + p.z();
                    int y = l.hoehe(p.x(), p.z()) + 1;
                    Obstgarten.Baum b = Obstgarten.Baum.ausgewachsen(x, y, z, sorte, heute);
                    if (!platzFrei(w, b, false) || naechsterBaum(s, x, z) < ABSTAND || !s.obstgarten().pflanzen(b)) continue;
                    setzen(w, b, -1, b.stufe());
                    zeigen(s, b, heute);
                    n++;
                }
                s.obstgarten().angelegt(true);
                staedte.speichern();
                staedte.weltSichern();
                if (n < StadtLayout.OBSTBAEUME) {
                    plugin.getLogger().info(T.t("Stadt {0}: Auf der Obstwiese war nicht für alle Obstbäume Platz, gepflanzt: {1}.", s.name(), n));
                }
                return n;
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
                imBau.remove(s.besitzer());
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /** Liegt die Krone eines Baums an {@code p} (mit einem Block Luft) auf der Fläche {@code f}? */
    static boolean ueberlappt(StadtLayout.Punkt p, int[] f) {
        int r = Obstplan.RADIUS + 1;
        return p.x() + r >= f[0] && p.x() - r <= f[2] && p.z() + r >= f[1] && p.z() - r <= f[3];
    }

    /** Bei der Ankunft der Gründer:in: Städte von vor 1.1 bekommen jetzt ihre Obstwiese. */
    public void nachAnkunft(Player p, Stadt s) {
        if (s.obstgarten().angelegt() || !s.besitzer().equals(p.getUniqueId())) return;
        Sorte sorte = heimat(s);
        anlegen(s).thenAccept(n -> {
            if (n > 0 && p.isOnline()) {
                p.sendMessage(Component.text(T.t("✿ Neu in {0}: eine kleine Obstwiese voller {1}! Ein Rechtsklick auf einen Baum pflückt eine Frucht.",
                        s.name(), sorte.mehrzahl()), AKZENT));
            }
        });
    }

    // ---- Bäume in der Welt --------------------------------------------------------------------------

    /** Die Obstbäume einer Stadt in ihrer jetzigen Größe (für den Wiederaufbau). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        List<Wiederaufbau.Bau> out = new ArrayList<>();
        for (Obstgarten.Baum b : s.obstgarten().alle()) {
            List<Wiederaufbau.Stelle> baum = new ArrayList<>();
            plan(b, b.stufe()).forEach((p, block) ->
                    baum.add(new Wiederaufbau.Stelle(b.x() + p.x(), b.y() + p.y(), b.z() + p.z(), Wiederaufbau.material(block))));
            out.addAll(Wiederaufbau.baum(T.t("Obstbäume"), baum, fehlt -> setzen(staedte.welt(), b, -1, b.stufe())));
        }
        return out;
    }

    private BlockData daten(String block) {
        return daten.computeIfAbsent(block, Bukkit::createBlockData);
    }

    /** {@link Obstplan#bloecke} mit Zwischenspeicher (nur im Hauptthread). */
    private Map<Obstplan.Pos, String> plan(Obstgarten.Baum b, int stufe) {
        if (stufe < 0) return Map.of();
        return plaene.computeIfAbsent(b.sorte() + "/" + stufe + "/" + b.variante(), k -> Obstplan.bloecke(b.sorte(), stufe, b.variante()));
    }

    /** {@link Obstplan#fruchtplaetze} mit Zwischenspeicher (nur im Hauptthread). */
    private List<Obstplan.Platz> fruchtplaetze(Obstgarten.Baum b) {
        return plaetze.computeIfAbsent(b.sorte() + "/" + b.variante(), k -> Obstplan.fruchtplaetze(b.sorte(), b.variante()));
    }

    /**
     * Setzt Stufe {@code neu} an die Stelle von Stufe {@code alt} (alt &lt; 0: nichts da). Ersetzt wird
     * nur Luft, Gras, Blumen, Schnee, Laub und was vom Baum selbst stammt; was Spieler gebaut haben,
     * bleibt stehen. Nur im Hauptthread und mit geladenen Chunks.
     */
    void setzen(World w, Obstgarten.Baum b, int alt, int neu) {
        Map<Obstplan.Pos, String> vorher = plan(b, alt);
        Map<Obstplan.Pos, String> nachher = plan(b, neu);
        for (Map.Entry<Obstplan.Pos, String> e : vorher.entrySet()) {
            if (nachher.containsKey(e.getKey())) continue;
            Block bl = block(w, b, e.getKey());
            if (bl.getType() == daten(e.getValue()).getMaterial()) bl.setType(Material.AIR, false);
        }
        for (Map.Entry<Obstplan.Pos, String> e : nachher.entrySet()) {
            Block bl = block(w, b, e.getKey());
            String war = vorher.get(e.getKey());
            boolean eigen = war != null && bl.getType() == daten(war).getMaterial();
            if (eigen || ersetzbar(bl)) bl.setBlockData(daten(e.getValue()), false);
        }
    }

    private static Block block(World w, Obstgarten.Baum b, Obstplan.Pos p) {
        return w.getBlockAt(b.x() + p.x(), b.y() + p.y(), b.z() + p.z());
    }

    private static boolean ersetzbar(Block b) {
        Material m = b.getType();
        if (b.isLiquid()) return false;
        return m.isAir() || Tag.LEAVES.isTagged(m) || (b.isReplaceable() && !Tag.LOGS.isTagged(m));
    }

    /** Frei heißt: nur Luft, Gras, Blumen oder Schnee, wo der ausgewachsene Baum stehen wird, und Erde darunter. */
    private boolean platzFrei(World w, Obstgarten.Baum b, boolean laubErlaubt) {
        if (!BODEN.contains(w.getBlockAt(b.x(), b.y() - 1, b.z()).getType())) return false;
        for (Obstplan.Pos p : plan(b, Obstplan.OBSTBAUM).keySet()) {
            Block bl = block(w, b, p);
            Material m = bl.getType();
            if (bl.isLiquid()) return false;
            if (m.isAir() || (laubErlaubt && Tag.LEAVES.isTagged(m))) continue;
            if (!bl.isReplaceable() || Tag.LOGS.isTagged(m)) return false;
        }
        return true;
    }

    /** Abstand zum nächsten Obstbaum der Stadt (waagrecht). */
    private static double naechsterBaum(Stadt s, int x, int z) {
        double best = Double.MAX_VALUE;
        for (Obstgarten.Baum b : s.obstgarten().alle()) best = Math.min(best, Math.hypot(b.x() - x, b.z() - z));
        return best;
    }

    private boolean geladen(Obstgarten.Baum b) {
        int r = Obstplan.RADIUS;
        return welt.isChunkLoaded((b.x() - r) >> 4, (b.z() - r) >> 4) && welt.isChunkLoaded((b.x() + r) >> 4, (b.z() - r) >> 4)
                && welt.isChunkLoaded((b.x() - r) >> 4, (b.z() + r) >> 4) && welt.isChunkLoaded((b.x() + r) >> 4, (b.z() + r) >> 4);
    }

    /** Der Baum, zu dem dieser Block gehört (Stamm, Laub oder Setzling). */
    public Optional<Treffer> baumAn(Block bl) {
        if (!staedte.istStadtwelt(bl.getWorld())) return Optional.empty();
        Optional<Stadt> s = staedte.stadtBei(bl.getLocation());
        if (s.isEmpty()) return Optional.empty();
        for (Obstgarten.Baum b : s.get().obstgarten().alle()) {
            int dx = bl.getX() - b.x();
            int dy = bl.getY() - b.y();
            int dz = bl.getZ() - b.z();
            if (Math.abs(dx) > Obstplan.RADIUS || Math.abs(dz) > Obstplan.RADIUS || dy < 0 || dy > Obstplan.HOEHE) continue;
            String soll = plan(b, b.stufe()).get(new Obstplan.Pos(dx, dy, dz));
            if (soll != null && bl.getType() == daten(soll).getMaterial()) return Optional.of(new Treffer(s.get(), b));
        }
        return Optional.empty();
    }

    // ---- Wachsen und Früchte ------------------------------------------------------------------------

    /** Alle paar Sekunden: Bäume wachsen lassen und Früchte zeigen, wo die Chunks geladen sind. */
    @Override
    public void run() {
        if (welt == null) return;
        LocalDate heute = spieltag.get();
        for (Stadt s : staedte.alle()) {
            for (Obstgarten.Baum b : s.obstgarten().alle()) {
                if (!welt.isChunkLoaded(b.x() >> 4, b.z() >> 4)) continue;
                int soll = b.soll(heute);
                if (soll > b.stufe() && geladen(b)) b = wachsen(s, b, soll, heute);
                zeigen(s, b, heute);
            }
        }
        if (ungespeichert) {
            ungespeichert = false;
            staedte.speichern();
        }
    }

    private Obstgarten.Baum wachsen(Stadt s, Obstgarten.Baum b, int soll, LocalDate heute) {
        setzen(welt, b, b.stufe(), soll);
        Obstgarten.Baum neu = b.gewachsen(soll, heute);
        s.obstgarten().aendern(b.x(), b.y(), b.z(), x -> neu);
        ungespeichert = true;
        Location mitte = new Location(welt, b.x() + 0.5, b.y() + 1.5, b.z() + 0.5);
        welt.spawnParticle(Particle.HAPPY_VILLAGER, mitte, 12 + 6 * soll, 0.8, 0.9, 0.8, 0);
        welt.playSound(mitte, Sound.BLOCK_AZALEA_LEAVES_PLACE, 0.8f, 1.1f);
        return neu;
    }

    private String schluessel(Stadt s, Obstgarten.Baum b, int i) {
        return s.besitzer() + "/" + b.x() + "/" + b.y() + "/" + b.z() + "/" + i;
    }

    /** Hängt reife Früchte auf und nimmt gepflückte ab (nur wo die Chunks samt Wesen geladen sind). */
    private void zeigen(Stadt s, Obstgarten.Baum b, LocalDate heute) {
        if (welt == null) return;
        List<Obstplan.Platz> plaetze = b.traegt() ? fruchtplaetze(b) : List.of();
        for (int i = 0; i < Obstplan.FRUECHTE; i++) {
            String k = schluessel(s, b, i);
            Frucht d = fruechte.get(k);
            boolean soll = i < plaetze.size() && b.reif(i, heute);
            if (d != null && (!soll || !d.gueltig())) {
                d.entfernen();
                fruechte.remove(k);
                d = null;
            }
            if (!soll || d != null) continue;
            Obstplan.Platz pl = plaetze.get(i);
            Location ort = new Location(welt, b.x() + pl.x(), b.y() + pl.y(), b.z() + pl.z());
            int cx = ort.getBlockX() >> 4;
            int cz = ort.getBlockZ() >> 4;
            if (!welt.isChunkLoaded(cx, cz) || !welt.getChunkAt(cx, cz).isEntitiesLoaded()) continue;
            float drehung = (float) Math.toRadians(Math.floorMod(b.variante() + i * 97L, 360L));
            ItemStack frucht = items.create(b.sorte().id(), 1);
            ItemDisplay bild = welt.spawn(ort, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.setItemStack(frucht);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                e.setBillboard(Display.Billboard.FIXED);
                e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(drehung, 0, 1, 0),
                        new Vector3f(1f, 1f, 1f), new AxisAngle4f()));
                e.setViewRange(0.6f);
                e.getPersistentDataContainer().set(key, PersistentDataType.STRING, k);
            });
            // die Klickfläche umschließt die Frucht samt Stiel (Bedrock kennt sie nicht: dort zählt das Laub)
            Interaction klick = welt.spawn(ort.clone().subtract(0, KLICK / 2, 0), Interaction.class, e -> {
                e.setPersistent(false);
                e.setInteractionWidth((float) KLICK);
                e.setInteractionHeight((float) (KLICK + 0.1));
                e.setResponsive(true);
                e.getPersistentDataContainer().set(key, PersistentDataType.STRING, k);
            });
            fruechte.put(k, new Frucht(bild, klick));
        }
    }

    /** Nimmt alle Früchte eines Baums ab (gefällt, ausgegraben). */
    private void verstecken(Stadt s, Obstgarten.Baum b) {
        for (int i = 0; i < Obstplan.FRUECHTE; i++) {
            Frucht d = fruechte.remove(schluessel(s, b, i));
            if (d != null) d.entfernen();
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        if (welt == null || !e.getWorld().equals(welt)) return;
        for (Entity x : e.getEntities()) {
            if (istFrucht(x)) x.remove(); // nur zur Sicherheit, die Früchte sind nicht dauerhaft
        }
        Chunk c = e.getChunk();
        Optional<Stadt> s = staedte.stadtBei(new Location(welt, (c.getX() << 4) + 8, 64, (c.getZ() << 4) + 8));
        if (s.isEmpty()) return;
        LocalDate heute = spieltag.get();
        int x1 = (c.getX() << 4) - Obstplan.RADIUS;
        int z1 = (c.getZ() << 4) - Obstplan.RADIUS;
        for (Obstgarten.Baum b : s.get().obstgarten().alle()) {
            if (b.x() >= x1 && b.x() < x1 + 16 + 2 * Obstplan.RADIUS && b.z() >= z1 && b.z() < z1 + 16 + 2 * Obstplan.RADIUS) {
                zeigen(s.get(), b, heute);
            }
        }
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent e) {
        if (welt == null || !e.getWorld().equals(welt)) return;
        Chunk c = e.getChunk();
        Iterator<Map.Entry<String, Frucht>> it = fruechte.entrySet().iterator();
        while (it.hasNext()) {
            Frucht d = it.next().getValue();
            Location l = d.bild().getLocation();
            if (!d.gueltig() || (l.getBlockX() >> 4 == c.getX() && l.getBlockZ() >> 4 == c.getZ())) {
                d.entfernen();
                it.remove();
            }
        }
    }

    // ---- Pflücken -----------------------------------------------------------------------------------

    /** Die Frucht hinter einer Klickfläche: Stadt, Baum und welche Frucht. */
    private Optional<Map.Entry<Treffer, Integer>> frucht(Entity e) {
        if (!(e instanceof Interaction)) return Optional.empty();
        String k = e.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (k == null) return Optional.empty();
        String[] t = k.split("/");
        if (t.length != 5) return Optional.empty();
        try {
            Optional<Stadt> s = staedte.stadt(UUID.fromString(t[0]));
            if (s.isEmpty()) return Optional.empty();
            Optional<Obstgarten.Baum> b = s.get().obstgarten().baum(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3]));
            return b.map(x -> Map.entry(new Treffer(s.get(), x), Integer.parseInt(t[4])));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Wer eine Frucht anklickt, pflückt genau die. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFrucht(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction) || !istFrucht(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Optional<Map.Entry<Treffer, Integer>> f = frucht(e.getRightClicked());
        if (f.isEmpty()) {
            e.getRightClicked().remove();
            return;
        }
        pfluecken(e.getPlayer(), f.get().getKey(), f.get().getValue(), null);
    }

    /** Auch ein Linksklick pflückt (das fühlt sich bei einer Frucht ganz natürlich an). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFruchtSchlag(PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof Interaction) || !istFrucht(e.getAttacked())) return;
        e.setCancelled(true);
        frucht(e.getAttacked()).ifPresent(f -> pfluecken(e.getPlayer(), f.getKey(), f.getValue(), null));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKlick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block bl = e.getClickedBlock();
        if (!staedte.istStadtwelt(bl.getWorld())) return;
        Player p = e.getPlayer();
        Optional<Treffer> t = baumAn(bl);
        if (t.isPresent()) {
            ItemStack hand = e.getItem();
            // Schleichen mit einem Block in der Hand: Da möchte jemand bauen
            if (p.isSneaking() && hand != null && hand.getType().isBlock() && !hand.getType().isAir()) return;
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND) return;
            if (hand != null && hand.getType() == Material.BONE_MEAL) {
                p.sendActionBar(Component.text(T.t("Obstbäume wachsen mit der Zeit, ganz ohne Knochenmehl."), SANFT));
                return;
            }
            pfluecken(p, t.get(), -1, bl);
            return;
        }
        if (e.getHand() != EquipmentSlot.HAND || e.getBlockFace() != BlockFace.UP) return;
        Optional<Sorte> sorte = items.id(e.getItem()).flatMap(Sorte::von);
        if (sorte.isEmpty()) return;
        e.setCancelled(true);
        pflanzen(p, bl, sorte.get(), e.getItem());
    }

    /**
     * Pflückt eine Frucht: {@code nr} genau diese (angeklickt), sonst (−1) die reife Frucht, die dem
     * angeklickten Block am nächsten hängt.
     */
    private void pfluecken(Player p, Treffer t, int nr, Block geklickt) {
        LocalDate heute = spieltag.get();
        Stadt s = t.stadt();
        Obstgarten.Baum b = t.baum();
        Sorte sorte = b.sorte();
        if (!b.traegt()) {
            int tage = b.tageBisFrucht(heute);
            String text = tage <= 1 ? T.t("Ein junger {0}. Morgen trägt er die ersten {1}.", sorte.baum(), sorte.mehrzahl())
                    : T.t("Ein junger {0}. In {1} Tagen trägt er die ersten {2}.", sorte.baum(), tage, sorte.mehrzahl());
            p.sendActionBar(Component.text(text, SANFT));
            return;
        }
        int frucht = nr >= 0 ? (b.reif(nr, heute) ? nr : -1) : naechsteFrucht(b, heute, geklickt);
        if (frucht < 0) {
            int tage = b.tageBisFrucht(heute);
            String text = tage <= 1 ? T.t("Gerade hängen keine {0} dran. Morgen wieder!", sorte.mehrzahl())
                    : T.t("Gerade hängen keine {0} dran. In {1} Tagen wieder!", sorte.mehrzahl(), tage);
            p.sendActionBar(Component.text(text, SANFT));
            return;
        }
        boolean darf = s.darfBauen(p.getUniqueId()) || staedte.baumodus(p);
        if (!darf) {
            Map<UUID, LocalDate> war = andenken.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
            if (heute.equals(war.get(s.besitzer()))) {
                p.sendActionBar(Component.text(T.t("Mehr pflücken dürfen hier {0} und Freunde.", s.besitzerName()), SANFT));
                return;
            }
            war.put(s.besitzer(), heute);
        }
        s.obstgarten().aendern(b.x(), b.y(), b.z(), x -> x.gepflueckt(frucht, heute));
        // die Ernte der Stadt zählt, was Gründer:in und Freunde pflücken (Andenken von Gästen nicht)
        if (darf) s.obstgarten().geerntet(1);
        ungespeichert = true;
        Obstplan.Platz pl = fruchtplaetze(b).get(frucht);
        Location ort = new Location(welt, b.x() + pl.x(), b.y() + pl.y(), b.z() + pl.z());
        Frucht d = fruechte.remove(schluessel(s, b, frucht));
        if (d != null) d.entfernen();
        ItemStack st = items.create(sorte.id(), 1);
        ort.getWorld().spawnParticle(Particle.ITEM, ort, 8, 0.12, 0.12, 0.12, 0.04, st);
        ort.getWorld().playSound(ort, Sound.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, 0.9f, 1.15f);
        ort.getWorld().playSound(ort, Sound.BLOCK_AZALEA_LEAVES_HIT, 0.6f, 1.0f);
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        int noch = s.obstgarten().baum(b.x(), b.y(), b.z()).map(x -> x.reife(heute)).orElse(0);
        String name = items.catalog().item(sorte.id()).map(dev.pfotenhain.item.ItemDef::mitArtikel).orElse(sorte.id());
        String text = !darf ? T.t("{0} als Andenken an {1}!", gross(name), s.name())
                : noch == 0 ? T.t("{0}! Mehr hängt gerade nicht am Baum.", gross(name))
                : T.t("{0}! Noch {1} am Baum.", gross(name), noch);
        p.sendActionBar(Component.text(text, AKZENT));
    }

    private static String gross(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Die reife Frucht, die dem angeklickten Block am nächsten hängt (oder −1). */
    private int naechsteFrucht(Obstgarten.Baum b, LocalDate heute, Block geklickt) {
        List<Obstplan.Platz> plaetze = fruchtplaetze(b);
        int best = -1;
        double weit = Double.MAX_VALUE;
        for (int i = 0; i < plaetze.size(); i++) {
            if (!b.reif(i, heute)) continue;
            Obstplan.Platz pl = plaetze.get(i);
            double d = Math.pow(b.x() + pl.x() - geklickt.getX() - 0.5, 2) + Math.pow(b.y() + pl.y() - geklickt.getY() - 0.5, 2)
                    + Math.pow(b.z() + pl.z() - geklickt.getZ() - 0.5, 2);
            if (d < weit) {
                weit = d;
                best = i;
            }
        }
        return best;
    }

    // ---- Pflanzen -----------------------------------------------------------------------------------

    private void pflanzen(Player p, Block boden, Sorte sorte, ItemStack hand) {
        Block ziel = boden.getRelative(BlockFace.UP);
        Optional<Stadt> st = staedte.stadtBei(ziel.getLocation());
        if (st.isEmpty()) return;
        Stadt s = st.get();
        if (staedte.imInnenraum(ziel.getLocation())) {
            fehler(p, T.t("Obstbäume brauchen Sonne. Pflanz sie draußen!"));
            return;
        }
        if (!staedte.darfBauen(p, ziel.getLocation())) {
            fehler(p, staedte.aufGrundstueck(ziel.getLocation()) ? T.t("Das ist das Grundstück eines Nachbarn. Hier bleibt alles, wie es ist.")
                    : T.t("Pflanzen dürfen hier {0} und Freunde.", s.besitzerName()));
            return;
        }
        if (!BODEN.contains(boden.getType())) {
            fehler(p, T.t("Obstbäume wachsen auf Wiese und Erde."));
            return;
        }
        if (s.obstgarten().anzahl() >= Obstgarten.HOECHSTENS) {
            fehler(p, T.t("In eine Stadt passen höchstens {0} Obstbäume.", Obstgarten.HOECHSTENS));
            return;
        }
        if (naechsterBaum(s, ziel.getX(), ziel.getZ()) < ABSTAND) {
            fehler(p, T.t("Zu nah am nächsten Obstbaum. Lass ihm etwas mehr Platz."));
            return;
        }
        for (int dx = -Obstplan.RADIUS; dx <= Obstplan.RADIUS; dx += 2 * Obstplan.RADIUS) {
            for (int dz = -Obstplan.RADIUS; dz <= Obstplan.RADIUS; dz += 2 * Obstplan.RADIUS) {
                Location ecke = ziel.getLocation().add(dx, 2, dz);
                if (staedte.aufGrundstueck(ecke) || !staedte.darfBauen(p, ecke)) {
                    fehler(p, T.t("Die Krone würde zu weit hinüberwachsen. Pflanz den Baum etwas weiter weg."));
                    return;
                }
            }
        }
        LocalDate heute = spieltag.get();
        Obstgarten.Baum b = Obstgarten.Baum.setzling(ziel.getX(), ziel.getY(), ziel.getZ(), sorte, heute);
        if (!platzFrei(ziel.getWorld(), b, false)) {
            fehler(p, T.t("Hier ist zu wenig Platz. Ein Obstbaum braucht ringsum zwei Blöcke Luft."));
            return;
        }
        if (!s.obstgarten().pflanzen(b)) return;
        setzen(ziel.getWorld(), b, -1, 0);
        ungespeichert = true;
        if (p.getGameMode() != GameMode.CREATIVE) hand.setAmount(hand.getAmount() - 1);
        Location mitte = ziel.getLocation().add(0.5, 0.3, 0.5);
        ziel.getWorld().playSound(mitte, Sound.ITEM_CROP_PLANT, 1f, 0.9f);
        ziel.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mitte, 8, 0.3, 0.2, 0.3, 0);
        klang.accept(p, "ui.bestaetigen");
        p.sendActionBar(Component.text(T.t("Gepflanzt! In {0} Tagen trägt dein {1} die ersten Früchte.",
                Obstplan.tageBisObst(heute, heute), sorte.baum()), AKZENT));
    }

    private void fehler(Player p, String text) {
        p.sendActionBar(Component.text(text, FEHLER));
    }

    // ---- Abbauen, Wachsen, Düngen ---------------------------------------------------------------------

    /**
     * Ein Setzling lässt sich wieder ausgraben (die Frucht kommt zurück). Laub und Stamm schützt der
     * Stadtschutz; geht doch einmal der Fuß des Stamms ab (freies Bauen, Baumodus), ist es kein
     * Obstbaum mehr. Ein einzelnes Blatt dagegen fehlt einfach.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAbbauen(BlockBreakEvent e) {
        Optional<Treffer> t = baumAn(e.getBlock());
        if (t.isEmpty()) return;
        Stadt s = t.get().stadt();
        Obstgarten.Baum b = t.get().baum();
        if (!b.bei(e.getBlock().getX(), e.getBlock().getY(), e.getBlock().getZ())) return;
        LocalDate heute = spieltag.get();
        int reif = b.reife(heute);
        s.obstgarten().entfernen(b.x(), b.y(), b.z());
        verstecken(s, b);
        ungespeichert = true;
        Location ort = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
        if (b.stufe() == 0) {
            e.setDropItems(false);
            ort.getWorld().dropItemNaturally(ort, items.create(b.sorte().id(), 1));
            e.getPlayer().sendActionBar(Component.text(T.t("Ausgegraben. Die Frucht kannst du woanders pflanzen."), SANFT));
        } else if (reif > 0) {
            ort.getWorld().dropItemNaturally(ort, items.create(b.sorte().id(), reif));
        }
    }

    /** Stamm und Laub des Baums, so wie sie gerade in der Welt stehen (zum Fällen mit der Axt). */
    public List<Block> bloecke(Treffer t) {
        Obstgarten.Baum b = t.baum();
        List<Block> da = new ArrayList<>();
        if (welt == null) return da;
        for (Map.Entry<Obstplan.Pos, String> e : plan(b, b.stufe()).entrySet()) {
            Block bl = block(welt, b, e.getKey());
            if (bl.getType() == daten(e.getValue()).getMaterial()) da.add(bl);
        }
        return da;
    }

    /** Für das Fällen mit der Axt: den Obstbaum austragen; zurück kommt, wie viele Früchte reif waren. */
    public int faellen(Treffer t) {
        Stadt s = t.stadt();
        Obstgarten.Baum b = t.baum();
        int reif = b.reife(spieltag.get());
        s.obstgarten().entfernen(b.x(), b.y(), b.z());
        verstecken(s, b);
        ungespeichert = true;
        return reif;
    }


    @EventHandler(ignoreCancelled = true)
    public void onWachsen(StructureGrowEvent e) {
        if (staedte.istStadtwelt(e.getWorld()) && baumAn(e.getLocation().getBlock()).isPresent()) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDuengen(BlockFertilizeEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld()) || baumAn(e.getBlock()).isEmpty()) return;
        e.setCancelled(true);
        if (e.getPlayer() != null) {
            e.getPlayer().sendActionBar(Component.text(T.t("Obstbäume wachsen mit der Zeit, ganz ohne Knochenmehl."), SANFT));
        }
    }
}
