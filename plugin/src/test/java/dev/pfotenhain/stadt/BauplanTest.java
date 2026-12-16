package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BauplanTest {

    @Test
    void houseFitsTheLotAndItsDoorFacesTheWelcomeSpot() {
        Bauplan h = Bauplan.haus();
        assertEquals(9, h.breite());
        assertEquals(9, h.tiefe());
        assertTrue(h.hoehe() >= 8);
        List<int[]> tuer = h.finde('D');
        assertEquals(1, tuer.size(), "genau eine Tür");
        int[] t = tuer.getFirst();
        // Haus steht mit der Nordwest-Ecke bei (haus.x - 4, haus.z - 4); vor der Tür wartet hausTuer().
        StadtLayout l = StadtLayout.erzeugen(42);
        int tuerX = l.haus().x() - 4 + t[0];
        int tuerZ = l.haus().z() - 4 + t[2];
        assertEquals(l.hausTuer().x(), tuerX);
        assertTrue(l.hausTuer().z() > tuerZ && l.hausTuer().z() - tuerZ <= 3, "Ankunft vor der Tür");
        assertEquals(1, h.finde('d').size(), "obere Türhälfte");
        assertEquals(t[1] + 1, h.finde('d').getFirst()[1]);
    }

    @Test
    void stationHasItsBellAndSign() {
        Bauplan b = Bauplan.bahnhof();
        assertEquals(1, b.finde('B').size(), "Glocke");
        assertEquals(1, b.finde('Y').size(), "Schild");
    }

    @Test
    void neighbourHouseSitsOnItsLotWithDoorAndSign() {
        Bauplan h = Bauplan.bewohnerHaus();
        assertEquals(7, h.breite());
        assertEquals(7, h.tiefe());
        StadtLayout l = StadtLayout.erzeugen(42);
        for (int i = 0; i < l.grundstuecke().size(); i++) {
            StadtLayout.Punkt g = l.grundstuecke().get(i);
            int[] t = h.finde('D').getFirst();
            // Nordwest-Ecke bei (g.x - 3, g.z - 3): vor der Tür liegt grundstueckTuer(i)
            assertEquals(l.grundstueckTuer(i).x(), g.x() - 3 + t[0]);
            assertEquals(l.grundstueckTuer(i).z(), g.z() - 3 + t[2] + 1);
            assertTrue(l.begehbar(l.grundstueckTuer(i).x(), l.grundstueckTuer(i).z()));
        }
        assertEquals(1, h.finde('d').size());
        assertEquals(1, h.finde('Y').size(), "Namensschild");
        assertEquals(1, h.finde('K').size(), "Klingel");
        assertEquals(3, h.finde('N').size(), "Lichtnischen hinter den Fenstern");
        // Bett und Hobby stehen jetzt im Zimmer darunter
        Bauplan z = Bauplan.nachbarZimmer();
        assertEquals(1, z.finde('H').size(), "Bett");
        assertEquals(1, z.finde('X').size(), "Hobby-Block");
        assertEquals(1, z.finde('D').size(), "Tür nach draußen");
    }

    @Test
    void everyBlockExistsForEveryRoofWallAndColour() {
        List<String> fehler = new ArrayList<>();
        Bauplan.alleVarianten().forEach(id -> pruefen(id, fehler));
        StadtLayout.alleBloecke().forEach(id -> pruefen(id, fehler));
        assertEquals(List.of(), fehler.stream().distinct().toList());
        assertTrue(Bauplan.alleVarianten().contains("minecraft:pale_oak_door[half=lower,facing=north,hinge=left]"));
        assertTrue(Bauplan.alleVarianten().contains("minecraft:magenta_bed[part=head,facing=north]"));
    }

    @Test
    void turningClockwiseTurnsBlockStatesToo() {
        assertEquals("minecraft:oak_stairs[facing=east,half=bottom]", Bauplan.drehen("minecraft:oak_stairs[facing=north,half=bottom]", 1));
        assertEquals("minecraft:oak_stairs[facing=west,half=bottom]", Bauplan.drehen("minecraft:oak_stairs[facing=north,half=bottom]", -1));
        assertEquals("minecraft:oak_stairs[facing=north,shape=inner_left]", Bauplan.drehen("minecraft:oak_stairs[facing=west,shape=inner_left]", 1));
        assertEquals("minecraft:spruce_log[axis=z]", Bauplan.drehen("minecraft:spruce_log[axis=x]", 1));
        assertEquals("minecraft:spruce_log[axis=y]", Bauplan.drehen("minecraft:spruce_log[axis=y]", 3));
        assertEquals("minecraft:spruce_sign[rotation=4]", Bauplan.drehen("minecraft:spruce_sign[rotation=0]", 1));
        assertEquals("minecraft:spruce_sign[rotation=2]", Bauplan.drehen("minecraft:spruce_sign[rotation=14]", 1));
        assertEquals("minecraft:spruce_fence[east=true,west=true]", Bauplan.drehen("minecraft:spruce_fence[north=true,south=true]", 1));
        assertEquals("minecraft:rail[shape=east_west]", Bauplan.drehen("minecraft:rail[shape=north_south]", 1));
        assertEquals("minecraft:rail[shape=south_west]", Bauplan.drehen("minecraft:rail[shape=south_east]", 1));
        assertEquals("minecraft:rail[shape=ascending_south]", Bauplan.drehen("minecraft:rail[shape=ascending_north]", 2));
        assertEquals("minecraft:lantern[hanging=true]", Bauplan.drehen("minecraft:lantern[hanging=true]", 2));
        assertEquals("minecraft:stone", Bauplan.drehen("minecraft:stone", 1));
    }

    @Test
    void turningAPlanMovesEveryBlockAlong() {
        // Aus (x, z) wird (tiefe - 1 - z, x): Was im Nordwesten lag, liegt danach im Nordosten.
        Bauplan p = new Bauplan("probe", java.util.Map.of('A', "minecraft:oak_stairs[facing=north]", 'B', "minecraft:stone"),
                List.of(List.of("AB.", "   ")));
        Bauplan g = p.gedreht(1);
        assertEquals(2, g.breite());
        assertEquals(3, g.tiefe());
        assertEquals('A', g.zeichen(1, 0, 0));
        assertEquals('B', g.zeichen(1, 0, 1));
        assertEquals('.', g.zeichen(1, 0, 2));
        assertEquals(' ', g.zeichen(0, 0, 0));
        assertEquals("minecraft:oak_stairs[facing=east]", g.palette().get('A'));
        assertEquals(List.of(1, 0), List.of(Bauplan.drehen(0, 0, 3, 2, 1)[0], Bauplan.drehen(0, 0, 3, 2, 1)[1]));
        for (Bauplan plan : List.of(Bauplan.tafel(), Bauplan.haus(), Bauplan.bewohnerHaus(), Bauplan.bahnhof(), p)) {
            for (int v = 0; v < 4; v++) {
                Bauplan d = plan.gedreht(v);
                for (int[] zelle : plan.zellen()) {
                    int[] neu = Bauplan.drehen(zelle[0], zelle[2], plan.breite(), plan.tiefe(), v);
                    assertEquals(plan.zeichen(zelle), d.zeichen(neu[0], zelle[1], neu[1]), plan.name() + " Drehung " + v);
                }
            }
            Bauplan rund = plan.gedreht(1).gedreht(1).gedreht(1).gedreht(1);
            assertEquals(plan.palette(), rund.palette(), plan.name() + ": viermal gedreht ist wie vorher");
            for (int[] zelle : plan.zellen()) assertEquals(plan.zeichen(zelle), rund.zeichen(zelle), plan.name());
        }
    }

    private static void pruefen(String id, List<String> fehler) {
        String name = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
        if (name.contains("{") || Material.matchMaterial(name) == null) fehler.add(id);
        if (id.contains("[") && !id.matches("minecraft:[a-z_]+\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*]")) fehler.add(id);
    }
}
