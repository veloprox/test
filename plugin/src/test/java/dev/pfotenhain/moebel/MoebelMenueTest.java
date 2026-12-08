package dev.pfotenhain.moebel;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rechnungen hinter Momos Katalog: Preise, Mengen und wie die Möbel im Menü stehen. */
class MoebelMenueTest {

    @Test
    void jedeReiheStehtMittigImMenue() {
        for (int n = 1; n <= 7; n++) {
            List<Integer> spalten = new ArrayList<>();
            for (int i = 0; i < n; i++) spalten.add(MoebelMenue.spalte(i, n));
            for (int i = 0; i < n; i++) {
                int s = spalten.get(i);
                assertTrue(s >= 1 && s <= 7, n + " Möbel: Spalte " + s + " liegt außerhalb");
                if (i > 0) assertTrue(s > spalten.get(i - 1), n + " Möbel: Spalten steigen");
            }
            int links = spalten.getFirst();
            int rechts = 8 - spalten.getLast();
            assertTrue(Math.abs(links - rechts) <= 1, n + " Möbel: " + spalten);
        }
        assertEquals(List.of(1, 3, 5, 7), List.of(MoebelMenue.spalte(0, 4), MoebelMenue.spalte(1, 4),
                MoebelMenue.spalte(2, 4), MoebelMenue.spalte(3, 4)));
        assertEquals(4, MoebelMenue.spalte(0, 1));
    }

    @Test
    void preiseUndMengen() {
        Moebel stuhl = MoebelKatalogTest.moebel(Moebel.Typ.BODEN, List.of(new Moebel.Zelle(new Raster.Pos(0, 0, 0), true,
                new Moebel.Box(0, 0, 0, 16, 16, 16), 0, List.of("a", "b", "c", "d"), List.of("a", "b", "c", "d"))), List.of(), 0);
        assertEquals(100, MoebelMenue.preis(stuhl, 1, 0));
        assertEquals(450, MoebelMenue.preis(stuhl, 4, 50), "Porto nur einmal pro Paket");
        int vorher = 0;
        for (int n : MoebelMenue.MENGEN) {
            assertTrue(n > vorher && n <= 16, "Mengen steigen und passen in einen Stapel");
            vorher = n;
        }
    }
}
