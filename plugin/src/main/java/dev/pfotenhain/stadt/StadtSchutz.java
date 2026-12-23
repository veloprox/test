package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import dev.pfotenhain.PfotenhainConfig;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.HeightMap;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Cake;
import org.bukkit.block.data.type.Comparator;
import org.bukkit.block.data.type.NoteBlock;
import org.bukkit.block.data.type.Repeater;
import org.bukkit.block.data.type.Switch;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Grundstücksschutz in der Stadtwelt: Bauen, Graben, Truhen und Rahmen nur für Besitzer und Freunde.
 * Gäste dürfen herumlaufen, Türen öffnen, angeln und Insekten fangen. Draußen bleibt die Landschaft,
 * wie sie ist: Abbauen kann man nur, was man selbst gesetzt hat, dazu Blumen, Gras und Setzlinge
 * (abschaltbar mit staedte.freies-bauen). Die Häuser der Nachbarn bleiben immer stehen.
 * In der Lindengasse, die allen gehört, und auf der Wolkeninsel verändert nur ein Admin im Baumodus
 * etwas; auch Admins brauchen den Baumodus, um geschützte Dinge abzubauen.
 */
public final class StadtSchutz implements Listener {

    private static final TextColor HINWEIS = TextColor.color(0xC9A27E);

    private final StadtService staedte;
    private final Predicate<org.bukkit.World> gasse;
    private final Predicate<Entity> eigeneFigur;
    private final Predicate<Block> oeffentlich;
    /** Blöcke, die niemand abbaut (der Gründungsbaum); nur im Baumodus geht es doch. */
    private final Predicate<Block> unantastbar;
    private final Gesetzt gesetzt;
    private final Predicate<Block> altbestand;
    private final Map<UUID, Long> letzterHinweis = new HashMap<>();

    /** Pflanzen, die Besitzer und Freunde draußen immer pflücken oder ausgraben dürfen. */
    private static final Set<Material> PFLANZEN = pflanzen();

    /**
     * @param altbestand  was in älteren Städten schon stand, bevor sich das Plugin Gesetztes gemerkt hat
     * @param gasse       die gemeinsamen Welten (Lindengasse, Wolkeninsel)
     * @param eigeneFigur Figuren und Insekten des Plugins, die nicht geschützt werden müssen
     * @param oeffentlich Blöcke, die alle anklicken dürfen (Stadttafel, Spendenkasse)
     * @param unantastbar Blöcke, die niemand abbaut (der Gründungsbaum)
     */
    public StadtSchutz(StadtService staedte, Gesetzt gesetzt, Predicate<Block> altbestand, Predicate<org.bukkit.World> gasse,
                       Predicate<Entity> eigeneFigur, Predicate<Block> oeffentlich, Predicate<Block> unantastbar) {
        this.staedte = staedte;
        this.gesetzt = gesetzt;
        this.altbestand = altbestand;
        this.gasse = gasse;
        this.eigeneFigur = eigeneFigur;
        this.oeffentlich = oeffentlich;
        this.unantastbar = unantastbar;
    }

    private static Set<Material> pflanzen() {
        Set<Material> m = EnumSet.noneOf(Material.class);
        for (Material t : Material.values()) {
            String n = t.name();
            if (n.startsWith("LEGACY_") || n.startsWith("POTTED_")) continue;
            if (n.endsWith("_SAPLING") || n.endsWith("_TULIP")) m.add(t);
        }
        for (String n : new String[]{"DANDELION", "POPPY", "BLUE_ORCHID", "ALLIUM", "AZURE_BLUET", "OXEYE_DAISY",
                "CORNFLOWER", "LILY_OF_THE_VALLEY", "TORCHFLOWER", "OPEN_EYEBLOSSOM", "CLOSED_EYEBLOSSOM", "CACTUS_FLOWER",
                "MANGROVE_PROPAGULE", "AZALEA", "FLOWERING_AZALEA", "SUNFLOWER", "LILAC", "ROSE_BUSH", "PEONY",
                "PITCHER_PLANT", "SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN", "DEAD_BUSH", "PINK_PETALS",
                "WILDFLOWERS", "LEAF_LITTER", "BUSH", "FIREFLY_BUSH", "SHORT_DRY_GRASS", "TALL_DRY_GRASS", "SNOW",
                "SWEET_BERRY_BUSH", "BROWN_MUSHROOM", "RED_MUSHROOM", "SEAGRASS", "TALL_SEAGRASS", "KELP", "KELP_PLANT",
                "LILY_PAD"}) {
            Material t = Material.getMaterial(n);
            if (t != null) m.add(t);
        }
        return m;
    }

    /** Pflanzen, Gras und Setzlinge darf man draußen immer pflücken (wenn man dort bauen darf). */
    static boolean pflanze(Material m) {
        return PFLANZEN.contains(m);
    }

