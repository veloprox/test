package dev.pfotenhain.natur;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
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
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Fossilien: In jeder Stadt liegen jeden Tag ein paar Grabstellen (kleine Risse im Boden). Mit
 * einer Schaufel gräbt man ein unbestimmtes Fossil aus, das Dr. Tamsin im Museum bestimmt.
 * Java sieht die Risse als flaches Bild, Bedrock als anders gefärbten Boden; Krümel sehen alle.
 */
public final class FossilService implements Runnable, Listener {

    private static final Set<Material> GRABBAR = Set.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MOSS_BLOCK, Material.SAND, Material.MYCELIUM);
    private static final BlockData KRUEMEL = Material.DIRT.createBlockData();
    private static final BlockData BEDROCK_MARKE = Material.ROOTED_DIRT.createBlockData();
    private static final TextColor HINWEIS = TextColor.color(0xC9A27E);

    private record Stelle(String key, Stadt stadt, int index, Block boden) {
    }

    private final Plugin plugin;
    private final StadtService staedte;
    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final Fang fang;
    private final Platform platform;
    private final Supplier<LocalDate> heute;
    /** Wie viele Erdhügel eine Stadt heute hat (mit der Regel „Fundgrube“ mehr). */
    private final ToIntFunction<Stadt> proTag;
    private final NamespacedKey marke;
    private final Map<String, UUID> anzeigen = new HashMap<>();
    private long ticks;
    /** Wer gerade eine Spürnase hat (Pfirsich-Eistee aus dem Café): Grabstellen funkeln für diese Person. */
    private java.util.function.Predicate<Player> spuernase = p -> false;

    public FossilService(Plugin plugin, StadtService staedte, ItemCatalog catalog, ItemFactory items, Fang fang,
                         Platform platform, Supplier<LocalDate> heute, ToIntFunction<Stadt> proTag) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.catalog = catalog;
        this.items = items;
        this.fang = fang;
        this.platform = platform;
        this.heute = heute;
        this.proTag = proTag;
        this.marke = new NamespacedKey(plugin, "grabstelle");
    }

    public void spuernase(java.util.function.Predicate<Player> p) {
        this.spuernase = p == null ? x -> false : p;
    }

    /** Läuft alle 10 Ticks. */
    @Override
    public void run() {
        ticks += 10;
        World welt = staedte.welt();
        if (welt == null || !staedte.aktiv()) return;
        LocalDate tag = heute.get();
        Map<String, Stelle> sichtbar = new HashMap<>();
        Map<String, Set<Player>> bedrock = new HashMap<>();
        for (Player p : welt.getPlayers()) {
            Optional<StadtService.Lage> lage = staedte.lage(p.getLocation());
            if (lage.isEmpty() || lage.get().stadt() == null || !lage.get().stadt().gebaut()) continue;
            boolean funkeln = ticks % 20 == 0 && spuernase.test(p);
            for (Stelle s : stellen(lage.get(), tag)) {
                if (s.boden().getLocation().distanceSquared(p.getLocation()) > 40 * 40) continue;
                sichtbar.putIfAbsent(s.key(), s);
                if (platform.isBedrock(p)) bedrock.computeIfAbsent(s.key(), k -> new HashSet<>()).add(p);
                if (funkeln) funkeln(p, s.boden().getLocation().add(0.5, 1.3, 0.5));
            }
        }
        for (Stelle s : sichtbar.values()) {
            anzeigen.computeIfAbsent(s.key(), k -> anzeige(s));
            Location mitte = s.boden().getLocation().add(0.5, 1.05, 0.5);
            if (ticks % 40 == 0) welt.spawnParticle(Particle.BLOCK, mitte, 4, 0.22, 0.02, 0.22, 0, KRUEMEL);
            if (ticks % 40 == 0) {
                for (Player p : bedrock.getOrDefault(s.key(), Set.of())) p.sendBlockChange(s.boden().getLocation(), BEDROCK_MARKE);
            }
        }
        Iterator<Map.Entry<String, UUID>> it = anzeigen.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, UUID> e = it.next();
            if (sichtbar.containsKey(e.getKey())) continue;
            Entity ent = plugin.getServer().getEntity(e.getValue());
            if (ent != null) ent.remove();
            it.remove();
        }
    }

    /** Glitzer nur für diese Person, auch von weiter weg sichtbar. */
    static void funkeln(Player p, Location ort) {
        p.spawnParticle(Particle.END_ROD, ort, 3, 0.18, 0.35, 0.18, 0.004, null, true);
    }

    /** Die heute noch nicht ausgegrabenen Stellen in der Stadt dieser Lage. */
    private List<Stelle> stellen(StadtService.Lage lage, LocalDate tag) {
        Stadt stadt = lage.stadt();
        StadtLayout l = lage.layout();
        Set<Integer> weg = stadt.gegraben(tag);
        List<StadtLayout.Punkt> punkte = l.grabstellen(tag, Math.max(0, proTag.applyAsInt(stadt)));
        World welt = staedte.welt();
        java.util.ArrayList<Stelle> liste = new java.util.ArrayList<>();
        for (int i = 0; i < punkte.size(); i++) {
            if (weg.contains(i)) continue;
            StadtLayout.Punkt p = punkte.get(i);
            int wx = lage.zelle().mitteX() + p.x();
            int wz = lage.zelle().mitteZ() + p.z();
            if (!welt.isChunkLoaded(wx >> 4, wz >> 4)) continue;
            Block boden = welt.getBlockAt(wx, l.hoehe(p.x(), p.z()), wz);
            if (!GRABBAR.contains(boden.getType()) || boden.getRelative(0, 1, 0).getType().isSolid()) continue;
            liste.add(new Stelle(stadt.zelle().key() + ":" + tag + ":" + i, stadt, i, boden));
        }
        return liste;
    }

    private UUID anzeige(Stelle s) {
        Location ort = s.boden().getLocation().add(0.5, 1.01, 0.5);
        float drehung = (float) Math.toRadians((s.key().hashCode() & 3) * 90 + 20);
        ItemDisplay d = ort.getWorld().spawn(ort, ItemDisplay.class, e -> {
            e.setItemStack(items.icon("grabstelle", Component.empty(), List.of()));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(drehung, 0, 1, 0),
                    new Vector3f(0.9f, 0.9f, 0.9f), new AxisAngle4f((float) -Math.PI / 2, 1, 0, 0)));
            e.setViewRange(0.5f);
            e.setPersistent(false);
            e.getPersistentDataContainer().set(marke, PersistentDataType.STRING, s.key());
        });
        return d.getUniqueId();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGraben(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        ItemStack hand = e.getItem();
        if (b == null || hand == null || !Tag.ITEMS_SHOVELS.isTagged(hand.getType())) return;
        if (!staedte.istStadtwelt(b.getWorld())) return;
        Optional<StadtService.Lage> lage = staedte.lage(b.getLocation());
        if (lage.isEmpty() || lage.get().stadt() == null) return;
        LocalDate tag = heute.get();
        Stelle treffer = null;
        for (Stelle s : stellen(lage.get(), tag)) {
            Block boden = s.boden();
            if (boden.getX() == b.getX() && boden.getZ() == b.getZ() && Math.abs(boden.getY() - b.getY()) <= 1) {
                treffer = s;
                break;
            }
        }
        if (treffer == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Stadt stadt = treffer.stadt();
        if (!stadt.darfBauen(p.getUniqueId()) && !staedte.baumodus(p)) {
            p.sendActionBar(Component.text(T.t("Hier dürfen nur {0} und Freunde graben.", stadt.besitzerName()), HINWEIS));
            return;
        }
        ausgraben(p, treffer, tag);
    }

    private void ausgraben(Player p, Stelle s, LocalDate tag) {
        s.stadt().graben(tag, s.index());
        staedte.speichern();
        UUID id = anzeigen.remove(s.key());
        if (id != null) {
            Entity ent = plugin.getServer().getEntity(id);
            if (ent != null) ent.remove();
        }
        Location mitte = s.boden().getLocation().add(0.5, 1.0, 0.5);
        mitte.getWorld().spawnParticle(Particle.BLOCK, mitte, 24, 0.3, 0.15, 0.3, 0, KRUEMEL);
        mitte.getWorld().playSound(Sound.sound(Key.key("minecraft:block.rooted_dirt.break"), Sound.Source.BLOCK, 1f, 0.9f),
                mitte.getX(), mitte.getY(), mitte.getZ());
        for (Player q : mitte.getWorld().getPlayers()) {
            if (platform.isBedrock(q) && q.getLocation().distanceSquared(mitte) < 48 * 48) {
                q.sendBlockChange(s.boden().getLocation(), s.boden().getBlockData());
            }
        }
        Optional<ItemDef> def = catalog.item("fossil_unbestimmt");
        if (def.isEmpty()) return;
        Map<Integer, ItemStack> rest = p.getInventory().addItem(items.create("fossil_unbestimmt", 1));
        rest.values().forEach(st -> p.getWorld().dropItemNaturally(p.getLocation(), st));
        fang.fossil(p, def.get());
    }

    /** Beim Abschalten: alle Risse entfernen. */
    public void entfernenAlle() {
        for (UUID id : anzeigen.values()) {
            Entity ent = plugin.getServer().getEntity(id);
            if (ent != null) ent.remove();
        }
        anzeigen.clear();
    }

    public boolean istGrabstelle(Entity e) {
        return e.getPersistentDataContainer().has(marke, PersistentDataType.STRING);
    }
}
