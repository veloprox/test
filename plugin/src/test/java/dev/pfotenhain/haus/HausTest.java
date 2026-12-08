package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.Bauplan;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Ausbaustufen, Fassaden und Innenräume: rein rechnerisch, ohne Server. */
class HausTest {

    private static final int[][] NACHBARN = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    @Test
    void stagesGrowStepByStep() {
        assertEquals(8, Hausstufe.values().length);
        long vorher = -1;
        for (Hausstufe s : Hausstufe.values()) {
            assertTrue(s.standardPreis() > vorher, s + " muss teurer sein als die Stufe davor");
            vorher = s.standardPreis();
            assertTrue(s.raeume().contains(Raumplan.Raum.HAUPT));
            if (s.nummer() > 0) {
                Hausstufe davor = Hausstufe.von(s.nummer() - 1);
                assertTrue(s.raeume().containsAll(davor.raeume()), s + " verliert ein Zimmer");
                assertTrue(s.haupt() >= davor.haupt());
                assertFalse(s.neu().isBlank());
            }
        }
        assertEquals(0, Hausstufe.HAEUSCHEN.standardPreis());
        assertEquals(Hausstufe.KELLER, Hausstufe.KELLER.naechste());
        assertEquals(Hausstufe.HAUS, Hausstufe.von(1));
        assertEquals(Hausstufe.KELLER, Hausstufe.von(99));
        long[] p = Hausstufe.preise(List.of(5L, 1000L, -3L));
        assertEquals(0, p[0], "das Häuschen kostet nie etwas");
        assertEquals(1000, p[1]);
        assertEquals(Hausstufe.GROSSES_HAUS.standardPreis(), p[2], "negative Preise gelten nicht");
        assertEquals(Hausstufe.KELLER.standardPreis(), p[7], "fehlende Preise nehmen den Standard");
    }

    @Test
    void facadesFitOnTheLotAndHaveTheDoorInTheMiddle() {
        for (Hausstufe s : Hausstufe.values()) {
            Bauplan plan = Fassade.plan(s);
            int n = plan.breite();
            assertEquals(Fassade.planBreite(s), n);
            assertEquals(n, plan.tiefe());
            assertTrue(n <= 13, s + ": breiter als das Grundstück");
            int c = n / 2;
            List<int[]> tuer = plan.finde('D');
            assertEquals(1, tuer.size(), s + ": genau eine Haustür");
            assertEquals(c, tuer.getFirst()[0]);
            assertEquals(1, tuer.getFirst()[1]);
            assertEquals(c + Fassade.tuerZ(s), tuer.getFirst()[2], s + ": Tür liegt nicht in der Südwand");
            assertEquals(1, plan.finde('f').size(), s + ": Rauch aus dem Schornstein");
            // vor der Tür ist der Weg frei (dort kommt man an)
            assertEquals(' ', plan.zeichen(new int[]{c, 1, n - 1}), s + ": vor der Tür steht etwas");
        }
        assertEquals(0, Fassade.plan(Hausstufe.HAEUSCHEN).finde('p').size(), "Laternen erst ab dem Haus");
        assertEquals(2, Fassade.plan(Hausstufe.HAUS).finde('t').size());
        assertFalse(Fassade.plan(Hausstufe.GROSSES_HAUS).finde('h').isEmpty(), "Hecken ab dem großen Haus");
        assertTrue(Fassade.plan(Hausstufe.DACHBODEN).hoehe() > Fassade.plan(Hausstufe.GROSSES_HAUS).hoehe());
        assertEquals(3, Fassade.plan(Hausstufe.HINTERZIMMER).finde('n').size(), "Vordach");
        assertFalse(Fassade.plan(Hausstufe.WESTZIMMER).finde('b').isEmpty(), "Blumenkästen");
        assertFalse(Fassade.plan(Hausstufe.OSTZIMMER).finde('k').isEmpty(), "Fensterläden");
        assertEquals(1, Fassade.plan(Hausstufe.KELLER).finde('X').size(), "Wetterfahne");
    }

    /** Die neue Fassade der Stufe 0 sieht von außen aus wie das Häuschen aus Version 0.2/0.3. */
    @Test
    void cottageFacadeKeepsTheOldLook() {
        Bauplan alt = Bauplan.haus();
        Bauplan neu = Fassade.plan(Hausstufe.HAEUSCHEN);
        assertEquals(alt.breite(), neu.breite());
        assertEquals(alt.tiefe(), neu.tiefe());
        assertEquals(alt.hoehe(), neu.hoehe());
        String aussen = "FLWGIDdrlQRZf";
        for (int[] pos : alt.zellen()) {
            char a = alt.zeichen(pos);
            if (aussen.indexOf(a) < 0) continue;
            assertEquals(a, neu.zeichen(pos), "Abweichung bei " + List.of(pos[0], pos[1], pos[2]));
        }
    }

