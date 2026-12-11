package dev.pfotenhain.stadt;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Der Gründungsbaum: Stufen, Platz rund um den Stamm, je Stadt ein wenig anders. Schreibt eine Seitenansicht. */
class GruendungsbaumTest {

    @Test
    void wateringDaysLeadThroughTheStages() {
        assertEquals(0, Gruendungsbaum.stufe(0));
        assertEquals(1, Gruendungsbaum.stufe(1));
        assertEquals(1, Gruendungsbaum.stufe(2));
        assertEquals(2, Gruendungsbaum.stufe(3));
        assertEquals(Gruendungsbaum.STUFEN - 1, Gruendungsbaum.stufe(15));
        assertEquals(Gruendungsbaum.STUFEN - 1, Gruendungsbaum.stufe(1000));
        assertEquals(1, Gruendungsbaum.fehlt(0));
        assertEquals(2, Gruendungsbaum.fehlt(1));
        assertEquals(0, Gruendungsbaum.fehlt(15));
        for (int pflege = 0; pflege < 20; pflege++) {
            int fehlt = Gruendungsbaum.fehlt(pflege);
            if (fehlt > 0) assertEquals(Gruendungsbaum.stufe(pflege) + 1, Gruendungsbaum.stufe(pflege + fehlt), "nach " + pflege);
        }
    }

    @Test
    void everyStageGrowsAndLeavesRoomAroundTheTrunk() {
        for (long seed : new long[]{1L, 42L, -7L, 20261207L}) {
            int hoeheVorher = -1;
            int blaetterVorher = -1;
            for (int stufe = 0; stufe < Gruendungsbaum.STUFEN; stufe++) {
                Map<Gruendungsbaum.Pos, String> b = Gruendungsbaum.bloecke(stufe, seed);
                assertEquals(b, Gruendungsbaum.bloecke(stufe, seed), "derselbe Baum");
                String fuss = b.get(new Gruendungsbaum.Pos(0, 0, 0));
                assertEquals(stufe == 0 ? Gruendungsbaum.SETZLING : Gruendungsbaum.STAMM, fuss, "Stufe " + stufe);
                int hoehe = 0;
                int blaetter = 0;
                for (Map.Entry<Gruendungsbaum.Pos, String> e : b.entrySet()) {
                    Gruendungsbaum.Pos p = e.getKey();
                    assertTrue(Math.abs(p.x()) <= Gruendungsbaum.RADIUS && Math.abs(p.z()) <= Gruendungsbaum.RADIUS, p.toString());
                    assertTrue(p.y() >= 0 && p.y() <= Gruendungsbaum.HOEHE, p.toString());
                    assertTrue(e.getValue().startsWith("minecraft:"), e.getValue());
                    // bis Kopfhöhe über den Laternen nur der Stamm und seine Wurzeln
                    if (p.y() <= 2) assertTrue(Math.abs(p.x()) <= 1 && Math.abs(p.z()) <= 1, "Stufe " + stufe + ": " + p);
                    if (p.y() <= 5 && (Math.abs(p.x()) > 1 || Math.abs(p.z()) > 1)) {
                        assertTrue(p.y() >= 3, "unter der Krone kann man gehen: " + p);
                    }
                    if (p.x() == 0 && p.z() == 0 && p.y() > 0 && stufe > 0 && b.containsKey(new Gruendungsbaum.Pos(0, p.y() + 1, 0))) {
                        assertTrue(e.getValue().startsWith("minecraft:oak_log") || e.getValue().equals(Gruendungsbaum.LAUB), p.toString());
                    }
                    hoehe = Math.max(hoehe, p.y());
                    if (e.getValue().equals(Gruendungsbaum.LAUB)) blaetter++;
                }
                assertTrue(hoehe > hoeheVorher, "Stufe " + stufe + " ist höher als die vorige");
                assertTrue(blaetter > blaetterVorher || stufe == 0, "Stufe " + stufe + " hat mehr Laub");
                hoeheVorher = hoehe;
                blaetterVorher = blaetter;
                // ein durchgehender Stamm: ab Stufe 1 mindestens zwei Blöcke, bei der prächtigen Linde zehn
                int stamm = stufe == 0 ? 0 : stufe == Gruendungsbaum.STUFEN - 1 ? 10 : 2;
                for (int y = 0; y < stamm; y++) {
                    assertEquals(Gruendungsbaum.STAMM, b.get(new Gruendungsbaum.Pos(0, y, 0)), "Stufe " + stufe + ", Stamm bei y=" + y);
                }
            }
        }
        assertTrue(Gruendungsbaum.bloecke(Gruendungsbaum.STUFEN - 1, 1).size() > 200, "die prächtige Linde ist groß");
    }

