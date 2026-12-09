package dev.pfotenhain.gasse;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnwesenheitTest {

    @Test
    void zaraComesOnTwoDaysAWeekNeverTwoInARow() {
        Map<DayOfWeek, Integer> haeufigkeit = new EnumMap<>(DayOfWeek.class);
        Set<List<DayOfWeek>> verschieden = new HashSet<>();
        LocalDate montag = LocalDate.of(2026, 1, 5);
        for (int w = 0; w < 156; w++) {
            LocalDate tag = montag.plusWeeks(w);
            List<DayOfWeek> t = Anwesenheit.zarasTage(tag);
            assertEquals(2, t.size());
            int abstand = Math.abs(t.get(0).getValue() - t.get(1).getValue());
            assertTrue(abstand >= 2 && abstand <= 5, "nie zwei Tage hintereinander (auch nicht So/Mo): " + t);
            for (int d = 0; d < 7; d++) assertEquals(t, Anwesenheit.zarasTage(tag.plusDays(d)), "die ganze Woche gleich");
            int da = 0;
            for (int d = 0; d < 7; d++) if (Anwesenheit.zaraDa(tag.plusDays(d))) da++;
            assertEquals(2, da);
            t.forEach(d -> haeufigkeit.merge(d, 1, Integer::sum));
            verschieden.add(t);
        }
        assertEquals(7, haeufigkeit.size(), "jeder Wochentag kommt vor");
        assertTrue(verschieden.size() >= 8, "die Tage wechseln: " + verschieden.size());
    }

    @Test
    void theSignsTellWhenZaraComesBack() {
        LocalDate tag = LocalDate.of(2026, 12, 7);
        for (int i = 0; i < 400; i++) {
            LocalDate d = tag.plusDays(i);
            List<String> schild = Anwesenheit.wagenSchild(d);
            List<String> brett = Anwesenheit.brettZara(d);
            for (String z : schild) assertTrue(z.length() <= Gassenplan.SCHILD_ZEILE, z);
            for (String z : brett) assertTrue(z.length() <= Gassenplan.SCHILD_ZEILE, z);
            assertEquals(4, schild.size());
            assertEquals(4, brett.size());
            if (Anwesenheit.zaraDa(d)) {
                assertEquals("heute da!", schild.get(2));
            } else {
                LocalDate n = Anwesenheit.zaraKommt(d);
                assertTrue(n.isAfter(d) && Anwesenheit.zaraDa(n) && n.isBefore(d.plusDays(8)));
                for (LocalDate x = d.plusDays(1); x.isBefore(n); x = x.plusDays(1)) assertFalse(Anwesenheit.zaraDa(x));
            }
        }
    }

    @Test
    void elioNapsAfterLunch() {
        assertFalse(Anwesenheit.elioDoest(LocalTime.of(12, 59)));
        assertTrue(Anwesenheit.elioDoest(LocalTime.of(13, 0)));
        assertTrue(Anwesenheit.elioDoest(LocalTime.of(14, 29)));
        assertFalse(Anwesenheit.elioDoest(LocalTime.of(14, 30)));
        assertEquals("Donnerstag", Anwesenheit.tagName(DayOfWeek.THURSDAY));
    }
}
