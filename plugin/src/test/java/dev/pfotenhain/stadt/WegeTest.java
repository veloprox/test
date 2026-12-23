package dev.pfotenhain.stadt;

import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WegeTest {

    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L, 5L, 2027L, 64L, 888L};

    @Test
    void everyTownHasLotsForNeighbours() {
        int summe = 0;
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            String s = "Seed " + seed;
            List<Punkt> lots = l.grundstuecke();
            assertTrue(lots.size() >= 5, s + ": nur " + lots.size() + " Grundstücke");
            summe += lots.size();
            for (int i = 0; i < lots.size(); i++) {
                Punkt g = lots.get(i);
                int h = l.hoehe(g.x(), g.z());
                assertTrue(h == StadtLayout.BODEN || h == StadtLayout.OBEN, s + ": Grundstück auf Höhe " + h);
                for (int dz = -StadtLayout.GRUND_RAND; dz <= StadtLayout.GRUND_RAND; dz++) {
                    for (int dx = -StadtLayout.GRUND_RAND; dx <= StadtLayout.GRUND_RAND; dx++) {
                        assertEquals(StadtLayout.Feld.GRAS, l.feld(g.x() + dx, g.z() + dz), s + ": Grundstück nicht auf Gras");
                        assertEquals(h, l.hoehe(g.x() + dx, g.z() + dz), s + ": Grundstück nicht eben");
                        assertEquals(i, l.grundstueckBei(g.x() + dx, g.z() + dz));
                    }
                }
                assertTrue(Math.hypot(g.x() - l.haus().x(), g.z() - l.haus().z()) >= 17, s + ": zu nah am Haus");
                for (int j = 0; j < i; j++) assertTrue(lots.get(j).abstand(g.x(), g.z()) >= 15, s + ": Grundstücke zu eng");
                for (StadtLayout.Baum b : l.baeume()) {
                    assertTrue(Math.abs(b.x() - g.x()) > StadtLayout.GRUND_RAND + 1
                            || Math.abs(b.z() - g.z()) > StadtLayout.GRUND_RAND + 1, s + ": Baum auf dem Grundstück");
                }
                assertFalse(l.begehbar(g.x(), g.z()), s + ": durchs Haus laufen?");
                Punkt tuer = l.grundstueckTuer(i);
                assertTrue(l.begehbar(tuer.x(), tuer.z()), s + ": vor der Tür nicht begehbar");
            }
        }
        assertTrue(summe >= SEEDS.length * 5.5, "im Schnitt zu wenige Grundstücke: " + summe);
    }

    @Test
    void neighboursReachEveryImportantPlace() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Wege w = new Wege(l);
            String s = "Seed " + seed;
            List<Punkt> ziele = new ArrayList<>();
            ziele.add(new Punkt(l.hausTuer().x(), l.hausTuer().z()));
            ziele.add(l.ankunft());
            for (int i = 0; i < l.grundstuecke().size(); i++) ziele.add(l.grundstueckTuer(i));
            Punkt platz = w.naechstesFeld(new Punkt(0, l.platz().z() + 5), Wege.Hindernis.KEINS, 3);
            for (Punkt z : ziele) {
                assertTrue(w.erreichbar(platz, z), s + ": " + z + " ist vom Platz aus nicht erreichbar");
            }
            for (Wege.Ort ort : Wege.Ort.values()) {
                assertFalse(w.orte(ort).isEmpty(), s + ": kein Ort " + ort);
                assertTrue(w.zufallsOrt(ort, platz, new SplittableRandom(seed)).isPresent(), s + ": " + ort + " unerreichbar");
            }
        }
    }

    @Test
    void pathsAreWalkableAndSmooth() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Wege w = new Wege(l);
            SplittableRandom r = new SplittableRandom(seed);
            Punkt von = l.grundstueckTuer(0);
            for (int k = 0; k < 12; k++) {
                Wege.Ort ort = Wege.Ort.values()[k % Wege.Ort.values().length];
                Punkt nach = w.zufallsOrt(ort, von, r).orElseThrow();
                List<Punkt> weg = w.suchen(von, nach, Wege.Hindernis.KEINS);
                assertFalse(weg.isEmpty(), "Seed " + seed + ": kein Weg von " + von + " nach " + nach);
                assertEquals(von, weg.getFirst());
                assertEquals(nach, weg.getLast());
                for (int i = 1; i < weg.size(); i++) {
                    assertTrue(w.sicht(weg.get(i - 1), weg.get(i), Wege.Hindernis.KEINS), "Seed " + seed + ": Abschnitt blockiert");
                }
                von = nach;
            }
        }
    }

    /** Zwei Nachbarn sollen nie auf demselben Fleck stehen, auch nicht auf dem schmalen Bahnsteig. */
    @Test
    void neighboursKeepADistance() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Wege w = new Wege(l);
            SplittableRandom r = new SplittableRandom(seed);
            Punkt von = l.grundstueckTuer(0);
            for (Wege.Ort ort : Wege.Ort.values()) {
                Punkt erster = w.zufallsOrt(ort, von, r).orElseThrow();
                assertEquals(erster, w.mitAbstand(erster, List.of(), Wege.Hindernis.KEINS));
                List<Punkt> da = new ArrayList<>(List.of(erster));
                for (int i = 0; i < 4; i++) {
                    Punkt p = w.mitAbstand(erster, da, Wege.Hindernis.KEINS);
                    String s = "Seed " + seed + ", " + ort + ": " + p + " neben " + da;
                    assertTrue(w.erreichbar(von, p), s);
                    for (Punkt b : da) assertTrue(Math.max(Math.abs(b.x() - p.x()), Math.abs(b.z() - p.z())) >= 2, s);
                    assertTrue(erster.abstand(p.x(), p.z()) <= 9, s + " ist zu weit weg");
                    da.add(p);
                }
            }
            // ein Ziel im Haus: gemeint ist das Feld davor, auf dem man wirklich ankommt
            Punkt haus = l.grundstuecke().getFirst();
            Punkt davor = w.naechstesFeld(haus, Wege.Hindernis.KEINS, 6);
            Punkt p = w.mitAbstand(haus, List.of(davor), Wege.Hindernis.KEINS);
            assertTrue(l.begehbar(p.x(), p.z()) && !p.equals(davor), "Seed " + seed + ": " + p);
        }
    }

    /** Ist rundherum alles voll, bleibt es beim gewünschten Ziel. */
    @Test
    void aFullPlaceStaysTheTarget() {
        StadtLayout l = StadtLayout.erzeugen(42);
        Wege w = new Wege(l);
        Punkt p = w.orte(Wege.Ort.PLATZ).getFirst();
        List<Punkt> alle = new ArrayList<>();
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) alle.add(new Punkt(p.x() + dx, p.z() + dz));
        assertEquals(p, w.mitAbstand(p, alle, Wege.Hindernis.KEINS));
    }

    @Test
    void obstaclesAreWalkedAround() {
        StadtLayout l = StadtLayout.erzeugen(42);
        Wege w = new Wege(l);
        Punkt a = l.grundstueckTuer(0);
        Punkt b = l.grundstueckTuer(1);
        List<Punkt> frei = w.suchen(a, b, Wege.Hindernis.KEINS);
        assertFalse(frei.isEmpty());
        // eine Mauer quer über den geraden Weg: der neue Weg darf sie nirgends berühren
        Punkt mitte = frei.get(frei.size() / 2);
        Wege.Hindernis mauer = (x, z) -> Math.abs(x - mitte.x()) <= 3 && Math.abs(z - mitte.z()) <= 3
                && !(Math.abs(a.x() - x) <= 1 && Math.abs(a.z() - z) <= 1) && !(Math.abs(b.x() - x) <= 1 && Math.abs(b.z() - z) <= 1);
        List<Punkt> umweg = w.suchen(a, b, mauer);
        assertFalse(umweg.isEmpty());
        for (int i = 1; i < umweg.size(); i++) assertTrue(w.sicht(umweg.get(i - 1), umweg.get(i), mauer));
        assertTrue(w.suchen(a, new Punkt(0, 300), Wege.Hindernis.KEINS).isEmpty(), "Ziel außerhalb");
    }
}
