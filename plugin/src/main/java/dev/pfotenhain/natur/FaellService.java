package dev.pfotenhain.natur;

import com.destroystokyo.paper.ParticleBuilder;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.obst.ObstService;
import dev.pfotenhain.obst.Obstgarten;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Baumfaeller;
import dev.pfotenhain.stadt.Baumfaeller.Pos;
import dev.pfotenhain.stadt.Gesetzt;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bäume fällen mit der Axt. Sonst bleibt die Landschaft einer Stadt, wie sie ist; einen Baum dürfen
 * Besitzer und Freunde aber mit der Axt fällen. Er kippt vom Spieler weg (oder daneben, wo Platz ist),
 * schlägt auf, die Krone stiebt, und Holz, Setzlinge und Stöcke bleiben liegen. Der Stumpf bleibt
 * stehen und lässt sich danach abbauen wie alles Selbstgesetzte.
 *
 * <p>Java-Spieler sehen den Fall als Block- und Item-Anzeigen ({@link Baumsturz}); Laub, dessen Farbe
 * vom Biom kommt, zeigt das Ressourcenpaket in der Farbe der Jahreszeit. Bedrock-Spieler (Geyser zeigt
 * keine Anzeigen) sehen Blätter und Splitter stieben. Ein Obstbaum fällt erst nach einem zweiten
 * Schlag; seine reifen Früchte und eine Frucht zum Neupflanzen bleiben liegen.
 */
public final class FaellService implements Listener, Runnable {

    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    /** Laub, dessen Farbe vom Biom kommt: Block-Anzeigen zeigen es immer im Standard-Grün. */
    static final Set<Material> GEFAERBT = EnumSet.of(Material.OAK_LEAVES, Material.JUNGLE_LEAVES,
            Material.ACACIA_LEAVES, Material.DARK_OAK_LEAVES, Material.MANGROVE_LEAVES);
    /** Die Item-Modelle dazu im Ressourcenpaket (tools/pack/build.py, laub_modelle). */
    public static final String LAUB_MODELL = "pfotenhain:laub/";
    public static final String PAKET_PFAD = "assets/pfotenhain/items/laub/oak.json";
    /** Laubfarben, die nicht vom Biom abhängen (wie im Spiel). */
    private static final int BIRKE = 0x80A755;
    private static final int FICHTE = 0x619961;
    static final int STANDARD = 0x48B518;
    /** Höchstens so viele Anzeigen je Baum. */
    private static final int TEILE = 400;
    /** So weit sieht man einen Baum fallen. */
    private static final double SICHT = 64;
    /** Der Aufprall: Tick, an dem der letzte Schritt beim Client angekommen ist. */
    static final int AUFPRALL = (Baumsturz.SCHRITTE + 1) * Baumsturz.SCHRITT;
    /** So lange liegt der Baum, bevor Holz und Setzlinge bereitliegen. */
    static final int LIEGEN = 30;
    /** Ein Obstbaum fällt erst, wenn der zweite Schlag so bald nach dem ersten kommt. */
    private static final long NACHFRAGE_MS = 10_000;
    /** So weit um das getroffene Holz werden Bäume aus dem Stadtplan gesucht. */
    private static final int UMKREIS = 16;
    /** Höchstens so viele Stellen, an denen Splitter stieben. */
    private static final int FUNKEN = 48;
    private static final Pattern FARBE = Pattern.compile("\"foliage_color\"\\s*:\\s*(?:\"#([0-9a-fA-F]{6})\"|(-?\\d+))");

    private final Plugin plugin;
    private final StadtService staedte;
    private final Gesetzt gesetzt;
    private final ObstService obst;
    private final ItemFactory items;
    private final Predicate<Block> gruendungsbaum;
    private final Predicate<Player> mitPaket;
    private final Predicate<Player> bedrock;
    private final boolean laubImPaket;
    private final Map<String, Integer> laubfarben = new HashMap<>();
    private final Map<String, ItemStack> laubBilder = new HashMap<>();
    private final List<Sturz> stuerze = new ArrayList<>();
    private final Map<UUID, Nachfrage> nachfrage = new HashMap<>();
    private final Random zufall = new Random();

