package dev.pfotenhain.obst;

import dev.pfotenhain.sprache.T;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Wie ein Obstbaum aussieht: vom Setzling über Bäumchen und jungen Baum bis zum Obstbaum, der Früchte
 * trägt. Jede Sorte hat ihre eigene Krone (der Apfel rund und breit, die Birne hoch, die Pflaume klein
 * und dunkel, die Aprikose flach, die Quitte niedrig und knorrig), und jeder einzelne Baum franst nach
 * seinem Platz ein wenig anders aus. Wie beim Gründungsbaum ersetzt eine neue Stufe die alte.
 *
 * <p>Alle Angaben relativ zum Fuß des Stamms: y = 0 ist der erste Block über dem Boden.</p>
 */
public final class Obstplan {

    /** Setzling, Bäumchen, junger Baum, Obstbaum. */
    public static final int STUFEN = 4;
    /** Ab dieser Stufe trägt der Baum Früchte. */
    public static final int OBSTBAUM = 3;
    /** Ab so vielen Tagen nach dem Pflanzen hat der Baum die Stufe (Index). */
    static final int[] TAGE = {0, 1, 3, 5};
    /** So viele Früchte hängen an einem Obstbaum. */
    public static final int FRUECHTE = 3;
    /** Nach so vielen Tagen ist eine gepflückte Frucht nachgewachsen. */
    public static final int NACHWACHSEN = 2;
    /** So weit reicht die Krone höchstens: waagrecht vom Stamm und nach oben. */
    public static final int RADIUS = 2;
    public static final int HOEHE = 8;

    static final String SETZLING = "minecraft:oak_sapling[stage=0]";

    private static final String[] NAMEN = {T.k("ein Setzling"), T.k("ein Bäumchen"), T.k("ein junger Baum"),
            T.k("ein Obstbaum")};

    /** Ein Block relativ zum Fuß. */
    public record Pos(int x, int y, int z) {
    }

    /** Wo eine Frucht hängt (Mitte, relativ zur unteren Nordwest-Ecke des Fußblocks). */
    public record Platz(double x, double y, double z) {
    }

    private Obstplan() {
    }

    /** Die Stufe eines Baums, der am Tag {@code gepflanzt} gesetzt wurde. */
    public static int stufe(LocalDate gepflanzt, LocalDate heute) {
        long tage = ChronoUnit.DAYS.between(gepflanzt, heute);
        int s = 0;
        for (int i = 0; i < STUFEN; i++) {
            if (tage >= TAGE[i]) s = i;
        }
        return s;
    }

    /** Wie viele Tage es noch dauert, bis der Baum Früchte trägt (0 = er trägt schon). */
    public static int tageBisObst(LocalDate gepflanzt, LocalDate heute) {
        return (int) Math.max(0, TAGE[OBSTBAUM] - ChronoUnit.DAYS.between(gepflanzt, heute));
    }

    /** Name der Stufe mit Artikel („ein junger Baum“). */
    public static String name(int stufe) {
        return T.t(NAMEN[Math.max(0, Math.min(STUFEN - 1, stufe))]);
    }

    static String stamm(Sorte s) {
        return "minecraft:" + s.holz() + "_log[axis=y]";
    }

    static String laub(Sorte s) {
        return "minecraft:" + s.holz() + "_leaves[persistent=true]";
    }

    /**
     * Die Krone einer Sorte: Stammhöhe (oberster Stammblock) und je Schicht der Halbmesser, von y = 2
     * an aufwärts. Ein Halbmesser r nimmt alle Blöcke mit dx² + dz² ≤ r².
     */
    private record Krone(int stamm, double... schichten) {
    }

    private static Krone krone(Sorte s, int stufe) {
        return switch (stufe) {
            case 1 -> new Krone(1, 1.0, 0.5);
            case 2 -> new Krone(2, 1.5, 1.5, 1.0);
            default -> switch (s) {
                case APFEL -> new Krone(3, 2.3, 2.3, 1.5, 1.0);
                case BIRNE -> new Krone(4, 1.5, 2.3, 2.3, 1.5, 1.0, 0.5);
                case PFLAUME -> new Krone(2, 1.5, 2.3, 1.5, 0.5);
                case APRIKOSE -> new Krone(3, 1.2, 2.9, 2.3, 1.0);
                case QUITTE -> new Krone(2, 2.3, 2.3, 1.5);
            };
        };
    }

