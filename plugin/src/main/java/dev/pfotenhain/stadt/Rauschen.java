package dev.pfotenhain.stadt;

/** Glattes Wertrauschen (value noise) für Gelände und Ränder, deterministisch pro Startwert. */
public final class Rauschen {

    private final long seed;

    public Rauschen(long seed) {
        this.seed = seed;
    }

    private double gitter(int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-52 - 1.0;
    }

    /** Wert zwischen -1 und 1. */
    public double wert(double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = x - x0;
        double fz = z - z0;
        double sx = fx * fx * (3 - 2 * fx);
        double sz = fz * fz * (3 - 2 * fz);
        double a = gitter(x0, z0);
        double b = gitter(x0 + 1, z0);
        double c = gitter(x0, z0 + 1);
        double d = gitter(x0 + 1, z0 + 1);
        double oben = a + (b - a) * sx;
        double unten = c + (d - c) * sx;
        return oben + (unten - oben) * sz;
    }

    /** Mehrere Oktaven übereinander, ebenfalls zwischen -1 und 1. */
    public double fbm(double x, double z, int oktaven) {
        double summe = 0;
        double amp = 1;
        double norm = 0;
        for (int i = 0; i < oktaven; i++) {
            summe += wert(x, z) * amp;
            norm += amp;
            amp *= 0.5;
            x = x * 2 + 17.3;
            z = z * 2 - 9.1;
        }
        return summe / norm;
    }

    /** Gleichverteilter Zufallswert in [0, 1) für ein Feld, ohne Glättung. */
    double zufall(int x, int z) {
        return (gitter(x, z) + 1) / 2;
    }
}
