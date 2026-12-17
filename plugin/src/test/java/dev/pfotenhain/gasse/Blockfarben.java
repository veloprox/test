package dev.pfotenhain.gasse;

import java.util.LinkedHashMap;
import java.util.Map;

/** Ungefähre Farben von Minecraft-Blöcken für Vorschaubilder (nur Tests). */
final class Blockfarben {

    private static final Map<String, Integer> GENAU = new LinkedHashMap<>();
    private static final String[][] FARBSTOFFE = {
            {"white", "F0EFEA"}, {"orange", "E7802A"}, {"magenta", "BE54C0"}, {"light_blue", "4FB5DA"},
            {"yellow", "F4CB3A"}, {"lime", "77BF2E"}, {"pink", "EE95AE"}, {"gray", "4B5156"},
            {"light_gray", "9C9C96"}, {"cyan", "178A8F"}, {"purple", "7A30AB"}, {"blue", "39409E"},
            {"brown", "7A4E2D"}, {"green", "556E1C"}, {"red", "A8302A"}, {"black", "1E1E22"}};

    static {
        Object[][] t = {
                {"grass_block", 0x6DA04A}, {"short_grass", 0x7DB257}, {"tall_grass", 0x7DB257}, {"fern", 0x5E9446},
                {"dirt", 0x86603E}, {"coarse_dirt", 0x775840}, {"rooted_dirt", 0x8E6A4A}, {"podzol", 0x6A4B2A},
                {"moss_block", 0x5C7D30}, {"dirt_path", 0xA58A55}, {"sand", 0xDCCF9E}, {"gravel", 0x8E8682},
                {"stone", 0x7F7F7F}, {"cobblestone", 0x7A7A7A}, {"mossy_cobblestone", 0x6E7F5E},
                {"stone_bricks", 0x8E8D88}, {"mossy_stone_bricks", 0x75826A}, {"cracked_stone_bricks", 0x84837E},
                {"chiseled_stone_bricks", 0x8A8984}, {"andesite", 0x878787}, {"polished_andesite", 0x9A9C9A},
                {"smooth_stone", 0xA5A5A5}, {"mud_bricks", 0x8D6B50}, {"packed_mud", 0x8E6A4E}, {"bricks", 0x96523E},
                {"water", 0x3F76E4}, {"lily_pad", 0x2F7A2A}, {"sugar_cane", 0x8BC066}, {"rail", 0x6B5A45},
                {"oak_leaves", 0x5B8D2E}, {"azalea_leaves", 0x5E8030}, {"flowering_azalea_leaves", 0x7D9150},
                {"dark_oak_log", 0x3E2C1C}, {"dark_oak_wood", 0x3E2C1C}, {"lantern", 0xF2C45C},
                {"glass", 0xCFE7EF}, {"glass_pane", 0xCFE7EF}, {"bell", 0xE3B43A}, {"hay_block", 0xC9A23A},
                {"beehive", 0xC59A52}, {"bee_nest", 0xD2A63E}, {"honey_block", 0xF2A929}, {"honeycomb_block", 0xE59D28},
                {"barrel", 0x7C5A35}, {"chest", 0xA2762F}, {"bookshelf", 0x8A6A40}, {"flower_pot", 0x7B4232},
                {"campfire", 0xE8A040}, {"cauldron", 0x4A4A4E}, {"terracotta", 0x985E43}, {"calcite", 0xDFE0DC},
                {"quartz_block", 0xEBE5DD}, {"smooth_quartz", 0xEBE5DD}, {"white_concrete", 0xCFD5D6},
                {"copper_block", 0xC0704A}, {"cut_copper", 0xBE6C4A}, {"lightning_rod", 0xC8784E},
                {"iron_bars", 0x6E6E6E}, {"chain", 0x3E4247}, {"anvil", 0x444444}, {"loom", 0x8C6E4E},
                {"crafting_table", 0x8C6236}, {"lectern", 0x9B7440}, {"composter", 0x7C5A30}, {"scaffolding", 0xC2A35E},
                {"tuff_bricks", 0x6A6A60}, {"deepslate_tiles", 0x3A3A3F}, {"cobbled_deepslate", 0x4D4D52},
                {"blackstone", 0x2E2A30}, {"red_mushroom_block", 0xC23A30}, {"mushroom_stem", 0xCBC4B9},
                {"sea_lantern", 0xCFE2DA}, {"pumpkin", 0xD8801F}, {"carved_pumpkin", 0xD8801F}, {"melon", 0x7EA02B},
                {"note_block", 0x6E4A32}, {"jukebox", 0x6E4A32}, {"candle", 0xE7DCB5}, {"pink_petals", 0xF0A9C8},
                {"sunflower", 0xF2C12E}, {"lilac", 0xC495C8}, {"rose_bush", 0xC2333B}, {"peony", 0xE6A8D0},
                {"dandelion", 0xF4D23C}, {"poppy", 0xD3312C}, {"cornflower", 0x4A6FD1}, {"oxeye_daisy", 0xEDEDE0},
                {"azure_bluet", 0xDDE6F0}, {"allium", 0xB06BD3}, {"red_tulip", 0xD8402A}, {"orange_tulip", 0xEA8A2C},
                {"white_tulip", 0xEDEDE3}, {"pink_tulip", 0xEDA6C2}, {"lily_of_the_valley", 0xF2F2EC},
                {"cherry_leaves", 0xF0B0CC}, {"spruce_leaves", 0x3E6A3E}, {"birch_leaves", 0x7EA35A},
                {"bamboo", 0x8DAA3A}, {"potted", 0x7B4232}, {"white_carpet", 0xF0EFEA},
                {"iron_chain", 0x3E4247}, {"cartography_table", 0x5C4A3A}, {"decorated_pot", 0x9C5B3E},
                {"brewing_stand", 0x6E6A5A}, {"cake", 0xF2E8DC}, {"polished_deepslate", 0x4A4A50},
                // Museum, Bank und Post
                {"polished_diorite", 0xC4C3C1}, {"bone_block", 0xE2DCC4}, {"polished_granite", 0x9A6A57},
                {"iron_block", 0xD8D8D8}, {"iron_door", 0xC8C8C8}, {"gold_block", 0xF5D43C},
                {"chiseled_bookshelf", 0x8A6A40},
                // Wolkeninsel
                {"clay", 0xA0A6B4}, {"hanging_roots", 0x9A7454}, {"jungle_leaves", 0x4E9A2A},
                {"seagrass", 0x3E8C3A}, {"tall_seagrass", 0x3E8C3A}, {"sea_pickle", 0x6B7A33},
                {"torchflower", 0xE8762E}, {"blue_orchid", 0x2AA6D8}, {"pitcher_plant", 0x6C8DB8},
                {"flowering_azalea", 0x7D9150}, {"azalea", 0x5E8030}, {"large_fern", 0x5E9446},
                {"cocoa", 0x9A5A2A}, {"tube_coral_block", 0x3156D2}, {"brain_coral_block", 0xCF5FA0},
                {"bubble_coral_block", 0xA318A3}, {"fire_coral_block", 0xC42A35}, {"horn_coral_block", 0xD9C43A},
                {"tube_coral", 0x3A66E0}, {"brain_coral", 0xDB72AE}, {"bubble_coral", 0xB430B4},
                {"fire_coral", 0xD23C45}, {"horn_coral", 0xE3CF4A}, {"tube_coral_fan", 0x3A66E0},
                {"brain_coral_fan", 0xDB72AE}, {"bubble_coral_fan", 0xB430B4}, {"fire_coral_fan", 0xD23C45},
                {"horn_coral_fan", 0xE3CF4A},
                // Sternenkeller und Club
                {"polished_blackstone", 0x35303A}, {"chiseled_polished_blackstone", 0x3A3440},
                {"crying_obsidian", 0x3A1466}, {"amethyst_cluster", 0xA97FD8}, {"end_rod", 0xEFE8DC},
                {"daylight_detector", 0x8C7A5C}, {"shroomlight", 0xF0A050}, {"pearlescent_froglight", 0xEBD6E4},
                {"ochre_froglight", 0xF2E0A0}, {"verdant_froglight", 0xDCEFCF}, {"chiseled_deepslate", 0x3E3E44},
                // Wasser und Wiese der Wolkeninsel in den Farben ihres Bioms
                {"pfotenhain:inselwasser", 0x3FD8CF}, {"pfotenhain:inselwiese", 0x78C850}};
        for (Object[] e : t) GENAU.put((String) e[0], (Integer) e[1]);
    }

