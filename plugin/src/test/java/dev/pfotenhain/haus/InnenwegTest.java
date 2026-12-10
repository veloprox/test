package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wege durch die Zimmer für Nachbarn auf Besuch. */
class InnenwegTest {

    /** Ein 7 × 7 großes Zimmer (−3 … 3) mit einer Wand bei z = 0 und einer Lücke bei x = 3. */
    private static final Innenweg.Frei MIT_WAND = (x, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 3 && (z != 0 || x == 3);

    @Test
    void geradeausDurchsLeereZimmer() {
        Innenweg.Frei leer = (x, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 3;
        List<Punkt> weg = Innenweg.suchen(new Punkt(0, 3), new Punkt(0, -3), leer, 1000);
        assertEquals(7, weg.size());
        assertEquals(new Punkt(0, 3), weg.getFirst());
        assertEquals(new Punkt(0, -3), weg.getLast());
        assertEquals(List.of(new Punkt(1, 1)), Innenweg.suchen(new Punkt(1, 1), new Punkt(1, 1), leer, 1000));
    }

    @Test
    void umDieWandHerumDurchDieLuecke() {
        List<Punkt> weg = Innenweg.suchen(new Punkt(-3, 3), new Punkt(-3, -3), MIT_WAND, 1000);
        assertTrue(weg.contains(new Punkt(3, 0)), "durch die Lücke: " + weg);
        for (int i = 1; i < weg.size(); i++) {
            Punkt a = weg.get(i - 1);
            Punkt b = weg.get(i);
            assertTrue(Math.abs(a.x() - b.x()) <= 1 && Math.abs(a.z() - b.z()) <= 1, "ein Feld pro Schritt");
            assertTrue(MIT_WAND.frei(b.x(), b.z()));
        }
    }

    @Test
    void keinWegOderZuWeit() {
        Innenweg.Frei zu = (x, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 3 && z != 0;
        assertEquals(List.of(), Innenweg.suchen(new Punkt(0, 3), new Punkt(0, -3), zu, 1000));
        assertEquals(List.of(), Innenweg.suchen(new Punkt(-3, 3), new Punkt(-3, -3), MIT_WAND, 5), "Suche bricht ab");
        assertEquals(List.of(), Innenweg.suchen(new Punkt(0, 3), new Punkt(0, 0), MIT_WAND, 1000), "Ziel in der Wand");
    }

    @Test
    void schraegNurWennBeideEckenFreiSind() {
        Innenweg.Frei diagonal = (x, z) -> (x == 0 && z == 0) || (x == 1 && z == 1);
        assertEquals(List.of(), Innenweg.suchen(new Punkt(0, 0), new Punkt(1, 1), diagonal, 100));
        Innenweg.Frei offen = (x, z) -> x >= 0 && x <= 1 && z >= 0 && z <= 1;
        assertEquals(2, Innenweg.suchen(new Punkt(0, 0), new Punkt(1, 1), offen, 100).size());
    }

    @Test
    void dasNaechsteFreieFeld() {
        Innenweg.Frei nurRand = (x, z) -> x == 2 && z == 0;
        assertEquals(Optional.of(new Punkt(2, 0)), Innenweg.naechstesFreies(new Punkt(0, 0), nurRand, 3));
        assertEquals(Optional.empty(), Innenweg.naechstesFreies(new Punkt(0, 0), nurRand, 1));
        assertEquals(Optional.of(new Punkt(0, 1)), Innenweg.naechstesFreies(new Punkt(0, 1), MIT_WAND, 3));
    }
}
