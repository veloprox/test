package dev.pfotenhain.obst;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObstplanTest {

    private static final LocalDate TAG = LocalDate.of(2026, 5, 1);

    @Test
    void waechstInFuenfTagenZumObstbaum() {
        assertEquals(0, Obstplan.stufe(TAG, TAG));
        assertEquals(1, Obstplan.stufe(TAG, TAG.plusDays(1)));
        assertEquals(1, Obstplan.stufe(TAG, TAG.plusDays(2)));
        assertEquals(2, Obstplan.stufe(TAG, TAG.plusDays(3)));
        assertEquals(Obstplan.OBSTBAUM, Obstplan.stufe(TAG, TAG.plusDays(5)));
        assertEquals(Obstplan.OBSTBAUM, Obstplan.stufe(TAG, TAG.plusDays(500)));
        assertEquals(0, Obstplan.stufe(TAG, TAG.minusDays(3)), "Uhr zurückgestellt: bleibt ein Setzling");
        assertEquals(5, Obstplan.tageBisObst(TAG, TAG));
        assertEquals(1, Obstplan.tageBisObst(TAG, TAG.plusDays(4)));
        assertEquals(0, Obstplan.tageBisObst(TAG, TAG.plusDays(9)));
    }

    @Test
    void setzlingIstEinBlockUndDerBaumBleibtInSeinemRahmen() {
        for (Sorte s : Sorte.values()) {
            assertEquals(Map.of(new Obstplan.Pos(0, 0, 0), Obstplan.SETZLING), Obstplan.bloecke(s, 0, 7));
            int vorher = 1;
            for (int stufe = 1; stufe < Obstplan.STUFEN; stufe++) {
                for (long v = 0; v < 50; v++) {
                    Map<Obstplan.Pos, String> b = Obstplan.bloecke(s, stufe, v * 7919);
                    assertEquals(Obstplan.stamm(s), b.get(new Obstplan.Pos(0, 0, 0)), s + " Stamm");
                    for (Obstplan.Pos p : b.keySet()) {
                        assertTrue(Math.abs(p.x()) <= Obstplan.RADIUS && Math.abs(p.z()) <= Obstplan.RADIUS, s + " " + p);
                        assertTrue(p.y() >= 0 && p.y() <= Obstplan.HOEHE, s + " " + p);
                    }
                    assertTrue(b.containsValue(Obstplan.laub(s)), s + " hat Laub");
                }
                int groesse = Obstplan.bloecke(s, stufe, 1).size();
                assertTrue(groesse > vorher, s + " wächst mit jeder Stufe: " + stufe);
                vorher = groesse;
            }
        }
    }

    @Test
    void jederBaumFranstEinWenigAndersAusAberImmerGleich() {
        for (Sorte s : Sorte.values()) {
            assertEquals(Obstplan.bloecke(s, Obstplan.OBSTBAUM, 42), Obstplan.bloecke(s, Obstplan.OBSTBAUM, 42));
            Set<Map<Obstplan.Pos, String>> formen = new HashSet<>();
            for (long v = 0; v < 20; v++) formen.add(Obstplan.bloecke(s, Obstplan.OBSTBAUM, Obstplan.variante((int) v, 64, (int) (v * 3))));
            assertTrue(formen.size() > 5, s + ": " + formen.size() + " Formen");
        }
        assertNotEquals(Obstplan.bloecke(Sorte.APFEL, Obstplan.OBSTBAUM, 1).keySet(),
                Obstplan.bloecke(Sorte.BIRNE, Obstplan.OBSTBAUM, 1).keySet(), "jede Sorte hat ihre Krone");
    }

    @Test
    void fruechteHaengenFreiUnterDemLaub() {
        for (Sorte s : Sorte.values()) {
            for (long v = 0; v < 300; v++) {
                long variante = Obstplan.variante((int) v * 13, 70, (int) -v);
                Map<Obstplan.Pos, String> b = Obstplan.bloecke(s, Obstplan.OBSTBAUM, variante);
                List<Obstplan.Platz> plaetze = Obstplan.fruchtplaetze(s, variante);
                assertEquals(Obstplan.FRUECHTE, plaetze.size(), s + " " + v);
                assertEquals(plaetze, Obstplan.fruchtplaetze(s, variante), "immer dieselben Plätze");
                Set<Obstplan.Pos> blaetter = new HashSet<>();
                for (Obstplan.Platz p : plaetze) {
                    Obstplan.Pos blatt = new Obstplan.Pos((int) Math.floor(p.x()), (int) Math.round(p.y() + 0.3), (int) Math.floor(p.z()));
                    assertEquals(Obstplan.laub(s), b.get(blatt), s + " " + v + ": über der Frucht hängt Laub");
                    assertFalse(b.containsKey(new Obstplan.Pos(blatt.x(), blatt.y() - 1, blatt.z())), "darunter ist Luft");
                    assertFalse(blatt.x() == 0 && blatt.z() == 0, "nicht am Stamm");
                    assertTrue(blaetter.add(blatt), "jede Frucht an ihrem eigenen Blatt");
                }
            }
        }
    }

    @Test
    void heimatfruchtIstFestUndAlleSortenKommenVor() {
        Set<Sorte> gesehen = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            assertEquals(Sorte.heimat(seed), Sorte.heimat(seed));
            gesehen.add(Sorte.heimat(seed * 0x9E3779B97F4A7C15L));
        }
        assertEquals(Set.of(Sorte.values()), gesehen);
        for (Sorte s : Sorte.values()) assertEquals(s, Sorte.von(s.id()).orElseThrow());
        assertTrue(Sorte.von("banane").isEmpty());
    }
}
