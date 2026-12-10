package dev.pfotenhain.insel;

/** Zufall aus der Stelle für die Wolkeninseln: gleiche Stelle, gleicher Wert (ohne Zustand, threadsicher). */
final class Rauschen {

    private Rauschen() {
    }

    /** Pseudo-Zufallszahl 0..1 für eine Blockstelle. */
    static double hash01(int x, int y, int z, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L;
        h ^= x * 0xC2B2AE3D27D4EB4FL;
        h = Long.rotateLeft(h, 31) * 0x165667B19E3779F9L;
        h ^= y * 0x27D4EB2F165667C5L;
        h = Long.rotateLeft(h, 29) * 0x9E3779B97F4A7C15L;
        h ^= z * 0x94D049BB133111EBL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Weiches Rauschen 0..1 (Gitterwerte, sanft verbunden). */
    static double wert(double x, double z, long seed) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = x - x0;
        double fz = z - z0;
        double sx = fx * fx * (3 - 2 * fx);
        double sz = fz * fz * (3 - 2 * fz);
        double a = hash01(x0, 0, z0, seed);
        double b = hash01(x0 + 1, 0, z0, seed);
        double c = hash01(x0, 0, z0 + 1, seed);
        double d = hash01(x0 + 1, 0, z0 + 1, seed);
        return (a + (b - a) * sx) * (1 - sz) + (c + (d - c) * sx) * sz;
    }
}
