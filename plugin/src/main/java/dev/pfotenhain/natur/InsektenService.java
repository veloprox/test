package dev.pfotenhain.natur;

import dev.pfotenhain.cafe.Wirkung;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import io.papermc.paper.event.player.PlayerArmSwingEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Insekten erscheinen in der Nähe der Spieler: Falter an Blumen, Käfer an Baumstämmen, Libellen
 * über dem Wasser, Nachtfalter an Laternen. Sie sind kleine schwebende Bilder (ItemDisplay) und
 * werden mit dem Kescher gefangen: anvisieren und klicken. Wer rennt, verscheucht sie.
 * Bedrock zeigt keine ItemDisplays, deshalb glitzert es dort, wo ein Insekt sitzt.
 */
public final class InsektenService implements Runnable, Listener {

    private static final int MAX_IN_DER_NAEHE = 4;
    private static final double REICHWEITE = 4.5;
    private static final double WINKEL = Math.toRadians(24);
    private static final Set<Material> LICHTER = EnumSet.of(Material.LANTERN, Material.SOUL_LANTERN, Material.TORCH,
            Material.WALL_TORCH, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.GLOWSTONE, Material.SEA_LANTERN,
            Material.SHROOMLIGHT, Material.REDSTONE_LAMP, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT,
            Material.VERDANT_FROGLIGHT, Material.JACK_O_LANTERN);

    private static final class Insekt {
        final UUID entity;
        final Kreatur art;
        final Location anker;
        final long bis;

        Insekt(UUID entity, Kreatur art, Location anker, long bis) {
            this.entity = entity;
            this.art = art;
            this.anker = anker;
            this.bis = bis;
        }
    }

    private record Platz(Kreatur.Ort ort, Location ort2) {
    }

    private final Plugin plugin;
    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final TimeService time;
    private final Fang fang;
    private final Platform platform;
    private final Predicate<World> pfotenhainWelt;
    /** Die Welt der Wolkeninsel: Dort leben nur ihre eigenen Insekten (und anderswo nie). */
    private Predicate<World> inselWelt = w -> false;
    private final Predicate<Player> imDialog;
    private final boolean sued;
    private final NamespacedKey tag;
    private final Map<UUID, Insekt> aktiv = new HashMap<>();
    private final Map<UUID, Long> letzterSchwung = new HashMap<>();
    /** Wer gerade Insekten anlockt (Honigmilch aus dem Café): mehr und öfter. */
    private Predicate<Player> lockt = p -> false;
    private long tick;

