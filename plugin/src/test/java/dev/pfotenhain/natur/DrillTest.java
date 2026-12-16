package dev.pfotenhain.natur;

import dev.pfotenhain.item.Genus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Der Drill als Rechnung: Wer in Ruhe einholt und beim Ziehen wartet, verliert keinen Fisch. */
class DrillTest {

    private static Kreatur fisch(int seltenheit, int minCm, int maxCm) {
        return new Kreatur("x", "Testfisch", Genus.M, Kreatur.Art.FISCH, Kreatur.Ort.FLUSS, 0b1_1111_1111_1110,
                List.of(), Kreatur.Wetter.ALLE, minCm, maxCm, 100, seltenheit, "Blubb.", false);
    }

    /** Spielt einen Drill durch: geduldig = nur in Ruhe einholen, sonst bei jeder Gelegenheit. */
    private static Drill spielen(double staerke, long seed, boolean geduldig) {
        Random r = new Random(seed);
        Drill d = new Drill(staerke, r);
        for (int t = 0; t < Drill.ZEIT_GRENZE + 5 && d.stand() == Drill.Stand.LAEUFT; t++) {
            d.tick(r);
            if (!geduldig || d.phase() == Drill.Phase.RUHIG) d.einholen();
        }
        return d;
    }

    @Test
    void werInRuheEinholtVerliertKeinenFisch() {
        for (double staerke : new double[] {0, 0.3, 0.6, 1}) {
            for (long seed = 1; seed <= 60; seed++) {
                Drill d = spielen(staerke, seed, true);
                assertEquals(Drill.Stand.GEFANGEN, d.stand(), "Stärke " + staerke + ", Seed " + seed);
                assertTrue(d.spannung() < 1, "die Schnur blieb heil");
            }
        }
    }

    @Test
    void werBeimZiehenWeiterkurbeltReisstDieSchnur() {
        for (long seed = 1; seed <= 60; seed++) {
            Drill d = spielen(1, seed, false);
            assertEquals(Drill.Stand.ENTKOMMEN, d.stand(), "Seed " + seed);
            assertEquals(1.0, d.spannung(), 1e-9, "gerissen, nicht davongeschwommen");
        }
        int gerissen = 0;
        for (long seed = 1; seed <= 60; seed++) {
            if (spielen(0.5, seed, false).stand() == Drill.Stand.ENTKOMMEN) gerissen++;
        }
        assertTrue(gerissen >= 50, "auch ein mittlerer Fisch reißt sich meistens los: " + gerissen);
    }

    @Test
    void kleineFischeVerzeihenUngeduld() {
        int gefangen = 0;
        for (long seed = 1; seed <= 60; seed++) {
            if (spielen(0, seed, false).stand() == Drill.Stand.GEFANGEN) gefangen++;
        }
        assertTrue(gefangen >= 30, "ein kleiner, häufiger Fisch kommt oft auch so heran: " + gefangen);
    }

    @Test
    void vorJedemZugZucktEr() {
        Random r = new Random(4);
        Drill d = new Drill(0.7, r);
        Drill.Phase vorher = d.phase();
        int warnt = 0, zuege = 0;
        for (int t = 0; t < 600 && d.stand() == Drill.Stand.LAEUFT; t++) {
            d.tick(r);
            if (d.phase() == Drill.Phase.WARNT) warnt++;
            if (d.phase() != vorher) {
                if (d.phase() == Drill.Phase.ZIEHT) {
                    assertEquals(Drill.Phase.WARNT, vorher, "ein Zug kommt nie ohne Warnung");
                    assertEquals(Drill.WARNZEIT, warnt, "die Warnung dauert immer gleich lang");
                    zuege++;
                }
                if (d.phase() == Drill.Phase.WARNT) {
                    assertEquals(Drill.Phase.RUHIG, vorher);
                    warnt = 1;
                }
                vorher = d.phase();
            }
        }
        assertTrue(zuege >= 3, "ohne Einholen zieht er immer wieder: " + zuege);
        assertEquals(zuege, d.zuege());
    }

