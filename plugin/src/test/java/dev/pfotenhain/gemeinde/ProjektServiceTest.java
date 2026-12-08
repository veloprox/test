package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.Parzellen;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die rechnerischen Hilfen der Bauprojekte: Blickrichtung, Fortschritt, Stiftertafel, Wegweiser. */
class ProjektServiceTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 8);

    @Test
    void theFrontFacesWhoeverStakesItOut() {
        Map<String, int[]> himmel = Map.of("Süden", new int[]{0, 1}, "Westen", new int[]{-1, 0},
                "Norden", new int[]{0, -1}, "Osten", new int[]{1, 0});
        for (int yaw = -180; yaw <= 180; yaw += 15) {
            if (Math.floorMod(yaw, 90) == 45) continue;
            int d = ProjektService.drehung(yaw);
            // Minecraft: yaw 0 schaut nach Süden (+z), 90 nach Westen (-x)
            double bx = -Math.sin(Math.toRadians(yaw));
            double bz = Math.cos(Math.toRadians(yaw));
            int[] vorne = Bauplatz.richtung(d);
            assertTrue(vorne[0] * bx + vorne[1] * bz < -0.7, "Blick " + yaw + "°: Vorderseite zeigt zur Gründer:in");
            assertArrayEquals(vorne, himmel.get(ProjektService.vorne(d)), "Name der Richtung bei " + yaw + "°");
        }
        assertEquals(0, ProjektService.drehung(180), "nach Norden schauen: ungedreht");
    }

    @Test
    void progressBarHasTenSteps() {
        assertEquals("□□□□□□□□□□", ProjektService.balken(0, 1000));
        assertEquals("■■■■■□□□□□", ProjektService.balken(500, 1000));
        assertEquals("■■■■■■■■■□", ProjektService.balken(999, 1000), "erst ganz voll, wenn alles da ist");
        assertEquals("■■■■■■■■■■", ProjektService.balken(1000, 1000));
        assertEquals("■■■■■■■■■■", ProjektService.balken(5000, 1000));
        assertEquals("■■■■■■■■■■", ProjektService.balken(0, 0));
    }

    @Test
    void donorPlaqueNamesTheBiggestDonors() {
        Stadt s = new Stadt(UUID.randomUUID(), "Fuchs_42", "Fuchshain", new Parzellen.Zelle(1, 0), TAG, Stadt.Tor.OFFEN,
                "cherry", "birch");
        Bauwerk b = Bauwerk.baustelle(1, "brunnen", 0, 64, 0, 0, 100_000, TAG);
        assertEquals(List.of("✿ Gestiftet von", "allen aus", "Fuchshain"), ProjektService.stifter(s, b));
        b = b.mitSpende(UUID.randomUUID(), "Fuchs_42", 100, TAG).mitSpende(UUID.randomUUID(), "Dachs", 900, TAG);
        assertEquals(List.of("✿ Gestiftet von", "Dachs", "Fuchs_42"), ProjektService.stifter(s, b));
        b = b.mitSpende(UUID.randomUUID(), "Igel", 50, TAG).mitSpende(UUID.randomUUID(), "Maus", 5000, TAG);
        assertEquals(List.of("✿ Gestiftet von", "Maus", "Dachs", "und 2 weiteren"), ProjektService.stifter(s, b));
        assertTrue(ProjektService.stifter(s, b).size() <= 4, "ein Schild hat vier Zeilen");
    }

    @Test
    void signpostArrowsAreSeenByTheReader() {
        // wer nach Norden schaut (fz = -1): Norden ist vorn, Osten rechts
        assertEquals("Platz ↑ 20 m", ProjektService.ziel("Platz", 0, -20, 0, -1));
        assertEquals("Platz → 20 m", ProjektService.ziel("Platz", 20, 0, 0, -1));
        assertEquals("Platz ← 20 m", ProjektService.ziel("Platz", -20, 0, 0, -1));
        assertEquals("Platz ↓ 20 m", ProjektService.ziel("Platz", 0, 20, 0, -1));
        // wer nach Osten schaut: Süden ist rechts
        assertEquals("Strand → 30 m", ProjektService.ziel("Strand", 0, 30, 1, 0));
        assertEquals("Haus · hier", ProjektService.ziel("Haus", 1, 1, 0, -1));
    }

    @Test
    void signpostLinesFitOnASignEverywhere() {
        for (long seed : new long[]{1L, 42L, -7L}) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            for (int z = StadtLayout.NORD + 2; z < StadtLayout.GRENZE; z += 13) {
                for (int x = -StadtLayout.HALB + 2; x < StadtLayout.HALB; x += 13) {
                    StadtLayout.Punkt strand = ProjektService.strand(l, x, z);
                    assertEquals(StadtLayout.Feld.SAND, l.feld(strand.x(), strand.z()), "trockener Strand");
                    assertEquals(0, l.wasser(strand.x(), strand.z()), "trockener Strand");
                    for (int[] blick : new int[][]{{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) {
                        List<String> zeilen = ProjektService.wegweiser(l, x, z, blick, null);
                        assertEquals(4, zeilen.size());
                        for (String zeile : zeilen) assertTrue(zeile.length() <= 15, "zu lang fürs Schild: " + zeile);
                    }
                }
            }
            // Ein Wegweiser am Platz, der nach Süden schaut: Wer ihn liest, hat den Strand im Rücken.
            List<String> amPlatz = ProjektService.wegweiser(l, l.platz().x(), l.platz().z() + 12, new int[]{0, 1}, null);
            assertTrue(amPlatz.get(2).startsWith("Strand ↓"), "Seed " + seed + ": " + amPlatz);
            assertTrue(amPlatz.get(0).startsWith("Bahnhof ↑"), "Seed " + seed + ": " + amPlatz);
        }
    }

    @Test
    void miraHasATipForEveryCategory() {
        for (Stadtbericht.Kategorie k : Stadtbericht.Kategorie.values()) {
            String tipp = TafelService.tipp(k);
            assertFalse(tipp.isBlank(), k.id());
            assertTrue(tipp.endsWith("!"), tipp);
        }
    }
}