    private Blockfarben() {
    }

    static int farbe(String block) {
        String b = block.replace("minecraft:", "");
        int k = b.indexOf('[');
        if (k >= 0) b = b.substring(0, k);
        Integer g = GENAU.get(b);
        if (g != null) return g;
        for (String[] f : FARBSTOFFE) {
            if (!b.startsWith(f[0] + "_")) continue; // "gray_" passt nicht auf "light_gray_…"
            int basis = Integer.parseInt(f[1], 16);
            if (b.contains("glass")) return mischen(basis, 0xFFFFFF, 0.45);
            if (b.contains("terracotta")) return mischen(basis, 0x8A5A44, 0.55);
            return basis;
        }
        if (b.startsWith("potted_")) return 0x7B4232;
        if (b.contains("glass")) return 0xCFE7EF;
        if (b.endsWith("_leaves")) return 0x5B8D2E;
        String[] hoelzer = {"pale_oak", "dark_oak", "oak", "spruce", "birch", "jungle", "acacia", "mangrove", "cherry",
                "bamboo", "crimson", "warped"};
        int[] holzFarben = {0xE4DCD6, 0x4A341D, 0xB48C55, 0x76563A, 0xD8C890, 0xB08058, 0xAE5E34, 0x7A3A33, 0xE2B0AA,
                0xC8B45A, 0x6C3650, 0x2E6E66};
        for (int i = 0; i < hoelzer.length; i++) {
            if (b.startsWith(hoelzer[i] + "_") || b.startsWith("stripped_" + hoelzer[i] + "_")) {
                int h = holzFarben[i];
                if (b.endsWith("_log") || b.endsWith("_wood")) return b.startsWith("stripped_") ? h : dunkler(h, 0.55);
                if (b.contains("door") || b.contains("trapdoor")) return dunkler(h, 0.82);
                return h;
            }
        }
        if (b.contains("blackstone")) return b.contains("brick") ? 0x302B33 : 0x35303A;
        if (b.contains("deepslate")) return b.contains("brick") ? 0x46464C : 0x45454B;
        if (b.contains("stone_brick")) return 0x8E8D88;
        if (b.contains("cobblestone")) return 0x7A7A7A;
        if (b.contains("andesite")) return 0x9A9C9A;
        if (b.contains("sandstone")) return 0xD8CB94;
        if (b.contains("brick")) return 0x96523E;
        if (b.contains("quartz")) return 0xEBE5DD;
        if (b.contains("oxidized")) return 0x52A384;
        if (b.contains("weathered")) return 0x6A9A6E;
        if (b.contains("copper")) return 0xC0704A;
        if (b.contains("tuff")) return 0x6A6A60;
        if (b.contains("mud")) return 0x8D6B50;
        return 0xFF00FF; // unbekannt: grell, damit es auffällt
    }

