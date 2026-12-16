package dev.pfotenhain.natur;

import dev.pfotenhain.natur.Baumsturz.Fall;
import dev.pfotenhain.stadt.Baumfaeller.Pos;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wie ein gefällter Baum umkippt: gerechnet wie im Client, der die Anzeigen zeichnet. */
class BaumsturzTest {

    private static final float[] BLICKE = {0, 37.5f, 90, 181.4f, 300};

    /**
     * Wo der Client einen Punkt {@code m} des Modells zeichnet, relativ zur Anzeige: erst ihre Drehung
     * (yaw, pitch, Billboard FIXED), dann die Transformation; Item-Anzeigen drehen das Modell zusätzlich
     * um 180 Grad und zeichnen es um die Mitte.
     */
    private static Vector3f client(Transformation t, float yaw, float pitch, Vector3f m, boolean item) {
        Matrix4f pose = new Matrix4f().rotate(new Quaternionf().rotationYXZ(-0.017453292f * yaw, 0.017453292f * pitch, 0));
        pose.translate(t.getTranslation()).rotate(t.getLeftRotation()).scale(t.getScale()).rotate(t.getRightRotation());
        if (item) pose.rotate(new Quaternionf().rotationY((float) Math.PI)).translate(-0.5f, -0.5f, -0.5f);
        return pose.transformPosition(new Vector3f(m));
    }

    private static void nah(double erwartet, double ist, String was) {
        assertEquals(erwartet, ist, 1e-4, was);
    }

    @Test
    void theYawIsAnAngleTheClientReceivesExactly() {
        for (float y : new float[]{0, 0.7f, 1f, 45, 89.3f, 179.99f, 180, 270.2f, 359.9f, -10, -370, 725}) {
            float q = Baumsturz.yaw(y);
            assertTrue(q >= 0 && q < 360, "zwischen 0 und 360: " + q);
            float k = q * 256f / 360f;
            assertEquals(Math.floor(k), k, 0, "ein ganzer Byte-Winkel wie in Mth.packDegrees: " + q);
            double abstand = Math.abs(((y - q) % 360 + 540) % 360 - 180);
            assertTrue(abstand <= Baumsturz.WINKELSCHRITT / 2 + 1e-4, "nah am Blick: " + y + " -> " + q);
        }
    }

    @Test
    void blocksStandExactlyInPlaceBeforeTheFall() {
        for (float blick : BLICKE) {
            float yaw = Baumsturz.yaw(blick);
            Transformation t = Baumsturz.lage(yaw, 1.3, 2, -0.7, false);
            for (int ecke = 0; ecke < 8; ecke++) {
                Vector3f m = new Vector3f(ecke & 1, (ecke >> 1) & 1, (ecke >> 2) & 1);
                Vector3f w = client(t, yaw, 0, m, false);
                nah(1.3 + m.x, w.x, "x bei yaw " + yaw);
                nah(2 + m.y, w.y, "y bei yaw " + yaw);
                nah(-0.7 + m.z, w.z, "z bei yaw " + yaw);
            }
            // Item-Anzeigen: derselbe Würfel, um die Mitte gezeichnet
            Transformation ti = Baumsturz.lage(yaw, 1.3, 2, -0.7, true);
            Vector3f mitte = client(ti, yaw, 0, new Vector3f(0.5f, 0.5f, 0.5f), true);
            nah(1.8, mitte.x, "Mitte x");
            nah(2.5, mitte.y, "Mitte y");
            nah(-0.2, mitte.z, "Mitte z");
            for (int ecke = 0; ecke < 8; ecke++) {
                Vector3f w = client(ti, yaw, 0, new Vector3f(ecke & 1, (ecke >> 1) & 1, (ecke >> 2) & 1), true);
                assertTrue(Math.abs(w.x - 1.3) < 1e-4 || Math.abs(w.x - 2.3) < 1e-4, "Ecke x " + w.x);
                assertTrue(Math.abs(w.y - 2) < 1e-4 || Math.abs(w.y - 3) < 1e-4, "Ecke y " + w.y);
                assertTrue(Math.abs(w.z + 0.7) < 1e-4 || Math.abs(w.z - 0.3) < 1e-4, "Ecke z " + w.z);
            }
        }
    }

    @Test
    void theClientTipsTheTreeExactlyAsCalculated() {
        for (float blick : BLICKE) {
            float yaw = Baumsturz.yaw(blick);
            double[] d = Baumsturz.vorn(yaw);
            double[] a = Baumsturz.quer(yaw);
            double[] block = {-0.4, 3, 1.1};
            for (float pitch : new float[]{12.5f, 45, 90}) {
                for (boolean item : new boolean[]{false, true}) {
                    Transformation t = Baumsturz.lage(yaw, block[0], block[1], block[2], item);
                    Vector3f m = new Vector3f(0.25f, 0.75f, 0.5f);
                    // Item-Anzeigen sind um 180 Grad gedreht: der Punkt liegt dann gespiegelt um die Mitte
                    double mx = item ? 1 - m.x : m.x;
                    double mz = item ? 1 - m.z : m.z;
                    double rx = block[0] + mx;
                    double ry = block[1] + m.y;
                    double rz = block[2] + mz;
                    double[] g = Baumsturz.gekippt(rx * d[0] + rz * d[1], rx * a[0] + rz * a[1], ry, pitch);
                    Vector3f w = client(t, yaw, pitch, m, item);
                    nah(g[0] * d[0] + g[1] * a[0], w.x, "x bei yaw " + yaw + ", pitch " + pitch);
                    nah(g[2], w.y, "y bei yaw " + yaw + ", pitch " + pitch);
                    nah(g[0] * d[1] + g[1] * a[1], w.z, "z bei yaw " + yaw + ", pitch " + pitch);
                }
            }
        }
    }