    public InsektenService(Plugin plugin, ItemCatalog catalog, ItemFactory items, TimeService time, Fang fang,
                           Platform platform, Predicate<World> pfotenhainWelt, Predicate<Player> imDialog, boolean sued) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.items = items;
        this.time = time;
        this.fang = fang;
        this.platform = platform;
        this.pfotenhainWelt = pfotenhainWelt;
        this.imDialog = imDialog;
        this.sued = sued;
        this.tag = new NamespacedKey(plugin, "insekt");
    }

    /** Läuft alle 5 Ticks. */
    /** Wer gerade Insekten anlockt, z. B. nach einer Honigmilch aus dem Café. */
    /** Welche Welt die Wolkeninsel ist (dort gibt es nur deren Insekten). */
    public void wolkeninsel(Predicate<World> insel) {
        this.inselWelt = insel == null ? w -> false : insel;
    }

    public void lockt(Predicate<Player> lockt) {
        this.lockt = lockt == null ? p -> false : lockt;
    }

    @Override
    public void run() {
        tick++;
        long now = Bukkit.getCurrentTick();
        var r = ThreadLocalRandom.current();
        for (Iterator<Insekt> it = aktiv.values().iterator(); it.hasNext(); ) {
            Insekt i = it.next();
            Entity e = Bukkit.getEntity(i.entity);
            if (e == null || !e.isValid() || now > i.bis || !spielerInDerNaehe(e.getLocation(), 40)) {
                if (e != null) e.remove();
                it.remove();
                continue;
            }
            if (verscheucht(e.getLocation())) {
                wegfliegen(e);
                it.remove();
                continue;
            }
            if (i.art.fliegt() && tick % 3 == 0) {
                Location ziel = i.anker.clone().add(r.nextDouble(-1.4, 1.4), r.nextDouble(-0.4, 0.7), r.nextDouble(-1.4, 1.4));
                if (ziel.getBlock().isPassable()) e.teleport(ziel);
            }
        }
        if (tick % 2 == 0) bedrockGlitzer();
        if (tick % 8 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!pfotenhainWelt.test(p.getWorld()) || imDialog.test(p) || p.isFlying()) continue;
                boolean duft = lockt.test(p);
                int hoechstens = MAX_IN_DER_NAEHE + (duft ? Wirkung.LOCKEN_MEHR : 0);
                double chance = duft ? Wirkung.LOCKEN_CHANCE : 0.55;
                if (inDerNaehe(p.getLocation(), 32) < hoechstens && r.nextDouble() < chance) versuche(p);
            }
        }
    }

    private boolean spielerInDerNaehe(Location l, double radius) {
        for (Player p : l.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(l) < radius * radius) return true;
        }
        return false;
    }

    private boolean verscheucht(Location l) {
        for (Player p : l.getWorld().getPlayers()) {
            if (p.isSprinting() && p.getLocation().distanceSquared(l) < 25) return true;
        }
        return false;
    }

    private int inDerNaehe(Location l, double radius) {
        int n = 0;
        for (Insekt i : aktiv.values()) {
            if (i.anker.getWorld() == l.getWorld() && i.anker.distanceSquared(l) < radius * radius) n++;
        }
        return n;
    }

    private void bedrockGlitzer() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!platform.isBedrock(p)) continue;
            for (Insekt i : aktiv.values()) {
                Entity e = Bukkit.getEntity(i.entity);
                if (e != null && e.getWorld() == p.getWorld() && e.getLocation().distanceSquared(p.getLocation()) < 24 * 24) {
                    p.spawnParticle(Particle.HAPPY_VILLAGER, e.getLocation(), 2, 0.12, 0.12, 0.12, 0);
                }
            }
        }
    }

    // ---- Erscheinen ---------------------------------------------------------------------------

    private void versuche(Player p) {
        Moment m = time.moment(p);
        var r = ThreadLocalRandom.current();
        List<Kreatur> jetzt = new ArrayList<>();
        Set<Kreatur.Ort> orte = EnumSet.noneOf(Kreatur.Ort.class);
        boolean insel = inselWelt.test(p.getWorld());
        for (Kreatur k : catalog.kreaturen(Kreatur.Art.INSEKT)) {
            if (k.insel() == insel && Verfuegbarkeit.jetzt(k, m, sued)) {
                jetzt.add(k);
                orte.add(k.ort());
            }
        }
        if (jetzt.isEmpty()) return;
        World w = p.getWorld();
        for (int versuch = 0; versuch < 6; versuch++) {
            double winkel = r.nextDouble(Math.PI * 2);
            double abstand = r.nextDouble(7, 19);
            int x = (int) Math.floor(p.getLocation().getX() + Math.cos(winkel) * abstand);
            int z = (int) Math.floor(p.getLocation().getZ() + Math.sin(winkel) * abstand);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Platz platz = platz(w.getHighestBlockAt(x, z), orte, r);
            if (platz == null) continue;
            List<Kreatur> hier = jetzt.stream().filter(k -> k.ort() == platz.ort()).toList();
            Kreatur k = Verfuegbarkeit.gewichtet(hier, Kreatur::seltenheit, r);
            if (k != null) {
                erscheinen(k, platz.ort2());
                return;
            }
        }
    }

    private Platz platz(Block oben, Set<Kreatur.Ort> orte, ThreadLocalRandom r) {
        Block luft = oben.getRelative(BlockFace.UP);
        Material t = oben.getType();
        if (orte.contains(Kreatur.Ort.LICHT)) {
            Location licht = lichtInDerNaehe(oben);
            if (licht != null) return new Platz(Kreatur.Ort.LICHT, licht);
        }
        if (Tag.FLOWERS.isTagged(luft.getType()) && orte.contains(Kreatur.Ort.BLUMEN)) {
            return new Platz(Kreatur.Ort.BLUMEN, luft.getLocation().add(0.5, 0.75, 0.5));
        }
        if (Tag.LEAVES.isTagged(t) && orte.contains(Kreatur.Ort.BAUM)) {
            Location stamm = stammUnter(oben);
            if (stamm != null) return new Platz(Kreatur.Ort.BAUM, stamm);
        }
        if (t == Material.WATER && luft.getType().isAir()) {
            if (orte.contains(Kreatur.Ort.WASSER)) return new Platz(Kreatur.Ort.WASSER, oben.getLocation().add(0.5, 1.25, 0.5));
            return null;
        }
        if (!t.isSolid() || !luft.isPassable()) return null;
        boolean boden = Tag.DIRT.isTagged(t) || Tag.SAND.isTagged(t) || t == Material.SNOW_BLOCK || t == Material.GRAVEL;
        if (!boden) return null;
        if (orte.contains(Kreatur.Ort.BODEN) && (!orte.contains(Kreatur.Ort.LUFT) || r.nextBoolean())) {
            return new Platz(Kreatur.Ort.BODEN, luft.getLocation().add(0.5, 0.2, 0.5));
        }
        if (orte.contains(Kreatur.Ort.LUFT)) {
            return new Platz(Kreatur.Ort.LUFT, luft.getLocation().add(0.5, 1.2 + r.nextDouble(1.4), 0.5));
        }
        return null;
    }

    private Location lichtInDerNaehe(Block b) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -1; dy <= 4; dy++) {
                    Block l = b.getRelative(dx, dy, dz);
                    if (LICHTER.contains(l.getType())) return l.getLocation().add(0.5, 0.9, 0.5);
                }
            }
        }
        return null;
    }

    private Location stammUnter(Block blatt) {
        for (int dy = 1; dy <= 8; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block b = blatt.getRelative(dx, -dy, dz);
                    if (!Tag.LOGS.isTagged(b.getType())) continue;
                    for (BlockFace f : List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST)) {
                        if (b.getRelative(f).getType().isAir()) {
                            return b.getLocation().add(0.5 + f.getModX() * 0.62, 0.4, 0.5 + f.getModZ() * 0.62);
                        }
                    }
                }
            }
        }
        return null;
    }

    private void erscheinen(Kreatur k, Location l) {
        ItemStack bild = items.create(k.id(), 1);
        boolean leuchtet = k.ort() == Kreatur.Ort.LICHT || k.id().equals("gluehwuermchen");
        ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, e -> {
            e.setItemStack(bild);
            e.setBillboard(Display.Billboard.CENTER);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.5f, 0.5f, 0.5f),
                    new AxisAngle4f()));
            e.setPersistent(false);
            e.setTeleportDuration(14);
            e.setViewRange(0.5f);
            if (leuchtet) e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(tag, PersistentDataType.STRING, k.id());
        });
        long dauer = 20L * ThreadLocalRandom.current().nextInt(60, 120);
        aktiv.put(d.getUniqueId(), new Insekt(d.getUniqueId(), k, l.clone(), Bukkit.getCurrentTick() + dauer));
    }

    private void wegfliegen(Entity e) {
        e.getWorld().spawnParticle(Particle.POOF, e.getLocation(), 4, 0.1, 0.1, 0.1, 0.01);
        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_BAT_TAKEOFF, SoundCategory.NEUTRAL, 0.25f, 1.8f);
        e.remove();
    }

    // ---- Fangen -------------------------------------------------------------------------------

    @EventHandler
    public void onSwing(PlayerArmSwingEvent e) {
        if (e.getHand() == EquipmentSlot.HAND) fangen(e.getPlayer());
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (items.is(e.getItem(), "netz")) fangen(e.getPlayer());
    }

    private void fangen(Player p) {
        if (!items.is(p.getInventory().getItemInMainHand(), "netz") || imDialog.test(p)) return;
        long now = Bukkit.getCurrentTick();
        Long last = letzterSchwung.get(p.getUniqueId());
        if (last != null && now - last < 6) return;
        letzterSchwung.put(p.getUniqueId(), now);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.35f, 1.6f);
        Location auge = p.getEyeLocation();
        Vector blick = auge.getDirection();
        Insekt bestes = null;
        double wertung = Double.MAX_VALUE;
        for (Insekt i : aktiv.values()) {
            Entity e = Bukkit.getEntity(i.entity);
            if (e == null || e.getWorld() != p.getWorld()) continue;
            Vector zu = e.getLocation().toVector().subtract(auge.toVector());
            double abstand = zu.length();
            if (abstand > REICHWEITE || abstand < 0.01) continue;
            double winkel = zu.angle(blick);
            if (winkel > WINKEL && abstand > 1.2) continue;
            double w = abstand + winkel * 4;
            if (w < wertung) {
                wertung = w;
                bestes = i;
            }
        }
        if (bestes == null) return;
        Entity e = Bukkit.getEntity(bestes.entity);
        aktiv.remove(bestes.entity);
        if (e != null) {
            e.getWorld().spawnParticle(Particle.POOF, e.getLocation(), 3, 0.05, 0.05, 0.05, 0.005);
            e.remove();
        }
        var rest = p.getInventory().addItem(items.create(bestes.art.id(), 1));
        rest.values().forEach(st -> p.getWorld().dropItemNaturally(p.getLocation(), st));
        fang.gefangen(p, bestes.art, 0);
    }

    public void entfernenAlle() {
        for (Insekt i : aktiv.values()) {
            Entity e = Bukkit.getEntity(i.entity);
            if (e != null) e.remove();
        }
        aktiv.clear();
    }

    /** Nach einem Neustart: übrig gebliebene Insekten-Bilder aufräumen. */
    public boolean istInsekt(Entity e) {
        return e.getPersistentDataContainer().has(tag, PersistentDataType.STRING);
    }

    public Plugin plugin() {
        return plugin;
    }
}
