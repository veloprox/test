package dev.pfotenhain.stadt;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Was Spieler in Städten von vor 1.1 gebaut haben. Erst seit 1.1 merkt sich das Plugin, was jemand draußen
 * setzt ({@link Gesetzt}); in einer älteren Stadt ließe sich der eigene Zaun von früher sonst nie mehr
 * abbauen. Dort entscheidet deshalb der Vergleich mit dem Stadtplan: Steht an einer Stelle etwas, das dort
 * nicht entstanden ist und auch nicht zu einem Bau des Plugins gehört, hat es jemand gesetzt.
 *
 * <p>Boden zählt immer zur Landschaft (unter einem Zaun wird aus Gras von selbst Erde). Bäume wachsen nicht
 * Block für Block nach Plan: Bei Holz zählt, ob es an einem Baum hängt, bei Laub, ob es jemand gesetzt hat.
 */
public final class Altbestand {

    private static final Set<Material> LUFT = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);

    private final Function<Location, Optional<StadtService.Lage>> lage;
    private final BiPredicate<Stadt, Block> vomPlugin;
    private final Predicate<Block> obstbaum;
    private final Predicate<Block> baum;

    /**
     * @param lage      wo in welcher Stadt ein Ort liegt
     * @param vomPlugin Blöcke, die zu Haus oder Bahnhof der Stadt gehören (Bauwerke, Rathaus, Tafel, Möbel,
     *                  Briefkasten und Wege schützen sich selbst)
     * @param obstbaum  Stamm und Laub der Obstbäume
     * @param baum      Holz, das zu einem Baum gehört (gebautes Holz und alles andere nicht)
     */
    public Altbestand(Function<Location, Optional<StadtService.Lage>> lage, BiPredicate<Stadt, Block> vomPlugin,
                      Predicate<Block> obstbaum, Predicate<Block> baum) {
        this.lage = lage;
        this.vomPlugin = vomPlugin;
        this.obstbaum = obstbaum;
        this.baum = baum;
    }

    /** Hat den Block vermutlich jemand gesetzt, bevor sich das Plugin das gemerkt hat? */
    public boolean enthaelt(Block b) {
        StadtService.Lage g = lage.apply(b.getLocation()).orElse(null);
        if (g == null || g.stadt() == null || !g.imBereich() || g.layout().fassung() != StadtLayout.ALTE_FASSUNG) return false;
        // tief unter den Grundstücken liegen die Zimmer der Nachbarn
        if (Nachbarzimmer.inZimmerHoehe(b.getY())) return false;
        Material da = b.getType();
        if (!fremd(g.layout(), g.x(), b.getY(), g.z(), da)) return false;
        if (vomPlugin.test(g.stadt(), b) || obstbaum.test(b)) return false;
        if (b.getBlockData() instanceof Leaves laub) return laub.isPersistent();
        return !baum.test(b);
    }

    /** Steht bei (x, y, z), relativ zur Stadtmitte, etwas, das der Stadtplan dort nicht vorsieht? */
    static boolean fremd(StadtLayout l, int x, int y, int z, Material da) {
        if (LUFT.contains(da)) return false;
        // Zäune, Laternen und Treppen, aber auch Brückenbohlen auf Bodenhöhe
        if (l.stuecke(x, z).stream().anyMatch(s -> s.y() == y && material(s.block()) == da)) return false;
        int h = l.hoehe(x, z);
        if (y > h) return true;
        // in der Tiefe ist überall Stein; ein Beet ist gehackte Erde
        if (Belag.natur(da) || da == Material.FARMLAND || da == Material.BEDROCK || (da == Material.STONE && y < h)) return false;
        return da != material((y == h ? l.oben(x, z) : l.unter(x, z)).id);
    }

    /** Das Material zu einem Block-Text wie „minecraft:oak_stairs[facing=north]“. */
    static Material material(String block) {
        int k = block.indexOf('[');
        return Material.matchMaterial(k < 0 ? block : block.substring(0, k));
    }
}