    @Test
    void erWirdMuedeRuhtLaengerUndZiehtKuerzer() {
        // über viele Drills gemittelt: die Pause nach dem ersten und nach dem vierten Zug, und die Züge selbst
        double ruheFrueh = 0, ruheSpaet = 0, zugFrueh = 0, zugSpaet = 0;
        int n = 0;
        for (long seed = 1; seed <= 40; seed++) {
            Random r = new Random(seed);
            Drill d = new Drill(0.5, r);
            java.util.List<Integer> ruhe = new java.util.ArrayList<>(), zug = new java.util.ArrayList<>();
            int lauf = 0;
            Drill.Phase vorher = d.phase();
            for (int t = 0; t < Drill.ZEIT_GRENZE && d.stand() == Drill.Stand.LAEUFT; t++) {
                d.tick(r);
                if (d.phase() == vorher) {
                    lauf++;
                    continue;
                }
                if (vorher == Drill.Phase.RUHIG && d.zuege() > 0) ruhe.add(lauf);
                if (vorher == Drill.Phase.ZIEHT) zug.add(lauf);
                vorher = d.phase();
                lauf = 1;
            }
            if (ruhe.size() < 4 || zug.size() < 4) continue;
            ruheFrueh += ruhe.get(0);
            ruheSpaet += ruhe.get(3);
            zugFrueh += zug.get(0);
            zugSpaet += zug.get(3);
            n++;
        }
        assertTrue(n >= 30, "genug lange Drills: " + n);
        assertTrue(ruheSpaet / n > ruheFrueh / n * 1.15, "müde ruht er länger: " + ruheFrueh / n + " → " + ruheSpaet / n);
        assertTrue(zugSpaet / n < zugFrueh / n * 0.9, "und zieht kürzer: " + zugFrueh / n + " → " + zugSpaet / n);
    }

    @Test
    void kraeftigeFischeBrauchenMehrKlicks() {
        Random r = new Random(1);
        assertEquals(7, new Drill(0, r).klicks());
        assertEquals(16, new Drill(1, r).klicks());
        int vorher = 0;
        for (double s = 0; s <= 1.0001; s += 0.1) {
            int k = new Drill(s, r).klicks();
            assertTrue(k >= vorher, "mehr Kraft, mehr Klicks");
            vorher = k;
        }
    }

    @Test
    void klicksZaehlenNurMitAbstand() {
        Random r = new Random(2);
        Drill d = new Drill(0.2, r);
        d.tick(r);
        assertTrue(d.einholen());
        assertFalse(d.einholen(), "zweimal im selben Tick zählt nur einmal");
        d.tick(r);
        assertFalse(d.einholen());
        for (int i = 1; i < Drill.KLICK_ABSTAND; i++) d.tick(r);
        assertTrue(d.einholen());
    }

    @Test
    void werNieEinholtDemReisstErSichLos() {
        Random r = new Random(3);
        Drill d = new Drill(0.4, r);
        for (int t = 0; t < Drill.ZEIT_GRENZE; t++) d.tick(r);
        assertEquals(Drill.Stand.ENTKOMMEN, d.stand());
        assertTrue(d.spannung() < 1, "die Schnur ist nicht gerissen, er hat sich losgemacht");
        assertFalse(d.einholen(), "vorbei ist vorbei");
    }

    @Test
    void seltenUndGrossIstStark() {
        double klein = Drill.staerke(fisch(80, 10, 50), 10);
        double gross = Drill.staerke(fisch(80, 10, 50), 50);
        double selten = Drill.staerke(fisch(2, 10, 50), 10);
        assertTrue(gross > klein);
        assertTrue(selten > klein);
        assertTrue(Drill.staerke(fisch(1, 10, 50), 50) <= 1);
        assertTrue(Drill.staerke(fisch(100, 10, 50), 10) >= 0);
        assertEquals(Drill.staerke(fisch(50, 30, 30), 30), 0.6 * 0.5 + 0.4 * 0.5, 1e-9, "ohne Spanne: mittelgroß");
    }
}
