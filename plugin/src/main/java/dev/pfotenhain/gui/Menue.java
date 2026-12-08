package dev.pfotenhain.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Ein Kisten-Menü (funktioniert auch auf Bedrock über Geyser). Klicks auf Knöpfe lösen Aktionen aus,
 * "freie" Felder darf der Spieler selbst befüllen (z. B. die Verkaufskiste).
 */
public class Menue implements InventoryHolder {

    private final Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> aktionen = new HashMap<>();
    private final Set<Integer> frei = new HashSet<>();
    private Runnable beimSchliessen = () -> { };
    private Runnable beiAenderung = () -> { };

    public Menue(int reihen, Component titel) {
        this.inventory = Bukkit.createInventory(this, reihen * 9, titel);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void set(int slot, ItemStack item, Consumer<InventoryClickEvent> aktion) {
        inventory.setItem(slot, item);
        if (aktion == null) aktionen.remove(slot);
        else aktionen.put(slot, aktion);
    }

    public void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    public void frei(int von, int bis) {
        for (int i = von; i <= bis; i++) frei.add(i);
    }

    public boolean istFrei(int slot) {
        return frei.contains(slot);
    }

    public boolean hatFreieFelder() {
        return !frei.isEmpty();
    }

    public Set<Integer> freieFelder() {
        return frei;
    }

    public void beimSchliessen(Runnable r) {
        this.beimSchliessen = r;
    }

    public void beiAenderung(Runnable r) {
        this.beiAenderung = r;
    }

    public void oeffnen(Player p) {
        p.openInventory(inventory);
    }

    void klick(int slot, InventoryClickEvent e) {
        Consumer<InventoryClickEvent> a = aktionen.get(slot);
        if (a != null) a.accept(e);
    }

    void geschlossen() {
        beimSchliessen.run();
    }

    void geaendert() {
        beiAenderung.run();
    }
}
