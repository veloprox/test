package dev.pfotenhain.obst;

import dev.pfotenhain.stadt.StadtLayout;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObstgartenTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 9, 20);

    @Test
    void pflueckenUndNachwachsen() {
        Obstgarten.Baum b = Obstgarten.Baum.ausgewachsen(10, 65, -4, Sorte.QUITTE, HEUTE);
        assertTrue(b.traegt());
        assertEquals(Obstplan.FRUECHTE, b.reife(HEUTE));
        assertEquals(0, b.tageBisFrucht(HEUTE));
        assertEquals(Obstplan.OBSTBAUM, b.soll(HEUTE), "die Obstwiese ist schon ausgewachsen");
        b = b.gepflueckt(1, HEUTE);
        assertEquals(2, b.reife(HEUTE));
        assertFalse(b.reif(1, HEUTE));
        b = b.gepflueckt(0, HEUTE).gepflueckt(2, HEUTE);
        assertEquals(0, b.reife(HEUTE));
        assertEquals(Obstplan.NACHWACHSEN, b.tageBisFrucht(HEUTE));
        assertEquals(0, b.reife(HEUTE.plusDays(Obstplan.NACHWACHSEN - 1)));
        assertEquals(Obstplan.FRUECHTE, b.reife(HEUTE.plusDays(Obstplan.NACHWACHSEN)));
    }

    @Test
    void ausDerFruchtWirdEinBaum() {
        Obstgarten.Baum b = Obstgarten.Baum.setzling(0, 64, 0, Sorte.PFLAUME, HEUTE);
        assertEquals(0, b.stufe());
        assertFalse(b.traegt());
        assertEquals(0, b.reife(HEUTE.plusDays(30)), "ein Setzling trägt nichts, auch wenn er nur noch nicht gewachsen ist");
        assertEquals(5, b.tageBisFrucht(HEUTE));
        assertEquals(1, b.soll(HEUTE.plusDays(1)));
        Obstgarten.Baum jung = b.gewachsen(2, HEUTE.plusDays(3));
        assertFalse(jung.traegt());
        Obstgarten.Baum gross = jung.gewachsen(Obstplan.OBSTBAUM, HEUTE.plusDays(5));
        assertTrue(gross.traegt());
        assertEquals(Obstplan.FRUECHTE, gross.reife(HEUTE.plusDays(5)), "frisch gewachsen: alle Früchte dran");
        assertEquals(gross, gross.gewachsen(Obstplan.OBSTBAUM, HEUTE.plusDays(9)), "nur einmal");
    }

    @Test
    void speichernUndLaden() {
        Obstgarten g = new Obstgarten();
        assertTrue(g.pflanzen(Obstgarten.Baum.ausgewachsen(1, 64, 2, Sorte.APFEL, HEUTE)));
        assertTrue(g.pflanzen(Obstgarten.Baum.setzling(9, 66, 2, Sorte.BIRNE, HEUTE).gewachsen(1, HEUTE.plusDays(1))));
        assertFalse(g.pflanzen(Obstgarten.Baum.setzling(1, 64, 2, Sorte.BIRNE, HEUTE)), "da steht schon einer");
        g.aendern(1, 64, 2, b -> b.gepflueckt(2, HEUTE));
        g.angelegt(true);
        g.geerntet(4);
        Map<String, Object> m = g.alsMap();

        Obstgarten neu = new Obstgarten();
        List<String> probleme = new ArrayList<>();
        neu.laden(m, probleme);
        assertEquals(List.of(), probleme);
        assertEquals(g.alle(), neu.alle());
        assertTrue(neu.angelegt());
        assertEquals(4, neu.geerntet());
        assertEquals(List.of(Sorte.APFEL, Sorte.BIRNE), neu.sorten());

        neu.laden(null, probleme);
        assertEquals(0, neu.anzahl(), "Stadt von vor 1.1");
        assertFalse(neu.angelegt());
        assertTrue(new Obstgarten().alsMap().isEmpty(), "nichts zu speichern");
    }

    @Test
    void kaputteEintraegeWerdenGemeldet() {
        Map<String, Object> gut = Obstgarten.Baum.ausgewachsen(1, 64, 2, Sorte.APFEL, HEUTE).alsMap();
        Map<String, Object> sorte = new HashMap<>(gut);
        sorte.put("sorte", "banane");
        Map<String, Object> tag = new HashMap<>(gut);
        tag.remove("gepflanzt");
        Map<String, Object> ort = new HashMap<>(gut);
        ort.remove("y");
        Map<String, Object> reif = new HashMap<>(gut);
        reif.put("x", 5);
        reif.put("reif", List.of("gestern"));
        reif.put("stufe", 99);
        List<String> probleme = new ArrayList<>();
        Obstgarten g = new Obstgarten();
        g.laden(Map.of("baeume", List.of(gut, sorte, tag, ort, reif, "kaputt")), probleme);
        assertEquals(3, probleme.size(), probleme.toString());
        assertEquals(2, g.anzahl());
        Obstgarten.Baum b = g.baum(5, 64, 2).orElseThrow();
        assertEquals(Obstplan.STUFEN - 1, b.stufe(), "Stufe bleibt im Rahmen");
        assertEquals(Obstplan.FRUECHTE, b.reif().size(), "fehlende Tage werden aufgefüllt");
    }

    @Test
    void hoechstensSovieleBaeume() {
        Obstgarten g = new Obstgarten();
        for (int i = 0; i < Obstgarten.HOECHSTENS; i++) assertTrue(g.pflanzen(Obstgarten.Baum.setzling(i * 5, 64, 0, Sorte.APFEL, HEUTE)));
        assertFalse(g.pflanzen(Obstgarten.Baum.setzling(-5, 64, 0, Sorte.APFEL, HEUTE)));
        assertTrue(g.entfernen(0, 64, 0));
        assertTrue(g.pflanzen(Obstgarten.Baum.setzling(-5, 64, 0, Sorte.APFEL, HEUTE)));
    }

    @Test
    void ueberlapptMitEinemBlockLuft() {
        int[] haus = {10, 10, 20, 20};
        assertTrue(ObstService.ueberlappt(new StadtLayout.Punkt(15, 15), haus));
        assertTrue(ObstService.ueberlappt(new StadtLayout.Punkt(7, 15), haus), "Krone bis 9, Luft bis 10");
        assertFalse(ObstService.ueberlappt(new StadtLayout.Punkt(6, 15), haus));
        assertFalse(ObstService.ueberlappt(new StadtLayout.Punkt(15, 24), haus));
        assertTrue(ObstService.ueberlappt(new StadtLayout.Punkt(23, 23), haus));
    }
}
