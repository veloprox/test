package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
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
            if (schicht.size() != t) throw new IllegalArgumentException(T.t("{0}: Schicht {1} hat {2} Reihen statt {3}", name, y, schicht.size(), t));
            for (String reihe : schicht) {
                if (reihe.length() != b) throw new IllegalArgumentException(T.t("{0}: Schicht {1}, Reihe \"{2}\" ist nicht {3} breit", name, y, reihe, b));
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

    /** Das Zeichen an (x, y, z) relativ zur Ecke; außerhalb des Plans ein Leerzeichen. */
    public char zeichen(int x, int y, int z) {
        if (y < 0 || y >= hoehe() || z < 0 || z >= tiefe() || x < 0 || x >= breite()) return ' ';
        return schichten.get(y).get(z).charAt(x);
    }

    // ---- Drehen -------------------------------------------------------------------------------------

    private static final String[] RICHTUNGEN = {"north", "east", "south", "west"};

    /**
     * Der Plan um {@code viertel} Vierteldrehungen im Uhrzeigersinn gedreht (von oben gesehen, Norden
     * oben): Was nach Norden zeigte, zeigt danach nach Osten. Aus (x, z) wird (tiefe - 1 - z, x).
     * Blockzustände drehen mit: facing, axis, rotation, Schienen und die Seiten von Zäunen und Mauern.
     */
    public Bauplan gedreht(int viertel) {
        int v = Math.floorMod(viertel, 4);
        if (v == 0) return this;
        Map<Character, String> p = new HashMap<>();
        palette.forEach((k, id) -> p.put(k, drehen(id, v)));
        List<List<String>> neu = new ArrayList<>();
        for (List<String> schicht : schichten) {
            List<String> s = schicht;
            for (int i = 0; i < v; i++) s = vierteldrehung(s);
            neu.add(s);
        }
        return new Bauplan(name, p, neu);
    }

    /** Eine Schicht einmal im Uhrzeigersinn: aus (x, z) wird (tiefe - 1 - z, x). */
    private static List<String> vierteldrehung(List<String> reihen) {
        int b = reihen.getFirst().length();
        int t = reihen.size();
        List<String> out = new ArrayList<>(b);
        for (int z = 0; z < b; z++) {
            StringBuilder reihe = new StringBuilder(t);
            for (int x = 0; x < t; x++) reihe.append(reihen.get(t - 1 - x).charAt(z));
            out.add(reihe.toString());
        }
        return out;
    }

    /** Wo eine Stelle (x, z) eines Plans mit dieser Breite und Tiefe nach der Drehung liegt. */
    public static int[] drehen(int x, int z, int breite, int tiefe, int viertel) {
        int v = Math.floorMod(viertel, 4);
        int b = breite;
        int t = tiefe;
        for (int i = 0; i < v; i++) {
            int nx = t - 1 - z;
            z = x;
            x = nx;
            int tausch = b;
            b = t;
            t = tausch;
        }
        return new int[]{x, z};
    }

    /** Dreht einen Block-Text ("minecraft:oak_stairs[facing=north]") um Vierteldrehungen im Uhrzeigersinn. */
    public static String drehen(String id, int viertel) {
        int v = Math.floorMod(viertel, 4);
        int k = id.indexOf('[');
        if (v == 0 || k < 0 || !id.endsWith("]")) return id;
        List<String> out = new ArrayList<>();
        for (String eintrag : id.substring(k + 1, id.length() - 1).split(",")) {
            int gleich = eintrag.indexOf('=');
            if (gleich < 0) {
                out.add(eintrag);
                continue;
            }
            String schluessel = eintrag.substring(0, gleich);
            String wert = eintrag.substring(gleich + 1);
            switch (schluessel) {
                case "facing" -> wert = richtung(wert, v);
                case "axis" -> {
                    if (v % 2 == 1) wert = wert.equals("x") ? "z" : wert.equals("z") ? "x" : wert;
                }
                case "rotation" -> wert = String.valueOf((Integer.parseInt(wert) + 4 * v) % 16);
                case "north", "east", "south", "west" -> schluessel = richtung(schluessel, v);
                case "shape" -> wert = schiene(wert, v);
                default -> {
                    // alles andere (half, open, part, hinge, type …) hängt nicht an der Himmelsrichtung
                }
            }
            out.add(schluessel + "=" + wert);
        }
        return id.substring(0, k) + "[" + String.join(",", out) + "]";
    }

    private static String richtung(String r, int v) {
        for (int i = 0; i < RICHTUNGEN.length; i++) {
            if (RICHTUNGEN[i].equals(r)) return RICHTUNGEN[(i + v) % 4];
        }
        return r;
    }

    /** Schienenformen: north_south, ascending_east, south_west … (Treppenformen bleiben, wie sie sind). */
    private static String schiene(String s, int v) {
        if (s.startsWith("ascending_")) return "ascending_" + richtung(s.substring("ascending_".length()), v);
        String[] t = s.split("_");
        if (t.length != 2 || richtung(t[0], 0).equals(richtung(t[0], 1)) || richtung(t[1], 0).equals(richtung(t[1], 1))) {
            return s;
        }
        String a = richtung(t[0], v);
        String b = richtung(t[1], v);
        boolean aNs = a.equals("north") || a.equals("south");
        boolean bNs = b.equals("north") || b.equals("south");
        if (aNs == bNs) return aNs ? "north_south" : "east_west";
        return aNs ? a + "_" + b : b + "_" + a;
    }

    /** Block-Text eines Zeichens mit eingesetzten Platzhaltern. */
    public String block(char zeichen, Map<String, String> werte) {
        if (zeichen == '.') return "minecraft:air";
        String id = palette.get(zeichen);
        for (Map.Entry<String, String> e : werte.entrySet()) id = id.replace("{" + e.getKey() + "}", e.getValue());
        return id;
    }

    /**
     * Baut den Plan mit der Nordwest-Ecke der untersten Schicht bei (x0, y0, z0). Danach verschwinden Pflanzen,
     * die dadurch ihren Boden verloren haben, und unter festen Blöcken wird aus Trampelpfad Erde. Nur im Hauptthread.
     */
    public void bauen(World welt, int x0, int y0, int z0, Map<String, String> werte) {
        for (int y = 0; y < schichten.size(); y++) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    char c = reihe.charAt(x);
                    if (c == ' ') continue;
                    Block b = welt.getBlockAt(x0 + x, y0 + y, z0 + z);
                    halbePflanzeWeg(b);
                    b.setBlockData(daten(block(c, werte)), false);
                }
            }
        }
        for (int[] c : zellen()) Halt.nachbessern(welt.getBlockAt(x0 + c[0], y0 + c[1], z0 + c[2]));
    }

    /** Zwei Blöcke hohe Pflanzen an Land (hohes Gras, Farn, Flieder …). */
    private static final java.util.Set<Material> DOPPELT = java.util.EnumSet.of(Material.TALL_GRASS, Material.LARGE_FERN,
            Material.LILAC, Material.PEONY, Material.ROSE_BUSH, Material.SUNFLOWER, Material.PITCHER_PLANT);

    /**
     * Überbaut ein Plan eine Hälfte einer hohen Pflanze, verschwindet auch die andere. Gebaut wird
     * ohne Blockupdates, sonst bliebe sie halb in der Luft stehen.
     */
    private static void halbePflanzeWeg(Block b) {
        Material t = b.getType();
        if (!DOPPELT.contains(t)) return;
        for (int dy = -1; dy <= 1; dy += 2) {
            Block n = b.getRelative(0, dy, 0);
            if (n.getType() == t) n.setType(Material.AIR, false);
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

    /** Setzt überall, wo der Plan etwas baut, denselben Block (z. B. Stein, wenn ein Zimmer verschwindet). */
    public void fuellen(World welt, int x0, int y0, int z0, BlockData block) {
        for (int y = schichten.size() - 1; y >= 0; y--) {
            List<String> schicht = schichten.get(y);
            for (int z = 0; z < schicht.size(); z++) {
                String reihe = schicht.get(z);
                for (int x = 0; x < reihe.length(); x++) {
                    if (reihe.charAt(x) != ' ') welt.getBlockAt(x0 + x, y0 + y, z0 + z).setBlockData(block, false);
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
        List<Bauplan> plaene = new ArrayList<>(List.of(haus(), bahnhof(), bewohnerHaus(), nachbarZimmer()));
        plaene.addAll(dev.pfotenhain.haus.Fassade.alle());
        for (int v = 0; v < 4; v++) {
            plaene.add(tafel().gedreht(v));
            plaene.add(dev.pfotenhain.gemeinde.Rathaus.plan(v));
        }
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
     * Das Häuschen eines Nachbarn von außen: 5 × 5 mit Satteldach, Tür nach Süden, Klingel daneben und
     * Namensschild davor. Der Plan ist 7 × 7 (ein Block Dachüberstand); die Tür liegt bei x = 3, z = 5,
     * die Klingel (Zeichen 'K') bei x = 4, z = 6 an der Wand, das Schild ('Y') bei x = 5, z = 6.
     * Wohnen tut der Nachbar im Zimmer darunter ({@link #nachbarZimmer()}): Innen ist das Häuschen
     * zu. Hinter jedem Fenster liegt eine kleine Nische ('N') vor dem Vorhang ('V'); dort leuchtet das
     * Licht von drinnen. Platzhalter: {dach}, {wand} und {farbe} für die Vorhänge.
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
        p.put('V', "minecraft:{farbe}_wool");
        p.put('N', "minecraft:air");
        p.put('K', "minecraft:{wand}_button[face=wall,facing=south]");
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
                List.of( // 1: Wände, Tür, Schild (innen zu)
                        "       ",
                        " LWWWL ",
                        " WPPPW ",
                        " WPPPW ",
                        " WPPPW ",
                        " LWDWL ",
                        "     Y "),
                List.of( // 2: Fenster, dahinter Nische und Vorhang; Klingel neben der Tür
                        "       ",
                        " LWGWL ",
                        " WVNVW ",
                        " INVNI ",
                        " WVPVW ",
                        " LWdWL ",
                        "    K  "),
                List.of( // 3: Wandkrone (innen zu)
                        "       ",
                        " LWWWL ",
                        " WPPPW ",
                        " WPPPW ",
                        " WPPPW ",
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
                        " rQ.Ql ",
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
     * Das Zimmer eines Nachbarn tief unter seinem Häuschen: 7 × 7 Blöcke und 4 hoch, mit Wänden, Boden,
     * Decke, drei Fenstern mit Ausblick, Tür, Bett und Hobby-Block. Der Plan ist 11 × 11 (Wände und
     * Ausblick hinter den Fenstern); seine Mitte liegt unter der Mitte des Grundstücks, Schicht 0 ist der
     * Boden. Leerzeichen lassen den Stein stehen. Lagen siehe {@link Nachbarzimmer}. Platzhalter: {dach}
     * für den Boden, {wand} für Wände, Decke und Tür, {farbe} fürs Bett und {hobby}.
     */
    public static Bauplan nachbarZimmer() {
        Map<Character, String> p = new HashMap<>();
        p.put('B', "minecraft:{dach}_planks");
        p.put('W', "minecraft:{wand}_planks");
        p.put('C', "minecraft:stripped_{wand}_wood");
        p.put('G', "minecraft:glass_pane[east=true,west=true]");
        p.put('I', "minecraft:glass_pane[north=true,south=true]");
        p.put('M', "minecraft:moss_block");
        p.put('S', "minecraft:light_blue_concrete");
        p.put('D', "minecraft:{wand}_door[half=lower,facing=north,hinge=left]");
        p.put('d', "minecraft:{wand}_door[half=upper,facing=north,hinge=left]");
        p.put('P', "minecraft:spruce_planks");
        p.put('H', "minecraft:{farbe}_bed[part=head,facing=north]");
        p.put('h', "minecraft:{farbe}_bed[part=foot,facing=north]");
        p.put('X', "{hobby}");
        String leer = "           ";
        String boden = " BBBBBBBBB ";
        String wand = " WWWWWWWWW ";
        String luft = " W.......W ";
        String decke = " CCCCCCCCC ";
        return new Bauplan("nachbarzimmer", p, List.of(
                List.of(leer, boden, boden, boden, boden, boden, boden, boden, boden, boden, leer), // 0: Boden
                List.of( // 1: Bett, Hobby, Tür
                        leer,
                        wand,
                        " WH.....XW ",
                        " Wh......W ",
                        luft, luft, luft, luft, luft,
                        " WWWWDWWWW ",
                        "     P     "),
                List.of( // 2: Fenster (unten Hecke)
                        "     M     ",
                        " WWWWGWWWW ",
                        luft, luft, luft,
                        "MI.......IM",
                        luft, luft, luft,
                        " WWWWdWWWW ",
                        "     P     "),
                List.of( // 3: Fenster (oben Himmel)
                        "     S     ",
                        " WWWWGWWWW ",
                        luft, luft, luft,
                        "SI.......IS",
                        luft, luft, luft,
                        wand,
                        leer),
                List.of(leer, wand, luft, luft, luft, luft, luft, luft, luft, wand, leer), // 4
                List.of(leer, decke, decke, decke, decke, decke, decke, decke, decke, decke, leer))); // 5: Decke
    }

    /**
     * Die Stadttafel am Rand des Stadtplatzes: zwei Pfosten, ein Brett mit drei Schildern ('Y') und
     * ein kleines Dach. Vorne (Süden) hängen die Schilder; ein Klick öffnet die Stadtmappe.
     * Unterste Schicht = Bodenhöhe (bleibt).
     */
    public static Bauplan tafel() {
        Map<Character, String> p = new HashMap<>();
        p.put('L', "minecraft:spruce_log[axis=y]");
        p.put('P', "minecraft:spruce_planks");
        p.put('Y', "minecraft:spruce_wall_sign[facing=south]");
        p.put('S', "minecraft:spruce_slab[type=bottom]");
        p.put('T', "minecraft:lantern[hanging=true]");
        return new Bauplan("tafel", p, List.of(
                List.of( // 0: Boden bleibt
                        "     ",
                        "     "),
                List.of( // 1: Pfosten
                        "L...L",
                        "     "),
                List.of( // 2: Brett und Schilder
                        "LPPPL",
                        " YYY "),
                List.of( // 3: Brett, Laternen unter dem Dach
                        "LPPPL",
                        "T...T"),
                List.of( // 4: Dach
                        "SSSSS",
                        "SSSSS")));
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
