package dev.pfotenhain.item;

import dev.pfotenhain.gui.Menue;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Zieht alte Gegenstände nach. Name und Tooltip stehen fest im Gegenstand: Nach einem Sprachwechsel (oder
 * wenn sich in den Dateien ein Text, Preis oder eine Stapelgröße ändert) hießen die vorhandenen sonst weiter
 * wie früher und stapelten nicht mit neuen. Nachgezogen wird beim Beitreten (Inventar), beim Öffnen einer
 * Truhe und beim Aufheben; was in einem Brief steckt, beim Auspacken.
 */
public final class Auffrischer implements Listener {

    private final ItemFactory items;
    private final List<Function<ItemStack, Optional<Beschriftung>>> eigene = new ArrayList<>();

    public Auffrischer(ItemFactory items) {
        this.items = items;
    }

    /**
     * Für Gegenstände, deren Text von mehr abhängt als von ihrer ID (Schatzkarte, Porträt, Bauschild …).
     *
     * @param text ihre Beschriftung von heute, leer bei allen anderen Gegenständen
     */
    public void eigene(Function<ItemStack, Optional<Beschriftung>> text) {
        eigene.add(text);
    }

    /** Zieht einen Gegenstand nach. @return ob sich etwas geändert hat */
    public boolean auffrischen(ItemStack st) {
        if (st == null || st.isEmpty() || items.isGui(st)) return false;
        Optional<ItemDef> def = items.def(st);
        Beschriftung heute = eigene.stream().map(f -> f.apply(st)).flatMap(Optional::stream).findFirst()
                .or(() -> def.map(items::beschriftung)).orElse(null);
        if (heute == null) return false;
        ItemMeta meta = st.getItemMeta();
        boolean neu = !heute.passt(meta);
        if (neu) heute.schreiben(meta);
        if (def.isPresent() && items.form(meta, def.get(), st.getAmount())) neu = true;
        if (neu) st.setItemMeta(meta);
        return neu;
    }

    /** Zieht alles in einem Inventar nach. */
    public void auffrischen(Inventory inv) {
        ItemStack[] inhalt = inv.getContents();
        for (int i = 0; i < inhalt.length; i++) {
            if (auffrischen(inhalt[i])) inv.setItem(i, inhalt[i]);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        auffrischen(e.getPlayer().getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOeffnen(InventoryOpenEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menue)) auffrischen(e.getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAufheben(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        ItemStack st = e.getItem().getItemStack().clone();
        if (auffrischen(st)) e.getItem().setItemStack(st);
    }
}