    /**
     * Alle Blöcke eines Baums dieser Sorte und Stufe; {@code variante} (aus dem Platz des Baums) lässt
     * am Rand der Krone hier und da ein Blatt weg. Gleiche Werte ergeben immer denselben Baum.
     */
    public static Map<Pos, String> bloecke(Sorte s, int stufe, long variante) {
        Map<Pos, String> b = new LinkedHashMap<>();
        int st = Math.max(0, Math.min(STUFEN - 1, stufe));
        if (st == 0) {
            b.put(new Pos(0, 0, 0), SETZLING);
            return Collections.unmodifiableMap(b);
        }
        Krone k = krone(s, st);
        String stamm = stamm(s);
        String laub = laub(s);
        for (int y = 0; y <= k.stamm(); y++) b.put(new Pos(0, y, 0), stamm);
        SplittableRandom r = new SplittableRandom(variante * 0x9E3779B97F4A7C15L + st * 0xBF58476D1CE4E5B9L + s.ordinal());
        for (int i = 0; i < k.schichten().length; i++) {
            int y = 2 + i;
            double rad = k.schichten()[i];
            int ir = (int) Math.floor(rad);
            for (int dz = -ir; dz <= ir; dz++) {
                for (int dx = -ir; dx <= ir; dx++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > rad * rad || Math.abs(dx) > RADIUS || Math.abs(dz) > RADIUS) continue;
                    Pos p = new Pos(dx, y, dz);
                    if (b.containsKey(p)) continue;
                    // nur ausgewachsene Kronen fransen aus, und nur ganz außen
                    boolean rand = st == OBSTBAUM && rad >= 2 && d2 >= (rad - 1) * (rad - 1) && d2 >= 4;
                    if (rand && r.nextDouble() < 0.22) continue;
                    b.put(p, laub);
                }
            }
        }
        // die Quitte wächst knorrig: ein kurzer Ast zur Seite, dort, wo die Krone ansetzt
        if (s == Sorte.QUITTE && st == OBSTBAUM) {
            int[][] seiten = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            int[] d = seiten[r.nextInt(seiten.length)];
            b.put(new Pos(d[0], 2, d[1]), "minecraft:oak_log[axis=" + (d[0] != 0 ? "x" : "z") + "]");
        }
        return Collections.unmodifiableMap(b);
    }

    /**
     * Wo die Früchte eines Obstbaums hängen: unter Blättern, die frei über dem Boden schweben, nicht am
     * Stamm und gut verteilt. Immer {@link #FRUECHTE} Plätze (bei sehr dünnen Kronen auch neben dem Stamm).
     */
    public static List<Platz> fruchtplaetze(Sorte s, long variante) {
        Map<Pos, String> b = bloecke(s, OBSTBAUM, variante);
        String laub = laub(s);
        List<Pos> frei = new ArrayList<>();
        for (Map.Entry<Pos, String> e : b.entrySet()) {
            Pos p = e.getKey();
            if (!e.getValue().equals(laub) || p.y() < 2 || (p.x() == 0 && p.z() == 0)) continue;
            if (b.containsKey(new Pos(p.x(), p.y() - 1, p.z()))) continue;
            frei.add(p);
        }
        // tief hängende zuerst (die erreicht man), dann gemischt nach dem Platz des Baums
        SplittableRandom r = new SplittableRandom(variante * 0x632BE59BD9B4E019L + 7);
        Collections.shuffle(frei, new java.util.Random(r.nextLong()));
        frei.sort((a, c) -> Integer.compare(a.y(), c.y()));
        List<Pos> wahl = new ArrayList<>();
        for (double abstand : new double[]{2.0, 1.4, 1.0, 0.0}) {
            for (Pos p : frei) {
                if (wahl.size() >= FRUECHTE) break;
                if (wahl.contains(p)) continue;
                boolean weit = true;
                for (Pos q : wahl) {
                    if (Math.hypot(p.x() - q.x(), p.z() - q.z()) < abstand) weit = false;
                }
                if (weit) wahl.add(p);
            }
        }
        List<Platz> out = new ArrayList<>();
        for (Pos p : wahl) out.add(new Platz(p.x() + 0.5, p.y() - 0.3, p.z() + 0.5));
        return List.copyOf(out);
    }

    /** Die Variante eines Baums aus seinem Platz in der Welt. */
    public static long variante(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        return h * 0xD6E8FEB86659FD93L;
    }
}
