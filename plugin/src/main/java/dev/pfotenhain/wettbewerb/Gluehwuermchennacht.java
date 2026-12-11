package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.sprache.T;
import java.util.SplittableRandom;

/**
 * Die Glühwürmchen-Nacht, rein rechnerisch: Alle lassen ihre Glühwürmchen an der alten Linde frei, und
 * mit jedem Zwischenziel leuchtet die Lindengasse heller. Stufe 0 ist der Anfang (ein paar Lichter in
 * der Krone), Stufe 4 der ganze Sternenhimmel.
 */
public final class Gluehwuermchennacht {

    /** Ab so vielen Glühwürmchen (alle zusammen) leuchtet es eine Stufe heller. */
    public static final int[] STUFEN = {5, 15, 30, 50};
    /** Was passiert, wenn eine Stufe erreicht ist. */
    public static final String[] TEXTE = {
            T.k("Die alte Linde funkelt."),
            T.k("Der ganze Lindenplatz leuchtet."),
            T.k("Bis in die Gasse hinein glitzert es."),
            T.k("Die Lindengasse strahlt wie ein Sternenhimmel!")};
    /** Wie weit um die Linde man stehen darf, um Glühwürmchen freizulassen. */
    public static final double FREILASSEN_RADIUS = 10;
    /** So weit von der Mitte steht kein Licht (der Stamm ist 2 × 2 Blöcke dick). */
    static final double STAMM = 1.6;

    private Gluehwuermchennacht() {
    }

    /** 0 bis 4. */
    public static int stufe(int gesamt) {
        int s = 0;
        for (int ab : STUFEN) {
            if (gesamt >= ab) s++;
        }
        return s;
    }

    /** Das nächste Zwischenziel, 0 wenn alles geschafft ist. */
    public static int naechstes(int gesamt) {
        for (int ab : STUFEN) {
            if (gesamt < ab) return ab;
        }
        return 0;
    }

    /** Leuchtende Punkte pro Sekunde. */
    public static int teilchen(int stufe) {
        return switch (Math.max(0, Math.min(4, stufe))) {
            case 0 -> 3;
            case 1 -> 8;
            case 2 -> 16;
            case 3 -> 28;
            default -> 44;
        };
    }

    /**
     * Ein zufälliger Ort für ein Licht, relativ zur Mitte der Linde ({@code y} über dem Boden): erst unter
     * dem Blätterdach rings um den Stamm (das Laub beginnt etwa acht Blöcke hoch und würde die Lichter
     * verdecken), dann über dem Platz, ab Stufe 3 die Gasse entlang.
     *
     * @param west wie weit die Gasse nach Westen reicht (negativ), {@code ost} nach Osten
     */
    public static double[] ort(int stufe, SplittableRandom r, int west, int ost) {
        int s = Math.max(0, Math.min(4, stufe));
        if (s >= 3 && r.nextInt(3) > 0) {
            double halb = s >= 4 ? 9 : 6;
            return new double[]{west + r.nextDouble() * (ost - west), 1.5 + r.nextDouble() * (s >= 4 ? 9 : 6),
                    (r.nextDouble() * 2 - 1) * halb};
        }
        double radius = switch (s) {
            case 0 -> 6;
            case 1 -> 8;
            default -> 13;
        };
        double winkel = r.nextDouble() * Math.PI * 2;
        double abstand = STAMM + Math.sqrt(r.nextDouble()) * (radius - STAMM);
        double y = s == 0 ? 3 + r.nextDouble() * 5 : 1.5 + r.nextDouble() * 6.5;
        return new double[]{Math.cos(winkel) * abstand, y, Math.sin(winkel) * abstand};
    }
}
