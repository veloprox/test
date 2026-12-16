package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Die Beläge der Pflasterkelle. Jeder Belag mischt ein paar Blöcke mit festem Gewicht; welcher an
 * einer Stelle liegt, hängt nur von der Stelle ab. So bleibt ein Weg beim zweiten Drüberlegen, wie er
 * ist, und sieht trotzdem nicht aus wie mit dem Lineal gezogen.
 */
public enum Belag {
    TRAMPELPFAD("trampelpfad", T.k("Trampelpfad"), a(Material.DIRT_PATH, 1)),
    KIESWEG("kiesweg", T.k("Kiesweg"), a(Material.GRAVEL, 1)),
    ERDWEG("erdweg", T.k("Erdweg"), a(Material.COARSE_DIRT, 65), a(Material.ROOTED_DIRT, 20), a(Material.PACKED_MUD, 15)),
    WALDWEG("waldweg", T.k("Waldweg"), a(Material.PODZOL, 60), a(Material.COARSE_DIRT, 25), a(Material.MOSS_BLOCK, 15)),
    KOPFSTEIN("kopfstein", T.k("Kopfsteinpflaster"),
            a(Material.COBBLESTONE, 70), a(Material.MOSSY_COBBLESTONE, 20), a(Material.ANDESITE, 10)),
    STEINPLATTEN("steinplatten", T.k("Steinplatten"),
            a(Material.STONE_BRICKS, 70), a(Material.CRACKED_STONE_BRICKS, 15), a(Material.MOSSY_STONE_BRICKS, 15)),
    ANDESIT("andesit", T.k("Andesitplatten"), a(Material.POLISHED_ANDESITE, 85), a(Material.ANDESITE, 15)),
    KLINKER("klinker", T.k("Klinker"), a(Material.BRICKS, 1)),
    LEHMZIEGEL("lehmziegel", T.k("Lehmziegel"), a(Material.MUD_BRICKS, 75), a(Material.PACKED_MUD, 25)),
    SANDSTEIN("sandstein", T.k("Sandsteinplatten"),
            a(Material.SMOOTH_SANDSTONE, 60), a(Material.SANDSTONE, 25), a(Material.CUT_SANDSTONE, 15)),
    SCHIEFER("schiefer", T.k("Schieferplatten"),
            a(Material.DEEPSLATE_TILES, 70), a(Material.CRACKED_DEEPSLATE_TILES, 15), a(Material.POLISHED_DEEPSLATE, 15)),
    HOLZBOHLEN("holzbohlen", T.k("Holzbohlen"), a(Material.SPRUCE_PLANKS, 1)),
    MOOS("moos", T.k("Moospolster"), a(Material.MOSS_BLOCK, 1)),
    RASEN("rasen", T.k("Rasen"), a(Material.GRASS_BLOCK, 1));

    /** Ein Block im Belag und wie oft er vorkommt (Gewicht, kein Prozentwert). */
    public record Anteil(Material block, int gewicht) {
    }

    /** Mit diesem Belag kommt eine neue Kelle aus dem Laden. */
    public static final Belag STANDARD = KOPFSTEIN;
    public static final int BREITE_MAX = 3;

