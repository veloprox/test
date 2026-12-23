package dev.pfotenhain.stadt;

import dev.pfotenhain.stadt.StadtLayout.Feld;
import dev.pfotenhain.stadt.StadtLayout.Punkt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.random.RandomGenerator;

/**
 * Wege durch eine Stadt für spazierende Bewohner: A*-Suche auf dem Stadtplan in acht Richtungen,
 * höchstens eine Stufe Höhenunterschied pro Schritt, danach geglättet, damit niemand im Zickzack
 * läuft. Rein rechnerisch; was Spieler gebaut haben, kommt als {@link Hindernis} dazu.
 */
public final class Wege {

    /** Zusätzlich gesperrte Felder, z. B. ein Zaun, den der Spieler gebaut hat. */
    @FunctionalInterface
    public interface Hindernis {
        Hindernis KEINS = (x, z) -> false;

        boolean da(int x, int z);
    }

    /** Lieblingsorte für Spaziergänge. */
    public enum Ort {
        PLATZ, UFER, STRAND, WIESE, BAHNSTEIG
    }

    private static final int R = StadtLayout.R;
    private static final int S = 2 * R;
    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    private static final float WURZEL2 = (float) Math.sqrt(2);
    /** So viele Felder untersucht eine Suche höchstens. */
    private static final int BUDGET = 60_000;
    /** So weit schaut das Glätten voraus (Felder). */
    private static final int VORAUS = 24;

    private final StadtLayout l;
    private final int[] gebiet = new int[S * S];
    private final Map<Ort, List<Punkt>> orte = new EnumMap<>(Ort.class);

    public Wege(StadtLayout l) {
        this.l = l;
        gebieteFaerben();
    }

    public StadtLayout layout() {
        return l;
    }

    /** Darf man von Feld a auf das Nachbarfeld b gehen (ohne Hindernisse)? */
    public boolean schritt(int ax, int az, int bx, int bz) {
        return l.begehbar(bx, bz) && Math.abs(l.gehY(ax, az) - l.gehY(bx, bz)) <= 1.0;
    }

    /** Zusammenhängendes Gebiet eines Felds (0 = nicht begehbar). Gleiche Zahl = man kommt hin. */
    public int gebiet(int x, int z) {
        return StadtLayout.imBereich(x, z) ? gebiet[idx(x, z)] : 0;
    }

    public boolean erreichbar(Punkt a, Punkt b) {
        int g = gebiet(a.x(), a.z());
        return g != 0 && g == gebiet(b.x(), b.z());
    }

