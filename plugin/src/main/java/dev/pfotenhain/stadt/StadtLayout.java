package dev.pfotenhain.stadt;

import dev.pfotenhain.natur.Kreatur;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Der Plan einer Stadt: Anhöhe mit Quelle und Bahnhof im Norden, die Ebene mit Dorfplatz und
 * Haus, ein Fluss mit zwei Wasserfällen, Teiche, Strand und Meer im Süden, ringsum bewaldete
 * Hügel. Rein rechnerisch und deterministisch: derselbe Startwert ergibt immer dieselbe Stadt.
 * Alle Koordinaten sind relativ zur Stadtmitte.
 */
public final class StadtLayout {

    /** Halbe Kantenlänge des berechneten Bereichs. Außerhalb liegt offenes Meer. */
    public static final int R = 128;
    private static final int S = 2 * R;
    /** Die Stadt reicht in x von -HALB bis HALB … */
    public static final int HALB = 80;
    /** … und in z vom Nordrand bis ins Meer. */
    public static final int NORD = -80;
    /** Halbe Größe der Weltgrenze um die Stadtmitte. */
    public static final int GRENZE = 88;
    /** Oberste Blöcke von Ebene und Anhöhe sowie die Höhe des Meeresspiegels. */
    public static final int BODEN = 64;
    public static final int OBEN = 68;
    public static final int WASSER = 60;
    /** Reihe mit den Gleisen am Nordrand. */
    public static final int GLEIS = -79;
    /** In neuen Städten wächst so nah am Gleis (Abstand in z) kein Baum (ab Fassung 2). */
    static final int GLEIS_FREI = 6;
    /** Halbe Größe des Grundstücks fürs Haus (13 × 13). */
    public static final int HAUS_RAND = 6;
    /** Halbe Größe eines Grundstücks für Nachbarn (11 × 11); das Häuschen darauf misst 5 × 5. */
    public static final int GRUND_RAND = 5;
    /** So viele Grundstücke für Nachbarn bekommt eine Stadt (höchstens). */
    public static final int GRUNDSTUECKE = 6;
    /**
     * Fassungen des Plans. 1: bis Version 1.0 (große Eiche mitten auf dem Dorfplatz). 2: ab 1.1 (dort
     * wächst der Gründungsbaum). Eine Stadt behält ihre Fassung, sonst passte der Plan nicht mehr zur Welt.
     */
    public static final int ALTE_FASSUNG = 1;
    public static final int FASSUNG = 2;
    /**
     * So viele Bäume wachsen ab Fassung 2 im Ort, in Hainen und einzeln. Der Stadtbericht gibt dafür
     * zwei Punkte (70 bis 99 Bäume), mit den vielen Blumen hat eine neue Stadt so drei Pfoten wie früher.
     */
    public static final int BAEUME_MIN = 76;
    public static final int BAEUME_MAX = 92;
    /** So viele Blumen blühen ab Fassung 2 mindestens (fünf Punkte im Stadtbericht gibt es ab 300). */
    public static final int BLUMEN_MIN = 340;
    /** So viele Obstbäume pflanzt Mira bei der Gründung auf die Obstwiese (seit 1.1, in allen Städten). */
    public static final int OBSTBAEUME = 6;
    /** So weit stehen die Stämme auf der Obstwiese mindestens auseinander. */
    static final double OBST_ABSTAND = 6;

    public enum Feld {
        GRAS, WALD, SAND, PLATZ, BAHNSTEIG, GLEIS, RAMPE, FLUSS, TEICH, MEER;

        public boolean nass() {
            return this == FLUSS || this == TEICH || this == MEER;
        }
    }

    /** Material der obersten Schichten. */
    public enum Boden {
        GRAS("minecraft:grass_block"), ERDE("minecraft:dirt"), GROBERDE("minecraft:coarse_dirt"),
        PODSOL("minecraft:podzol"), SAND("minecraft:sand"), SANDSTEIN("minecraft:sandstone"),
        KIES("minecraft:gravel"), TON("minecraft:clay"), STEIN("minecraft:stone"),
        KOPFSTEIN("minecraft:cobblestone"), LEHMZIEGEL("minecraft:mud_bricks"),
        STAMPFLEHM("minecraft:packed_mud"), ZIEGEL("minecraft:bricks"), PFAD("minecraft:dirt_path"),
        ANDESIT("minecraft:polished_andesite"), MOOS("minecraft:moss_block"),
        // neue Werte nur hinten anhängen: Fassung 1 rechnet mit den Nummern der alten
        WURZELERDE("minecraft:rooted_dirt");

        public final String id;

        Boden(String id) {
            this.id = id;
        }
    }

    public enum Baumart {
        EICHE("TREE"), BIRKE("BIRCH"), GROSSE_EICHE("BIG_TREE"), KIRSCHE("CHERRY"), AZALEE("AZALEA"),
        FICHTE("REDWOOD"), HOHE_FICHTE("TALL_REDWOOD"), DUNKELEICHE("DARK_OAK");

        /** Name der Bukkit-TreeType-Konstante. */
        public final String treeType;

        Baumart(String treeType) {
            this.treeType = treeType;
        }
    }

    public record Punkt(int x, int z) {
        public double abstand(int ox, int oz) {
            return Math.hypot(x - ox, z - oz);
        }
    }

    /** Ein einzelner Block über der Geländesäule, z. B. Treppe, Zaun, Laterne, Blume, fallendes Wasser. */
    public record Stueck(int y, String block) {
    }

    public record Baum(int x, int z, Baumart art) {
    }

    public record Bruecke(int x1, int x2, int z) {
    }

    /** Rampe: Mitte in x, erste Reihe in z; strand = hinunter zum Strand, sonst hinauf zur Anhöhe. */
    public record Rampe(int x, int z, boolean strand) {
    }

    private static final String[] BLUMEN = {"minecraft:dandelion", "minecraft:poppy", "minecraft:cornflower",
            "minecraft:oxeye_daisy", "minecraft:azure_bluet", "minecraft:allium", "minecraft:red_tulip",
            "minecraft:orange_tulip", "minecraft:white_tulip", "minecraft:pink_tulip", "minecraft:lily_of_the_valley"};
    private static final String FALLEND = "minecraft:water[level=8]";
    private static final String KANTE = "minecraft:water[level=1]";

    /** Ist das Stück eine der Wildblumen, die der Plan verstreut? */
    public static boolean istBlume(String block) {
        for (String b : BLUMEN) {
            if (b.equals(block)) return true;
        }
        return false;
    }

    /** Pflanzen der Natur ab Fassung 2, die man pflücken darf und über die gebaut werden darf. */
    private static final Set<String> PFLANZEN = Set.of("minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern",
            "minecraft:large_fern", "minecraft:leaf_litter", "minecraft:pink_petals", "minecraft:wildflowers",
            "minecraft:bush", "minecraft:firefly_bush", "minecraft:brown_mushroom", "minecraft:red_mushroom",
            "minecraft:short_dry_grass", "minecraft:tall_dry_grass", "minecraft:lilac", "minecraft:peony",
            "minecraft:rose_bush");
    /** Einfache Blöcke der Natur ab Fassung 2 (ohne Zustände). */
    private static final String[] NATUR = {"minecraft:short_grass", "minecraft:fern", "minecraft:bush",
            "minecraft:firefly_bush", "minecraft:brown_mushroom", "minecraft:red_mushroom", "minecraft:azalea",
            "minecraft:flowering_azalea", "minecraft:moss_carpet", "minecraft:lily_pad", "minecraft:seagrass",
            "minecraft:short_dry_grass", "minecraft:tall_dry_grass", "minecraft:mossy_cobblestone",
            "minecraft:cobblestone", "minecraft:andesite", "minecraft:stone", "minecraft:tuff"};
    /** Zwei Blöcke hohe Pflanzen (untere und obere Hälfte). */
    private static final String[] DOPPELT = {"tall_grass", "large_fern", "tall_seagrass", "lilac", "peony", "rose_bush"};
    private static final String[] HOLZ = {"oak", "birch", "spruce", "dark_oak", "cherry"};
    private static final String[] RICHTUNGEN = {"north", "east", "south", "west"};
    private static final String[] STEINE = {"minecraft:mossy_cobblestone", "minecraft:mossy_cobblestone",
            "minecraft:cobblestone", "minecraft:andesite", "minecraft:stone", "minecraft:tuff"};

    /**
     * Ist das Stück eine Pflanze aus dem Plan (Blume, Gras, Farn, Laub, Pilz …)? Über Pflanzen darf
     * gebaut werden; Findlinge, Totholz, Zäune und Laternen bleiben stehen.
     */
    public static boolean istPflanze(String block) {
        if (istBlume(block)) return true;
        int k = block.indexOf('[');
        return PFLANZEN.contains(k < 0 ? block : block.substring(0, k));
    }

    /** Alle Blöcke, die ein Plan je enthalten kann (zum Vorbereiten der BlockData im Hauptthread). */
    public static List<String> alleBloecke() {
        List<String> alle = new ArrayList<>();
        for (Boden b : Boden.values()) alle.add(b.id);
        alle.addAll(List.of(BLUMEN));
        alle.addAll(List.of(FALLEND, KANTE, "minecraft:spruce_fence", "minecraft:lantern[hanging=false]",
                "minecraft:spruce_stairs[facing=east]", "minecraft:spruce_stairs[facing=west]",
                "minecraft:rail[shape=east_west]", "minecraft:spruce_planks",
                "minecraft:sandstone_stairs[facing=north]", "minecraft:mossy_cobblestone_stairs[facing=north]"));
        for (boolean ost : new boolean[]{false, true}) {
            for (boolean west : new boolean[]{false, true}) {
                alle.add("minecraft:spruce_fence[east=" + ost + ",west=" + west + "]");
            }
        }
        alle.addAll(List.of(NATUR));
        for (String d : DOPPELT) {
            alle.add(doppelt(d, false));
            alle.add(doppelt(d, true));
        }
        for (String h : HOLZ) {
            alle.add(stamm(h, true));
            alle.add(stamm(h, false));
        }
        for (int r = 0; r < RICHTUNGEN.length; r++) {
            for (int n = 1; n <= 4; n++) {
                alle.add(laub(r, n));
                alle.add(rosablueten(r, n));
                alle.add(wildblumen(r, n));
            }
        }
        return alle.stream().distinct().toList();
    }

    private static String doppelt(String name, boolean oben) {
        return "minecraft:" + name + "[half=" + (oben ? "upper" : "lower") + "]";
    }

    private static String stamm(String holz, boolean entlangX) {
        return "minecraft:" + holz + "_log[axis=" + (entlangX ? "x" : "z") + "]";
    }

    /** Laubstreu, Rosablüten und Wildblumen: Richtung (0–3) und Anzahl (1–4). */
    private static String laub(int richtung, int anzahl) {
        return "minecraft:leaf_litter[facing=" + RICHTUNGEN[richtung] + ",segment_amount=" + anzahl + "]";
    }

    private static String rosablueten(int richtung, int anzahl) {
        return "minecraft:pink_petals[facing=" + RICHTUNGEN[richtung] + ",flower_amount=" + anzahl + "]";
    }

    private static String wildblumen(int richtung, int anzahl) {
        return "minecraft:wildflowers[facing=" + RICHTUNGEN[richtung] + ",flower_amount=" + anzahl + "]";
    }

    private final long seed;
    private final int fassung;
    private final byte[] feld = new byte[S * S];
    private final byte[] hoehe = new byte[S * S];
    private final byte[] wasser = new byte[S * S];
    private final byte[] oben = new byte[S * S];
    private final byte[] unter = new byte[S * S];
    private final boolean[] reserviert = new boolean[S * S];
    private final boolean[] besetzt = new boolean[S * S];
    private final boolean[] baum = new boolean[S * S];
    private final Map<Integer, List<Stueck>> stuecke = new HashMap<>();
    private final List<Baum> baeume = new ArrayList<>();
    private final List<Bruecke> bruecken = new ArrayList<>();
    private final List<Rampe> rampen = new ArrayList<>();
    private final List<Punkt> teiche = new ArrayList<>();
    private final int[] stufe = new int[S];
    private final int[] klippe = new int[S];
    private final double[] flussX = new double[S];
    private final double[] flussB = new double[S];
    private final List<Punkt> grabKandidaten = new ArrayList<>();
    private final List<Punkt> schatzstellen = new ArrayList<>();
    private final List<Punkt> grundstuecke = new ArrayList<>();
    /** Wo Bewohner nicht gehen: Stämme, Zäune, Laternen, Bänke, Hauswände. */
    private final boolean[] gesperrt = new boolean[S * S];
    /** Findlinge, Totholz und Sträucher (ab Fassung 2): Dort kommt man nicht durch. */
    private final boolean[] hindernis = new boolean[S * S];
    /** Trampelpfade (ab Fassung 2). */
    private final boolean[] weg = new boolean[S * S];
    private final List<HainOrt> haine = new ArrayList<>();
    private final List<Baum> einzelbaeume = new ArrayList<>();
    /** Bäume im Ort (ab Fassung 2), ohne den Wald auf den Hügeln. */
    private int imOrt;
    private int seite;
    private int platzZ;
    private int wasserfallZ;
    private int muendungX;
    private int muendungZ;
    private int hausX;
    private int hausZ;
    private int blumen;
    private Punkt quelle;
    /** Plätze der Obstwiese, erst bei Bedarf berechnet (siehe {@link #obstwiese()}). */
    private List<Punkt> obstwiese;

