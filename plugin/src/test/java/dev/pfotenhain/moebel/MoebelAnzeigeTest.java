package dev.pfotenhain.moebel;

import dev.pfotenhain.AnzeigeImClient;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Das 3D-Modell eines Möbels landet im Client genau dort, wo seine Zellen (Barrieren, Klickflächen)
 * stehen, und seine Vorderseite zeigt in die gewählte Richtung, obwohl der Client Item-Displays um eine
 * halbe Drehung gedreht zeichnet.
 */
class MoebelAnzeigeTest {

    private static void gleich(Vector3f erwartet, Vector3f ist, String was) {
        assertEquals(erwartet.x, ist.x, 1e-5, was + " (x)");
        assertEquals(erwartet.y, ist.y, 1e-5, was + " (y)");
        assertEquals(erwartet.z, ist.z, 1e-5, was + " (z)");
    }

    @Test
    void dasModellSitztInSeinenZellen() {
        List<Raster.Pos> zellen = List.of(new Raster.Pos(1, 0, 0), new Raster.Pos(0, 0, -1), new Raster.Pos(1, 0, -1),
                new Raster.Pos(0, 1, 0));
        for (int d = 0; d < 4; d++) {
            Transformation t = MoebelService.transformation(d, 1f);
            for (Raster.Pos z : zellen) {
                // Mitte der Zelle im Modell (Blöcke ab der unteren Nordwest-Ecke des Ankers); die Anzeige steht in der Ankermitte
                Vector3f ist = AnzeigeImClient.punkt(t, 0f, 0f, new Vector3f(z.x() + 0.5f, z.y() + 0.5f, z.z() + 0.5f));
                Raster.Pos w = Raster.zelle(z, d);
                gleich(new Vector3f(w.x(), w.y(), w.z()), ist, "Drehung " + d + ", Zelle " + z);
            }
        }
    }

    @Test
    void dieVorderseiteZeigtInDieGewaehlteRichtung() {
        for (int d = 0; d < 4; d++) {
            int[] v = Raster.vorne(d);
            // Mitte der Südseite des Ankerblocks im Modell: Dort ist bei Drehung 0 vorn
            Vector3f vorn = AnzeigeImClient.punkt(MoebelService.transformation(d, 1f), 0f, 0f, new Vector3f(0.5f, 0.5f, 1f));
            gleich(new Vector3f(v[0] * 0.5f, 0, v[1] * 0.5f), vorn, "Drehung " + d);
        }
    }
}
