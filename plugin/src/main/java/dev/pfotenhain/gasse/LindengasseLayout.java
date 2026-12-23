package dev.pfotenhain.gasse;

import dev.pfotenhain.stadt.Rauschen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Der Lageplan der Lindengasse, der gemeinsamen Einkaufsstraße aller Spieler: Gelände mit Wald und
 * Bach, Kopfsteinpflaster, Gehwege mit einer Lindenallee, Laternen und Bänken, der Lindenplatz mit
 * der alten Linde, Bahnhof und Gleis im Westen, die Ballonwiese im Osten und die Bauplätze der Häuser.
 *
 * <p>Reine Logik ohne Server und ohne Zufall: Generator, Dienst und Tests sehen immer dasselbe.
 * Weltkoordinaten, die Mitte des Lindenplatzes liegt bei (0, 0), x zeigt nach Osten, z nach Süden.
 * Die Häuser selbst stehen nicht hier, sondern als Baupläne in {@code lindengasse.yml}; der Plan
 * hält ihre Plätze frei und eben.</p>
 */
public final class LindengasseLayout {

    /** Oberkante von Gasse, Gehweg und Wiese. */
    public static final int BODEN = 64;
    /** Der Plan reicht in x und z von -R bis R - 1. */
    public static final int R = 112;
    private static final int S = 2 * R;
    /** Halbe Seitenlänge der Weltgrenze (um die Mitte). */
    public static final int GRENZE = 100;
    /** Kopfsteinpflaster bei |z| ≤ 3. */
    public static final int GASSE_HALB = 3;
    /** Gehweg und Baumstreifen bis |z| ≤ 8, die Häuser beginnen bei |z| = 9. */
    public static final int GEHWEG = 8;
    /** Vorderkante der Häuser auf beiden Seiten der Gasse. */
    public static final int FRONT = 9;
    /** So tief unter der Bodenhöhe liegt die unterste Schicht eines Kellers (der Club unter dem Sternenkeller). */
    public static final int KELLER_TIEFE = 24;
    /** Westende des Pflasters (vor dem Bahnhof) und Ostende (Weg zur Ballonwiese). */
    public static final int WEST = -79;
    public static final int OST = 57;
    /** Radius des Lindenplatzes. */
    public static final int PLATZ_R = 13;
    /** Wasserspiegel des Bachs. */
    public static final int WASSER = 62;
    /** Mittlerer Lauf des Bachs in x. */
    public static final int BACH = -66;
    /** Das Gleis (Nord-Süd) westlich des Bahnsteigs. */
    public static final int GLEIS = -95;
    /** Bis hierhin (|z|) ist das Gelände eben, dahinter steigen bewaldete Hügel an. */
    public static final int KERN_Z = 30;
    /** Die Ballonwiese im Osten. */
    public static final int WIESE_X = 58;

    private static final String GRAS = "minecraft:grass_block";
    private static final String ERDE = "minecraft:dirt";
    private static final String STAMM = "minecraft:dark_oak_log";
    private static final String LAUB = "minecraft:oak_leaves[persistent=true]";
    private static final String HECKE = "minecraft:flowering_azalea_leaves[persistent=true]";
    private static final String ZAUN = "minecraft:spruce_fence";
    private static final String LATERNE = "minecraft:lantern[hanging=false]";
    private static final String GELAENDER = "minecraft:stone_brick_wall";
    private static final String WIESENZAUN = "minecraft:oak_fence";
    private static final String SCHILF = "minecraft:sugar_cane";
    private static final String[] SEITEN = {"north", "east", "south", "west"};
    private static final int[] SEITE_DX = {0, 1, 0, -1};
    private static final int[] SEITE_DZ = {-1, 0, 1, 0};
    private static final String[] PFLASTER = {"minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:andesite",
            "minecraft:mossy_cobblestone", "minecraft:cracked_stone_bricks", "minecraft:polished_andesite"};
    private static final String[] BLUMEN = {"minecraft:dandelion", "minecraft:poppy", "minecraft:cornflower",
            "minecraft:oxeye_daisy", "minecraft:azure_bluet", "minecraft:allium", "minecraft:red_tulip",
            "minecraft:orange_tulip", "minecraft:white_tulip", "minecraft:pink_tulip", "minecraft:lily_of_the_valley"};
    private static final String[] WIESENBLUMEN = {"minecraft:dandelion", "minecraft:poppy", "minecraft:cornflower",
            "minecraft:oxeye_daisy", "minecraft:azure_bluet", "minecraft:short_grass", "minecraft:short_grass",
            "minecraft:short_grass"};

    /** Ein einzelner Block über der Geländesäule: Stamm, Laub, Laterne, Bank, Blume, Brücke … */
    public record Stueck(int y, String block) {
    }

    /**
     * Ein Bauplatz an der Gasse. (x, z) ist die Mitte der Vorderkante, die Vorderseite zeigt nach
     * {@code drehung} (0 Süden, 1 Westen, 2 Norden, 3 Osten; wie bei den Stadtprojekten). Ein Haus
     * darf höchstens {@code breite} × {@code tiefe} Blöcke groß sein (ungedreht gemessen).
     *
     * @param unten 0 für einen Platz auf der Erde; sonst ein Keller, dessen unterste Schicht so viele
     *              Blöcke unter der Bodenhöhe liegt (rundum Stein, oben bleibt die Gasse, wie sie ist)
     */
    public record Bauplatz(String id, int x, int z, int drehung, int breite, int tiefe, int unten) {