    @Test
    void eachTownGetsItsOwnCrown() {
        int letzte = Gruendungsbaum.STUFEN - 1;
        assertNotEquals(Gruendungsbaum.bloecke(letzte, 1L), Gruendungsbaum.bloecke(letzte, 2L));
        // Stamm und Äste sind überall gleich
        for (Map.Entry<Gruendungsbaum.Pos, String> e : Gruendungsbaum.bloecke(letzte, 1L).entrySet()) {
            if (!e.getValue().equals(Gruendungsbaum.LAUB)) assertEquals(e.getValue(), Gruendungsbaum.bloecke(letzte, 2L).get(e.getKey()));
        }
    }

    /** Alle Stufen von der Seite (für die Doku): build/stadt/gruendungsbaum.png */
    @Test
    void writesSideView() throws IOException {
        int feld = 2 * Gruendungsbaum.RADIUS + 3;
        int px = 8;
        BufferedImage bild = new BufferedImage(Gruendungsbaum.STUFEN * feld * px, (Gruendungsbaum.HOEHE + 3) * px,
                BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < bild.getWidth(); x++) {
            for (int y = 0; y < bild.getHeight(); y++) bild.setRGB(x, y, y >= (Gruendungsbaum.HOEHE + 1) * px ? 0x7FA650 : 0xCFE4F2);
        }
        for (int stufe = 0; stufe < Gruendungsbaum.STUFEN; stufe++) {
            Map<Gruendungsbaum.Pos, String> b = Gruendungsbaum.bloecke(stufe, 4711L);
            // von vorn gesehen: was am weitesten vorn steht (kleinstes z), deckt den Rest
            for (int z = Gruendungsbaum.RADIUS; z >= -Gruendungsbaum.RADIUS; z--) {
                for (Map.Entry<Gruendungsbaum.Pos, String> e : b.entrySet()) {
                    if (e.getKey().z() != z) continue;
                    int farbe = farbe(e.getValue(), z);
                    int ox = stufe * feld * px + (e.getKey().x() + Gruendungsbaum.RADIUS + 1) * px;
                    int oy = (Gruendungsbaum.HOEHE - e.getKey().y()) * px;
                    for (int dx = 0; dx < px; dx++) {
                        for (int dy = 0; dy < px; dy++) bild.setRGB(ox + dx, oy + dy, farbe);
                    }
                }
            }
        }
        File ordner = new File("build/stadt");
        ordner.mkdirs();
        File f = new File(ordner, "gruendungsbaum.png");
        ImageIO.write(bild, "png", f);
        assertTrue(f.isFile());
    }

    private static int farbe(String block, int z) {
        double licht = 1.0 - 0.04 * (z + Gruendungsbaum.RADIUS);
        int c = block.equals(Gruendungsbaum.LAUB) ? 0x4F8A2E : block.equals(Gruendungsbaum.SETZLING) ? 0x6FB04A : 0x6B4A2B;
        int r = (int) (((c >> 16) & 0xFF) * licht);
        int g = (int) (((c >> 8) & 0xFF) * licht);
        int bl = (int) ((c & 0xFF) * licht);
        return (r << 16) | (g << 8) | bl;
    }
}
