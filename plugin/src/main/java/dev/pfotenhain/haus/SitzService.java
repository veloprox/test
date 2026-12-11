package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.T;
import io.papermc.paper.entity.LookAnchor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Hinsetzen: Rechtsklick mit leerer Hand auf eine untere Treppe oder Stufe (oder auf ein Möbel mit
 * Sitzfläche, siehe {@link #sitzen}), aufstehen mit Schleichen. Der Sitz ist ein unsichtbarer
 * Rüstungsständer ohne Größe (den kennt auch Bedrock über Geyser). Minecraft setzt Reiter so, dass sie
 * genau auf der Höhe des Reittiers sitzen; der Sitz steht deshalb auf der Sitzfläche.
 */
public final class SitzService implements Listener, Runnable {

    /** Wie weit man von der Treppe weg sein darf (Augen bis Blockmitte). */
    private static final double REICHWEITE = 3.5;
    private static final TextColor HINWEIS = TextColor.color(0xC9A27E);

    private final Plugin plugin;
    private final Predicate<World> erlaubt;
    private final Predicate<Player> beschaeftigt;
    private final NamespacedKey sitzKey;
    private final Map<UUID, Sitz> sitze = new HashMap<>();

    /**
     * @param platz   was besetzt ist: der Block einer Treppe oder ein Schlüssel für einen Möbelsitz
     * @param gueltig gibt es den Sitz noch? (Treppe abgebaut, Möbel weggeräumt)
     */
    private record Sitz(ArmorStand stand, Object platz, Location zurueck, BooleanSupplier gueltig) {
    }

    /**
     * @param erlaubt      Welten, in denen man sich setzen kann
     * @param beschaeftigt Spieler, die gerade nicht aufstehen oder sich setzen sollen (z. B. im Gespräch)
     */
    public SitzService(Plugin plugin, Predicate<World> erlaubt, Predicate<Player> beschaeftigt) {
        this.plugin = plugin;
        this.erlaubt = erlaubt;
        this.beschaeftigt = beschaeftigt;
        this.sitzKey = new NamespacedKey(plugin, "sitz");
    }

    /** Taugt dieser Block als Sitz? Untere Treppen und untere Stufen. */
    static boolean sitzflaeche(BlockData d) {
        if (d instanceof Stairs t) return t.getHalf() == Bisected.Half.BOTTOM;
        if (d instanceof Slab s) return s.getType() == Slab.Type.BOTTOM;
        return false;
    }

    /** Wohin man auf einer Treppe schaut: weg von der Lehne. Auf Stufen null (Blick bleibt). */
    static Float blickrichtung(BlockData d) {
        if (!(d instanceof Stairs t)) return null;
        BlockFace vorne = t.getFacing().getOppositeFace();
        return switch (vorne) {
            case SOUTH -> 0f;
            case WEST -> 90f;
            case NORTH -> 180f;
            case EAST -> -90f;
            default -> null;
        };
    }

    public boolean sitzt(Player p) {
        return sitze.containsKey(p.getUniqueId());
    }

    /** Ist das ein Sitz von uns? (Für den Schutz der Städte und das Aufräumen.) */
    public boolean istSitz(Entity e) {
        return e instanceof ArmorStand && e.getPersistentDataContainer().has(sitzKey, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKlick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        if (b == null || e.getItem() != null || p.isSneaking() || p.isInsideVehicle() || p.isGliding()) return;
        if (!erlaubt.test(b.getWorld()) || beschaeftigt.test(p) || sitzt(p)) return;
        BlockData d = b.getBlockData();
        if (!sitzflaeche(d)) return;
        if (p.getEyeLocation().distanceSquared(b.getLocation().add(0.5, 0.5, 0.5)) > REICHWEITE * REICHWEITE) return;
        if (!b.getRelative(BlockFace.UP).isPassable()) return;
        if (besetzt(b)) return;
        e.setCancelled(true);
        setzen(p, b.getLocation().add(0.5, 0.5, 0.5), blickrichtung(d), b, () -> sitzflaeche(b.getBlockData()));
    }

    /** Sitzt dort schon jemand? */
    public boolean besetzt(Object platz) {
        return sitze.values().stream().anyMatch(s -> s.platz().equals(platz));
    }

    /**
     * Setzt einen Spieler auf einen Möbelsitz.
     *
     * @param ort     Mitte der Sitzfläche
     * @param blick   Blickrichtung (yaw) im Sitzen
     * @param platz   Schlüssel des Sitzes (zwei Spieler können nicht auf demselben sitzen)
     * @param gueltig gibt es das Möbel noch?
     * @return false, wenn der Sitz besetzt ist oder der Spieler gerade nicht kann
     */
    public boolean sitzen(Player p, Location ort, float blick, Object platz, BooleanSupplier gueltig) {
        if (!erlaubt.test(ort.getWorld()) || beschaeftigt.test(p) || sitzt(p) || besetzt(platz)) return false;
        if (p.isInsideVehicle() || p.isGliding()) return false;
        return setzen(p, ort, blick, platz, gueltig);
    }

    private boolean setzen(Player p, Location sitz, Float blick, Object platz, BooleanSupplier gueltig) {
        Location ort = sitz.clone();
        ort.setYaw(blick != null ? blick : p.getLocation().getYaw());
        Location zurueck = p.getLocation();
        ArmorStand stand = ort.getWorld().spawn(ort, ArmorStand.class, a -> {
            a.setMarker(true);
            a.setInvisible(true);
            a.setGravity(false);
            a.setInvulnerable(true);
            a.setSilent(true);
            a.setPersistent(false);
            a.setBasePlate(false);
            a.setSmall(true);
            a.getPersistentDataContainer().set(sitzKey, PersistentDataType.BYTE, (byte) 1);
        });
        if (!stand.addPassenger(p)) {
            stand.remove();
            return false;
        }
        sitze.put(p.getUniqueId(), new Sitz(stand, platz, zurueck, gueltig));
        if (blick != null) {
            // auf Treppen nach vorn schauen, weg von der Lehne (Augen sitzend etwa 1 Block über dem Sitz)
            double rad = Math.toRadians(blick);
            p.lookAt(ort.getX() - Math.sin(rad) * 4, ort.getY() + 1.0, ort.getZ() + Math.cos(rad) * 4, LookAnchor.EYES);
        }
        p.sendActionBar(Component.text(T.t("Aufstehen: Schleichen"), HINWEIS));
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAbsteigen(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Sitz s = sitze.get(p.getUniqueId());
        if (s == null || !s.stand().equals(e.getDismounted())) return;
        if (e.isCancelled()) return;
        sitze.remove(p.getUniqueId());
        Location sitzOrt = s.stand().getLocation();
        Bukkit.getScheduler().runTask(plugin, () -> {
            s.stand().remove();
            if (!p.isOnline()) return;
            // Wer per Befehl oder Tür weggereist ist, bleibt, wo er ist; sonst zurück auf die Füße
            Location jetzt = p.getLocation();
            if (jetzt.getWorld().equals(sitzOrt.getWorld()) && jetzt.distanceSquared(sitzOrt) < 9) {
                Location ziel = s.zurueck().clone();
                ziel.setYaw(jetzt.getYaw());
                ziel.setPitch(jetzt.getPitch());
                p.teleport(ziel);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        aufstehen(e.getPlayer());
    }

    /** Steht sofort auf (Verlassen des Servers, Abschalten des Plugins). */
    public void aufstehen(Player p) {
        Sitz s = sitze.remove(p.getUniqueId());
        if (s == null) return;
        p.leaveVehicle();
        s.stand().remove();
        p.teleport(s.zurueck());
    }

    /** Alle, die auf einem dieser Plätze sitzen, stehen auf (z. B. weil das Möbel weggeräumt wird). */
    public void aufstehen(Predicate<Object> plaetze) {
        for (Map.Entry<UUID, Sitz> eintrag : Map.copyOf(sitze).entrySet()) {
            if (!plaetze.test(eintrag.getValue().platz())) continue;
            Player p = plugin.getServer().getPlayer(eintrag.getKey());
            if (p != null) {
                aufstehen(p);
            } else {
                sitze.remove(eintrag.getKey());
                eintrag.getValue().stand().remove();
            }
        }
    }

    /** Jede Sekunde: Ist der Sitz weg (abgebaut, Spieler abgestiegen), aufräumen. */
    @Override
    public void run() {
        for (Map.Entry<UUID, Sitz> eintrag : Map.copyOf(sitze).entrySet()) {
            Sitz s = eintrag.getValue();
            Player p = plugin.getServer().getPlayer(eintrag.getKey());
            boolean ok = p != null && s.stand().isValid() && s.stand().getPassengers().contains(p)
                    && s.gueltig().getAsBoolean();
            if (ok) continue;
            if (p != null) {
                aufstehen(p);
            } else {
                sitze.remove(eintrag.getKey());
                s.stand().remove();
            }
        }
    }

    /** Beim Abschalten: alle stehen auf. */
    public void alleAufstehen() {
        for (UUID id : Map.copyOf(sitze).keySet()) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) aufstehen(p);
        }
        sitze.values().forEach(s -> s.stand().remove());
        sitze.clear();
    }

}
