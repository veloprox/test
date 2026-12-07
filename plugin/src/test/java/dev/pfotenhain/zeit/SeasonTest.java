package dev.pfotenhain.zeit;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonTest {

    @Test
    void meteorologicalSeasons() {
        assertEquals(Season.WINTER, Season.of(LocalDate.of(2026, 12, 7), false));
        assertEquals(Season.WINTER, Season.of(LocalDate.of(2027, 2, 28), false));
        assertEquals(Season.FRUEHLING, Season.of(LocalDate.of(2027, 3, 1), false));
        assertEquals(Season.SOMMER, Season.of(LocalDate.of(2027, 7, 15), false));
        assertEquals(Season.HERBST, Season.of(LocalDate.of(2027, 10, 31), false));
    }

    @Test
    void southernHemisphereIsShiftedByHalfAYear() {
        assertEquals(Season.SOMMER, Season.of(LocalDate.of(2026, 12, 7), true));
        assertEquals(Season.HERBST, Season.of(LocalDate.of(2027, 4, 2), true));
        assertTrue(Season.cherryBlossom(LocalDate.of(2027, 10, 3), true));
        assertFalse(Season.cherryBlossom(LocalDate.of(2027, 4, 3), true));
    }

    @Test
    void cherryBlossomFirstTenDaysOfApril() {
        assertFalse(Season.cherryBlossom(LocalDate.of(2027, 3, 31), false));
        assertTrue(Season.cherryBlossom(LocalDate.of(2027, 4, 1), false));
        assertTrue(Season.cherryBlossom(LocalDate.of(2027, 4, 10), false));
        assertFalse(Season.cherryBlossom(LocalDate.of(2027, 4, 11), false));
        assertEquals("stadt_kirschbluete", Season.biomeFor(LocalDate.of(2027, 4, 5), false));
        assertEquals("stadt_fruehling", Season.biomeFor(LocalDate.of(2027, 4, 20), false));
    }
}