    private StadtLayout(long seed, int fassung) {
        this.seed = seed;
        this.fassung = fassung;
    }

    /** Plan einer neuen Stadt (aktuelle {@link #FASSUNG}). */
    public static StadtLayout erzeugen(long seed) {
        return erzeugen(seed, FASSUNG);
    }

    /** Plan in einer bestimmten Fassung: Städte behalten die Fassung, mit der sie gegründet wurden. */
    public static StadtLayout erzeugen(long seed, int fassung) {
        StadtLayout l = new StadtLayout(seed, Math.max(ALTE_FASSUNG, Math.min(FASSUNG, fassung)));
        l.bauen();
        return l;
    }

    // ---- Abfragen ---------------------------------------------------------------------------------

    public long seed() {
        return seed;
    }

    public int fassung() {
        return fassung;
    }

    /**
     * Wo der Gründungsbaum wächst: in der Mitte des Dorfplatzes. Nur in Städten ab Fassung 2, in
     * älteren steht dort eine große Eiche aus dem Generator (null).
     */
    public Punkt gruendungsbaum() {
        return fassung >= 2 ? new Punkt(0, platzZ) : null;
    }

    public static boolean imBereich(int x, int z) {
        return x >= -R && x < R && z >= -R && z < R;
    }

    /** Liegt der Punkt innerhalb der Weltgrenze der Stadt? */
    public static boolean inStadt(double x, double z) {
        return Math.abs(x) <= GRENZE && Math.abs(z) <= GRENZE;
    }

    public Feld feld(int x, int z) {
        return Feld.values()[feld[idx(x, z)]];
    }

    /** y des obersten festen Blocks der Säule (bei Wasser: das Bett). */
    public int hoehe(int x, int z) {
        return hoehe[idx(x, z)];
    }

    /** y der Wasseroberfläche, 0 ohne Wasser. */
    public int wasser(int x, int z) {
        return wasser[idx(x, z)];
    }

    /** y des obersten Blocks, auf dem man steht oder schwimmt. */
    public int oberflaeche(int x, int z) {
        int i = idx(x, z);
        return Math.max(hoehe[i], wasser[i]);
    }

    public Boden oben(int x, int z) {
        return Boden.values()[oben[idx(x, z)]];
    }

    public Boden unter(int x, int z) {
        return Boden.values()[unter[idx(x, z)]];
    }

    public List<Stueck> stuecke(int x, int z) {
        return stuecke.getOrDefault(idx(x, z), List.of());
    }

    public boolean reserviert(int x, int z) {
        return reserviert[idx(x, z)];
    }

    /** Gewässerart für die Angel: Fluss, Teich oder Meer. */
    public Optional<Kreatur.Ort> gewaesser(int x, int z) {
        if (!imBereich(x, z)) return Optional.of(Kreatur.Ort.MEER);
        return switch (feld(x, z)) {
            case FLUSS -> Optional.of(Kreatur.Ort.FLUSS);
            case TEICH -> Optional.of(Kreatur.Ort.TEICH);
            case MEER -> Optional.of(Kreatur.Ort.MEER);
            default -> Optional.empty();
        };
    }

    public List<Baum> baeume() {
        return Collections.unmodifiableList(baeume);
    }

    public List<Bruecke> bruecken() {
        return Collections.unmodifiableList(bruecken);
    }

    public List<Rampe> rampen() {
        return Collections.unmodifiableList(rampen);
    }

    public List<Punkt> teiche() {
        return Collections.unmodifiableList(teiche);
    }

    public Punkt platz() {
        return new Punkt(0, platzZ);
    }

    /** Mitte des Hausgrundstücks; das Haus steht 7 × 7 darauf, die Tür zeigt nach Süden. */
    public Punkt haus() {
        return new Punkt(hausX, hausZ);
    }

    /** Wo man vor der eigenen Haustür ankommt (y = BODEN + 1, Blick nach Norden). */
    public Punkt hausTuer() {
        return new Punkt(hausX, hausZ + 5);
    }

    /** Ankunft am Bahnsteig (y = OBEN + 1, Blick nach Süden). */
    public Punkt ankunft() {
        return new Punkt(0, GLEIS + 8);
    }

    public Punkt quelle() {
        return quelle;
    }

    public int wasserfallZ() {
        return wasserfallZ;
    }

    public Punkt muendung() {
        return new Punkt(muendungX, muendungZ);
    }

    /** Auf welcher Seite des Platzes der Fluss fließt: 1 = Osten, -1 = Westen. */
    public int seite() {
        return seite;
    }

    public int blumen() {
        return blumen;
    }

    /** Mitten der Grundstücke für Nachbarn. Darauf steht ein 5 × 5-Häuschen mit Tür nach Süden. */
    public List<Punkt> grundstuecke() {
        return Collections.unmodifiableList(grundstuecke);
    }

    /** Vor der Haustür auf Grundstück i (Blick nach Norden). */
    public Punkt grundstueckTuer(int i) {
        Punkt g = grundstuecke.get(i);
        return new Punkt(g.x(), g.z() + 3);
    }

    /** Auf welchem Grundstück für Nachbarn der Punkt liegt (Index), sonst -1. */
    public int grundstueckBei(int x, int z) {
        for (int i = 0; i < grundstuecke.size(); i++) {
            Punkt g = grundstuecke.get(i);
            if (Math.abs(x - g.x()) <= GRUND_RAND && Math.abs(z - g.z()) <= GRUND_RAND) return i;
        }
        return -1;
    }

    /**
     * Kann ein Bewohner hier spazieren? Gras, Platz, Strand, Bahnsteig, Rampen und Brücken ja;
     * Wasser, Wald, Gleise, Stämme, Zäune und Hauswände nein. Was Spieler später bauen, weiß der
     * Plan nicht: Das merkt der Spaziergänger unterwegs.
     */
    public boolean begehbar(int x, int z) {
        if (!imBereich(x, z) || Math.abs(x) > HALB - 1 || z <= GLEIS) return false;
        int i = idx(x, z);
        if (gesperrt[i]) return false;
        return switch (Feld.values()[feld[i]]) {
            case GRAS, PLATZ, SAND, BAHNSTEIG, RAMPE -> true;
            case FLUSS -> bruecke(i);
            default -> false;
        };
    }

    /** y, auf dem man hier steht (Treppenstufen zählen halb, Brücken liegen auf BODEN). */
    public double gehY(int x, int z) {
        int i = idx(x, z);
        if (feld[i] == Feld.FLUSS.ordinal()) return BODEN + 1;
        int h = hoehe[i];
        for (Stueck s : stuecke.getOrDefault(i, List.of())) {
            if (s.y() == h + 1 && s.block().contains("_stairs")) return h + 1.5;
        }
        return h + 1;
    }

    private boolean bruecke(int i) {
        for (Stueck s : stuecke.getOrDefault(i, List.of())) {
            if (s.y() == BODEN && s.block().equals("minecraft:spruce_planks")) return true;
        }
        return false;
    }

    /** Die Grabstellen eines Tages: gleich für alle, die an dem Tag in die Stadt kommen. */
    public List<Punkt> grabstellen(LocalDate tag, int anzahl) {
        SplittableRandom r = new SplittableRandom(seed ^ (tag.toEpochDay() * 0x9E3779B97F4A7C15L));
        List<Punkt> wahl = new ArrayList<>();
        for (int versuch = 0; versuch < 200 && wahl.size() < anzahl && !grabKandidaten.isEmpty(); versuch++) {
            Punkt p = grabKandidaten.get(r.nextInt(grabKandidaten.size()));
            boolean frei = true;
            for (Punkt q : wahl) {
                if (q.abstand(p.x(), p.z()) < 12) {
                    frei = false;
                    break;
                }
            }
            if (frei) wahl.add(p);
        }
        return wahl;
    }

    /**
     * Stellen für Zaras Schatzkarten: ebene Wiese wie bei den Grabstellen, aber nicht auf den
     * Grundstücken und nicht ums Haus, dazu trockener Strand. Ob dort inzwischen gebaut wurde, weiß
     * der Plan nicht; das prüft das Plugin in der Welt.
     */
    public List<Punkt> schatzstellen() {
        return Collections.unmodifiableList(schatzstellen);
    }

    /**
     * Die Obstwiese: Plätze für die Obstbäume, mit denen jede Stadt beginnt, die besten zuerst. Es sind
     * ein paar mehr als {@link #OBSTBAEUME}, falls in der Welt schon etwas im Weg steht (in alten
     * Städten kommt die Wiese erst mit Version 1.1). Ebene Wiese nicht weit vom Haus, nah beieinander,
     * abseits von Wegen, Bäumen, Grundstücken, Platz und Bahnhof und nicht vor der Haustür. Gerechnet
     * wird mit eigenen Zufallszahlen auf dem fertigen Plan: Am Plan selbst ändert sich nichts.
     */
    public synchronized List<Punkt> obstwiese() {
        if (obstwiese == null) obstwiese = obstwieseBerechnen();
        return obstwiese;
    }

    private List<Punkt> obstwieseBerechnen() {
        SplittableRandom r = new SplittableRandom(seed * 0x2545F4914F6CDD1DL + 31);
        List<Punkt> kandidaten = new ArrayList<>();
        List<Double> wert = new ArrayList<>();
        for (int z = NORD + 6; z <= GRENZE - 24; z++) {
            for (int x = -HALB + 6; x <= HALB - 6; x++) {
                double d = Math.hypot(x - hausX, z - hausZ);
                if (d < 10 || d > 48 || !obstPlatz(x, z)) continue;
                kandidaten.add(new Punkt(x, z));
                wert.add(d + r.nextDouble() * 10);
            }
        }
        if (kandidaten.isEmpty()) return List.of();
        int erster = 0;
        for (int i = 1; i < kandidaten.size(); i++) {
            if (wert.get(i) < wert.get(erster)) erster = i;
        }
        Punkt anker = kandidaten.get(erster);
        // die übrigen möglichst nah am ersten: eine kleine Wiese statt verstreuter Bäume
        List<Integer> reihe = new ArrayList<>();
        double[] naehe = new double[kandidaten.size()];
        for (int i = 0; i < kandidaten.size(); i++) {
            reihe.add(i);
            naehe[i] = kandidaten.get(i).abstand(anker.x(), anker.z()) + r.nextDouble() * 3;
        }
        reihe.sort(Comparator.comparingDouble(i -> naehe[i]));
        List<Punkt> wahl = new ArrayList<>();
        for (int i : reihe) {
            if (wahl.size() >= OBSTBAEUME + 4) break;
            Punkt p = kandidaten.get(i);
            boolean frei = true;
            for (Punkt w : wahl) {
                if (w.abstand(p.x(), p.z()) < OBST_ABSTAND) {
                    frei = false;
                    break;
                }
            }
            if (frei) wahl.add(p);
        }
        return List.copyOf(wahl);
    }