        public Bauplatz(String id, int x, int z, int drehung, int breite, int tiefe) {
            this(id, x, z, drehung, breite, tiefe, 0);
        }

        /** Liegt der Platz unter der Erde? */
        public boolean keller() {
            return unten > 0;
        }

        /** Höhe der untersten Schicht eines Hauses auf diesem Platz. */
        public int y() {
            return BODEN - unten;
        }

        /** Wie bisher (ohne „unten“ bei Plätzen auf der Erde), damit sich die Fingerabdrücke nicht ändern. */
        @Override
        public String toString() {
            return "Bauplatz[id=" + id + ", x=" + x + ", z=" + z + ", drehung=" + drehung + ", breite=" + breite
                    + ", tiefe=" + tiefe + (unten > 0 ? ", unten=" + unten : "") + "]";
        }

        /** Grundfläche bei voller Größe: [x1, z1, x2, z2] (einschließlich). */
        public int[] flaeche() {
            int links = breite / 2;
            int rechts = breite - 1 - links;
            return switch (drehung) {
                case 0 -> new int[]{x - links, z - tiefe + 1, x + rechts, z};
                case 2 -> new int[]{x - rechts, z, x + links, z + tiefe - 1};
                case 1 -> new int[]{x, z - rechts, x + tiefe - 1, z + links};
                default -> new int[]{x - tiefe + 1, z - links, x, z + rechts};
            };
        }

        public boolean enthaelt(int px, int pz, int rand) {
            int[] f = flaeche();
            return px >= f[0] - rand && px <= f[2] + rand && pz >= f[1] - rand && pz <= f[3] + rand;
        }
    }

    /** Ein Waldbaum (Bukkit-TreeType), gepflanzt vom Populator. */
    public record Baum(int x, int z, String art) {
    }

    /**
     * Bis 1.0 stand hinter dem Lindenplatz Wald, wo jetzt das Museum ist: die Stellen (x, z) der Bäume im
     * Haus und dicht daran. In einer älteren Welt fallen sie einmal, bevor gebaut wird.
     */
    public static final List<int[]> FRUEHERE_BAEUME = List.of(new int[]{-1, -28}, new int[]{5, -27}, new int[]{-15, -30},
            new int[]{-16, -28}, new int[]{-4, -33}, new int[]{2, -32}, new int[]{15, -33});
    /**
     * Bis 1.0 stand vor den heutigen Stiftertafeln eine Linde der Allee. In einer älteren Welt entsteht
     * dieses Stück Gehweg [x1, z1, x2, z2] einmal neu nach Plan.
     */
    public static final int[] FRUEHERE_LINDE = {-21, -GEHWEG, -11, -1};

    /**
     * Die Plätze für die Häuser aus lindengasse.yml: Nordseite von West nach Ost, das Museum am Kopf des
     * Lindenplatzes, dann die Südseite (mit dem Club im Keller); der Bahnhof steht zuerst, die Ballonwiese zuletzt.
     */
    public static final List<Bauplatz> PLAETZE = List.of(
            new Bauplatz("bahnhof", WEST - 1, 0, 3, 15, 9),
            new Bauplatz("haus_nw", -55, -FRONT, 0, 9, 11),
            new Bauplatz("atelier", -40, -FRONT, 0, 15, 13),
            new Bauplatz("laden", -24, -FRONT, 0, 13, 12),
            new Bauplatz("museum", 0, -PLATZ_R - 2, 0, 29, 16),
            new Bauplatz("brett", 14, -FRONT, 0, 7, 3),
            new Bauplatz("tafel", -14, -FRONT, 0, 7, 5),
            new Bauplatz("cafe", 26, -FRONT, 0, 17, 16),
            new Bauplatz("laube", 46, -FRONT, 0, 11, 11),
            new Bauplatz("sternenkeller", -55, FRONT, 2, 9, 11),
            // der Club unter dem Sternenkeller: Seine Tür (und die des Eingangs oben) führt per Teleport hin und her
            new Bauplatz("keller", -55, FRONT + 14, 0, 17, 17, KELLER_TIEFE),
            new Bauplatz("imkerei", -38, FRONT, 2, 17, 16),
            new Bauplatz("gaertnerei", -21, FRONT, 2, 13, 13),
            new Bauplatz("brunnen", 0, PLATZ_R + 2, 2, 7, 7),
            new Bauplatz("post", 15, FRONT, 2, 11, 11),
            new Bauplatz("wagen", 30, FRONT, 2, 13, 12),
            new Bauplatz("bank", 45, FRONT, 2, 13, 12),
            new Bauplatz("ballon", WIESE_X + 14, 0, 1, 15, 15));

    // ---- Daten ------------------------------------------------------------------------------------

