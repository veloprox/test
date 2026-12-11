package dev.pfotenhain.stadt;

import dev.pfotenhain.natur.Kreatur;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
        ANDESIT("minecraft:polished_andesite"), MOOS("minecraft:moss_block");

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
        return alle;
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
    private int seite;
    private int platzZ;
    private int wasserfallZ;
    private int muendungX;
    private int muendungZ;
    private int hausX;
    private int hausZ;
    private int blumen;
    private Punkt quelle;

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
        baeume(r, n);
        blumen(r);
        grabKandidatenSammeln();
        schatzstellenSammeln();
        sperren();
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
                if (feld[i] != Feld.GRAS.ordinal() || reserviert[i] || besetzt[i] || stuecke.containsKey(i)) continue;
                boolean ok = true;
                for (int dz = -2; dz <= 2 && ok; dz++) {
                    for (int dx = -2; dx <= 2 && ok; dx++) {
                        int j = idx(x + dx, z + dz);
                        if (Feld.values()[feld[j]].nass() || hoehe[j] != hoehe[i] || baum[j]) ok = false;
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
