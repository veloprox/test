package dev.pfotenhain.moebel;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Drehen in Vierteln: Zellen, Pixel-Punkte, Quader und Blickrichtungen passen zusammen. */
class RasterTest {

    @Test
    void dieVorderseiteZeigtZumSpieler() {
        // Minecraft: yaw 0 schaut nach Süden (+z). Wer nach Süden schaut, steht nördlich: Vorderseite nach Norden.
        assertEquals(2, Raster.drehung(0f));
        assertEquals(3, Raster.drehung(90f));   // schaut nach Westen → Vorderseite nach Osten
        assertEquals(0, Raster.drehung(180f));  // schaut nach Norden → Vorderseite nach Süden
        assertEquals(1, Raster.drehung(-90f));  // schaut nach Osten → Vorderseite nach Westen
        assertEquals(0, Raster.drehung(-180f));
        assertEquals(2, Raster.drehung(359f));
        assertEquals(3, Raster.drehung(44f + 46f));
        for (int d = 0; d < 4; d++) {
            int[] v = Raster.vorne(d);
            // Der Spieler steht vor dem Möbel und schaut zurück: sein Blick zeigt gegen die Vorderseite
            float yaw = Raster.sitzBlick(d) + 180f;
            assertEquals(d, Raster.drehung(yaw), "Drehung " + d);
            assertEquals(d, Raster.drehungZu(v[0], v[1]));
        }
        assertEquals(-1, Raster.drehungZu(1, 1));
        assertEquals("Süden", Raster.richtung(0));
        assertEquals("Osten", Raster.richtung(-1));
    }

    @Test
    void zellenDrehenImUhrzeigersinn() {
        Raster.Pos rechts = new Raster.Pos(1, 0, 0);
        // Eine Drehung im Uhrzeigersinn (Vorderseite nach Westen): Was östlich vom Anker stand, steht jetzt südlich davon
        assertEquals(new Raster.Pos(0, 0, 1), Raster.zelle(rechts, 1));
        assertEquals(new Raster.Pos(-1, 0, 0), Raster.zelle(rechts, 2));
        assertEquals(new Raster.Pos(0, 0, -1), Raster.zelle(rechts, 3));
        assertEquals(rechts, Raster.zelle(rechts, 4));
        assertEquals(rechts, Raster.zelle(rechts, -4));
        // Die Vorderseite dreht mit: vorne(0) ist Süden, gedreht wie eine Zelle
        for (int d = 0; d < 4; d++) {
            Raster.Pos v = Raster.zelle(new Raster.Pos(0, 0, 1), d);
            assertArrayEquals(new int[]{v.x(), v.z()}, Raster.vorne(d), "Drehung " + d);
        }
        Raster.Pos hoch = new Raster.Pos(1, 2, -1);
        assertEquals(2, Raster.zelle(hoch, 3).y());
    }

    @Test
    void punkteUndQuaderDrehenUmDieMitteDesAnkers() {
        Moebel.Punkt sitz = new Moebel.Punkt(8, 10, 9);
        Moebel.Punkt p = sitz;
        for (int d = 1; d <= 4; d++) {
            Moebel.Punkt q = Raster.punkt(sitz, d);
            // Abstand zur Blockmitte bleibt gleich, Höhe auch
            assertEquals(Math.hypot(sitz.x() - 8, sitz.z() - 8), Math.hypot(q.x() - 8, q.z() - 8), 1e-9);
            assertEquals(10, q.y());
            p = q;
        }
        assertEquals(sitz, p);
        // Ein Sitz im Nachbarblock rechts (x 16 bis 32) wandert mit der Zelle mit
        Moebel.Punkt zweiter = Raster.punkt(new Moebel.Punkt(24, 9, 10), 1);
        Raster.Pos zelle = Raster.zelle(new Raster.Pos(1, 0, 0), 1);
        assertEquals(zelle.x(), (int) Math.floor(zweiter.x() / 16));
        assertEquals(zelle.z(), (int) Math.floor(zweiter.z() / 16));

        Moebel.Box lehne = new Moebel.Box(2, 0, 0, 14, 16, 3);
        Moebel.Box b = lehne;
        for (int d = 1; d <= 4; d++) {
            b = Raster.box(lehne, d);
            assertEquals(lehne.x2() - lehne.x1(), d % 2 == 0 ? b.x2() - b.x1() : b.z2() - b.z1(), 1e-9);
            assertEquals(lehne.y1(), b.y1());
            assertEquals(lehne.y2(), b.y2());
        }
        assertEquals(lehne, b);
        // Die Lehne an der Nordseite (z 0 bis 3) liegt nach einer Drehung an der Ostseite
        Moebel.Box ost = Raster.box(lehne, 1);
        assertEquals(13, ost.x1(), 1e-9);
        assertEquals(16, ost.x2(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> new Moebel.Box(5, 0, 0, 4, 1, 1));
    }

    @Test
    void schluesselSindEindeutig() {
        Set<Long> gesehen = new HashSet<>();
        for (int x = -3; x <= 3; x++) {
            for (int y = -64; y <= 320; y += 47) {
                for (int z = -3; z <= 3; z++) gesehen.add(new Raster.Pos(x, y, z).schluessel());
            }
        }
        assertEquals(7 * 9 * 7, gesehen.size());
        assertEquals(new Raster.Pos(-30_000_000, 5, 29_999_999).schluessel(), new Raster.Pos(-30_000_000, 5, 29_999_999).schluessel());
        assertEquals(new Raster.Pos(1, 3, 2), new Raster.Pos(1, 2, 2).oben());
        assertEquals(new Raster.Pos(1, 1, 2), new Raster.Pos(1, 2, 2).unten());
        assertEquals(new Raster.Pos(2, 2, 0), new Raster.Pos(1, 2, 2).plus(1, 0, -2));
    }
}
