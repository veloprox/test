package dev.pfotenhain.natur;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Der Weg eines Fischs zum Köder: Er beginnt am Start, hält kurz inne und endet unter dem Schwimmer. */
class FischwegTest {

    @Test
    void beginntAmStartUndEndetAmZiel() {
        Fischweg w = new Fischweg(4, 62.4, -3, 0.2, 62.4, 0.1, 0.8, 0.08, 12);
        Fischweg.Punkt a = w.bei(0), b = w.bei(w.dauer()), danach = w.bei(w.dauer() + 40);
        assertEquals(4, a.x(), 1e-9);
        assertEquals(-3, a.z(), 1e-9);
        assertEquals(0.2, b.x(), 1e-9);
        assertEquals(0.1, b.z(), 1e-9);
        assertEquals(62.4, b.y(), 1e-9);
        assertEquals(b, danach, "nach dem Ende bleibt er am Ziel");
    }

    @Test
    void erHaeltKurzVorDemZielInne() {
        Fischweg w = new Fischweg(0, 60, 5, 0, 60, 0, 0, 0.08, 15);
        int ruhe = 0;
        Fischweg.Punkt erster = null;
        for (int t = 0; t <= w.dauer(); t++) {
            Fischweg.Punkt p = w.bei(t);
            if (!p.ruht()) continue;
            ruhe++;
            if (erster == null) erster = p;
            assertEquals(erster.z(), p.z(), 1e-9, "beim Innehalten bewegt er sich nicht");
        }
        assertEquals(15, ruhe);
        double rest = Math.abs(erster.z());
        assertTrue(rest > 0.5 && rest < 2, "er hält ein Stück vor dem Köder: " + rest);
    }

    @Test
    void erKommtImmerNaeherUndSchautZumZiel() {
        Fischweg w = new Fischweg(0, 60, 5, 0, 60, 0, 0, 0.09, 8);
        double vorher = Double.MAX_VALUE;
        for (int t = 0; t <= w.dauer(); t++) {
            Fischweg.Punkt p = w.bei(t);
            double abstand = Math.hypot(p.x(), p.z());
            assertTrue(abstand <= vorher + 1e-9, "nie zurück: Tick " + t);
            vorher = abstand;
            // von Süden nach Norden: Blick nach Norden (Gier 180)
            assertEquals(180, Math.abs(p.gier()), 0.5, "Tick " + t);
        }
    }

    @Test
    void imBogenZurSeite() {
        Fischweg gerade = new Fischweg(0, 60, 4, 0, 60, 0, 0, 0.08, 0);
        Fischweg links = new Fischweg(0, 60, 4, 0, 60, 0, 1, 0.08, 0);
        Fischweg rechts = new Fischweg(0, 60, 4, 0, 60, 0, -1, 0.08, 0);
        double maxGerade = 0, maxLinks = 0, minRechts = 0;
        for (int t = 0; t <= links.dauer(); t++) {
            maxGerade = Math.max(maxGerade, Math.abs(gerade.bei(t).x()));
            maxLinks = Math.max(maxLinks, links.bei(t).x());
            minRechts = Math.min(minRechts, rechts.bei(t).x());
        }
        assertEquals(0, maxGerade, 1e-9);
        assertTrue(maxLinks > 0.3, "biegt zur einen Seite aus: " + maxLinks);
        assertTrue(minRechts < -0.3, "und mit anderem Vorzeichen zur anderen: " + minRechts);
        assertFalse(links.bei(links.dauer() / 2).ruht());
    }

    @Test
    void weiterUndLangsamerDauertLaenger() {
        Fischweg kurz = new Fischweg(0, 60, 2.5, 0, 60, 0, 0, 0.08, 10);
        Fischweg lang = new Fischweg(0, 60, 5, 0, 60, 0, 0, 0.08, 10);
        Fischweg langsam = new Fischweg(0, 60, 2.5, 0, 60, 0, 0, 0.04, 10);
        Fischweg ohnePause = new Fischweg(0, 60, 2.5, 0, 60, 0, 0, 0.08, 0);
        assertTrue(lang.dauer() > kurz.dauer());
        assertTrue(langsam.dauer() > kurz.dauer());
        assertEquals(kurz.dauer() - 10, ohnePause.dauer());
        // ein Fisch braucht für 2,5 bis 5 Blöcke ein paar Sekunden, keine halbe Minute
        assertTrue(kurz.dauer() >= 30 && lang.dauer() <= 140, kurz.dauer() + " / " + lang.dauer());
    }

    @Test
    void auchOhneStreckeEinSinnvollerBlick() {
        Fischweg w = new Fischweg(1, 60, 1, 1, 60, 1, 0, 0.05, 3);
        Fischweg.Punkt p = w.bei(2);
        assertEquals(1, p.x(), 1e-9);
        assertTrue(Float.isFinite(p.gier()));
    }
}