    @Test
    void everyRoomIsClosed() {
        for (Hausstufe s : Hausstufe.values()) {
            Raumplan r = Raumplan.fuer(s);
            for (Raumplan.Box b : r.raeume().values()) {
                for (int y = b.y1(); y <= b.y2(); y++) {
                    for (int z = b.z1(); z <= b.z2(); z++) {
                        for (int x = b.x1(); x <= b.x2(); x++) {
                            if (!r.frei(x, y, z)) continue;
                            for (int[] d : NACHBARN) {
                                int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                                if (!r.imHaus(nx, ny, nz)) fail(s + ": Loch in der Hülle bei " + nx + " " + ny + " " + nz);
                            }
                        }
                    }
                }
            }
            for (Raumplan.Pos p : r.huelle().keySet()) {
                assertTrue(Raumplan.BEREICH.enthaelt(p.x(), p.y(), p.z()), s + ": außerhalb des Bereichs: " + p);
                assertTrue(p.y() + Raumplan.Y > -10, "zu tief (dort holt die Stadt einen zurück)");
            }
        }
    }

    @Test
    void doorStorageLaddersAndWindowsSitRight() {
        for (Hausstufe s : Hausstufe.values()) {
            Raumplan r = Raumplan.fuer(s);
            Raumplan.Pos e = r.eingang();
            assertTrue(r.frei(e.x(), e.y(), e.z()), s + ": Eingang ist kein freier Platz");
            assertTrue(r.frei(e.x(), e.y() + 1, e.z()), s + ": über dem Eingang ist kein Platz");
            Raumplan.Pos t = r.tuer();
            assertEquals(Raumplan.Teil.TUER, r.stein(t.x(), t.y(), t.z()).orElseThrow().teil());
            assertEquals(Raumplan.Teil.TUER, r.stein(t.x(), t.y() + 1, t.z()).orElseThrow().teil());
            assertEquals(2, r.lager().size());
            for (Raumplan.Pos l : r.lager()) {
                assertEquals(Raumplan.Teil.LAGER, r.stein(l.x(), l.y(), l.z()).orElseThrow().teil());
                assertTrue(r.frei(l.x(), l.y(), l.z() - 1), "vor dem Lagerfass muss Platz sein");
            }
            for (Raumplan.Stein st : r.huelle().values()) {
                Raumplan.Pos p = st.pos();
                switch (st.teil()) {
                    case LEITER -> {
                        Raumplan.Stein halt = r.stein(p.x(), p.y(), p.z() - 1).orElse(null);
                        assertTrue(halt != null && halt.teil() != Raumplan.Teil.LEITER, s + ": Leiter ohne Wand bei " + p);
                    }
                    case FENSTER -> {
                        boolean ausblick = false;
                        for (int[] d : NACHBARN) {
                            ausblick |= r.stein(p.x() + d[0], p.y() + d[1], p.z() + d[2])
                                    .map(n -> n.teil() == Raumplan.Teil.AUSSICHT).orElse(false);
                        }
                        assertTrue(ausblick, s + ": Fenster ohne Ausblick bei " + p);
                    }
                    case LUKE -> {
                        boolean unten = r.stein(p.x(), p.y() - 1, p.z()).map(n -> n.teil() == Raumplan.Teil.LEITER).orElse(false);
                        assertTrue(unten, s + ": unter der Luke fehlt die Leiter");
                    }
                    default -> {
                    }
                }
            }
            for (Raumplan.Pos l : r.lichter()) assertTrue(r.frei(l.x(), l.y(), l.z()), s + ": Licht steckt in der Hülle");
        }
        // Treppauf: Leiter im Hauptzimmer, Luke im Dachboden-Boden; treppab umgekehrt
        Raumplan oben = Raumplan.fuer(Hausstufe.DACHBODEN);
        assertTrue(oben.raumBei(0, 8, 0).isPresent());
        assertEquals(Raumplan.Raum.OBEN, oben.raumBei(0, 8, 0).get());
        Raumplan keller = Raumplan.fuer(Hausstufe.KELLER);
        assertEquals(Raumplan.Raum.KELLER, keller.raumBei(0, -3, 0).orElseThrow());
        assertEquals(Raumplan.Raum.HINTEN, keller.raumBei(0, 2, -10).orElseThrow());
        assertEquals(Raumplan.Raum.HAUPT, keller.raumBei(0, 1, -6).orElseThrow(), "Durchgang zählt zum Hauptzimmer");
    }

