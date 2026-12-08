package dev.pfotenhain.gemeinde;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Feld;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreibgutTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 8);
    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L};
    private static final Path RES = Path.of("src", "main", "resources");

    @Test
    void driftwoodLandsOnDryBeachAndRiverbanks() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            List<Punkt> stellen = Treibgut.stellen(l);
            String s = "Seed " + seed;
            assertTrue(stellen.size() > 100, s + ": " + stellen.size() + " Stellen");
            boolean strand = false;
            boolean ufer = false;
            for (Punkt p : stellen) {
                Feld f = l.feld(p.x(), p.z());
                assertTrue(f == Feld.SAND || f == Feld.GRAS, s + ": " + p + " " + f);
                assertTrue(l.stuecke(p.x(), p.z()).isEmpty() && !l.reserviert(p.x(), p.z()), s + ": frei " + p);
                assertEquals(Bauplatz.Grund.OK, Bauplatz.lage(l, p.x(), p.z(), false), s + ": " + p);
                assertTrue(l.hoehe(p.x(), p.z()) >= StadtLayout.WASSER, s + ": trocken " + p);
                if (f == Feld.GRAS) {
                    assertTrue(Treibgut.amFluss(l, p.x(), p.z()), s + ": Wiese nur direkt am Fluss " + p);
                    ufer = true;
                } else {
                    strand = true;
                }
            }
            assertTrue(strand && ufer, s + ": am Strand und am Fluss");
        }
    }

    @Test
    void everyoneSeesTheSameDriftOnTheSameDay() {
        StadtLayout l = StadtLayout.erzeugen(42);
        List<Punkt> stellen = Treibgut.stellen(l);
        List<Treibgut> a = Treibgut.anspuelen(stellen, 42, TAG, List.of(), 8, (x, z) -> true);
        assertEquals(a, Treibgut.anspuelen(stellen, 42, TAG, List.of(), 8, (x, z) -> true));
        boolean anders = false;
        for (int d = 1; d <= 5; d++) {
            anders |= !orte(a).equals(orte(Treibgut.anspuelen(stellen, 42, TAG.plusDays(d), List.of(), 8, (x, z) -> true)));
        }
        assertTrue(anders, "jeden Tag woanders");
        assertNotEquals(orte(a), orte(Treibgut.anspuelen(stellen, 43, TAG, List.of(), 8, (x, z) -> true)), "jede Stadt anders");
    }

    private static List<Punkt> orte(List<Treibgut> liste) {
        return liste.stream().map(t -> new Punkt(t.x(), t.z())).toList();
    }

    @Test
    void piecesKeepTheirDistanceAndNeverPileUp() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            List<Punkt> stellen = Treibgut.stellen(l);
            List<Treibgut> liegend = new ArrayList<>();
            for (int d = 0; d < 40; d++) {
                LocalDate tag = TAG.plusDays(d);
                List<Treibgut> neu = Treibgut.anspuelen(stellen, seed, tag, liegend, 8, (x, z) -> true);
                assertTrue(neu.size() <= 3, "höchstens drei am Tag");
                for (Treibgut t : neu) {
                    assertTrue(Treibgut.SORTEN.contains(t.item()), t.item());
                    assertEquals(tag, t.tag());
                }
                liegend.addAll(neu);
                assertTrue(liegend.size() <= 8, "höchstens acht liegen herum");
            }
            assertEquals(8, liegend.size(), "Seed " + seed + ": niemand sammelt, also liegt bald das Maximum");
            for (int i = 0; i < liegend.size(); i++) {
                for (int j = i + 1; j < liegend.size(); j++) {
                    Treibgut a = liegend.get(i);
                    Treibgut b = liegend.get(j);
                    assertTrue(Math.abs(a.x() - b.x()) >= Treibgut.ABSTAND || Math.abs(a.z() - b.z()) >= Treibgut.ABSTAND,
                            "Seed " + seed + ": " + a + " und " + b + " zu nah");
                }
            }
        }
    }

    @Test
    void occupiedSpotsAreSkipped() {
        List<Punkt> stellen = Treibgut.stellen(StadtLayout.erzeugen(7));
        assertEquals(List.of(), Treibgut.anspuelen(stellen, 7, TAG, List.of(), 8, (x, z) -> false));
        assertEquals(List.of(), Treibgut.anspuelen(List.of(), 7, TAG, List.of(), 8, (x, z) -> true));
        for (Treibgut t : Treibgut.anspuelen(stellen, 7, TAG, List.of(), 8, (x, z) -> x > 0)) {
            assertTrue(t.x() > 0, t.toString());
        }
    }

    @Test
    void savingAndKnownItems() {
        Treibgut t = new Treibgut(-12, 77, "stiefel", TAG);
        assertEquals(t, Treibgut.ausMap(t.alsMap()));
        assertNull(Treibgut.ausMap(Map.of("x", 1, "z", 2, "item", "dose")));
        assertNull(Treibgut.ausMap(Map.of("x", 1, "item", "dose", "tag", "2026-12-08")));
        List<String> probleme = new ArrayList<>();
        ItemCatalog katalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), probleme);
        for (String sorte : Treibgut.SORTEN) assertTrue(katalog.item(sorte).isPresent(), sorte);
    }
}
