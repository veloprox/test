package dev.pfotenhain.stadt;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StadtTest {

    private static final UUID BESITZER = UUID.randomUUID();
    private static final UUID FREUND = UUID.randomUUID();
    private static final UUID GAST = UUID.randomUUID();

    private static Stadt stadt(Stadt.Tor tor) {
        return new Stadt(BESITZER, "Fuchs_42", "Fuchshain", new Parzellen.Zelle(1, 0), LocalDate.of(2026, 12, 8),
                tor, "cherry", "birch");
    }

    @Test
    void namesFromPlayerNamesAreAlwaysValid() {
        assertEquals("Fuchshain", Stadt.vorschlag("Fuchs_42"));
        assertEquals("Waldhain", Stadt.vorschlag("WALDHAIN"));
        assertEquals("Pfotenhain", Stadt.vorschlag("_123_"));
        for (String spieler : new String[]{"x", "Ab", "Fuchs_42", "_123_", "SuperLangerName_99", "Bär", "ÄÖÜäöü", "a1b2c3"}) {
            assertTrue(Stadt.gueltigerName(Stadt.vorschlag(spieler)), spieler + " → " + Stadt.vorschlag(spieler));
        }
    }

    @Test
    void townNamesAreShortAndReadable() {
        assertTrue(Stadt.gueltigerName("Neu-Bärenstadt"));
        assertTrue(Stadt.gueltigerName("Am Weiher"));
        assertFalse(Stadt.gueltigerName("Ab"));
        assertFalse(Stadt.gueltigerName("Stadt123"));
        assertFalse(Stadt.gueltigerName("-Hain"));
        assertFalse(Stadt.gueltigerName("Einsehrsehrlangername"));
        assertFalse(Stadt.gueltigerName("<rot>Hain"));
        assertFalse(Stadt.gueltigerName(null));
    }

    @Test
    void ownerAndFriendsBuildGateDecidesVisits() {
        Stadt s = stadt(Stadt.Tor.FREUNDE);
        assertTrue(s.darfBauen(BESITZER));
        assertFalse(s.darfBauen(FREUND));
        assertTrue(s.freundUmschalten(FREUND));
        assertTrue(s.darfBauen(FREUND));
        assertTrue(s.darfBesuchen(FREUND));
        assertFalse(s.darfBesuchen(GAST));
        s.tor(Stadt.Tor.OFFEN);
        assertTrue(s.darfBesuchen(GAST));
        assertFalse(s.darfBauen(GAST));
        s.tor(Stadt.Tor.ZU);
        assertFalse(s.darfBesuchen(GAST));
        assertTrue(s.darfBesuchen(FREUND), "Freunde dürfen immer");
        assertFalse(s.freundUmschalten(FREUND));
        assertFalse(s.darfBauen(FREUND));
        assertEquals(Stadt.Tor.OFFEN, Stadt.Tor.of(" Offen "));
        assertEquals(Stadt.Tor.FREUNDE, Stadt.Tor.of("quatsch"));
    }

    @Test
    void digSpotsResetOnANewDay() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate heute = LocalDate.of(2026, 12, 8);
        s.graben(heute, 2);
        s.graben(heute, 0);
        assertEquals(Set.of(0, 2), s.gegraben(heute));
        assertEquals(Set.of(), s.gegraben(heute.plusDays(1)));
        s.graben(heute.plusDays(1), 1);
        assertEquals(Set.of(1), s.gegraben(heute.plusDays(1)));
        assertEquals(heute.plusDays(1), s.grabTag());
    }
}
