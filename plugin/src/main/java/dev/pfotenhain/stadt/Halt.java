package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Was hält einen Block an seinem Platz? Blumen brauchen Erde, Schilf braucht Wasser neben sich, eine
 * Laterne etwas Festes, woran sie hängt. Das Plugin baut ohne Blockupdates: Was keinen Halt hat, bliebe
 * erst stehen und läge beim nächsten Update als Gegenstand am Boden.
 *
 * <p>Vereinfachte Regeln für die Blöcke, die in den Plänen von Stadt, Lindengasse und Wolkeninsel
 * vorkommen (reine Rechnung mit Block-Texten, ohne Server). Die Tests prüfen damit jeden Plan.</p>
 */
public final class Halt {

    /** Der Block-Text an einer Stelle, „minecraft:air“ für Luft: aus einem Plan oder aus der Welt. */
    @FunctionalInterface
    public interface Sicht {
        String block(int x, int y, int z);
    }

    private enum Regel {
        KEINE, ERDPFLANZE, AZALEE, TROCKENPFLANZE, PILZ, HOCH_UNTEN, HOCH_OBEN, SCHILF, BAMBUS, SEEROSE, SEEGRAS,
        AUF_FLAECHE, AUF_MITTE, AUF_FESTEM, AUF_ETWAS, TUER_OBEN, HAENGT, AN_WAND, AN_FLAECHE, KAKAO, WEG, FAELLT, LAUB
    }

    private enum Seite {
        OBEN(0, 1, 0), UNTEN(0, -1, 0), NORTH(0, 0, -1), EAST(1, 0, 0), SOUTH(0, 0, 1), WEST(-1, 0, 0);

        final int dx;
        final int dy;
        final int dz;

        Seite(int dx, int dy, int dz) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
        }

        Seite gegenueber() {
            return switch (this) {
                case OBEN -> UNTEN;
                case UNTEN -> OBEN;
                case NORTH -> SOUTH;
                case SOUTH -> NORTH;
                case EAST -> WEST;
                case WEST -> EAST;
            };
        }

