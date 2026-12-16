package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.Bauplan;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FensterlichtTest {

    @Test
    void ohneLampeBleibtEsDunkel() {
        assertEquals(0, Fensterlicht.stufe(List.of()));
        assertEquals(0, Fensterlicht.stufe(List.of(0, 0)));
    }

    @Test
    void eineKleineLampeGibtEinenSchimmerVieleEinHellesHaus() {
        int aquarium = Fensterlicht.stufe(List.of(6));
        int leselampe = Fensterlicht.stufe(List.of(14));
        int zwei = Fensterlicht.stufe(List.of(14, 12));
        int viele = Fensterlicht.stufe(List.of(14, 13, 12, 10, 9));
        assertTrue(aquarium > 0 && aquarium <= 5, "Aquarium: " + aquarium);
        assertTrue(aquarium < leselampe && leselampe < zwei && zwei <= viele, aquarium + " " + leselampe + " " + zwei + " " + viele);
        assertEquals(Fensterlicht.MAX, viele);
        assertEquals(Fensterlicht.MAX, Fensterlicht.stufe(List.of(15, 15, 15, 15, 15, 15, 15, 15)));
    }

    /** Vor jeder Scheibe jeder Fassade gibt es genau eine Stelle für Licht, draußen und frei. */
    @Test
    void vorJedemFensterDerFassadeIstPlatzFuerLicht() {
        for (Hausstufe s : Hausstufe.values()) {
            pruefen(s.name(), Fassade.plan(s));
        }
        pruefen("Häuschen von früher", Bauplan.haus());
    }

    private static void pruefen(String name, Bauplan plan) {
        int c = plan.breite() / 2;
        List<int[]> glas = new ArrayList<>(plan.finde('G'));
        glas.addAll(plan.finde('I'));
        assertTrue(!glas.isEmpty(), name + ": keine Fenster");
        List<int[]> stellen = Fensterlicht.vorDenFenstern(glas,
                (x, y, z) -> plan.zeichen(x, y, z) != ' ' && plan.zeichen(x, y, z) != '.', c, c);
        assertEquals(glas.size(), stellen.size(), name + ": nicht vor jedem Fenster ein Licht");
        for (int[] p : stellen) {
            char hier = plan.zeichen(p[0], p[1], p[2]);
            assertTrue(hier == ' ' || hier == '.', name + ": Licht in einem Block " + hier + " bei " + List.of(p[0], p[1], p[2]));
            // draußen: weiter von der Mitte weg als jede Scheibe in derselben Richtung
            int abstand = Math.max(Math.abs(p[0] - c), Math.abs(p[2] - c));
            assertTrue(abstand > halbeBreite(plan, c), name + ": Licht im Haus bei " + List.of(p[0], p[1], p[2]));
        }
    }

    /** Wie weit die Wände von der Mitte weg sind (ohne Dachüberstand). */
    private static int halbeBreite(Bauplan plan, int c) {
        int weit = 0;
        for (char wand : new char[]{'G', 'I'}) {
            for (int[] g : plan.finde(wand)) weit = Math.max(weit, Math.max(Math.abs(g[0] - c), Math.abs(g[2] - c)));
        }
        return weit;
    }
}
