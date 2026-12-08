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
        assertEquals(1, h.finde('H').size(), "Bett");
        assertEquals(1, h.finde('X').size(), "Hobby-Block");
        // Laterne hängt unter einem Dachbrett
        int[] lampe = h.finde('T').getFirst();
        assertTrue(h.finde('Q').stream().anyMatch(q -> q[0] == lampe[0] && q[2] == lampe[2] && q[1] == lampe[1] + 1));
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

    private static void pruefen(String id, List<String> fehler) {
        String name = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
        if (name.contains("{") || Material.matchMaterial(name) == null) fehler.add(id);
        if (id.contains("[") && !id.matches("minecraft:[a-z_]+\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*]")) fehler.add(id);
    }
}