    /** Natürlicher Boden, auf den die Kelle einen Weg legt (dazu alle Beläge, die lassen sich umlegen). */
    private static final Set<Material> NATUR = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.ROOTED_DIRT, Material.PODZOL, Material.MYCELIUM, Material.DIRT_PATH, Material.GRAVEL, Material.MUD,
            Material.PACKED_MUD, Material.MOSS_BLOCK, Material.SAND, Material.RED_SAND, Material.CLAY);
    /** Pflanzen ohne Blüte, die einem neuen Weg weichen (Blumen bleiben stehen). */
    private static final Set<Material> WEICH = EnumSet.of(Material.SHORT_GRASS, Material.TALL_GRASS, Material.FERN,
            Material.LARGE_FERN, Material.DEAD_BUSH, Material.SHORT_DRY_GRASS, Material.TALL_DRY_GRASS,
            Material.LEAF_LITTER, Material.SNOW, Material.BUSH, Material.MOSS_CARPET);
    private static final Set<Material> LUFT = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);
    /** Blöcke, die ohne Halt darunter herunterfallen. */
    private static final Set<Material> FALLEND = EnumSet.of(Material.GRAVEL, Material.SAND, Material.RED_SAND);
    private static final Set<Material> ALLE = EnumSet.noneOf(Material.class);

    static {
        for (Belag b : values()) for (Anteil a : b.anteile) ALLE.add(a.block());
    }

    private final String id;
    private final String deutsch;
    private final List<Anteil> anteile;
    private final int summe;

    Belag(String id, String deutsch, Anteil... anteile) {
        this.id = id;
        this.deutsch = deutsch;
        this.anteile = List.of(anteile);
        int s = 0;
        for (Anteil a : anteile) s += a.gewicht();
        this.summe = s;
    }

    private static Anteil a(Material m, int gewicht) {
        return new Anteil(m, gewicht);
    }

    public String id() {
        return id;
    }

    /** Der Name in der eingestellten Sprache. */
    public String anzeige() {
        return T.t(deutsch);
    }

    /** Der deutsche Name (Schlüssel der Übersetzung). */
    String deutsch() {
        return deutsch;
    }

    public List<Anteil> anteile() {
        return anteile;
    }

    /** Das Symbol im Menü: der häufigste Block. */
    public Material symbol() {
        return anteile.getFirst().block();
    }

    public boolean enthaelt(Material m) {
        for (Anteil a : anteile) if (a.block() == m) return true;
        return false;
    }

    /** Der Block dieses Belags an einer Stelle: immer derselbe für dieselbe Stelle. */
    public Material an(int x, int y, int z) {
        if (anteile.size() == 1) return anteile.getFirst().block();
        int h = streuung(x, y, z) % summe;
        for (Anteil a : anteile) {
            h -= a.gewicht();
            if (h < 0) return a.block();
        }
        return anteile.getLast().block();
    }

    /** Eine gleichmäßig gestreute, nicht negative Zahl für eine Stelle. */
    static int streuung(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return (int) (h & 0x7FFFFFFF);
    }

    public static Optional<Belag> von(String id) {
        if (id == null) return Optional.empty();
        for (Belag b : values()) if (b.id.equals(id)) return Optional.of(b);
        return Optional.empty();
    }

    /** Liegt hier Boden, auf den ein Weg darf? Natur und alles, was schon ein Belag ist. */
    public static boolean untergrund(Material m) {
        return NATUR.contains(m) || ALLE.contains(m);
    }

    /** Natürlicher Boden: Gras, Erde, Sand, Kies, Lehm, Moos. */
    public static boolean natur(Material m) {
        return NATUR.contains(m);
    }

    /**
     * Darf aus diesem Boden ein Weg werden? Nie, wenn er geschützt ist (Bauwerk, Tafel, Rathaus,
     * Gründungsbaum) oder gar kein Boden für Wege ist. Natürlicher Boden geht immer, anderer nur mit
     * einer der {@code ausnahmen}: noch der Boden, mit dem die Stadt entstanden ist, selbst gesetzt,
     * schon ein Weg der Kelle oder freies Bauen. Sonst könnte die Kelle Brücken, Dächer und Treppen
     * der Stadt überpflastern. Die Ausnahmen werden der Reihe nach und nur bei Bedarf gefragt.
     */
    public static boolean ersetzbar(Material boden, boolean geschuetzt, BooleanSupplier... ausnahmen) {
        if (geschuetzt || !untergrund(boden)) return false;
        if (NATUR.contains(boden)) return true;
        for (BooleanSupplier a : ausnahmen) if (a.getAsBoolean()) return true;
        return false;
    }

    /** Gehört der Block zu irgendeinem Belag? */
    public static boolean belagBlock(Material m) {
        return ALLE.contains(m);
    }

    /** Gras, Farn, Laub und Schnee weichen einem Weg; Blumen und alles andere nicht. */
    public static boolean weich(Material m) {
        return WEICH.contains(m);
    }

    /** Ist über dem Boden Platz für einen Weg (Luft oder etwas, das weicht)? */
    public static boolean frei(Material oben) {
        return LUFT.contains(oben) || WEICH.contains(oben);
    }

    public static boolean faellt(Material m) {
        return FALLEND.contains(m);
    }

    /**
     * Die Stellen eines Wegstücks quer zur Blickrichtung (als dx, dz): Breite 1 nur die Mitte, Breite 2
     * dazu die Stelle rechts, Breite 3 links und rechts. Die Mitte kommt immer zuerst.
     */
    public static List<int[]> quer(BlockFace blick, int breite) {
        // rechts von der Blickrichtung (im Uhrzeigersinn gedreht): Norden → Osten → Süden → Westen
        int rx = -blick.getModZ();
        int rz = blick.getModX();
        List<int[]> r = new ArrayList<>();
        r.add(new int[]{0, 0});
        int b = Math.clamp(breite, 1, BREITE_MAX);
        if (b >= 2) r.add(new int[]{rx, rz});
        if (b >= 3) r.add(new int[]{-rx, -rz});
        return r;
    }
}
