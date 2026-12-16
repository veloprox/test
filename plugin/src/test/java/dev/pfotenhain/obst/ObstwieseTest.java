package dev.pfotenhain.obst;

import dev.pfotenhain.gemeinde.Rathaus;
import dev.pfotenhain.gemeinde.Tafel;
import dev.pfotenhain.stadt.StadtLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Obstwiese laut Stadtplan: genug Platz, nah am Haus, nicht im Weg. */
class ObstwieseTest {

    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L, 5L, 2026L, 11L, 888L};

    private static List<StadtLayout> staedte() {
        List<StadtLayout> out = new ArrayList<>();
        for (long seed : SEEDS) {
            out.add(StadtLayout.erzeugen(seed));
            out.add(StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG));
        }
        return out;
    }

    @Test
    void jedeStadtHatPlatzFuerIhreObstwiese() {
        for (StadtLayout l : staedte()) {
            List<StadtLayout.Punkt> o = l.obstwiese();
            assertTrue(o.size() >= StadtLayout.OBSTBAEUME, l.seed() + ": nur " + o.size());
            assertEquals(o, StadtLayout.erzeugen(l.seed(), l.fassung()).obstwiese(), "immer dieselben Plätze");
            StadtLayout.Punkt h = l.haus();
            for (int i = 0; i < o.size(); i++) {
                StadtLayout.Punkt p = o.get(i);
                assertEquals(StadtLayout.Feld.GRAS, l.feld(p.x(), p.z()), l.seed() + " " + p);
                double zumHaus = Math.hypot(p.x() - h.x(), p.z() - h.z());
                assertTrue(zumHaus >= 10 && zumHaus <= 48, l.seed() + " " + p + ": " + zumHaus);
                for (int dz = -Obstplan.RADIUS; dz <= Obstplan.RADIUS; dz++) {
                    for (int dx = -Obstplan.RADIUS; dx <= Obstplan.RADIUS; dx++) {
                        assertTrue(l.grundstueckBei(p.x() + dx, p.z() + dz) < 0, l.seed() + " " + p + ": Krone über einem Grundstück");
                        assertFalse(l.reserviert(p.x() + dx, p.z() + dz), l.seed() + " " + p + ": reserviert");
                    }
                }
                for (StadtLayout.Baum b : l.baeume()) {
                    assertTrue(Math.hypot(b.x() - p.x(), b.z() - p.z()) >= 6, l.seed() + " " + p + ": Baum " + b);
                }
                for (int j = 0; j < i; j++) {
                    StadtLayout.Punkt q = o.get(j);
                    assertTrue(Math.hypot(p.x() - q.x(), p.z() - q.z()) >= 6, l.seed() + ": " + p + " und " + q);
                }
            }
        }
    }

    /** In neuen Städten kommt die Obstwiese vor Rathaus und Tafel: Sie lässt ihnen ihren besten Platz. */
    @Test
    void rathausUndTafelBekommenTrotzdemIhrenPlatz() {
        for (StadtLayout l : staedte()) {
            List<int[]> geplant = new ArrayList<>();
            int[] r = Rathaus.suchen(l, geplant);
            assertNotNull(r, l.seed() + ": Rathaus");
            geplant.addAll(Rathaus.belegung(r));
            for (int[] k : Tafel.kandidaten(l)) {
                if (Tafel.passt(l, k, geplant)) {
                    geplant.add(Tafel.flaeche(k));
                    break;
                }
            }
            long frei = l.obstwiese().stream().filter(p -> geplant.stream().noneMatch(f -> ObstService.ueberlappt(p, f))).count();
            assertTrue(frei >= StadtLayout.OBSTBAEUME, l.seed() + ": nur " + frei + " Plätze neben Rathaus und Tafel");
        }
    }
}
