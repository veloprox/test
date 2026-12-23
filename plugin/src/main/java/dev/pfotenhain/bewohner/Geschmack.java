package dev.pfotenhain.bewohner;

import dev.pfotenhain.item.ItemDef;

import java.util.Map;
import java.util.Set;

/**
 * Wie ein Geschenk ankommt: Jeder Gegenstand gehört zu einer Art (Blume, Essen, Fisch …), jeder
 * Charakter mag manche Arten besonders und andere gar nicht. Wertvolles freut alle ein bisschen mehr.
 */
public final class Geschmack {

    public enum Art {
        FISCH, INSEKT, FOSSIL, BLUME, ESSEN, SCHMUCK, MUSIK, STOFF, PFLANZE, WERKZEUG, BAU, MOEBEL, MUELL, KURIOS,
        ACCESSOIRE, SONSTIGES
    }

    /** Wie sehr sich jemand freut; {@code punkte} zählen für die Freundschaft. */
    public enum Reaktion {
        TOLL(3), GUT(2), NAJA(1), BAEH(0);

        public final int punkte;

        Reaktion(int punkte) {
            this.punkte = punkte;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final Set<String> BLUMEN = Set.of("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
            "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley",
            "torchflower", "sunflower", "lilac", "rose_bush", "peony", "pitcher_plant", "pink_petals", "wildflowers",
            "spore_blossom", "cactus_flower", "open_eyeblossom", "closed_eyeblossom");
    private static final Set<String> ESSEN = Set.of("apple", "golden_apple", "enchanted_golden_apple", "bread", "cookie",
            "cake", "pumpkin_pie", "melon_slice", "sweet_berries", "glow_berries", "honey_bottle", "baked_potato", "carrot",
            "golden_carrot", "potato", "beetroot", "mushroom_stew", "rabbit_stew", "beetroot_soup", "dried_kelp",
            "cooked_cod", "cooked_salmon", "cooked_beef", "cooked_porkchop", "cooked_chicken", "cooked_mutton",
            "cooked_rabbit", "milk_bucket", "sugar", "honeycomb", "chorus_fruit");
    private static final Set<String> FISCHE = Set.of("cod", "salmon", "tropical_fish", "pufferfish");
    private static final Set<String> MUELL = Set.of("rotten_flesh", "poisonous_potato", "spider_eye", "bone", "dirt",
            "coarse_dirt", "gravel", "cobblestone", "stick", "kelp", "flint", "dead_bush");
    private static final Set<String> PFLANZEN = Set.of("fern", "large_fern", "short_grass", "tall_grass", "bamboo",
            "sugar_cane", "cactus", "vine", "lily_pad", "moss_block", "azalea", "flowering_azalea", "big_dripleaf",
            "small_dripleaf", "sea_pickle", "seagrass", "glow_lichen", "cocoa_beans", "bush", "firefly_bush", "leaf_litter");
    private static final Set<String> MUSIK = Set.of("note_block", "jukebox", "goat_horn", "bell", "disc_fragment_5");
    private static final Set<String> WERKZEUG = Set.of("fishing_rod", "shears", "flint_and_steel", "brush", "spyglass",
            "compass", "clock", "bow", "crossbow", "trident", "mace", "shield");
    private static final Map<String, Integer> SCHMUCK = Map.ofEntries(Map.entry("diamond", 2), Map.entry("emerald", 2),
            Map.entry("heart_of_the_sea", 2), Map.entry("echo_shard", 2), Map.entry("nautilus_shell", 1),
            Map.entry("amethyst_shard", 1), Map.entry("gold_ingot", 1), Map.entry("gold_nugget", 0),
            Map.entry("lapis_lazuli", 0), Map.entry("quartz", 0), Map.entry("prismarine_crystals", 1),
            Map.entry("prismarine_shard", 0), Map.entry("copper_ingot", 0), Map.entry("diamond_block", 2),
            Map.entry("emerald_block", 2), Map.entry("gold_block", 2), Map.entry("amethyst_cluster", 1));
    private static final Map<String, Integer> WERT = Map.ofEntries(Map.entry("golden_apple", 2),
            Map.entry("enchanted_golden_apple", 2), Map.entry("cake", 1), Map.entry("golden_carrot", 1),
            Map.entry("jukebox", 1), Map.entry("bell", 1), Map.entry("trident", 2), Map.entry("mace", 2),
            Map.entry("heart_of_the_sea", 2), Map.entry("pumpkin_pie", 1), Map.entry("honey_bottle", 1));
    private static final String[] BAU_ENDEN = {"_planks", "_log", "_wood", "_stem", "_bricks", "_stairs", "_slab", "_wall",
            "_fence", "_fence_gate", "_door", "_trapdoor", "_glass", "_glass_pane", "_terracotta", "_concrete",
            "_concrete_powder", "_tiles", "_lantern", "_torch", "_sign", "_hanging_sign", "_shelf", "_chain", "_bars"};
    private static final Set<String> BAU = Set.of("stone", "bricks", "glass", "terracotta", "lantern", "torch", "chest",
            "barrel", "bookshelf", "lectern", "crafting_table", "furnace", "campfire", "ladder", "loom", "flower_pot",
            "painting", "item_frame", "candle", "deepslate", "andesite", "granite", "diorite", "sandstone", "mud_bricks",
            "smooth_stone", "calcite", "tuff", "iron_chain", "iron_bars", "scaffolding");

    private Geschmack() {
    }

    /** Art eines Gegenstands von Pfotenhain. */
    public static Art art(ItemDef def) {
        return switch (def.gruppe()) {
            case FISCH -> Art.FISCH;
            case INSEKT -> Art.INSEKT;
            case FOSSIL -> Art.FOSSIL;
            case WERKZEUG -> Art.WERKZEUG;
            case MOEBEL -> Art.MOEBEL;
            case ESSEN, GETRAENK -> Art.ESSEN; // Honig und Getränke aus der Lindengasse
            case OBST -> Art.ESSEN; // von den Obstbäumen, aber keine besondere Leckerei
            case KURIOS -> Art.KURIOS; // Zaras „fast echte“ Fundstücke
            case ACCESSOIRE -> Art.ACCESSOIRE; // Hüte, Brillen und Ohrenreifen aus Sashas Atelier
            case KRAM -> def.id().startsWith("fossil") ? Art.FOSSIL : Art.MUELL;
            case TAPETE -> Art.MOEBEL; // Tapeten und Böden von Bruno gehören zur Einrichtung
            case GUI -> Art.SONSTIGES;
        };
    }

    /**
     * Eigene Sachen, die es nirgends zu kaufen gibt: Gießkanne, Bauschild und Wilmas Kürbissamen. Die nimmt
     * niemand als Geschenk an, sonst fehlen sie nachher.
     */
    public static boolean unverschenkbar(ItemDef def) {
        return def.preis() <= 0 && (def.gruppe() == ItemDef.Gruppe.WERKZEUG || def.id().equals("riesenkuerbis_samen"));
    }

    /** Art eines Minecraft-Gegenstands, z. B. "poppy" oder "minecraft:poppy". */
    public static Art art(String material) {
        String m = material.startsWith("minecraft:") ? material.substring(10) : material.toLowerCase(java.util.Locale.ROOT);
        if (BLUMEN.contains(m)) return Art.BLUME;
        if (FISCHE.contains(m)) return Art.FISCH;
        if (ESSEN.contains(m)) return Art.ESSEN;
        if (MUELL.contains(m)) return Art.MUELL;
        if (SCHMUCK.containsKey(m)) return Art.SCHMUCK;
        if (m.startsWith("music_disc_") || MUSIK.contains(m)) return Art.MUSIK;
        if (m.endsWith("_wool") || m.endsWith("_carpet") || m.endsWith("_banner") || m.endsWith("_bed")
                || m.equals("string") || m.equals("leather") || m.endsWith("_dye")) {
            return Art.STOFF;
        }
        if (m.endsWith("_sapling") || m.endsWith("_seeds") || m.endsWith("_propagule") || m.endsWith("_leaves")
                || PFLANZEN.contains(m)) {
            return Art.PFLANZE;
        }
        if (m.endsWith("_shovel") || m.endsWith("_pickaxe") || m.endsWith("_axe") || m.endsWith("_hoe")
                || m.endsWith("_sword") || WERKZEUG.contains(m)) {
            return Art.WERKZEUG;
        }
        if (BAU.contains(m)) return Art.BAU;
        for (String ende : BAU_ENDEN) {
            if (m.endsWith(ende)) return Art.BAU;
        }
        return Art.SONSTIGES;
    }

    /**
     * Extra-Freude für Wertvolles: 0, 1 oder 2. Leckereien aus der Lindengasse (Honig, Getränke) freuen
     * alle ein bisschen mehr, wie ein Glas Honig aus Minecraft.
     */
    public static int wert(ItemDef def) {
        int w = def.preis() >= 4000 ? 2 : def.preis() >= 1000 ? 1 : 0;
        boolean leckerei = def.gruppe() == ItemDef.Gruppe.ESSEN || def.gruppe() == ItemDef.Gruppe.GETRAENK;
        return leckerei ? Math.max(1, w) : w;
    }

    public static int wert(String material) {
        String m = material.startsWith("minecraft:") ? material.substring(10) : material.toLowerCase(java.util.Locale.ROOT);
        if (m.startsWith("music_disc_")) return 2;
        if (m.startsWith("netherite_") || m.startsWith("diamond_")) return 2;
        if (m.startsWith("golden_") || m.startsWith("iron_")) return Math.max(1, WERT.getOrDefault(m, 1));
        return Math.max(WERT.getOrDefault(m, 0), SCHMUCK.getOrDefault(m, 0));
    }

    public static Reaktion bewerten(Charakter c, Art art, int wert) {
        int punkte = wert;
        if (c.mag().contains(art)) punkte += 2;
        else if (c.magNicht().contains(art)) punkte -= 2;
        if (art == Art.MUELL && !c.mag().contains(art)) punkte -= 1;
        return punkte >= 3 ? Reaktion.TOLL : punkte >= 1 ? Reaktion.GUT : punkte >= 0 ? Reaktion.NAJA : Reaktion.BAEH;
    }
}
