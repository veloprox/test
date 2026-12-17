package dev.pfotenhain.club;

import java.util.Arrays;
import java.util.List;

/**
 * Takt und Lichtmuster im Sternenkeller, ohne Server. Jeder Gast hört seine Musik selbst (das Stück
 * beginnt bei jedem zu einer anderen Zeit), deshalb rechnet der Club für jeden aus dessen Stück und den
 * Taktanfängen im Klang-Manifest, auf welchem Schlag er gerade ist, und färbt die Tanzfläche nur für ihn.
 * Alle Clubstücke stehen im Vierertakt.
 */
public final class Discolicht {

    /** Die Farben der Tanzfläche (Buntglas); dazu {@link #AUS}: das dunkle Glas, wie es gebaut ist. */
    public static final List<String> FARBEN = List.of("magenta", "purple", "pink", "light_blue", "cyan", "yellow",
            "lime", "orange");
    /** RGB der Farben, für die Lichtpunkte der Discokugel. */
    public static final int[] RGB = {0xFF55FF, 0xA05AE6, 0xFF8FC8, 0x6FC8FF, 0x40E0E0, 0xFFE45C, 0x9CF05A, 0xFFA040};
    public static final int AUS = -1;
    /** Takt ohne Musik (Musik aus, oder gerade läuft kein Clubstück): Schläge pro Minute. */
    public static final double BPM_OHNE = 118;
    /** So viele Schläge (vier Takte) bleibt ein Muster, dann kommt das nächste. */
    public static final int SCHLAEGE_JE_MUSTER = 16;
    public static final int MUSTER = 5;
    /** So nah (in Millisekunden) am Schlag zählt ein Sprung oder Ducken als im Takt. */
    public static final long IM_TAKT_MS = 140;

    private Discolicht() {
    }

    /**
     * Der wievielte Schlag (Viertel, ab 0) zur Zeit t, in Millisekunden seit Beginn des Stücks; -1 davor.
     * Ohne Taktanfänge (oder nach dem letzten Takt) geht es gleichmäßig weiter.
     */
    public static long schlag(long t, int[] takteMs) {
        if (t < 0) return -1;
        if (takteMs == null || takteMs.length < 2) return (long) Math.floor(t / (60_000.0 / BPM_OHNE));
        int i = takt(t, takteMs);
        long laenge = laenge(i, takteMs);
        long imTakt = t - takteMs[i];
        long viertel = Math.floorDiv(imTakt * 4, laenge); // vor dem ersten Takt: Auftakt, negative Schläge
        if (i < takteMs.length - 1) viertel = Math.min(3, viertel);
        return i * 4L + viertel;
    }

    /** Wie weit (in Millisekunden) t vom nächsten Schlag entfernt ist, davor oder danach. */
    public static long abstand(long t, int[] takteMs) {
        if (t < 0) return Long.MAX_VALUE;
        double schlag;
        double rest;
        if (takteMs == null || takteMs.length < 2) {
            schlag = 60_000.0 / BPM_OHNE;
            rest = t % schlag;
        } else {
            int i = takt(t, takteMs);
            schlag = laenge(i, takteMs) / 4.0;
            rest = ((t - takteMs[i]) % schlag + schlag) % schlag; // vor dem ersten Takt nicht negativ
        }
        return Math.round(Math.min(rest, schlag - rest));
    }

    /** Der Takt, in dem t liegt (der letzte, der schon begonnen hat). */
    private static int takt(long t, int[] takteMs) {
        int i = Arrays.binarySearch(takteMs, (int) Math.min(t, Integer.MAX_VALUE));
        return Math.max(0, i >= 0 ? i : -i - 2);
    }

    private static long laenge(int i, int[] takteMs) {
        long l = i + 1 < takteMs.length ? takteMs[i + 1] - takteMs[i] : takteMs[i] - takteMs[i - 1];
        return Math.max(1, l);
    }

    /**
     * Die Farbe der Platte (x, z) auf einer Tanzfläche breite × tiefe beim Schlag s: ein Index in
     * {@link #FARBEN} oder {@link #AUS}. Alle vier Takte wechselt das Muster: Schachbrett, Ringe von der
     * Mitte nach außen, eine schräge Welle, ein laufendes Kreuz und Funkeln.
     */
    public static int farbe(long s, int x, int z, int breite, int tiefe) {
        if (s < 0) return AUS;
        int n = FARBEN.size();
        int b = (int) (s % 1_000_000L);
        int muster = (int) ((s / SCHLAEGE_JE_MUSTER) % MUSTER);
        return switch (muster) {
            case 0 -> (x + z + b) % 2 == 0 ? (b / 2) % n : AUS;
            case 1 -> {
                double cx = (breite - 1) / 2.0;
                double cz = (tiefe - 1) / 2.0;
                int ring = (int) Math.round(Math.max(Math.abs(x - cx), Math.abs(z - cz)));
                yield Math.floorMod(b - ring, n);
            }
            case 2 -> Math.floorMod(x + z - b, n);
            case 3 -> x == Math.floorMod(b, breite) || z == Math.floorMod(b, tiefe) ? (b / 4) % n : AUS;
            default -> {
                int h = mischen(x * 73_856_093 ^ z * 19_349_663 ^ b * 83_492_791);
                yield (h & 7) < 3 ? Math.floorMod(h >>> 3, n) : AUS;
            }
        };
    }

    /** Eine gut gemischte Zahl aus einer anderen (für Funkeln und Lichtpunkte, immer gleich bei gleichem Wert). */
    public static int mischen(int h) {
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        h ^= h >>> 16;
        return h;
    }
}
