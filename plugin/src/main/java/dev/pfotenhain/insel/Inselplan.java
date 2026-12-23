package dev.pfotenhain.insel;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.natur.Kreatur;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Der Plan einer Wolkeninsel: ein kleines Atoll über dem Wolkenmeer, aus seiner Nummer immer gleich
 * berechnet (reine Rechnung, ohne Server). Ein Ring aus Strand und Wiese mit Palmen, Blumen und einem
 * Hügel mit Blütenbaum, innen eine türkise Lagune mit Korallen und einem Steg, auf dem Ring ein
 * Quellteich und Gretas Landeplatz mit dem Ballon.
 *
 * <p>Die Inseln liegen auf einer Reihe in der Welt {@code pfotenhain_wolkeninsel}, jede auf ihrem
 * Platz ({@link #PLAETZE} Stück, {@link #ABSTAND} Blöcke auseinander). Spieler können dort nichts
 * verändern, also bleibt jede Insel, wie sie ist, und wird für den nächsten Ausflug wiederverwendet.
 * Ändert sich der Plan, wird {@link #FASSUNG} erhöht: Dann liegen alle Plätze woanders und die Inseln
 * entstehen neu. Kleinigkeiten am Bewuchs brauchen das nicht, sie zeigen sich auf neuen Inseln.</p>
 */
public final class Inselplan {

    /** Abstand zweier Inseln (Blöcke). */
    public static final int ABSTAND = 512;
    /** Fassung des Plans; eine neue Fassung verlegt alle Plätze (siehe oben). */
    public static final int FASSUNG = 1;
    /** So viele Inseln gibt es, also so viele Ausflüge gleichzeitig. */
    public static final int PLAETZE = 32;
    /** Höhe von Strand und Lagune. */
    public static final int STRAND = 180;
    /** Unterkante des Wolkenmeers. */
    public static final int WOLKEN = 136;
    /** Alles einer Insel liegt in diesem Abstand um ihre Mitte. */
    public static final int REICHWEITE = 64;
    /** Wer tiefer fällt, wird zu Greta zurückgeholt. */
    public static final int ABSTURZ = STRAND - 28;

    private static final Map<Integer, Inselplan> PLAENE = new ConcurrentHashMap<>();

    private static final String[] NAMEN = {
            T.k("Federleicht"), T.k("Sonnenkranz"), T.k("Muschelring"), T.k("Wolkenwiege"), T.k("Palmenkrone"), T.k("Brisenbucht"),
            T.k("Himmelsnest"), T.k("Kokosklecks"), T.k("Lagunenlicht"), T.k("Möwenmulde"), T.k("Sternfruchtring"), T.k("Türkisauge"),
            T.k("Windspiel"), T.k("Blütenboje"), T.k("Korallenkuss"), T.k("Sonnensegel"), T.k("Seidenwolke"), T.k("Mangoschimmer"),
            T.k("Perlmuttring"), T.k("Abendbrise"), T.k("Lichtfang"), T.k("Regenbogenrand"), T.k("Schwebeglück"), T.k("Wellenwiege"),
            T.k("Federwolke"), T.k("Zuckerwatte"), T.k("Morgenrot"), T.k("Ballonhafen"), T.k("Pustewind"), T.k("Himmelsbad"),
            T.k("Schäfchenhain"), T.k("Gänsefeder")};

    // ---- Blöcke ---------------------------------------------------------------------------------
    static final String GRAS = "minecraft:grass_block";
    static final String SAND = "minecraft:sand";
    static final String ERDE = "minecraft:dirt";
    static final String SANDSTEIN = "minecraft:sandstone";
    static final String STEIN = "minecraft:stone";
    static final String ANDESIT = "minecraft:andesite";
    static final String KALZIT = "minecraft:calcite";
    static final String TUFF = "minecraft:tuff";
    static final String TON = "minecraft:clay";
    static final String PFAD = "minecraft:dirt_path";
    static final String WURZELN = "minecraft:hanging_roots";
    static final String WOLKE = "minecraft:white_wool";
    static final String STAMM = "minecraft:jungle_log[axis=y]";
    static final String PALMBLATT = "minecraft:jungle_leaves[persistent=true]";
    static final String KIRSCHSTAMM = "minecraft:cherry_log[axis=y]";
    static final String KIRSCHBLATT = "minecraft:cherry_leaves[persistent=true]";
    static final String KORBBODEN = "minecraft:bamboo_planks";
    static final String KORB = "minecraft:stripped_bamboo_block[axis=y]";
    static final String KETTE = "minecraft:iron_chain[axis=y]";
    static final String ZAUN = "minecraft:spruce_fence";
    static final String LATERNE = "minecraft:lantern";
    static final String PLANKE = "minecraft:spruce_slab[type=bottom]";
    static final String PFOSTEN = "minecraft:spruce_log[axis=y]";
    static final String FASS = "minecraft:barrel[facing=up]";
    static final String SEEROSE = "minecraft:lily_pad";
    static final String SCHILF = "minecraft:sugar_cane";
    static final String SEEGRAS = "minecraft:seagrass";
    static final String SEEGURKE = "minecraft:sea_pickle[pickles=3,waterlogged=true]";
    static final String[] BALLON = {"minecraft:orange_wool", "minecraft:white_wool", "minecraft:red_wool",
            "minecraft:yellow_wool", "minecraft:light_blue_wool", "minecraft:white_wool"};
    static final String[] BLUMEN = {"minecraft:torchflower", "minecraft:blue_orchid", "minecraft:allium",
            "minecraft:orange_tulip", "minecraft:pink_tulip", "minecraft:red_tulip", "minecraft:cornflower",
            "minecraft:oxeye_daisy", "minecraft:pink_petals[flower_amount=3,facing=north]"};
    static final String[] HOHE_BLUMEN = {"minecraft:rose_bush", "minecraft:peony", "minecraft:lilac",
            "minecraft:pitcher_plant"};
    static final String[] BUESCHE = {"minecraft:flowering_azalea", "minecraft:azalea"};
    static final String[] KORALLEN = {"tube", "brain", "bubble", "fire", "horn"};

    /** Alle Blöcke, die ein Plan verwenden kann (der Generator legt sie vorab im Hauptthread an). */
    public static List<String> alleBloecke() {
        Set<String> out = new LinkedHashSet<>(List.of(GRAS, SAND, ERDE, SANDSTEIN, STEIN, ANDESIT, KALZIT, TUFF, TON,
                PFAD, WURZELN, WOLKE, STAMM, PALMBLATT, KIRSCHSTAMM, KIRSCHBLATT, KORBBODEN, KORB, KETTE, ZAUN,
                LATERNE, PLANKE, PFOSTEN, FASS, SEEROSE, SCHILF, SEEGRAS, SEEGURKE,
                "minecraft:short_grass", "minecraft:fern", "minecraft:water",
                "minecraft:tall_seagrass[half=lower]", "minecraft:tall_seagrass[half=upper]",
                "minecraft:large_fern[half=lower]", "minecraft:large_fern[half=upper]"));
        out.addAll(List.of(BALLON));
        out.addAll(List.of(BLUMEN));
        out.addAll(List.of(BUESCHE));
        for (String h : HOHE_BLUMEN) {
            out.add(h + "[half=lower]");
            out.add(h + "[half=upper]");
        }
        for (String k : KORALLEN) {
            out.add("minecraft:" + k + "_coral_block");
            out.add("minecraft:" + k + "_coral");
            out.add("minecraft:" + k + "_coral_fan");
        }
        for (String f : List.of("north", "south", "east", "west")) out.add("minecraft:cocoa[age=2,facing=" + f + "]");
        for (String b : List.of("none", "small", "large")) out.add("minecraft:bamboo[age=0,leaves=" + b + ",stage=0]");
        return List.copyOf(out);
    }

    // ---- Ergebnisse -----------------------------------------------------------------------------

    /** Ein Block über (oder unter) einer Säule. */
    public record Stueck(int y, String block) {
    }

    /** Eine Blockstelle in der Welt. */
    public record Stelle(int x, int y, int z) {
    }

    /** Ein Platz zum Stehen: Mitte des Blocks, Füße auf y, Blickrichtung yaw. */
    public record Platz(double x, double y, double z, float yaw) {
    }

    /**
     * Eine Säule der Insel.
     *
     * @param unten     unterster fester Block
     * @param oben      oberster fester Block (Oberfläche, bei Wasser der Grund)
     * @param decke     Block der Oberfläche
     * @param wasser    oberstes Wasser (oder {@link Integer#MIN_VALUE})
     * @param gewaesser Lagune ({@link Kreatur.Ort#MEER}) oder Quellteich ({@link Kreatur.Ort#TEICH}), sonst null
     */
    public record Spalte(int unten, int oben, String decke, int wasser, Kreatur.Ort gewaesser) {

        public boolean nass() {
            return wasser != Integer.MIN_VALUE;
        }
    }

    // ---- Lage -----------------------------------------------------------------------------------

    public static int mitteX(int platz) {
        return platz * ABSTAND;
    }

    /** Alle Inseln liegen in einer Reihe bei diesem z; eine neue Fassung rückt die Reihe weiter. */
    public static int reiheZ() {
        return FASSUNG * 16384;
    }

    /** Auf welchem Platz liegt diese Stelle (falls überhaupt nahe einer Insel)? */
    public static OptionalInt platzBei(double x, double z) {
        if (Math.abs(z - reiheZ()) > ABSTAND / 2.0) return OptionalInt.empty();
        int p = (int) Math.floor((x + ABSTAND / 2.0) / ABSTAND);
        return p >= 0 && p < PLAETZE ? OptionalInt.of(p) : OptionalInt.empty();
    }

    public static Inselplan von(int platz) {
        if (platz < 0 || platz >= PLAETZE) throw new IllegalArgumentException(T.t("Platz {0}", platz));
        return PLAENE.computeIfAbsent(platz, Inselplan::new);
    }

    /** Der Plan der Insel bei dieser Stelle, falls sie nahe genug liegt. */
    public static Optional<Inselplan> bei(double x, double z) {
        OptionalInt p = platzBei(x, z);
        if (p.isEmpty()) return Optional.empty();
        Inselplan plan = von(p.getAsInt());
        return plan.nahe(x, z, REICHWEITE) ? Optional.of(plan) : Optional.empty();
    }

    // ---- Der Plan -------------------------------------------------------------------------------

    private final int platz;
    private final int mx;
    private final int mz;
    private final String name;
    private final double aussen;
    private final double[] aw = new double[3];
    private final double[] ap = new double[3];
    private final double innen;
    private final double[] iw = new double[2];
    private final double[] ip = new double[2];
    private final double[] hp = new double[2];
    private final double huegelWinkel;
    // Flächen, die eben sein sollen: Quellteich und Landeplatz
    private final double teichX;
    private final double teichZ;
    private final double teichR;
    private final int teichH;
    private final double landeX;
    private final double landeZ;
    private final int landeH;
    private final int korbX;
    private final int korbZ;
    private final int korbDx;
    private final int korbDz;
    private final Map<Long, List<Stueck>> stuecke = new HashMap<>();
    private final Set<Long> pfad = new HashSet<>();
    private final Set<Long> steg = new HashSet<>();
    private final List<Stelle> federn = new ArrayList<>();
    private final int huegelX;
    private final int huegelZ;

    private Inselplan(int platz) {
        this.platz = platz;
        this.mx = mitteX(platz);
        this.mz = reiheZ();
        this.name = NAMEN[platz % NAMEN.length];
        SplittableRandom r = new SplittableRandom(0x576F6C6B65L * 31 + platz * 1_000_003L + FASSUNG * 7919L);
        aussen = 30 + r.nextInt(7);
        aw[0] = 0.05 + r.nextDouble() * 0.04;
        aw[1] = 0.03 + r.nextDouble() * 0.03;
        aw[2] = 0.01 + r.nextDouble() * 0.02;
        for (int i = 0; i < 3; i++) ap[i] = r.nextDouble() * Math.PI * 2;
        innen = aussen * (0.34 + r.nextDouble() * 0.06);
        iw[0] = 0.06 + r.nextDouble() * 0.06;
        iw[1] = 0.03 + r.nextDouble() * 0.03;
        for (int i = 0; i < 2; i++) ip[i] = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 2; i++) hp[i] = r.nextDouble() * Math.PI * 2;

        double lande = r.nextDouble() * Math.PI * 2;
        double teich = lande + Math.PI * 2 / 3 + (r.nextDouble() - 0.5) * 0.6;
        huegelWinkel = lande + Math.PI * 4 / 3 + (r.nextDouble() - 0.5) * 0.6;
        double stegWinkel = lande + (r.nextBoolean() ? 0.6 : -0.6);

        // Quellteich in der Mitte des Rings, so groß, wie der Ring es erlaubt
        double tb = breite(teich);
        double td = innenRand(teich) + tb / 2;
        teichX = mx + Math.cos(teich) * td;
        teichZ = mz + Math.sin(teich) * td;
        teichR = Math.max(1.8, Math.min(3.2, tb / 2 - 3.5));
        teichH = STRAND + 3;

        // Landeplatz: eben, mit dem Korb in der Mitte; die Öffnung zeigt zur Lagune
        double lb = breite(lande);
        double ld = innenRand(lande) + lb * 0.5;
        landeX = mx + Math.cos(lande) * ld;
        landeZ = mz + Math.sin(lande) * ld;
        landeH = STRAND + 2;
        korbX = (int) Math.floor(landeX);
        korbZ = (int) Math.floor(landeZ);
        double zurMitteX = mx - landeX;
        double zurMitteZ = mz - landeZ;
        if (Math.abs(zurMitteX) >= Math.abs(zurMitteZ)) {
            korbDx = zurMitteX >= 0 ? 1 : -1;
            korbDz = 0;
        } else {
            korbDx = 0;
            korbDz = zurMitteZ >= 0 ? 1 : -1;
        }

        double hd = innenRand(huegelWinkel) + breite(huegelWinkel) * 0.5;
        huegelX = (int) Math.floor(mx + Math.cos(huegelWinkel) * hd);
        huegelZ = (int) Math.floor(mz + Math.sin(huegelWinkel) * hd);

        ballon();
        int[] stegStart = steg(stegWinkel);
        weg(korbX + korbDx * 3, korbZ + korbDz * 3, stegStart[0], stegStart[1]);
        laternen();
        bluetenbaum();
        palmen(r);
        bambus(r);
        federstellen(r);
        // was später wuchs (Bambus, Palmwedel), kann eine früh gelegte Feder verdecken
        federn.removeIf(f -> !steg.contains(key(f.x(), f.z())) && !federFrei(f.x(), f.y(), f.z()));
    }

    public int platz() {
        return platz;
    }

    public String name() {
        return T.t(name);
    }

    public int mitteX() {
        return mx;
    }

    public int mitteZ() {
        return mz;
    }

    /** Liegt die Stelle höchstens {@code radius} Blöcke von der Inselmitte entfernt? */
    public boolean nahe(double x, double z, double radius) {
        double dx = x - mx;
        double dz = z - mz;
        return dx * dx + dz * dz <= radius * radius;
    }

    // ---- Form -----------------------------------------------------------------------------------

    private double aussenRand(double th) {
        return aussen * (1 + aw[0] * Math.sin(2 * th + ap[0]) + aw[1] * Math.sin(3 * th + ap[1])
                + aw[2] * Math.sin(5 * th + ap[2]));
    }

    private double innenRand(double th) {
        return innen * (1 + iw[0] * Math.sin(2 * th + ip[0]) + iw[1] * Math.sin(3 * th + ip[1]));
    }

    private double breite(double th) {
        return aussenRand(th) - innenRand(th);
    }

    private static double winkelAbstand(double a, double b) {
        double d = (a - b) % (Math.PI * 2);
        if (d < -Math.PI) d += Math.PI * 2;
        if (d > Math.PI) d -= Math.PI * 2;
        return Math.abs(d);
    }

    /** Die Säule bei (x, z), oder leer außerhalb der Insel. */
    public Optional<Spalte> spalte(int x, int z) {
        double dx = x + 0.5 - mx;
        double dz = z + 0.5 - mz;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > aussen * 1.2) return Optional.empty();
        double th = Math.atan2(dz, dx);
        double ro = aussenRand(th);
        if (d > ro) return Optional.empty();
        double ri = innenRand(th);
        int unten = unterseite(x, z, d, ro);
        if (d < ri) {
            // Lagune: zur Mitte hin tiefer, Grund aus Sand
            int tiefe = (int) Math.min(6, 1 + Math.round((ri - d) * 0.6));
            return Optional.of(new Spalte(unten, STRAND - tiefe, SAND, STRAND, Kreatur.Ort.MEER));
        }
        double u = (d - ri) / (ro - ri);
        double buckel = Math.pow(Math.sin(Math.PI * u), 0.9);
        double welle = 0.5 + 0.5 * Math.sin(3 * th + hp[0]) * Math.cos(2 * th + hp[1]);
        double huegel = 5.5 * Math.exp(-Math.pow(winkelAbstand(th, huegelWinkel), 2) / 0.12);
        double h = STRAND + buckel * (2.0 + 2.5 * welle) + huegel * buckel;
        // Quellteich und Landeplatz eben machen (weich auslaufend)
        double tdist = Math.hypot(x + 0.5 - teichX, z + 0.5 - teichZ);
        h = ebnen(h, tdist, teichR + 1.5, 2.5, teichH);
        double ldist = Math.hypot(x + 0.5 - landeX, z + 0.5 - landeZ);
        h = ebnen(h, ldist, 4.5, 3.0, landeH);
        int oben = (int) Math.round(h);
        if (tdist < teichR) {
            return Optional.of(new Spalte(unten, teichH - 2, TON, teichH, Kreatur.Ort.TEICH));
        }
        boolean strand = oben <= STRAND + 1 || d - ri < 2.5 || ro - d < 2.0;
        String decke = strand ? SAND : GRAS;
        if (!strand && pfad.contains(key(x, z))) decke = PFAD;
        return Optional.of(new Spalte(unten, oben, decke, Integer.MIN_VALUE, null));
    }

    private static double ebnen(double h, double dist, double flach, double auslauf, int ziel) {
        if (dist <= flach) return ziel;
        if (dist >= flach + auslauf) return h;
        double t = (dist - flach) / auslauf;
        t = t * t * (3 - 2 * t);
        return ziel * (1 - t) + h * t;
    }

    /** Unterseite: in der Mitte tief, zum Rand hin flach, etwas unregelmäßig. */
    private int unterseite(int x, int z, double d, double ro) {
        double t = Math.max(0, 1 - Math.pow(d / ro, 2));
        double tiefe = 4 + 27 * Math.pow(t, 0.8) + (Rauschen.wert(x / 6.0, z / 6.0, 77 + platz) - 0.5) * 5;
        return STRAND - (int) Math.round(Math.max(3, tiefe));
    }

    /** Woraus die Säule unter der Oberfläche besteht (y unter der Decke). */
    public String gestein(int x, int y, int z, Spalte s) {
        int unter = s.oben() - y;
        if (s.gewaesser() == Kreatur.Ort.MEER) {
            if (unter <= 2) return SAND;
            if (unter <= 4) return SANDSTEIN;
        } else if (s.gewaesser() == Kreatur.Ort.TEICH) {
            if (unter <= 2) return TON;
        } else if (unter <= 3) {
            return s.decke().equals(SAND) ? (unter <= 2 ? SAND : SANDSTEIN) : ERDE;
        }
        if (y <= s.unten() + 1) return TUFF;
        double n = Rauschen.hash01(x, y, z, 4711);
        if (n < 0.10) return ANDESIT;
        if (n < 0.16) return KALZIT;
        return STEIN;
    }

    /** Hängen unter dieser Säule Wurzeln? */
    public boolean wurzeln(int x, int z) {
        return Rauschen.hash01(x, 0, z, 991) < 0.07;
    }

    /**
     * Was auf der Säule wächst oder steht, von unten nach oben: Pflanzen und Korallen (aus dem Zufall
     * der Stelle) und alles Gebaute (Palmen, Ballon, Steg …), das sie überschreibt.
     */
    public List<Stueck> stuecke(int x, int z, Spalte s) {
        List<Stueck> gebaut = stuecke.get(key(x, z));
        List<Stueck> out = new ArrayList<>();
        if (gebaut == null) bewuchs(x, z, s, out);
        if (gebaut != null) out.addAll(gebaut);
        return out;
    }

    /** Nur das Gebaute (für Tests und Rand-Säulen außerhalb der Insel, z. B. Palmwedel). */
    public List<Stueck> gebaut(int x, int z) {
        return stuecke.getOrDefault(key(x, z), List.of());
    }

    private void bewuchs(int x, int z, Spalte s, List<Stueck> out) {
        double n = Rauschen.hash01(x, 1, z, 31 + platz);
        double n2 = Rauschen.hash01(x, 2, z, 37 + platz);
        if (s.gewaesser() == Kreatur.Ort.MEER) {
            int tiefe = s.wasser() - s.oben();
            int y = s.oben() + 1;
            double riff = Rauschen.wert(x / 4.0, z / 4.0, 501 + platz);
            if (tiefe >= 4 && riff > 0.62) {
                String art = KORALLEN[(int) (Rauschen.hash01(x / 3, 3, z / 3, platz) * KORALLEN.length)];
                out.add(new Stueck(y, "minecraft:" + art + "_coral_block"));
                if (riff > 0.72) {
                    out.add(new Stueck(y + 1, "minecraft:" + art + "_coral_block"));
                    y++;
                }
                if (n < 0.55) out.add(new Stueck(y + 1, "minecraft:" + art + (n < 0.3 ? "_coral" : "_coral_fan")));
            } else if (n < 0.04) {
                out.add(new Stueck(y, SEEGURKE));
            } else if (n < 0.10 && tiefe >= 3) {
                out.add(new Stueck(y, "minecraft:tall_seagrass[half=lower]"));
                out.add(new Stueck(y + 1, "minecraft:tall_seagrass[half=upper]"));
            } else if (n < 0.30 && tiefe >= 2) {
                out.add(new Stueck(y, SEEGRAS));
            }
            return;
        }
        if (s.gewaesser() == Kreatur.Ort.TEICH) {
            if (n < 0.16) out.add(new Stueck(s.wasser() + 1, SEEROSE));
            return;
        }
        int y = s.oben() + 1;
        boolean gras = s.decke().equals(GRAS);
        if (!gras && !s.decke().equals(SAND)) return;
        // Schilf wächst nur direkt neben dem Wasser des Quellteichs
        if (n < 0.6 && s.oben() == teichH && (imTeich(x + 1, z) || imTeich(x - 1, z) || imTeich(x, z + 1) || imTeich(x, z - 1))) {
            for (int i = 0; i < 2 + (int) (n2 * 2); i++) out.add(new Stueck(y + i, SCHILF));
            return;
        }
        if (!gras) return;
        if (Math.hypot(x + 0.5 - landeX, z + 0.5 - landeZ) < 5.5) {
            if (n < 0.25) out.add(new Stueck(y, "minecraft:short_grass"));
            return;
        }
        if (n < 0.035) {
            String b = HOHE_BLUMEN[(int) (n2 * HOHE_BLUMEN.length)];
            out.add(new Stueck(y, b + "[half=lower]"));
            out.add(new Stueck(y + 1, b + "[half=upper]"));
        } else if (n < 0.13) {
            out.add(new Stueck(y, BLUMEN[(int) (n2 * BLUMEN.length)]));
        } else if (n < 0.16) {
            out.add(new Stueck(y, BUESCHE[(int) (n2 * BUESCHE.length)]));
        } else if (n < 0.19) {
            out.add(new Stueck(y, "minecraft:large_fern[half=lower]"));
            out.add(new Stueck(y + 1, "minecraft:large_fern[half=upper]"));
        } else if (n < 0.24) {
            out.add(new Stueck(y, "minecraft:fern"));
        } else if (n < 0.50) {
            out.add(new Stueck(y, "minecraft:short_grass"));
        }
    }

    private boolean imTeich(int x, int z) {
        return Math.hypot(x + 0.5 - teichX, z + 0.5 - teichZ) < teichR;
    }

    // ---- Gebautes ------------------------------------------------------------------------------

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private void setze(int x, int y, int z, String block) {
        List<Stueck> l = stuecke.computeIfAbsent(key(x, z), k -> new ArrayList<>());
        l.removeIf(s -> s.y() == y);
        l.add(new Stueck(y, block));
    }

    private boolean belegt(int x, int z) {
        return stuecke.containsKey(key(x, z));
    }

    /** Steht in dieser Säule auf Höhe y oder y + 1 schon etwas Gebautes? */
    private boolean federFrei(int x, int y, int z) {
        return stuecke.getOrDefault(key(x, z), List.of()).stream().noneMatch(s -> s.y() == y || s.y() == y + 1);
    }

    /** Legt eine Feder auf trockenen Boden, wenn dort nichts Gebautes im Weg ist. */
    private void federHin(int x, int z) {
        if (!land(x, z)) return;
        int y = boden(x, z) + 1;
        if (federFrei(x, y, z)) federn.add(new Stelle(x, y, z));
    }

    /** Oberste feste Höhe einer Säule (ohne Gebautes), Integer.MIN_VALUE außerhalb. */
    public int boden(int x, int z) {
        return spalte(x, z).map(Spalte::oben).orElse(Integer.MIN_VALUE);
    }

    private boolean land(int x, int z) {
        return spalte(x, z).map(s -> !s.nass()).orElse(false);
    }

    /** Korb aus Bambus (5 × 5, Öffnung zur Lagune) und darüber die gestreifte Ballonhülle. */
    private void ballon() {
        int y = landeH;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = korbX + dx;
                int z = korbZ + dz;
                setze(x, y, z, KORBBODEN);
                boolean rand = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean tuer = (korbDx != 0 && dx == 2 * korbDx && dz == 0) || (korbDz != 0 && dz == 2 * korbDz && dx == 0);
                if (rand && !tuer) setze(x, y + 1, z, KORB);
            }
        }
        // Ketten an den Ecken hinauf zur Hülle
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-2, 2}) {
                for (int k = y + 2; k <= y + 6; k++) setze(korbX + dx, k, korbZ + dz, KETTE);
            }
        }
        // Ein Fass mit Proviant in einer Ecke, gegenüber der Öffnung
        int[] fass = fass();
        setze(korbX + fass[0], y + 1, korbZ + fass[1], FASS);
        // Hülle: hohle, gestreifte Kugel mit Öffnung unten
        double rh = 5.0;
        double rv = 5.6;
        int my = y + 12;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = -6; dy <= 6; dy++) {
                    double e = Math.pow(dx / rh, 2) + Math.pow(dy / rv, 2) + Math.pow(dz / rh, 2);
                    if (e > 1.0 || e < 0.62) continue;
                    if (dy < -rv * 0.72) continue;
                    double winkel = Math.atan2(dz, dx) + Math.PI;
                    String farbe = BALLON[(int) (winkel / (Math.PI * 2) * 12) % BALLON.length];
                    setze(korbX + dx, my + dy, korbZ + dz, farbe);
                }
            }
        }
    }

    /** Ein Steg aus Fichtenholz vom Ufer in die Lagune; liefert den Anfang am Ufer. */
    private int[] steg(double winkel) {
        double sd = innenRand(winkel) + 1.5;
        int sx = (int) Math.floor(mx + Math.cos(winkel) * sd);
        int sz = (int) Math.floor(mz + Math.sin(winkel) * sd);
        double zx = mx - sx;
        double zz = mz - sz;
        int ddx;
        int ddz;
        if (Math.abs(zx) >= Math.abs(zz)) {
            ddx = zx >= 0 ? 1 : -1;
            ddz = 0;
        } else {
            ddx = 0;
            ddz = zz >= 0 ? 1 : -1;
        }
        int px = -ddz;
        int pz = ddx;
        int nass = 0;
        int ende = 0;
        for (int k = 0; k < 12 && nass < 6; k++) {
            int cx = sx + ddx * k;
            int cz = sz + ddz * k;
            Optional<Spalte> s = spalte(cx, cz);
            if (s.isEmpty()) break;
            if (s.get().nass()) nass++;
            ende = k;
            for (int q = -1; q <= 1; q++) {
                int x = cx + px * q;
                int z = cz + pz * q;
                Optional<Spalte> sq = spalte(x, z);
                if (sq.isEmpty()) continue;
                if (sq.get().gewaesser() == Kreatur.Ort.TEICH) continue;
                if (!sq.get().nass() && sq.get().oben() > STRAND) continue;
                setze(x, STRAND + 1, z, PLANKE);
                steg.add(key(x, z));
                if (sq.get().nass() && q != 0 && k % 3 == 2) {
                    for (int y = sq.get().oben() + 1; y <= STRAND; y++) setze(x, y, z, PFOSTEN);
                }
            }
        }
        // Laternen am Ende des Stegs
        for (int q : new int[]{-1, 1}) {
            int x = sx + ddx * ende + px * q;
            int z = sz + ddz * ende + pz * q;
            setze(x, STRAND + 1, z, ZAUN);
            setze(x, STRAND + 2, z, LATERNE);
        }
        federn.add(new Stelle(sx + ddx * Math.max(0, ende - 1), STRAND + 1, sz + ddz * Math.max(0, ende - 1)));
        return new int[]{sx, sz};
    }

    /** Ein Trampelpfad vom Korb zum Steg. */
    private void weg(int x0, int z0, int x1, int z1) {
        int dx = Math.abs(x1 - x0);
        int dz = -Math.abs(z1 - z0);
        int sx = x0 < x1 ? 1 : -1;
        int sz = z0 < z1 ? 1 : -1;
        int err = dx + dz;
        int x = x0;
        int z = z0;
        for (int i = 0; i < 200; i++) {
            pfad.add(key(x, z));
            pfad.add(key(x + (dx > -dz ? 0 : 1), z + (dx > -dz ? 1 : 0)));
            if (x == x1 && z == z1) break;
            int e2 = 2 * err;
            if (e2 >= dz) {
                err += dz;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                z += sz;
            }
        }
    }

    /** Laternen rund um den Korb und am Quellteich: Abends kommen dort Falter. */
    private void laternen() {
        for (int dx : new int[]{-3, 3}) {
            for (int dz : new int[]{-3, 3}) {
                int x = korbX + dx;
                int z = korbZ + dz;
                if (!land(x, z)) continue;
                int b = boden(x, z);
                setze(x, b + 1, z, ZAUN);
                setze(x, b + 2, z, LATERNE);
            }
        }
        double w = Math.atan2(teichZ - mz, teichX - mx);
        int x = (int) Math.floor(teichX + Math.cos(w) * (teichR + 1.6));
        int z = (int) Math.floor(teichZ + Math.sin(w) * (teichR + 1.6));
        if (land(x, z)) {
            int b = boden(x, z);
            setze(x, b + 1, z, ZAUN);
            setze(x, b + 2, z, ZAUN);
            setze(x, b + 3, z, LATERNE);
        }
    }

    /** Auf dem Hügel: ein Baum mit hellen Blüten, von überall zu sehen. */
    private void bluetenbaum() {
        int x = huegelX;
        int z = huegelZ;
        if (!land(x, z)) return;
        int b = boden(x, z);
        for (int y = b + 1; y <= b + 5; y++) setze(x, y, z, KIRSCHSTAMM);
        int my = b + 6;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double e = Math.pow(dx / 3.2, 2) + Math.pow(dy / 2.2, 2) + Math.pow(dz / 3.2, 2);
                    if (e > 1.0) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    if (Rauschen.hash01(x + dx, my + dy, z + dz, 13) < 0.08 && e > 0.6) continue;
                    setze(x + dx, my + dy, z + dz, KIRSCHBLATT);
                }
            }
        }
        // eine Feder liegt im Schatten des Baums (falls dort Platz ist)
        federHin(x + 2, z);
    }

    /** Palmen auf dem Ring, schräg gewachsen, mit Kokosnüssen unter der Krone. */
    private void palmen(SplittableRandom r) {
        int ziel = 9 + r.nextInt(5);
        List<int[]> gepflanzt = new ArrayList<>();
        for (int versuch = 0; versuch < 400 && gepflanzt.size() < ziel; versuch++) {
            double th = r.nextDouble() * Math.PI * 2;
            double u = 0.1 + r.nextDouble() * 0.8;
            double d = innenRand(th) + breite(th) * u;
            int x = (int) Math.floor(mx + Math.cos(th) * d);
            int z = (int) Math.floor(mz + Math.sin(th) * d);
            if (!land(x, z) || belegt(x, z) || pfad.contains(key(x, z))) continue;
            if (Math.hypot(x - landeX, z - landeZ) < 9) continue;
            if (Math.hypot(x - teichX, z - teichZ) < teichR + 3) continue;
            if (Math.hypot(x - huegelX, z - huegelZ) < 6) continue;
            boolean zuNah = false;
            for (int[] p : gepflanzt) {
                if (Math.hypot(p[0] - x, p[1] - z) < 5) zuNah = true;
            }
            if (zuNah) continue;
            gepflanzt.add(new int[]{x, z});
            palme(x, boden(x, z) + 1, z, r);
        }
    }

    private void palme(int x, int y0, int z, SplittableRandom r) {
        int hoehe = 5 + r.nextInt(4);
        double neigung = 1.2 + r.nextDouble() * 1.3;
        double richtung = r.nextDouble() * Math.PI * 2;
        double lx = Math.cos(richtung);
        double lz = Math.sin(richtung);
        int ox = 0;
        int oz = 0;
        for (int i = 0; i < hoehe; i++) {
            double t = (double) i / hoehe;
            int nx = (int) Math.round(lx * neigung * t * t);
            int nz = (int) Math.round(lz * neigung * t * t);
            if (i > 0 && (nx != ox || nz != oz)) setze(x + nx, y0 + i - 1, z + nz, STAMM);
            ox = nx;
            oz = nz;
            setze(x + ox, y0 + i, z + oz, STAMM);
        }
        int tx = x + ox;
        int ty = y0 + hoehe - 1;
        int tz = z + oz;
        setze(tx, ty + 1, tz, PALMBLATT);
        setze(tx, ty + 2, tz, PALMBLATT);
        int[][] gerade = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[][] schraeg = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] g : gerade) {
            setze(tx + g[0], ty + 1, tz + g[1], PALMBLATT);
            setze(tx + 2 * g[0], ty + 1, tz + 2 * g[1], PALMBLATT);
            setze(tx + 3 * g[0], ty, tz + 3 * g[1], PALMBLATT);
            setze(tx + 4 * g[0], ty - 1, tz + 4 * g[1], PALMBLATT);
        }
        for (int[] g : schraeg) {
            setze(tx + g[0], ty + 1, tz + g[1], PALMBLATT);
            setze(tx + 2 * g[0], ty, tz + 2 * g[1], PALMBLATT);
        }
        // Kokosnüsse: hängen am obersten Stamm, die Seite zeigt zum Stamm
        String[][] seiten = {{"1", "0", "west"}, {"-1", "0", "east"}, {"0", "1", "north"}, {"0", "-1", "south"}};
        int nuesse = 1 + r.nextInt(3);
        for (int i = 0; i < nuesse; i++) {
            String[] s = seiten[(i + r.nextInt(4)) % 4];
            setze(tx + Integer.parseInt(s[0]), ty, tz + Integer.parseInt(s[1]), "minecraft:cocoa[age=2,facing=" + s[2] + "]");
        }
        // eine Feder am Fuß des Stamms, auf der Seite, von der er sich wegneigt
        federHin(x + (lx >= 0 ? -1 : 1), z);
    }

    /** Zwei Bambushaine am Hang. */
    private void bambus(SplittableRandom r) {
        for (int hain = 0; hain < 2; hain++) {
            double th = huegelWinkel + (hain == 0 ? 0.55 : -0.55);
            double d = innenRand(th) + breite(th) * (0.4 + r.nextDouble() * 0.2);
            int cx = (int) Math.floor(mx + Math.cos(th) * d);
            int cz = (int) Math.floor(mz + Math.sin(th) * d);
            for (int i = 0; i < 6; i++) {
                int x = cx + r.nextInt(5) - 2;
                int z = cz + r.nextInt(5) - 2;
                if (!land(x, z) || belegt(x, z) || pfad.contains(key(x, z))) continue;
                if (Math.hypot(x - landeX, z - landeZ) < 7) continue;
                int b = boden(x, z);
                int hoehe = 4 + r.nextInt(4);
                for (int k = 1; k <= hoehe; k++) {
                    String blatt = k >= hoehe - 1 ? "large" : k == hoehe - 2 ? "small" : "none";
                    setze(x, b + k, z, "minecraft:bamboo[age=0,leaves=" + blatt + ",stage=0]");
                }
            }
        }
    }

    /** Stellen für Gretas Federn: freies Land, gut verteilt, dazu Steg, Hügel und Palmen. */
    private void federstellen(SplittableRandom r) {
        for (int versuch = 0; versuch < 600 && federn.size() < 28; versuch++) {
            double th = r.nextDouble() * Math.PI * 2;
            double u = 0.08 + r.nextDouble() * 0.84;
            double d = innenRand(th) + breite(th) * u;
            int x = (int) Math.floor(mx + Math.cos(th) * d);
            int z = (int) Math.floor(mz + Math.sin(th) * d);
            if (!land(x, z) || belegt(x, z)) continue;
            if (Math.hypot(x - landeX, z - landeZ) < 7) continue;
            boolean zuNah = false;
            for (Stelle f : federn) {
                if (Math.hypot(f.x() - x, f.z() - z) < 4) zuNah = true;
            }
            if (!zuNah) federn.add(new Stelle(x, boden(x, z) + 1, z));
        }
    }

    // ---- Plätze ---------------------------------------------------------------------------------

    /** Ankunft im Korb: die Mitte und die drei Ecken ohne Fass, Blick zur Öffnung. */
    public Platz ankunft(int i) {
        int[] e = korbPlaetze().get(Math.floorMod(i, 4));
        return new Platz(korbX + e[0] + 0.5, landeH + 1, korbZ + e[1] + 0.5, blick(korbDx, korbDz));
    }

    private List<int[]> korbPlaetze() {
        int[] fass = fass();
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{0, 0});
        for (int[] e : new int[][]{{-1, -1}, {1, 1}, {1, -1}, {-1, 1}}) {
            if (e[0] != fass[0] || e[1] != fass[1]) out.add(e);
        }
        return out;
    }

    /** Wo im Korb das Proviantfass steht (relativ zur Mitte): die Ecke links hinten. */
    private int[] fass() {
        return new int[]{-korbDx - korbDz, -korbDz + korbDx};
    }

    /** Greta wartet vor der Öffnung des Korbs, etwas zur Seite, und schaut zum Korb. */
    public Platz greta() {
        int x = korbX + korbDx * 3 + korbDz;
        int z = korbZ + korbDz * 3 - korbDx;
        return new Platz(x + 0.5, boden(x, z) + 1, z + 0.5, blick(korbX - x, korbZ - z));
    }

    /** Die Mitte des Korbs (Boden). */
    public Stelle korb() {
        return new Stelle(korbX, landeH, korbZ);
    }

    private static float blick(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Mögliche Stellen für Gretas Federn (Füße auf y). */
    public List<Stelle> federStellen() {
        return Collections.unmodifiableList(federn);
    }

    /** Lagune oder Quellteich an dieser Stelle? */
    public Optional<Kreatur.Ort> gewaesser(int x, int z) {
        return spalte(x, z).map(Spalte::gewaesser);
    }

    /** Für Tests: Säulen mit Steg. */
    boolean steg(int x, int z) {
        return steg.contains(key(x, z));
    }

    /** Für Tests: Lage von Quellteich und Landeplatz. */
    double[] teich() {
        return new double[]{teichX, teichZ, teichR, teichH};
    }

    /** Wie dick das Wolkenmeer an dieser Stelle ist (0 = Lücke). */
    public static int wolke(int x, int z) {
        double n = 0.65 * Rauschen.wert(x / 22.0, z / 22.0, 4242) + 0.35 * Rauschen.wert(x / 9.0, z / 9.0, 4243);
        if (n < 0.47) return 0;
        return (int) Math.min(4, 1 + (n - 0.47) * 14);
    }
}
