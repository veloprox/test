package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.StadtLayout.Punkt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Wege durch die Innenräume, Feld für Feld, für Nachbarn auf Besuch. Gesucht wird in acht Richtungen;
 * schräg geht es nur, wenn beide Nachbarfelder frei sind, damit niemand durch Möbelecken schlüpft.
 */
public final class Innenweg {

    /** Ist dieses Feld frei zum Gehen? */
    @FunctionalInterface
    public interface Frei {
        boolean frei(int x, int z);
    }

    private static final int[][] RICHTUNGEN = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private Innenweg() {
    }

    /**
     * Der kürzeste Weg (in Schritten) von einem Feld zum anderen, beide Enden eingeschlossen. Leer, wenn
     * es keinen gibt oder dabei mehr als {@code hoechstens} Felder untersucht würden.
     */
    public static List<Punkt> suchen(Punkt von, Punkt nach, Frei frei, int hoechstens) {
        if (von.equals(nach)) return List.of(von);
        if (!frei.frei(nach.x(), nach.z())) return List.of();
        Map<Punkt, Punkt> herkunft = new HashMap<>();
        ArrayDeque<Punkt> offen = new ArrayDeque<>();
        herkunft.put(von, von);
        offen.add(von);
        while (!offen.isEmpty() && herkunft.size() <= hoechstens) {
            Punkt p = offen.poll();
            for (int[] r : RICHTUNGEN) {
                Punkt n = new Punkt(p.x() + r[0], p.z() + r[1]);
                if (herkunft.containsKey(n) || !frei.frei(n.x(), n.z())) continue;
                if (r[0] != 0 && r[1] != 0 && (!frei.frei(p.x() + r[0], p.z()) || !frei.frei(p.x(), p.z() + r[1]))) continue;
                herkunft.put(n, p);
                if (n.equals(nach)) return zurueck(herkunft, von, nach);
                offen.add(n);
            }
        }
        return List.of();
    }

    /** Das freie Feld, das {@code ziel} am nächsten liegt (höchstens {@code radius} Felder entfernt). */
    public static Optional<Punkt> naechstesFreies(Punkt ziel, Frei frei, int radius) {
        Punkt beste = null;
        double abstand = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = dx * dx + dz * dz;
                if (d < abstand && frei.frei(ziel.x() + dx, ziel.z() + dz)) {
                    abstand = d;
                    beste = new Punkt(ziel.x() + dx, ziel.z() + dz);
                }
            }
        }
        return Optional.ofNullable(beste);
    }

    private static List<Punkt> zurueck(Map<Punkt, Punkt> herkunft, Punkt von, Punkt nach) {
        List<Punkt> weg = new ArrayList<>();
        for (Punkt p = nach; !p.equals(von); p = herkunft.get(p)) weg.add(p);
        weg.add(von);
        Collections.reverse(weg);
        return weg;
    }
}
