package dev.pfotenhain.stadt;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;

/**
 * Merkt sich, welche Blöcke Spieler in einer Stadt selbst gesetzt haben. Draußen darf man nur diese
 * wieder abbauen; die Landschaft, die Häuser der Nachbarn und alles Gebaute der Stadt bleiben stehen.
 * Gespeichert wird im Chunk selbst (sortierte Zahlenliste im PersistentDataContainer), so wandert es
 * mit der Welt und braucht keine eigene Datei.
 */
public final class Gesetzt {

    private final NamespacedKey key;

    public Gesetzt(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "gesetzt");
    }

    /** Position im Chunk als eine Zahl: 4 Bit x, 4 Bit z, Rest y (mit Versatz, damit es positiv bleibt). */
    static int packen(int x, int y, int z) {
        return ((y + 2048) << 8) | ((z & 15) << 4) | (x & 15);
    }

    public boolean enthaelt(Block b) {
        int[] liste = liste(b.getChunk().getPersistentDataContainer());
        return Arrays.binarySearch(liste, packen(b.getX(), b.getY(), b.getZ())) >= 0;
    }

    public void merken(Block b) {
        PersistentDataContainer pdc = b.getChunk().getPersistentDataContainer();
        int[] liste = liste(pdc);
        int[] neu = einfuegen(liste, packen(b.getX(), b.getY(), b.getZ()));
        if (neu != liste) pdc.set(key, PersistentDataType.INTEGER_ARRAY, neu);
    }

    public void vergessen(Block b) {
        Chunk c = b.getChunk();
        PersistentDataContainer pdc = c.getPersistentDataContainer();
        int[] liste = liste(pdc);
        int[] neu = entfernen(liste, packen(b.getX(), b.getY(), b.getZ()));
        if (neu == liste) return;
        if (neu.length == 0) pdc.remove(key);
        else pdc.set(key, PersistentDataType.INTEGER_ARRAY, neu);
    }

    private int[] liste(PersistentDataContainer pdc) {
        int[] l = pdc.get(key, PersistentDataType.INTEGER_ARRAY);
        return l == null ? new int[0] : l;
    }

    /** Fügt den Wert sortiert ein; gibt dasselbe Feld zurück, wenn er schon drin ist. */
    static int[] einfuegen(int[] liste, int wert) {
        int i = Arrays.binarySearch(liste, wert);
        if (i >= 0) return liste;
        int an = -i - 1;
        int[] neu = new int[liste.length + 1];
        System.arraycopy(liste, 0, neu, 0, an);
        neu[an] = wert;
        System.arraycopy(liste, an, neu, an + 1, liste.length - an);
        return neu;
    }

    /** Entfernt den Wert; gibt dasselbe Feld zurück, wenn er nicht drin war. */
    static int[] entfernen(int[] liste, int wert) {
        int i = Arrays.binarySearch(liste, wert);
        if (i < 0) return liste;
        int[] neu = new int[liste.length - 1];
        System.arraycopy(liste, 0, neu, 0, i);
        System.arraycopy(liste, i + 1, neu, i, liste.length - i - 1);
        return neu;
    }
}
