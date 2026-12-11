package dev.pfotenhain.tutorial;

import java.util.List;

/**
 * Die Bahn einer Kamerafahrt: eine glatte Kurve (Catmull-Rom) durch die Wegpunkte, gleichmäßig schnell
 * (nach Weglänge, nicht nach Abschnitten), am Anfang und Ende sanft beschleunigt und gebremst. Auch der
 * Blickpunkt gleitet auf einer Kurve, so dreht sich die Kamera ohne Ruck. Rein rechnerisch.
 */
public final class Bahn {

    /** Ein Punkt der Fahrt mit dem Punkt, auf den die Kamera schaut, und einem Untertitel (oder null). */
    public record Wegpunkt(double x, double y, double z, double blickX, double blickY, double blickZ, String text) {
        double[] ort() {
            return new double[]{x, y, z};
        }

        double[] blick() {
            return new double[]{blickX, blickY, blickZ};
        }
    }

    /** Wo die Kamera steht und wohin sie schaut; {@code t}: wie weit sie ist (2,5 = halb zwischen Punkt 2 und 3). */
    public record Stand(double x, double y, double z, float yaw, float pitch, double t) {

        /** Der zuletzt erreichte Wegpunkt. */
        public int abschnitt() {
            return (int) Math.floor(t + 1e-9);
        }
    }

    private static final int PROBEN = 40;

    private final List<Wegpunkt> punkte;
    /** Weglänge bis zur Probe i (je Abschnitt PROBEN Proben). */
    private final double[] laenge;

    public Bahn(List<Wegpunkt> punkte) {
        if (punkte.size() < 2) throw new IllegalArgumentException("mindestens zwei Wegpunkte");
        this.punkte = List.copyOf(punkte);
        int n = (punkte.size() - 1) * PROBEN;
        laenge = new double[n + 1];
        double[] vorher = ort(0);
        for (int i = 1; i <= n; i++) {
            double[] p = ort(i / (double) PROBEN);
            laenge[i] = laenge[i - 1] + Math.sqrt(sq(p[0] - vorher[0]) + sq(p[1] - vorher[1]) + sq(p[2] - vorher[2]));
            vorher = p;
        }
    }

    public List<Wegpunkt> punkte() {
        return punkte;
    }

    /** Gesamtlänge in Blöcken. */
    public double laenge() {
        return laenge[laenge.length - 1];
    }

    /** Stand bei Anteil f (0 = Start, 1 = Ziel) der Fahrzeit. */
    public Stand stand(double f) {
        double g = glatt(Math.max(0, Math.min(1, f)));
        double t = parameter(g * laenge());
        double[] p = ort(t);
        double[] b = kurve(t, true);
        double dx = b[0] - p[0];
        double dy = b[1] - p[1];
        double dz = b[2] - p[2];
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
        return new Stand(p[0], p[1], p[2], yaw, pitch, t);
    }

    /** Ort bei Kurvenparameter t (0 bis Anzahl der Punkte − 1). */
    double[] ort(double t) {
        return kurve(t, false);
    }

    private double[] kurve(double t, boolean blick) {
        int n = punkte.size() - 1;
        int i = Math.max(0, Math.min(n - 1, (int) Math.floor(t)));
        double u = t - i;
        double[] p0 = wert(i - 1, blick);
        double[] p1 = wert(i, blick);
        double[] p2 = wert(i + 1, blick);
        double[] p3 = wert(i + 2, blick);
        double[] out = new double[3];
        double u2 = u * u;
        double u3 = u2 * u;
        for (int k = 0; k < 3; k++) {
            out[k] = 0.5 * (2 * p1[k] + (-p0[k] + p2[k]) * u + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * u2
                    + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * u3);
        }
        return out;
    }

    /** Wegpunkt i; vor dem ersten und nach dem letzten verlängert die Kurve gerade weiter. */
    private double[] wert(int i, boolean blick) {
        int n = punkte.size() - 1;
        if (i < 0) {
            double[] a = wert(0, blick);
            double[] b = wert(1, blick);
            return new double[]{2 * a[0] - b[0], 2 * a[1] - b[1], 2 * a[2] - b[2]};
        }
        if (i > n) {
            double[] a = wert(n, blick);
            double[] b = wert(n - 1, blick);
            return new double[]{2 * a[0] - b[0], 2 * a[1] - b[1], 2 * a[2] - b[2]};
        }
        return blick ? punkte.get(i).blick() : punkte.get(i).ort();
    }

    /** Kurvenparameter zu einer Weglänge (die Proben werden linear verbunden). */
    private double parameter(double s) {
        int lo = 0;
        int hi = laenge.length - 1;
        if (s >= laenge[hi]) return hi / (double) PROBEN;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (laenge[mid] <= s) lo = mid;
            else hi = mid;
        }
        double teil = laenge[hi] - laenge[lo];
        double u = teil <= 0 ? 0 : (s - laenge[lo]) / teil;
        return (lo + u) / PROBEN;
    }

    /** Anteil der Fahrzeit, in dem die Kamera anfährt (und am Ende genauso lang bremst). */
    static final double ANFAHREN = 0.15;

    /**
     * Sanft anfahren und bremsen: gleichmäßig schneller werden, in der Mitte gleich schnell gleiten,
     * am Ende gleichmäßig langsamer. Gibt den zurückgelegten Anteil des Wegs zum Anteil f der Zeit.
     */
    static double glatt(double f) {
        double a = ANFAHREN;
        double v = 1 / (1 - a);
        if (f <= 0) return 0;
        if (f >= 1) return 1;
        if (f < a) return v * f * f / (2 * a);
        if (f > 1 - a) return 1 - v * (1 - f) * (1 - f) / (2 * a);
        return v * (a / 2 + f - a);
    }

    private static double sq(double v) {
        return v * v;
    }
}
