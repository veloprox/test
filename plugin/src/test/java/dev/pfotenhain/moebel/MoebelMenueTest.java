package dev.pfotenhain.moebel;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rechnungen hinter Momos Katalog: Preise und Mengen. */
class MoebelMenueTest {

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