    static boolean durchsichtig(String block) {
        String b = block.replace("minecraft:", "");
        return b.contains("glass") || b.startsWith("water") || b.equals("pfotenhain:inselwasser");
    }

    /** Wie hoch ein Block ungefähr ist (für die schräge Ansicht): 1 = voller Block. */
    static double hoehe(String block) {
        String b = block.replace("minecraft:", "");
        if (b.contains("carpet") || b.contains("pressure_plate") || b.equals("lily_pad") || b.contains("pink_petals")
                || b.startsWith("rail")) return 0.08;
        if (b.contains("_slab") && !b.contains("type=double")) return b.contains("type=top") ? 1.0 : 0.5;
        if (b.contains("trapdoor") && !b.contains("open=true")) return 0.2;
        return 1.0;
    }

    /** Dünne Blöcke (Zäune, Laternen, Blumen …) zeichnet die Vorschau schmaler. */
    static double breite(String block) {
        String b = block.replace("minecraft:", "");
        if (b.contains("fence") && !b.contains("gate")) return 0.35;
        if (b.contains("_wall") && !b.contains("sign")) return 0.55;
        if (b.contains("lantern") || b.contains("candle") || b.contains("chain") || b.contains("bars")
                || b.contains("rod")) return 0.4;
        if (b.contains("pane")) return 0.3;
        if (b.startsWith("bamboo[") || b.equals("bamboo")) return 0.3;
        if (b.endsWith("_coral") || b.contains("coral_fan")) return 0.5;
        String[] pflanzen = {"dandelion", "poppy", "cornflower", "oxeye", "bluet", "allium", "tulip", "lily_of",
                "short_grass", "fern", "sugar_cane", "sunflower", "lilac", "rose_bush", "peony", "torch", "sapling",
                "seagrass", "sea_pickle", "orchid", "pitcher", "hanging_roots", "cocoa"};
        for (String p : pflanzen) {
            if (b.contains(p)) return 0.45;
        }
        return 1.0;
    }

    static int dunkler(int rgb, double f) {
        int r = (int) Math.round(((rgb >> 16) & 0xFF) * f);
        int g = (int) Math.round(((rgb >> 8) & 0xFF) * f);
        int b = (int) Math.round((rgb & 0xFF) * f);
        return (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    static int mischen(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
