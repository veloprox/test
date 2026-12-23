package dev.pfotenhain.stadt;

import dev.pfotenhain.stadt.Baumfaeller.Art;
import dev.pfotenhain.stadt.Baumfaeller.Faellung;
import dev.pfotenhain.stadt.Baumfaeller.Pos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ganze Bäume fällen: Stamm, Äste und nur das Laub, das danach keinen Halt mehr hat. */
class BaumfaellerTest {

    /** Eine kleine Welt aus Holz und Laub, alles andere ist Luft. */
    private static final class Wald implements Baumfaeller.Sicht {
        final Map<Pos, Art> art = new HashMap<>();
        final Map<Pos, String> sorte = new HashMap<>();

        @Override
        public Art art(int x, int y, int z) {
            return art.getOrDefault(new Pos(x, y, z), Art.SONST);
        }

        @Override
        public Object sorte(int x, int y, int z) {
            return sorte.get(new Pos(x, y, z));
        }

        void holz(int x, int y, int z, String s) {
            art.put(new Pos(x, y, z), Art.HOLZ);
            sorte.put(new Pos(x, y, z), s);
        }

        /** Ein Baum: Stamm von y 1 bis 5, Krone als Würfel mit Radius 2 um die Spitze. */
        void baum(int x, int z, String s) {
            for (int y = 1; y <= 5; y++) holz(x, y, z, s);
            for (int y = 4; y <= 6; y++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dx = -2; dx <= 2; dx++) art.putIfAbsent(new Pos(x + dx, y, z + dz), Art.LAUB);
                }
            }
        }

        long zaehle(Art a) {
            return art.values().stream().filter(a::equals).count();
        }
    }

    private static Faellung faelle(Wald w, Pos... fuesse) {
        return Baumfaeller.baeume(w, List.of(fuesse), (f, p) -> true);
    }

    @Test
    void aLonelyTreeFallsCompletely() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        Faellung f = faelle(w, new Pos(0, 1, 0));
        assertEquals(w.zaehle(Art.HOLZ), f.holz().size(), "der ganze Stamm");
        assertEquals(w.zaehle(Art.LAUB), f.laub().size(), "das ganze Laub");
        assertFalse(f.leer());
    }

    @Test
    void branchesCountWhenTheyTouchOnlyAtAnEdge() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.holz(1, 6, 1, "eiche");
        w.holz(2, 7, 2, "eiche");
        Faellung f = faelle(w, new Pos(0, 1, 0));
        assertTrue(f.holz().contains(new Pos(2, 7, 2)), "der Ast schräg oben fällt mit");
    }

    @Test
    void aNeighbourKeepsTheLeavesItCanReach() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.baum(4, 0, "eiche");
        Faellung f = faelle(w, new Pos(0, 1, 0));
        assertEquals(5, f.holz().size(), "nur der eine Stamm");
        assertFalse(f.holz().contains(new Pos(4, 1, 0)));
        // die Kronen berühren sich: was nah am Nachbarstamm hängt, bleibt
        assertFalse(f.laub().contains(new Pos(1, 5, 0)), "drei Schritte vom Nachbarstamm");
        assertFalse(f.laub().contains(new Pos(2, 4, 0)));
        // dieses Laub ist auch über die Nachbarkrone mehr als sechs Schritte von jedem Stamm entfernt
        assertTrue(f.laub().contains(new Pos(-2, 6, 2)), "die abgewandte Ecke fällt");
        for (Pos p : f.laub()) assertTrue(p.x() <= 1, "fällt nur auf der eigenen Seite: " + p);
    }

    @Test
    void placedLeavesAndOtherWoodStay() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.art.put(new Pos(-2, 6, -2), Art.FESTES_LAUB);
        // jemand hat eine Birkensäule an den Stamm gebaut: die bleibt und hält das Laub daneben
        for (int y = 1; y <= 4; y++) w.holz(-1, y, 0, "birke");
        Faellung f = faelle(w, new Pos(0, 1, 0));
        assertEquals(5, f.holz().size());
        for (Pos p : f.holz()) assertEquals("eiche", w.sorte.get(p));
        assertFalse(f.laub().contains(new Pos(-2, 6, -2)), "gesetztes Laub bleibt");
        assertFalse(f.laub().contains(new Pos(-2, 4, 0)), "neben der Birkensäule bleibt Laub");
        assertTrue(f.laub().contains(new Pos(2, 6, 2)));
    }

    @Test
    void leavesThatHangOnNoWoodAreLeftovers() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.baum(12, 0, "birke");
        for (int y = 1; y <= 5; y++) w.art.remove(new Pos(0, y, 0)); // der Stamm ist weg, die Krone hängt noch da
        w.art.put(new Pos(0, 7, 0), Art.FESTES_LAUB);
        var lose = Baumfaeller.losesLaub(w, new Pos(-4, 1, -4), new Pos(16, 20, 4));
        assertEquals(3 * 25 - 2, lose.size(), "die ganze Krone (der Stamm steckte in zwei Schichten)");
        assertTrue(lose.stream().allMatch(p -> p.x() <= 2), "die Birke behält ihr Laub");
        assertFalse(lose.contains(new Pos(0, 7, 0)), "gesetztes Laub bleibt");
        assertTrue(Baumfaeller.losesLaub(w, new Pos(6, 1, -4), new Pos(16, 20, 4)).isEmpty(), "nur im Kasten");
    }

    @Test
    void woodBelongingToAnotherTrunkIsLeftAlone() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        // ein Ast, der zum Nachbarn gehört, auch wenn er den eigenen berührt
        w.holz(1, 5, 0, "eiche");
        w.holz(2, 5, 0, "eiche");
        Faellung f = Baumfaeller.baeume(w, List.of(new Pos(0, 1, 0)), (fuss, p) -> p.x() <= 1);
        assertTrue(f.holz().contains(new Pos(1, 5, 0)));
        assertFalse(f.holz().contains(new Pos(2, 5, 0)), "jenseits der Grenze gehört das Holz dem Nachbarn");
    }

    @Test
    void nothingStandsAtTheFootNothingFalls() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        Faellung f = faelle(w, new Pos(5, 1, 5));
        assertTrue(f.leer());
        assertTrue(f.laub().isEmpty());
    }

    @Test
    void fromABranchTheFootIsFoundAtTheBottomOfTheTrunk() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.holz(1, 6, 1, "eiche");
        w.holz(2, 7, 2, "eiche");
        assertEquals(new Pos(0, 1, 0), Baumfaeller.fuss(w, new Pos(2, 7, 2), p -> true));
        assertEquals(new Pos(0, 1, 0), Baumfaeller.fuss(w, new Pos(0, 4, 0), p -> true));
        assertEquals(null, Baumfaeller.fuss(w, new Pos(3, 3, 3), p -> true), "Luft ist kein Holz");
    }

    @Test
    void theFootSearchNeverClimbsOverToTheNeighbour() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        // der Nachbar steht eine Stufe tiefer, die Kronen berühren sich oben
        for (int y = 0; y <= 5; y++) w.holz(3, y, 0, "eiche");
        w.holz(1, 6, 0, "eiche");
        w.holz(2, 6, 0, "eiche");
        assertEquals(new Pos(0, 1, 0), Baumfaeller.fuss(w, new Pos(0, 3, 0), p -> true));
        assertEquals(new Pos(3, 0, 0), Baumfaeller.fuss(w, new Pos(3, 3, 0), p -> true));
    }

    @Test
    void theFootCountsOnlyMatchingWoodAndPrefersTheNearestOfAThickTrunk() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        // nur Holz ab y 2 zählt (etwa: darunter hat jemand selbst gebaut)
        assertEquals(new Pos(0, 2, 0), Baumfaeller.fuss(w, new Pos(0, 5, 0), p -> p.y() >= 2));
        Wald dick = new Wald();
        for (int y = 1; y <= 6; y++) {
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) dick.holz(x, y, z, "dunkeleiche");
            }
        }
        assertEquals(new Pos(1, 1, 1), Baumfaeller.fuss(dick, new Pos(1, 4, 1), p -> true));
        assertEquals(new Pos(0, 1, 1), Baumfaeller.fuss(dick, new Pos(0, 4, 1), p -> true));
    }

    @Test
    void twoTreesFallTogetherWithTheLeavesBetweenThem() {
        Wald w = new Wald();
        w.baum(0, 0, "eiche");
        w.baum(4, 0, "eiche");
        Faellung f = faelle(w, new Pos(0, 1, 0), new Pos(4, 1, 0));
        assertEquals(10, f.holz().size());
        assertEquals(w.zaehle(Art.LAUB), f.laub().size());
        assertTrue(f.enthaelt(2, 5, 0));
    }
}
