package dev.pfotenhain.stadt;

/**
 * Die Städte liegen in einem Raster in der Stadtwelt, jede in ihrer eigenen Zelle. Die Zellen werden
 * spiralförmig um den Ursprung vergeben: Zelle 0 in der Mitte, dann ringsherum.
 */
public final class Parzellen {

    /** Abstand der Stadtmitten in Blöcken. Groß genug, dass man die Nachbarstadt nie sieht. */
    public static final int ZELLE = 1024;

    public record Zelle(int x, int z) {
        public long key() {
            return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        }

        public int mitteX() {
            return x * ZELLE;
        }

        public int mitteZ() {
            return z * ZELLE;
        }
    }

    private Parzellen() {
    }

    /** Zelle, in der ein Block liegt. */
    public static Zelle zelleBei(int blockX, int blockZ) {
        return new Zelle(Math.floorDiv(blockX + ZELLE / 2, ZELLE), Math.floorDiv(blockZ + ZELLE / 2, ZELLE));
    }

    /** Die n-te Zelle der Spirale (n ab 0). */
    public static Zelle spirale(int n) {
        if (n < 0) throw new IllegalArgumentException("n < 0");
        long p = n + 1L;
        long k = (long) Math.ceil((Math.sqrt(p) - 1) / 2);
        long t = 2 * k + 1;
        long m = t * t;
        t = t - 1;
        if (p >= m - t) return new Zelle((int) (k - (m - p)), (int) -k);
        m -= t;
        if (p >= m - t) return new Zelle((int) -k, (int) (-k + (m - p)));
        m -= t;
        if (p >= m - t) return new Zelle((int) (-k + (m - p)), (int) k);
        return new Zelle((int) k, (int) (k - (m - p - t)));
    }

    /**
     * Startwert des Stadt-Layouts einer Zelle. x und z werden nacheinander eingemischt (nicht nur
     * per XOR verknüpft), sonst bekämen manche Zellen denselben Wert und damit dieselbe Landschaft.
     */
    public static long seed(long weltSeed, Zelle z) {
        long h = mischen(weltSeed + 0x9E3779B97F4A7C15L * z.x());
        return mischen(h + 0xC2B2AE3D27D4EB4FL * z.z());
    }

    /**
     * Startwert einer Variante: Bei der Gründung blättert man durch die Gegenden einer Zelle. Variante 0
     * ist der Startwert von {@link #seed(long, Zelle)}, so behalten Städte von vor 1.1 ihre Landschaft.
     */
    public static long seed(long weltSeed, Zelle z, int variante) {
        long s = seed(weltSeed, z);
        return variante == 0 ? s : mischen(s + 0xD6E8FEB86659FD93L * variante);
    }

    /** SplitMix64-Endmischung: umkehrbar, verteilt jedes Eingabebit auf alle Ausgabebits. */
    private static long mischen(long h) {
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}
