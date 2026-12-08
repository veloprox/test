package dev.pfotenhain.stadt;

import org.junit.jupiter.api.Test;

import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void neighboursGetFreeLots() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        assertEquals(0, s.freiesGrundstueck(6));
        assertNull(s.letzterEinzug());
        s.einziehen(new Stadt.Nachbar("broesel", 0, tag));
        s.einziehen(new Stadt.Nachbar("flitz", 2, tag.plusDays(1)));
        assertEquals(1, s.freiesGrundstueck(6));
        assertEquals(tag.plusDays(1), s.letzterEinzug());
        s.einziehen(new Stadt.Nachbar("viola", 1, tag.plusDays(2)));
        assertEquals(3, s.freiesGrundstueck(6));
        assertEquals(-1, s.freiesGrundstueck(3), "alle drei Grundstücke belegt");
        // Wer noch einmal einzieht, wechselt nur das Grundstück
        s.einziehen(new Stadt.Nachbar("broesel", 4, tag.plusDays(3)));
        assertEquals(0, s.freiesGrundstueck(6));
        assertEquals(3, s.nachbarn().size());
        assertEquals(4, s.nachbar("broesel").orElseThrow().grundstueck());
        assertTrue(s.ausziehen("flitz"));
        assertFalse(s.ausziehen("flitz"));
        assertTrue(s.nachbar("flitz").isEmpty());
    }

    @Test
    void neighboursSurviveSavingAndBrokenEntriesAreSkipped() throws Exception {
        Stadt s = stadt(Stadt.Tor.FREUNDE);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        s.einziehen(new Stadt.Nachbar("mathilda", 3, tag));
        s.einziehen(new Stadt.Nachbar("linus", 0, tag.plusDays(2)));
        YamlConfiguration y = new YamlConfiguration();
        y.set("nachbarn", s.nachbarnAlsListe());
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        assertEquals(s.nachbarn(), Stadt.nachbarnAusListe(z.getMapList("nachbarn"), tag));

        List<Map<?, ?>> kaputt = List.of(Map.of("id", "kora", "grundstueck", 1, "seit", "gestern"),
                Map.of("grundstueck", 2), Map.of("id", "odette", "grundstueck", "zwei"), Map.of("id", "funkel", "grundstueck", -1));
        assertEquals(List.of(new Stadt.Nachbar("kora", 1, tag)), Stadt.nachbarnAusListe(kaputt, tag));
        assertNull(Stadt.datum("31.12."));
        assertEquals(tag, Stadt.datum("2026-12-08"));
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