    /**
     * @param gruendungsbaum Blöcke des Gründungsbaums (der bleibt immer stehen)
     * @param mitPaket       Java-Spieler, die das Ressourcenpaket geladen haben
     * @param bedrock        Bedrock-Spieler (sehen keine Anzeigen)
     * @param laubImPaket    ob das Paket die Laub-Modelle schon hat (sonst Laub im Standard-Grün)
     */
    public FaellService(Plugin plugin, StadtService staedte, Gesetzt gesetzt, ObstService obst, ItemFactory items,
                        Predicate<Block> gruendungsbaum, Predicate<Player> mitPaket, Predicate<Player> bedrock,
                        boolean laubImPaket) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.gesetzt = gesetzt;
        this.obst = obst;
        this.items = items;
        this.gruendungsbaum = gruendungsbaum;
        this.mitPaket = mitPaket;
        this.bedrock = bedrock;
        this.laubImPaket = laubImPaket;
    }

    private record Nachfrage(int x, int y, int z, long bis) {
    }

    /** Ein Baum, der fallen kann: Holz (samt Stumpf), Laub ohne Halt, der Stumpf, und ob ihn ein Spieler gezogen hat. */
    private record Baum(Set<Pos> holz, Set<Pos> laub, Set<Pos> stumpf, boolean gesetzt) {
    }

    /** Ein Block des fallenden Baums: seine Anzeigen (keine, wenn er verdeckt ist), wo er landet, ob er dabei verschwindet. */
    private record Teil(List<Display> bilder, boolean weg, Location ende, BlockData daten) {
    }

    private static final class Sturz {
        final UUID spieler;
        final World welt;
        final double px;
        final double py;
        final double pz;
        final double laenge;
        final Baumsturz.Fall fall;
        final List<Teil> teile;
        final List<ItemStack> beute;
        final int farbe;
        final BlockData holz;
        int tick;

        Sturz(UUID spieler, World welt, double px, double py, double pz, double laenge, Baumsturz.Fall fall,
              List<Teil> teile, List<ItemStack> beute, int farbe, BlockData holz) {
            this.spieler = spieler;
            this.welt = welt;
            this.px = px;
            this.py = py;
            this.pz = pz;
            this.laenge = laenge;
            this.fall = fall;
            this.teile = teile;
            this.beute = beute;
            this.farbe = farbe;
            this.holz = holz;
        }

        Location ort(double weit, double hoch) {
            double[] d = Baumsturz.vorn(fall.yaw());
            return new Location(welt, px + weit * d[0], py + hoch, pz + weit * d[1]);
        }
    }

    // ---- Die Axt -------------------------------------------------------------------------------------

    /**
     * Vor dem Stadtschutz: Trifft die Axt den Stamm eines Baums, den der Spieler fällen darf, fällt der
     * ganze Baum. Sonst (gebautes Holz, fremde Stadt, Gründungsbaum) gelten die gewöhnlichen Regeln.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAxt(BlockBreakEvent e) {
        Block b = e.getBlock();
        Player p = e.getPlayer();
        if (!Tag.LOGS.isTagged(b.getType()) || !staedte.istStadtwelt(b.getWorld())) return;
        if (!Tag.ITEMS_AXES.isTagged(p.getInventory().getItemInMainHand().getType())) return;
        if (staedte.baumodus(p) || staedte.imInnenraum(b.getLocation()) || !staedte.darfBauen(p, b.getLocation())) return;
        if (gruendungsbaum.test(b)) return;
        Optional<ObstService.Treffer> obstbaum = obst.baumAn(b);
        if (obstbaum.isPresent()) {
            e.setCancelled(true);
            obstbaum(p, b, obstbaum.get());
            return;
        }
        Baum baum = planen(b);
        if (baum == null) return;
        Pos f = baum.stumpf().iterator().next();
        if (!staedte.darfBauen(p, new Location(b.getWorld(), f.x(), f.y(), f.z()))) return;
        e.setCancelled(true);
        Map<Pos, BlockData> daten = daten(b.getWorld(), baum);
        umlegen(p, b.getWorld(), baum, daten, beute(daten), T.t("Baum fällt!"));
    }

    private void obstbaum(Player p, Block b, ObstService.Treffer t) {
        Obstgarten.Baum baum = t.baum();
        long jetzt = System.currentTimeMillis();
        nachfrage.values().removeIf(n -> n.bis() < jetzt);
        Nachfrage n = nachfrage.get(p.getUniqueId());
        if (n == null || n.x() != baum.x() || n.y() != baum.y() || n.z() != baum.z()) {
            nachfrage.put(p.getUniqueId(), new Nachfrage(baum.x(), baum.y(), baum.z(), jetzt + NACHFRAGE_MS));
            b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.9f, 0.8f);
            p.sendActionBar(Component.text(T.t("Noch ein Schlag, und der {0} fällt. Eine Frucht zum Neupflanzen bekommst du zurück.",
                    baum.sorte().baum()), SANFT));
            return;
        }
        nachfrage.remove(p.getUniqueId());
        Set<Pos> holz = new LinkedHashSet<>();
        Set<Pos> laub = new LinkedHashSet<>();
        Set<Pos> stumpf = new LinkedHashSet<>();
        for (Block bl : obst.bloecke(t)) {
            Pos q = new Pos(bl.getX(), bl.getY(), bl.getZ());
            if (Tag.LOGS.isTagged(bl.getType())) {
                holz.add(q);
                if (bl.getY() == baum.y()) stumpf.add(q);
            } else if (Tag.LEAVES.isTagged(bl.getType())) {
                laub.add(q);
            }
        }
        int reif = obst.faellen(t);
        Location fuss = new Location(b.getWorld(), baum.x() + 0.5, baum.y() + 0.5, baum.z() + 0.5);
        if (stumpf.isEmpty()) {
            // ohne Stamm am Fuß gibt es nichts zu kippen: die Früchte trotzdem zurück
            if (p.getGameMode() != GameMode.CREATIVE) b.getWorld().dropItemNaturally(fuss, items.create(baum.sorte().id(), reif + 1));
            return;
        }
        Baum fallend = new Baum(holz, laub, stumpf, false);
        Map<Pos, BlockData> daten = daten(b.getWorld(), fallend);
        List<ItemStack> beute = new ArrayList<>();
        holzBeute(daten.values(), beute);
        beute.add(items.create(baum.sorte().id(), reif + 1));
        umlegen(p, b.getWorld(), fallend, daten, beute,
                T.t("Der {0} fällt! Pflanz die Frucht dort, wo er neu wachsen soll.", baum.sorte().baum()));
    }

    // ---- Welcher Baum? -------------------------------------------------------------------------------

    /** Gehört dieses Holz zu einem Baum? Gebautes Holz und kahle Stämme ohne Laub nicht. */
    public boolean istBaum(Block b) {
        return Tag.LOGS.isTagged(b.getType()) && (gruendungsbaum.test(b) || obst.baumAn(b).isPresent() || planen(b) != null);
    }

    /** Der Baum, zu dem dieses Holz gehört, oder null, wenn es kein Baum ist (etwa gebautes Holz). */
    private Baum planen(Block b) {
        World w = b.getWorld();
        Baumfaeller.Sicht sicht = Baumfaeller.sicht(w);
        Pos hier = new Pos(b.getX(), b.getY(), b.getZ());
        boolean selbst = gesetzt.enthaelt(b);
        // nur Holz, das wie das getroffene (nicht) gesetzt ist, und nichts vom Gründungsbaum oder einem Obstbaum
        Map<Pos, Boolean> gesehen = new HashMap<>();
        Predicate<Pos> passt = q -> gesehen.computeIfAbsent(q, k -> {
            Block x = w.getBlockAt(k.x(), k.y(), k.z());
            return gesetzt.enthaelt(x) == selbst && !gruendungsbaum.test(x) && obst.baumAn(x).isEmpty();
        });
        Baumfaeller.Faellung f = null;
        Pos fuss = null;
        Optional<Stadt> stadt = staedte.stadtBei(b.getLocation());
        if (!selbst && stadt.isPresent()) {
            // ein Baum aus dem Stadtplan: Holz gehört zu dem Stamm, der am nächsten steht (wie bei Bruno)
            List<Pos> fuesse = planFuesse(stadt.get(), w, hier, b.getType());
            if (!fuesse.isEmpty()) {
                fuss = naechster(fuesse, hier);
                f = Baumfaeller.baeume(sicht, List.of(fuss), naechsterStamm(fuesse, passt));
                if (!f.holz().contains(hier)) f = null;
            }
        }
        if (f == null) {
            fuss = Baumfaeller.fuss(sicht, hier, passt);
            if (fuss == null) return null;
            f = Baumfaeller.baeume(sicht, List.of(fuss), (ff, q) -> passt.test(q));
        }
        // ein Baum hat Laub, das ohne ihn welken würde; gebautes Holz hat keins
        if (f.leer() || f.laub().isEmpty() || !f.holz().contains(hier)) return null;
        Set<Pos> stumpf = new LinkedHashSet<>();
        for (Pos q : f.holz()) if (q.y() == fuss.y()) stumpf.add(q);
        return new Baum(f.holz(), f.laub(), stumpf, selbst);
    }

    /** Die Füße der Bäume aus dem Stadtplan in der Nähe, die noch stehen (wildes Holz dieser Sorte am Fuß). */
    private List<Pos> planFuesse(Stadt s, World w, Pos hier, Material sorte) {
        StadtLayout l = staedte.layout(s);
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        List<Pos> r = new ArrayList<>();
        for (StadtLayout.Baum b : l.baeume()) {
            int x = mx + b.x();
            int z = mz + b.z();
            if (Math.abs(x - hier.x()) > UMKREIS || Math.abs(z - hier.z()) > UMKREIS) continue;
            int y = l.hoehe(b.x(), b.z()) + 1;
            Block fuss = w.getBlockAt(x, y, z);
            if (fuss.getType() == sorte && !gesetzt.enthaelt(fuss)) r.add(new Pos(x, y, z));
        }
        return r;
    }

    /** Holz gehört zu dem Fuß, der ihm waagrecht am nächsten steht (bei Gleichstand zu beiden). */
    static BiPredicate<Pos, Pos> naechsterStamm(List<Pos> fuesse, Predicate<Pos> passt) {
        return (f, q) -> {
            if (!passt.test(q)) return false;
            long eigen = waagrecht2(f, q);
            for (Pos o : fuesse) if (waagrecht2(o, q) < eigen) return false;
            return true;
        };
    }

    static Pos naechster(List<Pos> fuesse, Pos q) {
        Pos best = null;
        long weit = Long.MAX_VALUE;
        for (Pos f : fuesse) {
            long d = waagrecht2(f, q);
            if (d < weit) {
                weit = d;
                best = f;
            }
        }
        return best;
    }

    private static long waagrecht2(Pos a, Pos b) {
        long dx = a.x() - b.x();
        long dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }

    /** Was über dem Stumpf steht und fällt, wie es gerade aussieht. */
    private static Map<Pos, BlockData> daten(World w, Baum baum) {
        Map<Pos, BlockData> d = new LinkedHashMap<>();
        for (Pos q : baum.holz()) if (!baum.stumpf().contains(q)) d.put(q, w.getBlockAt(q.x(), q.y(), q.z()).getBlockData());
        for (Pos q : baum.laub()) d.put(q, w.getBlockAt(q.x(), q.y(), q.z()).getBlockData());
        return d;
    }

    // ---- Was liegen bleibt ---------------------------------------------------------------------------

    /** Holz, Setzlinge und ein paar Stöcke. */
    private List<ItemStack> beute(Map<Pos, BlockData> daten) {
        List<ItemStack> l = new ArrayList<>();
        holzBeute(daten.values(), l);
        Map<Material, Integer> laub = new EnumMap<>(Material.class);
        for (BlockData d : daten.values()) if (Tag.LEAVES.isTagged(d.getMaterial())) laub.merge(d.getMaterial(), 1, Integer::sum);
        Material blatt = laub.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        Material setzling = blatt == null ? null : setzling(blatt);
        if (setzling != null) {
            int zahl = laub.get(blatt);
            int n = setzling == Material.DARK_OAK_SAPLING ? 4 : 1 + (zahl >= 40 ? 1 : 0) + (zufall.nextInt(3) == 0 ? 1 : 0);
            l.add(new ItemStack(setzling, n));
        }
        l.add(new ItemStack(Material.STICK, 1 + zufall.nextInt(2)));
        return l;
    }

    /** Das Holz in kleinen Stapeln, damit es entlang des Stamms liegt. */
    private static void holzBeute(Collection<BlockData> daten, List<ItemStack> l) {
        Map<Material, Integer> holz = new EnumMap<>(Material.class);
        for (BlockData d : daten) if (Tag.LOGS.isTagged(d.getMaterial())) holz.merge(d.getMaterial(), 1, Integer::sum);
        holz.forEach((m, n) -> {
            for (int rest = n; rest > 0; rest -= 4) l.add(new ItemStack(m, Math.min(4, rest)));
        });
    }

    /** Der Setzling zu einer Laubsorte (Azaleen und Mangroven heißen anders, Pappeln gibt es in drei Farben). */
    static Material setzling(Material laub) {
        if (laub == Material.AZALEA_LEAVES) return Material.AZALEA;
        if (laub == Material.FLOWERING_AZALEA_LEAVES) return Material.FLOWERING_AZALEA;
        if (laub == Material.MANGROVE_LEAVES) return Material.MANGROVE_PROPAGULE;
        if (!laub.name().endsWith("_LEAVES")) return null;
        // ORANGE_POPLAR_LEAVES: erst ORANGE_POPLAR_SAPLING, dann POPLAR_SAPLING
        for (String art = laub.name().substring(0, laub.name().length() - "_LEAVES".length()); ; ) {
            Material m = Material.getMaterial(art + "_SAPLING");
            if (m != null) return m;
            int i = art.indexOf('_');
            if (i < 0) return null;
            art = art.substring(i + 1);
        }
    }

    // ---- Der Fall ------------------------------------------------------------------------------------

    private void umlegen(Player p, World w, Baum baum, Map<Pos, BlockData> daten, List<ItemStack> beute, String meldung) {
        Set<Pos> fallend = daten.keySet();
        // der Stamm: Mitte und Breite am Stumpf, Länge bis zum höchsten Holz
        double cx = 0;
        double cz = 0;
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int fussY = baum.stumpf().iterator().next().y();
        for (Pos q : baum.stumpf()) {
            cx += q.x() + 0.5;
            cz += q.z() + 0.5;
            minX = Math.min(minX, q.x());
            maxX = Math.max(maxX, q.x());
            minZ = Math.min(minZ, q.z());
            maxZ = Math.max(maxZ, q.z());
        }
        cx /= baum.stumpf().size();
        cz /= baum.stumpf().size();
        double py = fussY + 1;
        int oben = fussY;
        for (Pos q : baum.holz()) oben = Math.max(oben, q.y());
        double laenge = Math.max(1, oben + 1 - py);

        // in welche Richtung? Erst der Blick, dann daneben, wo der Baum ganz und frei hinfällt
        Map<Long, Double> hoehen = new HashMap<>();
        List<Baumsturz.Fall> moeglich = new ArrayList<>();
        Map<Float, double[]> drehpunkte = new HashMap<>();
        for (float yaw : Baumsturz.richtungen(p.getYaw())) {
            double[] d = Baumsturz.vorn(yaw);
            double rand = (maxX - minX + 1) / 2.0 * Math.abs(d[0]) + (maxZ - minZ + 1) / 2.0 * Math.abs(d[1]);
            double px = cx + rand * d[0];
            double pz = cz + rand * d[1];
            Baumsturz.Boden boden = s -> bodenhoehe(w, px + s * d[0], pz + s * d[1], py, laenge, fallend, hoehen);
            float winkel = Baumsturz.landewinkel(laenge, boden);
            double absenken = winkel >= 90f - 1e-3f ? Baumsturz.absenken(laenge, boden) : 0;
            moeglich.add(new Baumsturz.Fall(yaw, winkel, absenken, imWeg(w, px, py, pz, yaw, laenge, fallend)));
            drehpunkte.put(yaw, new double[]{px, pz});
        }
        Baumsturz.Fall fall = Baumsturz.waehlen(moeglich);
        double px = drehpunkte.get(fall.yaw())[0];
        double pz = drehpunkte.get(fall.yaw())[1];
        double[] d = Baumsturz.vorn(fall.yaw());
        double[] a = Baumsturz.quer(fall.yaw());

        // wo jeder Block landet; was dann im Boden oder in einer Wand stecken würde, stiebt beim Aufprall
        Set<Pos> sofort = new LinkedHashSet<>();
        Set<Pos> weg = new LinkedHashSet<>();
        Map<Pos, Location> ende = new HashMap<>();
        for (Pos q : fallend) {
            if (q.y() < py) {
                sofort.add(q);
                continue;
            }
            double rx = q.x() + 0.5 - px;
            double ry = q.y() + 0.5 - py;
            double rz = q.z() + 0.5 - pz;
            double[] g = Baumsturz.gekippt(rx * d[0] + rz * d[1], rx * a[0] + rz * a[1], ry, fall.winkel());
            double x = px + g[0] * d[0] + g[1] * a[0];
            double z = pz + g[0] * d[1] + g[1] * a[1];
            double y = py + g[2] - fall.absenken();
            double boden = py + bodenhoehe(w, x, z, py, laenge, fallend, hoehen);
            Pos zelle = new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
            boolean drin = !fallend.contains(zelle) && traegt(w, zelle.x(), zelle.y(), zelle.z());
            if (y < boden + 0.25 || drin) weg.add(q);
            ende.put(q, new Location(w, x, Math.max(y, boden + 0.3), z));
        }
        Set<Pos> anzeigbar = new LinkedHashSet<>(fallend);
        anzeigbar.removeAll(sofort);
        Set<Pos> zeigen = Baumsturz.sichtbar(anzeigbar, weg);
        if (zeigen.size() > TEILE) zeigen = kuerzen(zeigen, daten);

        // wer zusieht: Java mit Paket (Laub in der Farbe der Jahreszeit), Java ohne Paket, Bedrock
        Location mitte = new Location(w, px, py, pz);
        List<Player> paket = new ArrayList<>();
        List<Player> ohne = new ArrayList<>();
        List<Player> andere = new ArrayList<>();
        for (Player pl : w.getPlayers()) {
            if (pl.getLocation().distanceSquared(mitte) > SICHT * SICHT) continue;
            if (bedrock.test(pl)) andere.add(pl);
            else if (mitPaket.test(pl)) paket.add(pl);
            else ohne.add(pl);
        }
        List<Player> alleJava = new ArrayList<>(paket);
        alleJava.addAll(ohne);

        Pos fussPos = baum.stumpf().iterator().next();
        int farbe = laubfarbe(w.getBlockAt(fussPos.x(), fussPos.y(), fussPos.z()));
        Display.Brightness licht = licht(w, px, py, pz, d, oben);

        // jetzt verschwindet der Baum aus der Welt, und an seiner Stelle stehen die Anzeigen
        for (Pos q : fallend) {
            Block bl = w.getBlockAt(q.x(), q.y(), q.z());
            bl.setType(Material.AIR, false);
            Block drauf = bl.getRelative(0, 1, 0);
            if (drauf.getType() == Material.SNOW) drauf.setType(Material.AIR, false);
            if (baum.gesetzt()) gesetzt.vergessen(bl);
        }
        for (Pos q : baum.stumpf()) gesetzt.merken(w.getBlockAt(q.x(), q.y(), q.z()));

        Location ort = new Location(w, px, py, pz, fall.yaw(), 0f);
        List<Teil> teile = new ArrayList<>();
        BlockData stammDaten = w.getBlockAt(fussPos.x(), fussPos.y(), fussPos.z()).getBlockData();
        for (Pos q : anzeigbar) {
            BlockData bd = daten.get(q);
            List<Display> bilder = new ArrayList<>(2);
            if (zeigen.contains(q) && !alleJava.isEmpty()) {
                double dx = q.x() - px;
                double dy = q.y() - py;
                double dz = q.z() - pz;
                boolean farbig = GEFAERBT.contains(bd.getMaterial()) && laubImPaket;
                if (farbig && !paket.isEmpty()) {
                    bilder.add(itemAnzeige(ort, laubBild(bd.getMaterial(), farbe), dx, dy, dz, licht, paket));
                    if (!ohne.isEmpty()) bilder.add(blockAnzeige(ort, bd, dx, dy, dz, licht, ohne));
                } else {
                    bilder.add(blockAnzeige(ort, bd, dx, dy, dz, licht, alleJava));
                }
            }
            teile.add(new Teil(bilder, weg.contains(q), ende.get(q), bd));
        }

        w.playSound(mitte, Sound.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 1f, 0.8f);
        w.playSound(mitte, Sound.ITEM_AXE_STRIP, SoundCategory.BLOCKS, 0.8f, 0.7f);
        // Laub unter dem Drehpunkt verschwindet gleich; wer keine Anzeigen sieht, sieht den Baum zerstieben
        for (Pos q : sofort) funken(w, mitteVon(w, q), daten.get(q), farbe, 6, 0.3, null);
        if (!andere.isEmpty()) {
            for (Pos q : auswahl(new ArrayList<>(anzeigbar), FUNKEN)) funken(w, mitteVon(w, q), daten.get(q), farbe, 4, 0.35, andere);
        }

        if (p.getGameMode() == GameMode.CREATIVE) {
            beute.clear();
        } else {
            int stammZahl = (int) daten.values().stream().filter(bd -> Tag.LOGS.isTagged(bd.getMaterial())).count();
            p.damageItemStack(EquipmentSlot.HAND, Math.max(1, Math.min(4, stammZahl / 4)));
        }
        p.sendActionBar(Component.text(meldung, SANFT));
        stuerze.add(new Sturz(p.getUniqueId(), w, px, py, pz, laenge, fall, teile, beute, farbe, stammDaten));
    }

    /** Bei sehr großen Bäumen: alles Holz, dazu so viel Laub, wie noch passt. */
    private static Set<Pos> kuerzen(Set<Pos> zeigen, Map<Pos, BlockData> daten) {
        Set<Pos> r = new LinkedHashSet<>();
        for (Pos q : zeigen) if (Tag.LOGS.isTagged(daten.get(q).getMaterial())) r.add(q);
        for (Pos q : zeigen) {
            if (r.size() >= TEILE) break;
            r.add(q);
        }
        return r;
    }

    /**
     * Oberkante des Bodens (relativ zu {@code py}) in der Spalte bei {@code (x, z)}: das höchste, worauf
     * ein Stamm liegen bleibt. Laub, Gras und Blumen tragen nicht, der fallende Baum selbst auch nicht.
     */
    private static double bodenhoehe(World w, double x, double z, double py, double laenge, Set<Pos> fallend,
                                     Map<Long, Double> hoehen) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        long k = ((long) bx << 32) ^ (bz & 0xffffffffL);
        Double schon = hoehen.get(k);
        if (schon != null) return schon;
        int unten = (int) py - 6;
        double h = unten - py;
        if (w.isChunkLoaded(bx >> 4, bz >> 4)) {
            for (int y = (int) py + (int) Math.ceil(laenge) + 1; y >= unten; y--) {
                if (fallend.contains(new Pos(bx, y, bz)) || !traegt(w, bx, y, bz)) continue;
                h = y + 1 - py;
                break;
            }
        }
        hoehen.put(k, h);
        return h;
    }

    private static boolean traegt(World w, int x, int y, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return false;
        Block b = w.getBlockAt(x, y, z);
        return !b.isPassable() && !Tag.LEAVES.isTagged(b.getType());
    }

    /** Wie viel dort steht, wo Stamm und Krone landen würden (Zäune, Mauern, Häuser). */
    private static int imWeg(World w, double px, double py, double pz, float yaw, double laenge, Set<Pos> fallend) {
        double[] d = Baumsturz.vorn(yaw);
        double[] a = Baumsturz.quer(yaw);
        int n = 0;
        for (double s = 1; s <= laenge + 1; s += 1) {
            for (int q = -1; q <= 1; q++) {
                int x = (int) Math.floor(px + s * d[0] + q * a[0]);
                int z = (int) Math.floor(pz + s * d[1] + q * a[1]);
                for (int dy = -1; dy <= 1; dy++) {
                    int y = (int) py + dy;
                    if (!fallend.contains(new Pos(x, y, z)) && traegt(w, x, y, z)) n++;
                }
            }
        }
        return n;
    }

    /** Licht für die Anzeigen: wie vor dem Stumpf und über der Krone (wo der Baum stand, ist es noch dunkel). */
    private static Display.Brightness licht(World w, double px, double py, double pz, double[] d, int oben) {
        int block = 0;
        int himmel = 0;
        Block[] proben = {w.getBlockAt((int) Math.floor(px + 0.6 * d[0]), (int) py, (int) Math.floor(pz + 0.6 * d[1])),
                w.getBlockAt((int) Math.floor(px), Math.min(oben + 2, w.getMaxHeight() - 1), (int) Math.floor(pz))};
        for (Block b : proben) {
            block = Math.max(block, b.getLightFromBlocks());
            himmel = Math.max(himmel, b.getLightFromSky());
        }
        return new Display.Brightness(block, himmel);
    }

    private BlockDisplay blockAnzeige(Location ort, BlockData bd, double dx, double dy, double dz,
                                      Display.Brightness licht, List<Player> sehen) {
        BlockDisplay d = ort.getWorld().spawn(ort, BlockDisplay.class, e -> {
            vorbereiten(e, licht);
            e.setBlock(bd);
            e.setTransformation(Baumsturz.lage(ort.getYaw(), dx, dy, dz, false));
        });
        for (Player pl : sehen) pl.showEntity(plugin, d);
        return d;
    }

    private ItemDisplay itemAnzeige(Location ort, ItemStack bild, double dx, double dy, double dz,
                                    Display.Brightness licht, List<Player> sehen) {
        ItemDisplay d = ort.getWorld().spawn(ort, ItemDisplay.class, e -> {
            vorbereiten(e, licht);
            e.setItemStack(bild);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setTransformation(Baumsturz.lage(ort.getYaw(), dx, dy, dz, true));
        });
        for (Player pl : sehen) pl.showEntity(plugin, d);
        return d;
    }

    private static void vorbereiten(Display e, Display.Brightness licht) {
        e.setPersistent(false);
        e.setVisibleByDefault(false);
        e.setTeleportDuration(Baumsturz.SCHRITT);
        e.setBrightness(licht);
        e.setShadowRadius(0);
    }

    /** Laub als Gegenstand mit Farbe: das Paket zeichnet damit den Laubblock in der Farbe der Jahreszeit. */
    private ItemStack laubBild(Material laub, int farbe) {
        String typ = laub.name().toLowerCase(Locale.ROOT).replace("_leaves", "");
        return laubBilder.computeIfAbsent(typ + "/" + farbe, k -> {
            ItemStack st = ItemStack.of(ItemFactory.BASIS);
            NamespacedKey modell = NamespacedKey.fromString(LAUB_MODELL + typ);
            st.editMeta(meta -> {
                if (modell != null) meta.setItemModel(modell);
            });
            st.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(farbe)));
            return st;
        });
    }

    // ---- Laubfarbe der Jahreszeit --------------------------------------------------------------------

    /** Die Laubfarbe des Bioms an dieser Stelle, wie sie im Datenpaket des Plugins steht. */
    private int laubfarbe(Block b) {
        NamespacedKey k = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).getKey(b.getBiome());
        if (k == null) return STANDARD;
        return laubfarben.computeIfAbsent(k.toString(), x -> {
            try (InputStream in = plugin.getResource("datapack/data/" + k.getNamespace() + "/worldgen/biome/" + k.getKey() + ".json")) {
                return in == null ? STANDARD : laubfarbe(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                return STANDARD;
            }
        });
    }

    /** Die Laubfarbe (foliage_color) aus dem Text eines Bioms, sonst das Standard-Grün. */
    static int laubfarbe(String biom) {
        Matcher m = FARBE.matcher(biom);
        if (!m.find()) return STANDARD;
        return m.group(1) != null ? Integer.parseInt(m.group(1), 16) : Integer.parseInt(m.group(2)) & 0xFFFFFF;
    }

    // ---- Ablauf --------------------------------------------------------------------------------------

    /** Jeden Tick: die Bäume, die gerade fallen, einen Schritt weiter. */
    @Override
    public void run() {
        if (stuerze.isEmpty()) return;
        Iterator<Sturz> it = stuerze.iterator();
        while (it.hasNext()) {
            Sturz s = it.next();
            s.tick++;
            if (!weiter(s)) it.remove();
        }
    }

    private boolean weiter(Sturz s) {
        int t = s.tick;
        int schritt = Baumsturz.SCHRITT;
        float winkel = s.fall.winkel();
        if (t % schritt == 0 && t / schritt <= Baumsturz.SCHRITTE) neigen(s, Baumsturz.neigung(t / schritt, winkel), 0);
        if (t == schritt) s.welt.playSound(s.ort(0, 0), Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 0.7f, 0.5f);
        if (t == 6 * schritt) {
            s.welt.playSound(s.ort(0, 0), Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 0.8f, 0.6f);
            s.welt.playSound(s.ort(s.laenge * 0.5, s.laenge * 0.6), Sound.BLOCK_AZALEA_LEAVES_BREAK, SoundCategory.BLOCKS, 0.8f, 0.8f);
        }
        if (t == AUFPRALL) {
            aufprall(s);
            neigen(s, winkel - Math.min(3 * Baumsturz.WINKELSCHRITT, winkel / 4), s.fall.absenken());
        }
        if (t == AUFPRALL + schritt) neigen(s, winkel, s.fall.absenken());
        if (t < AUFPRALL + schritt + LIEGEN) return true;
        abraeumen(s);
        return false;
    }

    private static void neigen(Sturz s, float neigung, double absenken) {
        Location l = new Location(s.welt, s.px, s.py - absenken, s.pz, s.fall.yaw(), neigung);
        for (Teil t : s.teile) {
            for (Display d : t.bilder()) if (d.isValid()) d.teleport(l);
        }
    }

    private void aufprall(Sturz s) {
        Location mitte = s.ort(s.laenge * 0.5, 0);
        s.welt.playSound(mitte, Sound.ENTITY_GENERIC_BIG_FALL, SoundCategory.BLOCKS, 1.2f, 0.55f);
        s.welt.playSound(mitte, Sound.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 1f, 0.55f);
        s.welt.playSound(s.ort(s.laenge, 0), Sound.BLOCK_AZALEA_LEAVES_BREAK, SoundCategory.BLOCKS, 1f, 0.7f);
        List<Teil> stieben = new ArrayList<>();
        for (Teil t : s.teile) {
            if (!t.weg()) continue;
            t.bilder().forEach(Entity::remove);
            stieben.add(t);
        }
        for (Teil t : auswahl(stieben, FUNKEN)) funken(s.welt, t.ende(), t.daten(), s.farbe, 5, 0.4, null);
        // Staub entlang des Stamms
        for (double weit = 0.5; weit <= s.laenge; weit += 1) {
            Location l = s.ort(weit, -s.fall.absenken() + 0.2);
            funken(s.welt, l, s.holz, s.farbe, 4, 0.3, null);
        }
    }

    private void abraeumen(Sturz s) {
        List<Teil> rest = new ArrayList<>();
        for (Teil t : s.teile) {
            boolean sichtbar = false;
            for (Display d : t.bilder()) {
                sichtbar |= d.isValid();
                d.remove();
            }
            if (!t.weg() && sichtbar) rest.add(t);
        }
        for (Teil t : auswahl(rest, FUNKEN)) {
            funken(s.welt, t.ende(), t.daten(), s.farbe, 3, 0.3, null);
            s.welt.spawnParticle(Particle.POOF, t.ende(), 1, 0.2, 0.2, 0.2, 0.01);
        }
        s.welt.playSound(s.ort(s.laenge * 0.5, 0), Sound.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 0.7f, 1f);
        s.welt.playSound(s.ort(s.laenge * 0.5, 0), Sound.BLOCK_GRASS_BREAK, SoundCategory.BLOCKS, 0.6f, 1.2f);
        abwerfen(s);
    }

    /** Holz, Setzlinge und Früchte entlang des liegenden Stamms (lehnt er irgendwo, vor dem Stumpf). */
    private void abwerfen(Sturz s) {
        if (s.beute.isEmpty()) return;
        double[] a = Baumsturz.quer(s.fall.yaw());
        int n = s.beute.size();
        Map<Long, Double> hoehen = new HashMap<>();
        Player p = plugin.getServer().getPlayer(s.spieler);
        for (int i = 0; i < n; i++) {
            ItemStack st = s.beute.get(i);
            double weit = s.fall.flach() ? 0.8 + (s.laenge - 0.6) * (i + 0.5) / n : 0.8;
            double seite = (zufall.nextDouble() - 0.5) * 0.6;
            Location l = s.ort(weit, 0).add(seite * a[0], 0, seite * a[1]);
            if (!s.welt.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                if (p != null) p.getInventory().addItem(st).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
                continue;
            }
            l.setY(s.py + bodenhoehe(s.welt, l.getX(), l.getZ(), s.py, s.laenge, Set.of(), hoehen) + 0.3);
            s.welt.dropItem(l, st, it -> it.setVelocity(new Vector((zufall.nextDouble() - 0.5) * 0.08, 0.18,
                    (zufall.nextDouble() - 0.5) * 0.08)));
        }
    }

    /** Alles, was gerade fällt, sofort fertig (beim Abschalten des Plugins). */
    public void stop() {
        for (Sturz s : stuerze) {
            for (Teil t : s.teile) t.bilder().forEach(Entity::remove);
            abwerfen(s);
        }
        stuerze.clear();
    }

    // ---- Splitter und Blätter ------------------------------------------------------------------------

    private static Location mitteVon(World w, Pos q) {
        return new Location(w, q.x() + 0.5, q.y() + 0.5, q.z() + 0.5);
    }

    /** Splitter eines Blocks, bei Laub dazu ein paar Blätter, die langsam zu Boden segeln. */
    private static void funken(World w, Location l, BlockData bd, int farbe, int n, double streu, List<Player> nur) {
        new ParticleBuilder(Particle.BLOCK).location(l).count(n).offset(streu, streu, streu).speed(0).data(bd)
                .receivers(nur).spawn();
        Material m = bd.getMaterial();
        if (!Tag.LEAVES.isTagged(m)) return;
        int blaetter = Math.max(1, n / 2);
        ParticleBuilder b;
        if (m == Material.CHERRY_LEAVES) {
            b = new ParticleBuilder(Particle.CHERRY_LEAVES);
        } else if (m == Material.PALE_OAK_LEAVES) {
            b = new ParticleBuilder(Particle.PALE_OAK_LEAVES);
        } else if (m == Material.BIRCH_LEAVES || m == Material.SPRUCE_LEAVES || GEFAERBT.contains(m)) {
            int c = m == Material.BIRCH_LEAVES ? BIRKE : m == Material.SPRUCE_LEAVES ? FICHTE : farbe;
            b = new ParticleBuilder(Particle.TINTED_LEAVES).data(Color.fromRGB(c));
        } else {
            return;
        }
        b.location(l).count(blaetter).offset(streu, streu, streu).speed(0).receivers(nur).spawn();
    }

    /** Höchstens {@code n} Einträge, gleichmäßig verteilt. */
    static <X> List<X> auswahl(List<X> l, int n) {
        if (l.size() <= n) return l;
        List<X> r = new ArrayList<>(n);
        for (int i = 0; i < n; i++) r.add(l.get((int) ((long) i * l.size() / n)));
        return r;
    }
}
