package dev.pfotenhain.zeit;

import dev.pfotenhain.PfotenhainConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonAreaTest {

    @Test
    void areaAndChunks() {
        PfotenhainConfig.Seasons s = new PfotenhainConfig.Seasons("world", new int[]{-20, -20, 20, 20}, 2);
        assertTrue(s.active());
        assertTrue(s.contains("world", 0, 0));
        assertTrue(s.contains("world", 20, -20));
        assertFalse(s.contains("world", 21, 0));
        assertFalse(s.contains("nether", 0, 0));
        assertTrue(s.touchesChunk("world", -2, -2));   // Blöcke -32..-17 berühren -20
        assertFalse(s.touchesChunk("world", -3, 0));   // Blöcke -48..-33
        assertTrue(s.touchesChunk("world", 1, 1));     // Blöcke 16..31 berühren 20
        assertFalse(s.touchesChunk("world", 2, 0));    // Blöcke 32..47
        PfotenhainConfig.Seasons off = new PfotenhainConfig.Seasons("world", null, 2);
        assertFalse(off.active());
        assertFalse(off.touchesChunk("world", 0, 0));
    }
}
