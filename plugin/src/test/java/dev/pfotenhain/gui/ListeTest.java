package dev.pfotenhain.gui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListeTest {

    @Test
    void jederEintragHatSeinenPlatz() {
        for (int n = 0; n <= 60; n++) {
            Liste l = Liste.von(n);
            int zeigen = Math.min(n, l.kopf() ? Liste.MIT_KOPF : Liste.JE_SEITE);
            List<Integer> felder = IntStream.range(0, zeigen).map(l::feld).boxed().toList();
            assertEquals(felder.stream().sorted().distinct().toList(), felder, n + " Einträge: der Reihe nach, keiner doppelt");
            assertTrue(l.reihen() >= 3 && l.reihen() <= 6, n + " Einträge: " + l.reihen() + " Reihen");
            for (int f : felder) assertTrue(f >= (l.kopf() ? 9 : 0) && f < l.unten(), n + " Einträge: Feld " + f);
            assertEquals(9 * (l.reihen() - 1), l.unten());
        }
    }

    @Test
    void wenigeStehenMittigUndVieleOhneUeberschrift() {
        assertEquals(new Liste(0, true, 7, 1), Liste.von(0));
        assertEquals(List.of(12, 14), IntStream.range(0, 2).map(Liste.von(2)::feld).boxed().toList());
        assertEquals(1, Liste.von(9).zeilen(), "eine volle Reihe");
        assertEquals(List.of(10, 11, 12, 13, 14, 15, 16, 20, 22, 24), IntStream.range(0, 10).map(Liste.von(10)::feld).boxed().toList());
        assertEquals(9, Liste.von(15).jeReihe(), "zwei Reihen statt drei");
        assertEquals(7, Liste.von(21).jeReihe());
        assertEquals(6, Liste.von(Liste.MIT_KOPF).reihen());
        assertTrue(Liste.von(Liste.MIT_KOPF).kopf());
        Liste voll = Liste.von(Liste.MIT_KOPF + 1);
        assertFalse(voll.kopf());
        assertEquals(voll, Liste.von(200), "alle Seiten gleich");
        for (int i = 0; i < Liste.JE_SEITE; i++) assertEquals(i, voll.feld(i));
    }
}
