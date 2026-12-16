package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.plattform.Platform;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Stellt Tiere als {@link TierAnzeige} in die Welt (Insekten, Fische im Wasser, Fische an der Angel) und
 * kümmert sich um die Bedrock-Ersatzbilder: Die sieht nur, wer mit Bedrock spielt, sie lassen sich nicht
 * aufheben, nicht in Trichter saugen und verschmelzen nicht miteinander.
 */
public final class TierAnzeigen implements Listener {

    /** Bedrock zeichnet einen schwebenden Gegenstand ein Stück über seiner Position. */
    static final double ERSATZ_TIEFER = 0.18;

    private final Plugin plugin;
    private final ItemFactory items;
    private final Platform platform;
    private final Map<String, Kreaturmodell> modelle;
    private final NamespacedKey ersatzKey;
    private final Set<UUID> ersatz = new HashSet<>();

    /** @param modelle die 3D-Modelle; leer, wenn das Ressourcenpaket sie (noch) nicht hat */
    public TierAnzeigen(Plugin plugin, ItemFactory items, Platform platform, Map<String, Kreaturmodell> modelle) {
        this.plugin = plugin;
        this.items = items;
        this.platform = platform;
        this.modelle = Map.copyOf(modelle);
        this.ersatzKey = new NamespacedKey(plugin, "tier_ersatz");
    }

    /** Das 3D-Modell eines Tiers oder null. */
    public Kreaturmodell modell(String id) {
        return modelle.get(id);
    }

    public boolean hatModelle() {
        return !modelle.isEmpty();
    }

    /**
     * Ein Tier erscheint.
     *
     * @param lage    Lage des 3D-Modells (Kreaturlage); beim flachen Bild ohne Bedeutung
     * @param skala   Größe (Kreaturmodell.skalierung); beim flachen Bild die Kantenlänge in Blöcken
     * @param fassung Bewegungsbild (flug, rast, schwimmt, …)
     * @param extra   weitere Einstellungen der Anzeige (Helligkeit, Markierung, Sichtweite)
     */
    public TierAnzeige zeigen(String id, World w, double x, double y, double z, Quaternionf lage, float skala,
                              String fassung, Consumer<ItemDisplay> extra) {
        Kreaturmodell m = modell(id);
        String f = m == null ? fassung : m.fassung(fassung);
        Location ort = new Location(w, x, y, z, 0f, 0f);
        ItemDisplay d = w.spawn(ort, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            if (m != null) {
                e.setItemStack(bild(m, f));
                e.setTransformation(Kreaturlage.transformation(lage, skala));
            } else {
                e.setItemStack(items.create(id, 1));
                e.setBillboard(Display.Billboard.CENTER);
                e.setTransformation(flachTransformation(skala));
            }
            e.setViewRange(0.5f);
            extra.accept(e);
        });
        TierAnzeige a = new TierAnzeige(this, id, d, null, m, skala, f, lage);
        ersatzPruefen(a);
        return a;
    }

    /**
     * Sind Bedrock-Spieler in der Welt, bekommt die Anzeige ihren Ersatz (falls sie noch keinen hat); so sehen
     * auch später Dazugekommene die Tiere, die schon da waren.
     */
    public void ersatzPruefen(TierAnzeige a) {
        if (a.hatErsatz() || !a.gueltig()) return;
        World w = a.welt();
        List<Player> bedrock = w.getPlayers().stream().filter(platform::isBedrock).toList();
        if (bedrock.isEmpty()) return;
        Location l = a.ort();
        ItemStack st = items.create(a.id(), 1);
        // jeder Ersatz ist ein eigener Gegenstand, sonst verschmelzen zwei gleiche Tiere
        st.editMeta(meta -> meta.getPersistentDataContainer().set(ersatzKey, PersistentDataType.STRING,
                UUID.randomUUID().toString()));
        Item it = w.dropItem(new Location(w, l.getX(), l.getY() - ERSATZ_TIEFER, l.getZ()), st, e -> {
            e.setPersistent(false);
            e.setGravity(false);
            e.setVelocity(new Vector());
            e.setUnlimitedLifetime(true);
            e.setPickupDelay(Integer.MAX_VALUE);
            e.setCanMobPickup(false);
            e.setCanPlayerPickup(false);
            e.setInvulnerable(true);
            e.setVisibleByDefault(false);
            e.getPersistentDataContainer().set(ersatzKey, PersistentDataType.STRING, a.id());
        });
        ersatz.add(it.getUniqueId());
        for (Player p : bedrock) p.showEntity(plugin, it);
        a.ersatz(it);
    }

    /** Das Bild für eine Fassung des Modells. */
    ItemStack bild(Kreaturmodell m, String fassung) {
        return items.icon(m.modell(fassung), Component.empty(), List.of());
    }

    /** Das flache Bild, das sich zum Betrachter dreht (ohne wieGezeichnet sähe man es von hinten, gespiegelt). */
    static Transformation flachTransformation(float kante) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(kante, kante, kante), ItemFactory.wieGezeichnet());
    }

    void vergessen(Item it) {
        ersatz.remove(it.getUniqueId());
    }

    /** Ein Bedrock-Ersatzbild (auch eines, das ein Neustart übrig gelassen hat)? */
    public boolean istErsatz(Entity e) {
        return e.getPersistentDataContainer().has(ersatzKey, PersistentDataType.STRING);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        ersatzZeigen(e.getPlayer());
    }

    @EventHandler
    public void onWeltwechsel(PlayerChangedWorldEvent e) {
        ersatzZeigen(e.getPlayer());
    }

    private void ersatzZeigen(Player p) {
        if (!platform.isBedrock(p)) return;
        for (UUID u : ersatz) {
            Entity it = Bukkit.getEntity(u);
            if (it != null && it.getWorld() == p.getWorld()) p.showEntity(plugin, it);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAufheben(EntityPickupItemEvent e) {
        if (istErsatz(e.getItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onTrichter(InventoryPickupItemEvent e) {
        if (istErsatz(e.getItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onVerschmelzen(ItemMergeEvent e) {
        if (istErsatz(e.getEntity()) || istErsatz(e.getTarget())) e.setCancelled(true);
    }
}
