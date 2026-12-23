package dev.pfotenhain.musik;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wind und Vögel gehen nicht bei jedem Sprung unter der Dachkante an und aus. */
class FreiluftTest {

    @Test
    void dieErsteMessungGiltSofort() {
        assertTrue(new Freiluft().messen(15, 0));
        assertFalse(new Freiluft().messen(4, 0));
        assertTrue(new Freiluft().messen(11, 0), "wie bisher: über zehn ist draußen");
        assertFalse(new Freiluft().messen(10, 0));
    }

    @Test
    void einSprungUnterDerDachkanteAendertNichts() {
        Freiluft f = new Freiluft();
        assertTrue(f.messen(13, 0));
        for (int s = 1; s <= 30; s++) assertTrue(f.messen(s % 2 == 0 ? 13 : 8, s * 1000L), "Sekunde " + s);
        for (int s = 31; s <= 60; s++) assertTrue(f.messen(10 + s % 2, s * 1000L), "um die Grenze herum bleibt es, wie es war");
    }

    @Test
    void werWirklichHineingehtHoertDieVoegelBaldNichtMehr() {
        Freiluft f = new Freiluft();
        assertTrue(f.messen(15, 0));
        assertTrue(f.messen(5, 1000), "noch nicht");
        assertTrue(f.messen(5, 2000));
        assertFalse(f.messen(5, 3000), "nach zwei Sekunden unter dem Dach");
        assertFalse(f.messen(14, 4000));
        assertFalse(f.messen(14, 5000));
        assertTrue(f.messen(14, 6000), "und wieder draußen");
    }

    @Test
    void nachEinerReiseZaehltDerNeueOrtGleich() {
        Freiluft f = new Freiluft();
        assertTrue(f.messen(15, 0));
        f.vergessen();
        assertFalse(f.messen(3, 50));
    }
}
