package dev.pfotenhain.npc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcRegistryTest {

    @TempDir
    Path ordner;

    @Test
    void positionKommtZuDenAnderenAngabenDazu() throws Exception {
        Path f = ordner.resolve("npcs.yml");
        Files.writeString(f, "mira:\n  name: Mira\n  art: Kätzin\notto:\n  name: Otto\n");
        NpcRegistry r = new NpcRegistry(f.toFile());
        r.load();
        r.savePosition("otto", new NpcDefinition.NpcPosition("world", 1.234, 65, -3, 90));

        NpcRegistry neu = new NpcRegistry(f.toFile());
        neu.load();
        assertEquals(2, neu.all().size());
        assertEquals("Mira", neu.get("mira").orElseThrow().name());
        assertEquals(1.23, neu.get("otto").orElseThrow().position().x());
    }

    /** Mit einem Tippfehler in npcs.yml bliebe sonst nur die eine Position übrig. */
    @Test
    void beschaedigteDateiWirdNichtUeberschrieben() throws Exception {
        Path f = ordner.resolve("npcs.yml");
        String kaputt = "mira:\n  name: \"Mira\n  art: Kätzin\n";
        Files.writeString(f, kaputt);
        NpcRegistry r = new NpcRegistry(f.toFile());
        IOException e = assertThrows(IOException.class, () -> r.savePosition("mira", new NpcDefinition.NpcPosition("world", 1, 65, 1, 0)));
        assertTrue(e.getMessage().contains("npcs.yml"), e.getMessage());
        assertEquals(kaputt, Files.readString(f));
    }
}