    /** Beim Ausbau bleibt alles Eingerichtete stehen, nur Leitern und Luken brauchen ein paar Felder. */
    @Test
    void growingKeepsWhatIsInside() {
        for (int i = 0; i + 1 < Hausstufe.values().length; i++) {
            Hausstufe a = Hausstufe.von(i);
            Hausstufe b = Hausstufe.von(i + 1);
            Raumplan alt = Raumplan.fuer(a);
            Raumplan neu = Raumplan.fuer(b);
            int verdraengt = 0;
            for (Raumplan.Box box : alt.raeume().values()) {
                for (int y = box.y1(); y <= box.y2(); y++) {
                    for (int z = box.z1(); z <= box.z2(); z++) {
                        for (int x = box.x1(); x <= box.x2(); x++) {
                            if (!alt.frei(x, y, z)) continue;
                            if (neu.frei(x, y, z)) continue;
                            Raumplan.Teil t = neu.stein(x, y, z).orElseThrow().teil();
                            assertTrue(t == Raumplan.Teil.LEITER || t == Raumplan.Teil.LUKE,
                                    a + " → " + b + ": " + t + " bei " + x + " " + y + " " + z);
                            verdraengt++;
                        }
                    }
                }
            }
            assertTrue(verdraengt <= 4, a + " → " + b + ": zu viel muss weichen (" + verdraengt + ")");
            assertEquals(Raumplan.neueRaeume(a, b).isEmpty(), a.raeume().equals(b.raeume()));
        }
    }

    @Test
    void decoratingFindsTheRightBlocks() {
        Raumplan r = Raumplan.fuer(Hausstufe.KELLER);
        List<Raumplan.Pos> wand = r.teile(Raumplan.Raum.HAUPT, Raumplan.Teil.WAND);
        List<Raumplan.Pos> boden = r.teile(Raumplan.Raum.HAUPT, Raumplan.Teil.BODEN);
        List<Raumplan.Pos> decke = r.teile(Raumplan.Raum.HAUPT, Raumplan.Teil.DECKE);
        assertEquals(11 * 11 - 1, boden.size(), "Boden ohne die Kellerluke");
        assertEquals(11 * 11 - 1, decke.size(), "Decke ohne das Leiterloch");
        Set<Raumplan.Pos> alle = new HashSet<>(wand);
        assertEquals(wand.size(), alle.size());
        for (Raumplan.Pos p : wand) {
            assertTrue(p.y() >= 1 && p.y() <= Raumplan.HOEHE);
            assertEquals(Raumplan.Teil.WAND, r.stein(p.x(), p.y(), p.z()).orElseThrow().teil());
        }
        // gemeinsame Wand gehört zu beiden Zimmern
        Raumplan.Pos gemeinsam = new Raumplan.Pos(1, 1, -6);
        assertTrue(wand.contains(gemeinsam));
        assertTrue(r.teile(Raumplan.Raum.HINTEN, Raumplan.Teil.WAND).contains(gemeinsam));
        assertTrue(r.gestaltbarerTeil(Raumplan.Raum.HAUPT, 0, 1, 6).isEmpty(), "die Tür ist keine Tapete");
        assertTrue(r.gestaltbarerTeil(Raumplan.Raum.KELLER, 0, 1, 0).isEmpty(), "fremder Boden");
    }

    @Test
    void furnishingsHaveDefaultsAndRejectNonsense() {
        Ausstattung a = new Ausstattung(Map.of("haupt.wand", "minecraft:bricks", "keller.boden", "minecraft:moss_block",
                "dach.wand", "minecraft:stone", "haupt.decke", "kein block", "haupt.tuer", "minecraft:stone"));
        assertEquals("minecraft:bricks", a.block(Raumplan.Raum.HAUPT, Raumplan.Teil.WAND, "birch"));
        assertEquals("minecraft:birch_planks", a.block(Raumplan.Raum.HINTEN, Raumplan.Teil.WAND, "birch"));
        assertEquals("minecraft:moss_block", a.block(Raumplan.Raum.KELLER, Raumplan.Teil.RAHMEN, "oak"),
                "der Rahmen nimmt den Boden des Zimmers");
        assertEquals(2, a.alsMap().size(), "unbekannte Zimmer, Teile und Nicht-Blöcke werden verworfen");
        a.setzen(Raumplan.Raum.OBEN, Raumplan.Teil.DECKE, "minecraft:oak_planks");
        assertEquals("minecraft:oak_planks", a.eigen(Raumplan.Raum.OBEN, Raumplan.Teil.DECKE).orElseThrow());
    }

    /** Hilfe beim Entwerfen: zeigt eine Fassade Schicht für Schicht. */
    static String text(Bauplan plan) {
        List<String> out = new ArrayList<>();
        for (int y = 0; y < plan.hoehe(); y++) {
            out.add("y=" + y);
            for (int z = 0; z < plan.tiefe(); z++) {
                StringBuilder b = new StringBuilder();
                for (int x = 0; x < plan.breite(); x++) b.append(plan.zeichen(new int[]{x, y, z}));
                out.add(b.toString());
            }
        }
        return String.join("\n", out);
    }
}
