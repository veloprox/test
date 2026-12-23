package dev.pfotenhain.item;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * Name und Tooltip eines Gegenstands, so wie er jetzt entstünde (siehe {@link Auffrischer}).
 *
 * @param name      der Name
 * @param zeilen    die Tooltip-Zeilen, oben beginnend
 * @param eigenname der Name steht wie vom Amboss im Gegenstand (Briefpapier) statt als Gegenstandsname
 */
public record Beschriftung(Component name, List<Component> zeilen, boolean eigenname) {

    public Beschriftung {
        zeilen = List.copyOf(zeilen);
    }

    public Beschriftung(Component name, List<Component> zeilen) {
        this(name, zeilen, false);
    }

    /** Schreibt Name und Tooltip in den Gegenstand. */
    public void schreiben(ItemMeta meta) {
        if (eigenname) meta.displayName(name);
        else meta.itemName(name);
        meta.lore(zeilen);
    }

    /** Steht im Gegenstand schon genau das? */
    boolean passt(ItemMeta meta) {
        Component bisher = eigenname ? meta.hasDisplayName() ? meta.displayName() : null
                : meta.hasItemName() ? meta.itemName() : null;
        return gleich(bisher, name) && gleich(meta.lore(), zeilen);
    }

    static boolean gleich(List<Component> a, List<Component> b) {
        List<Component> links = a == null ? List.of() : a;
        List<Component> rechts = b == null ? List.of() : b;
        if (links.size() != rechts.size()) return false;
        for (int i = 0; i < links.size(); i++) {
            if (!gleich(links.get(i), rechts.get(i))) return false;
        }
        return true;
    }

    /** Gleicher Text in gleichen Farben, egal wie er zusammengesetzt ist. */
    static boolean gleich(Component a, Component b) {
        return a == null || b == null ? a == b : a.compact().equals(b.compact());
    }
}