    private boolean darf(Player p, Location l) {
        return gasse.test(l.getWorld()) ? staedte.baumodus(p) : staedte.darfBauen(p, l);
    }

    /** Gelten hier die Regeln für draußen (nur Selbstgesetztes abbauen)? */
    private boolean draussenGeschuetzt(Player p, Block b) {
        return staedte.istStadtwelt(b.getWorld()) && !staedte.freiesBauen() && !staedte.baumodus(p)
                && !staedte.imInnenraum(b.getLocation());
    }

    private boolean erlaubt(Player p, Location l) {
        if (darf(p, l)) return true;
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.get(p.getUniqueId());
        if (vorher == null || jetzt - vorher > 2500) {
            letzterHinweis.put(p.getUniqueId(), jetzt);
            if (gasse.test(l.getWorld()) && PfotenhainConfig.INSEL_WELT.equals(l.getWorld().getName())) {
                p.sendActionBar(Component.text(T.t("Die Wolkeninsel bleibt, wie sie ist. Greta passt gut auf sie auf."), HINWEIS));
            } else if (gasse.test(l.getWorld())) {
                p.sendActionBar(Component.text(T.t("Die Lindengasse gehört allen. Hier bleibt alles, wie es ist."), HINWEIS));
            } else if (staedte.aufGrundstueck(l)) {
                p.sendActionBar(Component.text(T.t("Das ist das Grundstück eines Nachbarn. Hier bleibt alles, wie es ist."), HINWEIS));
            } else {
                String wer = staedte.stadtBei(l).map(s -> T.t("{0} und Freunde", s.besitzerName())).orElse(T.t("die Verwaltung"));
                p.sendActionBar(Component.text(T.t("Hier dürfen nur {0} etwas verändern.", wer), HINWEIS));
            }
        }
        return false;
    }

