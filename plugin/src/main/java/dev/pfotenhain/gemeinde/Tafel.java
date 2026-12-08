package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Wo die Stadttafel steht: am Rand des Dorfplatzes, die Schilder zur Platzmitte. Erst wird der
 * Nordrand versucht (dort kommen Gäste vom Bahnhof her), dann Süden, Westen und Osten, danach
 * dasselbe ein Stück weiter draußen. Rein rechnerisch; ob dort schon gebaut wurde, prüft der Aufrufer.
 */
public final class Tafel {

    private Tafel() {
    }

    /** Der gedrehte Plan der Tafel. */
    public static Bauplan plan(int drehung) {
        return Bauplan.tafel().gedreht(drehung);
    }

    /** Mögliche Plätze als {x, z, drehung}: Nordwest-Ecke relativ zur Stadtmitte. */
    public static List<int[]> kandidaten(StadtLayout l) {
        int pz = l.platz().z();
        List<int[]> k = new ArrayList<>();
        for (int weiter : new int[]{0, 3}) {
            k.add(new int[]{-2, pz - 9 - weiter, 0});
            k.add(new int[]{-2, pz + 8 + weiter, 2});
            k.add(new int[]{-9 - weiter, pz - 2, 3});
            k.add(new int[]{8 + weiter, pz - 2, 1});
        }
        return k;
    }

    /** Grundfläche [x1, z1, x2, z2] einer Tafel an {x, z, drehung}. */
    public static int[] flaeche(int[] tafel) {
        Bauplan g = plan(tafel[2]);
        return new int[]{tafel[0], tafel[1], tafel[0] + g.breite() - 1, tafel[1] + g.tiefe() - 1};
    }

    /**
     * Passt die Tafel laut Stadtplan hierhin? Ebene Wiese oder Platz auf Bodenhöhe, keine Laternen,
     * Bänke oder Blumen aus dem Plan, kein Baum daneben, nichts von {@code belegt}.
     */
    public static boolean passt(StadtLayout l, int[] k, List<int[]> belegt) {
        int[] f = flaeche(k);
        for (int z = f[1]; z <= f[3]; z++) {
            for (int x = f[0]; x <= f[2]; x++) {
                if (!StadtLayout.imBereich(x, z)) return false;
                StadtLayout.Feld feld = l.feld(x, z);
                if (feld != StadtLayout.Feld.PLATZ && feld != StadtLayout.Feld.GRAS) return false;
                if (l.hoehe(x, z) != StadtLayout.BODEN || !l.stuecke(x, z).isEmpty()) return false;
                if (Bauplatz.lage(l, x, z, false) != Bauplatz.Grund.OK) return false;
            }
        }
        for (StadtLayout.Baum b : l.baeume()) {
            if (b.x() >= f[0] - 2 && b.x() <= f[2] + 2 && b.z() >= f[1] - 2 && b.z() <= f[3] + 2) return false;
        }
        for (int[] b : belegt) {
            if (f[0] <= b[2] && f[2] >= b[0] && f[1] <= b[3] && f[3] >= b[1]) return false;
        }
        return true;
    }
}
