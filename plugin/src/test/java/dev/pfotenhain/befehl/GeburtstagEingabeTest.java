package dev.pfotenhain.befehl;

import org.junit.jupiter.api.Test;

import java.time.MonthDay;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** /paw birthday: Tag.Monat wie auf Deutsch („24.12.“) oder Monat/Tag wie auf Englisch („12/24“). */
class GeburtstagEingabeTest {

    @Test
    void germanAndEnglishDates() {
        Optional<MonthDay> heiligabend = Optional.of(MonthDay.of(12, 24));
        assertEquals(heiligabend, PfoteCommand.geburtstag("24.12."));
        assertEquals(heiligabend, PfoteCommand.geburtstag("24.12"));
        assertEquals(heiligabend, PfoteCommand.geburtstag(" 12/24 "));
        assertEquals(Optional.of(MonthDay.of(2, 29)), PfoteCommand.geburtstag("29.2."));
        assertEquals(Optional.of(MonthDay.of(3, 1)), PfoteCommand.geburtstag("3/1"));
    }

    @Test
    void impossibleDatesAreRejected() {
        for (String falsch : new String[]{"30.2.", "2/30", "24/12", "0.5.", "13/1", "", "morgen", "24-12", "1.2.3"}) {
            assertEquals(Optional.empty(), PfoteCommand.geburtstag(falsch), falsch);
        }
    }
}
