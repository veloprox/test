package dev.pfotenhain.bewohner;

import org.junit.jupiter.api.Test;

import static dev.pfotenhain.bewohner.Nachtklingel.Ergebnis.SCHLAEFT_WIEDER;
import static dev.pfotenhain.bewohner.Nachtklingel.Ergebnis.STILL;
import static dev.pfotenhain.bewohner.Nachtklingel.Ergebnis.WACHT_AUF;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NachtklingelTest {

    @Test
    void erstBeimZweitenKlingelnWachtJemandAuf() {
        Nachtklingel k = new Nachtklingel();
        assertEquals(STILL, k.klingeln(1000));
        assertEquals(WACHT_AUF, k.klingeln(1100));
    }

    @Test
    void danachBleibtEsEineWeileStill() {
        Nachtklingel k = new Nachtklingel();
        k.klingeln(1000);
        k.klingeln(1100);
        assertEquals(SCHLAEFT_WIEDER, k.klingeln(1200));
        assertEquals(SCHLAEFT_WIEDER, k.klingeln(1100 + Nachtklingel.RUHE - 1));
        // nach der Ruhe wieder von vorn: erst still, dann wach
        assertEquals(STILL, k.klingeln(1100 + Nachtklingel.RUHE));
        assertEquals(WACHT_AUF, k.klingeln(1100 + Nachtklingel.RUHE + 20));
    }

    @Test
    void werLangeWartetFaengtVonVornAn() {
        Nachtklingel k = new Nachtklingel();
        assertEquals(STILL, k.klingeln(0));
        assertEquals(STILL, k.klingeln(Nachtklingel.NOCHMAL));
        assertEquals(WACHT_AUF, k.klingeln(Nachtklingel.NOCHMAL + Nachtklingel.NOCHMAL - 1));
    }
}
