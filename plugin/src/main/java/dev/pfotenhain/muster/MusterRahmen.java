package dev.pfotenhain.muster;

import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemFrame;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Steckt eine Muster-Karte in einem Rahmen, wird der Rahmen unsichtbar: Das Muster liegt dann wie
 * aufgemalt an der Wand oder auf dem Boden, und durchsichtige Punkte zeigen, was dahinter ist. Wer beim
 * Einsetzen schleicht, behält den Rahmen. Ist die Karte wieder draußen, kommt der Rahmen zurück.
 * Rahmen, die schon vorher unsichtbar waren (etwa von Admins), bleiben, wie sie sind.
 */
public final class MusterRahmen implements Listener {

    /** Was mit einem Rahmen passieren soll. */
    enum Schritt { NICHTS, VERSTECKEN, ZEIGEN }

    private final Plugin plugin;
    private final NamespacedKey keyMuster;
    private final NamespacedKey keyVersteckt;

    public MusterRahmen(Plugin plugin) {
        this.plugin = plugin;
        this.keyMuster = new NamespacedKey(plugin, "muster");
        this.keyVersteckt = new NamespacedKey(plugin, "muster_rahmen");
    }

    /**
     * @param muster     steckt jetzt eine Muster-Karte im Rahmen?
     * @param sichtbar   ist der Rahmen gerade sichtbar?
     * @param vonUns     haben wir ihn versteckt?
     * @param verstecken soll er versteckt werden (Karte eingesetzt, ohne zu schleichen)?
     */
    static Schritt schritt(boolean muster, boolean sichtbar, boolean vonUns, boolean verstecken) {
        if (verstecken && muster && sichtbar) return Schritt.VERSTECKEN;
        if (!muster && vonUns && !sichtbar) return Schritt.ZEIGEN;
        return Schritt.NICHTS;
    }

    boolean istMuster(ItemStack st) {
        return st != null && st.getType() == Material.FILLED_MAP && st.hasItemMeta()
                && st.getItemMeta().getPersistentDataContainer().has(keyMuster, PersistentDataType.INTEGER);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onWechsel(PlayerItemFrameChangeEvent e) {
        switch (e.getAction()) {
            case PLACE -> spaeter(e.getItemFrame(), istMuster(e.getItemStack()) && !e.getPlayer().isSneaking());
            case REMOVE -> spaeter(e.getItemFrame(), false);
            default -> { }
        }
    }

    /** Pfeile und andere Treffer werfen die Karte auch heraus. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onSchaden(EntityDamageEvent e) {
        if (e.getEntity() instanceof ItemFrame f && vonUns(f)) spaeter(f, false);
    }

    /** Erst im nächsten Tick nachsehen, wenn der Rahmen seinen neuen Inhalt hat. */
    private void spaeter(ItemFrame f, boolean verstecken) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!f.isValid()) return;
            switch (schritt(istMuster(f.getItem()), f.isVisible(), vonUns(f), verstecken)) {
                case VERSTECKEN -> {
                    f.setVisible(false);
                    f.getPersistentDataContainer().set(keyVersteckt, PersistentDataType.BYTE, (byte) 1);
                }
                case ZEIGEN -> {
                    f.setVisible(true);
                    f.getPersistentDataContainer().remove(keyVersteckt);
                }
                case NICHTS -> { }
            }
        });
    }

    private boolean vonUns(ItemFrame f) {
        return f.getPersistentDataContainer().has(keyVersteckt, PersistentDataType.BYTE);
    }
}
