package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/**
 * Merkt sich unter jedem Weg der Pflasterkelle, was dort vorher lag, und welcher Block gelegt wurde.
 * Ein Linksklick mit der Kelle legt den alten Boden zurück. Gespeichert wird wie bei {@link Gesetzt}
 * im Chunk selbst, als eigener Bereich mit einem Eintrag je Block.
 *
 * <p>Ein Eintrag gilt nur, solange dort noch der gelegte Block liegt (ein Trampelpfad darf zu Erde
 * werden). Hat etwas anderes den Block ersetzt, etwa ein Bauprojekt, ist der Eintrag veraltet und
 * wird vergessen, statt den Bau zu überschreiben.
 */
public final class Wegboden {

    /** Was vorher lag (Block-Text wie "minecraft:grass_block[snowy=false]") und was gelegt wurde. */
    public record Eintrag(String original, Material gelegt) {

        /** Liegt dort noch, was die Kelle gelegt hat? */
        public boolean passt(Material jetzt) {
            return jetzt == gelegt || (gelegt == Material.DIRT_PATH && jetzt == Material.DIRT);
        }
    }

    private final Plugin plugin;
    private final NamespacedKey key;

    public Wegboden(Plugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "wegboden");
    }

    /** Der Eintrag für diesen Block, wenn er noch zum Block passt; veraltete werden dabei vergessen. */
    public Optional<Eintrag> eintrag(Block b) {
        PersistentDataContainer wege = b.getChunk().getPersistentDataContainer().get(key, PersistentDataType.TAG_CONTAINER);
        if (wege == null) return Optional.empty();
        Optional<Eintrag> e = lesen(wege.get(stelle(b), PersistentDataType.STRING));
        if (e.isPresent() && !e.get().passt(b.getType())) {
            vergessen(b);
            return Optional.empty();
        }
        return e;
    }

    public void merken(Block b, Eintrag e) {
        PersistentDataContainer chunk = b.getChunk().getPersistentDataContainer();
        PersistentDataContainer wege = chunk.get(key, PersistentDataType.TAG_CONTAINER);
        if (wege == null) wege = chunk.getAdapterContext().newPersistentDataContainer();
        wege.set(stelle(b), PersistentDataType.STRING, text(e));
        chunk.set(key, PersistentDataType.TAG_CONTAINER, wege);
    }

    public void vergessen(Block b) {
        PersistentDataContainer chunk = b.getChunk().getPersistentDataContainer();
        PersistentDataContainer wege = chunk.get(key, PersistentDataType.TAG_CONTAINER);
        if (wege == null) return;
        NamespacedKey k = stelle(b);
        if (!wege.has(k)) return;
        wege.remove(k);
        if (wege.isEmpty()) chunk.remove(key);
        else chunk.set(key, PersistentDataType.TAG_CONTAINER, wege);
    }

    private NamespacedKey stelle(Block b) {
        return new NamespacedKey(plugin, "w" + Gesetzt.packen(b.getX(), b.getY(), b.getZ()));
    }

    /** Der Block eines Block-Texts ("minecraft:grass_block[snowy=false]" → GRASS_BLOCK), sonst null. */
    static Material material(String blockText) {
        if (blockText == null) return null;
        int klammer = blockText.indexOf('[');
        return Material.matchMaterial(klammer < 0 ? blockText : blockText.substring(0, klammer));
    }

    static String text(Eintrag e) {
        return e.original() + "|" + e.gelegt().getKey().getKey();
    }

    static Optional<Eintrag> lesen(String s) {
        if (s == null) return Optional.empty();
        int i = s.lastIndexOf('|');
        if (i <= 0 || i == s.length() - 1) return Optional.empty();
        Material gelegt = Material.matchMaterial(s.substring(i + 1));
        if (gelegt == null) return Optional.empty();
        return Optional.of(new Eintrag(s.substring(0, i), gelegt));
    }
}