        static Seite von(String facing) {
            return switch (facing) {
                case "north" -> NORTH;
                case "east" -> EAST;
                case "south" -> SOUTH;
                case "west" -> WEST;
                case "down" -> UNTEN;
                default -> OBEN;
            };
        }
    }

    private static final Seite[] RINGSUM = {Seite.NORTH, Seite.EAST, Seite.SOUTH, Seite.WEST};

    /**
     * Boden, in dem Pflanzen wachsen: der Tag {@code substrate_overworld}, hier als feste Liste. Der Tag {@code dirt}
     * reicht nicht, Grasblöcke, Podsol, Moos und Schlamm gehören in 26.3 nicht mehr dazu.
     */
    private static final Set<String> ERDE = Set.of("grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "mycelium",
            "moss_block", "pale_moss_block", "mud", "muddy_mangrove_roots");
    private static final Set<String> SAND = Set.of("sand", "red_sand", "suspicious_sand");
    private static final Set<String> ERDPFLANZEN = Set.of("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
            "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley",
            "torchflower", "open_eyeblossom", "closed_eyeblossom", "short_grass", "fern", "bush", "firefly_bush",
            "pink_petals", "wildflowers", "sweet_berry_bush");
    private static final Set<String> HOHE_PFLANZEN = Set.of("tall_grass", "large_fern", "lilac", "peony", "rose_bush",
            "sunflower", "pitcher_plant");
    /** Pflanzen, die nichts tragen und niemanden aufhalten. */
    private static final Set<String> WEICH = Set.of("dead_bush", "short_dry_grass", "tall_dry_grass", "leaf_litter",
            "brown_mushroom", "red_mushroom", "sugar_cane", "lily_pad", "seagrass", "tall_seagrass", "sea_pickle", "kelp",
            "kelp_plant", "vine", "glow_lichen", "hanging_roots", "cobweb", "light", "fire", "ladder", "snow", "lever",
            "tripwire_hook", "redstone_wire", "repeater", "comparator");
    /** Blöcke, die keine volle Seite haben (Namensteile). Fest sind sie trotzdem: Darunter wird aus einem Pfad Erde. */
    private static final String[] NICHT_VOLL = {"fence", "_wall", "pane", "iron_bars", "_door", "_sign", "lantern", "_bed",
            "chain", "campfire", "bell", "cake", "brewing_stand", "cauldron", "_head", "_skull", "anvil", "grindstone",
            "lectern", "hopper", "chest", "_rod", "dirt_path", "farmland", "honey_block", "stonecutter", "enchanting_table",
            "daylight_detector", "pressure_plate", "cocoa", "amethyst_cluster", "amethyst_bud", "azalea", "bamboo_sapling",
            "conduit", "decorated_pot", "scaffolding", "dragon_egg", "_banner", "turtle_egg", "pointed_dripstone"};

    /** Ein Block-Text, zerlegt in Namen (ohne Namensraum) und Zustände. */
    private record Teil(String name, Map<String, String> zustand, Regel regel) {

        boolean ist(String schluessel, String wert) {
            return wert.equals(zustand.get(schluessel));
        }

        String wert(String schluessel, String sonst) {
            return zustand.getOrDefault(schluessel, sonst);
        }
    }

    private static final Map<String, Teil> TEILE = new ConcurrentHashMap<>();

    private Halt() {
    }

    /** Die Blöcke einer Welt (nur im Hauptthread, die Chunks müssen geladen sein). */
    public static Sicht welt(World w) {
        return (x, y, z) -> w.getBlockAt(x, y, z).getBlockData().getAsString();
    }

    /** Wiese, Erde, Podsol, Moos oder Schlamm: Boden, in dem etwas wächst (ohne Acker, Wege und Sand)? */
    public static boolean erde(Material m) {
        return ERDE.contains(m.name().toLowerCase(Locale.ROOT));
    }

    /** Eine Pflanze an Land, die man pflücken kann (Blumen, Gras, Farn, Pilze, Schilf …)? */
    public static boolean pflanze(String block) {
        return switch (teil(block).regel()) {
            case ERDPFLANZE, AZALEE, TROCKENPFLANZE, PILZ, HOCH_UNTEN, HOCH_OBEN, SCHILF, BAMBUS -> true;
            default -> teil(block).name().equals("leaf_litter");
        };
    }

    /** Liegt auf einem Trampelpfad ein fester Block, wird aus dem Pfad Erde. Ist das so ein Block? */
    public static boolean fest(String block) {
        return fest(teil(block));
    }

    /** Bleibt der Block an dieser Stelle, oder bräche er beim nächsten Blockupdate weg, fiele herunter oder welkte? */
    public static boolean haelt(Sicht s, int x, int y, int z) {
        Teil t = teil(s.block(x, y, z));
        if (t.regel() == Regel.KEINE) return true;
        Teil unten = teil(s.block(x, y - 1, z));
        return switch (t.regel()) {
            case KEINE -> true;
            case ERDPFLANZE -> erde(unten);
            case AZALEE -> erde(unten) || unten.name().equals("clay");
            case TROCKENPFLANZE -> erde(unten) || SAND.contains(unten.name()) || unten.name().endsWith("terracotta");
            case PILZ -> unten.name().equals("podzol") || unten.name().equals("mycelium");
            case HOCH_UNTEN -> erde(unten) && andereHaelfte(t, teil(s.block(x, y + 1, z)), "upper");
            case HOCH_OBEN -> andereHaelfte(t, unten, "lower");
            case SCHILF -> unten.name().equals("sugar_cane")
                    || (erde(unten) || SAND.contains(unten.name())) && wasserDaneben(s, x, y - 1, z);
            case BAMBUS -> unten.name().startsWith("bamboo") && !unten.name().contains("_block") && !unten.name().contains("planks")
                    || erde(unten) || SAND.contains(unten.name()) || unten.name().equals("gravel");
            case SEEROSE -> wasser(unten) || unten.name().endsWith("ice");
            case SEEGRAS -> flaeche(unten, Seite.OBEN);
            case AUF_FLAECHE -> flaeche(unten, Seite.OBEN);
            case AUF_MITTE -> mitte(unten, Seite.OBEN);
            case AUF_FESTEM -> fest(unten);
            case AUF_ETWAS -> !luft(unten);
            case TUER_OBEN -> andereHaelfte(t, unten, "lower");
            case HAENGT -> mitte(teil(s.block(x, y + 1, z)), Seite.UNTEN);
            case AN_WAND -> fest(hinten(s, t, x, y, z));
            case AN_FLAECHE -> flaeche(hinten(s, t, x, y, z), haltSeite(t).gegenueber());
            case KAKAO -> hinten(s, t, x, y, z).name().contains("jungle_");
            case WEG -> {
                Teil oben = teil(s.block(x, y + 1, z));
                yield !fest(oben) || oben.name().endsWith("_fence_gate");
            }
            case FAELLT -> !luft(unten) && !wasser(unten) && !unten.name().equals("fire");
            case LAUB -> !(t.ist("persistent", "false") && t.ist("distance", "7"));
        };
    }

    /**
     * Räumt auf, was über einer neu gebauten Stelle keinen Halt mehr hat: die Blume, unter der jetzt Pflaster
     * liegt. Unter einem festen Block wird aus dem Trampelpfad Erde, wie bei jedem Blockupdate.
     */
    public static void nachbessern(Block neu) {
        World w = neu.getWorld();
        Block oben = neu.getRelative(0, 1, 0);
        if (!oben.getType().isAir() && pflanze(oben.getBlockData().getAsString())
                && !haelt(welt(w), oben.getX(), oben.getY(), oben.getZ())) {
            Block darueber = oben.getRelative(0, 1, 0);
            if (darueber.getType() == oben.getType()) darueber.setType(Material.AIR, false);
            oben.setType(Material.AIR, false);
        }
        Block unten = neu.getRelative(0, -1, 0);
        if (unten.getType() == Material.DIRT_PATH && !haelt(welt(w), unten.getX(), unten.getY(), unten.getZ())) {
            unten.setType(Material.DIRT, false);
        }
    }

    // ---- Eigenschaften ------------------------------------------------------------------------------

    private static boolean erde(Teil t) {
        return ERDE.contains(t.name()) || t.name().equals("farmland");
    }

    private static boolean luft(Teil t) {
        return t.name().endsWith("air");
    }

    private static boolean wasser(Teil t) {
        return t.name().equals("water") || t.ist("waterlogged", "true") || t.name().endsWith("seagrass") || t.name().startsWith("kelp");
    }

    private static boolean wasserDaneben(Sicht s, int x, int y, int z) {
        for (Seite r : RINGSUM) {
            if (wasser(teil(s.block(x + r.dx, y, z + r.dz)))) return true;
        }
        return false;
    }

    private static boolean andereHaelfte(Teil t, Teil andere, String half) {
        return andere.name().equals(t.name()) && andere.ist("half", half);
    }

    /** Die Seite, an der ein Block befestigt ist: hinter ihm, bei Knöpfen und Hebeln auch Boden oder Decke. */
    private static Seite haltSeite(Teil t) {
        if (t.ist("face", "floor")) return Seite.UNTEN;
        if (t.ist("face", "ceiling")) return Seite.OBEN;
        Seite vorn = Seite.von(t.wert("facing", "up"));
        // Kakao und Glocken an einer Wand schauen auf ihren Halt, alles andere davon weg
        return t.regel() == Regel.KAKAO || t.name().equals("bell") ? vorn : vorn.gegenueber();
    }

    private static Teil hinten(Sicht s, Teil t, int x, int y, int z) {
        Seite h = haltSeite(t);
        return teil(s.block(x + h.dx, y + h.dy, z + h.dz));
    }

    /** Fest im Sinn von Schildern und Pfaden: alles außer Luft, Wasser, Pflanzen und kleinem Kram. */
    private static boolean fest(Teil t) {
        String n = t.name();
        return !(luft(t) || n.equals("water") || n.equals("lava") || WEICH.contains(n) || ERDPFLANZEN.contains(n)
                || HOHE_PFLANZEN.contains(n) || n.endsWith("_sapling") || n.endsWith("carpet") || n.endsWith("torch")
                || n.endsWith("candle") || n.startsWith("potted_") || n.equals("flower_pot") || n.endsWith("_button")
                || n.endsWith("rail") || n.endsWith("_coral") || n.endsWith("_coral_fan") || n.endsWith("_head")
                || n.endsWith("_skull"));
    }

    /** Ist diese Seite ganz eben und voll (wie bei einem gewöhnlichen Block)? */
    private static boolean flaeche(Teil t, Seite s) {
        String n = t.name();
        if (!fest(t) || n.endsWith("_leaves")) return false;
        if (n.endsWith("_slab")) {
            return t.ist("type", "double") || s == Seite.OBEN && t.ist("type", "top")
                    || s == Seite.UNTEN && !t.ist("type", "top");
        }
        if (n.endsWith("_stairs")) {
            return s == Seite.OBEN && t.ist("half", "top") || s == Seite.UNTEN && !t.ist("half", "top")
                    || s == Seite.von(t.wert("facing", "north"));
        }
        if (n.endsWith("_trapdoor")) {
            if (t.ist("open", "true")) return s == Seite.von(t.wert("facing", "north")).gegenueber();
            return s == Seite.OBEN && t.ist("half", "top") || s == Seite.UNTEN && !t.ist("half", "top");
        }
        for (String teil : NICHT_VOLL) {
            if (n.contains(teil)) return false;
        }
        return true;
    }

    /** Trägt die Mitte dieser Seite eine Laterne, Glocke oder Fackel? */
    private static boolean mitte(Teil t, Seite s) {
        if (flaeche(t, s)) return true;
        String n = t.name();
        if (n.endsWith("_fence") || n.endsWith("_wall") || n.endsWith("glass_pane") || n.endsWith("_bars")) return true;
        if (n.endsWith("chain")) return t.wert("axis", "y").equals("y");
        return n.endsWith("_rod") && (t.ist("facing", "up") || t.ist("facing", "down"));
    }

    // ---- Zerlegen -----------------------------------------------------------------------------------

    private static Teil teil(String block) {
        Teil t = TEILE.get(block);
        if (t != null) return t;
        int k = block.indexOf('[');
        String name = (k < 0 ? block : block.substring(0, k)).replace("minecraft:", "");
        Map<String, String> zustand = new HashMap<>();
        if (k >= 0 && block.endsWith("]")) {
            for (String e : block.substring(k + 1, block.length() - 1).split(",")) {
                int g = e.indexOf('=');
                if (g > 0) zustand.put(e.substring(0, g).strip(), e.substring(g + 1).strip());
            }
        }
        t = new Teil(name, Map.copyOf(zustand), regel(name, zustand));
        TEILE.put(block, t);
        return t;
    }

    private static Regel regel(String n, Map<String, String> z) {
        if (n.startsWith("potted_") || n.equals("flower_pot")) return Regel.KEINE;
        if (ERDPFLANZEN.contains(n) || n.endsWith("_sapling")) return n.startsWith("bamboo") ? Regel.BAMBUS : Regel.ERDPFLANZE;
        if (n.equals("azalea") || n.equals("flowering_azalea")) return Regel.AZALEE;
        if (n.equals("dead_bush") || n.endsWith("_dry_grass")) return Regel.TROCKENPFLANZE;
        if (n.equals("brown_mushroom") || n.equals("red_mushroom")) return Regel.PILZ;
        if (HOHE_PFLANZEN.contains(n)) return "upper".equals(z.get("half")) ? Regel.HOCH_OBEN : Regel.HOCH_UNTEN;
        if (n.equals("tall_seagrass")) return "upper".equals(z.get("half")) ? Regel.HOCH_OBEN : Regel.SEEGRAS;
        if (n.equals("seagrass") || n.equals("sea_pickle") || n.endsWith("_coral") || n.endsWith("_coral_fan")) return Regel.SEEGRAS;
        if (n.equals("sugar_cane")) return Regel.SCHILF;
        if (n.equals("bamboo")) return Regel.BAMBUS;
        if (n.equals("lily_pad")) return Regel.SEEROSE;
        if (n.endsWith("_hanging_sign")) return n.endsWith("_wall_hanging_sign") ? Regel.KEINE : Regel.HAENGT;
        if (n.endsWith("lantern") && !n.equals("sea_lantern") && !n.equals("jack_o_lantern")) {
            return "true".equals(z.get("hanging")) ? Regel.HAENGT : Regel.AUF_MITTE;
        }
        if (n.equals("bell")) {
            return switch (z.getOrDefault("attachment", "floor")) {
                case "ceiling" -> Regel.HAENGT;
                case "floor" -> Regel.AUF_FLAECHE;
                default -> Regel.AN_FLAECHE;
            };
        }
        if (n.equals("hanging_roots")) return Regel.HAENGT;
        if (n.endsWith("_wall_sign") || n.endsWith("_wall_banner")) return Regel.AN_WAND;
        if (n.endsWith("wall_torch") || n.equals("ladder") || n.equals("lever") || n.endsWith("_button")
                || n.endsWith("amethyst_cluster") || n.endsWith("amethyst_bud") || n.equals("tripwire_hook")) return Regel.AN_FLAECHE;
        if (n.equals("cocoa")) return Regel.KAKAO;
        if (n.endsWith("_sign") || n.endsWith("_banner") || n.equals("cake")) return Regel.AUF_FESTEM;
        if (n.endsWith("torch") || n.endsWith("candle") || n.endsWith("_pressure_plate")) return Regel.AUF_MITTE;
        if (n.endsWith("_door")) return "upper".equals(z.get("half")) ? Regel.TUER_OBEN : Regel.AUF_FLAECHE;
        if (n.endsWith("rail") || n.equals("leaf_litter") || n.equals("snow")) return Regel.AUF_FLAECHE;
        if (n.endsWith("carpet")) return Regel.AUF_ETWAS;
        if (n.equals("dirt_path") || n.equals("farmland")) return Regel.WEG;
        if (SAND.contains(n) || n.endsWith("gravel") || n.endsWith("_concrete_powder") || n.endsWith("anvil")) return Regel.FAELLT;
        if (n.endsWith("_leaves")) return Regel.LAUB;
        return Regel.KEINE;
    }
}
