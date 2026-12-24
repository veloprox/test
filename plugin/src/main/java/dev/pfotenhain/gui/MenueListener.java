package dev.pfotenhain.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Leitet Klicks in Pfotenhain-Menüs an die Knöpfe weiter und schützt alles, was kein freies Feld ist. */
public final class MenueListener implements Listener {

    private final Plugin plugin;

    public MenueListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof Menue m)) return;
        int raw = e.getRawSlot();
        boolean oben = raw >= 0 && raw < top.getSize();
        if (!m.hatFreieFelder()) {
            e.setCancelled(true);
            if (oben && e.getWhoClicked() instanceof Player) m.klick(raw, e);
            return;
        }
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
            return;
        }
        if (oben) {
            if (m.istFrei(raw)) {
                spaeter(m);
            } else {
                e.setCancelled(true);
                m.klick(raw, e);
            }
        } else {
            // eigenes Inventar: frei. Shift-Klick verteilen wir selbst, Minecraft nähme auch leere Felder, die keine sind
            if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && e.getCurrentItem() != null) {
                e.setCancelled(true);
                ItemStack st = e.getCurrentItem();
                e.setCurrentItem(st.asQuantity(m.einlegen(st)));
            }
            spaeter(m);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof Menue m)) return;
        for (int raw : e.getRawSlots()) {
            if (raw < top.getSize() && !m.istFrei(raw)) {
                e.setCancelled(true);
                return;
            }
        }
        spaeter(m);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menue m) m.geschlossen(e.getInventory());
    }

    private void spaeter(Menue m) {
        Bukkit.getScheduler().runTask(plugin, m::geaendert);
    }
}
