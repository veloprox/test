package dev.pfotenhain.spieler;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpielstandTest {

    @Test
    void survivesSavingAndLoading() throws Exception {
        UUID id = UUID.randomUUID();
        Spielstand s = new Spielstand(id, "Fuchs_42");
        s.eicheln(1234);
        assertTrue(s.sammeln("aal"));
        assertFalse(s.sammeln("aal"));
        s.sammeln("ammonit");
        assertFalse(s.rekord("aal", 40), "erster Fang ist kein Rekord");
        assertTrue(s.rekord("aal", 55));
        assertFalse(s.rekord("aal", 50));
        assertTrue(s.dirty());

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertEquals("Fuchs_42", t.name());
        assertEquals(1234, t.eicheln());
        assertEquals(2, t.anzahl("aal"));
        assertEquals(1, t.anzahl("ammonit"));
        assertTrue(t.kennt("ammonit"));
        assertFalse(t.kennt("hecht"));
        assertEquals(55, t.rekord("aal"));
        assertFalse(t.dirty());
    }

    @Test
    void acornsNeverGoNegative() {
        Spielstand s = new Spielstand(UUID.randomUUID(), "x");
        s.eicheln(-5);
        assertEquals(0, s.eicheln());
    }
}