    /**
     * Passt hier ein Obstbaum hin? Stamm auf ebener Wiese, die Krone (zwei Blöcke ringsum) über Gras
     * ohne Zaun, Stein oder Laterne, kein anderer Baum näher als sechs Blöcke.
     */
    private boolean obstPlatz(int x, int z) {
        int i = idx(x, z);
        if (feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal()) return false;
        if (Math.abs(x - hausX) <= HAUS_RAND + 3 && Math.abs(z - hausZ) <= HAUS_RAND + 3) return false;
        // vor der Haustür bleibt der Blick frei (dort landet auch die Kamera nach dem Rundflug)
        if (x >= hausX - 9 && x <= hausX + 9 && z >= hausZ && z <= hausZ + 26) return false;
        for (Punkt g : grundstuecke) {
            if (Math.abs(x - g.x()) <= GRUND_RAND + 3 && Math.abs(z - g.z()) <= GRUND_RAND + 3) return false;
        }
        if (Math.hypot(x, z - platzZ) < 18) return false;
        if (z < GLEIS + 16 && Math.abs(x) < 18) return false;
        for (Rampe rp : rampen) {
            if (Math.hypot(x - rp.x(), z - (rp.z() + 1)) < 7) return false;
        }
        for (Bruecke b : bruecken) {
            if (Math.hypot(x - (b.x1() - 1), z - b.z()) < 6 || Math.hypot(x - (b.x2() + 1), z - b.z()) < 6) return false;
        }
        int h = hoehe[i];
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (!imBereich(x + dx, z + dz)) return false;
                int j = idx(x + dx, z + dz);
                if (feld[j] != Feld.GRAS.ordinal() || reserviert[j] || baum[j] || hindernis[j]) return false;
                boolean nah = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                if (nah ? hoehe[j] != h || weg[j] : Math.abs(hoehe[j] - h) > 1) return false;
                for (Stueck st : stuecke.getOrDefault(j, List.of())) {
                    if (!istPflanze(st.block())) return false;
                }
            }
        }
        for (int dz = -6; dz <= 6; dz++) {
            for (int dx = -6; dx <= 6; dx++) {
                if (dx * dx + dz * dz >= 36 || !imBereich(x + dx, z + dz)) continue;
                if (baum[idx(x + dx, z + dz)]) return false;
            }
        }
        return true;
    }

    // ---- Aufbau -----------------------------------------------------------------------------------

    private void bauen() {
        SplittableRandom r = new SplittableRandom(seed);
        Rauschen n = new Rauschen(seed);
        Rauschen rau = new Rauschen(seed * 0x5DEECE66DL + 11);
        seite = r.nextBoolean() ? 1 : -1;
        platzZ = r.nextInt(-4, 7);
        for (int x = -R; x < R; x++) {
            stufe[x + R] = -46 + (int) Math.round(6 * n.wert(x / 21.0, 3.5));
            klippe[x + R] = 52 + (int) Math.round(2 * n.wert(x / 15.0, 9.5));
        }
        flussLauf(r, n);
        rampenWaehlen(r);
        gelaende(rau);
        flussGraben(n);
        quelleGraben(n);
        platz(n);
        bahnhof();
        rampenBauen();
        brueckenBauen();
        haus(r);
        grundstuecke(new SplittableRandom(seed * 0x2545F4914F6CDD1DL + 17));
        teiche(r, n);
        if (fassung == ALTE_FASSUNG) {
            baeume(r, n);
            blumen(r);
            grabKandidatenSammeln();
            schatzstellenSammeln();
            sperren();
        } else {
            natur();
            ohneHaltWeg();
        }
    }

    /**
     * Zum Schluss fällt aus dem Plan, was keinen Halt hat: der Glühwürmchenbusch auf Kies, die Blume auf
     * einem Trampelpfad. Bewusst erst hier: So bleibt alles andere in bestehenden Städten, wo es ist.
     */
    private void ohneHaltWeg() {
        for (Map.Entry<Integer, List<Stueck>> e : stuecke.entrySet()) {
            int i = e.getKey();
            int x = i % S - R;
            int z = i / S - R;
            if (e.getValue().stream().noneMatch(s -> Halt.pflanze(s.block()) && !Halt.haelt(this::block, x, s.y(), z))) continue;
            e.getValue().removeIf(s -> Halt.pflanze(s.block()) && s.y() > hoehe[i]);
        }
        stuecke.values().removeIf(List::isEmpty);
    }

    /** Der Block an einer Stelle des Plans (ohne die Bäume, die erst der Populator pflanzt). */
    public String block(int x, int y, int z) {
        if (!imBereich(x, z)) return "minecraft:air";
        int i = idx(x, z);
        for (Stueck s : stuecke.getOrDefault(i, List.of())) {
            if (s.y() == y) return s.block();
        }
        if (y == hoehe[i]) return Boden.values()[oben[i]].id;
        if (y < hoehe[i]) return y >= hoehe[i] - 3 ? Boden.values()[unter[i]].id : "minecraft:stone";
        return y <= wasser[i] ? "minecraft:water" : "minecraft:air";
    }

    /** Verlauf des Flusses: von der Quelle auf der Anhöhe in Schlangenlinien bis ins Meer. */
    private void flussLauf(SplittableRandom r, Rauschen n) {
        int qx = seite * r.nextInt(22, 40);
        int qz = r.nextInt(-66, -61);
        quelle = new Punkt(qx, qz);
        int[] cz = {qz - 12, qz, -44, -18, 8, 30, 52, 76, 140};
        double[] cx = new double[cz.length];
        cx[0] = qx;
        cx[1] = qx;
        double abstand = Math.abs(qx);
        for (int i = 2; i < cz.length; i++) {
            abstand = Math.max(20, Math.min(60, abstand + r.nextInt(-14, 15)));
            cx[i] = seite * abstand;
        }
        java.util.Arrays.fill(flussX, Double.NaN);
        for (int z = qz; z < R; z++) {
            double x = catmullRom(cz, cx, z);
            flussX[z + R] = seite * Math.max(18, Math.min(64, Math.abs(x)));
            flussB[z + R] = 1.75 + 0.45 * n.wert(z / 13.0, 21.5);
        }
        // Wasserfall an der Kante der Anhöhe: dort, wo der Fluss die Stufe kreuzt
        int zw = stufe[runde(flussX[-46 + R]) + R];
        for (int k = 0; k < 3; k++) zw = stufe[runde(flussX[zw + R]) + R];
        wasserfallZ = zw;
        int xw = runde(flussX[zw + R]);
        for (int x = xw - 9; x <= xw + 9; x++) stufe[x + R] = zw;
        begradigen(zw, 12, false);
        // Wasserfall über die Klippe zum Strand
        int zm = klippe[runde(flussX[52 + R]) + R];
        for (int k = 0; k < 3; k++) zm = klippe[runde(flussX[zm + R]) + R];
        muendungZ = zm;
        muendungX = runde(flussX[zm + R]);
        for (int x = muendungX - 9; x <= muendungX + 9; x++) klippe[x + R] = zm;
        begradigen(zm, 12, true);
    }

    /** Hält den Fluss rund um einen Wasserfall gerade, damit das Wasser sauber fällt. */
    private void begradigen(int z0, int weite, boolean bisInsMeer) {
        double x0 = flussX[z0 + R];
        for (int z = z0 - weite; z <= z0 + weite && z < R; z++) {
            if (z < quelle.z()) continue;
            int d = Math.abs(z - z0);
            double w = (bisInsMeer && z >= z0) || d <= 3 ? 0 : glatt((d - 3) / (double) (weite - 3));
            flussX[z + R] = x0 + (flussX[z + R] - x0) * w;
            if (w < 1) flussB[z + R] = 1.75;
        }
        if (bisInsMeer) {
            for (int z = z0; z < R; z++) {
                flussX[z + R] = x0;
                flussB[z + R] = 1.75;
            }
        }
    }

    private void rampenWaehlen(SplittableRandom r) {
        int xw = runde(flussX[wasserfallZ + R]);
        int a = -seite * r.nextInt(6, 22);
        int b = seite * Math.min(72, Math.abs(xw) + r.nextInt(14, 24));
        if (Math.abs(b - xw) < 13) b = seite * Math.max(8, Math.abs(xw) - 16);
        for (int x : new int[]{a, b}) {
            int z = stufe[x + R];
            for (int d = -3; d <= 3; d++) stufe[x + d + R] = z;
            rampen.add(new Rampe(x, z, false));
        }
        int c = Integer.MIN_VALUE;
        int d = Integer.MIN_VALUE;
        for (int versuch = 0; versuch < 200 && d == Integer.MIN_VALUE; versuch++) {
            int x = r.nextInt(-62, 63);
            if (Math.abs(x - muendungX) < 15) continue;
            if (c == Integer.MIN_VALUE) c = x;
            else if (Math.abs(x - c) >= 34) d = x;
        }
        for (int x : new int[]{c, d}) {
            if (x == Integer.MIN_VALUE) continue;
            int z = klippe[x + R];
            for (int k = -3; k <= 3; k++) klippe[x + k + R] = z;
            rampen.add(new Rampe(x, z, true));
        }
    }

    private void gelaende(Rauschen rau) {
        for (int z = -R; z < R; z++) {
            for (int x = -R; x < R; x++) {
                int i = idx(x, z);
                double n = rau.fbm(x / 19.0, z / 19.0, 3);
                int zk = klippe[x + R];
                double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
                double h;
                Feld f;
                Boden o;
                Boden u;
                if (aussen > 0) {
                    int nx = Math.max(-HALB, Math.min(HALB, x));
                    int nz = Math.max(NORD, z);
                    int fuss = nz < stufe[nx + R] ? OBEN : BODEN;
                    h = fuss + 2 + Math.min(aussen, 22) * 0.9 + n * 2.5;
                    if (aussen > 24) h -= (aussen - 24) * 1.6;
                    if (z > zk - 14) {
                        double t = Math.max(0, Math.min(1, (zk + 10 - z) / 24.0));
                        h = WASSER - 1 + (h - (WASSER - 1)) * t;
                    }
                    f = Feld.WALD;
                    o = n > 0.42 ? Boden.PODSOL : n < -0.5 ? Boden.GROBERDE : Boden.GRAS;
                    u = Boden.ERDE;
                    if (h < WASSER + 2.5 && z > zk - 16) {
                        f = Feld.SAND;
                        o = Boden.SAND;
                        u = Boden.SAND;
                    }
                } else if (z >= zk) {
                    int d = z - zk;
                    h = d < 7 ? 61 : d < 12 ? 60 : d < 15 ? 59 : 59 - (d - 15) * 0.36 + n * 1.5;
                    f = Feld.SAND;
                    o = d >= 15 && n > 0.35 ? Boden.KIES : Boden.SAND;
                    u = Boden.SAND;
                } else {
                    h = z < stufe[x + R] ? OBEN : BODEN;
                    f = Feld.GRAS;
                    o = Boden.GRAS;
                    u = Boden.ERDE;
                }
                int y = Math.max(38, (int) Math.round(h));
                if (y < WASSER) {
                    f = Feld.MEER;
                    if (o != Boden.KIES) o = Boden.SAND;
                    u = Boden.SAND;
                    wasser[i] = WASSER;
                }
                setze(i, f, y, o, u);
            }
        }
    }

    private void flussGraben(Rauschen n) {
        for (int z = quelle.z(); z < R - 1; z++) {
            double xs = flussX[z + R];
            double steig = (flussX[z + 1 + R] - flussX[Math.max(z - 1, quelle.z()) + R]) / 2;
            double hb = flussB[z + R] * Math.sqrt(1 + steig * steig);
            for (int x = (int) Math.ceil(xs - hb); x <= (int) Math.floor(xs + hb); x++) {
                int i = idx(x, z);
                if (feld[i] == Feld.MEER.ordinal()) continue;
                boolean mitte = Math.abs(x - xs) < hb * 0.45;
                int bett;
                int spiegel;
                boolean strand = z >= klippe[x + R];
                if (z < stufe[x + R]) {
                    spiegel = OBEN - 1;
                    bett = OBEN - (mitte ? 4 : 3);
                } else if (!strand) {
                    spiegel = BODEN - 1;
                    bett = BODEN - (mitte ? 4 : 3);
                } else {
                    spiegel = WASSER;
                    bett = WASSER - 2;
                }
                double k = n.wert(x / 5.0, z / 5.0);
                Boden grund = k > 0.3 ? Boden.KIES : k < -0.45 ? Boden.TON : Boden.SAND;
                setze(i, Feld.FLUSS, bett, grund, strand ? Boden.SAND : Boden.ERDE);
                wasser[i] = (byte) spiegel;
            }
        }
        wasserfall(wasserfallZ, BODEN, OBEN - 1);
        wasserfall(muendungZ, WASSER + 1, BODEN - 1);
    }

    /** Fallendes Wasser in der ersten Reihe unterhalb einer Kante, von unten bis oben. */
    private void wasserfall(int z, int von, int bis) {
        for (int x = -HALB; x <= HALB; x++) {
            if (feld[idx(x, z)] != Feld.FLUSS.ordinal() || feld[idx(x, z - 1)] != Feld.FLUSS.ordinal()) continue;
            for (int y = von; y < bis; y++) stueck(idx(x, z), y, FALLEND);
            stueck(idx(x, z), bis, KANTE);
        }
    }

    private void quelleGraben(Rauschen n) {
        for (int dz = -6; dz <= 6; dz++) {
            for (int dx = -6; dx <= 6; dx++) {
                int x = quelle.x() + dx;
                int z = quelle.z() + dz;
                double d = Math.hypot(dx, dz) + n.wert(x / 3.0, z / 3.0) * 0.9;
                if (d > 3.7) continue;
                setze(idx(x, z), Feld.TEICH, d < 2 ? OBEN - 5 : OBEN - 3, Boden.KIES, Boden.ERDE);
                wasser[idx(x, z)] = OBEN - 1;
            }
        }
    }

    private void platz(Rauschen n) {
        for (int dz = -11; dz <= 11; dz++) {
            for (int dx = -11; dx <= 11; dx++) {
                int x = dx;
                int z = platzZ + dz;
                int i = idx(x, z);
                double d = Math.hypot(dx, dz);
                if (d <= 10.5) reserviert[i] = true;
                if (d <= 2.5) continue;
                if (d <= 6.5) {
                    setze(i, Feld.PLATZ, BODEN, n.zufall(x, z) < 0.22 ? Boden.STAMPFLEHM : Boden.LEHMZIEGEL, Boden.ERDE);
                } else if (d <= 7.5) {
                    setze(i, Feld.PLATZ, BODEN, Boden.ZIEGEL, Boden.ERDE);
                } else if (d <= 8.6 || (d <= 9.6 && n.zufall(x, z) < 0.5)) {
                    setze(i, Feld.PLATZ, BODEN, Boden.PFAD, Boden.ERDE);
                }
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int i = idx(4 * sx, platzZ + 4 * sz);
                stueck(i, BODEN + 1, "minecraft:spruce_fence");
                stueck(i, BODEN + 2, "minecraft:lantern[hanging=false]");
            }
            for (int dz = -1; dz <= 1; dz++) {
                stueck(idx(7 * sx, platzZ + dz), BODEN + 1,
                        "minecraft:spruce_stairs[facing=" + (sx > 0 ? "east" : "west") + "]");
            }
        }
        // bis Fassung 1 eine große Eiche, danach pflanzt Mira hier den Gründungsbaum (siehe Gruendungsbaum)
        if (fassung == ALTE_FASSUNG) baeume.add(new Baum(0, platzZ, Baumart.GROSSE_EICHE));
        baum[idx(0, platzZ)] = true;
    }

    private void bahnhof() {
        for (int x = -HALB; x <= HALB; x++) {
            for (int z = NORD; z <= GLEIS; z++) {
                int i = idx(x, z);
                if (feld[i] == Feld.FLUSS.ordinal() || feld[i] == Feld.TEICH.ordinal()) continue;
                setze(i, Feld.GLEIS, OBEN, Boden.KIES, Boden.KIES);
                reserviert[i] = true;
            }
            stueck(idx(x, GLEIS), OBEN + 1, "minecraft:rail[shape=east_west]");
        }
        for (int x = -8; x <= 8; x++) {
            for (int z = GLEIS + 1; z <= GLEIS + 9; z++) {
                int i = idx(x, z);
                reserviert[i] = true;
                if (Math.abs(x) <= 6 && z <= GLEIS + 5) setze(i, Feld.BAHNSTEIG, OBEN, Boden.ANDESIT, Boden.KOPFSTEIN);
            }
        }
    }

    private void rampenBauen() {
        for (Rampe rp : rampen) {
            int stufen = rp.strand() ? 3 : 4;
            int top = rp.strand() ? BODEN : OBEN;
            Boden fuell = rp.strand() ? Boden.SANDSTEIN : Boden.KOPFSTEIN;
            String treppe = rp.strand() ? "minecraft:sandstone_stairs[facing=north]"
                    : "minecraft:mossy_cobblestone_stairs[facing=north]";
            for (int k = 0; k < stufen; k++) {
                for (int x = rp.x() - 1; x <= rp.x() + 1; x++) {
                    int i = idx(x, rp.z() + k);
                    setze(i, Feld.RAMPE, top - k - 1, fuell, fuell);
                    wasser[i] = 0;
                    stuecke.remove(i);
                    stueck(i, top - k, treppe);
                }
            }
            for (int x = rp.x() - 2; x <= rp.x() + 2; x++) {
                for (int z = rp.z() - 2; z <= rp.z() + stufen + 1; z++) reserviert[idx(x, z)] = true;
            }
        }
    }

    private void brueckenBauen() {
        int[][] bereiche = {{wasserfallZ + 10, platzZ - 8}, {platzZ + 10, muendungZ - 9}};
        for (int[] b : bereiche) {
            int beste = Integer.MIN_VALUE;
            double besteSteigung = Double.MAX_VALUE;
            for (int z = b[0]; z <= b[1]; z++) {
                double s = Math.abs(flussX[z + 1 + R] - flussX[z - 1 + R]) + Math.abs(flussX[z + 2 + R] - flussX[z - 2 + R]) * 0.5;
                if (s < besteSteigung && brueckeMoeglich(z)) {
                    besteSteigung = s;
                    beste = z;
                }
            }
            if (beste == Integer.MIN_VALUE) continue;
            int[] span = brueckenSpanne(beste);
            int x1 = span[0];
            int x2 = span[1];
            for (int z = beste - 2; z <= beste + 2; z++) {
                for (int x = x1; x <= x2; x++) {
                    int i = idx(x, z);
                    stueck(i, BODEN, "minecraft:spruce_planks");
                    if (Math.abs(z - beste) == 2) {
                        stueck(i, BODEN + 1, "minecraft:spruce_fence[east=" + (x < x2) + ",west=" + (x > x1) + "]");
                    }
                }
                for (int x = x1 - 2; x <= x2 + 2; x++) reserviert[idx(x, z)] = true;
            }
            bruecken.add(new Bruecke(x1, x2, beste));
        }
    }

    private boolean brueckeMoeglich(int z) {
        int[] span = brueckenSpanne(z);
        if (span[0] > span[1]) return false;
        for (int zz = z - 3; zz <= z + 3; zz++) {
            for (int x = span[0] - 2; x <= span[1] + 2; x++) {
                Feld f = feld(x, zz);
                if (f == Feld.RAMPE || f == Feld.TEICH || f == Feld.PLATZ) return false;
                if (f != Feld.FLUSS && hoehe(x, zz) != BODEN) return false;
            }
        }
        return true;
    }

    private int[] brueckenSpanne(int z) {
        int x1 = Integer.MAX_VALUE;
        int x2 = Integer.MIN_VALUE;
        for (int zz = z - 2; zz <= z + 2; zz++) {
            int xs = runde(flussX[zz + R]);
            for (int x = xs - 6; x <= xs + 6; x++) {
                if (feld(x, zz) == Feld.FLUSS) {
                    x1 = Math.min(x1, x);
                    x2 = Math.max(x2, x);
                }
            }
        }
        return new int[]{x1 - 1, x2 + 1};
    }

    private void haus(SplittableRandom r) {
        for (int versuch = 0; versuch < 500; versuch++) {
            double a = r.nextDouble() * Math.PI * 2;
            int d = r.nextInt(19, 36);
            int hx = (int) Math.round(Math.cos(a) * d);
            int hz = platzZ + (int) Math.round(Math.sin(a) * d);
            if (versuch < 300 && hx * seite > -4) continue;
            if (hausPasst(hx, hz)) {
                hausX = hx;
                hausZ = hz;
                break;
            }
            if (versuch == 499) {
                hausX = -seite * 30;
                hausZ = platzZ;
            }
        }
        for (int dz = -HAUS_RAND - 1; dz <= HAUS_RAND + 1; dz++) {
            for (int dx = -HAUS_RAND - 1; dx <= HAUS_RAND + 1; dx++) {
                int i = idx(hausX + dx, hausZ + dz);
                reserviert[i] = true;
                if (Math.abs(dx) <= HAUS_RAND && Math.abs(dz) <= HAUS_RAND) {
                    stuecke.remove(i);
                    setze(i, Feld.GRAS, BODEN, Boden.GRAS, Boden.ERDE);
                    wasser[i] = 0;
                }
            }
        }
    }

    private boolean hausPasst(int hx, int hz) {
        for (int dz = -HAUS_RAND - 3; dz <= HAUS_RAND + 3; dz++) {
            for (int dx = -HAUS_RAND - 3; dx <= HAUS_RAND + 3; dx++) {
                int x = hx + dx;
                int z = hz + dz;
                if (!imBereich(x, z)) return false;
                Feld f = feld(x, z);
                boolean innen = Math.abs(dx) <= HAUS_RAND + 1 && Math.abs(dz) <= HAUS_RAND + 1;
                if (innen && (f != Feld.GRAS || hoehe(x, z) != BODEN || reserviert(x, z))) return false;
                if (f.nass() || f == Feld.RAMPE || f == Feld.SAND || f == Feld.WALD) return false;
            }
        }
        return true;
    }

    /**
     * Grundstücke für Nachbarn rund um den Dorfplatz: eben, trocken, mit Abstand zueinander, zum
     * Haus und zum Platz. Vorne zwei Pfosten mit Laternen, hinten zwei Pfosten.
     */
    private void grundstuecke(SplittableRandom r) {
        for (int versuch = 0; versuch < 3000 && grundstuecke.size() < GRUNDSTUECKE; versuch++) {
            double a = r.nextDouble() * Math.PI * 2;
            int d = r.nextInt(17, 64);
            int gx = (int) Math.round(Math.cos(a) * d);
            int gz = platzZ + (int) Math.round(Math.sin(a) * d * 0.8);
            if (!grundstueckPasst(gx, gz)) continue;
            grundstuecke.add(new Punkt(gx, gz));
            int h = hoehe(gx, gz);
            for (int dz = -GRUND_RAND - 1; dz <= GRUND_RAND + 1; dz++) {
                for (int dx = -GRUND_RAND - 1; dx <= GRUND_RAND + 1; dx++) {
                    int i = idx(gx + dx, gz + dz);
                    reserviert[i] = true;
                    if (Math.abs(dx) <= GRUND_RAND && Math.abs(dz) <= GRUND_RAND) {
                        stuecke.remove(i);
                        setze(i, Feld.GRAS, h, Boden.GRAS, Boden.ERDE);
                    }
                }
            }
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    int i = idx(gx + sx * GRUND_RAND, gz + sz * GRUND_RAND);
                    stueck(i, h + 1, "minecraft:spruce_fence");
                    if (sz > 0) stueck(i, h + 2, "minecraft:lantern[hanging=false]");
                }
            }
        }
    }

    private boolean grundstueckPasst(int gx, int gz) {
        if (Math.hypot(gx, gz - platzZ) < 17 || Math.hypot(gx - hausX, gz - hausZ) < 17) return false;
        for (Punkt g : grundstuecke) {
            if (g.abstand(gx, gz) < 2 * GRUND_RAND + 5) return false;
        }
        int h = hoehe(gx, gz);
        if (h != BODEN && h != OBEN) return false;
        for (int dz = -GRUND_RAND - 3; dz <= GRUND_RAND + 3; dz++) {
            for (int dx = -GRUND_RAND - 3; dx <= GRUND_RAND + 3; dx++) {
                int x = gx + dx;
                int z = gz + dz;
                if (!imBereich(x, z) || Math.abs(x) > HALB - 3) return false;
                Feld f = feld(x, z);
                boolean innen = Math.abs(dx) <= GRUND_RAND + 1 && Math.abs(dz) <= GRUND_RAND + 1;
                if (innen && (f != Feld.GRAS || hoehe(x, z) != h || reserviert(x, z))) return false;
                if (f.nass() || f == Feld.RAMPE || f == Feld.SAND || f == Feld.WALD || f == Feld.GLEIS) return false;
            }
        }
        // Vor der Tür muss es weitergehen: drei Reihen ebenes Gras nach Süden
        for (int dz = GRUND_RAND + 1; dz <= GRUND_RAND + 3; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (hoehe(gx + dx, gz + dz) != h || reserviert(gx + dx, gz + dz)) return false;
            }
        }
        return true;
    }

    /** Sperrt für Spaziergänge, was im Weg steht. */
    private void sperren() {
        for (Baum b : baeume) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (imBereich(b.x() + dx, b.z() + dz)) gesperrt[idx(b.x() + dx, b.z() + dz)] = true;
                }
            }
        }
        for (Map.Entry<Integer, List<Stueck>> e : stuecke.entrySet()) {
            int i = e.getKey();
            for (Stueck s : e.getValue()) {
                if (s.y() <= hoehe[i]) continue;
                String b = s.block();
                boolean treppeAufRampe = b.contains("_stairs") && feld[i] == Feld.RAMPE.ordinal();
                if (b.contains("fence") || b.contains("lantern") || (b.contains("_stairs") && !treppeAufRampe)) {
                    gesperrt[i] = true;
                }
            }
        }
        if (fassung >= 2) rechteck(-1, platzZ - 1, 1, platzZ + 1);
        rechteck(hausX - 3, hausZ - 3, hausX + 3, hausZ + 3);
        for (Punkt g : grundstuecke) rechteck(g.x() - 2, g.z() - 2, g.x() + 2, g.z() + 2);
        rechteck(-3, GLEIS + 1, 3, GLEIS + 5);
        for (int i = 0; i < hindernis.length; i++) {
            if (hindernis[i]) gesperrt[i] = true;
        }
    }

    private void rechteck(int x1, int z1, int x2, int z2) {
        for (int z = z1; z <= z2; z++) {
            for (int x = x1; x <= x2; x++) {
                if (imBereich(x, z)) gesperrt[idx(x, z)] = true;
            }
        }
    }

    private void teiche(SplittableRandom r, Rauschen n) {
        int ziel = r.nextInt(2, 4);
        for (int versuch = 0; versuch < 400 && teiche.size() < ziel; versuch++) {
            int px = r.nextInt(-70, 71);
            int pz = r.nextInt(-72, 42);
            double rad = 3 + r.nextDouble() * 2.2;
            if (!teichPasst(px, pz, rad)) continue;
            int h = hoehe(px, pz);
            int grenze = (int) Math.ceil(rad + 2);
            for (int dz = -grenze; dz <= grenze; dz++) {
                for (int dx = -grenze; dx <= grenze; dx++) {
                    int x = px + dx;
                    int z = pz + dz;
                    double d = Math.hypot(dx, dz) + n.wert(x / 3.5, z / 3.5) * 1.1;
                    if (d > rad) continue;
                    double k = n.wert(x / 4.0 + 50, z / 4.0);
                    setze(idx(x, z), Feld.TEICH, h - (d < rad * 0.5 ? 4 : 3), k > 0.2 ? Boden.TON : Boden.ERDE, Boden.ERDE);
                    wasser[idx(x, z)] = (byte) (h - 1);
                }
            }
            teiche.add(new Punkt(px, pz));
        }
    }

    private boolean teichPasst(int px, int pz, double rad) {
        int h = hoehe(px, pz);
        int weit = (int) Math.ceil(rad + 7);
        for (int dz = -weit; dz <= weit; dz++) {
            for (int dx = -weit; dx <= weit; dx++) {
                int x = px + dx;
                int z = pz + dz;
                if (!imBereich(x, z)) return false;
                double d = Math.hypot(dx, dz);
                Feld f = feld(x, z);
                if (d <= rad + 3 && (f != Feld.GRAS || reserviert(x, z) || hoehe(x, z) != h)) return false;
                if (d <= rad + 7 && (f.nass() || f == Feld.RAMPE)) return false;
            }
        }
        for (Punkt t : teiche) {
            if (t.abstand(px, pz) < rad + 16) return false;
        }
        return true;
    }

    private void baeume(SplittableRandom r, Rauschen n) {
        for (int versuch = 0; versuch < 1100; versuch++) {
            int x = r.nextInt(-HALB + 2, HALB - 1);
            int z = r.nextInt(NORD + 4, 50);
            double dichte = (n.wert(x / 26.0, z / 26.0 + 40) + 1) / 2;
            if (r.nextDouble() > 0.1 + dichte * 0.55) continue;
            if (feld(x, z) != Feld.GRAS || !baumPlatz(x, z, 5.0)) continue;
            double w = r.nextDouble();
            Baumart art = w < 0.55 ? Baumart.EICHE : w < 0.77 ? Baumart.BIRKE : w < 0.85 ? Baumart.AZALEE
                    : w < 0.9 ? Baumart.GROSSE_EICHE : w < 0.95 ? Baumart.KIRSCHE : Baumart.FICHTE;
            pflanzen(x, z, art);
        }
        for (int versuch = 0; versuch < 7000; versuch++) {
            int x = r.nextInt(-R + 4, R - 4);
            int z = r.nextInt(-R + 4, 62);
            if (feld(x, z) != Feld.WALD || hoehe(x, z) <= WASSER + 2) continue;
            double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
            if (aussen < 1.5 || aussen > 40 || !baumPlatz(x, z, 3.6)) continue;
            double w = r.nextDouble();
            Baumart art = w < 0.45 ? Baumart.FICHTE : w < 0.65 ? Baumart.HOHE_FICHTE : w < 0.8 ? Baumart.EICHE
                    : w < 0.92 ? Baumart.DUNKELEICHE : Baumart.BIRKE;
            pflanzen(x, z, art);
        }
    }

    private boolean baumPlatz(int x, int z, double abstand) {
        int i = idx(x, z);
        if (reserviert[i] || besetzt[i] || stuecke.containsKey(i)) return false;
        // neue Städte: Am Gleis bleibt ein Streifen frei, sonst führe der Zug durch Baumkronen
        if (fassung >= 2 && Math.abs(z - GLEIS) < GLEIS_FREI && Math.abs(x) <= GRENZE) return false;
        int h = hoehe[i];
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (!imBereich(x + dx, z + dz)) return false;
                int j = idx(x + dx, z + dz);
                if (Feld.values()[feld[j]].nass()) return false;
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && feld[i] == Feld.GRAS.ordinal() && hoehe[j] != h) return false;
            }
        }
        int a = (int) Math.ceil(abstand);
        for (int dz = -a; dz <= a; dz++) {
            for (int dx = -a; dx <= a; dx++) {
                if (dx * dx + dz * dz > abstand * abstand || !imBereich(x + dx, z + dz)) continue;
                if (baum[idx(x + dx, z + dz)]) return false;
            }
        }
        return true;
    }

    private void pflanzen(int x, int z, Baumart art) {
        baeume.add(new Baum(x, z, art));
        baum[idx(x, z)] = true;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) besetzt[idx(x + dx, z + dz)] = true;
        }
    }

    private void blumen(SplittableRandom r) {
        for (int c = 0; c < 18; c++) {
            int cx = r.nextInt(-HALB + 4, HALB - 3);
            int cz = r.nextInt(NORD + 4, 48);
            String sorte = BLUMEN[r.nextInt(BLUMEN.length)];
            int ziel = r.nextInt(3, 8);
            int gesetzt = 0;
            for (int k = 0; k < ziel * 4 && gesetzt < ziel; k++) {
                if (blume(cx + r.nextInt(-2, 3), cz + r.nextInt(-2, 3), sorte)) gesetzt++;
            }
        }
        for (int k = 0; k < 60; k++) {
            blume(r.nextInt(-HALB + 2, HALB - 1), r.nextInt(NORD + 4, 50), BLUMEN[r.nextInt(BLUMEN.length)]);
        }
    }

    private boolean blume(int x, int z, String sorte) {
        int i = idx(x, z);
        if (feld[i] != Feld.GRAS.ordinal() || reserviert[i] || besetzt[i] || stuecke.containsKey(i)) return false;
        stueck(i, hoehe[i] + 1, sorte);
        besetzt[i] = true;
        blumen++;
        return true;
    }

    private void grabKandidatenSammeln() {
        for (int z = NORD + 4; z < 48; z++) {
            for (int x = -HALB + 3; x <= HALB - 3; x++) {
                int i = idx(x, z);
                if (feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal() || reserviert[i] || besetzt[i]
                        || stuecke.containsKey(i)) {
                    continue;
                }
                boolean ok = true;
                for (int dz = -2; dz <= 2 && ok; dz++) {
                    for (int dx = -2; dx <= 2 && ok; dx++) {
                        int j = idx(x + dx, z + dz);
                        if (Feld.values()[feld[j]].nass() || hoehe[j] != hoehe[i] || baum[j] || hindernis[j]) ok = false;
                    }
                }
                if (ok) grabKandidaten.add(new Punkt(x, z));
            }
        }
    }

    private void schatzstellenSammeln() {
        for (Punkt p : grabKandidaten) {
            if (grundstueckBei(p.x(), p.z()) >= 0) continue;
            if (Math.abs(p.x() - hausX) <= HAUS_RAND + 4 && Math.abs(p.z() - hausZ) <= HAUS_RAND + 4) continue;
            schatzstellen.add(p);
        }
        // trockener Strand: Sand ringsum, kein Wasser in der Nähe
        for (int z = NORD + 4; z <= GRENZE - 4; z++) {
            for (int x = -HALB + 3; x <= HALB - 3; x++) {
                int i = idx(x, z);
                if (feld[i] != Feld.SAND.ordinal() || reserviert[i] || besetzt[i] || stuecke.containsKey(i)) continue;
                boolean ok = true;
                for (int dz = -2; dz <= 2 && ok; dz++) {
                    for (int dx = -2; dx <= 2 && ok; dx++) {
                        int j = idx(x + dx, z + dz);
                        Feld f = Feld.values()[feld[j]];
                        if (f.nass() || baum[j]) ok = false;
                        else if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && (f != Feld.SAND || hoehe[j] != hoehe[i])) ok = false;
                    }
                }
                if (ok) schatzstellen.add(new Punkt(x, z));
            }
        }
    }

    // ---- Natur ab Fassung 2 -----------------------------------------------------------------------

    /** Art eines Hains: welche Bäume dort wachsen und wie der Waldboden aussieht. */
    private enum Hain {
        EICHEN, BIRKEN, KIRSCHEN, DUNKEL, MISCH
    }

    private record HainOrt(int x, int z, double rad, Hain art) {
        double abstand(int ox, int oz) {
            return Math.hypot(x - ox, z - oz);
        }
    }

    /**
     * Die Natur neuer Städte: Bäume wachsen in Hainen statt verstreut, dazwischen liegen Wiesen mit
     * Gras und Blumen, Findlinge, Totholz und Erdflecken; Trampelpfade führen vom Dorfplatz zu allem,
     * wohin man geht. Eigene Zufallszahlen, damit Gelände, Haus und Grundstücke wie bisher entstehen.
     */
    private void natur() {
        SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + 23);
        Rauschen n = new Rauschen(seed * 0x632BE59BD9B4E019L + 29);
        int einzeln = r.nextInt(4, 7);
        haineSetzen(r, BAEUME_MAX - einzeln);
        einzelbaeumeSetzen(r, einzeln);
        haineAuffuellen(r);
        bergwald(r, n);
        findlinge(r);
        totholz(r);
        straeucher(r);
        sperren();
        pfade(n);
        waldboden(n);
        bodenflecken(n);
        ufer(n);
        blumenwiesen(r);
        unterDenEinzelbaeumen(r);
        amWasser(r);
        wiese(r, n);
        blumenAuffuellen(r);
        strand(r);
        wasserpflanzen(r, n);
        grabKandidatenSammeln();
        schatzstellenSammeln();
    }

    /**
     * Ist hier Platz für Bäume, Steine und Sträucher? Nicht zu nah an Platz, Haus, Grundstücken,
     * Bahnhof, Rampen und Brücken und nicht vor dem Haus, wo die Kamera beim Rundflug landet.
     */
    private boolean imFreien(int x, int z, double platzAbstand) {
        if (Math.hypot(x, z - platzZ) < platzAbstand || Math.hypot(x - hausX, z - hausZ) < 13) return false;
        if (x >= hausX - 12 && x <= hausX + 12 && z >= hausZ + 6 && z <= hausZ + 28) return false;
        for (Punkt g : grundstuecke) {
            if (g.abstand(x, z) < 10) return false;
        }
        if (z < GLEIS + 14 && Math.abs(x) < 16) return false;
        for (Rampe rp : rampen) {
            if (Math.hypot(x - rp.x(), z - (rp.z() + 1)) < 8) return false;
        }
        for (Bruecke b : bruecken) {
            if (Math.hypot(x - (b.x1() - 1), z - b.z()) < 6 || Math.hypot(x - (b.x2() + 1), z - b.z()) < 6) return false;
        }
        return true;
    }

    /** Haine aus Bäumen einer Art (oder gemischt), höchstens {@code hoechstens} Bäume zusammen. */
    private void haineSetzen(SplittableRandom r, int hoechstens) {
        List<Hain> arten = new ArrayList<>(List.of(Hain.EICHEN, Hain.BIRKEN, Hain.MISCH, Hain.KIRSCHEN, Hain.DUNKEL,
                Hain.EICHEN, Hain.BIRKEN, Hain.MISCH));
        for (int i = arten.size() - 1; i > 0; i--) Collections.swap(arten, i, r.nextInt(i + 1));
        int ziel = r.nextInt(6, 9);
        for (int versuch = 0; versuch < 800 && haine.size() < ziel && imOrt < hoechstens - 2; versuch++) {
            int x = r.nextInt(-HALB + 9, HALB - 8);
            int z = r.nextInt(NORD + 18, 46);
            double rad = 6 + r.nextDouble() * 4;
            if (feld(x, z) != Feld.GRAS || reserviert(x, z) || !imFreien(x, z, 22 + rad)) continue;
            boolean frei = true;
            for (HainOrt h : haine) {
                if (h.abstand(x, z) < h.rad() + rad + 7) frei = false;
            }
            if (!frei) continue;
            HainOrt hain = new HainOrt(x, z, rad, arten.get(haine.size()));
            int baeume = Math.min((int) Math.round(rad * 1.4), hoechstens - imOrt);
            int gesetzt = 0;
            for (int k = 0; k < baeume * 10 && gesetzt < baeume; k++) {
                if (hainBaum(r, hain, 0.45, 1, hain.art() == Hain.DUNKEL ? 3.4 : 3.9)) gesetzt++;
            }
            if (gesetzt > 0) haine.add(hain);
        }
        hainArten = arten;
    }

    /** Die gemischte Reihe der Hainarten (für kleine Haine, die später noch dazukommen). */
    private List<Hain> hainArten = List.of();

    /**
     * Ein Baum mehr im Hain, nah an der Mitte (Streuung {@code streuung} mal Radius), höchstens
     * {@code weite} mal den Radius von der Mitte entfernt.
     */
    private boolean hainBaum(SplittableRandom r, HainOrt hain, double streuung, double weite, double abstand) {
        double dx = r.nextGaussian() * hain.rad() * streuung;
        double dz = r.nextGaussian() * hain.rad() * streuung;
        double grenze = hain.rad() * weite;
        if (dx * dx + dz * dz > grenze * grenze) return false;
        int bx = hain.x() + (int) Math.round(dx);
        int bz = hain.z() + (int) Math.round(dz);
        if (feld(bx, bz) != Feld.GRAS || !imFreien(bx, bz, 20) || !baumPlatz(bx, bz, abstand)) return false;
        pflanzen(bx, bz, hainBaum(hain.art(), r.nextDouble()));
        imOrt++;
        return true;
    }

    /**
     * Sind es noch zu wenige Bäume im Ort, wachsen die Haine dichter und etwas über ihren Rand hinaus;
     * reicht das nicht, kommen kleine Haine dazu.
     */
    private void haineAuffuellen(SplittableRandom r) {
        for (int versuch = 0; versuch < 3000 && imOrt < BAEUME_MIN && !haine.isEmpty(); versuch++) {
            HainOrt h = haine.get(r.nextInt(haine.size()));
            hainBaum(r, h, 0.6, 1.35, versuch < 1500 ? 3.4 : 3.0);
        }
        for (int versuch = 0; versuch < 1500 && imOrt < BAEUME_MIN; versuch++) {
            int x = r.nextInt(-HALB + 7, HALB - 6);
            int z = r.nextInt(NORD + 16, 46);
            double rad = 4 + r.nextDouble() * 2;
            if (feld(x, z) != Feld.GRAS || reserviert(x, z) || !imFreien(x, z, 22 + rad)) continue;
            boolean frei = true;
            for (HainOrt h : haine) {
                if (h.abstand(x, z) < h.rad() + rad + 3) frei = false;
            }
            if (!frei) continue;
            Hain art = hainArten.isEmpty() ? Hain.EICHEN : hainArten.get(haine.size() % hainArten.size());
            HainOrt hain = new HainOrt(x, z, rad, art);
            int gesetzt = 0;
            for (int k = 0; k < 60 && gesetzt < 6 && imOrt < BAEUME_MIN; k++) {
                if (hainBaum(r, hain, 0.5, 1, 3.2)) gesetzt++;
            }
            if (gesetzt > 0) haine.add(hain);
        }
    }

    private static Baumart hainBaum(Hain h, double w) {
        return switch (h) {
            case EICHEN -> w < 0.72 ? Baumart.EICHE : w < 0.84 ? Baumart.GROSSE_EICHE : Baumart.BIRKE;
            case BIRKEN -> w < 0.85 ? Baumart.BIRKE : Baumart.EICHE;
            case KIRSCHEN -> w < 0.85 ? Baumart.KIRSCHE : Baumart.AZALEE;
            case DUNKEL -> w < 0.7 ? Baumart.DUNKELEICHE : Baumart.EICHE;
            case MISCH -> w < 0.35 ? Baumart.EICHE : w < 0.6 ? Baumart.BIRKE : w < 0.75 ? Baumart.FICHTE
                    : w < 0.9 ? Baumart.AZALEE : Baumart.KIRSCHE;
        };
    }

    /** Ein paar große Bäume allein auf der Wiese. */
    private void einzelbaeumeSetzen(SplittableRandom r, int ziel) {
        for (int versuch = 0; versuch < 900 && einzelbaeume.size() < ziel; versuch++) {
            int x = r.nextInt(-HALB + 6, HALB - 5);
            int z = r.nextInt(NORD + 16, 46);
            if (feld(x, z) != Feld.GRAS || !imFreien(x, z, 20) || !baumPlatz(x, z, 9)) continue;
            boolean nahHain = false;
            for (HainOrt h : haine) {
                if (h.abstand(x, z) < h.rad() + 8) nahHain = true;
            }
            if (nahHain) continue;
            double w = r.nextDouble();
            Baumart art = w < 0.4 ? Baumart.GROSSE_EICHE : w < 0.65 ? Baumart.KIRSCHE : w < 0.85 ? Baumart.EICHE : Baumart.BIRKE;
            pflanzen(x, z, art);
            einzelbaeume.add(new Baum(x, z, art));
            imOrt++;
        }
    }

    /** Wald auf den Hügeln ringsum: Nadelwald und Laubwald wechseln sich in großen Flächen ab. */
    private void bergwald(SplittableRandom r, Rauschen n) {
        for (int versuch = 0; versuch < 7000; versuch++) {
            int x = r.nextInt(-R + 4, R - 4);
            int z = r.nextInt(-R + 4, 62);
            if (feld(x, z) != Feld.WALD || hoehe(x, z) <= WASSER + 2) continue;
            double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
            if (aussen < 1.5 || aussen > 40 || !baumPlatz(x, z, 3.6)) continue;
            double nadel = (n.wert(x / 40.0 + 300, z / 40.0) + 1) / 2;
            double w = r.nextDouble();
            Baumart art;
            if (r.nextDouble() < 0.2 + 0.65 * nadel) art = w < 0.65 ? Baumart.FICHTE : Baumart.HOHE_FICHTE;
            else art = w < 0.45 ? Baumart.EICHE : w < 0.7 ? Baumart.BIRKE : w < 0.9 ? Baumart.DUNKELEICHE : Baumart.AZALEE;
            pflanzen(x, z, art);
        }
    }

    /** Findlinge: auf offenen Wiesen ein paar, am Hang mehr. */
    private void findlinge(SplittableRandom r) {
        int ziel = r.nextInt(5, 9);
        int gesetzt = 0;
        for (int versuch = 0; versuch < 700 && gesetzt < ziel; versuch++) {
            int x = r.nextInt(-HALB + 6, HALB - 5);
            int z = r.nextInt(NORD + 16, 46);
            if (feld(x, z) != Feld.GRAS || !imFreien(x, z, 24) || !steinPlatz(x, z, 3)) continue;
            findling(r, x, z, r.nextDouble() < 0.3);
            gesetzt++;
        }
        ziel = r.nextInt(12, 20);
        gesetzt = 0;
        for (int versuch = 0; versuch < 2000 && gesetzt < ziel; versuch++) {
            int x = r.nextInt(-R + 6, R - 6);
            int z = r.nextInt(-R + 6, 60);
            if (feld(x, z) != Feld.WALD || hoehe(x, z) <= WASSER + 2) continue;
            double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
            if (aussen < 2 || aussen > 30 || !steinPlatz(x, z, 2)) continue;
            findling(r, x, z, r.nextDouble() < 0.5);
            gesetzt++;
        }
    }

    /** Freier, trockener Grund ohne Bäume im Umkreis, in der Mitte (fast) eben. */
    private boolean steinPlatz(int x, int z, int rand) {
        int h = hoehe(x, z);
        int f = feld[idx(x, z)];
        for (int dz = -rand; dz <= rand; dz++) {
            for (int dx = -rand; dx <= rand; dx++) {
                if (!imBereich(x + dx, z + dz)) return false;
                int i = idx(x + dx, z + dz);
                if (feld[i] != f || reserviert[i] || besetzt[i] || baum[i] || stuecke.containsKey(i)) return false;
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && Math.abs(hoehe[i] - h) > (f == Feld.WALD.ordinal() ? 1 : 0)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void findling(SplittableRandom r, int x, int z, boolean gross) {
        List<Integer> steine = new ArrayList<>();
        String haupt = STEINE[r.nextInt(STEINE.length)];
        steine.add(stein(x, z, 1, haupt));
        if (gross) stein(x, z, 2, r.nextBoolean() ? haupt : "minecraft:mossy_cobblestone");
        int[][] nachbarn = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        int weitere = gross ? r.nextInt(2, 5) : r.nextInt(0, 3);
        for (int k = 0; k < weitere; k++) {
            int[] d = nachbarn[r.nextInt(k < 2 ? 4 : nachbarn.length)];
            steine.add(stein(x + d[0], z + d[1], 1, STEINE[r.nextInt(STEINE.length)]));
        }
        // Moos auf den Steinen
        for (int i : steine) {
            if (r.nextDouble() > 0.35) continue;
            int oben = hoehe[i];
            for (Stueck s : stuecke.get(i)) oben = Math.max(oben, s.y());
            stueck(i, oben + 1, "minecraft:moss_carpet");
        }
    }

    private int stein(int x, int z, int lage, String block) {
        int i = idx(x, z);
        stueck(i, hoehe[i] + lage, block);
        hindernis[i] = true;
        besetzt[i] = true;
        return i;
    }

    /** Umgestürzte Stämme am Rand der Haine und im Bergwald, manche mit Moos darauf. */
    private void totholz(SplittableRandom r) {
        int ziel = haine.isEmpty() ? 0 : r.nextInt(3, 6);
        int gesetzt = 0;
        for (int versuch = 0; versuch < 600 && gesetzt < ziel; versuch++) {
            HainOrt h = haine.get(r.nextInt(haine.size()));
            double a = r.nextDouble() * Math.PI * 2;
            double d = h.rad() + 1 + r.nextDouble() * 3;
            int x = h.x() + (int) Math.round(Math.cos(a) * d);
            int z = h.z() + (int) Math.round(Math.sin(a) * d);
            String holz = switch (h.art()) {
                case BIRKEN -> "birch";
                case DUNKEL -> "dark_oak";
                case KIRSCHEN -> "cherry";
                default -> r.nextBoolean() ? "oak" : "birch";
            };
            if (stamm(r, x, z, holz, true)) gesetzt++;
        }
        ziel = r.nextInt(6, 11);
        gesetzt = 0;
        for (int versuch = 0; versuch < 1500 && gesetzt < ziel; versuch++) {
            int x = r.nextInt(-R + 6, R - 6);
            int z = r.nextInt(-R + 6, 60);
            if (feld(x, z) != Feld.WALD || hoehe(x, z) <= WASSER + 2) continue;
            double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
            if (aussen < 2 || aussen > 30) continue;
            if (stamm(r, x, z, r.nextDouble() < 0.6 ? "spruce" : "oak", false)) gesetzt++;
        }
    }

    private boolean stamm(SplittableRandom r, int x, int z, String holz, boolean amHain) {
        boolean entlangX = r.nextBoolean();
        int laenge = r.nextInt(3, 6);
        int dx = entlangX ? 1 : 0;
        int dz = entlangX ? 0 : 1;
        if (!imBereich(x, z)) return false;
        int h = hoehe(x, z);
        int f = feld[idx(x, z)];
        if (f != Feld.GRAS.ordinal() && f != Feld.WALD.ordinal()) return false;
        for (int k = -1; k <= laenge; k++) {
            for (int q = -1; q <= 1; q++) {
                int cx = x + dx * k + dz * q;
                int cz = z + dz * k + dx * q;
                if (!imBereich(cx, cz)) return false;
                int i = idx(cx, cz);
                if (feld[i] != f || reserviert[i] || besetzt[i] || baum[i] || stuecke.containsKey(i)) return false;
                if (q == 0 && k >= 0 && k < laenge && hoehe[i] != h) return false;
                if (amHain && (!imFreien(cx, cz, 22) || baumNah(cx, cz, 4))) return false;
            }
        }
        for (int k = 0; k < laenge; k++) {
            int i = stein(x + dx * k, z + dz * k, 1, stamm(holz, entlangX));
            if (r.nextDouble() < 0.3) stueck(i, h + 2, "minecraft:moss_carpet");
        }
        return true;
    }

    /**
     * Azaleen zwischen den Bäumen am Hang. Im Ort wachsen keine: Der Stadtbericht zählte sie als
     * Setzlinge mit, und dann käme eine neue Stadt nicht mehr auf genau drei Pfoten.
     */
    private void straeucher(SplittableRandom r) {
        int ziel = r.nextInt(10, 18);
        int gesetzt = 0;
        for (int versuch = 0; versuch < 1500 && gesetzt < ziel; versuch++) {
            int x = r.nextInt(-R + 6, R - 6);
            int z = r.nextInt(-R + 6, 60);
            if (feld(x, z) != Feld.WALD || hoehe(x, z) <= WASSER + 2 || !steinPlatz(x, z, 1)) continue;
            double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
            if (aussen < 2 || aussen > 25) continue;
            stein(x, z, 1, r.nextDouble() < 0.25 ? "minecraft:flowering_azalea" : "minecraft:azalea");
            gesetzt++;
        }
    }

    // ---- Trampelpfade ---------------------------------------------------------------------------------

    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};

    /**
     * Trampelpfade vom Dorfplatz zum Haus, zu den Grundstücken, Rampen, Brücken und zum Bahnhof.
     * Jeder Pfad sucht den günstigsten Weg zum nächsten schon vorhandenen, so entsteht ein Netz wie
     * von vielen Füßen. Gesucht wird auf den begehbaren Feldern, also um Bäume und Steine herum.
     */
    private void pfade(Rauschen n) {
        float[] steh = new float[S * S];
        float[] preis = new float[S * S];
        for (int z = -R; z < R; z++) {
            for (int x = -R; x < R; x++) {
                int i = idx(x, z);
                steh[i] = begehbar(x, z) ? (float) gehY(x, z) : Float.NaN;
            }
        }
        for (int z = -R + 1; z < R - 1; z++) {
            for (int x = -R + 1; x < R - 1; x++) {
                int i = idx(x, z);
                if (Float.isNaN(steh[i])) continue;
                float p = 1f + 0.9f * (float) ((n.wert(x / 6.0 + 900, z / 6.0) + 1) / 2);
                Feld f = Feld.values()[feld[i]];
                if (f == Feld.SAND) p += 1.5f;
                if (f == Feld.BAHNSTEIG) p += 0.5f;
                boolean engeStelle = false;
                boolean ufer = false;
                for (int k = 0; k < 8; k++) {
                    int j = idx(x + DX[k], z + DZ[k]);
                    if (gesperrt[j]) engeStelle = true;
                    if (k < 4 && Feld.values()[feld[j]].nass() && !bruecke(j)) ufer = true;
                }
                if (engeStelle) p += 0.8f;
                if (ufer) p += 0.6f;
                if (grundstueckBei(x, z) >= 0 || imHausgrundstueck(x, z)) p += 6f;
                preis[i] = p;
            }
        }
        boolean[] netz = new boolean[S * S];
        for (int dz = -11; dz <= 11; dz++) {
            for (int dx = -11; dx <= 11; dx++) {
                int i = idx(dx, platzZ + dz);
                if (feld[i] == Feld.PLATZ.ordinal() && oben[i] == Boden.PFAD.ordinal()) netz[i] = true;
            }
        }
        List<Punkt> ziele = new ArrayList<>();
        ziele.add(new Punkt(hausX, hausZ + HAUS_RAND + 2));
        for (Punkt g : grundstuecke) ziele.add(new Punkt(g.x(), g.z() + GRUND_RAND + 2));
        for (Rampe rp : rampen) {
            ziele.add(new Punkt(rp.x(), rp.z() - 1));
            if (!rp.strand()) ziele.add(new Punkt(rp.x(), rp.z() + 4));
        }
        for (Bruecke b : bruecken) {
            ziele.add(new Punkt(b.x1() - 1, b.z()));
            ziele.add(new Punkt(b.x2() + 1, b.z()));
        }
        ziele.add(new Punkt(0, GLEIS + 9));
        ziele.sort(Comparator.comparingDouble(p -> p.abstand(0, platzZ)));
        float[] kosten = new float[S * S];
        int[] vorher = new int[S * S];
        Haufen haufen = new Haufen();
        for (Punkt ziel : ziele) {
            int[] spur = spur(idx(ziel.x(), ziel.z()), netz, steh, preis, kosten, vorher, haufen);
            if (spur == null) continue;
            malen(spur, n);
            for (int i : spur) netz[i] = true;
        }
        // bis vor die Türen und vom Bahnsteig herunter
        for (int z = hausZ + 4; z <= hausZ + HAUS_RAND + 2; z++) pfad(idx(hausX, z), true);
        for (Punkt g : grundstuecke) {
            for (int z = g.z() + 3; z <= g.z() + GRUND_RAND + 2; z++) pfad(idx(g.x(), z), true);
        }
        for (int z = GLEIS + 6; z <= GLEIS + 9; z++) {
            for (int x = -1; x <= 1; x++) pfad(idx(x, z), false);
        }
        // Brücken, hinter denen nichts kommt: der Pfad verliert sich im Gras
        for (Bruecke b : bruecken) {
            auslaufen(b.x1() - 1, b.z(), -1, n);
            auslaufen(b.x2() + 1, b.z(), 1, n);
        }
        // abgetretene Ränder
        for (int z = NORD + 1; z < R - 1; z++) {
            for (int x = -HALB; x <= HALB; x++) {
                int i = idx(x, z);
                if (weg[i] || feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal() || reserviert[i]) continue;
                if (stuecke.containsKey(i)) continue;
                boolean amWeg = weg[idx(x + 1, z)] || weg[idx(x - 1, z)] || weg[idx(x, z + 1)] || weg[idx(x, z - 1)];
                if (amWeg && n.zufall(x + 4000, z) < 0.16) oben[i] = (byte) Boden.GROBERDE.ordinal();
            }
        }
    }

    private boolean imHausgrundstueck(int x, int z) {
        return Math.abs(x - hausX) <= HAUS_RAND && Math.abs(z - hausZ) <= HAUS_RAND;
    }

    /** Kürzeste Spur vom Start bis zum ersten Feld im Netz (Dijkstra), Start zuerst; null ohne Weg. */
    private int[] spur(int start, boolean[] netz, float[] steh, float[] preis, float[] kosten, int[] vorher, Haufen haufen) {
        if (Float.isNaN(steh[start])) return null;
        Arrays.fill(kosten, Float.POSITIVE_INFINITY);
        haufen.leeren();
        kosten[start] = 0;
        vorher[start] = -1;
        haufen.rein(Haufen.schluessel(0, start));
        while (!haufen.leer()) {
            long top = haufen.raus();
            int i = (int) (top & 0xFFFFFFFFL);
            float c = Float.intBitsToFloat((int) (top >>> 32));
            if (c > kosten[i]) continue;
            if (netz[i]) {
                List<Integer> rueck = new ArrayList<>();
                for (int k = i; k >= 0; k = vorher[k]) rueck.add(k);
                int[] out = new int[rueck.size()];
                for (int k = 0; k < out.length; k++) out[k] = rueck.get(out.length - 1 - k);
                return out;
            }
            int x = i % S - R;
            int z = i / S - R;
            for (int k = 0; k < 8; k++) {
                int nx = x + DX[k];
                int nz = z + DZ[k];
                if (!schritt(steh, i, nx, nz)) continue;
                if (k >= 4 && (!schritt(steh, i, nx, z) || !schritt(steh, i, x, nz))) continue;
                int j = idx(nx, nz);
                float neu = c + preis[j] * (k >= 4 ? 1.4142135f : 1f);
                if (neu < kosten[j]) {
                    kosten[j] = neu;
                    vorher[j] = i;
                    haufen.rein(Haufen.schluessel(neu, j));
                }
            }
        }
        return null;
    }

    private static boolean schritt(float[] steh, int von, int x, int z) {
        if (!imBereich(x, z)) return false;
        float b = steh[idx(x, z)];
        return !Float.isNaN(b) && Math.abs(b - steh[von]) <= 1f;
    }

    /** Malt eine Spur als Pfad: Ecken geschlossen, stellenweise zwei Blöcke breit. */
    private void malen(int[] spur, Rauschen n) {
        for (int k = 0; k < spur.length; k++) {
            int i = spur[k];
            pfad(i, false);
            if (k == 0) continue;
            int a = spur[k - 1];
            int ax = a % S - R;
            int az = a / S - R;
            int bx = i % S - R;
            int bz = i / S - R;
            if (ax != bx && az != bz) pfad(idx(bx, az), false);
            if (n.wert(bx / 5.0 + 1300, bz / 5.0) > 0.05) {
                int sx = bx - (bz - az);
                int sz = bz + (bx - ax);
                if (imBereich(sx, sz)) pfad(idx(sx, sz), false);
            }
        }
    }

    /** Ein Feld Pfad auf Gras; in Grundstücke nur, wenn es der Zugang zur Tür ist. */
    private void pfad(int i, boolean zugang) {
        if (feld[i] != Feld.GRAS.ordinal() || stuecke.containsKey(i) || gesperrt[i]) return;
        int x = i % S - R;
        int z = i / S - R;
        if (!zugang && (grundstueckBei(x, z) >= 0 || imHausgrundstueck(x, z))) return;
        oben[i] = (byte) Boden.PFAD.ordinal();
        weg[i] = true;
    }

    /** Hinter einer Brücke ohne Anschluss läuft ein Pfad noch ein Stück weiter und verliert sich. */
    private void auslaufen(int x, int z, int richtung, Rauschen n) {
        for (int q = -1; q <= 1; q++) {
            if (imBereich(x + richtung, z + q) && weg[idx(x + richtung, z + q)]) return;
        }
        int laenge = 7 + (int) (n.zufall(x, z) * 6);
        double zz = z;
        for (int k = 1; k <= laenge; k++) {
            int cx = x + richtung * k;
            zz += n.wert(cx / 4.0 + 5100, z / 4.0) * 0.6;
            int cz = (int) Math.round(zz);
            if (!imBereich(cx, cz) || !begehbar(cx, cz)) return;
            if (n.zufall(cx + 77, cz) < 1.0 - (double) k / (laenge + 1)) pfad(idx(cx, cz), false);
        }
    }

    /** Ein kleiner Binärhaufen für die Pfadsuche: Kosten (als Bits) und Feld in einer Zahl. */
    private static final class Haufen {
        private long[] a = new long[4096];
        private int n;

        static long schluessel(float kosten, int feld) {
            return ((long) Float.floatToRawIntBits(kosten) << 32) | feld;
        }

        void rein(long v) {
            if (n == a.length) a = Arrays.copyOf(a, n * 2);
            int i = n++;
            while (i > 0) {
                int p = (i - 1) >> 1;
                if (a[p] <= v) break;
                a[i] = a[p];
                i = p;
            }
            a[i] = v;
        }

        long raus() {
            long top = a[0];
            long v = a[--n];
            int i = 0;
            while (true) {
                int c = 2 * i + 1;
                if (c >= n) break;
                if (c + 1 < n && a[c + 1] < a[c]) c++;
                if (v <= a[c]) break;
                a[i] = a[c];
                i = c;
            }
            a[i] = v;
            return top;
        }

        boolean leer() {
            return n == 0;
        }

        void leeren() {
            n = 0;
        }
    }

    // ---- Boden und Pflanzen ---------------------------------------------------------------------------

    /** Freie Wiese ohne Pfad, Stück, Baum oder Stein, nicht reserviert. */
    private boolean frei(int i) {
        return !reserviert[i] && !besetzt[i] && !weg[i] && !baum[i] && !hindernis[i] && !stuecke.containsKey(i);
    }

    /** Wie tief man im Schatten eines Hains steht: 0 draußen, 1 in der Mitte. */
    private double schatten(int x, int z) {
        double s = 0;
        for (HainOrt h : haine) s = Math.max(s, 1 - h.abstand(x, z) / (h.rad() + 1.5));
        return Math.max(0, s);
    }

    private HainOrt hainBei(int x, int z) {
        HainOrt bester = null;
        double best = Double.MAX_VALUE;
        for (HainOrt h : haine) {
            double d = h.abstand(x, z) / (h.rad() + 1.5);
            if (d < 1 && d < best) {
                best = d;
                bester = h;
            }
        }
        return bester;
    }

    /** Waldboden unter den Hainen: Podsol, Moos, grobe Erde und Wurzelerde je nach Hain. */
    private void waldboden(Rauschen n) {
        for (HainOrt h : haine) {
            int a = (int) Math.ceil(h.rad() + 4);
            for (int dz = -a; dz <= a; dz++) {
                for (int dx = -a; dx <= a; dx++) {
                    int x = h.x() + dx;
                    int z = h.z() + dz;
                    if (!imBereich(x, z)) continue;
                    int i = idx(x, z);
                    if (feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal() || reserviert[i] || weg[i]) continue;
                    double d = Math.hypot(dx, dz) / (h.rad() + 1.5) + n.wert(x / 3.0 + 1700, z / 3.0) * 0.25;
                    if (d > 1) continue;
                    double m = n.wert(x / 4.0 + 2100, z / 4.0) + (d - 0.5) * 0.4;
                    Boden b = switch (h.art()) {
                        case DUNKEL -> m > -0.1 ? Boden.MOOS : m < -0.5 ? Boden.GROBERDE : Boden.PODSOL;
                        case EICHEN, MISCH -> m > 0.25 ? Boden.PODSOL : m < -0.55 ? Boden.GROBERDE
                                : m < -0.42 ? Boden.WURZELERDE : Boden.GRAS;
                        case BIRKEN -> m > 0.45 ? Boden.PODSOL : Boden.GRAS;
                        case KIRSCHEN -> Boden.GRAS;
                    };
                    oben[i] = (byte) b.ordinal();
                }
            }
        }
    }

    /** Hier und da ein Fleck grobe Erde mitten in der Wiese, nicht am Dorfplatz. */
    private void bodenflecken(Rauschen n) {
        for (int z = NORD + 2; z < R - 1; z++) {
            for (int x = -HALB + 1; x <= HALB - 1; x++) {
                int i = idx(x, z);
                if (feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal() || reserviert[i] || weg[i] || baum[i]) continue;
                if (Math.hypot(x, z - platzZ) < 16) continue;
                double v = n.fbm(x / 6.0 + 2500, z / 6.0, 2);
                if (v < 0.56) continue;
                oben[i] = (byte) (v > 0.66 && n.zufall(x + 7, z) < 0.5 ? Boden.WURZELERDE : Boden.GROBERDE).ordinal();
            }
        }
    }

    /** Ufer: am Fluss Kies und Sand, an Teichen Kies und Moos. */
    private void ufer(Rauschen n) {
        for (int z = -R + 1; z < R - 1; z++) {
            for (int x = -R + 1; x < R - 1; x++) {
                int i = idx(x, z);
                if (feld[i] != Feld.GRAS.ordinal() || oben[i] != Boden.GRAS.ordinal() || reserviert[i] || weg[i] || baum[i]) continue;
                boolean fluss = false;
                boolean teich = false;
                for (int k = 0; k < 8; k++) {
                    int j = idx(x + DX[k], z + DZ[k]);
                    if (feld[j] == Feld.FLUSS.ordinal() && !bruecke(j)) fluss = true;
                    if (feld[j] == Feld.TEICH.ordinal()) teich = true;
                }
                if (!fluss && !teich) continue;
                double k = n.wert(x / 3.5 + 3100, z / 3.5);
                Boden b = fluss ? (k > 0.25 ? Boden.KIES : k < -0.3 ? Boden.SAND : null)
                        : (k > 0.3 ? Boden.KIES : k < -0.25 ? Boden.MOOS : null);
                if (b != null) oben[i] = (byte) b.ordinal();
            }
        }
    }

    /** Setzt eine Pflanze (eine oder zwei Lagen hoch) auf ein freies Feld. */
    private boolean pflanze(int i, String block, String darueber, boolean blume) {
        if (!frei(i)) return false;
        stueck(i, hoehe[i] + 1, block);
        if (darueber != null) stueck(i, hoehe[i] + 2, darueber);
        besetzt[i] = true;
        if (blume) blumen++;
        return true;
    }

    /** Eine Wiesenstelle für Blumen: Gras obenauf, nicht im Hain, nicht am Dorfplatz. */
    private boolean blumenStelle(int x, int z) {
        if (!imBereich(x, z) || Math.abs(x) > HALB - 1) return false;
        int i = idx(x, z);
        return feld[i] == Feld.GRAS.ordinal() && oben[i] == Boden.GRAS.ordinal() && frei(i)
                && Math.hypot(x, z - platzZ) >= 16 && schatten(x, z) < 0.3;
    }

    /** Kein Baumstamm im Umkreis (für hohe Pflanzen, die sonst in eine Krone wachsen). */
    private boolean baumNah(int x, int z, int r) {
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                if (imBereich(x + dx, z + dz) && baum[idx(x + dx, z + dz)]) return true;
            }
        }
        return false;
    }

    /** Blumenwiesen: Gruppen einer Sorte, Wildblumen, hohe Blumen und einzelne dazwischen. */
    private void blumenwiesen(SplittableRandom r) {
        for (int c = 0; c < 26; c++) {
            int cx = r.nextInt(-HALB + 4, HALB - 3);
            int cz = r.nextInt(NORD + 6, 48);
            String sorte = BLUMEN[r.nextInt(BLUMEN.length)];
            int ziel = r.nextInt(4, 10);
            int gesetzt = 0;
            for (int k = 0; k < ziel * 4 && gesetzt < ziel; k++) {
                int x = cx + r.nextInt(-3, 4);
                int z = cz + r.nextInt(-3, 4);
                if (blumenStelle(x, z) && pflanze(idx(x, z), sorte, null, true)) gesetzt++;
            }
        }
        for (int c = 0; c < 15; c++) {
            int cx = r.nextInt(-HALB + 4, HALB - 3);
            int cz = r.nextInt(NORD + 6, 48);
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    if (dx * dx + dz * dz > 9 || r.nextDouble() > 0.55 || !blumenStelle(cx + dx, cz + dz)) continue;
                    pflanze(idx(cx + dx, cz + dz), wildblumen(r.nextInt(4), r.nextInt(1, 5)), null, true);
                }
            }
        }
        String[] hoch = {"lilac", "peony", "rose_bush"};
        for (int c = 0; c < 5; c++) {
            int cx = r.nextInt(-HALB + 4, HALB - 3);
            int cz = r.nextInt(NORD + 6, 48);
            String sorte = hoch[r.nextInt(hoch.length)];
            int ziel = r.nextInt(2, 5);
            int gesetzt = 0;
            for (int k = 0; k < ziel * 4 && gesetzt < ziel; k++) {
                int x = cx + r.nextInt(-2, 3);
                int z = cz + r.nextInt(-2, 3);
                if (!blumenStelle(x, z) || baumNah(x, z, 4)) continue;
                if (pflanze(idx(x, z), doppelt(sorte, false), doppelt(sorte, true), true)) gesetzt++;
            }
        }
        for (int k = 0; k < 60; k++) {
            int x = r.nextInt(-HALB + 2, HALB - 1);
            int z = r.nextInt(NORD + 4, 50);
            if (blumenStelle(x, z)) pflanze(idx(x, z), BLUMEN[r.nextInt(BLUMEN.length)], null, true);
        }
    }

    /** Sind es noch zu wenige Blumen, blühen auf den Wiesen ein paar mehr. */
    private void blumenAuffuellen(SplittableRandom r) {
        for (int versuch = 0; versuch < 6000 && blumen < BLUMEN_MIN; versuch++) {
            int x = r.nextInt(-HALB + 2, HALB - 1);
            int z = r.nextInt(NORD + 4, 50);
            if (!blumenStelle(x, z)) continue;
            String sorte = r.nextDouble() < 0.4 ? wildblumen(r.nextInt(4), r.nextInt(1, 5)) : BLUMEN[r.nextInt(BLUMEN.length)];
            pflanze(idx(x, z), sorte, null, true);
        }
    }

    /** Unter Kirschen liegen Rosablüten, unter Eichen Laub, unter Birken Wildblumen. */
    private void unterDenEinzelbaeumen(SplittableRandom r) {
        for (Baum b : einzelbaeume) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int dx = -5; dx <= 5; dx++) {
                    double d = Math.hypot(dx, dz);
                    if (d < 1.5 || d > 5) continue;
                    int x = b.x() + dx;
                    int z = b.z() + dz;
                    if (!imBereich(x, z) || feld(x, z) != Feld.GRAS || Math.hypot(x, z - platzZ) < 16) continue;
                    int i = idx(x, z);
                    if (!frei(i)) continue;
                    switch (b.art()) {
                        case KIRSCHE -> {
                            if (r.nextDouble() < 0.5) pflanze(i, rosablueten(r.nextInt(4), r.nextInt(1, 5)), null, true);
                        }
                        case BIRKE -> {
                            if (r.nextDouble() < 0.2) pflanze(i, wildblumen(r.nextInt(4), r.nextInt(1, 5)), null, true);
                        }
                        default -> {
                            if (r.nextDouble() < 0.35 * (1 - d / 6)) pflanze(i, laub(r.nextInt(4), r.nextInt(1, 5)), null, false);
                        }
                    }
                }
            }
        }
    }

    /** Glühwürmchenbüsche am Ufer: Nachts leuchten dort die Glühwürmchen. */
    private void amWasser(SplittableRandom r) {
        int ziel = r.nextInt(6, 13);
        int gesetzt = 0;
        for (int versuch = 0; versuch < 3000 && gesetzt < ziel; versuch++) {
            int x = r.nextInt(-HALB + 2, HALB - 1);
            int z = r.nextInt(NORD + 4, 52);
            int i = idx(x, z);
            if (feld[i] != Feld.GRAS.ordinal() || !frei(i) || Math.hypot(x, z - platzZ) < 16) continue;
            boolean nass = false;
            for (int dz = -2; dz <= 2 && !nass; dz++) {
                for (int dx = -2; dx <= 2 && !nass; dx++) {
                    Feld f = feld(x + dx, z + dz);
                    nass = f == Feld.FLUSS || f == Feld.TEICH;
                }
            }
            if (nass && pflanze(i, "minecraft:firefly_bush", null, false)) gesetzt++;
        }
    }

    /**
     * Gras, Farn, Laub und Pilze auf allen freien Feldern: dichte Wiesen und kurz gemähte Stellen im
     * Wechsel, unter den Hainen Waldboden, am Hang Bergwiese. Der Dorfanger um den Platz bleibt kurz.
     */
    private void wiese(SplittableRandom r, Rauschen n) {
        for (int z = -R + 2; z < R - 2; z++) {
            for (int x = -R + 2; x < R - 2; x++) {
                int i = idx(x, z);
                Feld f = Feld.values()[feld[i]];
                if ((f != Feld.GRAS && f != Feld.WALD) || !frei(i)) continue;
                if (f == Feld.WALD) {
                    double aussen = Math.hypot(Math.max(Math.abs(x) - HALB, 0), Math.max(NORD - z, 0));
                    if (aussen > 22 || hoehe[i] <= WASSER + 1) continue;
                } else if (Math.hypot(x, z - platzZ) < 16) {
                    continue;
                }
                double u = r.nextDouble();
                double m = (n.fbm(x / 15.0 + 3700, z / 15.0, 2) + 1) / 2;
                HainOrt hain = f == Feld.GRAS ? hainBei(x, z) : null;
                Boden b = Boden.values()[oben[i]];
                String pflanze = null;
                String darueber = null;
                if (b == Boden.PODSOL) {
                    if (u < 0.18) pflanze = "minecraft:fern";
                    else if (u < 0.23 && !baumNah(x, z, 3)) {
                        pflanze = doppelt("large_fern", false);
                        darueber = doppelt("large_fern", true);
                    } else if (u < 0.28) pflanze = r.nextDouble() < 0.7 ? "minecraft:brown_mushroom" : "minecraft:red_mushroom";
                    else if (u < 0.46) pflanze = laub(r.nextInt(4), r.nextInt(1, 5));
                    else if (u < 0.52) pflanze = "minecraft:short_grass";
                } else if (b == Boden.MOOS) {
                    if (u < 0.12) pflanze = "minecraft:fern";
                    else if (u < 0.24) pflanze = "minecraft:short_grass";
                } else if (b == Boden.GROBERDE || b == Boden.ERDE || b == Boden.WURZELERDE) {
                    if (u < 0.07) pflanze = "minecraft:short_grass";
                } else if (b == Boden.GRAS) {
                    if (hain != null && hain.art() == Hain.KIRSCHEN) {
                        if (u < 0.4) pflanze = rosablueten(r.nextInt(4), r.nextInt(1, 5));
                        else if (u < 0.55) pflanze = "minecraft:short_grass";
                    } else if (hain != null) {
                        if (u < 0.22) pflanze = laub(r.nextInt(4), r.nextInt(1, 5));
                        else if (u < 0.36) pflanze = "minecraft:fern";
                        else if (u < 0.52) pflanze = "minecraft:short_grass";
                        else if (u < 0.56) pflanze = "minecraft:bush";
                    } else {
                        double p = f == Feld.WALD ? 0.18 + 0.4 * m : 0.03 + 0.5 * m * m;
                        if (u < p) {
                            boolean hoch = m > 0.6 && r.nextDouble() < 0.3 && !baumNah(x, z, 4);
                            if (hoch) {
                                pflanze = doppelt("tall_grass", false);
                                darueber = doppelt("tall_grass", true);
                            } else {
                                pflanze = f == Feld.WALD && r.nextDouble() < 0.3 ? "minecraft:fern" : "minecraft:short_grass";
                            }
                        } else if (u < p + 0.008) {
                            pflanze = "minecraft:bush";
                        }
                    }
                }
                if (pflanze != null) pflanze(i, pflanze, darueber, pflanze.contains("petals"));
            }
        }
    }

    /** Trockenes Strandgras oben am Strand. */
    private void strand(SplittableRandom r) {
        for (int z = NORD; z < R - 1; z++) {
            for (int x = -GRENZE; x <= GRENZE; x++) {
                int i = idx(x, z);
                if (feld[i] != Feld.SAND.ordinal() || !frei(i) || hoehe[i] < WASSER + 1) continue;
                if (r.nextDouble() < 0.045) {
                    pflanze(i, r.nextDouble() < 0.7 ? "minecraft:short_dry_grass" : "minecraft:tall_dry_grass", null, false);
                }
            }
        }
    }

    /** Seegras im Meer und im Fluss, Seerosen und Seegras in den Teichen. */
    private void wasserpflanzen(SplittableRandom r, Rauschen n) {
        for (int z = -GRENZE - 8; z <= GRENZE + 8; z++) {
            for (int x = -GRENZE - 8; x <= GRENZE + 8; x++) {
                if (!imBereich(x, z)) continue;
                int i = idx(x, z);
                Feld f = Feld.values()[feld[i]];
                if (!f.nass() || stuecke.containsKey(i)) continue;
                int tiefe = wasser[i] - hoehe[i];
                double v = n.wert(x / 8.0 + 4100, z / 8.0);
                double u = r.nextDouble();
                switch (f) {
                    case MEER -> {
                        if (tiefe < 2 || v < 0.05 || u > 0.45) continue;
                        if (tiefe >= 3 && r.nextDouble() < 0.3) {
                            stueck(i, hoehe[i] + 1, doppelt("tall_seagrass", false));
                            stueck(i, hoehe[i] + 2, doppelt("tall_seagrass", true));
                        } else {
                            stueck(i, hoehe[i] + 1, "minecraft:seagrass");
                        }
                    }
                    case FLUSS -> {
                        if (tiefe >= 2 && v > 0.15 && u < 0.3) stueck(i, hoehe[i] + 1, "minecraft:seagrass");
                    }
                    case TEICH -> {
                        if (v > -0.1 && u < 0.16) stueck(i, wasser[i] + 1, "minecraft:lily_pad");
                        else if (tiefe >= 2 && u < 0.3) stueck(i, hoehe[i] + 1, "minecraft:seagrass");
                    }
                    default -> {
                    }
                }
            }
        }
    }

    // ---- Hilfen -----------------------------------------------------------------------------------

    private static int idx(int x, int z) {
        return (z + R) * S + (x + R);
    }

    private void setze(int i, Feld f, int y, Boden o, Boden u) {
        feld[i] = (byte) f.ordinal();
        hoehe[i] = (byte) y;
        oben[i] = (byte) o.ordinal();
        unter[i] = (byte) u.ordinal();
        if (!f.nass()) wasser[i] = 0;
    }

    private void stueck(int i, int y, String block) {
        List<Stueck> liste = stuecke.computeIfAbsent(i, k -> new ArrayList<>(2));
        liste.removeIf(s -> s.y() == y);
        liste.add(new Stueck(y, block));
    }

    private static int runde(double v) {
        return (int) Math.round(v);
    }

    private static double glatt(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static double catmullRom(int[] zs, double[] xs, double z) {
        int i = 0;
        while (i < zs.length - 2 && z >= zs[i + 1]) i++;
        double t = (z - zs[i]) / (double) (zs[i + 1] - zs[i]);
        double p0 = xs[Math.max(0, i - 1)];
        double p1 = xs[i];
        double p2 = xs[i + 1];
        double p3 = xs[Math.min(xs.length - 1, i + 2)];
        double t2 = t * t;
        double t3 = t2 * t;
        return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }
}