    @Test
    void theTreeFallsAwayFromThePlayer() {
        // Blick nach Süden (+z): die Spitze landet im Süden
        Transformation t = Baumsturz.lage(0, -0.5, 4.5, -0.5, false);
        Vector3f spitze = client(t, 0, 90, new Vector3f(0.5f, 0.5f, 0.5f), false);
        nah(0, spitze.x, "x");
        nah(0, spitze.y, "flach am Boden");
        nah(5, spitze.z, "fünf Blöcke nach Süden");
        // Blick nach Westen (−x)
        Vector3f west = client(Baumsturz.lage(90, -0.5, 4.5, -0.5, false), 90, 90, new Vector3f(0.5f, 0.5f, 0.5f), false);
        nah(-5, west.x, "nach Westen");
        nah(0, west.z, "z");
        // was vorn am Boden lag, gerät unter die Erde; was hinten lag, hebt sich
        double[] vorn = Baumsturz.gekippt(2, 1, 0, 90);
        nah(0, vorn[0], "vorn");
        nah(1, vorn[1], "quer bleibt");
        nah(-2, vorn[2], "unter dem Boden");
        nah(1, Baumsturz.gekippt(-1, 0, 0, 90)[2], "hinten hebt es sich");
    }

    @Test
    void firstItCreaksThenItCrashes() {
        float vorher = 0;
        float schrittVorher = 0;
        for (int i = 1; i <= Baumsturz.SCHRITTE; i++) {
            float n = Baumsturz.neigung(i, 90);
            assertTrue(n > vorher, "kippt weiter");
            assertTrue(n - vorher >= schrittVorher - 1e-4, "immer schneller");
            schrittVorher = n - vorher;
            vorher = n;
        }
        assertEquals(0, Baumsturz.neigung(0, 90), 1e-6);
        assertEquals(90, Baumsturz.neigung(Baumsturz.SCHRITTE, 90), 1e-4);
        assertTrue(Baumsturz.neigung(3, 90) < 10, "erst neigt er sich kaum");
        assertEquals(30, Baumsturz.neigung(Baumsturz.SCHRITTE, 30), 1e-4);
    }

    @Test
    void onFlatGroundItFallsFlatAndSlidesOffTheStump() {
        assertEquals(90, Baumsturz.landewinkel(6, s -> -1), 1e-4);
        assertEquals(1, Baumsturz.absenken(6, s -> -1), 1e-9);
        // eine Stufe vor dem Stumpf: liegt auf ihr
        assertEquals(90, Baumsturz.landewinkel(6, s -> 0), 1e-4);
        assertEquals(0, Baumsturz.absenken(6, s -> 0), 1e-9);
        // bergab rutscht er höchstens einen Block
        assertEquals(1, Baumsturz.absenken(6, s -> -3), 1e-9);
    }

    @Test
    void aWallInTheWayCatchesTheTree() {
        Baumsturz.Boden mauer = s -> s >= 3 ? 5 : -1;
        float w = Baumsturz.landewinkel(6, mauer);
        assertTrue(w > 29 && w < 31.5, "lehnt an der Mauer: " + w);
        assertTrue(Baumsturz.frei(6, mauer, w));
        assertFalse(Baumsturz.frei(6, mauer, w + Baumsturz.WINKELSCHRITT));
        // ansteigender Hang: kippt nicht ganz
        Baumsturz.Boden hang = s -> s * 0.5 - 1;
        float h = Baumsturz.landewinkel(6, hang);
        assertTrue(h > 45 && h < 90, "am Hang: " + h);
        assertTrue(Baumsturz.frei(6, hang, h));
    }

    @Test
    void itFallsWhereThePlayerLooksOrBesideIt() {
        List<Float> r = Baumsturz.richtungen(10);
        assertEquals(Baumsturz.yaw(10), r.get(0));
        assertEquals(9, r.size());
        for (float yaw : r) {
            double abstand = Math.abs(((yaw - 10) % 360 + 540) % 360 - 180);
            assertTrue(abstand <= 90 + Baumsturz.WINKELSCHRITT, "nie zum Spieler hin: " + yaw);
        }
        assertEquals(Baumsturz.yaw(32.5f), r.get(1));
        assertEquals(Baumsturz.yaw(-12.5f), r.get(2));
    }

    @Test
    void lyingFlatBeatsLeaningAndFreeSpaceBeatsObstacles() {
        Fall lehnt = new Fall(0, 60, 0, 0);
        Fall imWeg = new Fall(22.5f, 90, 1, 5);
        Fall frei = new Fall(337.5f, 90, 1, 2);
        Fall spaeter = new Fall(45, 90, 1, 2);
        assertSame(frei, Baumsturz.waehlen(List.of(lehnt, imWeg, frei, spaeter)));
        assertSame(lehnt, Baumsturz.waehlen(List.of(lehnt)));
        assertTrue(frei.flach());
        assertFalse(lehnt.flach());
    }

    @Test
    void hiddenBlocksNeedNoDisplay() {
        Set<Pos> wuerfel = new HashSet<>();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) wuerfel.add(new Pos(x, y, z));
            }
        }
        Pos innen = new Pos(0, 0, 0);
        Set<Pos> s = Baumsturz.sichtbar(wuerfel, Set.of());
        assertEquals(26, s.size());
        assertFalse(s.contains(innen));
        assertTrue(Baumsturz.sichtbar(wuerfel, Set.of(new Pos(1, 0, 0))).contains(innen), "nach dem Aufprall offen");
        assertFalse(Baumsturz.sichtbar(wuerfel, Set.of(new Pos(1, 0, 0), innen)).contains(innen), "verschwindet selbst mit");
    }
}
