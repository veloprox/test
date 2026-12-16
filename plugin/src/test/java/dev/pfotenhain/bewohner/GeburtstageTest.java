package dev.pfotenhain.bewohner;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.MonthDay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeburtstageTest {

    @Test
    void daysUntilTheNextBirthday() {
        LocalDate heute = LocalDate.of(2026, 12, 16);
        assertEquals(0, Geburtstage.tageBis(MonthDay.of(12, 16), heute));
        assertEquals(1, Geburtstage.tageBis(MonthDay.of(12, 17), heute));
        assertEquals(16, Geburtstage.tageBis(MonthDay.of(1, 1), heute), "über Silvester hinweg");
        assertEquals(364, Geburtstage.tageBis(MonthDay.of(12, 15), heute));
        // 29. Februar: 2027 ist kein Schaltjahr, gefeiert wird am 28.
        assertEquals(74, Geburtstage.tageBis(MonthDay.of(2, 29), heute));
        assertEquals(LocalDate.of(2027, 2, 28), heute.plusDays(74));
        assertEquals(0, Geburtstage.tageBis(MonthDay.of(2, 29), LocalDate.of(2028, 2, 29)));
        assertEquals(364, Geburtstage.tageBis(MonthDay.of(2, 29), LocalDate.of(2028, 3, 1)), "nächstes Mal am 28.2.2029");
    }

    @Test
    void neighboursTellTheirOwnBirthdayOnceTheyKnowYou() {
        int bekannte = Freundschaft.AB[1];
        assertFalse(Geburtstage.selbstErzaehlen(false, bekannte - 1, 0, 0), "Fremden erzählt man nichts");
        assertFalse(Geburtstage.selbstErzaehlen(true, 100, 0, 0), "schon bekannt");
        assertTrue(Geburtstage.selbstErzaehlen(false, bekannte, Geburtstage.BALD, 99), "kurz davor auf jeden Fall");
        assertFalse(Geburtstage.selbstErzaehlen(false, bekannte, Geburtstage.BALD + 1, Geburtstage.SELBST_CHANCE));
        assertTrue(Geburtstage.selbstErzaehlen(false, bekannte, 200, Geburtstage.SELBST_CHANCE - 1));
    }

    @Test
    void onlyFriendsGossipAboutOtherBirthdays() {
        assertFalse(Geburtstage.tratschen(Freundschaft.AB[2] - 1, 0));
        assertTrue(Geburtstage.tratschen(Freundschaft.AB[2], 0));
        assertFalse(Geburtstage.tratschen(100, Geburtstage.TRATSCH_CHANCE));
        assertTrue(Geburtstage.tratschen(100, Geburtstage.TRATSCH_CHANCE - 1));
    }
}
