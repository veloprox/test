package dev.pfotenhain.moebel;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoebelmusikTest {

    @Test
    void stueckeSindKurzUndSpielbar() {
        for (List<Moebelmusik.Ton> stueck : List.of(Moebelmusik.WALZER, Moebelmusik.WIRBEL)) {
            assertTrue(stueck.size() >= 20);
            int vorher = 0;
            for (Moebelmusik.Ton t : stueck) {
                assertTrue(t.tick() >= vorher, "der Reihe nach");
                vorher = t.tick();
                assertTrue(t.note() >= 0 && t.note() <= 24, "Notenblock kennt nur die Noten 0 bis 24");
                assertTrue(t.laut() > 0 && t.laut() <= 1);
                assertTrue(t.tonhoehe() >= 0.5f && t.tonhoehe() <= 2f);
            }
            // nicht länger als acht Sekunden, damit es keine Dauerbeschallung wird
            assertTrue(Moebelmusik.dauer(stueck) <= 160, "dauert " + Moebelmusik.dauer(stueck) + " Ticks");
        }
        assertEquals(1f, new Moebelmusik.Ton(0, Moebelmusik.Instrument.HARFE, 12, 1).tonhoehe(), 1e-6);
        assertEquals(2f, new Moebelmusik.Ton(0, Moebelmusik.Instrument.HARFE, 24, 1).tonhoehe(), 1e-6);
    }

    @Test
    void derWalzerHatAchtTakteImDreiviertelTakt() {
        List<Moebelmusik.Ton> bass = Moebelmusik.WALZER.stream()
                .filter(t -> t.klang() == Moebelmusik.Instrument.BASS).toList();
        assertEquals(8, bass.size());
        for (int i = 0; i < bass.size(); i++) assertEquals(i * 18, bass.get(i).tick(), "Bass immer auf eins");
    }
}
