package dev.pfotenhain.haus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Wie hell die Fenster eines Hauses draußen leuchten: so hell, wie es drinnen ist. Eine kleine Lampe
 * gibt einen Schimmer, mehrere helle Lampen ein warm erleuchtetes Haus, ohne Licht bleiben die Fenster
 * dunkel. Gerechnet wird mit den Lampen, die gerade brennen (Lichtstärke 1 bis 15). Reine Rechnung,
 * ohne Bukkit.
 *
 * <p>Die Innenräume liegen tief unter dem Haus, also leuchtet nicht wirklich etwas durch die Scheiben:
 * Vor (oder hinter) jedem Fenster sitzt ein unsichtbarer Lichtblock in dieser Stärke.
 */
public final class Fensterlicht {

    /** Heller wird es vor einem Fenster nie (ein Fenster ist keine Laterne). */
    public static final int MAX = 13;

    private Fensterlicht() {
    }

    /** Was ein Fensterlicht braucht: Steht hier schon etwas (dann kein Licht davor)? */
    @FunctionalInterface
    public interface Belegt {
        boolean test(int x, int y, int z);
    }

    /**
     * Die Lichtstärke vor den Fenstern.
     *
     * @param lampen die Lichtstärken der Lampen, die gerade an sind
     * @return 0 (dunkel) bis {@link #MAX}
     */
    public static int stufe(Collection<Integer> lampen) {
        int summe = 0;
        for (int l : lampen) summe += Math.max(0, Math.min(15, l));
        if (summe == 0) return 0;
        return Math.min(MAX, 2 + Math.round(summe / 3f));
    }

    /**
     * Die Stellen vor den Fenstern, draußen: je Glasscheibe ein Block weiter weg von der Hausmitte
     * (nach Norden, Süden, Westen oder Osten, je nachdem, in welcher Wand sie sitzt). Wo schon etwas
     * zum Haus gehört (ein Blumenkasten, das Dach), kommt kein Licht hin.
     *
     * @param glas   die Scheiben [x, y, z]
     * @param belegt was zum Haus gehört (nicht Luft)
     * @param mx     Hausmitte x
     * @param mz     Hausmitte z
     */
    public static List<int[]> vorDenFenstern(List<int[]> glas, Belegt belegt, int mx, int mz) {
        List<int[]> out = new ArrayList<>();
        Set<List<Integer>> schon = new HashSet<>();
        for (int[] g : glas) {
            int dx = g[0] - mx;
            int dz = g[2] - mz;
            if (dx == 0 && dz == 0) continue;
            int sx = Math.abs(dz) >= Math.abs(dx) ? 0 : Integer.signum(dx);
            int sz = sx == 0 ? Integer.signum(dz) : 0;
            int[] p = {g[0] + sx, g[1], g[2] + sz};
            if (belegt.test(p[0], p[1], p[2])) continue;
            if (schon.add(List.of(p[0], p[1], p[2]))) out.add(p);
        }
        return out;
    }
}
