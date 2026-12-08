package dev.pfotenhain.stadt;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kleine Gebäude als Schichten aus Zeichen, von unten nach oben. Jede Schicht ist eine Liste von
 * Reihen von Norden nach Süden, jedes Zeichen ein Block von Westen nach Osten. Leerzeichen lässt
 * den vorhandenen Block stehen, Punkt setzt Luft. Platzhalter wie {dach} werden beim Bauen ersetzt.
 */
public final class Bauplan {

    /** Dachfarben fürs eigene Haus (Holzarten mit Treppen, Stufen und Brettern). */
    public static final List<String> DAECHER = List.of("mangrove", "cherry", "warped", "dark_oak", "acacia",
            "bamboo", "crimson", "spruce");
    /** Wandholz fürs eigene Haus. */
    public static final List<String> WAENDE = List.of("birch", "oak", "pale_oak", "spruce");
    /** Farben für Bett und Teppich in den Häuschen der Nachbarn. */
    public static final List<String> FARBEN = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    private static final Map<String, BlockData> CACHE = new HashMap<>();

    private final String name;
    private final Map<Character, String> palette;
    private final List<List<String>> schichten;

    public Bauplan(String name, Map<Character, String> palette, List<List<String>> schichten) {
        this.name = name;
        this.palette = Map.copyOf(palette);
        this.schichten = List.copyOf(schichten);
        pruefen();
    }

    public String name() {
        return name;
    }

    public int breite() {
        return schichten.getFirst().getFirst().length();
    }

    public int tiefe() {
        return schichten.getFirst().size();
    }

    public int hoehe() {
        return schichten.size();
    }

    public Map<Character, String> palette() {
        return palette;
    }

    private void pruefen() {
        int b = breite();
        int t = tiefe();
        for (int y = 0; y < schichten.size(); y++) {
            List<String> schicht = schichten.get(y);
            if (schicht.size() != t) throw new IllegalArgumentException(name + ": Schicht " + y + " hat " + schicht.size() + " Reihen statt " + t);
            for (String reihe : schicht) {
                if (reihe.length() != b) throw new IllegalArgumentException(name + ": Schicht " + y + ", Reihe \"" + reihe + "\" ist nicht " + b + " breit");
                for (char c : reihe.toCharArray()) {
                    if (c != ' ' && c != '.' && !palette.containsKey(c)) {
                        throw new IllegalArgumentException(name + ": unbekanntes Zeichen '" + c + "'");
                    }
                }
            }
        }
    }

