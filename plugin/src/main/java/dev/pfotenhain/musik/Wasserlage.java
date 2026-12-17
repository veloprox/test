package dev.pfotenhain.musik;

/**
 * Wo ist Wasser in der Nähe? Ohne Server-Zugriff (testbar): Eine {@link Probe} sagt je Spalte, ob
 * ihre Oberfläche Wasser ist. Gemessen wird ein Raster um die Person, nah (±16 Blöcke) alle zwei
 * Blöcke, weiter draußen (±32) alle vier. Meer und Fluss schalten mit Abstand ein und aus
 * (Hysterese), damit am Ufer nichts flackert.
 */
public final class Wasserlage {

    /** Die Wasseroberfläche einer Spalte: Höhe des obersten Wasserblocks, oder null (trocken, nicht geladen). */
    public interface Probe {
        Integer wasser(int x, int z);
    }

    /**
     * @param anteilNah  Anteil nasser Spalten bis 16 Blöcke
     * @param anteilWeit Anteil nasser Spalten bis 32 Blöcke
     * @param naechste   Mitte der nächsten nassen Spalte, auf der Wasseroberfläche (x, y, z), oder null
     * @param abstand    waagerechter Abstand dorthin
     * @param richtung   Richtung zum Wasser (x, z, Länge 1; nahe Stellen zählen mehr), oder null
     */
    public record Messung(double anteilNah, double anteilWeit, double[] naechste, double abstand, double[] richtung) {
        public boolean trocken() {
            return naechste == null;
        }
    }

    public static final int NAH = 16;
    public static final int WEIT = 32;
    /** Nur Wasser auf ähnlicher Höhe zählt: von 24 Blöcken darunter (Klippe) bis 8 darüber. */
    static final int TIEFER = 24;
    static final int HOEHER = 8;

    public static final double MEER_EIN = 0.35;
    public static final double MEER_AUS = 0.25;
    public static final double FLUSS_EIN = 0.04;
    public static final double FLUSS_AUS = 0.02;

    private Wasserlage() {
    }

    public static Messung messen(double px, double py, double pz, Probe probe) {
        int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
        int nahN = 0, nahNass = 0, weitN = 0, weitNass = 0;
        double best = Double.MAX_VALUE;
        double[] naechste = null;
        double rx = 0, rz = 0;
        for (int dx = -WEIT; dx <= WEIT; dx += 2) {
            for (int dz = -WEIT; dz <= WEIT; dz += 2) {
                boolean nah = Math.abs(dx) <= NAH && Math.abs(dz) <= NAH;
                boolean weit = dx % 4 == 0 && dz % 4 == 0;
                if (!nah && !weit) continue;
                Integer y = probe.wasser(bx + dx, bz + dz);
                if (y != null && (y < py - TIEFER || y > py + HOEHER)) y = null;
                if (nah) nahN++;
                if (weit) weitN++;
                if (y == null) continue;
                if (nah) nahNass++;
                if (weit) weitNass++;
                double cx = bx + dx + 0.5, cz = bz + dz + 0.5;
                double ox = cx - px, oz = cz - pz;
                double d = Math.hypot(ox, oz);
                if (d < best) {
                    best = d;
                    naechste = new double[]{cx, y + 1.0, cz};
                }
                double w = 1.0 / (d * d + 16.0);
                if (d > 0.01) {
                    rx += ox / d * w;
                    rz += oz / d * w;
                }
            }
        }
        double[] richtung = null;
        double len = Math.hypot(rx, rz);
        if (naechste != null && len > 1e-9) richtung = new double[]{rx / len, rz / len};
        return new Messung(nahN == 0 ? 0 : (double) nahNass / nahN, weitN == 0 ? 0 : (double) weitNass / weitN,
                naechste, naechste == null ? Double.MAX_VALUE : best, richtung);
    }

    /** "meer", "fluss" oder null; {@code bisher} ist die letzte Antwort (für die Hysterese). */
    public static String art(Messung m, String bisher) {
        if (m.anteilWeit() >= ("meer".equals(bisher) ? MEER_AUS : MEER_EIN)) return "meer";
        if (m.anteilNah() >= ("fluss".equals(bisher) ? FLUSS_AUS : FLUSS_EIN)) return "fluss";
        return null;
    }

    /**
     * Wohin die beiden Klanganker gehören: zur nächsten Wasserstelle, quer zur Richtung dorthin um
     * {@code breite} nach links und rechts versetzt (so klingt das Wasser breit, nicht aus einem Punkt).
     * Steht man im Wasser, liegen sie mindestens {@code mindestens} Blöcke entfernt in Richtung des
     * meisten Wassers.
     *
     * @param ohr Position der Ohren (x, y, z)
     * @return zwei Punkte (x, y, z), oder null, wenn kein Wasser da ist
     */
    public static double[][] ankerZiele(double[] ohr, Messung m, double breite, double mindestens) {
        if (m.trocken()) return null;
        double[] n = m.naechste();
        double ox = n[0] - ohr[0], oz = n[2] - ohr[2];
        double d = Math.hypot(ox, oz);
        double ux, uz;
        if (d >= 1.5) {
            ux = ox / d;
            uz = oz / d;
        } else if (m.richtung() != null) {
            ux = m.richtung()[0];
            uz = m.richtung()[1];
        } else {
            ux = 1;
            uz = 0;
        }
        double bx = n[0], bz = n[2];
        if (d < mindestens) {
            bx = ohr[0] + ux * mindestens;
            bz = ohr[2] + uz * mindestens;
        }
        double qx = -uz * breite, qz = ux * breite;
        return new double[][]{{bx + qx, n[1], bz + qz}, {bx - qx, n[1], bz - qz}};
    }

    /** Der Punkt auf dem Strahl vom Ohr durch {@code ziel} im Abstand {@code abstand}: dort ist es still. */
    public static double[] rand(double[] ohr, double[] ziel, double abstand) {
        double ox = ziel[0] - ohr[0], oy = ziel[1] - ohr[1], oz = ziel[2] - ohr[2];
        double d = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (d < 1e-6) return new double[]{ohr[0] + abstand, ohr[1], ohr[2]};
        return new double[]{ohr[0] + ox / d * abstand, ohr[1] + oy / d * abstand, ohr[2] + oz / d * abstand};
    }

    /** Ein Schritt von {@code von} zu {@code nach}, höchstens {@code schritt} weit. */
    public static double[] gleite(double[] von, double[] nach, double schritt) {
        double ox = nach[0] - von[0], oy = nach[1] - von[1], oz = nach[2] - von[2];
        double d = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (d <= schritt) return nach.clone();
        double f = schritt / d;
        return new double[]{von[0] + ox * f, von[1] + oy * f, von[2] + oz * f};
    }

    public static double abstand(double[] a, double[] b) {
        double ox = a[0] - b[0], oy = a[1] - b[1], oz = a[2] - b[2];
        return Math.sqrt(ox * ox + oy * oy + oz * oz);
    }
}