    private final int[] hoehe = new int[S * S];
    private final int[] wasser = new int[S * S];
    private final String[] oben = new String[S * S];
    private final String[] unter = new String[S * S];
    private final boolean[] frei = new boolean[S * S];
    private final Map<Integer, List<Stueck>> stuecke = new HashMap<>();
    private final List<Baum> baeume = new ArrayList<>();
    private final Rauschen huegel = new Rauschen(0x4C696E64656EL);
    private final Rauschen wald = new Rauschen(0x57616C64L);

    private static LindengasseLayout instanz;

    private LindengasseLayout() {
        bauen();
    }

    /** Der Plan ist immer derselbe; er wird einmal berechnet. */
    public static synchronized LindengasseLayout get() {
        if (instanz == null) instanz = new LindengasseLayout();
        return instanz;
    }

    // ---- Abfragen ---------------------------------------------------------------------------------

    public static boolean imBereich(int x, int z) {
        return x >= -R && x < R && z >= -R && z < R;
    }

    private static int idx(int x, int z) {
        return (z + R) * S + (x + R);
    }

    /** y des obersten festen Blocks der Säule (bei Wasser: das Bett). */
    public int hoehe(int x, int z) {
        return imBereich(x, z) ? hoehe[idx(x, z)] : BODEN + 12;
    }

    /** y der Wasseroberfläche, 0 ohne Wasser. */
    public int wasser(int x, int z) {
        return imBereich(x, z) ? wasser[idx(x, z)] : 0;
    }

    /** Der oberste feste Block. */
    public String oben(int x, int z) {
        return imBereich(x, z) ? oben[idx(x, z)] : GRAS;
    }

    /** Die drei Blöcke darunter. */
    public String unter(int x, int z) {
        return imBereich(x, z) ? unter[idx(x, z)] : ERDE;
    }

    /** Was über dem Boden steht (sortiert nach y). */
    public List<Stueck> stuecke(int x, int z) {
        if (!imBereich(x, z)) return List.of();
        return stuecke.getOrDefault(idx(x, z), List.of());
    }

    public List<Baum> baeume() {
        return Collections.unmodifiableList(baeume);
    }

    /** Der Block an einer Stelle des Plans (ohne Häuser und ohne die Waldbäume). */
    public String block(int x, int y, int z) {
        if (!imBereich(x, z)) return "minecraft:air";
        for (Stueck s : stuecke(x, z)) {
            if (s.y() == y) return s.block();
        }
        int h = hoehe(x, z);
        if (y == h) return oben(x, z);
        if (y < h) return y >= h - 3 ? unter(x, z) : "minecraft:stone";
        return y <= wasser(x, z) ? "minecraft:water" : "minecraft:air";
    }

