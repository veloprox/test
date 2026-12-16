package dev.pfotenhain.natur;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Fische im Wasser sind scheu, aber wer still am Ufer angelt, stört sie nicht. */
class WasserFischeTest {

    @Test
    void werStillAmUferStehtStoertNicht() {
        assertFalse(WasserFische.erschrickt(3 * 3, 1.2, false, false));
        assertFalse(WasserFische.erschrickt(8 * 8, 0, true, true), "weit weg ist weit weg");
    }

    @Test
    void ganzNahErschrecktImmer() {
        assertTrue(WasserFische.erschrickt(1.5 * 1.5, 1, false, false));
        assertTrue(WasserFische.erschrickt(2 * 2, -0.5, false, false));
    }

    @Test
    void imWasserOderRennendSchonVonWeiterWeg() {
        assertTrue(WasserFische.erschrickt(4 * 4, 0.3, true, false), "wer hineinwatet");
        assertTrue(WasserFische.erschrickt(3.5 * 3.5, 1, false, true), "wer am Ufer entlangrennt");
        assertFalse(WasserFische.erschrickt(4.2 * 4.2, 1, false, true));
    }

    @Test
    void vonObenOderTiefUntenNicht() {
        assertFalse(WasserFische.erschrickt(1, 6, false, false), "auf einer hohen Brücke");
        assertFalse(WasserFische.erschrickt(1, -5, true, false), "tief unten im Wasser");
    }
}