    private boolean stadtwelt(Location l) {
        return l != null && (staedte.istStadtwelt(l.getWorld()) || gasse.test(l.getWorld()));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!stadtwelt(b.getLocation())) return;
        if (!erlaubt(e.getPlayer(), b.getLocation())) {
            e.setCancelled(true);
            return;
        }
        if (!staedte.baumodus(e.getPlayer()) && unantastbar.test(b)) {
            e.setCancelled(true);
            hinweis(e.getPlayer(), T.t("Der Gründungsbaum gehört der ganzen Stadt. Er bleibt stehen."));
            return;
        }
        if (!draussenGeschuetzt(e.getPlayer(), b) || pflanze(b.getType())) return;
        if (selbstGesetzt(b)) return;
        e.setCancelled(true);
        // Bäume fällt man mit der Axt (natur/FaellService); wer es mit der Hand versucht, bekommt den Tipp
        boolean baum = Tag.LOGS.isTagged(b.getType()) || Tag.LEAVES.isTagged(b.getType());
        boolean axt = Tag.ITEMS_AXES.isTagged(e.getPlayer().getInventory().getItemInMainHand().getType());
        hinweis(e.getPlayer(), baum && !axt
                ? T.t("Bäume fällst du mit einer Axt. Kiko hat eine im Laden.")
                : T.t("Die Landschaft bleibt, wie sie ist. Abbauen kannst du, was du selbst gesetzt hast, dazu Blumen und Gras."));
    }

    /** Hat ein Spieler den Block (oder bei Türen und hohen Blumen die andere Hälfte) selbst gesetzt? */
    private boolean selbstGesetzt(Block b) {
        if (gesetzt.enthaelt(b)) return true;
        if (b.getBlockData() instanceof Bisected h) {
            Block andere = b.getRelative(h.getHalf() == Bisected.Half.TOP ? org.bukkit.block.BlockFace.DOWN
                    : org.bukkit.block.BlockFace.UP);
            if (gesetzt.enthaelt(andere)) return true;
        }
        return altbestand.test(b);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    /** Was Spieler in einer Stadt setzen, dürfen sie später wieder abbauen. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceMerken(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (!staedte.istStadtwelt(b.getWorld()) || staedte.imInnenraum(b.getLocation())) return;
        if (e instanceof BlockMultiPlaceEvent mehr) {
            for (BlockState st : mehr.getReplacedBlockStates()) gesetzt.merken(st.getBlock());
        }
        gesetzt.merken(b);
        if (b.getBlockData() instanceof Bisected h && h.getHalf() == Bisected.Half.BOTTOM) {
            gesetzt.merken(b.getRelative(org.bukkit.block.BlockFace.UP));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakVergessen(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (staedte.istStadtwelt(b.getWorld()) && !staedte.imInnenraum(b.getLocation())) gesetzt.vergessen(b);
    }

    /** Wächst ein selbst gepflanzter Setzling zum Baum, gehört der ganze Baum dem, der ihn gepflanzt hat. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWachsen(StructureGrowEvent e) {
        if (!staedte.istStadtwelt(e.getWorld())) return;
        if (!selbstGesetzt(e.getLocation().getBlock())) return; // auch Setzlinge von vor 1.1
        for (BlockState st : e.getBlocks()) gesetzt.merken(st.getBlock());
    }

    /**
     * Kein Eis in den Pfotenhain-Welten: Im Winter schneit es, aber Flüsse, Teiche und das Meer frieren
     * nicht zu (sonst könnte man nicht mehr angeln).
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) {
        if (!stadtwelt(e.getBlock().getLocation())) return;
        Material neu = e.getNewState().getType();
        if (neu == Material.ICE || neu == Material.FROSTED_ICE) e.setCancelled(true);
    }

    /** Bricht in den gemeinsamen Welten etwas ab, weil ihm der Halt fehlt, liegt danach nichts herum. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAbbrechen(BlockDestroyEvent e) {
        if (gasse.test(e.getBlock().getWorld())) e.setWillDrop(false);
    }

    /**
     * Laub, das zu weit weg vom Stamm hängt, verschwindet einfach, ohne dass Setzlinge und Stöcke im Gras liegen
     * bleiben. Nur bei selbst gepflanzten Bäumen fällt etwas herunter wie gewohnt.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onWelken(LeavesDecayEvent e) {
        Block b = e.getBlock();
        if (!stadtwelt(b.getLocation()) || (staedte.istStadtwelt(b.getWorld()) && gesetzt.enthaelt(b))) return;
        e.setCancelled(true);
        b.setType(Material.AIR);
    }

    /** Was schon zugefroren war (vor dieser Version), taut beim Laden des Chunks wieder auf. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (e.isNewChunk() || !stadtwelt(new Location(e.getWorld(), 0, 0, 0))) return;
        org.bukkit.Chunk c = e.getChunk();
        int bx = c.getX() << 4;
        int bz = c.getZ() << 4;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                Block b = e.getWorld().getHighestBlockAt(bx + x, bz + z, HeightMap.MOTION_BLOCKING);
                if (b.getType() == Material.ICE) b.setType(Material.WATER, false);
            }
        }
    }

    private void hinweis(Player p, String text) {
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.get(p.getUniqueId());
        if (vorher != null && jetzt - vorher < 2500) return;
        letzterHinweis.put(p.getUniqueId(), jetzt);
        p.sendActionBar(Component.text(text, HINWEIS));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || !stadtwelt(b.getLocation())) return;
        if (e.getAction() == Action.PHYSICAL) {
            if (b.getType() == Material.FARMLAND) e.setUseInteractedBlock(Event.Result.DENY);
            return;
        }
        Player p = e.getPlayer();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || darf(p, b.getLocation())) return;
        if (oeffentlich.test(b)) return;
        ItemStack item = e.getItem();
        boolean luke = Tag.WOODEN_TRAPDOORS.isTagged(b.getType()) && !gasse.test(b.getWorld()) && staedte.imInnenraum(b.getLocation());
        if (!luke && fuerGaesteGesperrt(b)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            // Wer trinkt, isst oder liest, meint nicht das Fass dahinter. Die zweite Hand fragt nur noch einmal nach
            if (e.getHand() == EquipmentSlot.HAND && !fuerSich(item)) erlaubt(p, b.getLocation());
        }
        if (item != null && veraendert(item.getType())) {
            e.setUseItemInHand(Event.Result.DENY);
            // Mit der Schaufel in der Hand durch eine Tür: Da geht es um die Tür, nicht um die Schaufel
            if (p.isSneaking() || !fuerAlle(b.getType())) erlaubt(p, b.getLocation());
        }
    }

    /** Essen, Trinken und Lesen: Das tut man für sich, egal, worauf man dabei schaut. */
    private static boolean fuerSich(ItemStack item) {
        return item != null && (item.getType() == Material.WRITTEN_BOOK || item.hasData(DataComponentTypes.CONSUMABLE));
    }

    /** Türen, Tore, Klingeln und Werkbänke dürfen alle benutzen. */
    private static boolean fuerAlle(Material t) {
        return Tag.DOORS.isTagged(t) || Tag.FENCE_GATES.isTagged(t) || t == Material.BELL || t == Material.CRAFTING_TABLE;
    }

    /**
     * Tut der Block bei einem Rechtsklick selbst etwas? Türen, Truhen, Betten, Schilder, Schalter und Werkbänke gehen
     * dem vor, was man gerade in der Hand hält (außer beim Schleichen), wie bei gewöhnlichen Gegenständen auch.
     */
    public static boolean reagiert(Block b) {
        Material t = b.getType();
        if (fuerAlle(t) || Tag.ALL_SIGNS.isTagged(t) || Tag.ANVIL.isTagged(t)) return true;
        BlockData d = b.getBlockData();
        if (d instanceof Openable || d instanceof Switch || d instanceof Bed || d instanceof Repeater
                || d instanceof Comparator || d instanceof NoteBlock) {
            return true;
        }
        return switch (t) {
            case ENDER_CHEST, ENCHANTING_TABLE, BEACON, SMITHING_TABLE, LOOM, CARTOGRAPHY_TABLE, GRINDSTONE,
                 STONECUTTER, DAYLIGHT_DETECTOR -> true;
            default -> b.getState(false) instanceof BlockInventoryHolder;
        };
    }

    /**
     * Blöcke, die Gäste nicht benutzen dürfen: Truhen, Schalter, Blumentöpfe … Türen und Tore schon
     * (und im Haus die Holzluken zum Dachboden und Keller).
     */
    static boolean fuerGaesteGesperrt(Block b) {
        Material t = b.getType();
        if (fuerAlle(t)) return false;
        if (b.getState(false) instanceof TileState) return true;
        BlockData d = b.getBlockData();
        if (d instanceof Openable || d instanceof Switch || d instanceof Powerable || d instanceof Repeater
                || d instanceof Comparator || d instanceof NoteBlock || d instanceof Cake || d instanceof Lightable) {
            return true;
        }
        return Tag.FLOWER_POTS.isTagged(t) || Tag.CAULDRONS.isTagged(t) || Tag.ANVIL.isTagged(t)
                || t == Material.COMPOSTER || t == Material.DRAGON_EGG || t == Material.RESPAWN_ANCHOR;
    }

    /** Gegenstände, die beim Benutzen auf einem Block die Welt verändern. */
    static boolean veraendert(Material m) {
        String n = m.name();
        return Tag.ITEMS_HOES.isTagged(m) || Tag.ITEMS_SHOVELS.isTagged(m) || Tag.ITEMS_AXES.isTagged(m)
                || m == Material.FLINT_AND_STEEL || m == Material.FIRE_CHARGE || m == Material.BONE_MEAL
                || m == Material.ARMOR_STAND || m == Material.ITEM_FRAME || m == Material.GLOW_ITEM_FRAME
                || m == Material.PAINTING || m == Material.END_CRYSTAL || m == Material.BRUSH || m == Material.HONEYCOMB
                || m == Material.SHEARS || n.endsWith("_SPAWN_EGG") || n.endsWith("MINECART") || n.endsWith("BUCKET");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        Entity t = e.getRightClicked();
        if (!stadtwelt(t.getLocation()) || eigeneFigur.test(t) || t instanceof Player) return;
        if (!erlaubt(e.getPlayer(), t.getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (stadtwelt(e.getRightClicked().getLocation()) && !erlaubt(e.getPlayer(), e.getRightClicked().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Hanging h = e.getEntity();
        if (!stadtwelt(h.getLocation())) return;
        Player p = spieler(e.getRemover());
        if (p == null) {
            e.setCancelled(true);
        } else if (!erlaubt(p, h.getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent e) {
        if (e.getPlayer() != null && stadtwelt(e.getEntity().getLocation()) && !erlaubt(e.getPlayer(), e.getEntity().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity opfer = e.getEntity();
        if (!stadtwelt(opfer.getLocation()) || opfer instanceof Player || eigeneFigur.test(opfer)) return;
        Player p = spieler(e.getDamager());
        if (p != null && !erlaubt(p, opfer.getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicle(VehicleDestroyEvent e) {
        Player p = spieler(e.getAttacker());
        if (p != null && stadtwelt(e.getVehicle().getLocation()) && !erlaubt(p, e.getVehicle().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent e) {
        if (e.getPlayer() != null && stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSign(SignChangeEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLectern(PlayerTakeLecternBookEvent e) {
        if (stadtwelt(e.getLectern().getLocation()) && !erlaubt(e.getPlayer(), e.getLectern().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent e) {
        if (!stadtwelt(e.getBlock().getLocation())) return;
        if (e.getEntity() instanceof Player p) {
            if (!erlaubt(p, e.getBlock().getLocation())) e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (!stadtwelt(e.getBlock().getLocation())) return;
        if (e.getPlayer() == null || !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (stadtwelt(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        if (stadtwelt(e.getLocation())) e.blockList().clear();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (stadtwelt(e.getBlock().getLocation())) e.blockList().clear();
    }

    private static Player spieler(Entity e) {
        if (e instanceof Player p) return p;
        if (e instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    /** Für Tests und andere Dienste: gibt es zu diesem Ort eine Stadt? */
    public Optional<Stadt> stadtBei(Location l) {
        return staedte.stadtBei(l);
    }
}