    public static Optional<Bauplatz> platz(String id) {
        return PLAETZE.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** Ankunft vor dem Bahnhof, Blick die Gasse entlang nach Osten. */
    public static double[] ankunft() {
        return new double[]{WEST + 2.5, BODEN + 1, 0.5, -90};
    }

    /** Liegt der Punkt innerhalb der Weltgrenze? */
    public static boolean drinnen(double x, double z) {
        return Math.abs(x) <= GRENZE && Math.abs(z) <= GRENZE;
    }

    /** Mitte des Bachs bei z (er schlängelt sich sanft von Nord nach Süd). */
    public static double bachMitte(int z) {
        return BACH + 3.0 * Math.sin(z / 13.0) + 1.4 * Math.sin(z / 5.3 + 1.0);
    }

    /** Halbe Breite des Bachs (ohne Ufer). */
    public static double bachBreite(int z) {
        return 2.3 + 0.6 * Math.sin(z / 9.0 + 2.0);
    }

    /** Liegt (x, z) auf dem Pflaster der Gasse (ohne Platz und Brücke)? */
    public static boolean gasse(int x, int z) {
        return x >= WEST && x <= OST && Math.abs(z) <= GASSE_HALB && !platz(x, z);
    }

    /** Liegt (x, z) auf dem Lindenplatz? */
    public static boolean platz(int x, int z) {
        return abstandAlteLinde(x, z) < PLATZ_R + 0.5;
    }

    /** Abstand zur Mitte der alten Linde (ihr Stamm ist 2 × 2 Blöcke groß). */
    public static double abstandAlteLinde(int x, int z) {
        return Math.hypot(x + 0.5, z + 0.5);
    }

    /** Alle Block-Texte, die der Plan benutzt (zum Vorbereiten der BlockData im Hauptthread). */
    public Set<String> alleBloecke() {
        Set<String> alle = new LinkedHashSet<>();
        for (int i = 0; i < S * S; i++) {
            alle.add(oben[i]);
            alle.add(unter[i]);
        }
        for (List<Stueck> l : stuecke.values()) {
            for (Stueck s : l) alle.add(s.block());
        }
        alle.add("minecraft:water");
        return alle;
    }

    // ---- Aufbau -----------------------------------------------------------------------------------

    private void bauen() {
        gelaende();
        bach();
        gleis();
        bauplaetze();
        gasseUndGehwege();
        lindenplatz();
        wiese();
        allee();
        laternenUndBaenke();
        bruecke();
        schilf();
        wald();
        verbinden();
        for (List<Stueck> l : stuecke.values()) l.sort((a, b) -> Integer.compare(a.y(), b.y()));
    }

    private void setzen(int x, int z, int h, String top, String sub) {
        if (!imBereich(x, z)) return;
        int i = idx(x, z);
        hoehe[i] = h;
        oben[i] = top;
        unter[i] = sub;
    }

    private void stueck(int x, int z, int y, String block) {
        if (!imBereich(x, z)) return;
        List<Stueck> l = stuecke.computeIfAbsent(idx(x, z), k -> new ArrayList<>());
        l.removeIf(s -> s.y() == y);
        l.add(new Stueck(y, block));
    }

    private boolean belegt(int x, int z) {
        return !imBereich(x, z) || stuecke.containsKey(idx(x, z)) || wasser[idx(x, z)] > 0 || frei[idx(x, z)];
    }

    /** Gleichmäßiger Wert in [0, 1) für eine Stelle (immer gleich). */
    static double zufall(int x, int z, int salz) {
        long h = 0x9E3779B97F4A7C15L * x ^ 0xC2B2AE3D27D4EB4FL * z ^ 0x165667B19E3779F9L * salz;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Ebener Kern, dahinter bewaldete Hügel, die zur Weltgrenze hin ansteigen. */
    private void gelaende() {
        for (int z = -R; z < R; z++) {
            for (int x = -R; x < R; x++) {
                double ueberZ = Math.max(0, Math.abs(z) - KERN_Z);
                double ueberX = Math.max(0, Math.max(x - 96, -98 - x));
                double anstieg = Math.min(14, (ueberZ + ueberX) * 0.32);
                double wellen = huegel.fbm(x / 23.0, z / 23.0, 3);
                double h = BODEN + anstieg + (anstieg > 0 ? wellen * Math.min(4, anstieg) : 0);
                int y = (int) Math.round(h);
                String top = GRAS;
                if (y > BODEN + 2) {
                    double w = wald.wert(x / 7.0, z / 7.0);
                    if (w > 0.45) top = "minecraft:podzol";
                    else if (w < -0.55) top = "minecraft:coarse_dirt";
                    else if (w > 0.3 && zufall(x, z, 3) < 0.3) top = "minecraft:moss_block";
                }
                setzen(x, z, y, top, ERDE);
            }
        }
    }

    /** Der Bach schlängelt sich von Nord nach Süd und gräbt sich sein Tal durch die Hügel. */
    private void bach() {
        for (int z = -R; z < R; z++) {
            double mitte = bachMitte(z);
            double breite = bachBreite(z);
            for (int x = -R; x < R; x++) {
                double d = Math.abs(x + 0.5 - mitte);
                int i = idx(x, z);
                if (d < breite) {
                    int tief = d < breite * 0.5 ? 3 : 2;
                    hoehe[i] = WASSER - tief;
                    oben[i] = zufall(x, z, 11) < 0.35 ? "minecraft:sand" : "minecraft:gravel";
                    unter[i] = "minecraft:gravel";
                    wasser[i] = WASSER;
                    if (d > breite * 0.6 && zufall(x, z, 12) < 0.07 && Math.abs(z) > GEHWEG + 2) {
                        stueck(x, z, WASSER + 1, "minecraft:lily_pad");
                    }
                } else if (d < breite + 1.6) {
                    hoehe[i] = WASSER + 1;
                    oben[i] = zufall(x, z, 13) < 0.5 ? "minecraft:sand" : "minecraft:gravel";
                    unter[i] = "minecraft:sand";
                } else if (d < 14) {
                    // das Tal: sanft hinab zum Ufer
                    int talHoehe = (int) Math.round(BODEN + Math.max(0, d - breite - 2.5) * 0.55);
                    if (hoehe[i] > talHoehe) {
                        hoehe[i] = talHoehe;
                        if (talHoehe <= BODEN + 1) oben[i] = GRAS;
                    }
                }
            }
        }
    }

    /** Schilf am Bach: auf Sand, der direkt neben dem Wasser und genauso hoch liegt (sonst wächst es nicht). */
    private void schilf() {
        for (int z = -R + 1; z < R - 1; z++) {
            for (int x = -R + 1; x < R - 1; x++) {
                int i = idx(x, z);
                if (Math.abs(z) <= GEHWEG + 2 || zufall(x, z, 14) >= 0.16 || wasser[i] > 0 || hoehe[i] != WASSER + 1
                        || frei[i] || stuecke.containsKey(i)) continue;
                if (wasser[i - 1] == 0 && wasser[i + 1] == 0 && wasser[i - S] == 0 && wasser[i + S] == 0) continue;
                setzen(x, z, WASSER, "minecraft:sand", "minecraft:sand");
                for (int k = 1; k <= 2 + (int) (zufall(x, z, 15) * 2); k++) stueck(x, z, WASSER + k, SCHILF);
            }
        }
    }

    /** Das Gleis zieht als ebene Schneise von Nord nach Süd durch den Wald. */
    private void gleis() {
        for (int z = -R; z < R; z++) {
            for (int x = GLEIS - 4; x <= GLEIS + 6; x++) {
                int i = idx(x, z);
                int d = Math.abs(x - GLEIS);
                if (x <= GLEIS + 2) {
                    setzen(x, z, BODEN, "minecraft:gravel", "minecraft:gravel");
                    if (d == 0) stueck(x, z, BODEN + 1, "minecraft:rail[shape=north_south]");
                } else if (hoehe[i] > BODEN) {
                    setzen(x, z, BODEN, GRAS, ERDE);
                }
                frei[i] = true;
            }
        }
        // der Bahnsteig
        for (int z = -16; z <= 16; z++) {
            for (int x = GLEIS + 3; x <= GLEIS + 6; x++) {
                setzen(x, z, BODEN, x == GLEIS + 3 ? "minecraft:polished_andesite" : "minecraft:smooth_stone", "minecraft:stone");
            }
        }
        // eine Bank und zwei Laternen am Bahnsteig
        for (int z : new int[]{-9, 9}) {
            stueck(GLEIS + 6, z, BODEN + 1, ZAUN);
            stueck(GLEIS + 6, z, BODEN + 2, ZAUN);
            stueck(GLEIS + 6, z, BODEN + 3, LATERNE);
        }
        stueck(GLEIS + 6, 12, BODEN + 1, "minecraft:spruce_trapdoor[facing=north,open=true]");
        stueck(GLEIS + 6, 13, BODEN + 1, "minecraft:spruce_stairs[facing=east]");
        stueck(GLEIS + 6, 14, BODEN + 1, "minecraft:spruce_stairs[facing=east]");
        stueck(GLEIS + 6, 15, BODEN + 1, "minecraft:spruce_trapdoor[facing=south,open=true]");
    }

    /** Die Bauplätze werden eben, mit Wiese, und bleiben frei von Bäumen und Deko (Keller nicht: die liegen unten). */
    private void bauplaetze() {
        for (Bauplatz p : PLAETZE) {
            if (p.keller()) continue;
            int[] f = p.flaeche();
            for (int z = f[1] - 1; z <= f[3] + 1; z++) {
                for (int x = f[0] - 1; x <= f[2] + 1; x++) {
                    if (!imBereich(x, z) || wasser[idx(x, z)] > 0) continue;
                    setzen(x, z, BODEN, GRAS, ERDE);
                    frei[idx(x, z)] = true;
                }
            }
        }
    }

    /** Kopfsteinpflaster, Bordsteine und Gehwege, dazu der Platz vor dem Bahnhof. */
    private void gasseUndGehwege() {
        for (int z = -GEHWEG; z <= GEHWEG; z++) {
            for (int x = WEST; x <= OST; x++) {
                if (platz(x, z) || wasser[idx(x, z)] > 0 || hoehe[idx(x, z)] == WASSER + 1) continue;
                int az = Math.abs(z);
                String top;
                if (az <= GASSE_HALB) top = pflaster(x, z);
                else if (az == GASSE_HALB + 1) top = "minecraft:polished_andesite";
                else top = zufall(x, z, 21) < 0.2 ? "minecraft:packed_mud" : "minecraft:mud_bricks";
                setzen(x, z, BODEN, top, "minecraft:stone");
            }
        }
        // Vorplatz des Bahnhofs bis zum Bahnsteig
        for (int z = -GEHWEG; z <= GEHWEG; z++) {
            for (int x = GLEIS + 7; x < WEST; x++) {
                if (PLAETZE.getFirst().enthaelt(x, z, 0)) continue;
                setzen(x, z, BODEN, pflaster(x, z), "minecraft:stone");
            }
        }
        // ein Weg vom Bahnsteig um den Bahnhof herum zur Gasse
        for (int x = GLEIS + 7; x <= WEST; x++) {
            for (int z = GEHWEG + 1; z <= GEHWEG + 2; z++) {
                setzen(x, z, BODEN, "minecraft:dirt_path", ERDE);
                frei[idx(x, z)] = true; // hier wächst nichts
            }
        }
    }

    private static String pflaster(int x, int z) {
        double r = zufall(x, z, 7);
        if (r < 0.34) return PFLASTER[0];
        if (r < 0.62) return PFLASTER[1];
        if (r < 0.78) return PFLASTER[2];
        if (r < 0.88) return PFLASTER[3];
        if (r < 0.95) return PFLASTER[4];
        return PFLASTER[5];
    }

    /** Der Lindenplatz: die alte Linde mit Rundbank, Pflasterringe, eine Hecke mit vier Durchgängen. */
    private void lindenplatz() {
        for (int z = -PLATZ_R - 1; z <= PLATZ_R; z++) {
            for (int x = -PLATZ_R - 1; x <= PLATZ_R; x++) {
                double d = abstandAlteLinde(x, z);
                if (d >= PLATZ_R + 0.5) continue;
                String top;
                if (d < 3.0) top = zufall(x, z, 31) < 0.5 ? "minecraft:rooted_dirt" : "minecraft:moss_block";
                else if (d < 4.2) top = "minecraft:spruce_planks";
                else if (d < 5.2) top = "minecraft:polished_andesite";
                else if (d >= 8.5 && d < 9.5) top = "minecraft:polished_andesite";
                else if (d >= PLATZ_R - 0.5) top = GRAS;
                else top = ((int) Math.floor(Math.toDegrees(Math.atan2(z + 0.5, x + 0.5)) / 15.0) & 1) == 0
                            ? "minecraft:stone_bricks" : "minecraft:polished_andesite";
                setzen(x, z, BODEN, top, "minecraft:stone");
                frei[idx(x, z)] = true;
                // Rundbank: Lehne zur Linde, man sitzt mit Blick auf den Platz
                if (d >= 3.0 && d < 4.2) stueck(x, z, BODEN + 1, rundbank(x, z));
                // Hecke mit Durchgängen für Gasse, Gehwege und die Wege nach Norden und Süden
                if (d >= PLATZ_R - 0.5 && Math.abs(z) > GEHWEG && Math.abs(x) > 2) {
                    stueck(x, z, BODEN + 1, HECKE);
                }
            }
        }
        // die alte Linde: Stamm 2 × 2, Wurzeln, eine große Krone
        for (int x = -1; x <= 0; x++) {
            for (int z = -1; z <= 0; z++) {
                for (int y = BODEN + 1; y <= BODEN + 9; y++) stueck(x, z, y, STAMM);
            }
        }
        int[][] wurzeln = {{-2, -1}, {1, 0}, {-1, 1}, {0, -2}, {-2, 0}, {1, -1}};
        for (int[] w : wurzeln) stueck(w[0], w[1], BODEN + 1, "minecraft:dark_oak_wood");
        krone(-0.5, BODEN + 12.5, -0.5, 7.5, 5.0, true);
        // vier Laternen auf dem Platz
        for (int[] l : new int[][]{{-8, -8}, {7, -8}, {-8, 7}, {7, 7}}) {
            stueck(l[0], l[1], BODEN + 1, ZAUN);
            stueck(l[0], l[1], BODEN + 2, ZAUN);
            stueck(l[0], l[1], BODEN + 3, LATERNE);
        }
    }

    /** Stufe der Rundbank: Die Lehne zeigt zur Linde. */
    private static String rundbank(int x, int z) {
        double dx = x + 0.5;
        double dz = z + 0.5;
        String richtung;
        if (Math.abs(dx) > Math.abs(dz) * 1.6) richtung = dx > 0 ? "west" : "east";
        else if (Math.abs(dz) > Math.abs(dx) * 1.6) richtung = dz > 0 ? "north" : "south";
        else return "minecraft:spruce_slab[type=bottom]";
        return "minecraft:spruce_stairs[facing=" + richtung + "]";
    }

    /** Die Ballonwiese: Gras, Wildblumen und ein Kiesweg von der Gasse zum Ballon. */
    private void wiese() {
        for (int z = -26; z <= 26; z++) {
            for (int x = WIESE_X; x <= 96; x++) {
                int i = idx(x, z);
                if (frei[i]) continue;
                setzen(x, z, BODEN, GRAS, ERDE);
                if (Math.abs(z) <= 1 && x <= PLAETZE.getLast().x()) {
                    setzen(x, z, BODEN, "minecraft:gravel", "minecraft:gravel");
                    frei[i] = true;
                    continue;
                }
                double r = zufall(x, z, 41);
                if (r < 0.22) stueck(x, z, BODEN + 1, WIESENBLUMEN[(int) (zufall(x, z, 42) * WIESENBLUMEN.length)]);
            }
        }
        // ein Zaun mit Tor am Eingang der Wiese
        for (int z = -GEHWEG - 2; z <= GEHWEG + 2; z++) {
            if (Math.abs(z) <= 2) continue;
            stueck(WIESE_X, z, BODEN + 1, WIESENZAUN);
        }
        stueck(WIESE_X, -3, BODEN + 2, LATERNE);
        stueck(WIESE_X, 3, BODEN + 2, LATERNE);
    }

    /** Die Linden der Allee auf beiden Seiten, mit Baumscheiben voller Blumen. */
    private void allee() {
        for (int seite : new int[]{-1, 1}) {
            for (int x = WEST + 3; x <= OST - 1; x += 12) {
                int z = seite * 6;
                if (!alleePlatz(x, z)) continue;
                linde(x, z);
            }
        }
    }

    private boolean alleePlatz(int x, int z) {
        if (Math.abs(x) <= PLATZ_R + 2) return false;
        if (Math.abs(x + 0.5 - bachMitte(z)) < bachBreite(z) + 4) return false;
        for (Bauplatz p : PLAETZE) {
            int seite = p.drehung() == 0 ? -1 : p.drehung() == 2 ? 1 : 0;
            if (seite != 0 && Integer.signum(z) == seite && Math.abs(x - p.x()) <= 2) return false; // nicht vor die Tür
        }
        return true;
    }

    private void linde(int x, int z) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                setzen(x + dx, z + dz, BODEN, GRAS, ERDE);
                if ((dx != 0 || dz != 0) && zufall(x + dx, z + dz, 51) < 0.6) {
                    stueck(x + dx, z + dz, BODEN + 1, BLUMEN[(int) (zufall(x + dx, z + dz, 52) * BLUMEN.length)]);
                }
            }
        }
        int stamm = 4 + (int) (zufall(x, z, 53) * 2);
        for (int y = BODEN + 1; y <= BODEN + stamm + 2; y++) stueck(x, z, y, STAMM);
        krone(x + 0.5, BODEN + stamm + 2.5, z + 0.5, 3.4, 3.2, false);
    }

    /**
     * Eine rundliche Krone (Ellipsoid) aus Laub, unten etwas flacher, am Rand leicht zerzaust.
     * Laub wächst nie in die Bauplätze, und der Stamm bleibt, wo er ist.
     */
    private void krone(double cx, double cy, double cz, double rx, double ry, boolean alt) {
        int x1 = (int) Math.floor(cx - rx - 1);
        int x2 = (int) Math.ceil(cx + rx + 1);
        int z1 = (int) Math.floor(cz - rx - 1);
        int z2 = (int) Math.ceil(cz + rx + 1);
        int y1 = (int) Math.floor(cy - ry);
        int y2 = (int) Math.ceil(cy + ry);
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (!imBereich(x, z) || imBauplatz(x, z)) continue;
                for (int y = y1; y <= y2; y++) {
                    double ny = (y + 0.5 - cy) / (y + 0.5 < cy ? ry * 0.8 : ry);
                    double nx = (x + 0.5 - cx) / rx;
                    double nz = (z + 0.5 - cz) / rx;
                    double d = nx * nx + ny * ny + nz * nz;
                    if (d > 1.0) continue;
                    if (d > 0.62 && zufall(x * 31 + y, z, alt ? 61 : 62) < 0.28) continue;
                    if (istStamm(x, z, y)) continue;
                    stueck(x, z, y, LAUB);
                }
            }
        }
    }

    private boolean istStamm(int x, int z, int y) {
        for (Stueck s : stuecke(x, z)) {
            if (s.y() == y && s.block().equals(STAMM)) return true;
        }
        return false;
    }

    private boolean imBauplatz(int x, int z) {
        for (Bauplatz p : PLAETZE) {
            if (!p.keller() && p.enthaelt(x, z, 0)) return true;
        }
        return false;
    }

    /** Laternen zwischen den Linden, Bänke an den Hauslücken. */
    private void laternenUndBaenke() {
        for (int seite : new int[]{-1, 1}) {
            for (int x = WEST + 9; x <= OST - 3; x += 12) {
                int z = seite * (GASSE_HALB + 2);
                if (Math.abs(x) <= PLATZ_R + 1 || Math.abs(x + 0.5 - bachMitte(z)) < bachBreite(z) + 3) continue;
                if (stuecke.containsKey(idx(x, z))) continue;
                stueck(x, z, BODEN + 1, ZAUN);
                stueck(x, z, BODEN + 2, ZAUN);
                stueck(x, z, BODEN + 3, LATERNE);
            }
        }
        // Bänke auf dem Gehweg, mit Blick auf die Gasse (die Lehne zeigt zum Haus)
        int[][] baenke = {{-35, -1}, {37, -1}, {-48, 1}, {24, 1}, {50, 1}};
        for (int[] b : baenke) {
            int z = b[1] * 7;
            String lehne = b[1] < 0 ? "north" : "south";
            int x = b[0];
            if (belegtFuerBank(x - 1, z) || belegtFuerBank(x + 2, z)) continue;
            stueck(x - 1, z, BODEN + 1, "minecraft:spruce_trapdoor[facing=west,open=true]");
            stueck(x, z, BODEN + 1, "minecraft:spruce_stairs[facing=" + lehne + "]");
            stueck(x + 1, z, BODEN + 1, "minecraft:spruce_stairs[facing=" + lehne + "]");
            stueck(x + 2, z, BODEN + 1, "minecraft:spruce_trapdoor[facing=east,open=true]");
        }
    }

    private boolean belegtFuerBank(int x, int z) {
        return !imBereich(x, z) || stuecke.containsKey(idx(x, z)) || wasser[idx(x, z)] > 0;
    }

    /** Eine Steinbrücke trägt Gasse und Gehwege über den Bach, mit Mauer als Geländer. */
    private void bruecke() {
        for (int z = -GEHWEG; z <= GEHWEG; z++) {
            double mitte = bachMitte(z);
            double breite = bachBreite(z) + 1.6;
            for (int x = (int) Math.floor(mitte - breite) - 1; x <= (int) Math.ceil(mitte + breite) + 1; x++) {
                int i = idx(x, z);
                boolean ueberWasser = wasser[i] > 0 || hoehe[i] == WASSER + 1;
                if (!ueberWasser) continue;
                int az = Math.abs(z);
                String deck = az <= GASSE_HALB ? pflaster(x, z) : "minecraft:stone_bricks";
                stueck(x, z, BODEN, deck);
                if (az == GEHWEG) stueck(x, z, BODEN + 1, GELAENDER);
                // Bogen unter dem Deck an den Ufern
                if (wasser[i] == 0) stueck(x, z, BODEN - 1, "minecraft:stone_bricks");
                if (az == GEHWEG && zufall(x, z, 71) < 0.5) stueck(x, z, BODEN - 1, "minecraft:mossy_stone_bricks");
            }
        }
    }

    /**
     * Der Wald hinter den Häusern und auf den Hügeln: Bäume auf einem leicht verschobenen Raster,
     * nicht im Bach, nicht am Gleis, nicht auf Bauplätzen und nicht an der Gasse.
     */
    private void wald() {
        for (int z = -R + 2; z < R - 2; z += 6) {
            for (int x = -R + 2; x < R - 2; x += 6) {
                int bx = x + (int) (zufall(x, z, 81) * 5) - 2;
                int bz = z + (int) (zufall(x, z, 82) * 5) - 2;
                if (!imBereich(bx, bz)) continue;
                boolean hinten = Math.abs(bz) >= 27 || bx < GLEIS - 6 || bx > 97;
                if (!hinten || belegtImUmkreis(bx, bz, 2)) continue;
                if (Math.abs(bx + 0.5 - bachMitte(bz)) < bachBreite(bz) + 4) continue;
                if (zufall(bx, bz, 83) < 0.12) continue; // ab und zu eine Lichtung
                int i = idx(bx, bz);
                double r = zufall(bx, bz, 84);
                String art;
                if (hoehe[i] > BODEN + 8) art = r < 0.55 ? "REDWOOD" : r < 0.8 ? "TALL_REDWOOD" : "BIRCH";
                else art = r < 0.45 ? "TREE" : r < 0.75 ? "BIRCH" : r < 0.9 ? "BIG_TREE" : "DARK_OAK";
                baeume.add(new Baum(bx, bz, art));
                // Farn und Gras unter den Bäumen
                for (int k = 0; k < 3; k++) {
                    int fx = bx + (int) (zufall(bx, bz, 85 + k) * 7) - 3;
                    int fz = bz + (int) (zufall(bx, bz, 88 + k) * 7) - 3;
                    if (!belegt(fx, fz) && Math.abs(fz) > KERN_Z - 4 && waechst(fx, fz)) {
                        stueck(fx, fz, hoehe[idx(fx, fz)] + 1, k == 0 ? "minecraft:fern" : "minecraft:short_grass");
                    }
                }
            }
        }
        // ein paar Sträucher und Blumen in den Lücken zwischen den Häusern
        for (int z = -KERN_Z + 3; z <= KERN_Z - 3; z++) {
            for (int x = GLEIS + 8; x <= 96; x++) {
                if (Math.abs(z) <= GEHWEG || belegt(x, z) || platz(x, z) || !waechst(x, z)) continue;
                int y = hoehe[idx(x, z)] + 1;
                double r = zufall(x, z, 91);
                if (r < 0.025) stueck(x, z, y, "minecraft:azalea_leaves[persistent=true]");
                else if (r < 0.07) stueck(x, z, y, BLUMEN[(int) (zufall(x, z, 92) * BLUMEN.length)]);
                else if (r < 0.16) stueck(x, z, y, "minecraft:short_grass");
            }
        }
    }

    /** Liegt hier Erde obenauf, in der etwas wächst (nicht der Kies und Sand am Bach)? */
    private boolean waechst(int x, int z) {
        String o = oben[idx(x, z)];
        return o.equals(GRAS) || o.equals("minecraft:podzol") || o.equals("minecraft:coarse_dirt") || o.equals("minecraft:moss_block");
    }

    /**
     * Zäune und Mauern schließen an ihresgleichen daneben an, wie von Hand gesetzt. Gebaut wird ohne
     * Blockupdates, sonst stünden sie als einzelne Pfosten nebeneinander.
     */
    private void verbinden() {
        Map<Integer, Stueck> neu = new HashMap<>();
        for (Map.Entry<Integer, List<Stueck>> e : stuecke.entrySet()) {
            int x = e.getKey() % S - R;
            int z = e.getKey() / S - R;
            for (Stueck s : e.getValue()) {
                boolean mauer = s.block().equals(GELAENDER);
                if (!mauer && !s.block().equals(WIESENZAUN)) continue;
                List<String> zustand = new ArrayList<>();
                List<String> seiten = new ArrayList<>();
                for (int k = 0; k < 4; k++) {
                    String seite = SEITEN[k];
                    if (stuecke(x + SEITE_DX[k], z + SEITE_DZ[k]).stream().noneMatch(n -> n.equals(s))) continue;
                    seiten.add(seite);
                    zustand.add(seite + (mauer ? "=low" : "=true"));
                }
                if (seiten.isEmpty()) continue;
                // eine Mauer, die gerade durchläuft, hat keinen Pfosten
                if (mauer) zustand.add("up=" + !(seiten.equals(List.of("north", "south")) || seiten.equals(List.of("east", "west"))));
                neu.put(e.getKey(), new Stueck(s.y(), s.block() + "[" + String.join(",", zustand) + "]"));
            }
        }
        neu.forEach((i, s) -> stueck(i % S - R, i / S - R, s.y(), s.block()));
    }

    private boolean belegtImUmkreis(int x, int z, int r) {
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                int px = x + dx;
                int pz = z + dz;
                if (!imBereich(px, pz)) return true;
                int i = idx(px, pz);
                if (frei[i] || wasser[i] > 0 || (Math.abs(pz) <= GEHWEG && px >= WEST && px <= OST)) return true;
            }
        }
        return false;
    }
}
