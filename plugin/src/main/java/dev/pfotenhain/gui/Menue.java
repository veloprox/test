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
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Ein Kisten-Menü (funktioniert auch auf Bedrock über Geyser). Klicks auf Knöpfe lösen Aktionen aus,
 * "freie" Felder darf der Spieler selbst befüllen (z. B. die Verkaufskiste).
 *
 * <p>Java-Spieler mit Paket sehen nur die benutzten Felder: Der Titel deckt die Kiste zu und zeichnet jedem Gegenstand
 * das Passende darunter ({@link Feldart}).
 */
public class Menue implements InventoryHolder {

    /** Macht, was oben im Menü steht: ein Namensschild samt den Feldern oder schlichten Text. */
    @FunctionalInterface
    public interface Titelgeber {

        Component titel(Player p, Menue m);
    }

    private static Titelgeber titelgeber = (p, m) -> Component.text(m.titel());

    /** Setzt das Plugin beim Start und nach dem Neuladen. */
    public static void titelgeber(Titelgeber t) {
        titelgeber = t;
    }

    private final String titel;
    private final String figur;
    private Inventory inventory;
    private Component kopf;
    private final Map<Integer, Consumer<InventoryClickEvent>> aktionen = new HashMap<>();
    private final Map<Integer, Feldart> arten = new HashMap<>();
    private final SortedSet<Integer> frei = new TreeSet<>();
    private Runnable beimSchliessen = () -> { };
    private Runnable beiAenderung = () -> { };

    /**
     * @param figur wem das Menü gehört (ID aus npcs.yml oder bewohner.yml): Schild und Kacheln haben die Farbe dieser
     *              Figur. null, wenn es zu niemandem gehört
     */
    public Menue(int reihen, String titel, String figur) {
        this.titel = titel;
        this.figur = figur;
        this.inventory = Bukkit.createInventory(this, reihen * 9);
    }

    /** Ab dem Öffnen das Inventar, das der Spieler sieht. */
    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public String titel() {
        return titel;
    }

    public String figur() {
        return figur;
    }

    public int reihen() {
        return inventory.getSize() / 9;
    }

    /** Legt etwas auf ein Feld; was darunter zu sehen ist, ergibt sich aus dem Gegenstand. */
    public void set(int slot, ItemStack item, Consumer<InventoryClickEvent> aktion) {
        set(null, slot, item, aktion);
    }

    public void set(int slot, ItemStack item) {
        set(null, slot, item, null);
    }

    /** Wie {@link #set(int, ItemStack, Consumer)}, aber mit bestimmter Art. */
    public void set(Feldart art, int slot, ItemStack item, Consumer<InventoryClickEvent> aktion) {
        inventory.setItem(slot, item);
        if (aktion == null) aktionen.remove(slot);
        else aktionen.put(slot, aktion);
        if (art == null) arten.remove(slot);
        else arten.put(slot, art);
    }

    public void set(Feldart art, int slot, ItemStack item) {
        set(art, slot, item, null);
    }

    /** Diese Felder sind auch leer zu sehen (Plätze in Briefkasten oder Musterheft). Vor dem Befüllen aufrufen. */
    public void mulden(int von, int bis) {
        for (int i = von; i <= bis; i++) set(Feldart.FELD, i, null, null);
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

    /** Die freien Felder, von oben links an. */
    public SortedSet<Integer> freieFelder() {
        return frei;
    }

    /**
     * Was auf den benutzten Feldern zu sehen ist; unbenutzte fehlen.
     *
     * @param symbol ID des Menüsymbols, null für alle anderen Gegenstände
     */
    public Map<Integer, Feldart> felder(Function<ItemStack, String> symbol) {
        Map<Integer, Feldart> out = new TreeMap<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack st = inventory.getItem(slot);
            if (frei.contains(slot)) out.put(slot, Feldart.FELD);
            else if (arten.containsKey(slot)) out.put(slot, arten.get(slot));
            else if (st != null && !st.isEmpty()) out.put(slot, Feldart.von(symbol.apply(st), aktionen.containsKey(slot)));
        }
        return out;
    }

    /**
     * Die Spalte eines Gegenstands in seiner Reihe, genau mittig: bis zu vier mit Lücke dazwischen, mehr dicht. Bei
     * sechs und acht bleibt nur die Mitte frei.
     *
     * @param i       Platz in der Reihe (ab 0)
     * @param inReihe wie viele in dieser Reihe stehen (1 bis 9)
     */
    public static int spalte(int i, int inReihe) {
        if (inReihe <= 4) return 4 - (inReihe - 1) + 2 * i;
        int halb = inReihe / 2;
        return 4 - halb + i + (inReihe % 2 == 0 && i >= halb ? 1 : 0);
    }

    public void beimSchliessen(Runnable r) {
        this.beimSchliessen = r;
    }

    public void beiAenderung(Runnable r) {
        this.beiAenderung = r;
    }

    /**
     * Öffnet das Menü. Ist es schon offen, geschieht nur etwas, wenn inzwischen andere Felder benutzt sind: Die zeichnet
     * der Titel, und den gibt es nur beim Öffnen neu.
     */
    public void oeffnen(Player p) {
        Component jetzt = titelgeber.titel(p, this);
        if (jetzt.equals(kopf) && inventory.equals(p.getOpenInventory().getTopInventory())) return;
        Inventory neu = Bukkit.createInventory(this, inventory.getSize(), jetzt);
        neu.setContents(inventory.getContents());
        inventory = neu;
        kopf = jetzt;
        p.openInventory(neu);
    }

    void klick(int slot, InventoryClickEvent e) {
        Consumer<InventoryClickEvent> a = aktionen.get(slot);
        if (a != null) a.accept(e);
    }

    /** Verteilt einen Stapel auf die freien Felder, erst zu gleichen, dann auf leere. @return wie viele übrig sind */
    int einlegen(ItemStack st) {
        int rest = st.getAmount();
        int hoechstens = Math.min(st.getMaxStackSize(), inventory.getMaxStackSize());
        for (boolean leere : new boolean[]{false, true}) {
            for (int slot : frei) {
                ItemStack da = inventory.getItem(slot);
                boolean leer = da == null || da.isEmpty();
                if (leer != leere || !leer && !da.isSimilar(st)) continue;
                int schon = leer ? 0 : da.getAmount();
                int n = Math.min(rest, hoechstens - schon);
                if (n <= 0) continue;
                inventory.setItem(slot, st.asQuantity(schon + n));
                rest -= n;
            }
        }
        return rest;
    }

    void geschlossen(Inventory zu) {
        if (zu.equals(inventory)) beimSchliessen.run(); // sonst hat oeffnen() es gerade durch ein neues ersetzt
    }

    void geaendert() {
        beiAenderung.run();
    }
}
