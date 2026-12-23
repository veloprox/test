package dev.pfotenhain.anzeige;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Titel nacheinander statt übereinander. */
class TitelfolgeTest {

    private static final long LUFT = Titelfolge.LUFT;

    @Test
    void ohneTitelGleich() {
        Titelfolge<String> f = new Titelfolge<>();
        f.anstellen("Neues Kapitel");
        assertEquals(Optional.of("Neues Kapitel"), f.naechster(1000));
        assertEquals(Optional.empty(), f.naechster(1001), "jeder Titel kommt nur einmal");
    }

    /** „Ab in die Wolken!“ steht 2,6 Sekunden, unterwegs kommt schon „Wolkeninsel“; erst danach das neue Kapitel. */
    @Test
    void neuigkeitenWartenAuchAufNachkommendeTitel() {
        Titelfolge<String> f = new Titelfolge<>();
        f.gezeigt(0, 2600);
        f.anstellen("Neues Kapitel");
        assertEquals(Optional.empty(), f.naechster(240));
        f.gezeigt(2000, 4400);
        assertEquals(Optional.empty(), f.naechster(2600 + LUFT));
        assertEquals(Optional.empty(), f.naechster(6400 + LUFT - 1));
        assertEquals(Optional.of("Neues Kapitel"), f.naechster(6400 + LUFT));
    }

    @Test
    void mehrereNacheinanderInDerReihenfolge() {
        Titelfolge<String> f = new Titelfolge<>();
        f.anstellen("Bruno ist fertig!");
        f.anstellen("Neues Kapitel");
        assertEquals(Optional.of("Bruno ist fertig!"), f.naechster(0));
        f.gezeigt(0, 4200);
        assertFalse(f.fertig(10_000), "eins wartet noch");
        assertEquals(Optional.empty(), f.naechster(4200));
        assertEquals(Optional.of("Neues Kapitel"), f.naechster(4200 + LUFT));
        f.gezeigt(4200 + LUFT, 100);
        assertFalse(f.fertig(4200 + LUFT));
        assertTrue(f.fertig(4300 + 2 * LUFT));
    }

    @Test
    void uebersprungenesMachtPlatz() {
        Titelfolge<String> f = new Titelfolge<>();
        f.gezeigt(0, 5000);
        f.anstellen("Neues Kapitel");
        f.weg(1000);
        assertEquals(Optional.empty(), f.naechster(1000));
        assertEquals(Optional.of("Neues Kapitel"), f.naechster(1000 + LUFT));
        f.weg(20_000);
        assertTrue(f.fertig(20_000), "Wegnehmen verlängert nichts");
    }
}