    /** Alle Positionen [x, y, z] eines Zeichens relativ zur Ecke (für Schilder, Glocken …). */
    public List<int[]> finde(char zeichen) {
        List<int[]> treffer = new ArrayList<>();
        for (int y = 0; y < schichten.size(); y++) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    if (reihe.charAt(x) == zeichen) treffer.add(new int[]{x, y, z});
                }
            }
        }
        return treffer;
    }

    /** Alle Zellen, die der Plan belegt (alles außer Leerzeichen), als [x, y, z] relativ zur Ecke. */
    public List<int[]> zellen() {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < schichten.size(); y++) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    if (reihe.charAt(x) != ' ') out.add(new int[]{x, y, z});
                }
            }
        }
        return out;
    }

    /** Das Zeichen an einer Stelle [x, y, z]. */
    public char zeichen(int[] pos) {
        return schichten.get(pos[1]).get(pos[2]).charAt(pos[0]);
    }

    /** Block-Text eines Zeichens mit eingesetzten Platzhaltern. */
    public String block(char zeichen, Map<String, String> werte) {
        if (zeichen == '.') return "minecraft:air";
        String id = palette.get(zeichen);
        for (Map.Entry<String, String> e : werte.entrySet()) id = id.replace("{" + e.getKey() + "}", e.getValue());
        return id;
    }

    /** Baut den Plan mit der Nordwest-Ecke der untersten Schicht bei (x0, y0, z0). Nur im Hauptthread. */
    public void bauen(World welt, int x0, int y0, int z0, Map<String, String> werte) {
        for (int y = 0; y < schichten.size(); y++) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    char c = reihe.charAt(x);
                    if (c == ' ') continue;
                    welt.getBlockAt(x0 + x, y0 + y, z0 + z).setBlockData(daten(block(c, werte)), false);
                }
            }
        }
    }

    /** Entfernt, was der Plan gebaut hat: oben Luft, in der untersten Schicht {@code boden}. */
    public void abreissen(World welt, int x0, int y0, int z0, BlockData boden) {
        for (int y = schichten.size() - 1; y >= 0; y--) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    if (reihe.charAt(x) == ' ') continue;
                    welt.getBlockAt(x0 + x, y0 + y, z0 + z).setBlockData(y == 0 ? boden : daten("minecraft:air"), false);
                }
            }
        }
    }

    private static BlockData daten(String id) {
        return CACHE.computeIfAbsent(id, Bukkit::createBlockData);
    }

    /**
     * Erzeugt alle Blöcke der eingebauten Pläne für jedes Dach und jede Wand einmal vorab (nur im
     * Hauptthread). So fällt ein ungültiger Block schon beim Serverstart auf und nicht erst beim Gründen.
     *
     * @return die Block-Texte, die Minecraft nicht kennt
     */
    public static List<String> vorbereiten() {
        List<String> fehler = new ArrayList<>();
        for (String id : alleVarianten()) {
            try {
                daten(id);
            } catch (IllegalArgumentException e) {
                fehler.add(id);
            }
        }
        return fehler;
    }

    /** Jeder Block-Text, den die eingebauten Pläne mit allen Dächern, Wänden und Farben ergeben. */
    public static List<String> alleVarianten() {
        Map<String, List<String>> werte = Map.of("dach", DAECHER, "wand", WAENDE, "farbe", FARBEN,
                "hobby", List.of("minecraft:air"));
        java.util.LinkedHashSet<String> alle = new java.util.LinkedHashSet<>();
        List<Bauplan> plaene = new ArrayList<>(List.of(haus(), bahnhof(), bewohnerHaus()));
        plaene.addAll(dev.pfotenhain.haus.Fassade.alle());
        for (Bauplan plan : plaene) {
            for (String vorlage : plan.palette.values()) {
                List<String> ids = List.of(vorlage);
                for (Map.Entry<String, List<String>> e : werte.entrySet()) {
                    String platzhalter = "{" + e.getKey() + "}";
                    if (!vorlage.contains(platzhalter)) continue;
                    List<String> neu = new ArrayList<>();
                    for (String id : ids) {
                        for (String w : e.getValue()) neu.add(id.replace(platzhalter, w));
                    }
                    ids = neu;
                }
                alle.addAll(ids);
            }
        }
        return new ArrayList<>(alle);
    }

    // ---- Die eingebauten Pläne ----------------------------------------------------------------------

    /**
     * Das Häuschen, mit dem jede Stadt beginnt: 7 × 7 mit Satteldach und Schornstein, Tür nach Süden.
     * Der Plan ist 9 × 9 groß (ein Block Dachüberstand ringsum); die Tür liegt bei x = 4, z = 7.
     */
    public static Bauplan haus() {
        Map<Character, String> p = new HashMap<>();
        p.put('F', "minecraft:stone_bricks");
        p.put('P', "minecraft:spruce_planks");
        p.put('L', "minecraft:spruce_log");
        p.put('W', "minecraft:{wand}_planks");
        p.put('G', "minecraft:glass_pane[east=true,west=true]");
        p.put('I', "minecraft:glass_pane[north=true,south=true]");
        p.put('D', "minecraft:spruce_door[half=lower,facing=north,hinge=left]");
        p.put('d', "minecraft:spruce_door[half=upper,facing=north,hinge=left]");
        p.put('H', "minecraft:red_bed[part=head,facing=north]");
        p.put('h', "minecraft:red_bed[part=foot,facing=north]");
        p.put('S', "minecraft:bookshelf");
        p.put('K', "minecraft:chest[facing=south]");
        p.put('C', "minecraft:crafting_table");
        p.put('c', "minecraft:orange_carpet");
        p.put('o', "minecraft:potted_azalea_bush");
        p.put('T', "minecraft:lantern[hanging=true]");
        p.put('r', "minecraft:{dach}_stairs[facing=east]");
        p.put('l', "minecraft:{dach}_stairs[facing=west]");
        p.put('Q', "minecraft:{dach}_planks");
        p.put('R', "minecraft:{dach}_slab[type=bottom]");
        p.put('Z', "minecraft:bricks");
        p.put('f', "minecraft:campfire[lit=true,signal_fire=false]");
        return new Bauplan("haus", p, List.of(
                List.of( // 0: Fundament und Boden
                        "         ",
                        " FFFFFFF ",
                        " FPPPPPF ",
                        " FPPPPPF ",
                        " FPPPPPF ",
                        " FPPPPPF ",
                        " FPPPPPF ",
                        " FFFFFFF ",
                        "         "),
                List.of( // 1: Wände, Tür, Möbel
                        "         ",
                        " LWWWWWL ",
                        " WH..SKZ ",
                        " Wh...CW ",
                        " W.ccc.W ",
                        " Woccc.W ",
                        " W.....W ",
                        " LWWDWWL ",
                        "         "),
                List.of( // 2: Fenster
                        "         ",
                        " LWGWGWL ",
                        " W.....Z ",
                        " I.....I ",
                        " W.....W ",
                        " I.....I ",
                        " W.....W ",
                        " LGWdWGL ",
                        "         "),
                List.of( // 3: Wandkrone
                        "         ",
                        " LWWWWWL ",
                        " W.....Z ",
                        " W.....W ",
                        " W.....W ",
                        " W.....W ",
                        " W.....W ",
                        " LWWWWWL ",
                        "         "),
                List.of( // 4: Traufe
                        "rQ.....Ql",
                        "rWWWWWWWl",
                        "rQ.....Zl",
                        "rQ.....Ql",
                        "rQ.....Ql",
                        "rQ.....Ql",
                        "rQ.....Ql",
                        "rWWWWWWWl",
                        "rQ.....Ql"),
                List.of( // 5
                        " rQ...Ql ",
                        " rWWWWWl ",
                        " rQ...QZ ",
                        " rQ...Ql ",
                        " rQ...Ql ",
                        " rQ...Ql ",
                        " rQ...Ql ",
                        " rWWWWWl ",
                        " rQ...Ql "),
                List.of( // 6
                        "  rQ.Ql  ",
                        "  rWWWl  ",
                        "  rQ.QlZ ",
                        "  rQ.Ql  ",
                        "  rQTQl  ",
                        "  rQ.Ql  ",
                        "  rQ.Ql  ",
                        "  rWWWl  ",
                        "  rQ.Ql  "),
                List.of( // 7
                        "   rQl   ",
                        "   rWl   ",
                        "   rQl Z ",
                        "   rQl   ",
                        "   rQl   ",
                        "   rQl   ",
                        "   rQl   ",
                        "   rWl   ",
                        "   rQl   "),
                List.of( // 8: First
                        "    R    ",
                        "    R    ",
                        "    R  Z ",
                        "    R    ",
                        "    R    ",
                        "    R    ",
                        "    R    ",
                        "    R    ",
                        "    R    "),
                List.of( // 9: Rauch aus dem Schornstein
                        "         ",
                        "         ",
                        "       f ",
                        "         ",
                        "         ",
                        "         ",
                        "         ",
                        "         ",
                        "         ")));
    }

    /**
     * Das Häuschen eines Nachbarn: 5 × 5 mit Satteldach, Tür nach Süden und Namensschild davor.
     * Der Plan ist 7 × 7 (ein Block Dachüberstand); die Tür liegt bei x = 3, z = 5, das Schild
     * (Zeichen 'Y') bei x = 5, z = 6. Platzhalter: {dach}, {wand}, {farbe} für Bett und Teppich
     * und {hobby}, ein ganzer Block-Text, der zum Charakter passt.
     */
    public static Bauplan bewohnerHaus() {
        Map<Character, String> p = new HashMap<>();
        p.put('F', "minecraft:mossy_cobblestone");
        p.put('P', "minecraft:spruce_planks");
        p.put('L', "minecraft:spruce_log");
        p.put('W', "minecraft:{wand}_planks");
        p.put('G', "minecraft:glass_pane[east=true,west=true]");
        p.put('I', "minecraft:glass_pane[north=true,south=true]");
        p.put('D', "minecraft:{wand}_door[half=lower,facing=north,hinge=left]");
        p.put('d', "minecraft:{wand}_door[half=upper,facing=north,hinge=left]");
        p.put('H', "minecraft:{farbe}_bed[part=head,facing=north]");
        p.put('h', "minecraft:{farbe}_bed[part=foot,facing=north]");
        p.put('c', "minecraft:{farbe}_carpet");
        p.put('X', "{hobby}");
        p.put('o', "minecraft:potted_cornflower");
        p.put('T', "minecraft:lantern[hanging=true]");
        p.put('r', "minecraft:{dach}_stairs[facing=east]");
        p.put('l', "minecraft:{dach}_stairs[facing=west]");
        p.put('Q', "minecraft:{dach}_planks");
        p.put('R', "minecraft:{dach}_slab[type=bottom]");
        p.put('Y', "minecraft:oak_sign[rotation=0]");
        return new Bauplan("bewohnerhaus", p, List.of(
                List.of( // 0: Fundament und Boden
                        "       ",
                        " FFFFF ",
                        " FPPPF ",
                        " FPPPF ",
                        " FPPPF ",
                        " FFFFF ",
                        "       "),
                List.of( // 1: Wände, Tür, Bett, Hobby, Schild
                        "       ",
                        " LWWWL ",
                        " WHcXW ",
                        " WhcoW ",
                        " W.c.W ",
                        " LWDWL ",
                        "     Y "),
                List.of( // 2: Fenster
                        "       ",
                        " LWGWL ",
                        " W...W ",
                        " I...I ",
                        " W...W ",
                        " LWdWL ",
                        "       "),
                List.of( // 3: Wandkrone
                        "       ",
                        " LWWWL ",
                        " W...W ",
                        " W...W ",
                        " W...W ",
                        " LWWWL ",
                        "       "),
                List.of( // 4: Traufe
                        "rQ...Ql",
                        "rWWWWWl",
                        "rQ...Ql",
                        "rQ...Ql",
                        "rQ...Ql",
                        "rWWWWWl",
                        "rQ...Ql"),
                List.of( // 5
                        " rQ.Ql ",
                        " rWWWl ",
                        " rQ.Ql ",
                        " rQTQl ",
                        " rQ.Ql ",
                        " rWWWl ",
                        " rQ.Ql "),
                List.of( // 6
                        "  rQl  ",
                        "  rWl  ",
                        "  rQl  ",
                        "  rQl  ",
                        "  rQl  ",
                        "  rWl  ",
                        "  rQl  "),
                List.of( // 7: First
                        "   R   ",
                        "   R   ",
                        "   R   ",
                        "   R   ",
                        "   R   ",
                        "   R   ",
                        "   R   ")));
    }

    /**
     * Das Bahnhofshäuschen auf dem Bahnsteig: offenes Dach auf vier Pfosten, Bank mit Blick auf die
     * Gleise, Abfahrtsglocke und ein hängendes Schild mit dem Stadtnamen (Zeichen 'Y').
     */
    public static Bauplan bahnhof() {
        Map<Character, String> p = new HashMap<>();
        p.put('F', "minecraft:spruce_fence");
        p.put('b', "minecraft:spruce_stairs[facing=south]");
        p.put('S', "minecraft:dark_oak_slab[type=bottom]");
        p.put('B', "minecraft:bell[attachment=ceiling,facing=south]");
        p.put('T', "minecraft:lantern[hanging=true]");
        p.put('Y', "minecraft:spruce_hanging_sign[rotation=0]");
        p.put('o', "minecraft:potted_red_tulip");
        return new Bauplan("bahnhof", p, List.of(
                List.of( // 0: Bahnsteig bleibt
                        "       ",
                        "       ",
                        "       ",
                        "       ",
                        "       "),
                List.of( // 1: Pfosten und Bank
                        "       ",
                        " F...F ",
                        " o...o ",
                        " FbbbF ",
                        "       "),
                List.of( // 2: Pfosten, Glocke, Laternen, Schild
                        " T   T ",
                        " F...F ",
                        "   B   ",
                        " F...F ",
                        "   Y   "),
                List.of( // 3: Dach
                        "SSSSSSS",
                        "SSSSSSS",
                        "SSSSSSS",
                        "SSSSSSS",
                        "SSSSSSS")));
    }
}
