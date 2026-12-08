package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
    void everyBlockExistsForEveryRoofAndWall() {
        List<String> fehler = new ArrayList<>();
        for (Bauplan p : List.of(Bauplan.haus(), Bauplan.bahnhof())) {
            for (char c : p.palette().keySet()) {
                for (String dach : Bauplan.DAECHER) {
                    for (String wand : Bauplan.WAENDE) {
                        pruefen(p.block(c, Map.of("dach", dach, "wand", wand)), fehler);
                    }
                }
            }
        }
        StadtLayout.alleBloecke().forEach(id -> pruefen(id, fehler));
        assertEquals(List.of(), fehler.stream().distinct().toList());
    }

    private static void pruefen(String id, List<String> fehler) {
        String name = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
        if (name.contains("{") || Material.matchMaterial(name) == null) fehler.add(id);
        if (id.contains("[") && !id.matches("minecraft:[a-z_]+\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*]")) fehler.add(id);
    }
}
