package dev.pfotenhain.stadt;

import dev.pfotenhain.PfotenhainConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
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
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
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
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Grundstücksschutz in der Stadtwelt: Bauen, Graben, Truhen und Rahmen nur für Besitzer, Freunde
 * und die Verwaltung. Gäste dürfen herumlaufen, Türen öffnen, angeln und Insekten fangen.
 * In der Lindengasse, die allen gehört, und auf der Wolkeninsel verändert nur die Verwaltung etwas.
 */
public final class StadtSchutz implements Listener {

    private static final TextColor HINWEIS = TextColor.color(0xC9A27E);

    private final StadtService staedte;
    private final Predicate<org.bukkit.World> gasse;
    private final Predicate<Entity> eigeneFigur;
    private final Predicate<Block> oeffentlich;
    private final Map<UUID, Long> letzterHinweis = new HashMap<>();

    /**
     * @param gasse       die gemeinsamen Welten (Lindengasse, Wolkeninsel)
     * @param eigeneFigur Figuren und Insekten des Plugins, die nicht geschützt werden müssen
     * @param oeffentlich Blöcke, die alle anklicken dürfen (Stadttafel, Spendenkasse)
     */
    public StadtSchutz(StadtService staedte, Predicate<org.bukkit.World> gasse, Predicate<Entity> eigeneFigur,
                       Predicate<Block> oeffentlich) {
        this.staedte = staedte;
        this.gasse = gasse;
        this.eigeneFigur = eigeneFigur;
        this.oeffentlich = oeffentlich;
    }

    private boolean darf(Player p, Location l) {
        return gasse.test(l.getWorld()) ? p.hasPermission(StadtService.ADMIN) : staedte.darfBauen(p, l);
    }

    private boolean erlaubt(Player p, Location l) {
        if (darf(p, l)) return true;
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.get(p.getUniqueId());
        if (vorher == null || jetzt - vorher > 2500) {
            letzterHinweis.put(p.getUniqueId(), jetzt);
            if (gasse.test(l.getWorld()) && PfotenhainConfig.INSEL_WELT.equals(l.getWorld().getName())) {
                p.sendActionBar(Component.text("Die Wolkeninsel bleibt, wie sie ist. Greta passt gut auf sie auf.", HINWEIS));
            } else if (gasse.test(l.getWorld())) {
                p.sendActionBar(Component.text("Die Lindengasse gehört allen. Hier bleibt alles, wie es ist.", HINWEIS));
            } else if (staedte.aufGrundstueck(l)) {
                p.sendActionBar(Component.text("Das ist das Grundstück eines Nachbarn. Hier bleibt alles, wie es ist.", HINWEIS));
            } else {
                String wer = staedte.stadtBei(l).map(s -> s.besitzerName() + " und Freunde").orElse("die Verwaltung");
                p.sendActionBar(Component.text("Hier dürfen nur " + wer + " etwas verändern.", HINWEIS));
            }
        }
        return false;
    }

    private boolean stadtwelt(Location l) {
        return l != null && (staedte.istStadtwelt(l.getWorld()) || gasse.test(l.getWorld()));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (stadtwelt(e.getBlock().getLocation()) && !erlaubt(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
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
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || darf(e.getPlayer(), b.getLocation())) return;
        if (oeffentlich.test(b)) return;
        boolean luke = Tag.WOODEN_TRAPDOORS.isTagged(b.getType()) && !gasse.test(b.getWorld()) && staedte.imInnenraum(b.getLocation());
        if (!luke && fuerGaesteGesperrt(b)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            erlaubt(e.getPlayer(), b.getLocation());
        }
        ItemStack item = e.getItem();
        if (item != null && veraendert(item.getType())) {
            e.setUseItemInHand(Event.Result.DENY);
            erlaubt(e.getPlayer(), b.getLocation());
        }
    }

    /**
     * Blöcke, die Gäste nicht benutzen dürfen: Truhen, Schalter, Blumentöpfe … Türen und Tore schon
     * (und im Haus die Holzluken zum Dachboden und Keller).
     */
    static boolean fuerGaesteGesperrt(Block b) {
        Material t = b.getType();
        if (Tag.DOORS.isTagged(t) || Tag.FENCE_GATES.isTagged(t) || t == Material.BELL || t == Material.CRAFTING_TABLE) {
            return false;
        }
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