    /** Das nächste begehbare Feld (Suche in Ringen bis {@code radius}), sonst null. */
    public Punkt naechstesFeld(Punkt p, Hindernis h, int radius) {
        for (int r = 0; r <= radius; r++) {
            Punkt bester = null;
            double abstand = Double.MAX_VALUE;
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = p.x() + dx;
                    int z = p.z() + dz;
                    if (!l.begehbar(x, z) || h.da(x, z)) continue;
                    double d = Math.hypot(dx, dz);
                    if (d < abstand) {
                        abstand = d;
                        bester = new Punkt(x, z);
                    }
                }
            }
            if (bester != null) return bester;
        }
        return null;
    }

    /**
     * Ein Ziel, an dem man niemandem auf den Füßen steht: das nächste Feld zu {@code p}, auf dem und direkt neben
     * dem keiner aus {@code besetzt} ist. Ist rundherum alles voll (oder {@code p} schon frei), bleibt es bei {@code p}.
     */
    public Punkt mitAbstand(Punkt p, Collection<Punkt> besetzt, Hindernis h) {
        Punkt feld = naechstesFeld(p, h, 6);
        if (feld == null || besetzt.stream().noneMatch(b -> daneben(b, feld.x(), feld.z()))) return p;
        int g = gebiet(feld.x(), feld.z());
        Punkt frei = naechstesFeld(feld, (x, z) -> h.da(x, z) || gebiet(x, z) != g
                || besetzt.stream().anyMatch(b -> daneben(b, x, z)), 6);
        return frei == null ? p : frei;
    }

    /** Dasselbe Feld oder eines der acht drumherum. */
    private static boolean daneben(Punkt b, int x, int z) {
        return Math.max(Math.abs(b.x() - x), Math.abs(b.z() - z)) <= 1;
    }

    /**
     * Sucht einen Weg und glättet ihn. Die Liste beginnt beim Startfeld und endet am Ziel; leer,
     * wenn es keinen Weg gibt (oder die Suche zu lange dauern würde).
     */
    public List<Punkt> suchen(Punkt von, Punkt nach, Hindernis h) {
        Punkt start = naechstesFeld(von, h, 3);
        Punkt ziel = naechstesFeld(nach, h, 6);
        if (start == null || ziel == null || !erreichbar(start, ziel)) return List.of();
        if (start.equals(ziel)) return List.of(start);
        int si = idx(start.x(), start.z());
        int zi = idx(ziel.x(), ziel.z());
        float[] g = new float[S * S];
        Arrays.fill(g, Float.POSITIVE_INFINITY);
        int[] herkunft = new int[S * S];
        Arrays.fill(herkunft, -1);
        BitSet fertig = new BitSet(S * S);
        PriorityQueue<Long> offen = new PriorityQueue<>();
        g[si] = 0;
        offen.add(schluessel(schaetzung(start.x(), start.z(), ziel), si));
        int untersucht = 0;
        while (!offen.isEmpty()) {
            int i = (int) (offen.poll() & 0xFFFFFFFFL);
            if (fertig.get(i)) continue;
            if (i == zi) return glaetten(pfad(herkunft, zi), h);
            fertig.set(i);
            if (++untersucht > BUDGET) return List.of();
            int x = i % S - R;
            int z = i / S - R;
            for (int k = 0; k < 8; k++) {
                int nx = x + DX[k];
                int nz = z + DZ[k];
                if (!frei(x, z, nx, nz, h)) continue;
                if (k >= 4 && (!frei(x, z, nx, z, h) || !frei(x, z, x, nz, h))) continue;
                int ni = idx(nx, nz);
                if (fertig.get(ni)) continue;
                float neu = g[i] + (k >= 4 ? WURZEL2 : 1f);
                if (neu < g[ni]) {
                    g[ni] = neu;
                    herkunft[ni] = i;
                    offen.add(schluessel(neu + schaetzung(nx, nz, ziel), ni));
                }
            }
        }
        return List.of();
    }

    /** Ein zufälliges Feld eines Lieblingsorts, das man von {@code von} aus erreicht. */
    public Optional<Punkt> zufallsOrt(Ort ort, Punkt von, RandomGenerator r) {
        List<Punkt> liste = orte.computeIfAbsent(ort, this::sammeln);
        int g = gebiet(von.x(), von.z());
        for (int versuch = 0; versuch < 24 && !liste.isEmpty(); versuch++) {
            Punkt p = liste.get(r.nextInt(liste.size()));
            if (g == 0 || gebiet(p.x(), p.z()) == g) return Optional.of(p);
        }
        return Optional.empty();
    }

    /** Alle Felder eines Lieblingsorts (für Tests und Karten). */
    public List<Punkt> orte(Ort ort) {
        return Collections.unmodifiableList(orte.computeIfAbsent(ort, this::sammeln));
    }

    // ---- Innereien ----------------------------------------------------------------------------------

    private boolean frei(int ax, int az, int bx, int bz, Hindernis h) {
        return schritt(ax, az, bx, bz) && !h.da(bx, bz);
    }

    private List<Punkt> sammeln(Ort ort) {
        List<Punkt> liste = new ArrayList<>();
        Punkt platz = l.platz();
        for (int z = -R; z < R; z++) {
            for (int x = -R; x < R; x++) {
                if (!l.begehbar(x, z)) continue;
                Feld f = l.feld(x, z);
                boolean passt = switch (ort) {
                    case PLATZ -> f == Feld.PLATZ && platz.abstand(x, z) >= 3 && platz.abstand(x, z) <= 8;
                    case UFER -> f == Feld.GRAS && amWasser(x, z);
                    case STRAND -> f == Feld.SAND;
                    case WIESE -> f == Feld.GRAS && l.grundstueckBei(x, z) < 0;
                    case BAHNSTEIG -> f == Feld.BAHNSTEIG;
                };
                if (passt) liste.add(new Punkt(x, z));
            }
        }
        return liste;
    }

    private boolean amWasser(int x, int z) {
        for (int k = 0; k < 4; k++) {
            int nx = x + DX[k];
            int nz = z + DZ[k];
            if (!StadtLayout.imBereich(nx, nz)) continue;
            Feld f = l.feld(nx, nz);
            if ((f == Feld.FLUSS || f == Feld.TEICH) && !l.begehbar(nx, nz)) return true;
        }
        return false;
    }

    private void gebieteFaerben() {
        int farbe = 0;
        ArrayDeque<Integer> schlange = new ArrayDeque<>();
        for (int z = -R; z < R; z++) {
            for (int x = -R; x < R; x++) {
                int i = idx(x, z);
                if (gebiet[i] != 0 || !l.begehbar(x, z)) continue;
                farbe++;
                gebiet[i] = farbe;
                schlange.add(i);
                while (!schlange.isEmpty()) {
                    int c = schlange.poll();
                    int cx = c % S - R;
                    int cz = c / S - R;
                    for (int k = 0; k < 4; k++) {
                        int nx = cx + DX[k];
                        int nz = cz + DZ[k];
                        if (!StadtLayout.imBereich(nx, nz)) continue;
                        int ni = idx(nx, nz);
                        if (gebiet[ni] == 0 && schritt(cx, cz, nx, nz)) {
                            gebiet[ni] = farbe;
                            schlange.add(ni);
                        }
                    }
                }
            }
        }
    }

    private static List<Punkt> pfad(int[] herkunft, int ziel) {
        List<Punkt> pfad = new ArrayList<>();
        for (int i = ziel; i >= 0; i = herkunft[i]) pfad.add(new Punkt(i % S - R, i / S - R));
        Collections.reverse(pfad);
        return pfad;
    }

    /** Lässt Zwischenpunkte weg, solange man geradeaus hinkommt. */
    private List<Punkt> glaetten(List<Punkt> pfad, Hindernis h) {
        if (pfad.size() <= 2) return pfad;
        List<Punkt> aus = new ArrayList<>();
        aus.add(pfad.getFirst());
        int i = 0;
        while (i < pfad.size() - 1) {
            int j = Math.min(pfad.size() - 1, i + VORAUS);
            while (j > i + 1 && !sicht(pfad.get(i), pfad.get(j), h)) j--;
            aus.add(pfad.get(j));
            i = j;
        }
        return aus;
    }

    /** Kommt man auf gerader Linie (mit Schulterbreite) von a nach b? */
    public boolean sicht(Punkt a, Punkt b, Hindernis h) {
        double ax = a.x() + 0.5;
        double az = a.z() + 0.5;
        double dx = b.x() - a.x();
        double dz = b.z() - a.z();
        double laenge = Math.hypot(dx, dz);
        if (laenge == 0) return true;
        double qx = -dz / laenge * 0.35;
        double qz = dx / laenge * 0.35;
        int schritte = (int) Math.ceil(laenge / 0.25);
        for (int seite = -1; seite <= 1; seite++) {
            int vx = a.x();
            int vz = a.z();
            for (int s = 1; s <= schritte; s++) {
                double t = s / (double) schritte;
                int x = (int) Math.floor(ax + dx * t + qx * seite);
                int z = (int) Math.floor(az + dz * t + qz * seite);
                if (x == vx && z == vz) continue;
                if (Math.abs(x - vx) > 1 || Math.abs(z - vz) > 1 || !frei(vx, vz, x, z, h)) return false;
                if (x != vx && z != vz && (!frei(vx, vz, x, vz, h) || !frei(vx, vz, vx, z, h))) return false;
                vx = x;
                vz = z;
            }
        }
        return true;
    }

    private static float schaetzung(int x, int z, Punkt ziel) {
        int dx = Math.abs(x - ziel.x());
        int dz = Math.abs(z - ziel.z());
        return Math.max(dx, dz) + (WURZEL2 - 1) * Math.min(dx, dz);
    }

    private static long schluessel(float f, int i) {
        return ((long) Float.floatToIntBits(f) << 32) | (i & 0xFFFFFFFFL);
    }

    private static int idx(int x, int z) {
        return (z + R) * S + (x + R);
    }
}
