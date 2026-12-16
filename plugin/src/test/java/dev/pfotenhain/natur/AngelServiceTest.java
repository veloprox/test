package dev.pfotenhain.natur;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die rechnenden Teile des Angelns: Drehen des Fischs im Drill und die Zeile über der Schnellleiste. */
class AngelServiceTest {

    @Test
    void drehtSichDenKuerzerenWeg() {
        assertEquals(30, AngelService.drehen(0, 90, 30), 1e-4);
        assertEquals(330, AngelService.drehen(0, 270, 30), 1e-4, "über Null hinweg, nicht einmal herum");
        assertEquals(90, AngelService.drehen(80, 90, 30), 1e-4, "kurz vor dem Ziel: genau hin");
        assertEquals(20, AngelService.drehen(350, 20, 45), 1e-4, "über Null hinweg, und genau hin");
        float g = 0;
        for (int i = 0; i < 4; i++) g = AngelService.drehen(g, 180, 45);
        assertEquals(180, g, 1e-4, "eine halbe Drehung in vier Schritten");
    }

    @Test
    void dieZeileZeigtWasErTutWieWeitUndDieSchnur() {
        Random r = new Random(6);
        Drill d = new Drill(0.5, r);
        String anfang = text(d);
        assertTrue(anfang.startsWith("Ruhig"), anfang);
        assertEquals(0, zaehle(anfang, '■'), "noch ganz draußen: " + anfang);
        assertEquals(10, zaehle(anfang, '□'));
        assertEquals(0, zaehle(anfang, '▮'));
        assertEquals(5, zaehle(anfang, '▯'));
        d.tick(r);
        d.einholen();
        for (int i = 0; i < Drill.KLICK_ABSTAND; i++) d.tick(r);
        d.einholen();
        String naeher = text(d);
        assertTrue(zaehle(naeher, '■') >= 1, "zwei Klicks holen ihn ein Stück heran: " + naeher);
        assertEquals(10, zaehle(naeher, '■') + zaehle(naeher, '□'));
        assertEquals(5, zaehle(naeher, '▮') + zaehle(naeher, '▯'));
        assertTrue(zaehle(naeher, '▮') >= 1, "die Schnur ist ein wenig gespannt: " + naeher);
        // bis er zieht
        for (int t = 0; t < 400 && d.phase() != Drill.Phase.ZIEHT; t++) d.tick(r);
        assertTrue(text(d).startsWith("Er zieht"), text(d));
    }

    private static String text(Drill d) {
        return PlainTextComponentSerializer.plainText().serialize(AngelService.meter(d));
    }

    private static int zaehle(String s, char c) {
        return (int) s.chars().filter(x -> x == c).count();
    }
}
